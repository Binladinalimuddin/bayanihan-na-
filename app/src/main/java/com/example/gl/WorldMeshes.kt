package com.example.gl

import androidx.compose.ui.graphics.Color
import com.example.game.BarangayKey
import com.example.game.BarangayWorld
import com.example.game.BuildingKind
import com.example.game.CharacterPreset
import com.example.game.NpcId
import com.example.game.PlayerGender
import com.example.game.TreeKind
import com.example.game.WorldBuilding
import com.example.game.WorldTree
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class ChibiRig3D(
    val head: ColorMesh,
    val torso: ColorMesh,
    val leftArm: ColorMesh,
    val rightArm: ColorMesh,
    val leftLeg: ColorMesh,
    val rightLeg: ColorMesh,
    val species: FaceSpecies,
)

class JeepneyMesh3D(
    val body: ColorMesh,
    val primary: Color,
)

object WorldMeshes {

    private fun shade(c: Color, mult: Float): Color = Color(
        red = (c.red * mult).coerceIn(0f, 1f),
        green = (c.green * mult).coerceIn(0f, 1f),
        blue = (c.blue * mult).coerceIn(0f, 1f),
        alpha = c.alpha,
    )

    fun buildStaticIsland(world: BarangayWorld): ColorMesh {
        val mb = MeshBuilder(16384)
        val bk = world.key

        // 1. Thick miniature toy-diorama clay base & cliff skirt
        mb.addBox(0f, -2.1f, -0.5f, 48f, 3.8f, 44f, Color(0xFFB5946B))
        mb.addBox(0f, -0.35f, -0.5f, 47.2f, 0.7f, 43.2f, bk.grassColor)

        // Subtle checkerboard grass patches for cozy Nintendo miniature floor
        for (gx in -18..18 step 6) {
            for (gz in -10..10 step 6) {
                if ((gx + gz) % 12 == 0) {
                    mb.addBox(gx.toFloat(), 0.01f, gz.toFloat(), 5.6f, 0.04f, 5.6f, bk.grassAltColor)
                }
            }
        }

        // 2. Central Plaza cobblestone circle + cute stepping stones
        mb.addCylinder(0f, 0.0f, -0.4f, 6.8f, 6.7f, 0.14f, 20, Color(0xFFEDE2CB))
        mb.addCylinder(0f, 0.0f, -0.4f, 5.8f, 5.8f, 0.16f, 16, Color(0xFFF6EFE0))
        mb.addCylinder(0f, 0.0f, -0.4f, 1.5f, 1.45f, 0.24f, 12, Color(0xFFD5C5A3))
        // Dirt footpath connecting Paradahan to Plaza
        mb.addBox(0f, 0.05f, -8.5f, 4.2f, 0.09f, 12.6f, Color(0xFFE7D3B0))
        for (z in -13..-4 step 2) {
            mb.addCylinder((if (z % 4 == 0) -0.5f else 0.5f), 0.06f, z.toFloat(), 0.55f, 0.52f, 0.08f, 8, Color(0xFFF4EAD6))
        }

        // 3. North Coastal Highway asphalt + yellow dashes + wooden roadside fence
        mb.addBox(0f, 0.06f, -17.6f, 50f, 0.14f, 5.6f, Color(0xFF63707E))
        mb.addBox(0f, 0.09f, -14.7f, 50f, 0.18f, 0.55f, Color(0xFFCBD5E1))
        mb.addBox(0f, 0.09f, -20.5f, 50f, 0.18f, 0.55f, Color(0xFFCBD5E1))
        for (x in -22..22 step 4) {
            mb.addBox(x.toFloat(), 0.14f, -17.6f, 2.1f, 0.03f, 0.22f, Color(0xFFFDE68A))
        }
        // Wooden highway fence segments
        for (x in listOf(-19f, -14f, -9f, -4.6f, 4.6f, 9f, 14f, 19f)) {
            mb.addBox(x, 0.45f, -14.1f, 0.22f, 0.9f, 0.22f, Color(0xFF8C5D34))
        }
        mb.addBox(-11.8f, 0.65f, -14.1f, 15.0f, 0.14f, 0.14f, Color(0xFFB07D4F))
        mb.addBox(-11.8f, 0.35f, -14.1f, 15.0f, 0.12f, 0.12f, Color(0xFFB07D4F))
        mb.addBox(11.8f, 0.65f, -14.1f, 15.0f, 0.14f, 0.14f, Color(0xFFB07D4F))
        mb.addBox(11.8f, 0.35f, -14.1f, 15.0f, 0.12f, 0.12f, Color(0xFFB07D4F))

        // 4. Sandy shoreline rims & deep ocean/creek bed layered cleanly above the grass slab
        for (wz in world.waterZones) {
            val wcx = (wz.minX + wz.maxX) * 0.5f
            val wcz = (wz.minZ + wz.maxZ) * 0.5f
            val wsx = (wz.maxX - wz.minX) + 1.8f
            val wsz = (wz.maxZ - wz.minZ) + 1.8f
            // Soft sandy beach border around the water
            mb.addBox(wcx, 0.015f, wcz, wsx, 0.06f, wsz, bk.shoreColor)
            // Rich deep water bed beneath the translucent water sheet
            mb.addBox(wcx, 0.03f, wcz, wz.maxX - wz.minX, 0.04f, wz.maxZ - wz.minZ, bk.waterDeepColor)
        }

        // 5. All Buildings
        for (b in world.buildings) {
            addBuilding(mb, b)
        }

        // 6. All Trees
        for (tr in world.trees) {
            addTree(mb, tr)
        }

        // 7. Banderitas wooden corner poles
        listOf(-7.8f to -4.2f, 7.8f to -4.2f, -7.8f to 4.6f, 7.8f to 4.6f).forEach { (px, pz) ->
            mb.addCylinder(px, 0f, pz, 0.14f, 0.11f, 4.4f, 8, Color(0xFF7F4F24))
            mb.addSphere(px, 4.48f, pz, 0.18f, latBands = 5, lonBands = 7, color = Color(0xFFFBBF24))
        }

        return mb.build()
    }

