package com.example.game

import androidx.compose.ui.graphics.Color

enum class GameScreen {
    TITLE,
    PLAYING,
    GARAGE,
    PAUSED
}

enum class CarBodyType(
    val displayName: String,
    val basePrice: Int,
    val baseTopSpeedKmh: Float,
    val basePower: Float,
    val baseGrip: Float,
    val baseMassKg: Float,
    val length: Float,
    val width: Float,
    val height: Float,
    val wheelbase: Float,
    val wheelRadius: Float
) {
    COUPE_GTR(
        displayName = "COUPE GTR",
        basePrice = 0,
        baseTopSpeedKmh = 278f,
        basePower = 1.0f,
        baseGrip = 1.04f,
        baseMassKg = 1420f,
        length = 4.45f,
        width = 1.92f,
        height = 1.24f,
        wheelbase = 2.68f,
        wheelRadius = 0.36f
    ),
    V8_MUSCLE(
        displayName = "V8 MUSCLE",
        basePrice = 6500,
        baseTopSpeedKmh = 288f,
        basePower = 1.18f,
        baseGrip = 0.96f,
        baseMassKg = 1610f,
        length = 4.68f,
        width = 1.98f,
        height = 1.28f,
        wheelbase = 2.78f,
        wheelRadius = 0.37f
    ),
    APEX_HYPER(
        displayName = "APEX HYPER",
        basePrice = 16000,
        baseTopSpeedKmh = 335f,
        basePower = 1.38f,
        baseGrip = 1.22f,
        baseMassKg = 1280f,
        length = 4.56f,
        width = 2.06f,
        height = 1.08f,
        wheelbase = 2.72f,
        wheelRadius = 0.37f
    )
}

enum class PaintFinish(val label: String, val metallic: Float, val roughness: Float) {
    METALLIC("МЕТАЛІК", 0.72f, 0.20f),
    MATTE("МАТОВИЙ", 0.12f, 0.62f),
    CHROME("ХРОМ", 0.96f, 0.08f)
}

enum class LiveryStyle(val label: String) {
    NONE("БЕЗ"),
    STRIPES("СМУГИ"),
    MOST_WANTED("БІЧНИЙ"),
    APEX_PRO("АПЕКС")
}

enum class SpoilerStyle(val label: String, val price: Int) {
    NONE("СТОК", 0),
    LIP("ЛІП", 800),
    GT_WING("GT WING", 1800),
    CARBON_PRO("PRO", 3200)
}

enum class RimStyle(val label: String) {
    FIVE_SPOKE("5-ПРОМ"),
    MESH("СІТКА"),
    TURBINE("ТУРБО"),
    STAR("ЗІРКА")
}

enum class CameraMode(val label: String) {
    CHASE("ВИД ЗЗАДУ"),
    CLOSE("БЛИЗЬКО"),
    HOOD("КАПОТ")
}

data class PaintSwatch(val id: Int, val name: String, val r: Float, val g: Float, val b: Float) {
    fun toColor(): Color = Color(r, g, b)
}

object CarCatalog {
    val bodyColors = listOf(
        PaintSwatch(0, "Срібло", 0.78f, 0.80f, 0.84f),
        PaintSwatch(1, "Бурштин", 0.96f, 0.62f, 0.12f),
        PaintSwatch(2, "Кармін", 0.84f, 0.14f, 0.16f),
        PaintSwatch(3, "Кобальт", 0.12f, 0.38f, 0.88f),
        PaintSwatch(4, "Графіт", 0.18f, 0.19f, 0.21f),
        PaintSwatch(5, "Смарагд", 0.09f, 0.56f, 0.36f),
        PaintSwatch(6, "Перлина", 0.94f, 0.92f, 0.88f),
        PaintSwatch(7, "Мідь", 0.80f, 0.36f, 0.14f),
        PaintSwatch(8, "Неон", 0.44f, 0.16f, 0.78f),
        PaintSwatch(9, "Золото", 0.92f, 0.78f, 0.22f)
    )

    val rimColors = listOf(
        PaintSwatch(0, "Срібло", 0.82f, 0.83f, 0.86f),
        PaintSwatch(1, "Чорний", 0.14f, 0.14f, 0.16f),
        PaintSwatch(2, "Золото", 0.88f, 0.69f, 0.24f),
        PaintSwatch(3, "Бронза", 0.58f, 0.38f, 0.22f),
        PaintSwatch(4, "Білий", 0.94f, 0.94f, 0.92f),
        PaintSwatch(5, "Хром", 0.92f, 0.95f, 1.0f)
    )

    val caliperColors = listOf(
        PaintSwatch(0, "Черв", 0.90f, 0.15f, 0.15f),
        PaintSwatch(1, "Жовт", 0.98f, 0.82f, 0.12f),
        PaintSwatch(2, "Синій", 0.18f, 0.52f, 0.98f),
        PaintSwatch(3, "Буршт", 0.98f, 0.55f, 0.10f),
        PaintSwatch(4, "Сріб", 0.78f, 0.80f, 0.82f)
    )

    val neonColors = listOf(
        PaintSwatch(0, "Вимк", 0f, 0f, 0f),
        PaintSwatch(1, "Бурштин", 1.0f, 0.60f, 0.10f),
        PaintSwatch(2, "Ціан", 0.15f, 0.88f, 1.0f),
        PaintSwatch(3, "Червоний", 1.0f, 0.18f, 0.22f),
        PaintSwatch(4, "Лайм", 0.22f, 1.0f, 0.45f),
        PaintSwatch(5, "Фіолет", 0.68f, 0.22f, 1.0f)
    )

