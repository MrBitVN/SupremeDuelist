package com.stickclasharena.core

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.audio.Music
import com.badlogic.gdx.audio.Sound
import com.badlogic.gdx.math.MathUtils
import com.stickclasharena.data.SaveManager
import com.stickclasharena.monetization.AudioFocusHandler

/**
 * Manages SFX (with 3 hit variations), looping background music,
 * and automatic ducking/pausing during ads or app backgrounding.
 */
class AudioManager(
    private val saveManager: SaveManager,
    private val audioFocus: AudioFocusHandler
) {
    private val hitSounds = mutableListOf<Sound>()
    private var swingSound: Sound? = null
    private var explosionSound: Sound? = null
    private var uiClickSound: Sound? = null
    private var koSound: Sound? = null
    private var music: Music? = null
    private var appPaused = false

    fun load() {
        if (Gdx.app == null) return
        try {
            hitSounds.add(Gdx.audio.newSound(Gdx.files.internal("audio/hit_1.wav")))
            hitSounds.add(Gdx.audio.newSound(Gdx.files.internal("audio/hit_2.wav")))
            hitSounds.add(Gdx.audio.newSound(Gdx.files.internal("audio/hit_3.wav")))
            swingSound = Gdx.audio.newSound(Gdx.files.internal("audio/swing.wav"))
            explosionSound = Gdx.audio.newSound(Gdx.files.internal("audio/explosion.wav"))
            uiClickSound = Gdx.audio.newSound(Gdx.files.internal("audio/ui_click.wav"))
            koSound = Gdx.audio.newSound(Gdx.files.internal("audio/ko.wav"))
            music = Gdx.audio.newMusic(Gdx.files.internal("audio/music_loop.wav")).apply {
                isLooping = true
                volume = 0.35f
            }
            syncMusicState()
        } catch (_: Exception) {
            // Safe fallback if audio device unavailable
        }
    }

    fun syncMusicState() {
        val m = music ?: return
        val shouldPlay = !appPaused && !audioFocus.isAudioMutedForAd && saveManager.isMusicEnabled()
        if (shouldPlay && !m.isPlaying) {
            m.play()
        } else if (!shouldPlay && m.isPlaying) {
            m.pause()
        }
    }

    fun onAppPause() {
        appPaused = true
        music?.pause()
    }

    fun onAppResume() {
        appPaused = false
        syncMusicState()
    }

    private fun canPlaySfx(): Boolean =
        !appPaused && !audioFocus.isAudioMutedForAd && saveManager.isSfxEnabled()

    fun playHit() {
        if (!canPlaySfx() || hitSounds.isEmpty()) return
        val s = hitSounds[MathUtils.random(hitSounds.size - 1)]
        s.play(0.75f)
    }

    fun playSwing() {
        if (!canPlaySfx()) return
        swingSound?.play(0.50f)
    }

    fun playExplosion() {
        if (!canPlaySfx()) return
        explosionSound?.play(0.85f)
    }

    fun playUiClick() {
        if (!canPlaySfx()) return
        uiClickSound?.play(0.55f)
    }

    fun playKo() {
        if (!canPlaySfx()) return
        koSound?.play(0.85f)
    }

    fun dispose() {
        hitSounds.forEach { it.dispose() }
        hitSounds.clear()
        swingSound?.dispose()
        explosionSound?.dispose()
        uiClickSound?.dispose()
        koSound?.dispose()
        music?.dispose()
    }
}