    fun buildWaterMesh(world: BarangayWorld): ColorMesh {
        val mb = MeshBuilder(1024)
        val col = world.key.waterColor.copy(alpha = 0.68f)
        val foam = Color.White.copy(alpha = 0.58f)
        for (wz in world.waterZones) {
            val wcx = (wz.minX + wz.maxX) * 0.5f
            val wcz = (wz.minZ + wz.maxZ) * 0.5f
            val wsx = wz.maxX - wz.minX
            val wsz = wz.maxZ - wz.minZ
            mb.addBox(wcx, 0.09f, wcz, wsx, 0.06f, wsz, col)
            // Subtle shoreline seafoam edge strips
            mb.addBox(wcx, 0.125f, wz.minZ + 0.35f, wsx - 0.4f, 0.02f, 0.38f, foam)
            for (fx in (-wsx * 0.35f).toInt()..(wsx * 0.35f).toInt() step 5) {
                mb.addBox(wcx + fx, 0.125f, wcz + (fx % 3) * 0.9f, 1.8f, 0.018f, 0.16f, foam)
            }
        }
        return mb.build()
    }

    fun buildBanderitas(bayanihan: Int): ColorMesh {
        val mb = MeshBuilder(2048)
        val sag = if (bayanihan <= 30) 1.5f else if (bayanihan >= 70) 0.55f else 0.95f
        val colors = if (bayanihan <= 30) {
            listOf(Color(0xFF94A3B8), Color(0xFFCBD5E1), Color(0xFF7C8A99))
        } else {
            listOf(Color(0xFFE63946), Color(0xFFFACC15), Color(0xFF2BB673), Color(0xFF38BDF8), Color(0xFFFF758F))
        }
        val pairs = listOf(
            Vec3(-7.8f, 4.25f, -4.2f) to Vec3(7.8f, 4.25f, -4.2f),
            Vec3(-7.8f, 4.25f, 4.6f) to Vec3(7.8f, 4.25f, 4.6f),
            Vec3(-7.8f, 4.25f, -4.2f) to Vec3(-7.8f, 4.25f, 4.6f),
            Vec3(7.8f, 4.25f, -4.2f) to Vec3(7.8f, 4.25f, 4.6f),
        )
        for ((a, b) in pairs) {
            val segs = 12
            var prev = a
            for (i in 1..segs) {
                val u = i.toFloat() / segs
                val p = Vec3(
                    a.x + (b.x - a.x) * u,
                    a.y + (b.y - a.y) * u - 4f * sag * u * (1f - u),
                    a.z + (b.z - a.z) * u,
                )
                mb.addBeam(prev, p, 0.045f, Color(0xFF475569))
                val c = colors[i % colors.size]
                val tip = Vec3((prev.x + p.x) * 0.5f, (prev.y + p.y) * 0.5f - 0.52f, (prev.z + p.z) * 0.5f)
                mb.tri(prev, p, tip, c)
                mb.tri(p, prev, tip, shade(c, 0.9f))
                prev = p
            }
        }
        return mb.build()
    }