    val accentColors = listOf(
        PaintSwatch(0, "Кобальт", 0.12f, 0.38f, 0.92f),
        PaintSwatch(1, "Чорний", 0.10f, 0.10f, 0.12f),
        PaintSwatch(2, "Бурштин", 0.98f, 0.62f, 0.10f),
        PaintSwatch(3, "Білий", 0.95f, 0.95f, 0.95f),
        PaintSwatch(4, "Кармін", 0.88f, 0.14f, 0.18f),
        PaintSwatch(5, "Ціан", 0.18f, 0.88f, 0.96f)
    )
}

data class CarCustomization(
    val bodyType: CarBodyType = CarBodyType.COUPE_GTR,
    val paintIndex: Int = 0,
    val accentIndex: Int = 0,
    val paintFinish: PaintFinish = PaintFinish.METALLIC,
    val livery: LiveryStyle = LiveryStyle.MOST_WANTED,
    val spoiler: SpoilerStyle = SpoilerStyle.GT_WING,
    val rimStyle: RimStyle = RimStyle.FIVE_SPOKE,
    val rimColorIndex: Int = 0,
    val caliperIndex: Int = 0,
    val neonIndex: Int = 0,
    val tintLevel: Int = 1 // 0..2
) {
    val bodyPaint: PaintSwatch get() = CarCatalog.bodyColors.getOrElse(paintIndex) { CarCatalog.bodyColors[0] }
    val accentPaint: PaintSwatch get() = CarCatalog.accentColors.getOrElse(accentIndex) { CarCatalog.accentColors[0] }
    val rimPaint: PaintSwatch get() = CarCatalog.rimColors.getOrElse(rimColorIndex) { CarCatalog.rimColors[0] }
    val caliperPaint: PaintSwatch get() = CarCatalog.caliperColors.getOrElse(caliperIndex) { CarCatalog.caliperColors[0] }
    val neonPaint: PaintSwatch get() = CarCatalog.neonColors.getOrElse(neonIndex) { CarCatalog.neonColors[0] }
}

data class PerformanceUpgrades(
    val engineLevel: Int = 1,     // 1..5
    val turboLevel: Int = 1,      // 1..5
    val tiresLevel: Int = 1,      // 1..5
    val suspensionLevel: Int = 1, // 1..5
    val chassisLevel: Int = 1     // 1..5
) {
    fun upgradeCost(currentLevel: Int): Int = when (currentLevel) {
        1 -> 1200
        2 -> 2500
        3 -> 4800
        4 -> 8500
        else -> 0
    }
}

data class MinimapEntity(
    val x: Float,
    val z: Float,
    val yaw: Float = 0f,
    val type: Int // 0 = police, 1 = rival, 2 = checkpoint, 3 = speedTrap, 4 = traffic
)

enum class EventOutcome {
    NONE,
    BUSTED,
    EVADED,
    RACE_FINISHED
}

data class HudState(
    val screen: GameScreen = GameScreen.TITLE,
    val speedKmh: Int = 0,
    val rpmRatio: Float = 0.1f,
    val gearLabel: String = "N",
    val nosRatio: Float = 1f,
    val isNosActive: Boolean = false,
    val isDrifting: Boolean = false,
    val driftScore: Int = 0,
    val driftMultiplier: Int = 1,
    val cash: Int = 4500,
    val bounty: Int = 0,
    val bestTrapKmh: Int = 0,
    val heatLevel: Int = 0,       // 0..5
    val copsChasing: Int = 0,
    val pursuitTimeSec: Int = 0,
    val bustProgress: Float = 0f, // 0..1
    val evadeProgress: Float = 0f,// 0..1
    val isEvading: Boolean = false,
    val raceActive: Boolean = false,
    val racePosition: Int = 1,
    val raceTotalCars: Int = 4,
    val raceCheckpoint: Int = 0,
    val raceTotalCheckpoints: Int = 1,
    val raceTimeSec: Float = 0f,
    val raceLap: Int = 1,
    val raceTotalLaps: Int = 2,
    val toastMessage: String? = null,
    val toastAccent: Int = 0, // 0=amber, 1=cyan, 2=crimson, 3=emerald
    val cameraMode: CameraMode = CameraMode.CHASE,
    val audioMuted: Boolean = false,
    val tiltSteering: Boolean = false,
    val playerX: Float = 0f,
    val playerZ: Float = 0f,
    val playerYaw: Float = 0f,
    val minimapEntities: List<MinimapEntity> = emptyList(),
    val outcome: EventOutcome = EventOutcome.NONE,
    val outcomeReward: Int = 0,
    val outcomeSubtitle: String = "",
    val isAirborne: Boolean = false,
    val carConfig: CarCustomization = CarCustomization(),
    val upgrades: PerformanceUpgrades = PerformanceUpgrades(),
    val ownedCars: Set<CarBodyType> = setOf(CarBodyType.COUPE_GTR),
    val unlockedSpoilers: Set<SpoilerStyle> = setOf(SpoilerStyle.NONE, SpoilerStyle.GT_WING)
)

enum class GarageTab(val label: String) {
    CARS("АВТО"),
    BODY("КУЗОВ"),
    PAINT("ФАРБА"),
    WHEELS("КОЛЕСА"),
    TUNE("ТЮНІНГ")
}
