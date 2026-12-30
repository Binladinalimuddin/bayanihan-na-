package com.example.gl

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.example.game.BarangayKey
import com.example.game.GamePhase
import com.example.game.GameUiState
import com.example.game.ItemKind
import com.example.game.NpcId
import com.example.ui.theme.IslaColors
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

data class ProjectedTag(
    val id: String,
    val sx: Float,
    val sy: Float,
    val visible: Boolean,
)

data class ProjectionSnapshot(
    val npcs: Map<NpcId, ProjectedTag> = emptyMap(),
    val jeeps: Map<BarangayKey, ProjectedTag> = emptyMap(),
    val interactPrompt: ProjectedTag? = null,
    val fishingLine: Pair<ScreenPoint, ScreenPoint>? = null,
)

class IslaRenderer(
    private val onProjections: (ProjectionSnapshot) -> Unit,
) : GLSurfaceView.Renderer {

    @Volatile
    var latestState: GameUiState = GameUiState()

    @Volatile
    private var lastVpMatrix = FloatArray(16)
    @Volatile
    private var viewportW = 1
    @Volatile
    private var viewportH = 1

    private lateinit var litShader: LitShaderProgram
    private lateinit var texShader: TexturedShaderProgram
    private val faceAtlas = FaceTextureAtlas()

    private val faceQuads = mutableMapOf<FaceSpecies, TexturedQuad>()
    private lateinit var shadowQuad: TexturedQuad

    private var cachedIntroKey: BarangayKey? = null
    private var cachedPedestalKey: BarangayKey? = null
    private var cachedWorldKey: BarangayKey? = null
    private var islandMesh: ColorMesh? = null
    private var waterMesh: ColorMesh? = null
    private var introBackdrop: ColorMesh? = null
    private var pedestalMesh: ColorMesh? = null

    private var cachedBanderitaState = -1
    private var banderitasMesh: ColorMesh? = null

    private var cachedPresetId: String? = null
    private var playerRig: ChibiRig3D? = null

    private val npcRigs = mutableMapOf<NpcId, ChibiRig3D>()
    private val jeepMeshes = mutableMapOf<BarangayKey, JeepneyMesh3D>()
    private var trafficJeepMesh: JeepneyMesh3D? = null
    private var tricycleMesh: ColorMesh? = null
    private var mangoMesh: ColorMesh? = null
    private var trashMesh: ColorMesh? = null
    private var fishShadowMesh: ColorMesh? = null
    private var cloudMesh: ColorMesh? = null
    private var dotMesh: ColorMesh? = null
    private var bobberMesh: ColorMesh? = null
    private var ringMesh: ColorMesh? = null

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private var frameCounter = 0

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDepthFunc(GLES20.GL_LEQUAL)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)

        litShader = LitShaderProgram()
        texShader = TexturedShaderProgram()
        faceAtlas.initialize()

        faceQuads.clear()
        faceQuads[FaceSpecies.CHIBI_BABAE] = TexturedQuad(0.42f, 0.42f, zOffset = 0.56f)
        faceQuads[FaceSpecies.CHIBI_LALAKI] = TexturedQuad(0.42f, 0.42f, zOffset = 0.56f)
        faceQuads[FaceSpecies.TAMARAW] = TexturedQuad(0.43f, 0.42f, zOffset = 0.54f)
        faceQuads[FaceSpecies.CHICKEN] = TexturedQuad(0.37f, 0.36f, zOffset = 0.48f)
        faceQuads[FaceSpecies.ASKAL] = TexturedQuad(0.40f, 0.40f, zOffset = 0.52f)
        faceQuads[FaceSpecies.MIGUEL] = TexturedQuad(0.41f, 0.40f, zOffset = 0.52f)
        shadowQuad = TexturedQuad(0.75f, 0.75f, zOffset = 0.04f, horizontal = true)

        // Reset lazy mesh caches whenever the GL context is (re)created
        npcRigs.clear()
        jeepMeshes.clear()
        trafficJeepMesh = null
        tricycleMesh = null
        mangoMesh = null
        trashMesh = null
        fishShadowMesh = null
        cloudMesh = null
        dotMesh = null
        bobberMesh = null
        ringMesh = null
        islandMesh = null
        waterMesh = null
        introBackdrop = null
        pedestalMesh = null
        banderitasMesh = null
        playerRig = null

        cachedIntroKey = null
        cachedPedestalKey = null
        cachedWorldKey = null
        cachedPresetId = null
        cachedBanderitaState = -1
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        viewportW = width.coerceAtLeast(1)
        viewportH = height.coerceAtLeast(1)
        GLES20.glViewport(0, 0, viewportW, viewportH)
        val aspect = viewportW.toFloat() / viewportH.toFloat()
        Matrix.perspectiveM(projMatrix, 0, 34f, aspect, 1.0f, 140f)
    }

    private fun ensureCloudMesh() {
        if (cloudMesh == null) cloudMesh = WorldMeshes.buildCloudPuff()
    }

    private fun ensureJeepMesh(key: BarangayKey) {
        if (!jeepMeshes.containsKey(key)) {
            jeepMeshes[key] = WorldMeshes.buildJeepney(key.jeepPrimary, key.jeepAccent)
        }
    }

    private fun ensurePlayerRig(state: GameUiState) {
        if (cachedPresetId != state.playerPresetId || playerRig == null) {
            cachedPresetId = state.playerPresetId
            playerRig = WorldMeshes.buildChibiPlayer(state.playerPreset)
        }
    }

    private fun ensurePlayAssets(state: GameUiState, world: com.example.game.BarangayWorld) {
        if (cachedWorldKey != world.key || islandMesh == null || waterMesh == null) {
            cachedWorldKey = world.key
            islandMesh = WorldMeshes.buildStaticIsland(world)
            waterMesh = WorldMeshes.buildWaterMesh(world)
        }
        val bTier = when {
            state.bayanihan <= 30 -> 0
            state.bayanihan >= 70 -> 2
            else -> 1
        }
        if (cachedBanderitaState != bTier || banderitasMesh == null) {
            cachedBanderitaState = bTier
            banderitasMesh = WorldMeshes.buildBanderitas(state.bayanihan)
        }
        ensurePlayerRig(state)
        if (npcRigs.isEmpty()) {
            NpcId.entries.forEach { npcRigs[it] = WorldMeshes.buildNpcRig(it) }
        }
        BarangayKey.entries.forEach { ensureJeepMesh(it) }
        if (trafficJeepMesh == null) {
            trafficJeepMesh = WorldMeshes.buildJeepney(Color(0xFF38BDF8), Color(0xFFFACC15), Color(0xFFFEF08A))
        }
        if (tricycleMesh == null) tricycleMesh = WorldMeshes.buildTricycle(Color(0xFFEE6C4D), Color(0xFFFEF3C7))
        if (mangoMesh == null) mangoMesh = WorldMeshes.buildMango()
        if (trashMesh == null) trashMesh = WorldMeshes.buildTrash()
        if (fishShadowMesh == null) fishShadowMesh = WorldMeshes.buildFishShadow()
        ensureCloudMesh()
        if (dotMesh == null) dotMesh = WorldMeshes.buildUnitSphere(Color.White)
        if (bobberMesh == null) bobberMesh = WorldMeshes.buildUnitSphere(Color(0xFFEF4444))
        if (ringMesh == null) {
            ringMesh = MeshBuilder(256).apply {
                addCylinder(0f, 0.06f, 0f, 0.65f, 0.65f, 0.06f, 16, Color(0xFF2BB673).copy(alpha = 0.72f))
            }.build()
        }
    }

    override fun onDrawFrame(gl: GL10?) {
        val state = latestState
        val world = state.world
        val t = state.elapsedTime

        // Build ONLY the meshes needed for the currently visible phase!
        when (state.phase) {
            GamePhase.INTRO -> {
                if (cachedIntroKey != state.theme || introBackdrop == null) {
                    cachedIntroKey = state.theme
                    introBackdrop = WorldMeshes.buildIntroBackdrop(state.theme)
                }
                ensureJeepMesh(state.theme)
                ensureCloudMesh()
            }
            GamePhase.CREATOR -> {
                if (cachedPedestalKey != state.theme || pedestalMesh == null) {
                    cachedPedestalKey = state.theme
                    pedestalMesh = WorldMeshes.buildCreatorPedestal(state.theme.grassColor)
                }
                ensurePlayerRig(state)
                ensureCloudMesh()
            }
            else -> {
                if (world != null) {
                    ensurePlayAssets(state, world)
                }
            }
        }

        // Dynamic Bayanihan sky & pastel fog
        val sky = when {
            state.phase == GamePhase.INTRO || state.phase == GamePhase.CREATOR -> state.theme.skyColor
            state.bayanihan <= 30 -> lerp(IslaColors.SkyGloomy, state.theme.skyColor, state.bayanihan / 30f)
            state.bayanihan >= 70 -> lerp(state.theme.skyColor, IslaColors.SkyFiesta, (state.bayanihan - 70) / 30f)
            else -> state.theme.skyColor
        }
        GLES20.glClearColor(sky.red, sky.green, sky.blue, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        // Setup camera for current phase
        when (state.phase) {
            GamePhase.INTRO -> {
                Matrix.setLookAtM(
                    viewMatrix, 0,
                    6.5f, 3.6f, 10.5f,
                    0f, 1.35f, 0f,
                    0f, 1f, 0f,
                )
            }
            GamePhase.CREATOR -> {
                val wide = viewportW > viewportH
                val offsetX = if (wide) 1.25f else 0.0f
                val targetY = if (wide) 1.15f else 0.25f
                val camZ = if (wide) 5.5f else 6.6f
                Matrix.setLookAtM(
                    viewMatrix, 0,
                    offsetX, targetY + 1.05f, camZ,
                    offsetX, targetY + 0.35f, 0f,
                    0f, 1f, 0f,
                )
            }
            else -> {
                // Nintendo miniature tilt-shift 3/4 isometric perspective camera!
                val yawRad = state.cameraYaw.toDouble()
                val dist = 18.8f
                val camOffX = (sin(yawRad) * dist).toFloat()
                val camOffZ = (cos(yawRad) * dist).toFloat()
                Matrix.setLookAtM(
                    viewMatrix, 0,
                    state.camX + camOffX, 13.8f, state.camZ + camOffZ,
                    state.camX, 0.75f, state.camZ - 0.6f,
                    0f, 1f, 0f,
                )
            }
        }

        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)
        System.arraycopy(vpMatrix, 0, lastVpMatrix, 0, 16)

        // Bind lit toy-clay shader uniforms
        GLES20.glUseProgram(litShader.programId)
        GLES20.glUniform3f(litShader.uSunDirLoc, 0.58f, 0.92f, 0.48f)
        GLES20.glUniform3f(litShader.uFogColorLoc, sky.red, sky.green, sky.blue)
        GLES20.glUniform3f(litShader.uSkyHemiLoc, 0.78f, 0.93f, 1.0f)
        GLES20.glUniform3f(litShader.uGroundHemiLoc, 0.76f, 0.65f, 0.50f)
        GLES20.glUniform3f(litShader.uSunColorLoc, 1.0f, 0.95f, 0.82f)
        GLES20.glUniform1f(litShader.uFogDensityLoc, if (state.phase == GamePhase.CREATOR) 0.08f else 0.75f)

        when (state.phase) {
            GamePhase.INTRO -> drawIntroScene(state, t)
            GamePhase.CREATOR -> drawCreatorScene(state, t)
            else -> drawPlayScene(state, t)
        }

        // Send projected 2D coordinates periodically for ultra-smooth floating Compose tags
        if (state.phase == GamePhase.PLAY && world != null && ++frameCounter % 2 == 0) {
            val npcTags = world.npcs.associate { npc ->
                val p = Math3D.projectWorldToScreen(npc.x, 2.55f, npc.z, vpMatrix, viewportW, viewportH)
                npc.id to ProjectedTag(npc.id.name, p.x, p.y, p.visible)
            }
            val jeepTags = world.parkedJeeps.associate { j ->
                val p = Math3D.projectWorldToScreen(j.x, 2.85f, j.z, vpMatrix, viewportW, viewportH)
                j.key to ProjectedTag(j.key.id, p.x, p.y, p.visible)
            }
            val promptTag = state.interactTarget?.let { target ->
                val p = Math3D.projectWorldToScreen(target.x, target.worldY + 0.6f, target.z, vpMatrix, viewportW, viewportH)
                ProjectedTag(target.label, p.x, p.y, p.visible)
            }
            val fishingLine = state.fishing?.let { f ->
                val start = Math3D.projectWorldToScreen(state.playerX, 1.35f, state.playerZ, vpMatrix, viewportW, viewportH)
                val bobY = 0.14f + sin(t * 8f) * (if (f.jerkTimer > 0f) 0.22f else 0.05f)
                val end = Math3D.projectWorldToScreen(f.castX, bobY, f.castZ, vpMatrix, viewportW, viewportH)
                if (start.visible && end.visible) start to end else null
            }
            onProjections(ProjectionSnapshot(npcTags, jeepTags, promptTag, fishingLine))
        }
    }

    private fun drawIntroScene(state: GameUiState, t: Float) {
        val scroll = (t * 8f) % 8f
        introBackdrop?.let {
            drawLitMesh(it, -scroll, 0f, 0f)
        }
        cloudMesh?.let { cm ->
            for (i in 0..3) {
                val cx = (((i * 11f - t * (1.2f + i * 0.2f)) % 44f) + 44f) % 44f - 22f
                drawLitMesh(cm, cx, 5.2f + (i % 2) * 1.1f, -14f - i * 1.6f, scale = 1.1f + (i % 2) * 0.35f)
            }
        }
        jeepMeshes[state.theme]?.let { jm ->
            drawLitMesh(jm.body, state.introJeepX, abs(state.introBounce) * 0.6f, 0f, rotYDeg = 0f, scale = 1.2f)
            drawContactShadow(state.introJeepX, 0f, 2.8f, 1.35f)
        }
    }

    private fun drawCreatorScene(state: GameUiState, t: Float) {
        pedestalMesh?.let { drawLitMesh(it, 0f, 0f, 0f) }
        cloudMesh?.let { cm ->
            drawLitMesh(cm, -2.6f + sin(t * 0.4f) * 0.3f, 2.7f, -4.5f, scale = 0.62f)
            drawLitMesh(cm, 3.0f + cos(t * 0.35f) * 0.3f, 2.4f, -5.0f, scale = 0.55f)
        }
        playerRig?.let { rig ->
            val bob = sin(t * 2.8f) * 0.04f
            val hop = if (state.playerHopTimer > 0f) abs(sin(state.playerHopTimer * 13f)) * 0.55f else 0f
            val yawDeg = Math.toDegrees(state.creatorYaw.toDouble()).toFloat()
            drawChibiRig(
                rig = rig,
                x = 0f,
                y = 0.14f + bob + hop,
                z = 0f,
                rotYDeg = yawDeg,
                scale = 1.08f,
                walkCycle = 0f,
                isMoving = false,
                expression = state.playerExpression,
                blinking = (t % 3.4f) > 3.24f,
                talking = false,
                shadowScale = 1.15f,
            )
        }
    }

    private fun drawPlayScene(state: GameUiState, t: Float) {
        val world = state.world ?: return

        // Static diorama island, buildings, trees, fences, road
        islandMesh?.let { drawLitMesh(it, 0f, 0f, 0f) }
        banderitasMesh?.let { drawLitMesh(it, 0f, 0f, 0f) }

        // Parked Jeepneys at Paradahan
        world.parkedJeeps.forEach { j ->
            jeepMeshes[j.key]?.let { jm ->
                drawLitMesh(jm.body, j.x, 0f, j.z, rotYDeg = 0f, scale = 0.92f)
                drawContactShadow(j.x, j.z, 2.3f, 1.1f)
            }
        }

        // Passing highway traffic
        state.vehicles.forEach { v ->
            val rotY = if (v.speed >= 0) 0f else 180f
            val bounce = abs(sin(t * 14f + v.id)) * 0.05f
            if (v.isTricycle) {
                tricycleMesh?.let { drawLitMesh(it, v.x, bounce, v.z, rotYDeg = rotY, scale = 0.92f) }
                drawContactShadow(v.x, v.z, 1.1f, 0.7f)
            } else {
                trafficJeepMesh?.let { drawLitMesh(it.body, v.x, bounce, v.z, rotYDeg = rotY, scale = 0.88f) }
                drawContactShadow(v.x, v.z, 2.2f, 1.0f)
            }
        }

        // World items (mangoes, trash, swimming fish shadows)
        world.items.filter { it.active }.forEach { it ->
            when (it.kind) {
                ItemKind.MANGO -> {
                    val bob = sin(t * 3.8f + it.x) * 0.14f
                    mangoMesh?.let { m -> drawLitMesh(m, it.x, bob, it.z, rotYDeg = (t * 45f) % 360f) }
                    drawContactShadow(it.x, it.z, 0.55f, 0.55f)
                }
                ItemKind.TRASH -> {
                    trashMesh?.let { tr -> drawLitMesh(tr, it.x, 0f, it.z, rotYDeg = (it.x * 37f) % 360f) }
                    drawContactShadow(it.x, it.z, 0.6f, 0.6f)
                }
                ItemKind.FISH_SPOT -> {
                    fishShadowMesh?.let { fs ->
                        drawLitMesh(fs, it.x, 0.055f, it.z, rotYDeg = Math.toDegrees(it.swimPhase.toDouble()).toFloat())
                    }
                }
            }
        }

        // Translucent animated ocean/creek water surface
        waterMesh?.let {
            val waveY = sin(t * 1.8f) * 0.015f
            drawLitMesh(it, 0f, waveY, 0f)
        }

        // Soft drifting puffy miniature clouds around the island edge
        cloudMesh?.let { cm ->
            for (i in 0..2) {
                val cx = (((i * 18f + t * (0.9f + i * 0.15f)) % 56f) + 56f) % 56f - 28f
                drawLitMesh(cm, cx, 7.6f + (i % 2) * 1.2f, -21f + i * 1.8f, scale = 1.25f)
            }
        }

        // Tap-to-walk pulse ring
        state.targetWalkPos?.let { (tx, tz) ->
            val sc = 0.9f + sin(t * 7f) * 0.15f
            ringMesh?.let { drawLitMesh(it, tx, 0.04f, tz, scale = sc) }
        }

        // Golden waypoint breadcrumb spheres
        if (state.waypoint.active) {
            dotMesh?.let { dm ->
                val gold = Color(0xFFFACC15)
                for (i in 1..8) {
                    val u = i.toFloat() / 9f
                    val bx = state.playerX + (state.waypoint.x - state.playerX) * u
                    val bz = state.playerZ + (state.waypoint.z - state.playerZ) * u
                    val by = 0.35f + sin(t * 5f - i * 0.65f) * 0.14f
                    drawLitMesh(dm, bx, by, bz, scale = 0.22f, tint = gold)
                }
            }
        }

        // Fishing bobber
        state.fishing?.let { f ->
            val bobY = 0.15f + sin(t * 8f) * (if (f.jerkTimer > 0f) 0.22f else 0.05f)
            bobberMesh?.let { drawLitMesh(it, f.castX, bobY, f.castZ, scale = 0.24f) }
        }

        // NPCs with expressive blinking/talking faces & joyful hops
        world.npcs.forEachIndexed { idx, npc ->
            val rig = npcRigs[npc.id] ?: return@forEachIndexed
            val hop = if (npc.hopTimer > 0f) abs(sin(npc.hopTimer * 14f)) * 0.65f else 0f
            val shake = if (npc.shakeTimer > 0f) sin(npc.shakeTimer * 32f) * 0.14f else 0f
            val yaw = Math.toDegrees(kotlin.math.atan2((state.playerX - npc.x).toDouble(), (state.playerZ - npc.z).toDouble())).toFloat()
            val blink = ((t + idx * 1.15f) % 3.9f) > 3.74f
            drawChibiRig(
                rig = rig,
                x = npc.x + shake,
                y = hop,
                z = npc.z,
                rotYDeg = yaw,
                scale = 1.0f,
                walkCycle = 0f,
                isMoving = false,
                expression = npc.expression,
                blinking = blink,
                talking = npc.talkTimer > 0f && (t * 9f).toInt() % 2 == 0,
                shadowScale = 1.0f,
            )
        }

        // Articulated 3D Chibi Player
        playerRig?.let { rig ->
            val hop = if (state.playerHopTimer > 0f) abs(sin(state.playerHopTimer * 12f)) * 0.72f else 0f
            val yaw = Math.toDegrees(state.playerFacing.toDouble()).toFloat()
            val blink = ((t + 0.6f) % 3.5f) > 3.34f
            drawChibiRig(
                rig = rig,
                x = state.playerX,
                y = hop,
                z = state.playerZ,
                rotYDeg = yaw,
                scale = 1.0f,
                walkCycle = state.playerWalkCycle,
                isMoving = state.playerMoving,
                expression = state.playerExpression,
                blinking = blink,
                talking = false,
                shadowScale = 1.0f,
            )
        }

        // Burst particles (real per-particle tint color!)
        dotMesh?.let { dm ->
            state.particles.forEach { p ->
                val s = (p.life / p.maxLife).coerceIn(0.05f, 1f) * 0.18f
                drawLitMesh(dm, p.x, p.y, p.z, scale = s, tint = p.color)
            }
        }
    }

    private fun drawChibiRig(
        rig: ChibiRig3D,
        x: Float,
        y: Float,
        z: Float,
        rotYDeg: Float,
        scale: Float,
        walkCycle: Float,
        isMoving: Boolean,
        expression: com.example.game.Expression,
        blinking: Boolean,
        talking: Boolean,
        shadowScale: Float,
    ) {
        // Grounded soft contact shadow
        drawContactShadow(x, z, 0.92f * shadowScale, 0.92f * shadowScale)

        val bob = if (isMoving) abs(sin(walkCycle)) * 0.12f * scale else 0f
        val swingDeg = if (isMoving) sin(walkCycle) * 32f else 0f
        val baseY = y + 0.36f * scale + bob

        // Torso
        drawLitMesh(rig.torso, x, baseY, z, rotYDeg, scale)

        // Arms & Legs swinging from shoulders/hips
        val rad = Math.toRadians(rotYDeg.toDouble())
        val cosR = cos(rad).toFloat()
        val sinR = sin(rad).toFloat()
        val shoulderX = 0.44f * scale
        val hipX = 0.18f * scale

        drawLitMesh(rig.leftArm, x - cosR * shoulderX, baseY + 0.78f * scale, z + sinR * shoulderX, rotYDeg, scale, rotXDeg = -swingDeg)
        drawLitMesh(rig.rightArm, x + cosR * shoulderX, baseY + 0.78f * scale, z - sinR * shoulderX, rotYDeg, scale, rotXDeg = swingDeg)
        drawLitMesh(rig.leftLeg, x - cosR * hipX, baseY + 0.02f * scale, z + sinR * hipX, rotYDeg, scale, rotXDeg = swingDeg)
        drawLitMesh(rig.rightLeg, x + cosR * hipX, baseY + 0.02f * scale, z - sinR * hipX, rotYDeg, scale, rotXDeg = -swingDeg)

        // Big expressive Chibi Head
        val headY = baseY + 1.38f * scale
        drawLitMesh(rig.head, x, headY, z, rotYDeg, scale)

        // Crisp dynamic expressive face decal mapped right onto front of head!
        val faceTex = faceAtlas.getFaceTexture(rig.species, expression, blinking, talking)
        val quad = faceQuads[rig.species] ?: return
        GLES20.glDepthMask(false)
        drawTexturedQuad(quad, faceTex, x, headY, z, rotYDeg, scale, alpha = 1f)
        GLES20.glDepthMask(true)
    }

    private fun drawLitMesh(
        mesh: ColorMesh,
        x: Float,
        y: Float,
        z: Float,
        rotYDeg: Float = 0f,
        scale: Float = 1f,
        rotXDeg: Float = 0f,
        tint: Color = Color.White,
    ) {
        GLES20.glUseProgram(litShader.programId)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        if (rotYDeg != 0f) Matrix.rotateM(modelMatrix, 0, rotYDeg, 0f, 1f, 0f)
        if (rotXDeg != 0f) Matrix.rotateM(modelMatrix, 0, rotXDeg, 1f, 0f, 0f)
        if (scale != 1f) Matrix.scaleM(modelMatrix, 0, scale, scale, scale)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)

        GLES20.glUniformMatrix4fv(litShader.uModelLoc, 1, false, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(litShader.uMvpLoc, 1, false, mvpMatrix, 0)
        GLES20.glUniform4f(litShader.uTintLoc, tint.red, tint.green, tint.blue, tint.alpha)
        mesh.draw(litShader.aPosLoc, litShader.aNormLoc, litShader.aColorLoc)
    }

    private fun drawTexturedQuad(
        quad: TexturedQuad,
        texId: Int,
        x: Float,
        y: Float,
        z: Float,
        rotYDeg: Float,
        scale: Float,
        alpha: Float,
    ) {
        GLES20.glUseProgram(texShader.programId)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        if (rotYDeg != 0f) Matrix.rotateM(modelMatrix, 0, rotYDeg, 0f, 1f, 0f)
        if (scale != 1f) Matrix.scaleM(modelMatrix, 0, scale, scale, scale)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)

        GLES20.glUniformMatrix4fv(texShader.uMvpLoc, 1, false, mvpMatrix, 0)
        GLES20.glUniform1f(texShader.uAlphaLoc, alpha)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
        GLES20.glUniform1i(texShader.uTexLoc, 0)
        quad.draw(texShader.aPosLoc, texShader.aUvLoc)
    }

    private fun drawContactShadow(x: Float, z: Float, scaleX: Float, scaleZ: Float) {
        GLES20.glDepthMask(false)
        GLES20.glUseProgram(texShader.programId)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, 0.04f, z)
        Matrix.scaleM(modelMatrix, 0, scaleX, 1f, scaleZ)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)

        GLES20.glUniformMatrix4fv(texShader.uMvpLoc, 1, false, mvpMatrix, 0)
        GLES20.glUniform1f(texShader.uAlphaLoc, 0.85f)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, faceAtlas.shadowTexId)
        GLES20.glUniform1i(texShader.uTexLoc, 0)
        shadowQuad.draw(texShader.aPosLoc, texShader.aUvLoc)
        GLES20.glDepthMask(true)
    }

    fun screenToGround(sx: Float, sy: Float): Pair<Float, Float>? =
        Math3D.unprojectToGround(sx, sy, lastVpMatrix, viewportW, viewportH, 0f)
}
