package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Phishing
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.CaughtFish
import com.example.game.CharacterPreset
import com.example.game.ChoiceStyle
import com.example.game.DialogueState
import com.example.game.FishingStage
import com.example.game.FishingState
import com.example.game.GameCatalog
import com.example.game.GameUiState
import com.example.game.OnboardingState
import com.example.game.PlayerGender
import com.example.ui.theme.FredokaFontFamily
import com.example.ui.theme.IslaColors
import com.example.ui.theme.JakartaFontFamily
import kotlin.math.hypot
import kotlin.math.roundToInt

@Composable
fun IntroTitlePill(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.shadow(8.dp, RoundedCornerShape(999.dp)),
        shape = RoundedCornerShape(999.dp),
        color = IslaColors.White,
    ) {
        Text(
            text = "Isla Bayanihan",
            fontFamily = FredokaFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp,
            color = IslaColors.TextPrimary,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
        )
    }
}

@Composable
fun TopStatusHud(
    state: GameUiState,
    compact: Boolean,
    modifier: Modifier = Modifier,
) {
    val meterPct = state.bayanihan.coerceIn(0, 100)
    val animatedPct by animateFloatAsState(targetValue = meterPct / 100f, animationSpec = spring(), label = "meter")
    val thumbColor = when {
        state.isVisitor -> Color(0xFFD97706)
        meterPct >= 70 -> IslaColors.Bayanihan
        meterPct <= 30 -> IslaColors.Selfish
        else -> IslaColors.Gold
    }

    val brgyPill = @Composable {
        Surface(
            modifier = Modifier.shadow(6.dp, RoundedCornerShape(999.dp)),
            shape = RoundedCornerShape(999.dp),
            color = IslaColors.White,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = state.theme.displayName,
                    fontFamily = FredokaFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    color = IslaColors.TextPrimary,
                    maxLines = 1,
                )
                if (state.isVisitor) {
                    Text("·", color = IslaColors.DotMuted, fontWeight = FontWeight.Bold)
                    Text("Visitor", fontFamily = JakartaFontFamily, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = IslaColors.AmberDark)
                }
                Text("·", color = IslaColors.DotMuted, fontWeight = FontWeight.Bold)
                Text(state.zoneName, fontFamily = JakartaFontFamily, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = IslaColors.TextMuted, maxLines = 1)
                Text("·", color = IslaColors.DotMuted, fontWeight = FontWeight.Bold)
                Text(state.formattedTime, fontFamily = JakartaFontFamily, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = IslaColors.TextMuted, maxLines = 1)
            }
        }
    }

    val meterPill = @Composable {
        Surface(
            modifier = Modifier
                .shadow(6.dp, RoundedCornerShape(999.dp))
                .then(
                    if (state.isVisitor) Modifier.border(1.5.dp, Color(0x47D97706), RoundedCornerShape(999.dp))
                    else Modifier
                ),
            shape = RoundedCornerShape(999.dp),
            color = if (state.isVisitor) IslaColors.AmberSurface else IslaColors.White,
        ) {
            Row(
                modifier = Modifier
                    .widthIn(min = 216.dp, max = 280.dp)
                    .padding(horizontal = 13.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = if (state.isVisitor) "Rival Pride" else "Selfish",
                    fontFamily = JakartaFontFamily,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (state.isVisitor) Color(0xFF9A3412) else IslaColors.Selfish,
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(11.dp)
                        .background(
                            Brush.horizontalGradient(listOf(IslaColors.TrackLeft, IslaColors.TrackMid, IslaColors.TrackRight)),
                            RoundedCornerShape(999.dp),
                        ),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animatedPct.coerceAtLeast(0.04f))
                            .fillMaxHeight()
                            .background(
                                Brush.horizontalGradient(listOf(IslaColors.Selfish, IslaColors.Gold, IslaColors.Bayanihan)),
                                RoundedCornerShape(999.dp),
                            ),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animatedPct.coerceIn(0.06f, 0.96f)),
                        contentAlignment = Alignment.CenterEnd,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(16.dp)
                                .shadow(3.dp, CircleShape)
                                .background(Color.White, CircleShape)
                                .border(3.dp, thumbColor, CircleShape),
                        )
                    }
                }
                Text(
                    text = if (state.isVisitor) "Trade" else "Bayanihan",
                    fontFamily = JakartaFontFamily,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (state.isVisitor) IslaColors.AmberDark else IslaColors.Bayanihan,
                )
                Text(
                    text = "$meterPct%",
                    fontFamily = JakartaFontFamily,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = IslaColors.TextPrimary,
                )
            }
        }
    }

    if (compact) {
        Column(
            modifier = modifier,
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            brgyPill()
            meterPill()
        }
    } else {
        Row(
            modifier = modifier,
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            brgyPill()
            meterPill()
        }
    }
}

