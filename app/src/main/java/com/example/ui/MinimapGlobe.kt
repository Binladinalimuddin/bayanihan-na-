package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.BarangayWorld
import com.example.game.NpcId
import com.example.game.Waypoint
import com.example.ui.theme.FredokaFontFamily
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun MinimapGlobe(
    world: BarangayWorld?,
    playerX: Float,
    playerZ: Float,
    waypoint: Waypoint,
    elapsed: Float,
    globeSize: Dp = 96.dp,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(globeSize)
            .shadow(10.dp, CircleShape, ambientColor = Color(0x330F172A))
            .background(Color.White, CircleShape)
            .border(2.dp, Color(0xB3BAE6FD), CircleShape)
            .padding(4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier = Modifier
                .size(globeSize - 8.dp)
                .clip(CircleShape)
        ) {
            val w = size.width
            val h = size.height
            val cx = w / 2f
            val cy = h / 2f
            val r = minOf(w, h) / 2f

            // Ocean sphere gradient
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF38BDF8), Color(0xFF0E7AA0), Color(0xFF082F49)),
                    center = Offset(cx - r * 0.25f, cy - r * 0.25f),
                    radius = r * 1.4f,
                ),
                radius = r,
            )

            // Island landmass
            val islandColor = world?.key?.grassColor ?: Color(0xFF96DC8B)
            drawOval(
                color = islandColor,
                topLeft = Offset(cx - r * 0.72f, cy - r * 0.62f),
                size = Size(r * 1.44f, r * 1.15f),
            )
            // Highway strip along north
            drawRect(
                color = Color(0xFF64748B),
                topLeft = Offset(cx - r * 0.72f, cy - r * 0.50f),
                size = Size(r * 1.44f, r * 0.14f),
            )

            fun mapX(wx: Float): Float = cx + (wx / 24f) * (r * 0.75f)
            fun mapZ(wz: Float): Float = cy + (wz / 22f) * (r * 0.72f)

            // NPC dots
            world?.npcs?.forEach { npc ->
                val c = when (npc.id) {
                    NpcId.CARDO -> Color(0xFFD97706)
                    NpcId.BEBANG -> Color(0xFFE63946)
                    NpcId.BOGART -> Color(0xFF16A374)
                    NpcId.MIGUEL -> Color(0xFF0EA5A5)
                }
                drawCircle(c, 3.2.dp.toPx(), Offset(mapX(npc.x), mapZ(npc.z)))
                drawCircle(Color.White, 3.2.dp.toPx(), Offset(mapX(npc.x), mapZ(npc.z)), style = Stroke(1.dp.toPx()))
            }

            // Waypoint beacon
            if (waypoint.active) {
                val pulse = 4.5f + sin(elapsed * 6f) * 1.8f
                drawCircle(
                    color = Color(0xFFFACC15).copy(alpha = 0.65f),
                    radius = pulse.dp.toPx(),
                    center = Offset(mapX(waypoint.x), mapZ(waypoint.z)),
                )
                drawCircle(
                    color = Color(0xFFF59E0B),
                    radius = 3.2.dp.toPx(),
                    center = Offset(mapX(waypoint.x), mapZ(waypoint.z)),
                )
            }

            // Player dot
            val px = mapX(playerX)
            val py = mapZ(playerZ)
            drawCircle(Color.White, 5.dp.toPx(), Offset(px, py))
            drawCircle(Color(0xFF2BB673), 3.4.dp.toPx(), Offset(px, py))

            // Subtle sphere specular glint
            drawCircle(
                color = Color.White.copy(alpha = 0.22f),
                radius = r * 0.26f,
                center = Offset(cx - r * 0.35f, cy - r * 0.35f),
            )
        }

        // Orbiting North indicator badge on the rim
        val orbitR = (globeSize.value / 2f) - 2f
        val angle = -Math.PI / 2.0 + sin(elapsed * 0.2f) * 0.04
        Box(
            modifier = Modifier
                .offset {
                    IntOffset(
                        x = (cos(angle) * orbitR.dp.toPx()).roundToInt(),
                        y = (sin(angle) * orbitR.dp.toPx()).roundToInt(),
                    )
                }
                .size(18.dp)
                .background(Color(0xFFE63946), CircleShape)
                .border(1.5.dp, Color.White, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "N",
                color = Color.White,
                fontFamily = FredokaFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 9.sp,
                lineHeight = 9.sp,
            )
        }
    }
}
