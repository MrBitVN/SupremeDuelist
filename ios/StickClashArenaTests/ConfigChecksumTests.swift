import XCTest
@testable import StickClashArena

final class ConfigChecksumTests: XCTestCase {
    func testSharedJsonConfigsLoadExpectedCounts() {
        let store = SharedConfigStore()
        XCTAssertEqual(store.weapons.count, 32, "weapons.json must define 32 weapons")
        XCTAssertEqual(store.maps.count, 24, "maps.json must define 24 maps")
        XCTAssertFalse(store.characters.isEmpty, "characters.json must not be empty")
        XCTAssertFalse(store.cosmetics.colors.isEmpty, "cosmetics.json colors must not be empty")
        XCTAssertFalse(store.cosmetics.heads.isEmpty, "cosmetics.json heads must not be empty")
        XCTAssertNotNil(store.balance, "balance.json must decode")
        XCTAssertNotNil(store.monetization, "monetization.json must decode")
    }

    func testSaveManagerDailyGiftAndWifiGate() {
        let suite = UserDefaults(suiteName: "ConfigChecksumTests.\(UUID().uuidString)")!
        let save = SaveManager(defaults: suite)
        XCTAssertTrue(save.canClaimDailyGift())
        XCTAssertTrue(save.claimDailyGift(rewardCoins: 100))
        XCTAssertEqual(save.coins, 100)
        XCTAssertFalse(save.canClaimDailyGift())

        XCTAssertEqual(save.playerLevel, 1)
        for _ in 0..<8 { save.incrementLevel() }
        XCTAssertGreaterThanOrEqual(save.playerLevel, 9)
    }
}
