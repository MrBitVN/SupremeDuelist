package com.stickclasharena.data

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.Preferences

interface SaveStorage {
    fun getInt(key: String, defaultValue: Int): Int
    fun putInt(key: String, value: Int)
    fun getFloat(key: String, defaultValue: Float): Float
    fun putFloat(key: String, value: Float)
    fun getString(key: String, defaultValue: String): String
    fun putString(key: String, value: String)
    fun getBoolean(key: String, defaultValue: Boolean): Boolean
    fun putBoolean(key: String, value: Boolean)
    fun clear()
    fun flush()
}

class GdxSaveStorage(private val prefs: Preferences) : SaveStorage {
    override fun getInt(key: String, defaultValue: Int): Int = prefs.getInteger(key, defaultValue)
    override fun putInt(key: String, value: Int) { prefs.putInteger(key, value) }
    override fun getFloat(key: String, defaultValue: Float): Float = prefs.getFloat(key, defaultValue)
    override fun putFloat(key: String, value: Float) { prefs.putFloat(key, value) }
    override fun getString(key: String, defaultValue: String): String = prefs.getString(key, defaultValue)
    override fun putString(key: String, value: String) { prefs.putString(key, value) }
    override fun getBoolean(key: String, defaultValue: Boolean): Boolean = prefs.getBoolean(key, defaultValue)
    override fun putBoolean(key: String, value: Boolean) { prefs.putBoolean(key, value) }
    override fun clear() { prefs.clear() }
    override fun flush() { prefs.flush() }
}

class InMemorySaveStorage : SaveStorage {
    private val ints = mutableMapOf<String, Int>()
    private val floats = mutableMapOf<String, Float>()
    private val strings = mutableMapOf<String, String>()
    private val bools = mutableMapOf<String, Boolean>()

    override fun getInt(key: String, defaultValue: Int): Int = ints[key] ?: defaultValue
    override fun putInt(key: String, value: Int) { ints[key] = value }
    override fun getFloat(key: String, defaultValue: Float): Float = floats[key] ?: defaultValue
    override fun putFloat(key: String, value: Float) { floats[key] = value }
    override fun getString(key: String, defaultValue: String): String = strings[key] ?: defaultValue
    override fun putString(key: String, value: String) { strings[key] = value }
    override fun getBoolean(key: String, defaultValue: Boolean): Boolean = bools[key] ?: defaultValue
    override fun putBoolean(key: String, value: Boolean) { bools[key] = value }
    override fun clear() { ints.clear(); floats.clear(); strings.clear(); bools.clear() }
    override fun flush() = Unit
}

/**
 * Local save repository for coins, unlocked characters, last selections,
 * survival high scores per weapon, and settings.
 */