    private fun addBuilding(mb: MeshBuilder, b: WorldBuilding) {
        val x = b.x
        val z = b.z
        val s = b.scale
        when (b.kind) {
            BuildingKind.BAHAY_KUBO -> {
                // Stilts
                listOf(-1.3f, 1.3f).forEach { ox ->
                    listOf(-1.1f, 1.1f).forEach { oz ->
                        mb.addBox(x + ox * s, 0.65f * s, z + oz * s, 0.28f * s, 1.3f * s, 0.28f * s, Color(0xFF7F4F24))
                    }
                }
                // Woven nipa platform & walls
                mb.addBox(x, 1.25f * s, z, 3.3f * s, 0.24f * s, 2.9f * s, Color(0xFF9C6644))
                mb.addBox(x, 2.15f * s, z, 2.8f * s, 1.75f * s, 2.4f * s, Color(0xFFE6C79C))
                // Door & window shutters
                mb.addBox(x - 0.4f * s, 1.95f * s, z + 1.22f * s, 0.72f * s, 1.2f * s, 0.08f * s, Color(0xFF6B4423))
                mb.addBox(x + 0.68f * s, 2.25f * s, z + 1.22f * s, 0.74f * s, 0.66f * s, 0.08f * s, Color(0xFF7DD3FC))
                // Thick pyramidal thatched nipa roof
                mb.addPyramidRoof(x, 2.9f * s, z, 4.3f * s, 3.8f * s, 2.1f * s, Color(0xFFC29558))
                // Bamboo ladder
                mb.addBeam(Vec3(x - 0.5f * s, 0f, z + 1.9f * s), Vec3(x - 0.5f * s, 1.25f * s, z + 1.3f * s), 0.1f * s, Color(0xFF8D5A36))
                mb.addBeam(Vec3(x - 0.1f * s, 0f, z + 1.9f * s), Vec3(x - 0.1f * s, 1.25f * s, z + 1.3f * s), 0.1f * s, Color(0xFF8D5A36))
            }
            BuildingKind.SARI_SARI -> {
                mb.addBox(x, 1.55f * s, z, 3.8f * s, 3.1f * s, 2.9f * s, Color(0xFFFFF8EE))
                mb.addBox(x, 0.62f * s, z, 3.86f * s, 1.24f * s, 2.96f * s, b.primaryColor)
                // Open window counter + colorful snack jars
                mb.addBox(x, 1.85f * s, z + 1.46f * s, 2.4f * s, 1.1f * s, 0.14f * s, Color(0xFF334155))
                mb.addBox(x, 1.26f * s, z + 1.62f * s, 2.8f * s, 0.18f * s, 0.45f * s, Color(0xFFE7D3B0))
                listOf(Color(0xFFE63946), Color(0xFFFBBF24), Color(0xFF38BDF8), Color(0xFF4ADE80)).forEachIndexed { i, c ->
                    mb.addCylinder(x - 0.8f * s + i * 0.52f * s, 1.35f * s, z + 1.58f * s, 0.13f * s, 0.13f * s, 0.36f * s, 6, c)
                }
                // Striped awning roof
                mb.addBox(x, 2.55f * s, z + 1.95f * s, 4.1f * s, 0.22f * s, 1.25f * s, b.primaryColor)
                for (i in -2..2) {
                    if (i % 2 == 0) {
                        mb.addBox(x + i * 0.78f * s, 2.58f * s, z + 1.95f * s, 0.58f * s, 0.24f * s, 1.27f * s, b.accentColor)
                    }
                }
                // Flat cozy parapet roof
                mb.addBox(x, 3.22f * s, z, 4.1f * s, 0.32f * s, 3.2f * s, shade(b.primaryColor, 0.85f))
            }
            BuildingKind.CONCRETE_HOUSE -> {
                mb.addBox(x, 1.55f * s, z, 3.8f * s, 3.1f * s, 3.0f * s, b.primaryColor)
                mb.addBox(x, 0.88f * s, z + 1.52f * s, 0.85f * s, 1.75f * s, 0.12f * s, Color(0xFF7F4F24))
                mb.addBox(x - 1.15f * s, 1.8f * s, z + 1.52f * s, 0.8f * s, 0.72f * s, 0.1f * s, Color(0xFFBAE6FD))
                mb.addBox(x + 1.15f * s, 1.8f * s, z + 1.52f * s, 0.8f * s, 0.72f * s, 0.1f * s, Color(0xFFBAE6FD))
                mb.addGableRoof(x, 3.05f * s, z, 4.35f * s, 3.55f * s, 1.45f * s, b.accentColor)
            }
            BuildingKind.MINI_STALL -> {
                mb.addBox(x, 0.55f * s, z, 2.5f * s, 1.1f * s, 1.4f * s, b.accentColor)
                listOf(-1.1f, 1.1f).forEach { ox ->
                    mb.addBox(x + ox * s, 1.5f * s, z - 0.55f * s, 0.16f * s, 2.0f * s, 0.16f * s, Color(0xFF7F4F24))
                    mb.addBox(x + ox * s, 1.5f * s, z + 0.55f * s, 0.16f * s, 2.0f * s, 0.16f * s, Color(0xFF7F4F24))
                }
                mb.addBox(x, 2.55f * s, z, 2.95f * s, 0.36f * s, 1.85f * s, b.primaryColor)
                listOf(Color(0xFFFBBF24), Color(0xFF4ADE80), Color(0xFFFF758F)).forEachIndexed { i, c ->
                    mb.addSphere(x - 0.65f * s + i * 0.65f * s, 1.25f * s, z + 0.15f * s, 0.2f * s, latBands = 5, lonBands = 7, color = c)
                }
            }
            BuildingKind.FISHBALL_CART -> {
                mb.addBox(x, 0.75f * s, z, 1.8f * s, 0.9f * s, 1.0f * s, b.accentColor)
                mb.addBox(x, 1.95f * s, z, 2.15f * s, 0.2f * s, 1.35f * s, b.primaryColor)
                mb.addCylinder(x - 0.6f * s, 0f, z, 0.28f * s, 0.28f * s, 0.18f * s, 8, Color(0xFF1F2937))
                mb.addCylinder(x + 0.6f * s, 0f, z, 0.28f * s, 0.28f * s, 0.18f * s, 8, Color(0xFF1F2937))
            }
            BuildingKind.BENCH -> {
                mb.addBox(x, 0.5f * s, z, 2.3f * s, 0.16f * s, 0.75f * s, Color(0xFFB07D4F))
                mb.addBox(x, 0.88f * s, z - 0.32f * s, 2.3f * s, 0.52f * s, 0.14f * s, Color(0xFF9C6644))
                mb.addBox(x - 0.9f * s, 0.25f * s, z, 0.18f * s, 0.5f * s, 0.65f * s, Color(0xFF6B4423))
                mb.addBox(x + 0.9f * s, 0.25f * s, z, 0.18f * s, 0.5f * s, 0.65f * s, Color(0xFF6B4423))
            }
            BuildingKind.PARADAHAN_ARCH -> {
                mb.addBox(x - 3.6f * s, 1.85f * s, z, 0.42f * s, 3.7f * s, 0.42f * s, Color(0xFF0EA5A5))
                mb.addBox(x + 3.6f * s, 1.85f * s, z, 0.42f * s, 3.7f * s, 0.42f * s, Color(0xFF0EA5A5))
                mb.addBox(x, 3.8f * s, z, 7.9f * s, 0.75f * s, 0.52f * s, Color(0xFFFBBF24))
                mb.addBox(x, 4.25f * s, z, 7.2f * s, 0.18f * s, 0.44f * s, Color(0xFFEE6C4D))
            }
            BuildingKind.SIGNPOST -> {
                mb.addCylinder(x, 0f, z, 0.12f * s, 0.1f * s, 2.1f * s, 6, Color(0xFF7F4F24))
                mb.addBox(x + 0.35f * s, 1.85f * s, z, 1.6f * s, 0.52f * s, 0.14f * s, b.primaryColor)
            }
            BuildingKind.WOODEN_BRIDGE -> {
                mb.addBox(x, 0.22f * s, z + 0.9f * s, 4.2f * s, 0.26f * s, 4.4f * s, Color(0xFF9C6644))
                for (i in -2..2) {
                    mb.addBox(x, 0.36f * s, z + 0.9f * s + i * 0.8f * s, 4.1f * s, 0.05f * s, 0.62f * s, Color(0xFFB07D4F))
                }
                mb.addBox(x - 1.95f * s, 0.72f * s, z + 0.9f * s, 0.2f * s, 0.75f * s, 4.4f * s, Color(0xFF6B4423))
                mb.addBox(x + 1.95f * s, 0.72f * s, z + 0.9f * s, 0.2f * s, 0.75f * s, 4.4f * s, Color(0xFF6B4423))
            }
            BuildingKind.BANGKA_BOAT -> {
                mb.addBox(x, 0.16f * s, z, 3.2f * s, 0.42f * s, 0.95f * s, Color(0xFFFFFDF7))
                mb.addBox(x, 0.26f * s, z, 3.25f * s, 0.16f * s, 1.0f * s, b.primaryColor)
                // Outrigger bamboo poles
                mb.addBeam(Vec3(x - 0.9f * s, 0.12f * s, z + 1.15f * s), Vec3(x + 0.9f * s, 0.12f * s, z + 1.15f * s), 0.1f * s, Color(0xFFC29558))
                mb.addBeam(Vec3(x - 0.9f * s, 0.12f * s, z - 1.15f * s), Vec3(x + 0.9f * s, 0.12f * s, z - 1.15f * s), 0.1f * s, Color(0xFFC29558))
                mb.addBeam(Vec3(x - 0.6f * s, 0.22f * s, z - 1.15f * s), Vec3(x - 0.6f * s, 0.22f * s, z + 1.15f * s), 0.08f * s, Color(0xFF9C6644))
                mb.addBeam(Vec3(x + 0.6f * s, 0.22f * s, z - 1.15f * s), Vec3(x + 0.6f * s, 0.22f * s, z + 1.15f * s), 0.08f * s, Color(0xFF9C6644))
            }
            BuildingKind.LAMP_POST -> {
                mb.addCylinder(x, 0f, z, 0.11f * s, 0.08f * s, 2.7f * s, 6, Color(0xFF6B4F35))
                mb.addBeam(Vec3(x, 2.65f * s, z), Vec3(x + 0.52f * s, 2.65f * s, z), 0.1f * s, Color(0xFF6B4F35))
                mb.addSphere(x + 0.55f * s, 2.5f * s, z, 0.24f * s, latBands = 6, lonBands = 8, color = Color(0xFFFFF3B0))
            }
        }
    }

