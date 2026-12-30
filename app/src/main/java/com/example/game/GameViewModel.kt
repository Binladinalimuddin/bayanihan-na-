package com.example.game

import android.app.Application
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

class GameViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = GameRepository(application)
    val sound = SoundEngine()

    private val _uiState = MutableStateFlow(GameUiState())
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    private var joystickX = 0f
    private var joystickY = 0f
    private var stepTimer = 0f
    private var toastToken = 0
    private var bumpToken = 0
    private var gossipTimer = 3.5f
    private var lastBandState = "normal"

    init {
        val saved = repository.load()
        sound.muted = saved.muted
        _uiState.update {
            it.copy(
                playerName = saved.playerName,
                playerGender = saved.playerGender,
                playerPresetId = saved.playerPresetId,
                homeTheme = saved.homeTheme,
                theme = saved.homeTheme,
                mangoes = saved.mangoes,
                coins = saved.coins,
                trashCleaned = saved.trashCleaned,
                discoveredFishIds = saved.discoveredFishIds,
                muted = saved.muted,
                barangayMeters = saved.meters,
                bayanihan = saved.meters[saved.homeTheme] ?: 50,
                world = WorldBuilder.buildWorld(saved.homeTheme, saved.homeTheme),
                vehicles = WorldBuilder.initialVehicles(),
            )
        }
        startIntroDialogue()
        startGameLoop()
    }

    private fun startGameLoop() {
        viewModelScope.launch {
            var lastTime = System.nanoTime()
            while (true) {
                delay(16L)
                val now = System.nanoTime()
                val dt = ((now - lastTime) / 1_000_000_000f).coerceIn(0.004f, 0.05f)
                lastTime = now
                tick(dt)
            }
        }
    }

    private fun tick(dt: Float) {
        val cur = _uiState.value
        val nextElapsed = cur.elapsedTime + dt

        // Passing vehicles keep the world alive in all phases
        val updatedVehicles = cur.vehicles.map { v ->
            var nx = v.x + v.speed * dt
            if (nx > 27f) nx = -27f
            if (nx < -27f) nx = 27f
            v.copy(x = nx)
        }

        // Update particles
        val updatedParticles = cur.particles.mapNotNull { p ->
            val nl = p.life - dt
            if (nl <= 0f) null
            else p.copy(
                x = p.x + p.vx * dt,
                y = p.y + p.vy * dt,
                z = p.z + p.vz * dt,
                vy = p.vy - 9.8f * dt,
                life = nl,
            )
        }

        if (cur.phase == GamePhase.INTRO || cur.phase == GamePhase.CREATOR) {
            val nextHop = (cur.playerHopTimer - dt).coerceAtLeast(0f)
            val nextExpr = if (cur.playerHopTimer > 0f && nextHop <= 0f && cur.playerExpression == Expression.JOY) {
                Expression.HAPPY
            } else {
                cur.playerExpression
            }
            _uiState.update {
                it.copy(
                    elapsedTime = nextElapsed,
                    introJeepX = sin(nextElapsed * 0.45f) * 0.25f,
                    introBounce = sin(nextElapsed * 14f) * 0.045f,
                    playerHopTimer = nextHop,
                    playerExpression = nextExpr,
                    vehicles = updatedVehicles,
                    particles = updatedParticles,
                )
            }
            return
        }

        if (cur.phase != GamePhase.PLAY || cur.world == null) {
            _uiState.update {
                it.copy(
                    elapsedTime = nextElapsed,
                    vehicles = updatedVehicles,
                    particles = updatedParticles,
                )
            }
            return
        }

        // Ticking barangay clock (1 real sec = 1 game min)
        val nextClock = (cur.clockMinutes + dt * 1.0f) % (24f * 60f)

        // Player movement (blocked when dialogue, catch reveal, journal, or fishing is active)
        val inputLocked = cur.dialogue != null || cur.catchReveal != null || cur.showJournal || cur.fishing != null
        var px = cur.playerX
        var pz = cur.playerZ
        var pFacing = cur.playerFacing
        var pMoving = false
        var pWalk = cur.playerWalkCycle
        var walkTarget = cur.targetWalkPos

        if (!inputLocked) {
            val rawX = joystickX
            val rawZ = joystickY
            val yawCos = cos(cur.cameraYaw)
            val yawSin = sin(cur.cameraYaw)
            var moveX = rawX * yawCos + rawZ * yawSin
            var moveZ = -rawX * yawSin + rawZ * yawCos
            if (hypot(moveX, moveZ) > 0.12f) {
                walkTarget = null
            } else if (walkTarget != null) {
                val dx = walkTarget.first - px
                val dz = walkTarget.second - pz
                val d = hypot(dx, dz)
                if (d < 0.45f) {
                    walkTarget = null
                } else {
                    moveX = dx / d
                    moveZ = dz / d
                }
            }
            val mag = hypot(moveX, moveZ)
            if (mag > 0.12f) {
                val clamped = mag.coerceAtMost(1f)
                val nx = moveX / mag
                val nz = moveZ / mag
                val speed = 6.2f * clamped
                val candX = (px + nx * speed * dt).coerceIn(WorldBuilder.WORLD_MIN_X, WorldBuilder.WORLD_MAX_X)
                val candZ = (pz + nz * speed * dt).coerceIn(WorldBuilder.WORLD_MIN_Z, WorldBuilder.WORLD_MAX_Z)
                val resolved = resolveCollisions(cur.world, candX, candZ, px, pz)
                px = resolved.first
                pz = resolved.second
                pFacing = atan2(nx, nz)
                pMoving = true
                pWalk += dt * 11f * clamped
                stepTimer -= dt
                if (stepTimer <= 0f) {
                    stepTimer = 0.34f
                    sound.step()
                }
            }
        }

        val pHop = (cur.playerHopTimer - dt).coerceAtLeast(0f)
        val pExpr = if (cur.playerHopTimer <= 0f && cur.playerExpression == Expression.JOY && cur.catchReveal == null) {
            Expression.HAPPY
        } else {
            cur.playerExpression
        }

        // Update fishing mini-game state machine
        var nextFishing = cur.fishing
        if (nextFishing != null) {
            nextFishing = tickFishing(nextFishing, dt)
        }

        // Update world items (respawns + swimming fish)
        val updatedItems = cur.world.items.map { item ->
            if (!item.active) {
                val nr = item.respawnTimer - dt
                if (nr <= 0f) {
                    item.copy(active = true, respawnTimer = 0f, x = item.baseX, z = item.baseZ, fleeing = false)
                } else {
                    item.copy(respawnTimer = nr)
                }
            } else if (item.kind == ItemKind.FISH_SPOT) {
                if (item.fleeing) {
                    val ft = item.fleeTimer - dt
                    if (ft <= 0f) {
                        item.copy(active = false, fleeing = false, fleeTimer = 0f, respawnTimer = 9f)
                    } else {
                        item.copy(x = item.x + item.fleeVx * dt, z = item.z + item.fleeVz * dt, fleeTimer = ft)
                    }
                } else {
                    val ph = item.swimPhase + dt * 0.9f
                    item.copy(
                        swimPhase = ph,
                        x = item.baseX + sin(ph) * 0.85f,
                        z = item.baseZ + cos(ph * 0.7f) * 0.45f,
                    )
                }
            } else {
                item
            }
        }

        // Update NPCs (animations, quest badges, gossip bubbles at low Bayanihan)
        gossipTimer -= dt
        val triggerGossip = gossipTimer <= 0f
        if (triggerGossip) gossipTimer = 4.2f
        val updatedNpcs = cur.world.npcs.map { npc ->
            val qBadge = computeNpcBadge(npc.id, cur)
            var gText = npc.gossipText
            var gAlpha = (npc.gossipAlpha - dt * 0.45f).coerceAtLeast(0f)
            if (triggerGossip && npc.id != NpcId.MIGUEL && cur.bayanihan <= 35 && Random.nextFloat() < 0.6f) {
                gText = listOf("...", "!?", "tsk", "hmph").random()
                gAlpha = 1.2f
            } else if (triggerGossip && npc.id != NpcId.MIGUEL && cur.bayanihan >= 75 && Random.nextFloat() < 0.4f) {
                gText = listOf("♪", "♥", "yay!").random()
                gAlpha = 1.0f
            }
            npc.copy(
                hopTimer = (npc.hopTimer - dt).coerceAtLeast(0f),
                shakeTimer = (npc.shakeTimer - dt).coerceAtLeast(0f),
                talkTimer = (npc.talkTimer - dt).coerceAtLeast(0f),
                questBadge = qBadge,
                gossipText = if (gAlpha > 0f) gText else null,
                gossipAlpha = gAlpha,
            )
        }

        val updatedWorld = cur.world.copy(items = updatedItems, npcs = updatedNpcs)
        val interactTarget = if (inputLocked) null else findBestInteractTarget(updatedWorld, px, pz)
        val zoneName = WorldBuilder.detectZoneName(cur.theme, px, pz)

        // Smooth camera follow
        val camX = cur.camX + (px - cur.camX) * (dt * 5.2f).coerceAtMost(1f)
        val camZ = cur.camZ + ((pz + 1.2f) - cur.camZ) * (dt * 5.2f).coerceAtMost(1f)

        _uiState.update {
            it.copy(
                elapsedTime = nextElapsed,
                clockMinutes = nextClock,
                playerX = px,
                playerZ = pz,
                playerFacing = pFacing,
                playerMoving = pMoving,
                playerWalkCycle = pWalk,
                playerHopTimer = pHop,
                playerExpression = pExpr,
                targetWalkPos = walkTarget,
                zoneName = zoneName,
                world = updatedWorld,
                vehicles = updatedVehicles,
                particles = updatedParticles,
                interactTarget = interactTarget,
                fishing = nextFishing,
                camX = camX,
                camZ = camZ,
            )
        }
    }

    private fun tickFishing(f: FishingState, dt: Float): FishingState {
        var timer = f.timer + dt
        val jerk = (f.jerkTimer - dt).coerceAtLeast(0f)
        return when (f.stage) {
            FishingStage.CAST -> {
                if (timer >= 0.48f) {
                    sound.splash()
                    spawnBurst(f.castX, 0.2f, f.castZ, Color(0xFFE0F2FE), 7)
                    f.copy(stage = FishingStage.WAIT, timer = 0f, statusText = "Abang lang...", actionLabel = "Maghintay...", jerkTimer = jerk)
                } else {
                    f.copy(timer = timer, jerkTimer = jerk)
                }
            }
            FishingStage.WAIT -> {
                if (timer >= f.waitDuration) {
                    sound.bite()
                    spawnBurst(f.castX, 0.25f, f.castZ, Color(0xFFFDE047), 9)
                    f.copy(stage = FishingStage.BITE, timer = 0f, statusText = "MAY KAGAT! (!)", actionLabel = "HILA NGAYON!", jerkTimer = 0.25f)
                } else {
                    f.copy(timer = timer, jerkTimer = jerk)
                }
            }
            FishingStage.BITE -> {
                if (timer >= 1.8f) {
                    endFishing(false, "Nakatakas! Na-late ka sa kagat.")
                    f
                } else {
                    f.copy(timer = timer, jerkTimer = jerk)
                }
            }
            FishingStage.REEL -> {
                var pos = f.markerPos + f.markerDir * f.markerSpeed * dt
                var dir = f.markerDir
                if (pos >= 1f) {
                    pos = 1f
                    dir = -1f
                } else if (pos <= 0f) {
                    pos = 0f
                    dir = 1f
                }
                f.copy(timer = timer, markerPos = pos, markerDir = dir, jerkTimer = jerk)
            }
        }
    }

    private fun resolveCollisions(
        world: BarangayWorld,
        candX: Float,
        candZ: Float,
        prevX: Float,
        prevZ: Float,
    ): Pair<Float, Float> {
        var rx = candX
        var rz = candZ

        // Water zones (keep player on shore / bridge!)
        val onBridge = rx in -1.2f..4.2f && rz in 9.4f..14.0f
        if (!onBridge) {
            for (wz in world.waterZones) {
                if (rx in wz.minX..wz.maxX && rz in wz.minZ..wz.maxZ) {
                    rz = prevZ.coerceAtMost(wz.minZ - 0.1f)
                }
            }
        }

        // Building collisions
        for (b in world.buildings) {
            if (!b.collidable) continue
            val dx = rx - b.x
            val dz = rz - b.z
            val d = hypot(dx, dz)
            val minD = b.radius + 0.52f
            if (d < minD && d > 0.001f) {
                rx = b.x + (dx / d) * minD
                rz = b.z + (dz / d) * minD
            }
        }

        // NPC collisions (soft bump)
        for (npc in world.npcs) {
            val dx = rx - npc.x
            val dz = rz - npc.z
            val d = hypot(dx, dz)
            if (d < 0.9f && d > 0.001f) {
                rx = npc.x + (dx / d) * 0.9f
                rz = npc.z + (dz / d) * 0.9f
            }
        }
        return Pair(rx.coerceIn(WorldBuilder.WORLD_MIN_X, WorldBuilder.WORLD_MAX_X), rz.coerceIn(WorldBuilder.WORLD_MIN_Z, WorldBuilder.WORLD_MAX_Z))
    }

    private fun findBestInteractTarget(world: BarangayWorld, px: Float, pz: Float): InteractTarget? {
        var best: InteractTarget? = null
        var bestDist = Float.MAX_VALUE

        // Items
        for (it in world.items) {
            if (!it.active) continue
            val maxDist = if (it.kind == ItemKind.FISH_SPOT) 5.8f else 2.8f
            val d = hypot(it.x - px, it.z - pz)
            if (d < maxDist && d < bestDist) {
                bestDist = d
                best = InteractTarget(
                    kind = when (it.kind) {
                        ItemKind.MANGO -> "mango"
                        ItemKind.TRASH -> "trash"
                        ItemKind.FISH_SPOT -> "fish"
                    },
                    id = it.id,
                    label = when (it.kind) {
                        ItemKind.MANGO -> "Pitas Mangga"
                        ItemKind.TRASH -> "Pulot Kalat"
                        ItemKind.FISH_SPOT -> "Mangisda!"
                    },
                    x = it.x,
                    z = it.z,
                    worldY = 1.0f,
                )
            }
        }

        // NPCs
        for (npc in world.npcs) {
            val d = hypot(npc.x - px, npc.z - pz)
            if (d < 3.1f && d < bestDist) {
                bestDist = d
                best = InteractTarget("npc", npc.id.name, "Usap · ${npc.name.split(' ').last()}", npc.x, npc.z, 2.2f)
            }
        }

        // Parked Jeepneys
        for (j in world.parkedJeeps) {
            val d = hypot(j.x - px, j.z - pz)
            if (d < 3.4f && d < bestDist) {
                bestDist = d
                best = InteractTarget("jeep", j.key.id, if (j.isCurrent) j.key.shortLabel else "Sakay · ${j.key.shortLabel}", j.x, j.z, 2.4f)
            }
        }

        return best
    }

    private fun computeNpcBadge(npcId: NpcId, state: GameUiState): QuestBadge {
        if (state.isVisitor) return QuestBadge.NONE
        val ob = state.onboarding
        return when (npcId) {
            NpcId.MIGUEL -> when {
                ob.debriefPending && !ob.debriefDone -> QuestBadge.TURN_IN
                ob.cousinStage == "greeting" -> QuestBadge.AVAILABLE
                else -> QuestBadge.NONE
            }
            NpcId.BEBANG -> when {
                ob.cousinStage != "done" && !ob.metNpcs.contains(NpcId.BEBANG) -> QuestBadge.AVAILABLE
                !ob.subBebangDone && state.trashCleaned >= 3 -> QuestBadge.TURN_IN
                !ob.subBebangDone && ob.questActive -> QuestBadge.PROGRESS
                else -> QuestBadge.NONE
            }
            NpcId.CARDO -> when {
                ob.cousinStage != "done" && !ob.metNpcs.contains(NpcId.CARDO) -> QuestBadge.AVAILABLE
                !ob.subCardoDone && ob.questActive -> QuestBadge.AVAILABLE
                else -> QuestBadge.NONE
            }
            NpcId.BOGART -> when {
                ob.cousinStage != "done" && !ob.metNpcs.contains(NpcId.BOGART) -> QuestBadge.AVAILABLE
                !ob.bogartTeaserDone && ob.questActive -> QuestBadge.AVAILABLE
                else -> QuestBadge.NONE
            }
        }
    }

    // ---------------------------------------------------------
    // Input handlers
    // ---------------------------------------------------------
    fun setJoystick(x: Float, y: Float) {
        joystickX = x.coerceIn(-1f, 1f)
        joystickY = y.coerceIn(-1f, 1f)
    }

    fun rotateCamera(deltaYaw: Float) {
        _uiState.update { it.copy(cameraYaw = (it.cameraYaw + deltaYaw).coerceIn(-0.95f, 0.95f)) }
    }

    fun walkToWorldPoint(wx: Float, wz: Float) {
        val cur = _uiState.value
        if (cur.phase != GamePhase.PLAY || cur.dialogue != null || cur.fishing != null || cur.catchReveal != null || cur.showJournal) return
        _uiState.update {
            it.copy(
                targetWalkPos = Pair(
                    wx.coerceIn(WorldBuilder.WORLD_MIN_X, WorldBuilder.WORLD_MAX_X),
                    wz.coerceIn(WorldBuilder.WORLD_MIN_Z, WorldBuilder.WORLD_MAX_Z),
                )
            )
        }
    }

    fun toggleMute() {
        val muted = sound.toggleMute()
        _uiState.update { it.copy(muted = muted) }
        persist()
    }

    fun toggleQuestCollapsed() {
        sound.click()
        _uiState.update { it.copy(onboarding = it.onboarding.copy(questCollapsed = !it.onboarding.questCollapsed)) }
    }

    fun toggleJournal(open: Boolean) {
        sound.click()
        _uiState.update { it.copy(showJournal = open) }
    }

    fun triggerPrimaryAction() {
        val cur = _uiState.value
        if (cur.catchReveal != null) {
            closeCatchReveal()
            return
        }
        if (cur.fishing != null) {
            handleFishingAction()
            return
        }
        val target = cur.interactTarget ?: return
        when (target.kind) {
            "mango" -> collectMango(target.id)
            "trash" -> collectTrash(target.id)
            "fish" -> startFishing(target.id)
            "npc" -> {
                val npc = cur.world?.npcs?.firstOrNull { it.id.name == target.id } ?: return
                openNpcDialogue(npc)
            }
            "jeep" -> {
                val jeep = cur.world?.parkedJeeps?.firstOrNull { it.key.id == target.id } ?: return
                openJeepneyDialogue(jeep)
            }
        }
    }

    // ---------------------------------------------------------
    // Intro & Character Creator
    // ---------------------------------------------------------
    fun startIntroDialogue() {
        _uiState.update {
            it.copy(
                phase = GamePhase.INTRO,
                dialogue = DialogueState(
                    speaker = "Manong Driver · Tamaraw",
                    badgeColor = Color(0xFF0EA5A5),
                    text = "Bagong salta? Saang barangay ka bababa—at magpakilala ka na rin pagka-pili mo!",
                    choices = listOf(
                        DialogueChoice("Brgy. Baybayin", "Beach", ChoiceStyle.PRIMARY) { pickBarangay(BarangayKey.BAYBAYIN) },
                        DialogueChoice("Brgy. Bundok-Tala", "Hills", ChoiceStyle.WARM) { pickBarangay(BarangayKey.BUNDOK) },
                        DialogueChoice("Brgy. Kanto-Buhay", "Plaza", ChoiceStyle.DARK) { pickBarangay(BarangayKey.KANTO) },
                    ),
                ),
            )
        }
    }

    private fun pickBarangay(key: BarangayKey) {
        sound.horn()
        val meters = mapOf(
            BarangayKey.BAYBAYIN to if (key == BarangayKey.BAYBAYIN) 50 else 62,
            BarangayKey.BUNDOK to if (key == BarangayKey.BUNDOK) 50 else 74,
            BarangayKey.KANTO to if (key == BarangayKey.KANTO) 50 else 48,
        )
        _uiState.update {
            it.copy(
                theme = key,
                homeTheme = key,
                isVisitor = false,
                barangayMeters = meters,
                bayanihan = 50,
                phase = GamePhase.CREATOR,
                dialogue = null,
            )
        }
    }

    fun updatePlayerName(name: String) {
        _uiState.update { it.copy(playerName = name.take(16)) }
    }

    fun setPlayerGender(gender: PlayerGender) {
        sound.click()
        val first = GameCatalog.presetsFor(gender).first()
        _uiState.update {
            it.copy(
                playerGender = gender,
                playerPresetId = first.id,
                playerExpression = Expression.JOY,
                playerHopTimer = 0.28f,
            )
        }
    }

    fun selectPreset(presetId: String) {
        sound.click()
        _uiState.update {
            it.copy(
                playerPresetId = presetId,
                playerExpression = Expression.JOY,
                playerHopTimer = 0.25f,
            )
        }
    }

    fun rotateCreator(deltaYaw: Float) {
        _uiState.update { it.copy(creatorYaw = it.creatorYaw + deltaYaw) }
    }

    fun confirmCharacterCreator() {
        sound.pickup()
        val cleanName = _uiState.value.playerName.trim().ifBlank { "Maya" }
        _uiState.update {
            it.copy(
                playerName = cleanName,
                phase = GamePhase.INTRO,
                dialogue = DialogueState(
                    speaker = "Manong Driver · Tamaraw",
                    badgeColor = Color(0xFF0EA5A5),
                    text = "Ayan, $cleanName! Sakay na—₱15 lang ang pamasahe papuntang ${_uiState.value.theme.displayName}. Magkano ibibigay mo?",
                    choices = listOf(
                        DialogueChoice("Sobra (+₱5 Tip)", "+6 Bayanihan", ChoiceStyle.PRIMARY) { resolveFare(true) },
                        DialogueChoice("Kulang (1-2-3)", "-12 Selfish", ChoiceStyle.SELFISH) { resolveFare(false) },
                    ),
                ),
            )
        }
    }

    private fun resolveFare(generous: Boolean) {
        if (generous) {
            applyHomeBayanihanDelta(6)
            sound.bayanihanUp()
            spawnBurst(0f, 1.5f, 0f, Color(0xFFFFC300), 10)
        } else {
            applyHomeBayanihanDelta(-12)
            sound.selfishDown()
            spawnBurst(0f, 1.5f, 0f, Color(0xFF94A3B8), 8)
        }
        val cur = _uiState.value
        _uiState.update {
            it.copy(
                dialogue = DialogueState(
                    speaker = "Manong Driver · Tamaraw",
                    badgeColor = Color(0xFF0EA5A5),
                    text = if (generous) {
                        "Ay salamat, ${cur.playerName}! Bait mo naman—swerte ka sa bagong barangay mo! Baba na!"
                    } else {
                        "Aray ko naman, ${cur.playerName}! Kulang pa sa pang-gas... sige, ingat ka d'yan sa barangay!"
                    },
                    choices = listOf(
                        DialogueChoice("Enter ${cur.theme.shortLabel}", style = ChoiceStyle.PRIMARY) { transitionToBarangay(cur.theme) },
                    ),
                ),
            )
        }
    }

    private fun transitionToBarangay(targetKey: BarangayKey, isFirstEntry: Boolean = true) {
        val cur = _uiState.value
        if (cur.phase == GamePhase.TRANSITION) return
        sound.horn()
        _uiState.update { it.copy(phase = GamePhase.TRANSITION, dialogue = null, transitionAlpha = 1f) }

        viewModelScope.launch {
            delay(360)
            val newWorld = WorldBuilder.buildWorld(targetKey, _uiState.value.homeTheme)
            val isVis = targetKey != _uiState.value.homeTheme
            val meter = _uiState.value.barangayMeters[targetKey] ?: 50
            _uiState.update {
                it.copy(
                    theme = targetKey,
                    isVisitor = isVis,
                    bayanihan = meter,
                    world = newWorld,
                    playerX = 0f,
                    playerZ = -12.8f,
                    camX = 0f,
                    camZ = -11.6f,
                    playerFacing = 0f,
                    targetWalkPos = null,
                    waypoint = Waypoint(),
                    clockMinutes = if (isFirstEntry) (16 * 60 + 30).toFloat() else it.clockMinutes,
                    zoneName = "Paradahan",
                    phase = GamePhase.PLAY,
                )
            }
            persist()
            delay(180)
            _uiState.update { it.copy(transitionAlpha = 0f) }
            if (isFirstEntry && !_uiState.value.onboarding.morningCutsceneDone) {
                delay(240)
                triggerMorningCousinPitch()
            } else {
                showToast(
                    if (isVis) "Welcome, Visitor sa ${targetKey.displayName}!"
                    else "Welcome back home sa ${targetKey.displayName}!"
                )
            }
        }
    }

    // ---------------------------------------------------------
    // Morning Cutscene & Starter Quest
    // ---------------------------------------------------------
    private fun triggerMorningCousinPitch() {
        val name = _uiState.value.playerName
        _uiState.update {
            it.copy(
                onboarding = it.onboarding.copy(
                    miguelShoutVisible = true,
                    miguelShoutText = "Hoy, $name! Gising ka na pala!",
                ),
            )
        }
        viewModelScope.launch {
            delay(1150)
            val trashLeft = _uiState.value.world?.items?.count { it.kind == ItemKind.TRASH && it.active } ?: 0
            val purokLine = if (trashLeft > 0) "may kalat na sa tapat ni Aling Bebang, tapos may tambay sa kanto."
            else "maaliwalas na sa tapat ni Aling Bebang, tapos may tambay sa kanto."

            _uiState.update {
                it.copy(
                    onboarding = it.onboarding.copy(miguelShoutVisible = false, cousinStage = "done"),
                    dialogue = DialogueState(
                        speaker = "Pinsan Miguel · Cousin",
                        badgeColor = Color(0xFF0EA5A5),
                        text = "Akala ko tuloy-tuloy na tulog mo. Nakita ko kanina—$purokLine",
                        choices = listOf(DialogueChoice("Tuloy", style = ChoiceStyle.PRIMARY) { showMorningBeat2() }),
                    ),
                )
            }
        }
    }

    private fun showMorningBeat2() {
        _uiState.update {
            it.copy(
                dialogue = DialogueState(
                    speaker = "Pinsan Miguel · Cousin",
                    badgeColor = Color(0xFF0EA5A5),
                    text = "Kung gusto mong umangat dito, huwag puro kwento. Kumuha ka muna ng mangga o isda—pwede mong i-ambag o itabi sa stash mo.",
                    choices = listOf(DialogueChoice("Tuloy", style = ChoiceStyle.PRIMARY) { showMorningBeat3() }),
                ),
            )
        }
    }

    private fun showMorningBeat3() {
        _uiState.update {
            it.copy(
                dialogue = DialogueState(
                    speaker = "Pinsan Miguel · Cousin",
                    badgeColor = Color(0xFF0EA5A5),
                    text = "Bahala ka sa hatian mo. Pero ramdam ng kapitbahay 'pag nag-ambag ka; iba rin 'pag solo ka muna.",
                    choices = listOf(
                        DialogueChoice("Sige, ikot muna", style = ChoiceStyle.PRIMARY) { finishMorningCutscene() },
                        DialogueChoice("Tingnan natin", style = ChoiceStyle.WARM) { finishMorningCutscene() },
                    ),
                ),
            )
        }
    }

    private fun finishMorningCutscene() {
        sound.bayanihanUp()
        _uiState.update {
            it.copy(
                dialogue = null,
                playerHopTimer = 0.3f,
                onboarding = it.onboarding.copy(
                    morningCutsceneDone = true,
                    cousinStage = "done",
                    questActive = !it.onboarding.questDone,
                    questGathered = it.mangoes >= 1 || it.fishCount >= 1,
                    subBebangTrash = it.trashCleaned.coerceAtMost(3),
                ),
            )
        }
        showToast("Starter Quest active · Auto-queued (0/4)!")
        syncStarterSubQuests()
    }

    private fun syncStarterSubQuests() {
        val cur = _uiState.value
        val ob = cur.onboarding
        val gathered = ob.questGathered || cur.mangoes >= 1 || cur.fishCount >= 1
        val trashCount = if (ob.subBebangDone) 3 else cur.trashCleaned.coerceAtMost(3)
        val shouldDebrief = ob.questActive && !ob.questDone && !ob.debriefPending &&
            gathered && ob.subAmbagDone && ob.subBebangDone && ob.subCardoDone

        _uiState.update {
            it.copy(
                onboarding = ob.copy(
                    questGathered = gathered,
                    subBebangTrash = trashCount,
                    debriefPending = if (shouldDebrief) true else ob.debriefPending,
                    miguelShoutVisible = if (shouldDebrief) true else ob.miguelShoutVisible,
                    miguelShoutText = if (shouldDebrief) "Hoy, ${cur.playerName}! Kumusta yung ikot mo?" else ob.miguelShoutText,
                ),
            )
        }
        if (shouldDebrief) {
            sound.bayanihanUp()
            showToast("4/4 tapos! Balik kay Pinsan Miguel!")
        }
    }

    // ---------------------------------------------------------
    // Gathering & Fishing
    // ---------------------------------------------------------
    private fun collectMango(id: String) {
        val cur = _uiState.value
        val world = cur.world ?: return
        val item = world.items.firstOrNull { it.id == id && it.active } ?: return
        val updatedItems = world.items.map {
            if (it.id == id) it.copy(active = false, respawnTimer = 18f) else it
        }
        sound.pickup()
        spawnBurst(item.x, 1.0f, item.z, Color(0xFFFBBF24), 10)
        _uiState.update {
            it.copy(
                world = world.copy(items = updatedItems),
                mangoes = it.mangoes + 1,
                playerHopTimer = 0.28f,
                playerExpression = Expression.JOY,
            )
        }
        triggerBump("mango")
        showToast("+1 Sweet Mango!")
        syncStarterSubQuests()
        persist()
    }

    private fun collectTrash(id: String) {
        val cur = _uiState.value
        val world = cur.world ?: return
        val item = world.items.firstOrNull { it.id == id && it.active } ?: return
        val updatedItems = world.items.map {
            if (it.id == id) it.copy(active = false, respawnTimer = 24f) else it
        }
        sound.pickup()
        spawnBurst(item.x, 0.7f, item.z, Color(0xFF2BB673), 10)
        val newTrash = cur.trashCleaned + 1
        _uiState.update {
            it.copy(
                world = world.copy(items = updatedItems),
                trashCleaned = newTrash,
                trashToReport = it.trashToReport + 1,
                playerHopTimer = 0.26f,
            )
        }
        triggerBump("trash")
        if (!cur.isVisitor) {
            applyHomeBayanihanDelta(2)
            showToast("Kalat nalinis! (${newTrash.coerceAtMost(3)}/3)")
        } else {
            showToast("Kalat napulot! I-report para sa ₱15 tip")
        }
        syncStarterSubQuests()
        persist()
    }

    private fun startFishing(id: String) {
        val cur = _uiState.value
        val item = cur.world?.items?.firstOrNull { it.id == id && it.active } ?: return
        sound.splash()
        _uiState.update {
            it.copy(
                playerFacing = atan2(item.x - it.playerX, item.z - it.playerZ),
                fishing = FishingState(
                    itemId = item.id,
                    stage = FishingStage.CAST,
                    statusText = "Ibinabato ang pain...",
                    actionLabel = "Casting...",
                    waitDuration = 1.6f + Random.nextFloat() * 1.4f,
                    castX = item.x,
                    castZ = item.z,
                ),
            )
        }
    }

    fun handleFishingAction() {
        val cur = _uiState.value
        val f = cur.fishing ?: return
        when (f.stage) {
            FishingStage.CAST -> Unit
            FishingStage.WAIT -> endFishing(false, "Ay! Napaaga ka ng hila—lumangoy palayo ang isda!")
            FishingStage.BITE -> {
                sound.splash()
                spawnBurst(f.castX, 0.2f, f.castZ, Color(0xFFE0F2FE), 9)
                _uiState.update {
                    it.copy(
                        fishing = f.copy(
                            stage = FishingStage.REEL,
                            timer = 0f,
                            zoneWidth = 0.32f,
                            zoneStart = 0.22f + Random.nextFloat() * 0.26f,
                            markerPos = 0.06f,
                            markerDir = 1f,
                            markerSpeed = 1.15f,
                            statusText = "HILA SA GREEN!",
                            actionLabel = "HILA!",
                        )
                    )
                }
            }
            FishingStage.REEL -> {
                val hit = f.markerPos in f.zoneStart..(f.zoneStart + f.zoneWidth)
                if (hit) {
                    val nh = f.hits + 1
                    spawnBurst(f.castX, 0.25f, f.castZ, Color(0xFF38BDF8), 8)
                    if (nh >= f.hitsNeeded) {
                        endFishing(true, null)
                    } else {
                        sound.pickup()
                        _uiState.update {
                            it.copy(
                                fishing = f.copy(
                                    hits = nh,
                                    jerkTimer = 0.22f,
                                    zoneWidth = 0.25f,
                                    zoneStart = 0.16f + Random.nextFloat() * 0.42f,
                                    markerSpeed = 1.52f,
                                    statusText = "Isa pa! Hila sa green!",
                                )
                            )
                        }
                    }
                } else {
                    val nm = f.misses + 1
                    sound.selfishDown()
                    if (nm >= f.maxMisses) {
                        endFishing(false, "Sablay sa timing—nakatakas ang isda!")
                    } else {
                        _uiState.update {
                            it.copy(
                                fishing = f.copy(misses = nm, statusText = "Sablay! Ingat sa linya!")
                            )
                        }
                    }
                }
            }
        }
    }

    fun cancelFishing() {
        _uiState.update { it.copy(fishing = null) }
    }

    private fun endFishing(success: Boolean, msg: String?) {
        val cur = _uiState.value
        val f = cur.fishing ?: return
        val world = cur.world ?: return
        val item = world.items.firstOrNull { it.id == f.itemId } ?: return
        if (success) {
            val caught = GameCatalog.rollFishSpecies(item.habitat)
            val updatedItems = world.items.map {
                if (it.id == item.id) it.copy(active = false, respawnTimer = 11f, fleeing = false) else it
            }
            sound.bayanihanUp()
            spawnBurst(item.x, 0.4f, item.z, caught.species.bodyColor, 14)
            _uiState.update {
                it.copy(
                    world = world.copy(items = updatedItems),
                    fishBag = it.fishBag + caught,
                    discoveredFishIds = it.discoveredFishIds + caught.species.id,
                    fishing = null,
                    catchReveal = caught,
                    playerHopTimer = 0.4f,
                    playerExpression = Expression.JOY,
                )
            }
            triggerBump("fish")
            syncStarterSubQuests()
            persist()
        } else {
            val dx = item.x - cur.playerX
            val dz = item.z - cur.playerZ
            val len = hypot(dx, dz).coerceAtLeast(0.1f)
            val updatedItems = world.items.map {
                if (it.id == item.id) it.copy(fleeing = true, fleeTimer = 0.72f, fleeVx = (dx / len) * 6f, fleeVz = (dz / len) * 6f)
                else it
            }
            sound.selfishDown()
            _uiState.update {
                it.copy(
                    world = world.copy(items = updatedItems),
                    fishing = null,
                    playerExpression = Expression.SURPRISED,
                )
            }
            if (msg != null) showToast(msg)
        }
    }

    fun closeCatchReveal() {
        sound.click()
        _uiState.update { it.copy(catchReveal = null) }
    }

    // ---------------------------------------------------------
    // Jeepney Inter-Barangay Travel
    // ---------------------------------------------------------
    private fun openJeepneyDialogue(jeep: ParkedJeepney) {
        if (jeep.isCurrent) {
            showDialogue(
                DialogueState(
                    speaker = "Manong · ${jeep.label}",
                    badgeColor = jeep.primary,
                    text = "Haha, dito ka na nga sa ${jeep.label}, 'tol! Pili ka ng ibang jeep d'yan sa tabi kung gusto mo mag-roadtrip!",
                    choices = listOf(DialogueChoice("Got it", style = ChoiceStyle.DARK) { closeDialogue() }),
                )
            )
            return
        }
        val goingHome = jeep.key == _uiState.value.homeTheme
        showDialogue(
            DialogueState(
                speaker = "Manong · ${jeep.label}",
                badgeColor = jeep.primary,
                text = if (goingHome) {
                    "Sakay na, 'tol! Balik na ba tayo sa home barangay mong ${jeep.label}?"
                } else {
                    "Byaheng ${jeep.label} na! Trade-only tayo doon bilang Visitor—home barangay mo lang ang mag-uupgrade!"
                },
                choices = listOf(
                    DialogueChoice(
                        label = if (goingHome) "Go home" else "Visit",
                        sub = if (goingHome) jeep.key.shortLabel else "Trade Only",
                        style = ChoiceStyle.PRIMARY,
                    ) { transitionToBarangay(jeep.key, isFirstEntry = false) },
                    DialogueChoice("Leave", style = ChoiceStyle.DARK) { closeDialogue() },
                ),
            )
        )
    }

    // ---------------------------------------------------------
    // NPC Dialogues (Home Quests + Visitor Trade-Only Mode!)
    // ---------------------------------------------------------
    private fun openNpcDialogue(npc: NpcEntity) {
        val cur = _uiState.value
        bumpNpc(npc.id, hop = false, talk = true)

        if (npc.id == NpcId.MIGUEL) {
            openMiguelDialogue(npc)
            return
        }

        if (cur.isVisitor) {
            openVisitorTradeDialogue(npc)
            return
        }

        when (npc.id) {
            NpcId.BEBANG -> {
                if (!cur.onboarding.subBebangDone) openBebangCleanPrompt(npc)
                else openBebangFollowup(npc)
            }
            NpcId.CARDO -> openCardoStatusDialogue(npc)
            NpcId.BOGART -> {
                if (!cur.onboarding.bogartTeaserDone) openBogartTravelTeaser(npc)
                else openBogartAmbagFollowup(npc)
            }
            NpcId.MIGUEL -> Unit
        }
    }

    private fun openMiguelDialogue(npc: NpcEntity) {
        val cur = _uiState.value
        val ob = cur.onboarding
        if (ob.debriefPending && !ob.debriefDone) {
            sound.fiesta()
            spawnBurst(npc.x, 1.5f, npc.z, Color(0xFF2BB673), 14)
            _uiState.update {
                it.copy(
                    coins = it.coins + 50,
                    onboarding = ob.copy(
                        debriefPending = false,
                        debriefDone = true,
                        questDone = true,
                        questActive = false,
                        miguelShoutVisible = false,
                    ),
                )
            }
            triggerBump("coins")
            applyHomeBayanihanDelta(10)
            showDialogue(
                DialogueState(
                    speaker = "Pinsan Miguel · Cousin",
                    badgeColor = npc.badgeColor,
                    text = "Astig ka, ${cur.playerName}! Tapos mo agad yung 4/4 Starter Quest! Eto ₱50 pang-meryenda—enjoy exploring Isla Bayanihan at subukan mo rin bumisita sa ibang barangay!",
                    choices = listOf(DialogueChoice("Salamat, pinsan!", "+₱50 · +10", ChoiceStyle.PRIMARY) { closeDialogue() }),
                )
            )
            persist()
            return
        }
        showDialogue(
            DialogueState(
                speaker = "Pinsan Miguel · Cousin",
                badgeColor = npc.badgeColor,
                text = "Kumusta na, ${cur.playerName}? Subukan mong mamitas ng mangga, mangisda sa pier, o mag-ambag kina Aling Bebang at Kuya Bogart!",
                choices = listOf(
                    DialogueChoice("I-pin Paradahan", "North · Jeep", ChoiceStyle.WARM) {
                        pinWaypoint("paradahan", 0f, -15.6f, "Paradahan (North)")
                        showToast("Paradahan pinned · Sundan ang golden dots!")
                        closeDialogue()
                    },
                    DialogueChoice("Sige!", style = ChoiceStyle.PRIMARY) { closeDialogue() },
                ),
            )
        )
    }

    private fun openBebangCleanPrompt(npc: NpcEntity) {
        val cur = _uiState.value
        val curTrash = cur.trashCleaned.coerceAtMost(3)
        if (curTrash >= 3) {
            showDialogue(
                DialogueState(
                    speaker = "${npc.name} · ${npc.role}",
                    badgeColor = npc.badgeColor,
                    text = "Buk-buk-buk! Uy suki, tapos mo na palang linisin ang 3/3 kalat sa labas! I-confirm na natin sa listahan ng tindahan?",
                    choices = listOf(
                        DialogueChoice("Kumpirmahin (3/3)", "+6 Bayanihan", ChoiceStyle.PRIMARY) { confirmBebangClean(npc) },
                        DialogueChoice("Mamaya na", style = ChoiceStyle.DARK) { closeDialogue() },
                    ),
                )
            )
            return
        }
        showDialogue(
            DialogueState(
                speaker = "${npc.name} · ${npc.role}",
                badgeColor = npc.badgeColor,
                text = "Buk-buk-buk! Uy suki, makalat sa tapat ng sari-sari store ko ($curTrash/3). Tulungan mo muna akong magpulot ng 3 kalat?",
                choices = listOf(
                    DialogueChoice("I-pin Kalat", "Hanapin sa plaza", ChoiceStyle.WARM) {
                        val trash = cur.world?.items?.firstOrNull { it.kind == ItemKind.TRASH && it.active }
                        if (trash != null) pinWaypoint("trash", trash.x, trash.z, "Kalat")
                        showToast("Sundan ang golden dots para sa kalat!")
                        closeDialogue()
                    },
                    DialogueChoice("Mamaya na", style = ChoiceStyle.DARK) { closeDialogue() },
                ),
            )
        )
    }

    private fun confirmBebangClean(npc: NpcEntity) {
        applyHomeBayanihanDelta(6)
        sound.bayanihanUp()
        bumpNpc(npc.id, hop = true, talk = true)
        spawnBurst(npc.x, 1.5f, npc.z, Color(0xFF2BB673), 12)
        _uiState.update {
            it.copy(
                trashToReport = 0,
                onboarding = it.onboarding.copy(subBebangDone = true, subBebangTrash = 3, bebangCleanDone = true),
            )
        }
        syncStarterSubQuests()
        persist()
        showDialogue(
            DialogueState(
                speaker = "${npc.name} · ${npc.role}",
                badgeColor = npc.badgeColor,
                text = "Buk-buk-buk! Confirm na ang 3/3 kalat—ang kintab na ng tapat ko! Maraming salamat, suki!",
                choices = listOf(DialogueChoice("Walang anuman!", style = ChoiceStyle.PRIMARY) { closeDialogue() }),
            )
        )
    }

    private fun openBebangFollowup(npc: NpcEntity) {
        val cur = _uiState.value
        if (cur.mangoes > 0 || cur.fishCount > 0) {
            openAmbagExchange(
                npc = npc,
                prompt = "Buk-buk-buk! Malinis na ang tapat, salamat ulit suki! May extra ka bang pagkain para sa meryenda ng kapitbahay?",
                shareOk = { item -> "Ay bongga! Salamat sa $item, suki! Libre ka na sa kwentuhan bukas, buk-buk-buk!" },
            )
        } else {
            showDialogue(
                DialogueState(
                    speaker = "${npc.name} · ${npc.role}",
                    badgeColor = npc.badgeColor,
                    text = "Buk-buk-buk! Ang presko na ng tapat ng tindahan ko, salamat suki! Balik ka lang kung may kailangan o kwento ka!",
                    choices = listOf(DialogueChoice("Sige, balik ako", style = ChoiceStyle.PRIMARY) { closeDialogue() }),
                )
            )
        }
    }

    private fun openCardoStatusDialogue(npc: NpcEntity) {
        val cur = _uiState.value
        val tier = when {
            cur.bayanihan >= 70 -> "Fiesta Ready!"
            cur.bayanihan <= 30 -> "Nag-aalangan"
            else -> "Masigla"
        }
        val trashLeft = cur.world?.items?.count { it.kind == ItemKind.TRASH && it.active } ?: 0
        showDialogue(
            DialogueState(
                speaker = "${npc.name} · Purok Bulletin",
                badgeColor = npc.badgeColor,
                text = "${cur.theme.displayName} Bulletin: ${cur.bayanihan}% Bayanihan ($tier). Kalat na nalinis: ${cur.trashCleaned} (may $trashLeft pa sa labas). Paalala: panatilihing malinis ang daan!",
                choices = listOf(
                    DialogueChoice("Noted, Kap!", "Check-in", ChoiceStyle.PRIMARY) {
                        sound.pickup()
                        bumpNpc(npc.id, hop = true, talk = true)
                        spawnBurst(npc.x, 1.5f, npc.z, Color(0xFFFBBF24), 8)
                        _uiState.update {
                            it.copy(onboarding = it.onboarding.copy(subCardoDone = true, cardoStatusSeen = true))
                        }
                        syncStarterSubQuests()
                        showToast("Sub-quest done: Kapitan Cardo · Status (1/1)!")
                        closeDialogue()
                    },
                    DialogueChoice("Close", style = ChoiceStyle.DARK) { closeDialogue() },
                ),
            )
        )
    }

    private fun openBogartTravelTeaser(npc: NpcEntity) {
        val others = BarangayKey.entries.filter { it != _uiState.value.theme }
        showDialogue(
            DialogueState(
                speaker = "${npc.name} · ${npc.role}",
                badgeColor = npc.badgeColor,
                text = "Arf! Tambay lang, bro? Kung gusto mo ng ibang hangin, lakad ka pa-North sa Paradahan—may mga jeep do'n pa-${others[0].shortLabel} o ${others[1].shortLabel}.",
                choices = listOf(
                    DialogueChoice("I-pin Paradahan", "North · Walk", ChoiceStyle.PRIMARY) {
                        pinWaypoint("paradahan", 0f, -15.6f, "Paradahan (North)")
                        _uiState.update { it.copy(onboarding = it.onboarding.copy(bogartTeaserDone = true)) }
                        showToast("Paradahan pinned · Sundan ang golden dots!")
                        closeDialogue()
                    },
                    DialogueChoice("Dito muna", style = ChoiceStyle.DARK) {
                        _uiState.update { it.copy(onboarding = it.onboarding.copy(bogartTeaserDone = true)) }
                        closeDialogue()
                    },
                ),
            )
        )
    }

    private fun openBogartAmbagFollowup(npc: NpcEntity) {
        val cur = _uiState.value
        val pinChoice = if (cur.waypoint.active && cur.waypoint.kind == "paradahan") {
            DialogueChoice("Tanggalin pin", style = ChoiceStyle.DARK) {
                clearWaypoint()
                closeDialogue()
            }
        } else {
            DialogueChoice("I-pin Paradahan", "North", ChoiceStyle.WARM) {
                pinWaypoint("paradahan", 0f, -15.6f, "Paradahan (North)")
                showToast("Paradahan pinned!")
                closeDialogue()
            }
        }
        if (cur.mangoes > 0 || cur.fishCount > 0) {
            openAmbagExchange(
                npc = npc,
                prompt = "Arf! Uy, may extra ka palang pagkain d'yan, bro. I-share mo ba sa tropa o itabi muna sa stash mo?",
                shareOk = { item -> "Woof! Solid ka talaga, 'tol! Thank you sa $item! Best neighbor ever!" },
                extra = listOf(pinChoice),
            )
        } else {
            showDialogue(
                DialogueState(
                    speaker = "${npc.name} · ${npc.role}",
                    badgeColor = npc.badgeColor,
                    text = "Arf! Chill lang sa bench, bro. Kung trip mong lumabas, nasa North lang yung Paradahan. 'Pag may mangga o isda ka na, chika tayo ulit.",
                    choices = listOf(pinChoice, DialogueChoice("Dito muna", style = ChoiceStyle.PRIMARY) { closeDialogue() }),
                )
            )
        }
    }

    private fun openAmbagExchange(
        npc: NpcEntity,
        prompt: String,
        shareOk: (String) -> String,
        extra: List<DialogueChoice> = emptyList(),
    ) {
        val cur = _uiState.value
        val itemLabel = if (cur.mangoes > 0) "1 Mango" else cur.fishBag.firstOrNull()?.name ?: "Item"
        val choices = mutableListOf(
            DialogueChoice("Share $itemLabel", "+6 Bayanihan", ChoiceStyle.PRIMARY) {
                val stateNow = _uiState.value
                val given = when {
                    stateNow.mangoes > 0 -> {
                        _uiState.update { it.copy(mangoes = it.mangoes - 1, onboarding = it.onboarding.copy(subAmbagDone = true)) }
                        triggerBump("mango")
                        "Mango"
                    }
                    stateNow.fishBag.isNotEmpty() -> {
                        val f = stateNow.fishBag.first()
                        _uiState.update { it.copy(fishBag = it.fishBag.drop(1), onboarding = it.onboarding.copy(subAmbagDone = true)) }
                        triggerBump("fish")
                        f.name
                    }
                    else -> null
                }
                if (given != null) {
                    applyHomeBayanihanDelta(6)
                    sound.bayanihanUp()
                    bumpNpc(npc.id, hop = true, talk = true)
                    spawnBurst(npc.x, 1.5f, npc.z, Color(0xFFFFC300), 11)
                    syncStarterSubQuests()
                    persist()
                    showDialogue(
                        DialogueState(
                            speaker = "${npc.name} · ${npc.role}",
                            badgeColor = npc.badgeColor,
                            text = shareOk(given),
                            choices = listOf(DialogueChoice("Anytime!", style = ChoiceStyle.PRIMARY) { closeDialogue() }),
                        )
                    )
                }
            },
            DialogueChoice("Keep", "-12 Selfish", ChoiceStyle.SELFISH) {
                applyHomeBayanihanDelta(-12)
                sound.selfishDown()
                bumpNpc(npc.id, hop = false, talk = true, shake = true)
                spawnBurst(npc.x, 1.5f, npc.z, Color(0xFF94A3B8), 8)
                _uiState.update { it.copy(onboarding = it.onboarding.copy(subAmbagDone = true)) }
                syncStarterSubQuests()
                persist()
                showDialogue(
                    DialogueState(
                        speaker = "${npc.name} · ${npc.role}",
                        badgeColor = npc.badgeColor,
                        text = npc.selfishLine,
                        choices = listOf(DialogueChoice("Sorry...", style = ChoiceStyle.DARK) { closeDialogue() }),
                    )
                )
            },
        )
        choices.addAll(extra)
        showDialogue(
            DialogueState(
                speaker = "${npc.name} · Ambag",
                badgeColor = npc.badgeColor,
                text = prompt,
                choices = choices,
            )
        )
    }

    private fun openVisitorTradeDialogue(npc: NpcEntity) {
        showDialogue(
            DialogueState(
                speaker = "${npc.name} · Trade Only",
                badgeColor = Color(0xFFD97706),
                text = npc.greet,
                choices = listOf(
                    DialogueChoice("Trade", style = ChoiceStyle.PRIMARY) { openVisitorTradeMenu(npc) },
                    DialogueChoice("Comeback", style = ChoiceStyle.WARM) {
                        sound.click()
                        bumpNpc(npc.id, hop = true, talk = true)
                        showToast("Trade-only rivalry! Home meter unchanged.")
                        showDialogue(
                            DialogueState(
                                speaker = "${npc.name} · Friendly Rivalry",
                                badgeColor = Color(0xFFD97706),
                                text = npc.visitorTease,
                                choices = listOf(
                                    DialogueChoice("Trade", style = ChoiceStyle.PRIMARY) { openVisitorTradeMenu(npc) },
                                    DialogueChoice("Leave", style = ChoiceStyle.DARK) { closeDialogue() },
                                ),
                            )
                        )
                    },
                    DialogueChoice("Leave", style = ChoiceStyle.DARK) { closeDialogue() },
                ),
            )
        )
    }

    private fun openVisitorTradeMenu(npc: NpcEntity) {
        val cur = _uiState.value
        val choices = mutableListOf<DialogueChoice>()
        when (npc.id) {
            NpcId.BOGART -> {
                if (cur.mangoes > 0) {
                    choices += DialogueChoice("Swap Mango", "→ Bangus", ChoiceStyle.PRIMARY) {
                        val bangus = CaughtFish(GameCatalog.FISH_TYPES.first(), 38)
                        _uiState.update {
                            it.copy(
                                mangoes = it.mangoes - 1,
                                fishBag = it.fishBag + bangus,
                                discoveredFishIds = it.discoveredFishIds + bangus.species.id,
                            )
                        }
                        sound.pickup()
                        triggerBump("fish")
                        showToast("Swapped: -1 Mango, +1 Bangus")
                        persist()
                        openVisitorTradeMenu(npc)
                    }
                }
                choices += DialogueChoice("Report Trash", if (cur.trashToReport > 0) "+₱15" else "Need 1", ChoiceStyle.WARM, enabled = cur.trashToReport > 0) {
                    _uiState.update { it.copy(trashToReport = it.trashToReport - 1, coins = it.coins + 15) }
                    sound.pickup()
                    triggerBump("coins")
                    showToast("+₱15 (Trade Only)")
                    persist()
                    openVisitorTradeMenu(npc)
                }
            }
            NpcId.BEBANG -> {
                val bestFish = cur.fishBag.maxByOrNull { it.value }
                if (bestFish != null) {
                    choices += DialogueChoice("Sell ${bestFish.name}", "+₱${bestFish.value}", ChoiceStyle.PRIMARY) {
                        _uiState.update { it.copy(fishBag = it.fishBag - bestFish, coins = it.coins + bestFish.value) }
                        sound.pickup()
                        triggerBump("coins")
                        showToast("+₱${bestFish.value} (-1 ${bestFish.name})")
                        persist()
                        openVisitorTradeMenu(npc)
                    }
                } else {
                    choices += DialogueChoice("Sell Mango", if (cur.mangoes > 0) "+₱20" else "Need 1", ChoiceStyle.PRIMARY, enabled = cur.mangoes > 0) {
                        _uiState.update { it.copy(mangoes = it.mangoes - 1, coins = it.coins + 20) }
                        sound.pickup()
                        triggerBump("coins")
                        showToast("+₱20 (-1 Mango)")
                        persist()
                        openVisitorTradeMenu(npc)
                    }
                }
                choices += DialogueChoice("Buy Mango", if (cur.coins >= 15) "-₱15" else "Need ₱15", ChoiceStyle.WARM, enabled = cur.coins >= 15) {
                    _uiState.update { it.copy(coins = it.coins - 15, mangoes = it.mangoes + 1) }
                    sound.pickup()
                    triggerBump("mango")
                    showToast("+1 Mango (-₱15)")
                    persist()
                    openVisitorTradeMenu(npc)
                }
            }
            else -> {
                val bestFish = cur.fishBag.maxByOrNull { it.value }
                choices += DialogueChoice(
                    label = if (bestFish != null) "Sell ${bestFish.name}" else "Sell Mango",
                    sub = if (bestFish != null) "+₱${bestFish.value}" else if (cur.mangoes > 0) "+₱20" else "Need item",
                    style = ChoiceStyle.PRIMARY,
                    enabled = bestFish != null || cur.mangoes > 0,
                ) {
                    if (bestFish != null) {
                        _uiState.update { it.copy(fishBag = it.fishBag - bestFish, coins = it.coins + bestFish.value) }
                        showToast("+₱${bestFish.value} (-1 ${bestFish.name})")
                    } else {
                        _uiState.update { it.copy(mangoes = it.mangoes - 1, coins = it.coins + 20) }
                        showToast("+₱20 (-1 Mango)")
                    }
                    sound.pickup()
                    triggerBump("coins")
                    persist()
                    openVisitorTradeMenu(npc)
                }
            }
        }
        choices += DialogueChoice("Back", style = ChoiceStyle.DARK) { openVisitorTradeDialogue(npc) }
        showDialogue(
            DialogueState(
                speaker = "${npc.name} · Trade Only",
                badgeColor = Color(0xFFD97706),
                text = "Pili ng palit—walang meter change dito!",
                choices = choices,
            )
        )
    }

    // ---------------------------------------------------------
    // Helpers
    // ---------------------------------------------------------
    private fun applyHomeBayanihanDelta(delta: Int) {
        val cur = _uiState.value
        val home = cur.homeTheme
        val oldVal = cur.barangayMeters[home] ?: 50
        val newVal = (oldVal + delta).coerceIn(0, 100)
        val newMeters = cur.barangayMeters.toMutableMap().apply { put(home, newVal) }
        val displayed = if (cur.isVisitor) cur.bayanihan else newVal
        _uiState.update { it.copy(barangayMeters = newMeters, bayanihan = displayed) }

        if (!cur.isVisitor) {
            when {
                newVal >= 70 && lastBandState != "fiesta" -> {
                    lastBandState = "fiesta"
                    if (cur.phase == GamePhase.PLAY) {
                        sound.fiesta()
                        showToast("Fiesta vibes! Banderitas unlocked!")
                    }
                }
                newVal <= 30 && lastBandState != "selfish" -> {
                    lastBandState = "selfish"
                    if (cur.phase == GamePhase.PLAY) {
                        showToast("Lumalaganap ang Kanya-Kanya... NPCs are gossiping!")
                    }
                }
                newVal in 31..69 -> lastBandState = "normal"
            }
        }
    }

    private fun showDialogue(d: DialogueState) {
        _uiState.update { it.copy(dialogue = d) }
    }

    fun closeDialogue() {
        sound.click()
        _uiState.update { it.copy(dialogue = null) }
    }

    private fun pinWaypoint(kind: String, x: Float, z: Float, label: String) {
        _uiState.update { it.copy(waypoint = Waypoint(true, kind, x, z, label)) }
    }

    private fun clearWaypoint() {
        _uiState.update { it.copy(waypoint = Waypoint()) }
    }

    private fun bumpNpc(id: NpcId, hop: Boolean, talk: Boolean, shake: Boolean = false) {
        val world = _uiState.value.world ?: return
        val updated = world.npcs.map {
            if (it.id == id) it.copy(
                hopTimer = if (hop) 0.65f else it.hopTimer,
                talkTimer = if (talk) 0.9f else it.talkTimer,
                shakeTimer = if (shake) 0.7f else it.shakeTimer,
                expression = if (shake) Expression.SKEPTICAL else Expression.JOY,
            ) else it
        }
        _uiState.update { it.copy(world = world.copy(npcs = updated)) }
    }

    private fun spawnBurst(x: Float, y: Float, z: Float, color: Color, count: Int) {
        val list = List(count) { i ->
            val a = (i.toFloat() / count) * 6.28318f + Random.nextFloat() * 0.4f
            val sp = 1.6f + Random.nextFloat() * 2.2f
            BurstParticle(
                x = x,
                y = y,
                z = z,
                vx = cos(a) * sp,
                vy = 3.2f + Random.nextFloat() * 2.4f,
                vz = sin(a) * sp,
                color = color,
                life = 0.75f + Random.nextFloat() * 0.3f,
                maxLife = 1.0f,
                size = 5f + Random.nextFloat() * 5f,
            )
        }
        _uiState.update { it.copy(particles = (it.particles + list).takeLast(80)) }
    }

    private fun showToast(msg: String) {
        val token = ++toastToken
        _uiState.update { it.copy(toastMessage = msg) }
        viewModelScope.launch {
            delay(2600)
            if (toastToken == token) {
                _uiState.update { it.copy(toastMessage = null) }
            }
        }
    }

    private fun triggerBump(row: String) {
        val token = ++bumpToken
        _uiState.update { it.copy(bumpRow = row) }
        viewModelScope.launch {
            delay(360)
            if (bumpToken == token) {
                _uiState.update { it.copy(bumpRow = null) }
            }
        }
    }

    fun resetProgress() {
        sound.click()
        repository.clear()
        lastBandState = "normal"
        _uiState.value = GameUiState(
            world = WorldBuilder.buildWorld(BarangayKey.BAYBAYIN, BarangayKey.BAYBAYIN),
            vehicles = WorldBuilder.initialVehicles(),
        )
        startIntroDialogue()
    }

    private fun persist() {
        repository.save(_uiState.value)
    }
}
