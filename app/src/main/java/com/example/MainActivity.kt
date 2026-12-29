package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ai.ExpeditionAiViewModel
import com.example.ai.configureAppCheck
import com.example.game.ActiveOverlay
import com.example.game.AppScreen
import com.example.game.GameViewModel
import com.example.ui.CreditsOverlay
import com.example.ui.EndingScreen
import com.example.ui.EndingsArchiveOverlay
import com.example.ui.ExpeditionAiOverlay
import com.example.ui.GameplayScreen
import com.example.ui.HowToPlayOverlay
import com.example.ui.InventoryOverlay
import com.example.ui.MainMenuScreen
import com.example.ui.NoteReaderOverlay
import com.example.ui.PauseMenuOverlay
import com.example.ui.SaveLoadOverlay
import com.example.ui.SettingsOverlay
import com.example.ui.WorldMapOverlay
import com.example.ui.theme.YetiHimalayasTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent BEFORE any UI, ViewModels, or Firebase calls
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        setContent {
            YetiHimalayasTheme {
                YetiAppRoot(onExitApp = { finish() })
            }
        }
    }
}

@Composable
private fun YetiAppRoot(
    onExitApp: () -> Unit,
    gameViewModel: GameViewModel = viewModel(),
    aiViewModel: ExpeditionAiViewModel = viewModel()
) {
    val uiState by gameViewModel.uiState.collectAsStateWithLifecycle()
    val aiUiState by aiViewModel.uiState.collectAsStateWithLifecycle()
    val voiceState by gameViewModel.voicePlaybackState.collectAsStateWithLifecycle()

    androidx.compose.runtime.LaunchedEffect(uiState.settings.language) {
        aiViewModel.syncLanguage(uiState.settings.language)
    }

    // System Back button handling across overlays & gameplay
    BackHandler(enabled = uiState.overlay != ActiveOverlay.NONE || uiState.screen != AppScreen.MAIN_MENU) {
        when {
            uiState.overlay != ActiveOverlay.NONE -> gameViewModel.closeOverlay()
            uiState.screen == AppScreen.PLAYING -> gameViewModel.openOverlay(ActiveOverlay.PAUSE)
            uiState.screen == AppScreen.ENDING -> gameViewModel.returnToMainMenu()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        when (uiState.screen) {
            AppScreen.MAIN_MENU -> {
                MainMenuScreen(
                    uiState = uiState,
                    onNewGame = { gameViewModel.startNewGame() },
                    onContinue = { gameViewModel.continueLatestGame() },
                    onSelectDifficulty = { gameViewModel.setDifficulty(it) },
                    onToggleMenuMusic = { gameViewModel.toggleMenuMusic() },
                    onToggleLanguage = { gameViewModel.toggleLanguage() },
                    onOpenOverlay = { gameViewModel.openOverlay(it) },
                    onExitApp = onExitApp
                )
            }

            AppScreen.PLAYING -> {
                GameplayScreen(
                    uiState = uiState,
                    gameViewModel = gameViewModel
                )
            }

            AppScreen.ENDING -> {
                val ending = uiState.activeEnding ?: com.example.game.EndingType.ENDING_A_SURVIVAL
                EndingScreen(
                    ending = ending,
                    uiState = uiState,
                    onRetryCheckpoint = { gameViewModel.restartCheckpoint() },
                    onNewGame = { gameViewModel.startNewGame() },
                    onMainMenu = { gameViewModel.returnToMainMenu() }
                )
            }
        }

        // Active Overlay Layer
        when (uiState.overlay) {
            ActiveOverlay.NONE -> Unit

            ActiveOverlay.PAUSE -> {
                PauseMenuOverlay(
                    lang = uiState.settings.language,
                    onResume = { gameViewModel.closeOverlay() },
                    onRestartCheckpoint = { gameViewModel.restartCheckpoint() },
                    onOpenSaveLoad = { gameViewModel.openOverlay(ActiveOverlay.SAVE_LOAD) },
                    onOpenSettings = { gameViewModel.openOverlay(ActiveOverlay.SETTINGS) },
                    onOpenHowToPlay = { gameViewModel.openOverlay(ActiveOverlay.HOW_TO_PLAY) },
                    onMainMenu = { gameViewModel.returnToMainMenu() }
                )
            }

            ActiveOverlay.INVENTORY -> {
                InventoryOverlay(
                    uiState = uiState,
                    decodedHints = aiUiState.decodedWeaknessHints,
                    onUseItem = { gameViewModel.useInventoryItem(it) },
                    onCombineItems = { a, b -> gameViewModel.combineItems(a, b) },
                    onDropItem = { gameViewModel.dropInventoryItem(it) },
                    onReadNote = { gameViewModel.openNote(it) },
                    onClose = { gameViewModel.closeOverlay() }
                )
            }

            ActiveOverlay.MAP -> {
                WorldMapOverlay(
                    uiState = uiState,
                    onClose = { gameViewModel.closeOverlay() }
                )
            }

            ActiveOverlay.NOTE_READER -> {
                uiState.activeNote?.let { note ->
                    NoteReaderOverlay(
                        note = note,
                        lang = uiState.settings.language,
                        decodedHint = aiUiState.decodedWeaknessHints[note.id],
                        decodeState = aiUiState.journalDecodeState,
                        onDecodeWeakness = { targetNote, targetLang, force ->
                            aiViewModel.decodeJournalWeakness(targetNote, targetLang, force)
                        },
                        onClose = { gameViewModel.closeOverlay() }
                    )
                }
            }

            ActiveOverlay.SETTINGS -> {
                SettingsOverlay(
                    settings = uiState.settings,
                    onUpdate = { gameViewModel.updateSettings(it) },
                    onClose = { gameViewModel.closeOverlay() }
                )
            }

            ActiveOverlay.SAVE_LOAD -> {
                SaveLoadOverlay(
                    uiState = uiState,
                    onSaveSlot = { gameViewModel.saveToSlot(it) },
                    onLoadSlot = { gameViewModel.loadFromSlot(it) },
                    onClose = { gameViewModel.closeOverlay() }
                )
            }

            ActiveOverlay.RADIO_AI -> {
                ExpeditionAiOverlay(
                    aiUiState = aiUiState,
                    gameState = uiState,
                    voiceState = voiceState,
                    onToggleLanguage = { gameViewModel.toggleLanguage() },
                    onSelectChannel = { aiViewModel.selectChannel(it) },
                    onSendMessage = { msg ->
                        aiViewModel.sendMessage(
                            userText = msg,
                            liveTelemetry = gameViewModel.buildLiveAiTelemetry(),
                            language = uiState.settings.language
                        )
                    },
                    onSpeakMessage = { msgId, text, msgLang ->
                        gameViewModel.speakRadioMessage(msgId, text, msgLang)
                    },
                    onStopVoice = { gameViewModel.stopVoicePlayback() },
                    onDismissVoiceError = { gameViewModel.voiceGuide.dismissError() },
                    onClearChat = { aiViewModel.clearConversation(uiState.settings.language) },
                    onDismissError = { aiViewModel.dismissError() },
                    onClose = { gameViewModel.closeOverlay() }
                )
            }

            ActiveOverlay.HOW_TO_PLAY -> {
                HowToPlayOverlay(
                    lang = uiState.settings.language,
                    onClose = { gameViewModel.closeOverlay() }
                )
            }

            ActiveOverlay.ENDINGS_ARCHIVE -> {
                EndingsArchiveOverlay(
                    unlockedEndings = uiState.unlockedEndings,
                    lang = uiState.settings.language,
                    onClose = { gameViewModel.closeOverlay() }
                )
            }

            ActiveOverlay.CREDITS -> {
                CreditsOverlay(
                    lang = uiState.settings.language,
                    onClose = { gameViewModel.closeOverlay() }
                )
            }
        }
    }
}