    private fun addTree(mb: MeshBuilder, t: WorldTree) {
        val x = t.x
        val z = t.z
        val s = t.scale
        when (t.kind) {
            TreeKind.COCONUT -> {
                val topX = x + t.lean * 1.4f * s
                val topY = 3.8f * s
                mb.addCylinder(x, 0f, z, 0.24f * s, 0.15f * s, topY, 7, Color(0xFF9C6644), leanX = t.lean * 1.4f * s)
                for (i in 0 until 6) {
                    val a = i * (2f * PI.toFloat() / 6f)
                    val tip = Vec3(topX + cos(a) * 1.95f * s, topY - 0.55f * s, z + sin(a) * 1.95f * s)
                    val mid = Vec3(topX + cos(a) * 1.0f * s, topY + 0.35f * s, z + sin(a) * 1.0f * s)
                    mb.addBeam(Vec3(topX, topY, z), mid, 0.28f * s, Color(0xFF3CB371))
                    mb.addBeam(mid, tip, 0.22f * s, Color(0xFF2E9C60))
                }
                mb.addSphere(topX + 0.18f * s, topY - 0.2f * s, z + 0.1f * s, 0.2f * s, latBands = 5, lonBands = 6, color = Color(0xFF7F4F24))
                mb.addSphere(topX - 0.16f * s, topY - 0.25f * s, z - 0.12f * s, 0.18f * s, latBands = 5, lonBands = 6, color = Color(0xFF6B4423))
            }
            TreeKind.MANGO -> {
                mb.addCylinder(x, 0f, z, 0.3f * s, 0.22f * s, 1.85f * s, 7, Color(0xFF8D5A36))
                mb.addSphere(x, 2.55f * s, z, 1.45f * s, 1.2f * s, 1.4f * s, 7, 10, Color(0xFF43A047))
                mb.addSphere(x - 0.65f * s, 2.95f * s, z + 0.4f * s, 0.9f * s, 0.8f * s, 0.9f * s, 6, 8, Color(0xFF66BB6A))
                mb.addSphere(x + 0.72f * s, 2.75f * s, z - 0.3f * s, 0.85f * s, 0.75f * s, 0.85f * s, 6, 8, Color(0xFF81C784))
                if (t.hasMangoes) {
                    listOf(
                        Vec3(x - 0.75f * s, 2.1f * s, z + 0.95f * s),
                        Vec3(x + 0.8f * s, 2.2f * s, z + 0.85f * s),
                        Vec3(x + 0.15f * s, 2.95f * s, z + 1.05f * s),
                    ).forEach { mp ->
                        mb.addSphere(mp.x, mp.y, mp.z, 0.21f * s, 0.24f * s, 0.21f * s, 5, 7, Color(0xFFFBBF24))
                    }
                }
            }
            TreeKind.PINE -> {
                mb.addCylinder(x, 0f, z, 0.24f * s, 0.18f * s, 1.2f * s, 6, Color(0xFF7F4F24))
                mb.addCylinder(x, 0.95f * s, z, 1.45f * s, 0.05f, 1.7f * s, 8, Color(0xFF2E7D5B))
                mb.addCylinder(x, 1.85f * s, z, 1.15f * s, 0.05f, 1.55f * s, 8, Color(0xFF3FA374))
                mb.addCylinder(x, 2.65f * s, z, 0.82f * s, 0.04f, 1.35f * s, 8, Color(0xFF56C18E))
            }
            TreeKind.BAMBOO -> {
                listOf(-0.35f to 0f, 0.25f to 0.25f, 0f to -0.32f).forEachIndexed { idx, (ox, oz) ->
                    mb.addCylinder(x + ox * s, 0f, z + oz * s, 0.12f * s, 0.1f * s, (2.6f + idx * 0.45f) * s, 6, Color(0xFF66BB6A))
                }
            }
            TreeKind.BUSH -> {
                mb.addSphere(x, 0.55f * s, z, 0.82f * s, 0.65f * s, 0.78f * s, 6, 8, t.color)
                mb.addSphere(x + 0.45f * s, 0.48f * s, z + 0.25f * s, 0.55f * s, 0.48f * s, 0.55f * s, 5, 7, shade(t.color, 1.12f))
            }
            TreeKind.FLOWER_POT -> {
                mb.addCylinder(x, 0f, z, 0.28f * s, 0.36f * s, 0.52f * s, 7, Color(0xFFD97757))
                mb.addSphere(x, 0.78f * s, z, 0.42f * s, 0.35f * s, 0.42f * s, 5, 7, Color(0xFF43A047))
                mb.addSphere(x - 0.18f * s, 1.0f * s, z + 0.15f * s, 0.18f * s, latBands = 5, lonBands = 6, color = t.color)
                mb.addSphere(x + 0.18f * s, 0.94f * s, z - 0.1f * s, 0.16f * s, latBands = 5, lonBands = 6, color = t.color)
            }
        }
    }

