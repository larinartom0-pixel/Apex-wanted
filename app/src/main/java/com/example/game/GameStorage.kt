package com.example.game

import android.content.Context
import android.content.SharedPreferences

class GameStorage(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("apex_wanted_save", Context.MODE_PRIVATE)

    fun loadCash(): Int = prefs.getInt("cash", 4500)
    fun saveCash(cash: Int) = prefs.edit().putInt("cash", cash).apply()

    fun loadBounty(): Int = prefs.getInt("bounty", 0)
    fun saveBounty(bounty: Int) = prefs.edit().putInt("bounty", bounty).apply()

    fun loadBestTrapKmh(): Int = prefs.getInt("best_trap", 0)
    fun saveBestTrapKmh(kmh: Int) {
        if (kmh > loadBestTrapKmh()) {
            prefs.edit().putInt("best_trap", kmh).apply()
        }
    }

    fun loadAudioMuted(): Boolean = prefs.getBoolean("audio_muted", false)
    fun saveAudioMuted(muted: Boolean) = prefs.edit().putBoolean("audio_muted", muted).apply()

    fun loadTiltSteering(): Boolean = prefs.getBoolean("tilt_steer", false)
    fun saveTiltSteering(enabled: Boolean) = prefs.edit().putBoolean("tilt_steer", enabled).apply()

    fun loadOwnedCars(): Set<CarBodyType> {
        val raw = prefs.getStringSet("owned_cars", setOf(CarBodyType.COUPE_GTR.name))
            ?: setOf(CarBodyType.COUPE_GTR.name)
        return raw.mapNotNull { runCatching { CarBodyType.valueOf(it) }.getOrNull() }
            .ifEmpty { listOf(CarBodyType.COUPE_GTR) }
            .toSet()
    }

    fun saveOwnedCars(cars: Set<CarBodyType>) {
        prefs.edit().putStringSet("owned_cars", cars.map { it.name }.toSet()).apply()
    }

    fun loadUnlockedSpoilers(): Set<SpoilerStyle> {
        val default = setOf(SpoilerStyle.NONE.name, SpoilerStyle.GT_WING.name)
        val raw = prefs.getStringSet("owned_spoilers", default) ?: default
        return raw.mapNotNull { runCatching { SpoilerStyle.valueOf(it) }.getOrNull() }
            .ifEmpty { listOf(SpoilerStyle.NONE, SpoilerStyle.GT_WING) }
            .toSet()
    }

    fun saveUnlockedSpoilers(spoilers: Set<SpoilerStyle>) {
        prefs.edit().putStringSet("owned_spoilers", spoilers.map { it.name }.toSet()).apply()
    }

    fun loadCarConfig(): CarCustomization {
        val body = runCatching {
            CarBodyType.valueOf(prefs.getString("car_body", CarBodyType.COUPE_GTR.name)!!)
        }.getOrDefault(CarBodyType.COUPE_GTR)
        val finish = runCatching {
            PaintFinish.valueOf(prefs.getString("car_finish", PaintFinish.METALLIC.name)!!)
        }.getOrDefault(PaintFinish.METALLIC)
        val livery = runCatching {
            LiveryStyle.valueOf(prefs.getString("car_livery", LiveryStyle.MOST_WANTED.name)!!)
        }.getOrDefault(LiveryStyle.MOST_WANTED)
        val spoiler = runCatching {
            SpoilerStyle.valueOf(prefs.getString("car_spoiler", SpoilerStyle.GT_WING.name)!!)
        }.getOrDefault(SpoilerStyle.GT_WING)
        val rim = runCatching {
            RimStyle.valueOf(prefs.getString("car_rim", RimStyle.FIVE_SPOKE.name)!!)
        }.getOrDefault(RimStyle.FIVE_SPOKE)

        return CarCustomization(
            bodyType = body,
            paintIndex = prefs.getInt("car_paint", 0),
            accentIndex = prefs.getInt("car_accent", 0),
            paintFinish = finish,
            livery = livery,
            spoiler = spoiler,
            rimStyle = rim,
            rimColorIndex = prefs.getInt("car_rim_color", 0),
            caliperIndex = prefs.getInt("car_caliper", 0),
            neonIndex = prefs.getInt("car_neon", 0),
            tintLevel = prefs.getInt("car_tint", 1)
        )
    }

    fun saveCarConfig(config: CarCustomization) {
        prefs.edit()
            .putString("car_body", config.bodyType.name)
            .putInt("car_paint", config.paintIndex)
            .putInt("car_accent", config.accentIndex)
            .putString("car_finish", config.paintFinish.name)
            .putString("car_livery", config.livery.name)
            .putString("car_spoiler", config.spoiler.name)
            .putString("car_rim", config.rimStyle.name)
            .putInt("car_rim_color", config.rimColorIndex)
            .putInt("car_caliper", config.caliperIndex)
            .putInt("car_neon", config.neonIndex)
            .putInt("car_tint", config.tintLevel)
            .apply()
    }

    fun loadUpgrades(): PerformanceUpgrades = PerformanceUpgrades(
        engineLevel = prefs.getInt("upg_engine", 1),
        turboLevel = prefs.getInt("upg_turbo", 1),
        tiresLevel = prefs.getInt("upg_tires", 1),
        suspensionLevel = prefs.getInt("upg_susp", 1),
        chassisLevel = prefs.getInt("upg_chassis", 1)
    )

    fun saveUpgrades(upgrades: PerformanceUpgrades) {
        prefs.edit()
            .putInt("upg_engine", upgrades.engineLevel)
            .putInt("upg_turbo", upgrades.turboLevel)
            .putInt("upg_tires", upgrades.tiresLevel)
            .putInt("upg_susp", upgrades.suspensionLevel)
            .putInt("upg_chassis", upgrades.chassisLevel)
            .apply()
    }
}
