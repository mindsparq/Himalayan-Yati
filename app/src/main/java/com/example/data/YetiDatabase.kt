package com.example.data

import android.content.Context
import android.util.Log
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.game.AppLanguage
import com.example.game.AreaId
import com.example.game.Difficulty
import com.example.game.EndingType
import com.example.game.GameSettings
import com.example.game.GraphicsQuality
import com.example.game.InventoryEntry
import com.example.game.ItemType
import com.example.game.MissionId
import com.example.game.SaveSlotSummary
import com.example.game.YetiState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

@Entity(tableName = "save_slots")
data class SaveSlotEntity(
    @PrimaryKey val slotId: Int, // 0 = Auto Checkpoint, 1..3 = Manual Slots
    val areaTitle: String,
    val missionTitle: String,
    val health: Int,
    val timestampMillis: Long,
    val payloadJson: String
)

@Entity(tableName = "ending_records")
data class EndingRecordEntity(
    @PrimaryKey val endingCode: String,
    val unlockedAtMillis: Long
)

@Entity(tableName = "settings_store")
data class SettingsEntity(
    @PrimaryKey val id: Int = 1,
    val settingsJson: String
)

@Dao
interface YetiDao {
    @Query("SELECT * FROM save_slots ORDER BY slotId ASC")
    fun observeSaveSlots(): Flow<List<SaveSlotEntity>>

    @Query("SELECT * FROM save_slots WHERE slotId = :slotId LIMIT 1")
    suspend fun getSaveSlot(slotId: Int): SaveSlotEntity?

    @Query("SELECT * FROM save_slots ORDER BY timestampMillis DESC LIMIT 1")
    suspend fun getLatestSave(): SaveSlotEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSaveSlot(slot: SaveSlotEntity)

    @Query("DELETE FROM save_slots WHERE slotId = :slotId")
    suspend fun deleteSaveSlot(slotId: Int)

    @Query("SELECT * FROM ending_records")
    fun observeEndings(): Flow<List<EndingRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEnding(record: EndingRecordEntity)

    @Query("SELECT * FROM settings_store WHERE id = 1 LIMIT 1")
    suspend fun getSettings(): SettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSettings(entity: SettingsEntity)
}

@Database(
    entities = [SaveSlotEntity::class, EndingRecordEntity::class, SettingsEntity::class],
    version = 1,
    exportSchema = false
)
abstract class YetiDatabase : RoomDatabase() {
    abstract fun yetiDao(): YetiDao

    companion object {
        @Volatile private var instance: YetiDatabase? = null

        fun getInstance(context: Context): YetiDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    YetiDatabase::class.java,
                    "yeti_himalayas.db"
                ).fallbackToDestructiveMigration().build().also { instance = it }
            }
        }
    }
}

data class PersistedGameSnapshot(
    val playerX: Float,
    val playerY: Float,
    val playerZ: Float,
    val playerYawRad: Float,
    val health: Float,
    val stamina: Float,
    val oxygen: Float = 100f,
    val bodyTempC: Float,
    val flashlightBattery: Float,
    val flashlightOn: Boolean,
    val hasFlashlight: Boolean,
    val fearLevel: Float,
    val areaIndex: Int,
    val missionNumber: Int,
    val discoveredAreaIndices: Set<Int>,
    val inventory: List<InventoryEntry>,
    val collectedNoteIds: List<String>,
    val litCampfires: Set<String>,
    val collectedInteractables: Set<String>,
    val caveGateUnlocked: Boolean,
    val cliffClimbed: Boolean,
    val radioRestored: Boolean,
    val rescueSignalSent: Boolean,
    val secretChamberFound: Boolean,
    val templeCarvingsExamined: Boolean,
    val collapseTriggered: Boolean,
    val firstEncounterTriggered: Boolean,
    val yetiX: Float,
    val yetiZ: Float,
    val yetiState: YetiState,
    val playTimeSeconds: Long
)

class SaveRepository(private val dao: YetiDao) {

    val saveSlotSummaries: Flow<List<SaveSlotSummary>> = dao.observeSaveSlots().map { rows ->
        val byId = rows.associateBy { it.slotId }
        (0..3).map { id ->
            val label = if (id == 0) "AUTO CHECKPOINT" else "EXPEDITION SLOT $id"
            val row = byId[id]
            if (row == null) {
                SaveSlotSummary(id, label, "Empty Slot", "No recorded expedition", 0, 0L, isEmpty = true)
            } else {
                SaveSlotSummary(id, label, row.areaTitle, row.missionTitle, row.health, row.timestampMillis, isEmpty = false)
            }
        }
    }

    val unlockedEndings: Flow<Set<EndingType>> = dao.observeEndings().map { rows ->
        rows.mapNotNull { rec -> EndingType.entries.firstOrNull { it.code == rec.endingCode } }.toSet()
    }

