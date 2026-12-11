package com.example.ui.components

internal object IranCartographyVectors {

    val IranBorderOutline: List<Pair<Double, Double>> = listOf(
        39.78 to 44.62, 39.65 to 44.82, 39.42 to 45.40, 38.90 to 46.50,
        39.15 to 47.05, 39.65 to 47.90, 39.35 to 48.35, 38.45 to 48.88,
        37.80 to 48.92, 37.45 to 49.45, 37.18 to 50.15, 36.88 to 50.65,
        36.68 to 52.35, 36.88 to 53.98, 37.35 to 54.02, 37.98 to 55.90,
        37.95 to 57.10, 37.65 to 58.35, 37.15 to 59.35, 36.55 to 61.15,
        35.80 to 61.20, 35.15 to 61.12, 34.45 to 60.85, 33.65 to 60.58,
        32.60 to 60.85, 31.50 to 61.65, 31.10 to 61.85, 29.85 to 60.85,
        28.90 to 61.65, 27.95 to 62.65, 27.30 to 62.75, 26.20 to 61.85,
        25.12 to 61.48, 25.30 to 59.50, 25.60 to 57.85, 25.80 to 57.35,
        26.65 to 57.05, 27.18 to 56.28, 26.85 to 55.55, 26.55 to 54.85,
        26.80 to 53.90, 27.25 to 52.70, 27.85 to 51.90, 28.98 to 50.83,
        29.60 to 50.50, 30.08 to 50.10, 30.00 to 48.55, 30.45 to 48.16,
        30.95 to 47.95, 31.85 to 47.70, 32.45 to 47.35, 33.10 to 46.15,
        33.85 to 45.45, 34.50 to 45.58, 34.95 to 45.80, 35.95 to 45.95,
        36.45 to 45.35, 37.15 to 44.80, 38.05 to 44.45, 38.55 to 44.30,
        39.20 to 44.15, 39.78 to 44.62
    )

    val CaspianCoastline: List<Pair<Double, Double>> = listOf(
        38.45 to 48.88, 37.80 to 48.92, 37.45 to 49.45, 37.18 to 50.15,
        36.88 to 50.65, 36.68 to 52.35, 36.88 to 53.98, 37.40 to 53.90,
        38.90 to 53.50, 40.00 to 52.95, 40.50 to 50.10, 39.60 to 49.40,
        38.45 to 48.88
    )

    val PersianGulfCoast: List<Pair<Double, Double>> = listOf(
        30.00 to 48.55, 30.08 to 50.10, 29.60 to 50.50, 28.98 to 50.83,
        27.85 to 51.90, 27.25 to 52.70, 26.80 to 53.90, 26.55 to 54.85,
        26.85 to 55.55, 27.18 to 56.28, 26.65 to 57.05, 25.80 to 57.35,
        25.30 to 59.50, 25.12 to 61.48, 24.40 to 61.48, 24.40 to 56.40,
        25.25 to 55.20, 24.45 to 53.50, 25.30 to 51.40, 26.35 to 50.15,
        28.90 to 48.35, 30.00 to 48.55
    )

    val LakeUrmiaPolygon: List<Pair<Double, Double>> = listOf(
        38.18 to 45.22, 38.05 to 45.55, 37.65 to 45.78, 37.25 to 45.72,
        37.12 to 45.45, 37.38 to 45.18, 37.82 to 45.16, 38.18 to 45.22
    )

    val QeshmIslandPolygon: List<Pair<Double, Double>> = listOf(
        26.98 to 56.28, 26.88 to 55.82, 26.65 to 55.35, 26.58 to 55.58,
        26.74 to 55.98, 26.92 to 56.25, 26.98 to 56.28
    )

    val PrimaryHighways: List<List<Pair<Double, Double>>> = listOf(
        // Tehran -> Karaj -> Qazvin -> Zanjan -> Tabriz -> Maku/Bazargan
        listOf(
            35.69 to 51.39, 35.84 to 50.94, 36.27 to 50.00, 36.67 to 48.48,
            37.42 to 47.72, 38.10 to 46.27, 38.43 to 45.77, 39.30 to 44.50
        ),
        // Tehran -> Semnan -> Shahrood -> Sabzevar -> Neyshabur -> Mashhad
        listOf(
            35.69 to 51.39, 35.22 to 52.34, 35.58 to 53.39, 36.17 to 54.35,
            36.42 to 54.98, 36.21 to 57.68, 36.21 to 58.80, 36.30 to 59.61
        ),
        // Tehran -> Qom -> Kashan -> Isfahan -> Shiraz -> Bushehr
        listOf(
            35.69 to 51.39, 34.64 to 50.87, 33.98 to 51.41, 32.65 to 51.67,
            31.16 to 52.65, 29.87 to 52.80, 29.59 to 52.58, 29.62 to 51.65, 29.27 to 51.22, 28.92 to 50.82
        ),
        // Tehran -> Saveh -> Hamedan -> Kermanshah -> Qasr-e Shirin
        listOf(
            35.69 to 51.39, 35.02 to 50.36, 34.80 to 48.51, 34.50 to 47.97,
            34.31 to 47.07, 34.11 to 46.53, 34.46 to 45.86, 34.52 to 45.58
        ),
        // Qom -> Arak -> Borujerd -> Khorramabad -> Andimeshk -> Ahvaz -> Abadan
        listOf(
            34.64 to 50.87, 34.10 to 49.70, 33.90 to 48.75, 33.49 to 48.36,
            32.46 to 48.35, 31.32 to 48.67, 30.34 to 48.30
        ),
        // Tehran -> Qazvin -> Manjil -> Rasht -> Anzali -> Astara
        listOf(
            35.69 to 51.39, 36.27 to 50.00, 36.74 to 49.41, 37.28 to 49.58,
            37.47 to 49.46, 37.80 to 48.91, 38.43 to 48.87
        ),
        // Tehran -> Damavand -> Firouzkouh -> Qaemshahr -> Sari -> Gorgan -> Bojnurd -> Quchan -> Mashhad
        listOf(
            35.69 to 51.39, 35.72 to 52.07, 35.76 to 52.77, 36.46 to 52.86,
            36.56 to 53.06, 36.84 to 54.44, 37.25 to 55.17, 37.47 to 57.33,
            37.40 to 57.93, 37.11 to 58.51, 36.30 to 59.61
        ),
        // Isfahan -> Yazd -> Kerman -> Bam -> Zahedan -> Mirjaveh
        listOf(
            32.65 to 51.67, 32.86 to 53.09, 32.25 to 54.02, 31.90 to 54.36,
            30.28 to 57.08, 29.11 to 58.36, 29.50 to 60.86, 29.03 to 61.46
        ),
        // Mashhad -> Torbat Heydarieh -> Qaen -> Birjand -> Zahedan -> Khash -> Iranshahr -> Chabahar
        listOf(
            36.30 to 59.61, 35.27 to 59.22, 33.73 to 59.18, 32.87 to 59.22,
            31.54 to 60.04, 29.50 to 60.86, 28.22 to 61.22, 27.20 to 60.68, 25.29 to 60.64
        ),
        // Yazd -> Anar -> Rafsanjan -> Sirjan -> Bandar Abbas
        listOf(
            31.90 to 54.36, 30.87 to 55.27, 29.45 to 55.68, 28.31 to 55.90, 27.18 to 56.27
        ),
        // Shiraz -> Fasa -> Darab -> Hajiabad -> Bandar Abbas
        listOf(
            29.59 to 52.58, 28.94 to 53.65, 28.75 to 54.54, 28.31 to 55.90, 27.18 to 56.27
        )
    )

