package com.example.game

import androidx.compose.ui.graphics.Color

object WorldBuilder {
    const val WORLD_MIN_X = -22f
    const val WORLD_MAX_X = 22f
    const val WORLD_MIN_Z = -21f
    const val WORLD_MAX_Z = 20f
    const val ROAD_Z = -17.5f

    fun buildWorld(theme: BarangayKey, homeTheme: BarangayKey): BarangayWorld {
        val isVisitor = theme != homeTheme
        val homeName = homeTheme.displayName
        val curName = theme.displayName

        val mainSariX = if (theme == BarangayKey.KANTO) -7.2f else -6.8f
        val mainSariZ = if (theme == BarangayKey.KANTO) -3.4f else -3.8f
        val benchX = if (theme == BarangayKey.KANTO) 6.2f else 5.8f
        val benchZ = if (theme == BarangayKey.KANTO) 0.6f else 1.2f

        val buildings = mutableListOf<WorldBuilding>()
        val trees = mutableListOf<WorldTree>()
        val waterZones = mutableListOf<WaterZone>()
        val items = mutableListOf<WorldItem>()

        // Highway Paradahan Arch & Signpost (shared north entry!)
        buildings += WorldBuilding(BuildingKind.PARADAHAN_ARCH, 0f, -14.2f, 1.0f, Color(0xFF0EA5A5), Color(0xFFFBBF24), "PARADAHAN", collidable = false)
        buildings += WorldBuilding(BuildingKind.SIGNPOST, 3.6f, -13.0f, 1.0f, Color(0xFF2BB673), Color(0xFFFFFFFF), theme.shortLabel, radius = 0.6f)

        // Lamp posts along road & plaza
        listOf(-11f, -3.6f, 4.4f, 11.5f).forEach { lx ->
            buildings += WorldBuilding(BuildingKind.LAMP_POST, lx, -13.6f, 1f, radius = 0.35f)
        }
        listOf(-9f to 4.5f, 8.8f to -4.2f, 0f to 6.8f).forEach { (lx, lz) ->
            buildings += WorldBuilding(BuildingKind.LAMP_POST, lx, lz, 1f, radius = 0.35f)
        }

        // Main Sari-Sari Store (Aling Bebang's!)
        buildings += WorldBuilding(
            BuildingKind.SARI_SARI,
            mainSariX,
            mainSariZ,
            1.05f,
            primaryColor = when (theme) {
                BarangayKey.BAYBAYIN -> Color(0xFF2A9D8F)
                BarangayKey.BUNDOK -> Color(0xFF2BB673)
                BarangayKey.KANTO -> Color(0xFFEE6C4D)
            },
            accentColor = Color(0xFFFBBF24),
            label = "SARI-SARI",
            radius = 2.5f,
        )

        // Wooden Bench (Kuya Bogart's tambayan!)
        buildings += WorldBuilding(BuildingKind.BENCH, benchX, benchZ, 1f, radius = 1.0f)

        when (theme) {
            BarangayKey.BAYBAYIN -> {
                // Ocean beach across the south!
                waterZones += WaterZone(-24f, 24f, 11.8f, 24f, "ocean")
                buildings += WorldBuilding(BuildingKind.BANGKA_BOAT, -5.8f, 14.0f, 1f, Color(0xFFE63946), Color(0xFFFBBF24), collidable = false)
                buildings += WorldBuilding(BuildingKind.BANGKA_BOAT, 8.6f, 15.2f, 0.9f, Color(0xFF0EA5A5), Color(0xFFFFFFFF), collidable = false)
                buildings += WorldBuilding(BuildingKind.WOODEN_BRIDGE, 1.5f, 11.4f, 1.0f, collidable = false)

                // Coastal houses & kubos
                buildings += WorldBuilding(BuildingKind.BAHAY_KUBO, -13.5f, 2.5f, 1.05f, radius = 2.2f)
                buildings += WorldBuilding(BuildingKind.BAHAY_KUBO, 13.8f, -1.5f, 1.0f, radius = 2.2f)
                buildings += WorldBuilding(BuildingKind.CONCRETE_HOUSE, 12.6f, -9.2f, 0.95f, Color(0xFFFCE7C8), Color(0xFF0EA5A5), radius = 2.4f)
                buildings += WorldBuilding(BuildingKind.FISHBALL_CART, -1.8f, -7.8f, 1f, Color(0xFFE63946), Color(0xFFFFD166), label = "FISHBALL", radius = 1.2f)
                buildings += WorldBuilding(BuildingKind.MINI_STALL, -12.6f, -9.2f, 1f, Color(0xFF38BDF8), Color(0xFFF4A261), label = "BUKO", radius = 1.6f)

                // Tropical palms & mango grove (East)
                listOf(-15.5f to 9.5f, -10.5f to 9.8f, -2.2f to 10.1f, 6.2f to 9.8f, 12.2f to 9.6f, 17.0f to 9.2f).forEachIndexed { idx, (tx, tz) ->
                    trees += WorldTree(TreeKind.COCONUT, tx, tz, 1.0f + (idx % 2) * 0.14f, lean = if (idx % 2 == 0) 0.25f else -0.22f)
                }
                listOf(10.8f to 3.8f, 15.2f to 4.5f, 16.5f to -6.5f, -16.8f to -5.5f).forEach { (tx, tz) ->
                    trees += WorldTree(TreeKind.MANGO, tx, tz, 1.05f, hasMangoes = true)
                }
                listOf(-17.8f to -11.5f, -14.8f to -13.0f, 17.8f to -11.8f, -18.2f to 5.2f).forEach { (tx, tz) ->
                    trees += WorldTree(TreeKind.BUSH, tx, tz, 0.9f, color = Color(0xFF4CAF50))
                }
                trees += WorldTree(TreeKind.FLOWER_POT, mainSariX + 2.3f, mainSariZ + 1.4f, 1f, color = Color(0xFFFF5C8A))
                trees += WorldTree(TreeKind.FLOWER_POT, mainSariX - 2.2f, mainSariZ + 1.4f, 1f, color = Color(0xFFFACC15))

                // Fish spots in the ocean
                items += listOf(
                    WorldItem("fish_1", ItemKind.FISH_SPOT, -8.5f, 14.2f, -8.5f, 14.2f, habitat = "ocean", swimPhase = 0.4f),
                    WorldItem("fish_2", ItemKind.FISH_SPOT, 0.8f, 15.0f, 0.8f, 15.0f, habitat = "ocean", swimPhase = 1.8f),
                    WorldItem("fish_3", ItemKind.FISH_SPOT, 6.2f, 14.0f, 6.2f, 14.0f, habitat = "ocean", swimPhase = 3.2f),
                    WorldItem("fish_4", ItemKind.FISH_SPOT, 13.0f, 15.8f, 13.0f, 15.8f, habitat = "ocean", swimPhase = 4.6f),
                )
            }

            BarangayKey.BUNDOK -> {
                // Clear mountain creek running south-east!
                waterZones += WaterZone(6.2f, 22f, 10.5f, 18.8f, "creek")
                waterZones += WaterZone(-22f, 6.2f, 12.6f, 18.5f, "creek")
                buildings += WorldBuilding(BuildingKind.WOODEN_BRIDGE, 1.5f, 12.0f, 1.0f, collidable = false)
                buildings += WorldBuilding(BuildingKind.BANGKA_BOAT, -9.8f, 15.4f, 0.88f, Color(0xFF2BB673), Color(0xFFFACC15), collidable = false)

                buildings += WorldBuilding(BuildingKind.BAHAY_KUBO, -13.2f, 3.2f, 1.08f, radius = 2.2f)
                buildings += WorldBuilding(BuildingKind.BAHAY_KUBO, 13.6f, 2.2f, 1.0f, radius = 2.2f)
                buildings += WorldBuilding(BuildingKind.CONCRETE_HOUSE, -13.8f, -8.8f, 0.96f, Color(0xFFFEF3C7), Color(0xFF2BB673), radius = 2.4f)
                buildings += WorldBuilding(BuildingKind.CONCRETE_HOUSE, 13.2f, -9.0f, 0.96f, Color(0xFFE0F2FE), Color(0xFFD97706), radius = 2.4f)
                buildings += WorldBuilding(BuildingKind.MINI_STALL, 3.8f, -7.8f, 1f, Color(0xFF16A374), Color(0xFFF4A261), label = "FRESH PRUTAS", radius = 1.6f)

                // Pine groves, bamboo clumps & mango orchard
                listOf(-18.5f to -12.0f, -16.8f to -5.5f, -18.0f to 8.2f, 17.6f to -12.2f, 18.2f to -4.8f, 18.0f to 6.8f, 14.5f to 8.8f, -11.5f to 9.2f).forEachIndexed { idx, (tx, tz) ->
                    trees += WorldTree(TreeKind.PINE, tx, tz, 0.95f + (idx % 3) * 0.14f)
                }
                listOf(10.8f to -2.2f, 15.0f to 6.2f, 8.2f to 6.8f, -6.5f to 7.8f).forEach { (tx, tz) ->
                    trees += WorldTree(TreeKind.MANGO, tx, tz, 1.05f, hasMangoes = true)
                }
                listOf(-15.5f to -1.5f, -9.0f to -10.5f, 8.2f to -10.8f).forEach { (tx, tz) ->
                    trees += WorldTree(TreeKind.BAMBOO, tx, tz, 1.0f)
                }
                trees += WorldTree(TreeKind.FLOWER_POT, mainSariX + 2.3f, mainSariZ + 1.4f, 1f, color = Color(0xFFF59E0B))
                trees += WorldTree(TreeKind.FLOWER_POT, benchX - 1.5f, benchZ + 0.5f, 1f, color = Color(0xFFA78BFA))

                items += listOf(
                    WorldItem("fish_1", ItemKind.FISH_SPOT, -12.5f, 15.2f, -12.5f, 15.2f, habitat = "creek", swimPhase = 0.2f),
                    WorldItem("fish_2", ItemKind.FISH_SPOT, -4.5f, 15.8f, -4.5f, 15.8f, habitat = "creek", swimPhase = 1.9f),
                    WorldItem("fish_3", ItemKind.FISH_SPOT, 9.2f, 14.2f, 9.2f, 14.2f, habitat = "creek", swimPhase = 3.1f),
                    WorldItem("fish_4", ItemKind.FISH_SPOT, 14.8f, 15.0f, 14.8f, 15.0f, habitat = "creek", swimPhase = 4.9f),
                )
            }

            BarangayKey.KANTO -> {
                // Bustling food stalls, colorful concrete homes, and corner canal pond
                waterZones += WaterZone(-20f, 20f, 12.6f, 20.5f, "creek")
                buildings += WorldBuilding(BuildingKind.WOODEN_BRIDGE, 0f, 12.0f, 1.0f, collidable = false)

                buildings += WorldBuilding(BuildingKind.CONCRETE_HOUSE, -13.8f, -8.8f, 1.0f, Color(0xFFFDE68A), Color(0xFFE63946), radius = 2.4f)
                buildings += WorldBuilding(BuildingKind.CONCRETE_HOUSE, 13.5f, -8.8f, 1.0f, Color(0xFFFCE7C8), Color(0xFF2B59C3), radius = 2.4f)
                buildings += WorldBuilding(BuildingKind.CONCRETE_HOUSE, 13.8f, 2.2f, 0.96f, Color(0xFFFFE4E6), Color(0xFFEE6C4D), radius = 2.4f)
                buildings += WorldBuilding(BuildingKind.BAHAY_KUBO, -13.8f, 3.2f, 0.98f, radius = 2.2f)
                buildings += WorldBuilding(BuildingKind.MINI_STALL, -1.8f, -8.0f, 1f, Color(0xFF16A374), Color(0xFFF4A261), label = "FRESH PRUTAS", radius = 1.6f)
                buildings += WorldBuilding(BuildingKind.MINI_STALL, 6.2f, -8.0f, 1f, Color(0xFFE63946), Color(0xFFFFD166), label = "HALO-HALO", radius = 1.6f)
                buildings += WorldBuilding(BuildingKind.FISHBALL_CART, -9.8f, 7.2f, 1f, Color(0xFFE63946), Color(0xFFFFD166), label = "KWEK-KWEK", radius = 1.2f)

                listOf(10.8f to 7.4f, 16.5f to -3.8f, -16.8f to -2.8f, -5.8f to 8.4f).forEach { (tx, tz) ->
                    trees += WorldTree(TreeKind.MANGO, tx, tz, 1.0f, hasMangoes = true)
                }
                listOf(-17.8f to -11.8f, 17.8f to -11.8f, 16.2f to 9.2f, -16.2f to 9.2f).forEach { (tx, tz) ->
                    trees += WorldTree(TreeKind.COCONUT, tx, tz, 0.95f, lean = 0.18f)
                }
                trees += WorldTree(TreeKind.FLOWER_POT, mainSariX + 2.3f, mainSariZ + 1.4f, 1f, color = Color(0xFFE63946))
                trees += WorldTree(TreeKind.FLOWER_POT, 0.2f, -7.8f, 1f, color = Color(0xFF38BDF8))
                trees += WorldTree(TreeKind.BUSH, 9.2f, 1.8f, 0.95f, color = Color(0xFF52B788))

                items += listOf(
                    WorldItem("fish_1", ItemKind.FISH_SPOT, -8.2f, 15.2f, -8.2f, 15.2f, habitat = "creek", swimPhase = 0.8f),
                    WorldItem("fish_2", ItemKind.FISH_SPOT, 2.2f, 15.8f, 2.2f, 15.8f, habitat = "creek", swimPhase = 2.4f),
                    WorldItem("fish_3", ItemKind.FISH_SPOT, 10.2f, 15.0f, 10.2f, 15.0f, habitat = "creek", swimPhase = 4.1f),
                )
            }
        }

        // Gatherable mangoes near the Mango Grove
        val mangoSpots = listOf(
            9.5f to 4.8f,
            13.8f to 5.4f,
            -15.4f to -5.0f,
            14.8f to -5.8f,
        )
        mangoSpots.forEachIndexed { idx, (mx, mz) ->
            items += WorldItem("mango_$idx", ItemKind.MANGO, mx, mz, mx, mz)
        }

        // Trash piles (kalat) in front of Aling Bebang's sari-sari store & corner!
        val trashSpots = listOf(
            (mainSariX + 0.8f) to (mainSariZ + 4.4f),
            (mainSariX - 2.6f) to (mainSariZ + 3.8f),
            -1.4f to 3.6f,
            3.8f to -5.2f,
            -3.8f to -9.8f,
        )
        trashSpots.forEachIndexed { idx, (tx, tz) ->
            items += WorldItem("trash_$idx", ItemKind.TRASH, tx, tz, tx, tz)
        }

        // Parked Jeepneys at Paradahan (North Highway) for inter-barangay travel!
        val parkedJeeps = BarangayKey.entries.mapIndexed { idx, bk ->
            val jx = (idx - 1) * 7.2f
            ParkedJeepney(
                key = bk,
                label = bk.displayName,
                x = jx,
                z = -15.6f,
                primary = bk.jeepPrimary,
                accent = bk.jeepAccent,
                isCurrent = bk == theme,
            )
        }

        // NPCs
        val npcs = listOf(
            NpcEntity(
                id = NpcId.CARDO,
                name = "Kapitan Cardo",
                role = "Tamaraw · Captain",
                badgeColor = Color(0xFFD97706),
                x = if (theme == BarangayKey.KANTO) 2.4f else 0.8f,
                z = if (theme == BarangayKey.KANTO) 1.4f else -1.8f,
                greet = if (isVisitor) {
                    "Aba, kapitbahay from $homeName! Welcome sa $curName! Chika at barter tayo—pero syempre lamang pa rin kami sa fiesta vibes, charot!"
                } else {
                    "Magandang araw, ka-barangay! Gusto mo bang silipin ang lagay ng $curName at ng ating Bodega?"
                },
                introGreet = "Aba, bagong salta! Welcome sa neighborhood, 'nak! Feel free to look around—always happy to have Miguel's family here.",
                introFollowup = "Enjoy looking around, 'nak! Good to have you in the barangay.",
                visitorTease = "Haha, palaban ah! Sige na nga, bida-bida rin kayo sa $homeName—pero dito sa $curName, sariling pride pa rin! Apir sa friendly rivalry!",
                shareEmpty = "Ay salamat sa mabuting loob, 'nak! Kuha ka muna ng mangga sa Grove, bangus sa Pier, o kalat sa daan.",
                selfishLine = "Hala ka, 'nak! Solo-solo lang? I-report ko 'yan kay Mareng Marites sa barangay GC, charot!",
            ),
            NpcEntity(
                id = NpcId.BEBANG,
                name = "Aling Bebang",
                role = "Chicken · Sari-Sari",
                badgeColor = Color(0xFFE63946),
                x = mainSariX - 0.3f,
                z = mainSariZ + 2.8f,
                greet = if (isVisitor) {
                    "Buk-buk-buk! Uy suki from $homeName, buti napadalaw! Bili-benta lang tayo rito ha—walang sulutan ng suki at meter, hehe!"
                } else {
                    "Buk-buk-buk! Welcome sa sari-sari store, suki! Tulungan mo muna ako maglinis ng tapat?"
                },
                introGreet = "Buk-buk-buk! Uy, pinsan ni Miguel! Welcome, welcome! Take a breather from the ride, tambay lang muna sa kanto!",
                introFollowup = "Buk-buk-buk! Enjoy settling in, pinsan! Stop by anytime!",
                visitorTease = "Ay grabe siya, buk-buk-buk! O sige, 1 point sa $homeName—pero patikimin kita ng secret halo-halo ng $curName next time!",
                shareEmpty = "Ay wala ka pa palang bitbit, suki! Punta ka sa Mango Grove o Pier tapos balik ka!",
                selfishLine = "Ay wow, damot vibes! Naku, abangan mo ang trending chika mamaya sa kanto—pati sa Paradahan usap-usapan ka!",
            ),
            NpcEntity(
                id = NpcId.BOGART,
                name = "Kuya Bogart",
                role = "Askal · Tambay Buddy",
                badgeColor = Color(0xFF16A374),
                x = benchX + 1.4f,
                z = benchZ + 0.4f,
                greet = if (isVisitor) {
                    "Arf! Oy, tropa from $homeName! Tambay muna at swap snacks—pero chill lang, friendly rivalry lang 'to ng $curName!"
                } else {
                    "Arf! Yo, tropa! Alam mo ba puwede ka ring bumisita sa ibang barangay? D'un sa North 'yung Paradahan!"
                },
                introGreet = "Arf! Yo, welcome off the highway, bro! Pinsan ka pala ni Miguel—solid na 'yan, apir! Chill lang muna sa plaza!",
                introFollowup = "Arf! Just hanging out, bro—feel right at home!",
                visitorTease = "Woof! Boom panis, bro—laugh trip ka! Pero bawi kami sa $curName bukas, solid apir lang muna bago ka umuwi sa $homeName!",
                shareEmpty = "Arf! Chill lang, bro—kuha ka muna ng mangga sa east, bangus sa pier, o magpulot ng kalat!",
                selfishLine = "Aray naman, bro! Pati buto ipinagdamot mo pa? Baka i-post kita ni Marites sa 'Barangay Gossip Alerts'!",
            ),
            NpcEntity(
                id = NpcId.MIGUEL,
                name = "Pinsan Miguel",
                role = "Cousin · Guide",
                badgeColor = Color(0xFF0EA5A5),
                x = 2.0f,
                z = -11.4f,
                greet = "Kumusta na, pinsan? Enjoy mo lang ang pag-ikot dito sa barangay!",
                introGreet = "Tara, ipakilala kita sa buong purok!",
                introFollowup = "Kausapin mo lang sina Kapitan Cardo, Aling Bebang, at Kuya Bogart!",
                visitorTease = "Tara balik sa home barangay natin kung gusto mo na mag-upgrade!",
                shareEmpty = "Salamat, pinsan! Ipunin mo lang muna yung gamit mo.",
                selfishLine = "Uy pinsan, share-share din pag may time!",
            ),
        )

        return BarangayWorld(
            key = theme,
            buildings = buildings,
            trees = trees,
            waterZones = waterZones,
            parkedJeeps = parkedJeeps,
            npcs = npcs,
            items = items,
            roadZ = ROAD_Z,
        )
    }

    fun detectZoneName(theme: BarangayKey, x: Float, z: Float): String = when {
        z < -12.0f -> "Paradahan"
        z > 9.5f -> if (theme == BarangayKey.BAYBAYIN) "Dalampasigan" else "Sapa Bridge"
        x > 8.0f -> "Mango Grove"
        x < -4.5f && z < 2.0f -> "Sari-Sari Row"
        z < -5.5f && x in -4.5f..8.0f -> if (theme == BarangayKey.KANTO) "Food Kanto" else "Purok North"
        x in -6.0f..7.5f && z in -5.5f..6.5f -> "Plaza"
        else -> "Kubo Village"
    }

    fun initialVehicles(): List<PassingVehicle> = listOf(
        PassingVehicle(1, false, -14f, -18.8f, 6.2f, Color(0xFF38BDF8), Color(0xFFFACC15), Color(0xFFFEF08A)),
        PassingVehicle(2, true, 12f, -16.8f, -4.4f, Color(0xFFEE6C4D), Color(0xFFFFD166), Color(0xFFFEF3C7)),
        PassingVehicle(3, false, 19f, -18.8f, 5.5f, Color(0xFF2BB673), Color(0xFFF59E0B), Color(0xFFE0F2FE)),
    )
}