    /**
     * Builds an adorable chunky 3D Filipino Jeepney facing +X!
     */
    fun buildJeepney(primary: Color, accent: Color, roofColor: Color = Color(0xFFFFF8E1)): JeepneyMesh3D {
        val mb = MeshBuilder(2048)
        // Lower passenger cabin
        mb.addBox(-0.35f, 0.88f, 0f, 3.0f, 0.92f, 1.56f, primary)
        // Iconic colorful stripes
        mb.addBox(-0.35f, 0.95f, 0f, 3.04f, 0.18f, 1.6f, accent)
        mb.addBox(-0.35f, 0.70f, 0f, 3.04f, 0.12f, 1.6f, Color(0xFFE63946))
        // Open side pillars + roof
        listOf(-1.6f, -0.7f, 0.2f, 0.98f).forEach { px ->
            mb.addBox(px, 1.56f, 0.72f, 0.12f, 0.72f, 0.12f, Color.White)
            mb.addBox(px, 1.56f, -0.72f, 0.12f, 0.72f, 0.12f, Color.White)
        }
        // Tinted windshield
        mb.addBox(1.06f, 1.55f, 0f, 0.1f, 0.65f, 1.38f, Color(0xFFBDE8FF))
        // Roof & luggage rack
        mb.addBox(-0.28f, 1.98f, 0f, 3.16f, 0.22f, 1.68f, roofColor)
        mb.addBox(-0.65f, 2.28f, -0.25f, 0.82f, 0.42f, 0.65f, Color(0xFFE63946))
        mb.addBox(0.15f, 2.24f, 0.25f, 0.68f, 0.36f, 0.56f, accent)
        mb.addBox(-1.25f, 2.2f, 0.28f, 0.52f, 0.28f, 0.46f, Color(0xFF38BDF8))
        // Elongated front hood & bumper
        mb.addBox(1.52f, 0.82f, 0f, 0.95f, 0.74f, 1.36f, shade(primary, 1.08f))
        mb.addBox(2.02f, 0.52f, 0f, 0.18f, 0.22f, 1.54f, Color(0xFFE2E8F0))
        // Chrome grille + twin headlights
        mb.addBox(2.0f, 0.82f, 0f, 0.08f, 0.42f, 0.72f, Color(0xFFCBD5E1))
        mb.addSphere(2.02f, 0.86f, 0.5f, 0.13f, latBands = 5, lonBands = 7, color = Color(0xFFFEF08A))
        mb.addSphere(2.02f, 0.86f, -0.5f, 0.13f, latBands = 5, lonBands = 7, color = Color(0xFFFEF08A))
        // Wheels
        listOf(-1.08f, 1.25f).forEach { wx ->
            listOf(0.76f, -0.76f).forEach { wz ->
                mb.addSphere(wx, 0.38f, wz, 0.38f, 0.38f, 0.19f, 6, 10, Color(0xFF1F2937))
                mb.addSphere(wx, 0.38f, wz + (if (wz > 0) 0.12f else -0.12f), 0.18f, 0.18f, 0.1f, 5, 8, Color(0xFFE2E8F0))
            }
        }
        return JeepneyMesh3D(mb.build(), primary)
    }

    fun buildTricycle(primary: Color, roofColor: Color): ColorMesh {
        val mb = MeshBuilder(1024)
        mb.addBox(0f, 0.62f, 0f, 1.5f, 0.68f, 1.25f, primary)
        mb.addBox(-0.1f, 1.18f, 0f, 1.3f, 0.16f, 1.28f, roofColor)
        listOf(-0.6f, 0.55f).forEach { wx ->
            mb.addSphere(wx, 0.28f, 0.62f, 0.28f, 0.28f, 0.14f, 5, 8, Color(0xFF1F2937))
            mb.addSphere(wx, 0.28f, -0.62f, 0.28f, 0.28f, 0.14f, 5, 8, Color(0xFF1F2937))
        }
        return mb.build()
    }

