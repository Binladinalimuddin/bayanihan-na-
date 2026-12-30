package com.example.ui

import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.game.GamePhase
import com.example.game.GameUiState
import com.example.game.NpcEntity
import com.example.game.NpcId
import com.example.game.QuestBadge
import com.example.gl.GLTextureView
import com.example.gl.IslaRenderer
import com.example.gl.ProjectionSnapshot
import com.example.ui.theme.FredokaFontFamily
import com.example.ui.theme.IslaColors
import com.example.ui.theme.JakartaFontFamily
import kotlin.math.roundToInt

/**
 * Full-bleed native OpenGL ES 2.0 3D miniature diorama surface with soft tilt-shift
 * framing and projected floating Compose world tags & fishing line overlay.
 */
@Composable
fun DioramaWorld(
    state: GameUiState,
    onTapWorld: (Float, Float) -> Unit,
    onRotateCreator: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    var projections by remember { mutableStateOf(ProjectionSnapshot()) }

    val renderer = remember {
        IslaRenderer { snapshot ->
            mainHandler.post { projections = snapshot }
        }
    }
    renderer.latestState = state

    val targetSky = when {
        state.phase == GamePhase.INTRO || state.phase == GamePhase.CREATOR -> state.theme.skyColor
        state.bayanihan <= 30 -> lerp(IslaColors.SkyGloomy, state.theme.skyColor, state.bayanihan / 30f)
        state.bayanihan >= 70 -> lerp(state.theme.skyColor, IslaColors.SkyFiesta, (state.bayanihan - 70) / 30f)
        else -> state.theme.skyColor
    }

    var glViewRef by remember { mutableStateOf<GLTextureView?>(null) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, glViewRef) {
        val view = glViewRef
        if (view != null && lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            view.onResume()
        }
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> glViewRef?.onResume()
                Lifecycle.Event.ON_PAUSE -> glViewRef?.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mainHandler.removeCallbacksAndMessages(null)
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        // Real 3D OpenGL ES 2.0 Miniature World hosted on Compose-friendly GLTextureView
        AndroidView(
            factory = { ctx ->
                GLTextureView(ctx).apply {
                    setRenderer(renderer)
                    glViewRef = this
                }
            },
            modifier = Modifier.fillMaxSize(),
        )

        // Touch gesture overlay: spin 3D chibi in CREATOR, tap-to-walk ground unproject in PLAY
        if (state.phase == GamePhase.CREATOR) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures { _, dragAmount ->
                            onRotateCreator(dragAmount * 0.015f)
                        }
                    },
            )
        } else if (state.phase == GamePhase.PLAY) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures { offset ->
                            val hit = renderer.screenToGround(offset.x, offset.y)
                            if (hit != null) {
                                onTapWorld(hit.first, hit.second)
                            }
                        }
                    },
            )
        }

        // Soft Tilt-Shift top & bottom miniature atmosphere bands
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .align(Alignment.TopCenter)
                .background(Brush.verticalGradient(listOf(targetSky.copy(alpha = 0.42f), Color.Transparent))),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .align(Alignment.BottomCenter)
                .background(Brush.verticalGradient(listOf(Color.Transparent, targetSky.copy(alpha = 0.28f)))),
        )

        // Crisp fishing line connecting player rod hand to the 3D bobber
        if (state.phase == GamePhase.PLAY && state.fishing != null) {
            projections.fishingLine?.let { (start, end) ->
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawLine(
                        color = Color.White.copy(alpha = 0.9f),
                        start = Offset(start.x, start.y),
                        end = Offset(end.x, end.y),
                        strokeWidth = 2.6f,
                    )
                }
            }
        }

        // Projected 2D floating world labels driven straight from the 3D camera matrix
        val world = state.world
        if (state.phase == GamePhase.PLAY && world != null) {
            world.npcs.forEach { npc ->
                val proj = projections.npcs[npc.id]
                if (proj != null && proj.visible) {
                    NpcFloatingTag(
                        npc = npc,
                        screenX = proj.sx,
                        screenY = proj.sy,
                        showMiguelShout = npc.id == NpcId.MIGUEL && state.onboarding.miguelShoutVisible,
                        miguelShoutText = state.onboarding.miguelShoutText,
                    )
                }
            }
            world.parkedJeeps.forEach { j ->
                val proj = projections.jeeps[j.key]
                if (proj != null && proj.visible) {
                    Box(
                        modifier = Modifier
                            .offset { IntOffset((proj.sx - 44.dp.toPx()).roundToInt(), (proj.sy - 28.dp.toPx()).roundToInt()) }
                            .shadow(4.dp, RoundedCornerShape(999.dp))
                            .background(Color.White, RoundedCornerShape(999.dp))
                            .border(2.dp, j.primary, RoundedCornerShape(999.dp))
                            .padding(horizontal = 9.dp, vertical = 2.dp),
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = j.key.displayName,
                                fontFamily = FredokaFontFamily,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = IslaColors.TextPrimary,
                            )
                            Text(
                                text = if (j.isCurrent) "Here" else "Sakay · Visit",
                                fontFamily = JakartaFontFamily,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold,
                                color = IslaColors.TextMuted,
                            )
                        }
                    }
                }
            }
            state.interactTarget?.let { target ->
                val proj = projections.interactPrompt
                if (proj != null && proj.visible && state.dialogue == null && state.fishing == null) {
                    Box(
                        modifier = Modifier
                            .offset { IntOffset((proj.sx - 50.dp.toPx()).roundToInt(), (proj.sy - 24.dp.toPx()).roundToInt()) }
                            .shadow(6.dp, RoundedCornerShape(999.dp))
                            .background(IslaColors.DarkPill, RoundedCornerShape(999.dp))
                            .padding(horizontal = 12.dp, vertical = 5.dp),
                    ) {
                        Text(
                            text = target.label,
                            fontFamily = FredokaFontFamily,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NpcFloatingTag(
    npc: NpcEntity,
    screenX: Float,
    screenY: Float,
    showMiguelShout: Boolean,
    miguelShoutText: String,
) {
    val badge = npc.questBadge
    Column(
        modifier = Modifier.offset {
            IntOffset((screenX - 48.dp.toPx()).roundToInt(), (screenY - 46.dp.toPx()).roundToInt())
        },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (showMiguelShout) {
            Row(
                modifier = Modifier
                    .shadow(8.dp, RoundedCornerShape(999.dp))
                    .background(Color.White, RoundedCornerShape(999.dp))
                    .border(2.5.dp, IslaColors.Gold, RoundedCornerShape(999.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .background(Color(0xFFEF4444), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("!", fontFamily = FredokaFontFamily, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                }
                Spacer(Modifier.width(5.dp))
                Text(miguelShoutText, fontFamily = FredokaFontFamily, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = IslaColors.TextPrimary)
            }
            Spacer(Modifier.height(4.dp))
        } else if (npc.gossipText != null) {
            Box(
                modifier = Modifier
                    .shadow(4.dp, RoundedCornerShape(12.dp))
                    .background(Color.White, RoundedCornerShape(12.dp))
                    .padding(horizontal = 8.dp, vertical = 2.dp),
            ) {
                Text(npc.gossipText, fontFamily = FredokaFontFamily, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = IslaColors.TextMuted)
            }
            Spacer(Modifier.height(2.dp))
        } else if (badge != QuestBadge.NONE) {
            val badgeBg = when (badge) {
                QuestBadge.AVAILABLE -> IslaColors.Gold
                QuestBadge.PROGRESS -> Color(0xFF64748B)
                QuestBadge.TURN_IN -> IslaColors.Bayanihan
                QuestBadge.NONE -> Color.Transparent
            }
            val symbol = when (badge) {
                QuestBadge.AVAILABLE -> "!"
                QuestBadge.PROGRESS -> "?"
                QuestBadge.TURN_IN -> "✓"
                QuestBadge.NONE -> ""
            }
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .shadow(4.dp, CircleShape)
                    .background(badgeBg, CircleShape)
                    .border(2.dp, Color.White, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(symbol, fontFamily = FredokaFontFamily, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
            }
            Spacer(Modifier.height(2.dp))
        }

        Column(
            modifier = Modifier
                .shadow(4.dp, RoundedCornerShape(999.dp))
                .background(Color.White.copy(alpha = 0.96f), RoundedCornerShape(999.dp))
                .padding(horizontal = 9.dp, vertical = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = npc.name,
                fontFamily = FredokaFontFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = IslaColors.TextPrimary,
                lineHeight = 12.sp,
            )
            Text(
                text = npc.role,
                fontFamily = JakartaFontFamily,
                fontSize = 8.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = IslaColors.TextMuted,
                lineHeight = 10.sp,
            )
        }
    }
}