@Composable
fun TopActionButtons(
    muted: Boolean,
    onToggleMute: () -> Unit,
    onOpenJournal: () -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            modifier = Modifier
                .shadow(6.dp, CircleShape)
                .testTag("journal_button"),
            shape = CircleShape,
            color = IslaColors.White,
        ) {
            IconButton(onClick = onOpenJournal) {
                Icon(
                    imageVector = Icons.Outlined.MenuBook,
                    contentDescription = "Fish collection journal",
                    tint = IslaColors.Teal,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        Surface(
            modifier = Modifier
                .shadow(6.dp, CircleShape)
                .testTag("reset_button"),
            shape = CircleShape,
            color = IslaColors.White,
        ) {
            IconButton(onClick = onReset) {
                Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = "Restart barangay journey",
                    tint = IslaColors.TextMuted,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        Surface(
            modifier = Modifier
                .shadow(6.dp, CircleShape)
                .testTag("audio_toggle_button"),
            shape = CircleShape,
            color = IslaColors.White,
        ) {
            IconButton(onClick = onToggleMute) {
                Icon(
                    imageVector = if (muted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                    contentDescription = "Toggle sound",
                    tint = IslaColors.TextPrimary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
fun InventoryCard(
    state: GameUiState,
    showLabels: Boolean,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.shadow(6.dp, RoundedCornerShape(22.dp)),
        shape = RoundedCornerShape(22.dp),
        color = IslaColors.White,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            InvRow("🥭", "Mangoes", state.mangoes, showLabels, state.bumpRow == "mango")
            InvRow("🐟", "Fish", state.fishCount, showLabels, state.bumpRow == "fish")
            InvRow("♻️", "Cleaned", state.trashCleaned, showLabels, state.bumpRow == "trash")
            InvRow("🪙", "Coins", state.coins, showLabels, state.bumpRow == "coins", prefix = "₱")
        }
    }
}

@Composable
private fun InvRow(
    icon: String,
    label: String,
    count: Int,
    showLabel: Boolean,
    bumped: Boolean,
    prefix: String = "",
) {
    val scale by animateFloatAsState(if (bumped) 1.18f else 1f, animationSpec = spring(), label = "bump")
    Row(
        modifier = Modifier.scale(scale),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Text(icon, fontSize = 14.sp)
        if (showLabel) {
            Text(label, fontFamily = JakartaFontFamily, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = IslaColors.TextMuted)
        }
        Text(
            text = "$prefix$count",
            fontFamily = FredokaFontFamily,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Bold,
            color = IslaColors.TextPrimary,
        )
    }
}

@Composable
fun StarterQuestCard(
    ob: OnboardingState,
    mangoes: Int,
    fishCount: Int,
    trashCleaned: Int,
    onToggleCollapse: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val gathered = ob.questGathered || mangoes >= 1 || fishCount >= 1
    val trashCur = trashCleaned.coerceAtMost(3)
    val bebangReady = !ob.subBebangDone && trashCur >= 3
    val doneCount = (if (gathered) 1 else 0) + (if (ob.subAmbagDone) 1 else 0) + (if (ob.subBebangDone) 1 else 0) + (if (ob.subCardoDone) 1 else 0)

    Surface(
        modifier = modifier
            .shadow(6.dp, RoundedCornerShape(20.dp))
            .widthIn(min = 166.dp, max = 216.dp)
            .testTag("starter_quest_card"),
        shape = RoundedCornerShape(20.dp),
        color = IslaColors.White,
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleCollapse),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "STARTER QUEST",
                    fontFamily = FredokaFontFamily,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFD97706),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "$doneCount/4",
                        fontFamily = FredokaFontFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = IslaColors.TextMuted,
                    )
                    Icon(
                        imageVector = if (ob.questCollapsed) Icons.Filled.KeyboardArrowDown else Icons.Filled.KeyboardArrowUp,
                        contentDescription = "Toggle quest list",
                        tint = IslaColors.TextMuted,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
            if (!ob.questCollapsed) {
                Spacer(Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    QuestRow("1 Mangga o Isda", if (gathered) "1/1" else "0/1", gathered, false)
                    QuestRow("Ambag o stash", if (ob.subAmbagDone) "1/1" else "0/1", ob.subAmbagDone, false)
                    QuestRow("Aling Bebang · Kalat", if (ob.subBebangDone) "3/3" else if (bebangReady) "Balik!" else "$trashCur/3", ob.subBebangDone, bebangReady)
                    QuestRow("Kap Cardo · Status", if (ob.subCardoDone) "1/1" else "0/1", ob.subCardoDone, false)
                }
                Spacer(Modifier.height(5.dp))
                Text(
                    text = if (ob.debriefPending) "4/4 tapos! Balik kay Miguel" else "Optional: Kuya Bogart",
                    fontFamily = JakartaFontFamily,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (ob.debriefPending) IslaColors.Teal else IslaColors.TextMuted,
                )
            }
        }
    }
}

@Composable
private fun QuestRow(label: String, count: String, done: Boolean, ready: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.weight(1f),
        ) {
            Box(
                modifier = Modifier
                    .size(14.dp)
                    .background(
                        color = when {
                            done -> IslaColors.Bayanihan
                            ready -> Color(0xFFFEF3C7)
                            else -> Color.Transparent
                        },
                        shape = CircleShape,
                    )
                    .border(
                        width = 1.8.dp,
                        color = when {
                            done -> IslaColors.Bayanihan
                            ready -> IslaColors.Gold
                            else -> Color(0xFFCBD5E1)
                        },
                        shape = CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (done) {
                    Icon(Icons.Filled.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(9.dp))
                } else if (ready) {
                    Text("!", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = IslaColors.AmberDark)
                }
            }
            Text(
                text = label,
                fontFamily = JakartaFontFamily,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                color = when {
                    done -> IslaColors.Bayanihan
                    ready -> IslaColors.AmberDark
                    else -> IslaColors.TextPrimary
                },
                textDecoration = if (done) TextDecoration.LineThrough else TextDecoration.None,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = count,
            fontFamily = JakartaFontFamily,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = if (done) IslaColors.Bayanihan else if (ready) IslaColors.AmberDark else IslaColors.TextMuted,
        )
    }
}

@Composable
fun ToastPill(message: String?, modifier: Modifier = Modifier) {
    AnimatedVisibility(
        visible = message != null,
        enter = fadeIn() + scaleIn(initialScale = 0.9f),
        exit = fadeOut() + scaleOut(targetScale = 0.9f),
        modifier = modifier,
    ) {
        Surface(
            modifier = Modifier.shadow(8.dp, RoundedCornerShape(999.dp)),
            shape = RoundedCornerShape(999.dp),
            color = IslaColors.White,
        ) {
            Text(
                text = message.orEmpty(),
                fontFamily = FredokaFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.5.sp,
                color = IslaColors.TextPrimary,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DialogueCard(
    dialogue: DialogueState,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.widthIn(max = 540.dp).fillMaxWidth()) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 14.dp)
                .shadow(16.dp, RoundedCornerShape(30.dp))
                .testTag("dialogue_card"),
            shape = RoundedCornerShape(30.dp),
            color = IslaColors.White,
        ) {
            Column(modifier = Modifier.padding(start = 22.dp, end = 22.dp, top = 26.dp, bottom = 18.dp)) {
                Text(
                    text = dialogue.text,
                    fontFamily = JakartaFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                    lineHeight = 22.sp,
                    color = IslaColors.TextPrimary,
                )
                Spacer(Modifier.height(14.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    dialogue.choices.forEachIndexed { idx, choice ->
                        val bg = when (choice.style) {
                            ChoiceStyle.PRIMARY -> IslaColors.Bayanihan
                            ChoiceStyle.WARM -> IslaColors.Gold
                            ChoiceStyle.SELFISH -> IslaColors.SelfishSurface
                            ChoiceStyle.DARK -> IslaColors.DarkPill
                            ChoiceStyle.DEFAULT -> IslaColors.SoftSurface
                        }
                        val fg = when (choice.style) {
                            ChoiceStyle.PRIMARY, ChoiceStyle.WARM, ChoiceStyle.DARK -> Color.White
                            ChoiceStyle.SELFISH -> IslaColors.SelfishText
                            ChoiceStyle.DEFAULT -> IslaColors.TextPrimary
                        }
                        Button(
                            onClick = choice.onClick,
                            enabled = choice.enabled,
                            shape = RoundedCornerShape(999.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = bg,
                                contentColor = fg,
                                disabledContainerColor = bg.copy(alpha = 0.45f),
                                disabledContentColor = fg.copy(alpha = 0.55f),
                            ),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("dialogue_choice_$idx"),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(choice.label, fontFamily = JakartaFontFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                if (choice.sub != null) {
                                    Text(
                                        text = choice.sub,
                                        fontFamily = JakartaFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.5.sp,
                                        color = fg.copy(alpha = 0.85f),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        // Floating colored speaker badge
        Box(
            modifier = Modifier
                .padding(start = 22.dp)
                .shadow(6.dp, RoundedCornerShape(999.dp))
                .background(dialogue.badgeColor, RoundedCornerShape(999.dp))
                .padding(horizontal = 15.dp, vertical = 6.dp),
        ) {
            Text(
                text = dialogue.speaker,
                fontFamily = FredokaFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                color = Color.White,
            )
        }
    }
}

@Composable
fun CharacterCreatorCard(
    state: GameUiState,
    onNameChange: (String) -> Unit,
    onGenderChange: (PlayerGender) -> Unit,
    onPresetSelect: (String) -> Unit,
    onRotate: (Float) -> Unit,
    onBack: () -> Unit,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val presets = GameCatalog.presetsFor(state.playerGender)
    Box(modifier = modifier.widthIn(max = 420.dp).fillMaxWidth()) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 14.dp)
                .shadow(18.dp, RoundedCornerShape(30.dp))
                .testTag("creator_card"),
            shape = RoundedCornerShape(30.dp),
            color = IslaColors.White,
        ) {
            Column(
                modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 24.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "I-drag para i-ikot ang 3D chibi!",
                        fontFamily = JakartaFontFamily,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = IslaColors.Teal,
                        modifier = Modifier
                            .background(Color(0xFFEBF9F8), RoundedCornerShape(999.dp))
                            .padding(horizontal = 12.dp, vertical = 5.dp),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Surface(
                            shape = CircleShape,
                            color = Color(0xFFF1F5F7),
                            modifier = Modifier.testTag("creator_spin_left"),
                        ) {
                            IconButton(onClick = { onRotate(-0.55f) }) {
                                Text("⟲", fontSize = 16.sp, color = IslaColors.TextPrimary, fontWeight = FontWeight.Bold)
                            }
                        }
                        Surface(
                            shape = CircleShape,
                            color = Color(0xFFF1F5F7),
                            modifier = Modifier.testTag("creator_spin_right"),
                        ) {
                            IconButton(onClick = { onRotate(0.55f) }) {
                                Text("⟳", fontSize = 16.sp, color = IslaColors.TextPrimary, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // Name input
                OutlinedTextField(
                    value = state.playerName,
                    onValueChange = onNameChange,
                    label = { Text("Pangalan", fontFamily = FredokaFontFamily) },
                    singleLine = true,
                    shape = RoundedCornerShape(999.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = IslaColors.Teal,
                        unfocusedBorderColor = IslaColors.SoftBorder,
                        focusedContainerColor = Color.White,
                        unfocusedContainerColor = Color(0xFFF8FBFC),
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("creator_name_input"),
                )

                // Babae / Lalaki toggle
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFFF1F5F7), RoundedCornerShape(999.dp))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    PlayerGender.entries.forEach { g ->
                        val active = state.playerGender == g
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 42.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (active) Color.White else Color.Transparent)
                                .clickable { onGenderChange(g) }
                                .testTag("gender_${g.id}"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = g.label,
                                fontFamily = FredokaFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.5.sp,
                                color = when {
                                    active && g == PlayerGender.BABAE -> Color(0xFFC23B5E)
                                    active && g == PlayerGender.LALAKI -> Color(0xFF0C7EA3)
                                    else -> IslaColors.TextMuted
                                },
                            )
                        }
                    }
                }

                // 4 Ready-Made Preset Chips
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (rowIdx in 0..1) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            presets.drop(rowIdx * 2).take(2).forEach { p ->
                                PresetChip(
                                    preset = p,
                                    selected = p.id == state.playerPresetId,
                                    onClick = { onPresetSelect(p.id) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }

                // Back & Confirm buttons
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onBack,
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF1F5F7), contentColor = IslaColors.TextPrimary),
                        modifier = Modifier.heightIn(min = 48.dp).testTag("creator_back_button"),
                    ) {
                        Text("Back", fontFamily = JakartaFontFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                    Button(
                        onClick = onConfirm,
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = IslaColors.Bayanihan, contentColor = Color.White),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("creator_confirm_button"),
                    ) {
                        Text("Sakay & Baba!", fontFamily = FredokaFontFamily, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    }
                }
            }
        }
        Box(
            modifier = Modifier
                .padding(start = 20.dp)
                .shadow(6.dp, RoundedCornerShape(999.dp))
                .background(IslaColors.Teal, RoundedCornerShape(999.dp))
                .padding(horizontal = 14.dp, vertical = 6.dp),
        ) {
            Text(
                text = "Sakay Check-In · ${state.theme.displayName}",
                fontFamily = FredokaFontFamily,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
            )
        }
    }
}

@Composable
private fun PresetChip(
    preset: CharacterPreset,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(if (selected) Color(0xFFF1FBF6) else Color(0xFFF9FBFC))
            .border(2.dp, if (selected) IslaColors.Bayanihan else Color(0xFFEBF0F3), RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(preset.name, fontFamily = FredokaFontFamily, fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = IslaColors.TextPrimary)
            Row {
                preset.swatches.forEachIndexed { idx, sw ->
                    Box(
                        modifier = Modifier
                            .offset(x = (-idx * 3).dp)
                            .size(11.dp)
                            .background(sw, CircleShape)
                            .border(1.2.dp, Color.White, CircleShape),
                    )
                }
            }
        }
        Text(preset.sub, fontFamily = JakartaFontFamily, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = IslaColors.TextMuted)
    }
}

@Composable
fun VirtualJoystick(
    onMove: (Float, Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    var knobX by remember { mutableStateOf(0f) }
    var knobY by remember { mutableStateOf(0f) }
    val maxR = 28f

    Box(
        modifier = modifier
            .size(100.dp)
            .shadow(8.dp, CircleShape)
            .background(Color.White.copy(alpha = 0.85f), CircleShape)
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { },
                    onDragEnd = {
                        knobX = 0f
                        knobY = 0f
                        onMove(0f, 0f)
                    },
                    onDragCancel = {
                        knobX = 0f
                        knobY = 0f
                        onMove(0f, 0f)
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        var nx = knobX + dragAmount.x * 0.38f
                        var ny = knobY + dragAmount.y * 0.38f
                        val d = hypot(nx, ny)
                        if (d > maxR) {
                            nx = (nx / d) * maxR
                            ny = (ny / d) * maxR
                        }
                        knobX = nx
                        knobY = ny
                        onMove(nx / maxR, ny / maxR)
                    },
                )
            }
            .testTag("virtual_joystick"),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .offset { IntOffset(knobX.dp.toPx().roundToInt(), knobY.dp.toPx().roundToInt()) }
                .size(44.dp)
                .shadow(4.dp, CircleShape)
                .background(Color.White, CircleShape)
                .border(3.dp, IslaColors.Bayanihan, CircleShape),
        )
    }
}

@Composable
fun InteractActionButton(
    ready: Boolean,
    isFishing: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .size(68.dp)
            .shadow(10.dp, CircleShape)
            .clickable(onClick = onClick)
            .testTag("interact_action_button"),
        shape = CircleShape,
        color = when {
            isFishing -> Color(0xFF0EA5A5)
            ready -> IslaColors.Bayanihan
            else -> IslaColors.White
        },
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = if (isFishing) Icons.Filled.Phishing else Icons.Filled.ChatBubble,
                contentDescription = "Interact",
                tint = if (ready || isFishing) Color.White else IslaColors.TextPrimary,
                modifier = Modifier.size(22.dp),
            )
            Text(
                text = if (isFishing) "Hila" else "Act",
                fontFamily = FredokaFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = if (ready || isFishing) Color.White else IslaColors.TextPrimary,
            )
        }
    }
}

@Composable
fun FishingHudCard(
    fishing: FishingState,
    onAction: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .shadow(14.dp, RoundedCornerShape(28.dp))
            .widthIn(min = 264.dp, max = 310.dp)
            .testTag("fishing_hud_card"),
        shape = RoundedCornerShape(28.dp),
        color = IslaColors.White,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = fishing.statusText,
                    fontFamily = FredokaFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = when (fishing.stage) {
                        FishingStage.BITE -> Color(0xFFE63946)
                        FishingStage.REEL -> IslaColors.Teal
                        else -> IslaColors.TextPrimary
                    },
                )
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    repeat(fishing.hitsNeeded) { idx ->
                        Box(
                            modifier = Modifier
                                .size(11.dp)
                                .background(
                                    color = when {
                                        idx < fishing.hits -> IslaColors.Bayanihan
                                        idx < fishing.misses -> IslaColors.Selfish
                                        else -> Color(0xFFE2E8F0)
                                    },
                                    shape = CircleShape,
                                ),
                        )
                    }
                }
            }

            // Timing Track
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(18.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color(0xFFEDF2F7)),
            ) {
                if (fishing.stage == FishingStage.REEL) {
                    val zoneLeft = size.width * fishing.zoneStart
                    val zoneW = size.width * fishing.zoneWidth
                    drawRect(
                        color = IslaColors.Bayanihan,
                        topLeft = Offset(zoneLeft, 0f),
                        size = androidx.compose.ui.geometry.Size(zoneW, size.height),
                    )
                    val mx = size.width * fishing.markerPos
                    drawRect(
                        color = IslaColors.DarkPill,
                        topLeft = Offset(mx - 5f, 0f),
                        size = androidx.compose.ui.geometry.Size(10f, size.height),
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onAction,
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = when (fishing.stage) {
                            FishingStage.BITE -> Color(0xFFE63946)
                            FishingStage.REEL -> IslaColors.Bayanihan
                            else -> IslaColors.Teal
                        },
                        contentColor = Color.White,
                    ),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("fishing_action_button"),
                ) {
                    Text(fishing.actionLabel, fontFamily = FredokaFontFamily, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                }
                Button(
                    onClick = onCancel,
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = IslaColors.SoftSurface, contentColor = IslaColors.TextMuted),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Icon(Icons.Filled.Close, contentDescription = "Cancel fishing", modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
fun CatchRevealCard(
    caught: CaughtFish,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sp = caught.species
    Box(modifier = modifier.widthIn(max = 340.dp).fillMaxWidth()) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp)
                .shadow(20.dp, RoundedCornerShape(30.dp))
                .testTag("catch_reveal_card"),
            shape = RoundedCornerShape(30.dp),
            color = IslaColors.White,
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 22.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 160.dp, height = 84.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Brush.verticalGradient(listOf(Color(0xFFE0F5FF), Color(0xFFBAE6FD)))),
                    contentAlignment = Alignment.Center,
                ) {
                    FishIllustration(sp, modifier = Modifier.size(width = 132.dp, height = 68.dp))
                }
                Text(
                    text = "Nahuli mo: ${sp.name}!",
                    fontFamily = FredokaFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    color = IslaColors.TextPrimary,
                )
                Text(
                    text = "${caught.lengthCm} cm  ·  Trade Value: ₱${sp.value}",
                    fontFamily = JakartaFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.5.sp,
                    color = Color(0xFF0F766E),
                )
                Text(
                    text = sp.quip,
                    fontFamily = JakartaFontFamily,
                    fontSize = 12.5.sp,
                    color = Color(0xFF4B5C6B),
                    textAlign = TextAlign.Center,
                )
                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = IslaColors.Teal, contentColor = Color.White),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("catch_ok_button"),
                ) {
                    Text("Astig!", fontFamily = FredokaFontFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
            }
        }
        Box(
            modifier = Modifier
                .padding(start = 22.dp)
                .shadow(5.dp, RoundedCornerShape(999.dp))
                .background(sp.rarityColor, RoundedCornerShape(999.dp))
                .padding(horizontal = 13.dp, vertical = 4.dp),
        ) {
            Text(sp.rarity.uppercase(), fontFamily = FredokaFontFamily, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
        }
    }
}