    /**
     * Builds a complete articulated low-poly 3D Chibi player rig!
     */
    fun buildChibiPlayer(preset: CharacterPreset): ChibiRig3D {
        // Head (centered around origin for clean neck pivot)
        val hb = MeshBuilder(1536)
        hb.addSphere(0f, 0f, 0f, 0.58f, 0.54f, 0.54f, 9, 14, preset.skin)
        // Cute round ears
        hb.addSphere(-0.56f, -0.04f, 0f, 0.12f, 0.14f, 0.1f, 5, 7, preset.skin)
        hb.addSphere(0.56f, -0.04f, 0f, 0.12f, 0.14f, 0.1f, 5, 7, preset.skin)
        // Hair cap & styles
        hb.addSphere(0f, 0.14f, -0.08f, 0.62f, 0.48f, 0.56f, 8, 12, preset.hair)
        when (preset.hairStyle) {
            "wavy_long" -> {
                hb.addSphere(0f, -0.26f, -0.34f, 0.58f, 0.48f, 0.28f, 6, 10, preset.hair)
            }
            "twin_buns" -> {
                hb.addSphere(-0.46f, 0.46f, -0.14f, 0.24f, 0.24f, 0.22f, 6, 8, preset.hair)
                hb.addSphere(0.46f, 0.46f, -0.14f, 0.24f, 0.24f, 0.22f, 6, 8, preset.hair)
            }
            "ponytail" -> {
                hb.addSphere(0f, 0.08f, -0.62f, 0.22f, 0.34f, 0.24f, 6, 8, preset.hair)
            }
            "wavy_tousled", "messy_swept" -> {
                hb.addSphere(-0.18f, 0.48f, 0.12f, 0.28f, 0.18f, 0.24f, 5, 8, preset.hair)
                hb.addSphere(0.22f, 0.44f, 0.18f, 0.22f, 0.15f, 0.2f, 5, 8, preset.hair)
            }
        }
        // Accessories
        when (preset.accessory) {
            "hibiscus" -> {
                hb.addSphere(0.46f, 0.32f, 0.25f, 0.16f, 0.16f, 0.1f, 5, 7, Color(0xFFFF4D6D))
                hb.addSphere(0.46f, 0.32f, 0.32f, 0.07f, 0.07f, 0.06f, 4, 6, Color(0xFFFFD166))
            }
            "pearl_clip" -> {
                hb.addSphere(-0.38f, 0.32f, 0.36f, 0.08f, 0.08f, 0.08f, 4, 6, Color.White)
                hb.addSphere(-0.24f, 0.36f, 0.40f, 0.06f, 0.06f, 0.06f, 4, 6, Color(0xFFFDE68A))
            }
            "sunhat" -> {
                hb.addCylinder(0f, 0.38f, 0f, 0.92f, 0.92f, 0.08f, 14, Color(0xFFF3D59B), capBottom = true)
                hb.addCylinder(0f, 0.44f, 0f, 0.56f, 0.46f, 0.38f, 12, Color(0xFFE7BA6B))
                hb.addCylinder(0f, 0.46f, 0f, 0.57f, 0.57f, 0.1f, 12, Color(0xFF38BDF8))
            }
            "bandana" -> {
                hb.addCylinder(0f, 0.22f, 0f, 0.62f, 0.62f, 0.14f, 12, Color(0xFFE63946))
            }
            "glasses" -> {
                hb.addBox(-0.21f, 0.04f, 0.56f, 0.28f, 0.2f, 0.04f, Color(0xFF1E293B))
                hb.addBox(0.21f, 0.04f, 0.56f, 0.28f, 0.2f, 0.04f, Color(0xFF1E293B))
                hb.addBox(0f, 0.06f, 0.56f, 0.18f, 0.04f, 0.04f, Color(0xFF1E293B))
            }
            "sampaguita" -> {
                hb.addSphere(-0.36f, 0.34f, 0.36f, 0.11f, latBands = 5, lonBands = 6, color = Color.White)
                hb.addSphere(-0.22f, 0.4f, 0.36f, 0.11f, latBands = 5, lonBands = 6, color = Color.White)
                hb.addSphere(-0.29f, 0.37f, 0.41f, 0.06f, latBands = 4, lonBands = 6, color = Color(0xFFFDE047))
            }
        }

        // Torso & outfit
        val tb = MeshBuilder(1024)
        if (preset.gender == PlayerGender.BABAE) {
            tb.addCylinder(0f, 0.0f, 0f, 0.48f, 0.3f, 0.44f, 10, preset.bottom, capBottom = true)
            tb.addCylinder(0f, 0.05f, 0f, 0.49f, 0.47f, 0.08f, 10, preset.accent)
        } else {
            tb.addBox(0f, 0.18f, 0f, 0.64f, 0.36f, 0.44f, preset.bottom)
        }
        tb.addCylinder(0f, 0.38f, 0f, 0.34f, 0.32f, 0.52f, 10, preset.top, capTop = true)
        tb.addBox(0f, 0.65f, 0.22f, 0.18f, 0.42f, 0.18f, preset.accent)
        // Crossbody woven bag
        tb.addBeam(Vec3(-0.28f, 0.88f, 0.12f), Vec3(0.32f, 0.36f, -0.18f), 0.08f, shade(preset.bag, 0.78f))
        tb.addBox(0.32f, 0.36f, -0.04f, 0.26f, 0.24f, 0.16f, preset.bag)

        // Arms
        val la = MeshBuilder(256).apply {
            addCylinder(0f, -0.34f, 0f, 0.11f, 0.12f, 0.36f, 7, preset.top, capTop = true)
            addSphere(0f, -0.38f, 0f, 0.11f, latBands = 5, lonBands = 6, color = preset.skin)
        }.build()
        val ra = MeshBuilder(256).apply {
            addCylinder(0f, -0.34f, 0f, 0.11f, 0.12f, 0.36f, 7, preset.top, capTop = true)
            addSphere(0f, -0.38f, 0f, 0.11f, latBands = 5, lonBands = 6, color = preset.skin)
        }.build()

        // Legs + shoes
        val ll = MeshBuilder(256).apply {
            addCylinder(0f, -0.34f, 0f, 0.12f, 0.13f, 0.36f, 7, preset.skin)
            addBox(0f, -0.38f, 0.06f, 0.24f, 0.14f, 0.34f, preset.shoe)
        }.build()
        val rl = MeshBuilder(256).apply {
            addCylinder(0f, -0.34f, 0f, 0.12f, 0.13f, 0.36f, 7, preset.skin)
            addBox(0f, -0.38f, 0.06f, 0.24f, 0.14f, 0.34f, preset.shoe)
        }.build()

        val species = if (preset.gender == PlayerGender.BABAE) FaceSpecies.CHIBI_BABAE else FaceSpecies.CHIBI_LALAKI
        return ChibiRig3D(hb.build(), tb.build(), la, ra, ll, rl, species)
    }

