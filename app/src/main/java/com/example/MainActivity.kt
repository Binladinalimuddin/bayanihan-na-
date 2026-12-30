package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.RotateLeft
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.game.GamePhase
import com.example.game.GameUiState
import com.example.game.GameViewModel
import com.example.ui.CatchRevealCard
import com.example.ui.CharacterCreatorCard
import com.example.ui.DialogueCard
import com.example.ui.DioramaWorld
import com.example.ui.FishJournalModal
import com.example.ui.FishingHudCard
import com.example.ui.InteractActionButton
import com.example.ui.IntroTitlePill
import com.example.ui.InventoryCard
import com.example.ui.MinimapGlobe
import com.example.ui.StarterQuestCard
import com.example.ui.ToastPill
import com.example.ui.TopActionButtons
import com.example.ui.TopStatusHud
import com.example.ui.VirtualJoystick
import com.example.ui.theme.IslaBayanihanTheme
import com.example.ui.theme.IslaColors

class MainActivity : ComponentActivity() {
    private val viewModel: GameViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            IslaBayanihanTheme {
                val state by viewModel.uiState.collectAsStateWithLifecycle()
                IslaBayanihanApp(
                    state = state,
                    viewModel = viewModel,
                )
            }
        }
    }
}

@Composable
private fun IslaBayanihanApp(
    state: GameUiState,
    viewModel: GameViewModel,
) {
    // Handle Android back button gracefully inside modals/sub-screens
    BackHandler(enabled = state.showJournal || state.fishing != null || state.catchReveal != null || state.phase == GamePhase.CREATOR) {
        when {
            state.showJournal -> viewModel.toggleJournal(false)
            state.catchReveal != null -> viewModel.closeCatchReveal()
            state.fishing != null -> viewModel.cancelFishing()
            state.phase == GamePhase.CREATOR -> viewModel.startIntroDialogue()
        }
    }

    val veilAlpha by animateFloatAsState(
        targetValue = state.transitionAlpha,
        animationSpec = tween(durationMillis = 360),
        label = "veil",
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val compact = maxWidth < 680.dp

        // Full-bleed live OpenGL ES 3D miniature diorama
        DioramaWorld(
            state = state,
            onTapWorld = viewModel::walkToWorldPoint,
            onRotateCreator = viewModel::rotateCreator,
            modifier = Modifier.fillMaxSize(),
        )

        // Safe-area HUD container
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            if (state.phase == GamePhase.INTRO || state.phase == GamePhase.CREATOR) {
                IntroTitlePill(modifier = Modifier.align(Alignment.TopStart))
                TopActionButtons(
                    muted = state.muted,
                    onToggleMute = viewModel::toggleMute,
                    onOpenJournal = { viewModel.toggleJournal(true) },
                    onReset = viewModel::resetProgress,
                    modifier = Modifier.align(Alignment.TopEnd),
                )
            } else if (state.phase == GamePhase.PLAY) {
                // Top Center Status & Bayanihan Meter
                TopStatusHud(
                    state = state,
                    compact = compact,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = if (compact) 48.dp else 0.dp),
                )

                // Top Right Utility Buttons + Orbiting Mini-Planet Globe
                Column(
                    modifier = Modifier.align(Alignment.TopEnd),
                    horizontalAlignment = Alignment.End,
                ) {
                    TopActionButtons(
                        muted = state.muted,
                        onToggleMute = viewModel::toggleMute,
                        onOpenJournal = { viewModel.toggleJournal(true) },
                        onReset = viewModel::resetProgress,
                    )
                    Spacer(Modifier.height(8.dp))
                    MinimapGlobe(
                        world = state.world,
                        playerX = state.playerX,
                        playerZ = state.playerZ,
                        waypoint = state.waypoint,
                        elapsed = state.elapsedTime,
                        globeSize = if (compact) 84.dp else 108.dp,
                    )
                }

                // Top Left Inventory Card + Collapsible Starter Quest Card
                Column(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(top = if (compact) 130.dp else 60.dp),
                ) {
                    InventoryCard(
                        state = state,
                        showLabels = !compact,
                    )
                    if (!state.isVisitor && state.onboarding.questActive && !state.onboarding.questDone) {
                        Spacer(Modifier.height(8.dp))
                        StarterQuestCard(
                            ob = state.onboarding,
                            mangoes = state.mangoes,
                            fishCount = state.fishCount,
                            trashCleaned = state.trashCleaned,
                            onToggleCollapse = viewModel::toggleQuestCollapsed,
                        )
                    }
                }

                // Floating Toast Pill
                ToastPill(
                    message = state.toastMessage,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = if (compact) 128.dp else 60.dp),
                )

                // Virtual Touch Controls (hidden during dialogues/modals)
                if (state.dialogue == null && state.catchReveal == null && !state.showJournal) {
                    if (state.fishing == null) {
                        VirtualJoystick(
                            onMove = viewModel::setJoystick,
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(start = 6.dp, bottom = 8.dp),
                        )
                    }
                    // 3D miniature camera orbit buttons
                    if (state.fishing == null) {
                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 14.dp),
                        ) {
                            Surface(
                                modifier = Modifier
                                    .shadow(6.dp, CircleShape)
                                    .testTag("camera_rotate_left_button"),
                                shape = CircleShape,
                                color = IslaColors.White.copy(alpha = 0.92f),
                            ) {
                                IconButton(onClick = { viewModel.rotateCamera(-0.28f) }) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.RotateLeft,
                                        contentDescription = "Rotate 3D view left",
                                        tint = IslaColors.TextPrimary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                            Spacer(Modifier.size(8.dp))
                            Surface(
                                modifier = Modifier
                                    .shadow(6.dp, CircleShape)
                                    .testTag("camera_rotate_right_button"),
                                shape = CircleShape,
                                color = IslaColors.White.copy(alpha = 0.92f),
                            ) {
                                IconButton(onClick = { viewModel.rotateCamera(0.28f) }) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.RotateRight,
                                        contentDescription = "Rotate 3D view right",
                                        tint = IslaColors.TextPrimary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }
                    }
                    InteractActionButton(
                        ready = state.interactTarget != null,
                        isFishing = state.fishing != null,
                        onClick = viewModel::triggerPrimaryAction,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 6.dp, bottom = 14.dp),
                    )
                }

                // Minimalist Fishing Challenge HUD
                state.fishing?.let { fishing ->
                    FishingHudCard(
                        fishing = fishing,
                        onAction = viewModel::handleFishingAction,
                        onCancel = viewModel::cancelFishing,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 86.dp),
                    )
                }
            }

            // Character Creator Overlay
            AnimatedVisibility(
                visible = state.phase == GamePhase.CREATOR,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(if (compact) Alignment.BottomCenter else Alignment.CenterEnd)
                    .padding(bottom = if (compact) 6.dp else 0.dp, end = if (compact) 0.dp else 12.dp),
            ) {
                CharacterCreatorCard(
                    state = state,
                    onNameChange = viewModel::updatePlayerName,
                    onGenderChange = viewModel::setPlayerGender,
                    onPresetSelect = viewModel::selectPreset,
                    onRotate = viewModel::rotateCreator,
                    onBack = viewModel::startIntroDialogue,
                    onConfirm = viewModel::confirmCharacterCreator,
                )
            }

            // Minimalist Curved White Dialogue Card
            AnimatedVisibility(
                visible = state.dialogue != null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 8.dp),
            ) {
                state.dialogue?.let { dlg ->
                    DialogueCard(dialogue = dlg)
                }
            }

            // Catch Reveal Popup Card
            AnimatedVisibility(
                visible = state.catchReveal != null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 26.dp),
            ) {
                state.catchReveal?.let { caught ->
                    CatchRevealCard(
                        caught = caught,
                        onDismiss = viewModel::closeCatchReveal,
                    )
                }
            }

            // Fish Journal Modal Overlay
            if (state.showJournal) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0x440F172A)),
                    contentAlignment = Alignment.Center,
                ) {
                    FishJournalModal(
                        discoveredIds = state.discoveredFishIds,
                        fishBagCount = state.fishCount,
                        onClose = { viewModel.toggleJournal(false) },
                    )
                }
            }
        }

        // Smooth warm cream scene transition veil
        if (veilAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(IslaColors.CreamVeil.copy(alpha = veilAlpha)),
            )
        }
    }
}
