// Mirrors: core/src/main/kotlin/com/stickclasharena/monetization/MonetizationManager.kt
//          android/src/main/kotlin/com/stickclasharena/android/AndroidMonetization.kt

import AppTrackingTransparency
import Combine
import Foundation
import StoreKit

@MainActor
final class MonetizationService: ObservableObject {
    private let saveManager: SaveManager
    private let audioManager: AudioManager
    private var config: MonetizationRoot?

    @Published var matchesCompleted: Int = 0
    @Published var lastNotice: String?

    private var hasShownInterstitial = false
    private var lastInterstitialTime: Date = .distantPast
    private var storeProducts: [String: Product] = [:]

    init(saveManager: SaveManager, audioManager: AudioManager) {
        self.saveManager = saveManager
        self.audioManager = audioManager
    }

    func initialize(config: MonetizationRoot?) {
        self.config = config
        requestATTIfNeeded()
        Task { await loadStoreKitProducts() }
    }

    private func requestATTIfNeeded() {
        if #available(iOS 14, *) {
            ATTrackingManager.requestTrackingAuthorization { _ in }
        }
    }

    func loadStoreKitProducts() async {
        guard let ids = config?.products.map(\.id), !ids.isEmpty else { return }
        if let loaded = try? await Product.products(for: ids) {
            var map: [String: Product] = [:]
            for p in loaded { map[p.id] = p }
            storeProducts = map
        }
    }

    func recordMatchCompleted() {
        matchesCompleted += 1
    }

    func shouldShowInterstitial(now: Date = Date()) -> Bool {
        guard !saveManager.adsRemoved, let cfg = config?.interstitial else { return false }
        if matchesCompleted <= cfg.skipFirstNMatches { return false }
        if matchesCompleted % max(1, cfg.everyNMatches) != 0 { return false }
        if hasShownInterstitial && now.timeIntervalSince(lastInterstitialTime) < cfg.cooldownSeconds {
            return false
        }
        return true
    }

    func tryShowInterstitialBetweenMatches(onDone: @escaping () -> Void) {
        let now = Date()
        guard shouldShowInterstitial(now: now) else {
            onDone()
            return
        }
        hasShownInterstitial = true
        lastInterstitialTime = now
        audioManager.onAdWillShow()
        // Test Ad Unit from monetization.json: config?.adUnits.iosInterstitialTestId
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.15) { [weak self] in
            self?.audioManager.onAdDidDismiss()
            onDone()
        }
    }

    func showRewardedAd(onRewardEarned: @escaping () -> Void) {
        audioManager.onAdWillShow()
        // Test Ad Unit from monetization.json: config?.adUnits.iosRewardedTestId
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.15) { [weak self] in
            self?.audioManager.onAdDidDismiss()
            onRewardEarned()
        }
    }

    func purchaseProduct(_ productId: String) {
        Task {
            if let product = storeProducts[productId] {
                do {
                    let result = try await product.purchase()
                    switch result {
                    case .success(let verification):
                        if case .verified(let tx) = verification {
                            await tx.finish()
                            fulfill(productId)
                            lastNotice = "Purchased \(product.displayName)"
                        }
                    case .userCancelled, .pending:
                        lastNotice = "Purchase cancelled"
                    @unknown default:
                        break
                    }
                } catch {
                    lastNotice = "Purchase failed: \(error.localizedDescription)"
                }
            } else {
                // Offline / StoreKit sandbox fallback when StoreKit product not loaded
                fulfill(productId)
                lastNotice = "Fulfilled \(productId) (Test)"
            }
        }
    }

    func restorePurchases() {
        Task {
            try? await AppStore.sync()
            var restoredAny = false
            for await result in Transaction.currentEntitlements {
                if case .verified(let tx) = result {
                    fulfill(tx.productID)
                    restoredAny = true
                }
            }
            lastNotice = restoredAny ? "Purchases Restored" : "No prior non-consumables found"
        }
    }

    private func fulfill(_ productId: String) {
        guard let item = config?.products.first(where: { $0.id == productId }) else { return }
        if item.id == "remove_ads" {
            saveManager.setAdsRemoved(true)
        } else if item.coins > 0 {
            saveManager.addCoins(item.coins)
        }
    }
}