    /**
     * Builds expressive low-poly 3D animal villagers + Pinsan Miguel!
     */
    fun buildNpcRig(id: NpcId): ChibiRig3D {
        return when (id) {
            NpcId.CARDO -> {
                val head = MeshBuilder(1024).apply {
                    addSphere(0f, 0f, 0f, 0.56f, 0.52f, 0.52f, 8, 12, Color(0xFF694F3E))
                    // Curved Tamaraw horns!
                    addBeam(Vec3(-0.34f, 0.34f, 0f), Vec3(-0.78f, 0.62f, -0.05f), 0.16f, Color(0xFF2F2623))
                    addBeam(Vec3(-0.78f, 0.62f, -0.05f), Vec3(-0.68f, 0.96f, 0.02f), 0.11f, Color(0xFF2F2623))
                    addBeam(Vec3(0.34f, 0.34f, 0f), Vec3(0.78f, 0.62f, -0.05f), 0.16f, Color(0xFF2F2623))
                    addBeam(Vec3(0.78f, 0.62f, -0.05f), Vec3(0.68f, 0.96f, 0.02f), 0.11f, Color(0xFF2F2623))
                }.build()
                val torso = MeshBuilder(512).apply {
                    addBox(0f, 0.18f, 0f, 0.7f, 0.38f, 0.5f, Color(0xFF2B303A))
                    addCylinder(0f, 0.36f, 0f, 0.42f, 0.38f, 0.62f, 10, Color(0xFFFFF8E7), capTop = true)
                    addBox(0f, 0.66f, 0.25f, 0.22f, 0.5f, 0.2f, Color(0xFFD97706))
                }.build()
                val arm = MeshBuilder(128).apply {
                    addCylinder(0f, -0.34f, 0f, 0.12f, 0.13f, 0.38f, 6, Color(0xFFFFF8E7), capTop = true)
                    addSphere(0f, -0.38f, 0f, 0.12f, latBands = 5, lonBands = 6, color = Color(0xFF694F3E))
                }.build()
                val leg = MeshBuilder(128).apply {
                    addCylinder(0f, -0.34f, 0f, 0.14f, 0.14f, 0.36f, 6, Color(0xFF2B303A))
                }.build()
                ChibiRig3D(head, torso, arm, arm, leg, leg, FaceSpecies.TAMARAW)
            }
            NpcId.BEBANG -> {
                val head = MeshBuilder(1024).apply {
                    addSphere(0f, 0f, 0f, 0.48f, 0.46f, 0.46f, 8, 12, Color(0xFFFFFDF7))
                    // Red chicken comb
                    addSphere(-0.08f, 0.5f, 0.05f, 0.14f, 0.16f, 0.14f, 5, 6, Color(0xFFE63946))
                    addSphere(0.08f, 0.54f, -0.05f, 0.15f, 0.18f, 0.14f, 5, 6, Color(0xFFE63946))
                    // Cute yellow 3D beak!
                    addCylinder(0f, -0.08f, 0.42f, 0.16f, 0.03f, 0.26f, 6, Color(0xFFF59E0B), leanZ = 0.22f)
                }.build()
                val torso = MeshBuilder(512).apply {
                    addSphere(0f, 0.52f, 0f, 0.54f, 0.5f, 0.48f, 8, 10, Color(0xFFFFFDF7))
                    // Red sari-sari apron
                    addBox(0f, 0.46f, 0.32f, 0.58f, 0.54f, 0.3f, Color(0xFFE63946))
                    addBox(0f, 0.62f, 0.35f, 0.62f, 0.08f, 0.28f, Color(0xFFFDE68A))
                }.build()
                val wing = MeshBuilder(128).apply {
                    addSphere(0f, -0.18f, 0f, 0.12f, 0.28f, 0.22f, 5, 6, Color(0xFFFFF5E1))
                }.build()
                val leg = MeshBuilder(128).apply {
                    addCylinder(0f, -0.32f, 0f, 0.07f, 0.08f, 0.34f, 6, Color(0xFFF59E0B))
                }.build()
                ChibiRig3D(head, torso, wing, wing, leg, leg, FaceSpecies.CHICKEN)
            }
            NpcId.BOGART -> {
                val head = MeshBuilder(1024).apply {
                    addSphere(0f, 0f, 0f, 0.52f, 0.48f, 0.5f, 8, 12, Color(0xFFD19A66))
                    // Floppy askal ears
                    addSphere(-0.54f, -0.04f, 0f, 0.15f, 0.32f, 0.2f, 5, 7, Color(0xFF8C5D34))
                    addSphere(0.54f, -0.04f, 0f, 0.15f, 0.32f, 0.2f, 5, 7, Color(0xFF8C5D34))
                }.build()
                val torso = MeshBuilder(512).apply {
                    addBox(0f, 0.18f, 0f, 0.62f, 0.36f, 0.44f, Color(0xFF475569))
                    addCylinder(0f, 0.36f, 0f, 0.36f, 0.34f, 0.52f, 10, Color(0xFF16A374), capTop = true)
                    // Tail
                    addBeam(Vec3(0f, 0.28f, -0.3f), Vec3(0f, 0.58f, -0.68f), 0.12f, Color(0xFFC28E5C))
                }.build()
                val arm = MeshBuilder(128).apply {
                    addCylinder(0f, -0.32f, 0f, 0.11f, 0.12f, 0.34f, 6, Color(0xFF16A374), capTop = true)
                    addSphere(0f, -0.36f, 0f, 0.11f, latBands = 5, lonBands = 6, color = Color(0xFFD19A66))
                }.build()
                val leg = MeshBuilder(128).apply {
                    addCylinder(0f, -0.32f, 0f, 0.12f, 0.12f, 0.34f, 6, Color(0xFF475569))
                }.build()
                ChibiRig3D(head, torso, arm, arm, leg, leg, FaceSpecies.ASKAL)
            }
            NpcId.MIGUEL -> {
                val head = MeshBuilder(768).apply {
                    addSphere(0f, 0f, 0f, 0.54f, 0.51f, 0.5f, 8, 12, Color(0xFFC98B5E))
                    addSphere(0f, 0.16f, -0.06f, 0.58f, 0.45f, 0.52f, 7, 10, Color(0xFF231815))
                }.build()
                val torso = MeshBuilder(512).apply {
                    addBox(0f, 0.18f, 0f, 0.62f, 0.36f, 0.44f, Color(0xFF334155))
                    addCylinder(0f, 0.36f, 0f, 0.35f, 0.33f, 0.52f, 10, Color(0xFF0EA5A5), capTop = true)
                    addCylinder(0f, 0.58f, 0f, 0.36f, 0.36f, 0.12f, 10, Color(0xFFFDE047))
                }.build()
                val arm = MeshBuilder(128).apply {
                    addCylinder(0f, -0.32f, 0f, 0.11f, 0.12f, 0.34f, 6, Color(0xFF0EA5A5), capTop = true)
                    addSphere(0f, -0.36f, 0f, 0.11f, latBands = 5, lonBands = 6, color = Color(0xFFC98B5E))
                }.build()
                val leg = MeshBuilder(128).apply {
                    addCylinder(0f, -0.32f, 0f, 0.12f, 0.12f, 0.34f, 6, Color(0xFF334155))
                }.build()
                ChibiRig3D(head, torso, arm, arm, leg, leg, FaceSpecies.MIGUEL)
            }
        }
    }

