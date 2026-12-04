// Mirrors: core/src/main/kotlin/com/stickclasharena/core/AudioManager.kt
//          core/src/main/kotlin/com/stickclasharena/combat/HitFeedback.kt

import AVFoundation
import Combine
import UIKit

final class AudioManager: ObservableObject {
    private let saveManager: SaveManager
    private var players: [String: AVAudioPlayer] = [:]
    private var musicPlayer: AVAudioPlayer?
    private var pausedByAd = false

    init(saveManager: SaveManager) {
        self.saveManager = saveManager
        configureSession()
        preload()
    }

    private func configureSession() {
        try? AVAudioSession.sharedInstance().setCategory(.ambient, mode: .default, options: [.mixWithOthers])
        try? AVAudioSession.sharedInstance().setActive(true)
    }

    private func preload() {
        let sfxNames = ["ui_click", "swing", "hit_1", "hit_2", "hit_3", "ko", "explosion"]
        for name in sfxNames {
            if let url = Bundle.main.url(forResource: name, withExtension: "wav", subdirectory: "audio")
                ?? Bundle.main.url(forResource: name, withExtension: "wav"),
               let player = try? AVAudioPlayer(contentsOf: url) {
                player.prepareToPlay()
                players[name] = player
            }
        }
        if let mUrl = Bundle.main.url(forResource: "music_loop", withExtension: "wav", subdirectory: "audio")
            ?? Bundle.main.url(forResource: "music_loop", withExtension: "wav"),
           let mPlayer = try? AVAudioPlayer(contentsOf: mUrl) {
            mPlayer.numberOfLoops = -1
            mPlayer.volume = 0.45
            musicPlayer = mPlayer
        }
    }

    func playSfx(_ name: String) {
        guard saveManager.sfxEnabled, !pausedByAd else { return }
        players[name]?.currentTime = 0
        players[name]?.play()
    }

    func updateMusicState() {
        if saveManager.musicEnabled && !pausedByAd {
            if musicPlayer?.isPlaying == false { musicPlayer?.play() }
        } else {
            musicPlayer?.pause()
        }
    }

    func onAdWillShow() {
        pausedByAd = true
        musicPlayer?.pause()
    }

    func onAdDidDismiss() {
        pausedByAd = false
        updateMusicState()
    }

    func haptic(_ style: UIImpactFeedbackGenerator.FeedbackStyle = .medium) {
        guard saveManager.vibrationEnabled else { return }
        UIImpactFeedbackGenerator(style: style).impactOccurred()
    }
}