    suspend fun saveGame(slotId: Int, snapshot: PersistedGameSnapshot) {
        val area = AreaId.fromIndex(snapshot.areaIndex)
        val mission = MissionId.fromNumber(snapshot.missionNumber)
        val json = serializeSnapshot(snapshot)
        dao.upsertSaveSlot(
            SaveSlotEntity(
                slotId = slotId,
                areaTitle = area.title,
                missionTitle = mission.title,
                health = snapshot.health.toInt().coerceIn(0, 100),
                timestampMillis = System.currentTimeMillis(),
                payloadJson = json
            )
        )
    }

    suspend fun loadGame(slotId: Int): PersistedGameSnapshot? {
        val row = dao.getSaveSlot(slotId) ?: return null
        return deserializeSnapshot(row.payloadJson)
    }

    suspend fun loadLatestGame(): PersistedGameSnapshot? {
        val row = dao.getLatestSave() ?: return null
        return deserializeSnapshot(row.payloadJson)
    }

    suspend fun recordEnding(ending: EndingType) {
        dao.upsertEnding(EndingRecordEntity(ending.code, System.currentTimeMillis()))
    }

    suspend fun saveSettings(settings: GameSettings) {
        val obj = JSONObject().apply {
            put("graphicsQuality", settings.graphicsQuality.name)
            put("resolutionScale", settings.resolutionScale.toDouble())
            put("shadowsEnabled", settings.shadowsEnabled)
            put("textureDetailHigh", settings.textureDetailHigh)
            put("antiAliasing", settings.antiAliasing)
            put("lookSensitivity", settings.lookSensitivity.toDouble())
            put("masterVolume", settings.masterVolume.toDouble())
            put("musicVolume", settings.musicVolume.toDouble())
            put("sfxVolume", settings.sfxVolume.toDouble())
            put("menuMusicEnabled", settings.menuMusicEnabled)
            put("voiceGuideEnabled", settings.voiceGuideEnabled)
            put("language", settings.language.name)
            put("autoFollowCamera", settings.autoFollowCamera)
            put("brightness", settings.brightness.toDouble())
            put("fieldOfView", settings.fieldOfView.toDouble())
            put("cameraShakeEnabled", settings.cameraShakeEnabled)
            put("headBobEnabled", settings.headBobEnabled)
            put("subtitlesEnabled", settings.subtitlesEnabled)
            put("difficulty", settings.difficulty.name)
        }
        dao.upsertSettings(SettingsEntity(1, obj.toString()))
    }

    suspend fun loadSettings(): GameSettings {
        val raw = dao.getSettings()?.settingsJson ?: return GameSettings()
        return try {
            val obj = JSONObject(raw)
            GameSettings(
                graphicsQuality = runCatching { GraphicsQuality.valueOf(obj.optString("graphicsQuality", "HIGH")) }.getOrDefault(GraphicsQuality.HIGH),
                resolutionScale = obj.optDouble("resolutionScale", 1.0).toFloat().coerceIn(0.65f, 1.0f),
                shadowsEnabled = obj.optBoolean("shadowsEnabled", true),
                textureDetailHigh = obj.optBoolean("textureDetailHigh", true),
                antiAliasing = obj.optBoolean("antiAliasing", true),
                lookSensitivity = obj.optDouble("lookSensitivity", 1.0).toFloat().coerceIn(0.4f, 2.2f),
                masterVolume = obj.optDouble("masterVolume", 0.85).toFloat().coerceIn(0f, 1f),
                musicVolume = obj.optDouble("musicVolume", 0.75).toFloat().coerceIn(0f, 1f),
                sfxVolume = obj.optDouble("sfxVolume", 0.90).toFloat().coerceIn(0f, 1f),
                menuMusicEnabled = obj.optBoolean("menuMusicEnabled", true),
                voiceGuideEnabled = obj.optBoolean("voiceGuideEnabled", true),
                language = runCatching { AppLanguage.valueOf(obj.optString("language", "ENGLISH")) }.getOrDefault(AppLanguage.ENGLISH),
                autoFollowCamera = obj.optBoolean("autoFollowCamera", true),
                brightness = obj.optDouble("brightness", 1.15).toFloat().coerceIn(0.6f, 1.5f),
                fieldOfView = obj.optDouble("fieldOfView", 70.0).toFloat().coerceIn(55f, 88f),
                cameraShakeEnabled = obj.optBoolean("cameraShakeEnabled", true),
                headBobEnabled = obj.optBoolean("headBobEnabled", true),
                subtitlesEnabled = obj.optBoolean("subtitlesEnabled", true),
                difficulty = runCatching { Difficulty.valueOf(obj.optString("difficulty", "NORMAL")) }.getOrDefault(Difficulty.NORMAL)
            )
        } catch (e: Exception) {
            Log.w("SaveRepository", "Corrupted settings JSON, restoring defaults", e)
            GameSettings()
        }
    }