    fun buildMango(): ColorMesh = MeshBuilder(256).apply {
        addSphere(0f, 0.42f, 0f, 0.34f, 0.4f, 0.32f, 6, 8, Color(0xFFFBBF24))
        addSphere(0.14f, 0.8f, 0.05f, 0.15f, 0.08f, 0.1f, 4, 6, Color(0xFF2BB673))
    }.build()

    fun buildTrash(): ColorMesh = MeshBuilder(256).apply {
        addSphere(-0.18f, 0.22f, 0f, 0.26f, 0.22f, 0.24f, 5, 6, Color(0xFFE2E8F0))
        addCylinder(0.24f, 0.0f, 0.1f, 0.12f, 0.12f, 0.38f, 6, Color(0xFFEF4444))
        addSphere(-0.08f, 0.16f, 0.25f, 0.18f, 0.14f, 0.16f, 5, 6, Color(0xFF94A3B8))
    }.build()

    fun buildFishShadow(): ColorMesh = MeshBuilder(256).apply {
        addSphere(0f, 0.06f, 0f, 0.58f, 0.08f, 0.26f, 5, 8, Color(0xFF073652).copy(alpha = 0.72f))
        addCylinder(-0.56f, 0.02f, 0f, 0.25f, 0.04f, 0.08f, 4, Color(0xFF073652).copy(alpha = 0.72f))
    }.build()

    fun buildCloudPuff(): ColorMesh = MeshBuilder(512).apply {
        val white = Color(0xFFFFFDF9).copy(alpha = 0.92f)
        addSphere(0f, 0f, 0f, 1.45f, 0.78f, 0.95f, 6, 8, white)
        addSphere(-1.05f, -0.18f, 0.12f, 0.95f, 0.6f, 0.72f, 5, 7, white)
        addSphere(1.1f, -0.14f, -0.1f, 0.9f, 0.56f, 0.7f, 5, 7, white)
    }.build()

    fun buildUnitSphere(color: Color = Color.White): ColorMesh = MeshBuilder(256).apply {
        addSphere(0f, 0f, 0f, 1f, 1f, 1f, 6, 8, color)
    }.build()

    fun buildIntroBackdrop(key: BarangayKey): ColorMesh {
        val mb = MeshBuilder(4096)
        // Lush road & shoulder
        mb.addBox(0f, -0.15f, 0f, 70f, 0.3f, 6.2f, Color(0xFF5E6B79))
        for (x in -30..30 step 5) {
            mb.addBox(x.toFloat(), 0.02f, 0f, 2.2f, 0.04f, 0.24f, Color(0xFFFDE68A))
        }
        mb.addBox(0f, -0.25f, -12f, 70f, 0.3f, 20f, key.grassColor)
        mb.addBox(0f, -0.25f, 12f, 70f, 0.3f, 20f, key.grassAltColor)
        // Cute rolling miniature hills
        listOf(-18f to 5.5f, -5f to 6.8f, 9f to 5.2f, 22f to 6.4f).forEachIndexed { idx, (hx, hr) ->
            mb.addSphere(hx, -1.2f, -12f - (idx % 2) * 3f, hr, hr * 0.58f, hr * 0.72f, 7, 10, if (idx % 2 == 0) key.grassColor else key.grassAltColor)
        }
        // Scenic swaying palm trees along the highway
        for (x in -24..24 step 8) {
            addTree(mb, WorldTree(TreeKind.COCONUT, x.toFloat(), -4.6f, 1.1f, lean = if (x % 16 == 0) 0.22f else -0.2f))
        }
        return mb.build()
    }

    fun buildCreatorPedestal(grass: Color): ColorMesh {
        val mb = MeshBuilder(1024)
        mb.addCylinder(0f, -0.35f, 0f, 1.55f, 1.55f, 0.35f, 18, Color(0xFFB5946B))
        mb.addCylinder(0f, 0.0f, 0f, 1.5f, 1.48f, 0.14f, 18, grass)
        mb.addCylinder(0f, 0.08f, 0f, 1.15f, 1.12f, 0.08f, 16, Color(0xFFF6EFE0))
        return mb.build()
    }
}
