package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.ai.JournalDecodeState
import com.example.ai.YetiWeaknessHint
import com.example.game.AppLanguage
import com.example.game.AreaId
import com.example.game.EndingType
import com.example.game.GameUiState
import com.example.game.ItemType
import com.example.game.LocalizedText
import com.example.game.LoreNote
import com.example.game.WorldData
import com.example.ui.theme.ColdMist
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DeepGlacier
import com.example.ui.theme.EmberOrange
import com.example.ui.theme.FearViolet
import com.example.ui.theme.FrostCard
import com.example.ui.theme.IceAccent
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.ObsidianNight
import com.example.ui.theme.SlateCavern
import com.example.ui.theme.SnowWhite
import com.example.ui.theme.VitalEmerald
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun InventoryOverlay(
    uiState: GameUiState,
    decodedHints: Map<String, YetiWeaknessHint>,
    onUseItem: (ItemType) -> Unit,
    onCombineItems: (ItemType, ItemType) -> Unit,
    onDropItem: (ItemType) -> Unit,
    onReadNote: (LoreNote) -> Unit,
    onClose: () -> Unit
) {
    val lang = uiState.settings.language
    var selectedTab by remember { mutableIntStateOf(0) }
    var combineFirst by remember { mutableStateOf<ItemType?>(null) }
    val totalNotesCount = WorldData.loreNotes.size

    OverlayBackdrop(title = LocalizedText.inventoryTitle(lang), onClose = onClose) {
        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = DeepGlacier,
            contentColor = IceAccent
        ) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("${LocalizedText.tabItems(lang)} (${uiState.inventory.size})") },
                icon = { Icon(Icons.Default.Inventory2, contentDescription = null, modifier = Modifier.size(18.dp)) }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("${LocalizedText.tabNotes(lang)} (${uiState.collectedNotes.size}/$totalNotesCount)") },
                icon = { Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(18.dp)) }
            )
        }

        Spacer(Modifier.height(10.dp))

        if (combineFirst != null && selectedTab == 0) {
            Surface(
                color = EmberOrange.copy(alpha = 0.2f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, EmberOrange),
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = LocalizedText.selectCombineHint(LocalizedText.itemDisplayName(combineFirst!!, lang), lang),
                        style = MaterialTheme.typography.bodyMedium,
                        color = SnowWhite,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(onClick = { combineFirst = null }) {
                        Text(if (lang == AppLanguage.NEPALI) "रद्द" else "CANCEL")
                    }
                }
            }
        }

        if (selectedTab == 0) {
            if (uiState.inventory.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        if (lang == AppLanguage.NEPALI) "झोला पहिरोमा खस्यो — बरफ सुरुङमा अगाडि खोज्नुहोस्।"
                        else "Backpack lost in the fall — recover it in the Ice Tunnel.",
                        color = MutedSteel
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(uiState.inventory, key = { it.type.id }) { entry ->
                        val isCombinable = entry.type in setOf(
                            ItemType.BROKEN_RADIO, ItemType.RADIO_COMP_A, ItemType.RADIO_COMP_B
                        )
                        val selectedForCombine = combineFirst == entry.type
                        Surface(
                            color = if (selectedForCombine) EmberOrange.copy(alpha = 0.16f) else FrostCard,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                1.dp,
                                if (selectedForCombine) EmberOrange else Color.White.copy(alpha = 0.12f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${LocalizedText.itemDisplayName(entry.type, lang)}  ×${entry.quantity}",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = SnowWhite
                                        )
                                        Text(
                                            text = entry.type.category.uppercase(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = IceAccent
                                        )
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(entry.type.description, style = MaterialTheme.typography.bodyMedium, color = ColdMist)
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (entry.type.consumable) {
                                        Button(
                                            onClick = { onUseItem(entry.type) },
                                            modifier = Modifier.height(48.dp).testTag("inv_use_${entry.type.id}"),
                                            colors = ButtonDefaults.buttonColors(containerColor = IceAccent, contentColor = ObsidianNight)
                                        ) {
                                            Text(LocalizedText.useBtn(lang), style = MaterialTheme.typography.labelLarge)
                                        }
                                    }
                                    if (isCombinable) {
                                        OutlinedButton(
                                            onClick = {
                                                if (combineFirst == null) {
                                                    combineFirst = entry.type
                                                } else if (combineFirst == entry.type) {
                                                    combineFirst = null
                                                } else {
                                                    onCombineItems(combineFirst!!, entry.type)
                                                    combineFirst = null
                                                }
                                            },
                                            modifier = Modifier.height(48.dp).testTag("inv_combine_${entry.type.id}"),
                                            border = BorderStroke(1.dp, EmberOrange)
                                        ) {
                                            Icon(Icons.Default.Build, contentDescription = null, tint = EmberOrange, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(LocalizedText.combineBtn(lang), color = EmberOrange)
                                        }
                                    }
                                    if (entry.type.droppable) {
                                        OutlinedButton(
                                            onClick = { onDropItem(entry.type) },
                                            modifier = Modifier.height(48.dp),
                                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f))
                                        ) {
                                            Text(LocalizedText.dropBtn(lang), color = MutedSteel)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            if (uiState.collectedNotes.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        LocalizedText.noNotesYet(lang),
                        color = MutedSteel,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                val collectedJournals = uiState.collectedNotes.count { it.isIceCaveJournal }
                val totalJournals = WorldData.loreNotes.count { it.isIceCaveJournal }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item(key = "journal_progress_header") {
                        Surface(
                            color = DeepGlacier,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, IceAccent.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Default.MenuBook, contentDescription = null, tint = IceAccent, modifier = Modifier.size(16.dp))
                                    Text(
                                        LocalizedText.journalsSectionTitle(collectedJournals, totalJournals, lang),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = IceAccent,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    "AI: ${decodedHints.size}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VitalEmerald,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                    items(uiState.collectedNotes, key = { it.id }) { note ->
                        val hint = decodedHints[note.id]
                        val cardAccent = if (note.isIceCaveJournal) IceAccent else EmberOrange
                        Surface(
                            color = FrostCard,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, cardAccent.copy(alpha = 0.42f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onReadNote(note) }
                                .testTag("note_card_${note.id}")
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                if (note.isIceCaveJournal) {
                                    Surface(
                                        color = IceAccent.copy(alpha = 0.16f),
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = LocalizedText.iceCaveJournalBadge(lang),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = IceAccent,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Text(note.title, style = MaterialTheme.typography.titleMedium, color = cardAccent)
                                Text(
                                    "${note.author} • ${note.date} • ${LocalizedText.areaTitle(note.areaId, lang)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MutedSteel
                                )
                                Text(note.body, style = MaterialTheme.typography.bodyMedium, color = ColdMist, maxLines = 3)
                                if (hint != null) {
                                    Surface(
                                        color = VitalEmerald.copy(alpha = 0.14f),
                                        shape = RoundedCornerShape(8.dp),
                                        border = BorderStroke(0.75.dp, VitalEmerald.copy(alpha = 0.45f)),
                                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = VitalEmerald, modifier = Modifier.size(14.dp))
                                            Text(
                                                text = "${hint.weaknessTitle} — ${hint.recommendedItem}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = VitalEmerald,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun NoteReaderOverlay(
    note: LoreNote,
    lang: AppLanguage,
    decodedHint: YetiWeaknessHint?,
    decodeState: JournalDecodeState,
    onDecodeWeakness: (LoreNote, AppLanguage, Boolean) -> Unit,
    onClose: () -> Unit
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_yeti_cavern_1798458551481)
    } else null

    val isDecodingThis = decodeState is JournalDecodeState.Decoding && decodeState.noteId == note.id
    val decodeError = (decodeState as? JournalDecodeState.Error)?.takeIf { it.noteId == note.id }?.message
    val hasFreshHint = decodedHint != null && decodedHint.language == lang

    // Automatically unlock Yeti Weakness Hint via Gemini AI when reading an Ice Cave Journal
    LaunchedEffect(note.id, lang) {
        if (note.isIceCaveJournal && !hasFreshHint && !isDecodingThis) {
            onDecodeWeakness(note, lang, false)
        }
    }

    OverlayBackdrop(
        title = if (note.isIceCaveJournal) LocalizedText.iceCaveJournalBadge(lang) else LocalizedText.noteReaderHeader(lang),
        onClose = onClose
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            AsyncImage(
                model = R.drawable.img_yeti_cavern_1798458551481,
                contentDescription = "Underground Himalayan cave carvings and footprints",
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(12.dp))
            )
            Surface(
                color = FrostCard,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, (if (note.isIceCaveJournal) IceAccent else EmberOrange).copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (note.isIceCaveJournal && note.caveRegionTag.isNotBlank()) {
                        Text(
                            text = note.caveRegionTag.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = IceAccent,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        note.title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = if (note.isIceCaveJournal) IceAccent else EmberOrange
                    )
                    Text("${note.author} • ${note.date}", style = MaterialTheme.typography.labelMedium, color = MutedSteel)
                    Spacer(Modifier.height(4.dp))
                    Text(note.body, style = MaterialTheme.typography.bodyLarge, color = SnowWhite)
                }
            }

            // Gemini AI — Yeti Weakness Hint Card
            Surface(
                color = DeepGlacier,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(
                    1.2.dp,
                    when {
                        decodedHint != null -> VitalEmerald.copy(alpha = 0.65f)
                        decodeError != null -> DangerRed.copy(alpha = 0.65f)
                        else -> IceAccent.copy(alpha = 0.45f)
                    }
                ),
                modifier = Modifier.fillMaxWidth().testTag("journal_ai_weakness_card")
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = if (decodedHint != null) VitalEmerald else IceAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = LocalizedText.weaknessUnlockedHeader(lang),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (decodedHint != null) VitalEmerald else IceAccent,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    when {
                        isDecodingThis -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.padding(vertical = 6.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.2.dp,
                                    color = IceAccent
                                )
                                Text(
                                    text = LocalizedText.decodingWeaknessLabel(lang),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = ColdMist
                                )
                            }
                        }
                        decodeError != null -> {
                            Text(text = decodeError, style = MaterialTheme.typography.bodyMedium, color = DangerRed)
                            OutlinedButton(
                                onClick = { onDecodeWeakness(note, lang, true) },
                                modifier = Modifier.height(48.dp).testTag("journal_retry_decode_button"),
                                border = BorderStroke(1.dp, EmberOrange)
                            ) {
                                Text(LocalizedText.retryDecodeBtn(lang), color = EmberOrange)
                            }
                        }
                        decodedHint != null -> {
                            Text(
                                text = decodedHint.weaknessTitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = SnowWhite,
                                fontWeight = FontWeight.Bold
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    LocalizedText.weaknessCountermeasureLabel(lang),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VitalEmerald
                                )
                                Text(
                                    decodedHint.tacticalHint,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = ColdMist
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Default.Warning, contentDescription = null, tint = EmberOrange, modifier = Modifier.size(16.dp))
                                Column {
                                    Text(
                                        LocalizedText.weaknessDangerLabel(lang),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = EmberOrange
                                    )
                                    Text(
                                        decodedHint.dangerWarning,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = SnowWhite.copy(alpha = 0.9f)
                                    )
                                }
                            }
                            Surface(
                                color = VitalEmerald.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(0.75.dp, VitalEmerald.copy(alpha = 0.45f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Default.Shield, contentDescription = null, tint = VitalEmerald, modifier = Modifier.size(16.dp))
                                    Text(
                                        text = "${LocalizedText.weaknessGearLabel(lang)}: ${decodedHint.recommendedItem}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = VitalEmerald,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            if (!hasFreshHint) {
                                OutlinedButton(
                                    onClick = { onDecodeWeakness(note, lang, true) },
                                    modifier = Modifier.height(48.dp).testTag("journal_translate_hint_button"),
                                    border = BorderStroke(1.dp, IceAccent.copy(alpha = 0.6f))
                                ) {
                                    Text(LocalizedText.decodeWeaknessBtn(lang), color = IceAccent)
                                }
                            }
                        }
                        else -> {
                            Button(
                                onClick = { onDecodeWeakness(note, lang, false) },
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("journal_decode_weakness_button"),
                                colors = ButtonDefaults.buttonColors(containerColor = VitalEmerald, contentColor = ObsidianNight)
                            ) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(LocalizedText.decodeWeaknessBtn(lang), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            Button(
                onClick = onClose,
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("note_reader_close_button"),
                colors = ButtonDefaults.buttonColors(containerColor = IceAccent, contentColor = ObsidianNight)
            ) {
                Text(LocalizedText.closeLabel(lang), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
fun WorldMapOverlay(
    uiState: GameUiState,
    onClose: () -> Unit
) {
    val lang = uiState.settings.language
    OverlayBackdrop(title = LocalizedText.mapTitle(lang), onClose = onClose) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    LocalizedText.mapSubtitle(uiState.discoveredAreas.size, lang),
                    style = MaterialTheme.typography.labelMedium,
                    color = IceAccent
                )
                Text(
                    LocalizedText.areaTitle(uiState.currentArea, lang),
                    style = MaterialTheme.typography.labelMedium,
                    color = EmberOrange
                )
            }

            // Fog-of-War Interactive Map Canvas of all 9 Connected Zones
            Surface(
                color = ObsidianNight,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, IceAccent.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                Canvas(modifier = Modifier.fillMaxSize().padding(18.dp)) {
                    // Map world X in [-30..25], Z in [-296..18] onto Canvas (North = Top!)
                    fun mapX(wx: Float): Float = ((wx + 30f) / 56f) * size.width
                    fun mapY(wz: Float): Float = ((wz + 296f) / 314f) * size.height

                    // Draw walkable zones (fogged if undiscovered)
                    for (zone in WorldData.walkableZones) {
                        val discovered = zone.areaId in uiState.discoveredAreas
                        val left = mapX(zone.minX)
                        val right = mapX(zone.maxX)
                        val top = mapY(zone.minZ)
                        val bottom = mapY(zone.maxZ)
                        val fillColor = when {
                            !discovered -> Color(0xFF101822)
                            zone.areaId == uiState.currentArea -> IceAccent.copy(alpha = 0.35f)
                            zone.areaId.isOutdoor -> Color(0xFF28435E)
                            else -> Color(0xFF1E2D3D)
                        }
                        drawRoundRect(
                            color = fillColor,
                            topLeft = Offset(left, top),
                            size = Size((right - left).coerceAtLeast(4f), (bottom - top).coerceAtLeast(4f)),
                            cornerRadius = CornerRadius(6f, 6f)
                        )
                        drawRoundRect(
                            color = if (discovered) IceAccent.copy(alpha = 0.6f) else Color.White.copy(alpha = 0.08f),
                            topLeft = Offset(left, top),
                            size = Size((right - left).coerceAtLeast(4f), (bottom - top).coerceAtLeast(4f)),
                            cornerRadius = CornerRadius(6f, 6f),
                            style = Stroke(width = 1.6f)
                        )
                    }

                    // Draw lit campfires
                    for (spot in WorldData.campfires) {
                        if (spot.areaId in uiState.discoveredAreas) {
                            drawCircle(
                                color = if (spot.id in uiState.litCampfires) EmberOrange else MutedSteel,
                                radius = 7f,
                                center = Offset(mapX(spot.x), mapY(spot.z))
                            )
                        }
                    }

                    // Draw Rescue Beacon at Hidden Mountain Exit
                    if (AreaId.HIDDEN_EXIT in uiState.discoveredAreas || uiState.currentMission.number >= 7) {
                        drawCircle(
                            color = VitalEmerald,
                            radius = 9f,
                            center = Offset(mapX(0f), mapY(-288.5f)),
                            style = Stroke(width = 3f)
                        )
                    }

                    // Draw Player Marker + Facing Vector
                    val px = mapX(uiState.playerX)
                    val py = mapY(uiState.playerZ)
                    val yawRad = uiState.playerYawDeg * PI.toFloat() / 180f
                    val tip = Offset(px + sin(yawRad) * 18f, py - cos(yawRad) * 18f)
                    drawLine(color = SnowWhite, start = Offset(px, py), end = tip, strokeWidth = 3.5f)
                    drawCircle(color = IceAccent, radius = 8f, center = Offset(px, py))
                    drawCircle(color = SnowWhite, radius = 4f, center = Offset(px, py))
                }
            }

            // Legend & Zone Checklist
            Surface(
                color = DeepGlacier,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        if (lang == AppLanguage.NEPALI) "उत्तर (↑) = निकास" else "NORTH (↑) = EXIT",
                        style = MaterialTheme.typography.labelSmall,
                        color = IceAccent
                    )
                    Text(
                        if (lang == AppLanguage.NEPALI) "● तपाईं" else "● YOU",
                        style = MaterialTheme.typography.labelSmall,
                        color = SnowWhite
                    )
                    Text(
                        if (lang == AppLanguage.NEPALI) "● आगो" else "● CAMPFIRE",
                        style = MaterialTheme.typography.labelSmall,
                        color = EmberOrange
                    )
                    Text(
                        if (lang == AppLanguage.NEPALI) "○ उद्धार" else "○ RESCUE",
                        style = MaterialTheme.typography.labelSmall,
                        color = VitalEmerald
                    )
                }
            }
        }
    }
}

@Composable
fun EndingScreen(
    ending: EndingType,
    uiState: GameUiState,
    onRetryCheckpoint: () -> Unit,
    onNewGame: () -> Unit,
    onMainMenu: () -> Unit
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_himalayan_menu_1798458551441)
    } else null

    val accent = when (ending) {
        EndingType.ENDING_A_SURVIVAL -> IceAccent
        EndingType.ENDING_B_LOST -> DangerRed
        EndingType.ENDING_C_DISCOVERY -> EmberOrange
        EndingType.ENDING_D_SECRET -> FearViolet
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianNight)
    ) {
        AsyncImage(
            model = if (ending == EndingType.ENDING_D_SECRET || ending == EndingType.ENDING_C_DISCOVERY) {
                R.drawable.img_yeti_cavern_1798458551481
            } else {
                R.drawable.img_himalayan_menu_1798458551441
            },
            contentDescription = "Ending backdrop",
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(ObsidianNight.copy(alpha = 0.72f), ObsidianNight.copy(alpha = 0.94f))
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            val lang = uiState.settings.language
            Column(
                modifier = Modifier.widthIn(max = 560.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(ending.subtitle.uppercase(), style = MaterialTheme.typography.labelLarge, color = accent)
                Text(
                    LocalizedText.endingTitle(ending, lang),
                    style = MaterialTheme.typography.displayMedium,
                    color = SnowWhite,
                    textAlign = TextAlign.Center
                )

                Surface(
                    color = DeepGlacier.copy(alpha = 0.88f),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.2.dp, accent.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = LocalizedText.endingSummary(ending, lang),
                        style = MaterialTheme.typography.bodyLarge,
                        color = ColdMist,
                        modifier = Modifier.padding(18.dp)
                    )
                }

                // Expedition Summary Stats
                Surface(
                    color = SlateCavern.copy(alpha = 0.8f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        StatBadge(LocalizedText.endingStatAreas(lang), "${uiState.discoveredAreas.size}/9")
                        StatBadge(LocalizedText.endingStatNotes(lang), "${uiState.collectedNotes.size}/${WorldData.loreNotes.size}")
                        StatBadge(LocalizedText.endingStatTime(lang), "${uiState.playTimeSeconds / 60}m ${uiState.playTimeSeconds % 60}s")
                        StatBadge(LocalizedText.menuEndingsLabel(lang), "${uiState.unlockedEndings.size}/4")
                    }
                }

                Spacer(Modifier.height(6.dp))

                if (ending == EndingType.ENDING_B_LOST) {
                    Button(
                        onClick = onRetryCheckpoint,
                        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("ending_retry_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = EmberOrange, contentColor = ObsidianNight)
                    ) {
                        Icon(Icons.Default.RestartAlt, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(LocalizedText.endingRetryBtn(lang), style = MaterialTheme.typography.labelLarge)
                    }
                }

                Button(
                    onClick = onNewGame,
                    modifier = Modifier.fillMaxWidth().height(52.dp).testTag("ending_new_game_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = IceAccent, contentColor = ObsidianNight)
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(LocalizedText.menuNewGameLabel(lang), style = MaterialTheme.typography.labelLarge)
                }

                OutlinedButton(
                    onClick = onMainMenu,
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("ending_main_menu_button"),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f))
                ) {
                    Text(LocalizedText.pauseMainMenu(lang), color = SnowWhite)
                }
            }
        }
    }
}

@Composable
private fun StatBadge(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleMedium, color = SnowWhite, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MutedSteel)
    }
}

@Composable
fun OverlayBackdrop(
    title: String,
    onClose: () -> Unit,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianNight.copy(alpha = 0.93f))
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .padding(horizontal = 18.dp, vertical = 14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, style = MaterialTheme.typography.headlineLarge, color = SnowWhite)
                IconButton(onClick = onClose, modifier = Modifier.testTag("overlay_close_button")) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = SnowWhite)
                }
            }
            Spacer(Modifier.height(10.dp))
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                Column(modifier = Modifier.fillMaxSize()) {
                    content()
                }
            }
        }
    }
}