class SaveManager(
    private val storage: SaveStorage = if (Gdx.app != null) {
        GdxSaveStorage(Gdx.app.getPreferences("stick_clash_arena_save"))
    } else {
        InMemorySaveStorage()
    }
) {
    companion object {
        private const val KEY_COINS = "coins"
        private const val KEY_LEVEL = "player_level"
        private const val KEY_UNLOCKED_CHARS = "unlocked_chars"
        private const val KEY_UNLOCKED_WEAPONS = "unlocked_weapons"
        private const val KEY_UNLOCKED_COSMETICS = "unlocked_cosmetics"
        private const val DEFAULT_UNLOCKED = "ember,volt"
        private const val KEY_LAST_P1_CHAR = "last_p1_char"
        private const val KEY_LAST_P2_CHAR = "last_p2_char"
        private const val KEY_LAST_P1_WPN = "last_p1_wpn"
        private const val KEY_LAST_P2_WPN = "last_p2_wpn"
        private const val KEY_LAST_MAP = "last_map"
        private const val KEY_SFX = "sfx_enabled"
        private const val KEY_MUSIC = "music_enabled"
        private const val KEY_VIBRATION = "vibration_enabled"
        private const val KEY_JOY_SCALE = "joystick_scale"
        private const val KEY_JOY_OPACITY = "joystick_opacity"
        private const val KEY_LEFT_HANDED = "left_handed"
        private const val KEY_SHOW_FPS = "show_fps"
        private const val KEY_TEXT_SCALE = "text_scale"
        private const val KEY_COLOR_SAFE = "color_safe"
        private const val KEY_ADS_REMOVED = "ads_removed"
        private const val KEY_CUSTOM_MAP = "custom_map_json"
        private const val KEY_BOSSES_CLEARED = "bosses_cleared"
        private const val KEY_DAILY_GIFT_DAY = "daily_gift_last_day"
        private const val KEY_SHOW_HEALTH_BARS = "show_health_bars"
        private const val KEY_P1_RANDOM_WPN = "p1_random_wpn"
        private const val KEY_P2_RANDOM_WPN = "p2_random_wpn"
        private const val KEY_SPORTS_DURATION = "sports_duration_sec"
        private const val KEY_SPORTS_TARGET_SCORE = "sports_target_score"
        private const val KEY_P1_COLOR_HEX = "p1_color_hex"
        private const val KEY_P1_ACCENT_HEX = "p1_accent_hex"
        private const val KEY_P1_HEAD_STYLE = "p1_head_style"
        private const val KEY_P2_COLOR_HEX = "p2_color_hex"
        private const val KEY_P2_ACCENT_HEX = "p2_accent_hex"
        private const val KEY_P2_HEAD_STYLE = "p2_head_style"
        private const val PREFIX_SURVIVAL_BEST = "survival_best_"
    }

    fun getCoins(): Int = storage.getInt(KEY_COINS, 0)

    fun getPlayerLevel(): Int = storage.getInt(KEY_LEVEL, 1)
    fun incrementLevel() {
        storage.putInt(KEY_LEVEL, getPlayerLevel() + 1)
        storage.flush()
    }

    fun addCoins(amount: Int) {
        if (amount <= 0) return
        storage.putInt(KEY_COINS, getCoins() + amount)
        storage.flush()
    }

    fun spendCoins(amount: Int): Boolean {
        if (amount < 0) return false
        val current = getCoins()
        if (current < amount) return false
        storage.putInt(KEY_COINS, current - amount)
        storage.flush()
        return true
    }

    fun getUnlockedCharacterIds(): Set<String> {
        val raw = storage.getString(KEY_UNLOCKED_CHARS, DEFAULT_UNLOCKED)
        return raw.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
    }

    fun isCharacterUnlocked(char: CharacterDefinition): Boolean {
        return char.unlockCost <= 0 || getUnlockedCharacterIds().contains(char.id)
    }

    fun unlockCharacter(char: CharacterDefinition): Boolean {
        if (isCharacterUnlocked(char)) return true
        if (!spendCoins(char.unlockCost)) return false
        val updated = getUnlockedCharacterIds().toMutableSet()
        updated.add(char.id)
        storage.putString(KEY_UNLOCKED_CHARS, updated.joinToString(","))
        storage.flush()
        return true
    }

    private fun getUnlockedSet(key: String): Set<String> {
        val raw = storage.getString(key, "")
        return raw.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
    }

    private fun grantUnlock(key: String, id: String) {
        val updated = getUnlockedSet(key).toMutableSet()
        updated.add(id)
        storage.putString(key, updated.joinToString(","))
        storage.flush()
    }

    fun isWeaponUnlocked(id: String, unlockCost: Int): Boolean = true

    fun unlockWeaponWithCoins(id: String, unlockCost: Int): Boolean {
        grantUnlock(KEY_UNLOCKED_WEAPONS, id)
        return true
    }

    fun unlockWeaponByAd(id: String) = grantUnlock(KEY_UNLOCKED_WEAPONS, id)

    fun isCosmeticUnlocked(id: String, unlockCost: Int): Boolean = true

    fun unlockCosmeticWithCoins(id: String, unlockCost: Int): Boolean {
        if (isCosmeticUnlocked(id, unlockCost)) return true
        if (!spendCoins(unlockCost)) return false
        grantUnlock(KEY_UNLOCKED_COSMETICS, id)
        return true
    }

    fun unlockCosmeticByAd(id: String) = grantUnlock(KEY_UNLOCKED_COSMETICS, id)

    fun getLastP1Char(): String = storage.getString(KEY_LAST_P1_CHAR, "ember")
    fun setLastP1Char(id: String) { storage.putString(KEY_LAST_P1_CHAR, id); storage.flush() }

    fun getLastP2Char(): String = storage.getString(KEY_LAST_P2_CHAR, "volt")
    fun setLastP2Char(id: String) { storage.putString(KEY_LAST_P2_CHAR, id); storage.flush() }

    fun getLastP1Weapon(): String = storage.getString(KEY_LAST_P1_WPN, "sword")
    fun setLastP1Weapon(id: String) { storage.putString(KEY_LAST_P1_WPN, id); storage.flush() }

    fun getLastP2Weapon(): String = storage.getString(KEY_LAST_P2_WPN, "hammer")
    fun setLastP2Weapon(id: String) { storage.putString(KEY_LAST_P2_WPN, id); storage.flush() }

    fun getLastMapId(): String = storage.getString(KEY_LAST_MAP, "arena_classic")
    fun setLastMapId(id: String) { storage.putString(KEY_LAST_MAP, id); storage.flush() }

    fun isSfxEnabled(): Boolean = storage.getBoolean(KEY_SFX, true)
    fun setSfxEnabled(enabled: Boolean) { storage.putBoolean(KEY_SFX, enabled); storage.flush() }

    fun isMusicEnabled(): Boolean = storage.getBoolean(KEY_MUSIC, true)
    fun setMusicEnabled(enabled: Boolean) { storage.putBoolean(KEY_MUSIC, enabled); storage.flush() }

    fun isVibrationEnabled(): Boolean = storage.getBoolean(KEY_VIBRATION, true)
    fun setVibrationEnabled(enabled: Boolean) { storage.putBoolean(KEY_VIBRATION, enabled); storage.flush() }

    fun getJoystickScale(): Float = storage.getFloat(KEY_JOY_SCALE, 1.0f)
    fun setJoystickScale(scale: Float) { storage.putFloat(KEY_JOY_SCALE, scale); storage.flush() }

    fun getJoystickOpacity(): Float = storage.getFloat(KEY_JOY_OPACITY, 0.72f)
    fun setJoystickOpacity(opacity: Float) { storage.putFloat(KEY_JOY_OPACITY, opacity); storage.flush() }

    fun isLeftHanded(): Boolean = storage.getBoolean(KEY_LEFT_HANDED, false)
    fun setLeftHanded(enabled: Boolean) { storage.putBoolean(KEY_LEFT_HANDED, enabled); storage.flush() }

    fun isShowFps(): Boolean = storage.getBoolean(KEY_SHOW_FPS, false)
    fun setShowFps(enabled: Boolean) { storage.putBoolean(KEY_SHOW_FPS, enabled); storage.flush() }

    fun getTextScale(): Float = storage.getFloat(KEY_TEXT_SCALE, 1.0f)
    fun setTextScale(scale: Float) { storage.putFloat(KEY_TEXT_SCALE, scale); storage.flush() }

    fun isColorSafeBars(): Boolean = storage.getBoolean(KEY_COLOR_SAFE, false)
    fun setColorSafeBars(enabled: Boolean) { storage.putBoolean(KEY_COLOR_SAFE, enabled); storage.flush() }

    fun isAdsRemoved(): Boolean = storage.getBoolean(KEY_ADS_REMOVED, false)
    fun setAdsRemoved(removed: Boolean) { storage.putBoolean(KEY_ADS_REMOVED, removed); storage.flush() }

    fun getCustomMapJson(): String = storage.getString(KEY_CUSTOM_MAP, "")
    fun setCustomMapJson(json: String) { storage.putString(KEY_CUSTOM_MAP, json); storage.flush() }

    fun resetProgress() {
        storage.clear()
        storage.flush()
    }

    fun getBestWave(weaponId: String): Int =
        storage.getInt(PREFIX_SURVIVAL_BEST + weaponId, 0)

    fun recordSurvivalWave(weaponId: String, waveReached: Int): Boolean {
        val prev = getBestWave(weaponId)
        if (waveReached > prev) {
            storage.putInt(PREFIX_SURVIVAL_BEST + weaponId, waveReached)
            storage.flush()
            return true
        }
        return false
    }

    fun getBossesCleared(): Int = storage.getInt(KEY_BOSSES_CLEARED, 0)

    fun recordBossCleared(count: Int = getBossesCleared() + 1) {
        if (count > getBossesCleared()) {
            storage.putInt(KEY_BOSSES_CLEARED, count)
            storage.flush()
        }
    }

    fun canClaimDailyGift(nowMs: Long = System.currentTimeMillis()): Boolean {
        val today = (nowMs / 86_400_000L).toInt()
        val lastDay = storage.getInt(KEY_DAILY_GIFT_DAY, -1)
        return lastDay != today
    }

    fun claimDailyGift(rewardCoins: Int = 100, nowMs: Long = System.currentTimeMillis()): Boolean {
        if (!canClaimDailyGift(nowMs)) return false
        val today = (nowMs / 86_400_000L).toInt()
        storage.putInt(KEY_DAILY_GIFT_DAY, today)
        storage.flush()
        addCoins(rewardCoins)
        return true
    }

    fun isShowHealthBars(): Boolean = storage.getBoolean(KEY_SHOW_HEALTH_BARS, true)
    fun setShowHealthBars(enabled: Boolean) { storage.putBoolean(KEY_SHOW_HEALTH_BARS, enabled); storage.flush() }

    fun isP1RandomWeapon(): Boolean = storage.getBoolean(KEY_P1_RANDOM_WPN, false)
    fun setP1RandomWeapon(enabled: Boolean) { storage.putBoolean(KEY_P1_RANDOM_WPN, enabled); storage.flush() }

    fun isP2RandomWeapon(): Boolean = storage.getBoolean(KEY_P2_RANDOM_WPN, false)
    fun setP2RandomWeapon(enabled: Boolean) { storage.putBoolean(KEY_P2_RANDOM_WPN, enabled); storage.flush() }

    fun getSportsDurationSeconds(): Int = storage.getInt(KEY_SPORTS_DURATION, 90)
    fun setSportsDurationSeconds(seconds: Int) { storage.putInt(KEY_SPORTS_DURATION, seconds); storage.flush() }

    fun getSportsTargetScore(): Int = storage.getInt(KEY_SPORTS_TARGET_SCORE, 5)
    fun setSportsTargetScore(score: Int) { storage.putInt(KEY_SPORTS_TARGET_SCORE, score); storage.flush() }

    fun getP1ColorHex(): String = storage.getString(KEY_P1_COLOR_HEX, "#00F5FF")
    fun setP1ColorHex(hex: String) { storage.putString(KEY_P1_COLOR_HEX, hex); storage.flush() }

    fun getP1AccentHex(): String = storage.getString(KEY_P1_ACCENT_HEX, "#FF4242")
    fun setP1AccentHex(hex: String) { storage.putString(KEY_P1_ACCENT_HEX, hex); storage.flush() }

    fun getP1HeadStyle(): String = storage.getString(KEY_P1_HEAD_STYLE, "NONE")
    fun setP1HeadStyle(style: String) { storage.putString(KEY_P1_HEAD_STYLE, style); storage.flush() }

    fun getP2ColorHex(): String = storage.getString(KEY_P2_COLOR_HEX, "#FFEE14")
    fun setP2ColorHex(hex: String) { storage.putString(KEY_P2_COLOR_HEX, hex); storage.flush() }

    fun getP2AccentHex(): String = storage.getString(KEY_P2_ACCENT_HEX, "#00F5FF")
    fun setP2AccentHex(hex: String) { storage.putString(KEY_P2_ACCENT_HEX, hex); storage.flush() }

    fun getP2HeadStyle(): String = storage.getString(KEY_P2_HEAD_STYLE, "NONE")
    fun setP2HeadStyle(style: String) { storage.putString(KEY_P2_HEAD_STYLE, style); storage.flush() }
}