    val RegionalRoads: List<List<Pair<Double, Double>>> = listOf(
        // Caspian Coastal Highway: Rasht -> Lahijan -> Ramsar -> Tonekabon -> Chalus -> Amol -> Babol -> Sari
        listOf(
            37.28 to 49.58, 37.21 to 50.00, 37.14 to 50.29, 36.90 to 50.66,
            36.82 to 50.87, 36.66 to 51.42, 36.57 to 52.02, 36.47 to 52.35,
            36.55 to 52.68, 36.56 to 53.06
        ),
        // Karaj -> Chalus & Tehran -> Amol (Haraz)
        listOf(35.84 to 50.94, 36.04 to 51.21, 36.45 to 51.30, 36.66 to 51.42),
        listOf(35.73 to 51.91, 35.88 to 52.17, 36.47 to 52.35),
        // Northwest Loop: Tabriz -> Ahar -> Meshginshahr -> Ardabil -> Parsabad & Tabriz -> Maragheh -> Urmia -> Khoy
        listOf(38.10 to 46.27, 38.48 to 47.07, 38.40 to 47.68, 38.25 to 48.29, 39.02 to 48.08, 39.65 to 47.92),
        listOf(38.25 to 48.29, 37.62 to 48.53, 37.28 to 49.58),
        listOf(38.10 to 46.27, 37.39 to 46.24, 36.97 to 46.10, 36.76 to 45.72, 37.55 to 45.08, 38.20 to 44.77, 38.55 to 44.95),
        // Western Zagros Axis: Urmia -> Mahabad -> Saqqez -> Sanandaj -> Kermanshah -> Ilam -> Dehloran -> Ahvaz
        listOf(36.76 to 45.72, 36.25 to 46.27, 35.91 to 47.02, 35.32 to 46.99, 34.31 to 47.07, 33.64 to 46.42, 32.69 to 47.27, 32.46 to 48.35),
        // Central Zagros: Isfahan -> Shahr-e Kord -> Izeh -> Ahvaz & Isfahan -> Yasuj -> Shiraz
        listOf(32.65 to 51.67, 32.33 to 50.86, 31.83 to 49.87, 31.32 to 48.67),
        listOf(32.01 to 51.87, 31.41 to 51.57, 30.67 to 51.59, 30.26 to 51.98, 29.59 to 52.58),
        // Southern Persian Gulf Coast: Abadan -> Mahshahr -> Genaveh -> Bushehr -> Kangan -> Asaluyeh -> Bandar Lengeh -> Bandar Abbas -> Minab -> Jask -> Chabahar
        listOf(
            30.34 to 48.30, 30.56 to 49.20, 29.58 to 50.52, 28.92 to 50.82,
            27.83 to 52.06, 27.48 to 52.61, 27.21 to 53.04, 26.56 to 54.88,
            27.18 to 56.27, 27.15 to 57.08, 25.64 to 57.77, 25.36 to 60.40, 25.29 to 60.64
        ),
        // Eastern Desert & Kerman Loop: Damghan -> Tabas -> Birjand & Kerman -> Jiroft -> Kahnuj -> Minab & Kerman -> Sirjan -> Neyriz -> Shiraz
        listOf(36.17 to 54.35, 33.60 to 56.92, 32.87 to 59.22),
        listOf(30.28 to 57.08, 28.68 to 57.74, 27.95 to 57.70, 27.15 to 57.08),
        listOf(29.45 to 55.68, 29.20 to 54.33, 29.59 to 52.58),
        // Birjand -> Zabol & Mashhad -> Torbat-e Jam -> Taybad
        listOf(32.87 to 59.22, 31.54 to 60.04, 31.03 to 61.50),
        listOf(36.30 to 59.61, 35.24 to 60.62, 34.74 to 60.78)
    )
}