@Composable
fun FishJournalModal(
    discoveredIds: Set<String>,
    fishBagCount: Int,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .widthIn(max = 420.dp)
            .fillMaxWidth()
            .shadow(22.dp, RoundedCornerShape(30.dp))
            .testTag("fish_journal_modal"),
        shape = RoundedCornerShape(30.dp),
        color = IslaColors.White,
    ) {
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text("Isda Journal", fontFamily = FredokaFontFamily, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = IslaColors.TextPrimary)
                    Text("${discoveredIds.size}/${GameCatalog.FISH_TYPES.size} caught · $fishBagCount in bag", fontFamily = JakartaFontFamily, fontSize = 12.sp, color = IslaColors.TextMuted)
                }
                IconButton(onClick = onClose) {
                    Icon(Icons.Filled.Close, contentDescription = "Close journal", tint = IslaColors.TextPrimary)
                }
            }
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.heightIn(max = 320.dp),
            ) {
                items(GameCatalog.FISH_TYPES) { sp ->
                    val found = discoveredIds.contains(sp.id)
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .background(if (found) Color(0xFFF0F9FF) else Color(0xFFF8FAFC))
                            .border(1.5.dp, if (found) sp.rarityColor.copy(alpha = 0.45f) else IslaColors.SoftBorder, RoundedCornerShape(18.dp))
                            .padding(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        FishIllustration(
                            species = sp,
                            silhouetteOnly = !found,
                            modifier = Modifier.size(width = 88.dp, height = 44.dp),
                        )
                        Text(
                            text = if (found) sp.name else "???",
                            fontFamily = FredokaFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = if (found) IslaColors.TextPrimary else IslaColors.TextMuted,
                        )
                        Text(
                            text = if (found) "${sp.rarity} · ₱${sp.value}" else sp.habitat.replaceFirstChar { it.uppercase() },
                            fontFamily = JakartaFontFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (found) sp.rarityColor else IslaColors.TextMuted,
                        )
                    }
                }
            }
        }
    }
}