    private fun serializeSnapshot(s: PersistedGameSnapshot): String {
        val obj = JSONObject()
        obj.put("px", s.playerX.toDouble())
        obj.put("py", s.playerY.toDouble())
        obj.put("pz", s.playerZ.toDouble())
        obj.put("yaw", s.playerYawRad.toDouble())
        obj.put("hp", s.health.toDouble())
        obj.put("st", s.stamina.toDouble())
        obj.put("o2", s.oxygen.toDouble())
        obj.put("tmp", s.bodyTempC.toDouble())
        obj.put("bat", s.flashlightBattery.toDouble())
        obj.put("flOn", s.flashlightOn)
        obj.put("hasFl", s.hasFlashlight)
        obj.put("fear", s.fearLevel.toDouble())
        obj.put("area", s.areaIndex)
        obj.put("mission", s.missionNumber)
        obj.put("disc", JSONArray(s.discoveredAreaIndices.toList()))
        val invArr = JSONArray()
        for (item in s.inventory) {
            invArr.put(JSONObject().put("id", item.type.id).put("q", item.quantity))
        }
        obj.put("inv", invArr)
        obj.put("notes", JSONArray(s.collectedNoteIds))
        obj.put("fires", JSONArray(s.litCampfires.toList()))
        obj.put("col", JSONArray(s.collectedInteractables.toList()))
        obj.put("gate", s.caveGateUnlocked)
        obj.put("climb", s.cliffClimbed)
        obj.put("rad", s.radioRestored)
        obj.put("sig", s.rescueSignalSent)
        obj.put("sec", s.secretChamberFound)
        obj.put("carv", s.templeCarvingsExamined)
        obj.put("collTrig", s.collapseTriggered)
        obj.put("encTrig", s.firstEncounterTriggered)
        obj.put("yx", s.yetiX.toDouble())
        obj.put("yz", s.yetiZ.toDouble())
        obj.put("yState", s.yetiState.name)
        obj.put("time", s.playTimeSeconds)
        return obj.toString()
    }

    private fun deserializeSnapshot(raw: String): PersistedGameSnapshot? {
        return try {
            val obj = JSONObject(raw)
            val disc = mutableSetOf<Int>()
            val discArr = obj.optJSONArray("disc")
            if (discArr != null) {
                for (i in 0 until discArr.length()) disc.add(discArr.getInt(i))
            }
            val inv = mutableListOf<InventoryEntry>()
            val invArr = obj.optJSONArray("inv")
            if (invArr != null) {
                for (i in 0 until invArr.length()) {
                    val row = invArr.getJSONObject(i)
                    val type = ItemType.fromId(row.optString("id"))
                    if (type != null) inv.add(InventoryEntry(type, row.optInt("q", 1)))
                }
            }
            val notes = mutableListOf<String>()
            val noteArr = obj.optJSONArray("notes")
            if (noteArr != null) {
                for (i in 0 until noteArr.length()) notes.add(noteArr.getString(i))
            }
            val fires = mutableSetOf<String>()
            val fireArr = obj.optJSONArray("fires")
            if (fireArr != null) {
                for (i in 0 until fireArr.length()) fires.add(fireArr.getString(i))
            }
            val col = mutableSetOf<String>()
            val colArr = obj.optJSONArray("col")
            if (colArr != null) {
                for (i in 0 until colArr.length()) col.add(colArr.getString(i))
            }
            PersistedGameSnapshot(
                playerX = obj.getDouble("px").toFloat(),
                playerY = obj.getDouble("py").toFloat(),
                playerZ = obj.getDouble("pz").toFloat(),
                playerYawRad = obj.optDouble("yaw", 0.0).toFloat(),
                health = obj.optDouble("hp", 100.0).toFloat(),
                stamina = obj.optDouble("st", 100.0).toFloat(),
                oxygen = obj.optDouble("o2", 100.0).toFloat(),
                bodyTempC = obj.optDouble("tmp", 36.8).toFloat(),
                flashlightBattery = obj.optDouble("bat", 80.0).toFloat(),
                flashlightOn = obj.optBoolean("flOn", false),
                hasFlashlight = obj.optBoolean("hasFl", true),
                fearLevel = obj.optDouble("fear", 0.0).toFloat(),
                areaIndex = obj.optInt("area", 1),
                missionNumber = obj.optInt("mission", 1),
                discoveredAreaIndices = disc.ifEmpty { setOf(1) },
                inventory = inv,
                collectedNoteIds = notes,
                litCampfires = fires,
                collectedInteractables = col,
                caveGateUnlocked = obj.optBoolean("gate", false),
                cliffClimbed = obj.optBoolean("climb", false),
                radioRestored = obj.optBoolean("rad", false),
                rescueSignalSent = obj.optBoolean("sig", false),
                secretChamberFound = obj.optBoolean("sec", false),
                templeCarvingsExamined = obj.optBoolean("carv", false),
                collapseTriggered = obj.optBoolean("collTrig", false),
                firstEncounterTriggered = obj.optBoolean("encTrig", false),
                yetiX = obj.optDouble("yx", 0.0).toFloat(),
                yetiZ = obj.optDouble("yz", -124.0).toFloat(),
                yetiState = runCatching { YetiState.valueOf(obj.optString("yState", "SLEEPING")) }.getOrDefault(YetiState.SLEEPING),
                playTimeSeconds = obj.optLong("time", 0L)
            )
        } catch (e: Exception) {
            Log.e("SaveRepository", "Corrupted save payload ignored", e)
            null
        }
    }
}
