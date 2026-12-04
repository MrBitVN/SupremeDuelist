package com.stickclasharena.core

import com.badlogic.gdx.ApplicationAdapter
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.Input
import com.badlogic.gdx.InputAdapter
import com.badlogic.gdx.InputMultiplexer
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.OrthographicCamera
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.graphics.profiling.GLProfiler
import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.physics.box2d.Box2DDebugRenderer
import com.badlogic.gdx.utils.ScreenUtils
import com.badlogic.gdx.utils.viewport.FitViewport
import com.stickclasharena.ai.AiController
import com.stickclasharena.characters.FighterController
import com.stickclasharena.characters.StickmanRenderer
import com.stickclasharena.combat.CombatEffectManager
import com.stickclasharena.combat.CombatEvent
import com.stickclasharena.combat.CombatEventBus
import com.stickclasharena.combat.CombatResolver
import com.stickclasharena.combat.ExplosionSystem
import com.stickclasharena.combat.HitStopController
import com.stickclasharena.combat.HitboxComponent
import com.stickclasharena.combat.HurtboxComponent
import com.stickclasharena.combat.KOCause
import com.stickclasharena.combat.ProjectileManager
import com.stickclasharena.combat.ScreenShakeController
import com.stickclasharena.data.AiConfig
import com.stickclasharena.data.AiDifficulty
import com.stickclasharena.data.BalanceConfig
import com.stickclasharena.data.CharacterRegistry
import com.stickclasharena.data.ConfigLoader
import com.stickclasharena.data.MapDefinition
import com.stickclasharena.data.SaveManager
import com.stickclasharena.maps.ArenaCameraController
import com.stickclasharena.maps.MapBuilder
import com.stickclasharena.maps.MapRegistry
import com.stickclasharena.maps.MapRenderer
import com.stickclasharena.maps.OneWayContactListener
import com.stickclasharena.modes.SportsKind
import com.stickclasharena.modes.SportsMode
import com.stickclasharena.modes.SurvivalMode
import com.stickclasharena.modes.SurvivalState
import com.stickclasharena.monetization.AdsService
import com.stickclasharena.monetization.BillingService
import com.stickclasharena.monetization.ConsentService
import com.stickclasharena.monetization.FakeAdsService
import com.stickclasharena.monetization.FakeBillingService
import com.stickclasharena.monetization.FakeConsentService
import com.stickclasharena.monetization.MonetizationManager
import com.stickclasharena.physics.OutOfBoundsDetector
import com.stickclasharena.physics.PhysicsWorld
import com.stickclasharena.physics.RagdollBuilder
import com.stickclasharena.physics.StandUpController
import com.stickclasharena.ui.AppScreen
import com.stickclasharena.ui.MapEditorOverlay
import com.stickclasharena.ui.MenuOverlay
import com.stickclasharena.ui.TouchControlsOverlay
import com.stickclasharena.ui.design.DesignGalleryScreen
import com.stickclasharena.weapons.WeaponContext
import com.stickclasharena.weapons.WeaponRegistry
import com.stickclasharena.weapons.WeaponRenderer

enum class GameModeType {
    ONE_VS_AI,
    TWO_PLAYER_LOCAL,
    THREE_PLAYER_LOCAL,
    FOUR_PLAYER_LOCAL,
    SURVIVAL,
    FOOTBALL,
    BASKETBALL;

    fun next(): GameModeType = values()[(ordinal + 1) % values().size]

    fun label(): String = when (this) {
        ONE_VS_AI -> "Mode: 1v1 vs AI"
        TWO_PLAYER_LOCAL -> "Mode: 2P Local"
        THREE_PLAYER_LOCAL -> "Mode: 3P Local"
        FOUR_PLAYER_LOCAL -> "Mode: 4P Local"
        SURVIVAL -> "Mode: Survival Horde"
        FOOTBALL -> "Mode: Football"
        BASKETBALL -> "Mode: Basketball"
    }
}

/**
 * Root libGDX application entry point for Stick Clash Arena.
 * Phase 9: Splash -> Main Menu -> Pre-Match (with map preview) -> In-Game,
 * Shop, Settings, safe-area-aware cartoon UI, and Android Back key handling.
 */
class StickClashGame(
    private val adsService: AdsService = FakeAdsService(),
    private val billingService: BillingService = FakeBillingService(),
    private val consentService: ConsentService = FakeConsentService()
) : ApplicationAdapter() {
    private lateinit var balance: BalanceConfig
    private lateinit var aiConfig: AiConfig
    private lateinit var mapRegistry: MapRegistry
    private lateinit var weaponRegistry: WeaponRegistry
    private lateinit var characterRegistry: CharacterRegistry
    private lateinit var saveManager: SaveManager
    private lateinit var monetization: MonetizationManager
    private lateinit var audioManager: AudioManager
    private lateinit var currentMap: MapDefinition
    private lateinit var builtMap: MapBuilder.BuiltMap

    private lateinit var physicsWorld: PhysicsWorld
    private lateinit var standUpController: StandUpController
    private lateinit var oobDetector: OutOfBoundsDetector
    private lateinit var camera: OrthographicCamera
    private lateinit var viewport: FitViewport
    private lateinit var cameraController: ArenaCameraController
    private lateinit var shapeRenderer: ShapeRenderer
    private lateinit var worldBatch: com.badlogic.gdx.graphics.g2d.SpriteBatch
    private lateinit var mapAssets: com.stickclasharena.maps.MapAssetManager
    private lateinit var debugRenderer: Box2DDebugRenderer
    private lateinit var stickmanRenderer: StickmanRenderer
    private lateinit var glProfiler: GLProfiler
    private lateinit var menuOverlay: MenuOverlay
    private lateinit var mapEditorOverlay: MapEditorOverlay
    private lateinit var designGallery: DesignGalleryScreen
    private lateinit var touchOverlay: TouchControlsOverlay

    private lateinit var matchState: MatchStateMachine
    private lateinit var survivalMode: SurvivalMode
    private lateinit var sportsMode: SportsMode
    private lateinit var wifiLan: WifiLanService
    private lateinit var aiController: AiController
    private lateinit var eventBus: CombatEventBus
    private lateinit var hitStop: HitStopController
    private lateinit var screenShake: ScreenShakeController
    private lateinit var combatResolver: CombatResolver
    private lateinit var effectManager: CombatEffectManager
    private lateinit var explosionSystem: ExplosionSystem
    private lateinit var projectileManager: ProjectileManager

    private lateinit var p1Input: InputSource
    private lateinit var p2HumanInput: InputSource
    private lateinit var p1: FighterController
    private lateinit var p2: FighterController
    private val extraPlayers = mutableListOf<FighterController>()
    private lateinit var p1WeaponCtx: WeaponContext
    private lateinit var p2WeaponCtx: WeaponContext
    private val activeHitboxes = mutableListOf<HitboxComponent>()
    private var customMapDef: MapDefinition? = null

    private var gameMode = GameModeType.ONE_VS_AI
    private var sportsTwoPlayer = false
    private var currentDifficulty = AiDifficulty.NORMAL
    private var currentMapId = "arena_classic"
    private var p1WeaponId = "sword"
    private var p2WeaponId = "hammer"
    private var p1CharId = "ember"
    private var p2CharId = "volt"
    private var shopCharIndex = 0
    private var versusCoinsAwarded = false
    private var totalElapsedSeconds = 0.0
    private var lastMatchCoins = 0

    override fun create() {
        balance = ConfigLoader.loadBalance()
        aiConfig = ConfigLoader.loadAi()
        mapRegistry = MapRegistry(ConfigLoader.loadMaps())
        weaponRegistry = WeaponRegistry(ConfigLoader.loadWeapons())
        characterRegistry = CharacterRegistry(ConfigLoader.loadCharacters())
        saveManager = SaveManager()
        monetization = MonetizationManager(
            config = ConfigLoader.loadMonetization(),
            saveManager = saveManager,
            adsService = adsService,
            billingService = billingService,
            consentService = consentService
        )
        monetization.initialize()
        audioManager = AudioManager(saveManager, monetization.audioFocus).apply { load() }

        currentMapId = saveManager.getLastMapId()
        p1WeaponId = saveManager.getLastP1Weapon()
        p2WeaponId = saveManager.getLastP2Weapon()
        p1CharId = saveManager.getLastP1Char()
        p2CharId = saveManager.getLastP2Char()

        physicsWorld = PhysicsWorld(balance.physics)
        physicsWorld.world.setContactListener(OneWayContactListener())
        standUpController = StandUpController(balance.standUp)

        camera = OrthographicCamera()
        val firstMap = mapRegistry.get(currentMapId)
        viewport = FitViewport(firstMap.camera.minWidth, firstMap.camera.minHeight, camera)
        cameraController = ArenaCameraController(camera, viewport)

        shapeRenderer = ShapeRenderer()
        worldBatch = com.badlogic.gdx.graphics.g2d.SpriteBatch()
        mapAssets = com.stickclasharena.maps.MapAssetManager()
        debugRenderer = Box2DDebugRenderer(true, true, false, true, false, true)
        stickmanRenderer = StickmanRenderer()
        glProfiler = GLProfiler(Gdx.graphics).apply { enable() }
        designGallery = DesignGalleryScreen(kotlin.math.max(1f, Gdx.graphics.density))

        matchState = MatchStateMachine(balance.combat)
        survivalMode = SurvivalMode(balance, aiConfig, weaponRegistry, saveManager)
        sportsMode = SportsMode()
        wifiLan = WifiLanService()
        eventBus = CombatEventBus()
        hitStop = HitStopController()
        screenShake = ScreenShakeController(balance.combat.screenShakeScale)
        effectManager = CombatEffectManager()
        explosionSystem = ExplosionSystem(balance.combat, eventBus, hitStop, screenShake, effectManager)
        projectileManager = ProjectileManager(balance.physics, explosionSystem, effectManager)
        combatResolver = CombatResolver(balance.combat, eventBus, hitStop, screenShake)

        aiController = AiController(
            difficulty = aiConfig.get(currentDifficulty),
            selfProvider = { p2 },
            targetProvider = { p1 },
            mapProvider = { builtMap }
        )

        menuOverlay = MenuOverlay(
            saveManager = saveManager,
            onSelectModeAndOpenPreMatch = { mode ->
                gameMode = mode
                syncModeFlags()
            },
            onStartMatch = {
                syncModeFlags()
                restartFullMatch()
            },
            onCycleP1Char = {
                p1CharId = nextUnlockedCharacterId(p1CharId)
                saveManager.setLastP1Char(p1CharId)
            },
            onCycleP2Char = {
                p2CharId = characterRegistry.nextId(p2CharId)
                saveManager.setLastP2Char(p2CharId)
            },
            onCycleP1Weapon = {
                p1WeaponId = weaponRegistry.nextId(p1WeaponId)
                saveManager.setLastP1Weapon(p1WeaponId)
                p1.weapon = weaponRegistry.create(p1WeaponId)
            },
            onCycleP2Weapon = {
                p2WeaponId = weaponRegistry.nextId(p2WeaponId)
                saveManager.setLastP2Weapon(p2WeaponId)
                p2.weapon = weaponRegistry.create(p2WeaponId)
            },
            onSwapSides = ::swapSides,
            onCycleMap = {
                currentMapId = mapRegistry.nextId(currentMapId)
                saveManager.setLastMapId(currentMapId)
                loadMap(currentMapId)
            },
            onCycleDifficulty = {
                currentDifficulty = currentDifficulty.next()
                aiController.difficulty = aiConfig.get(currentDifficulty)
            },
            onShopPrevChar = {
                val n = characterRegistry.all.size
                shopCharIndex = (shopCharIndex - 1 + n) % n
            },
            onShopNextChar = {
                shopCharIndex = (shopCharIndex + 1) % characterRegistry.all.size
            },
            onShopUnlockOrEquip = ::unlockOrEquipShopCharacter,
            onSettingsChanged = ::applySavedSettings,
            onRestorePurchases = { monetization.restorePurchases {} },
            onPurchaseProduct = { productId -> monetization.purchaseProduct(productId) { _, _ -> } },
            onResetProgress = {
                saveManager.resetProgress()
                p1CharId = "ember"; p2CharId = "volt"
                p1WeaponId = "sword"; p2WeaponId = "hammer"
                currentMapId = "arena_classic"
                applySavedSettings()
            },
            onHostWifi = { wifiLan.hostRoom() },
            onJoinWifi = { wifiLan.joinRoom("127.0.0.1") },
            onToggleSportsUnarmed = { sportsMode.unarmedOnly = !sportsMode.unarmedOnly },
            wifiStatusProvider = { wifiLan.statusText },
            sportsUnarmedProvider = { sportsMode.unarmedOnly },
            onWatchRewardedCoins = {
                monetization.showRewardedAd(
                    onRewardEarned = { saveManager.addCoins(50) },
                    onClosed = {}
                )
            },
            onSelectWeapon = { playerIdx, weaponId ->
                if (playerIdx == 0) {
                    p1WeaponId = weaponId
                    saveManager.setLastP1Weapon(weaponId)
                    p1.weapon = weaponRegistry.create(weaponId)
                } else {
                    p2WeaponId = weaponId
                    saveManager.setLastP2Weapon(weaponId)
                    p2.weapon = weaponRegistry.create(weaponId)
                }
            },
            onWatchUnlockAd = { onUnlocked ->
                monetization.showRewardedAd(
                    onRewardEarned = { onUnlocked() },
                    onClosed = {}
                )
            },
            mapsList = mapRegistry.maps,
            onSelectMap = { mapId ->
                currentMapId = mapId
                saveManager.setLastMapId(mapId)
                loadMap(mapId)
            },
            onToggleSportsTwoPlayer = {
                sportsTwoPlayer = !sportsTwoPlayer
                syncModeFlags()
            },
            sportsTwoPlayerProvider = { sportsTwoPlayer }
        )

        mapEditorOverlay = MapEditorOverlay(
            onBack = { menuOverlay.screen = AppScreen.MAIN_MENU },
            onPlayCustomMap = { customDef ->
                customMapDef = customDef
                currentMap = customDef
                builtMap.destroy(physicsWorld.world)
                builtMap = MapBuilder.build(physicsWorld.world, customDef, balance.ragdoll)
                oobDetector = OutOfBoundsDetector(customDef.bounds)
                cameraController.snapToMap(customDef)
                menuOverlay.screen = AppScreen.IN_GAME
                restartFullMatch()
            }
        )

        touchOverlay = TouchControlsOverlay(
            balance = balance,
            onToggleDebug = { touchOverlay.debugEnabled = !touchOverlay.debugEnabled },
            onPause = { if (gameMode == GameModeType.SURVIVAL) survivalMode.pause() else matchState.pause() },
            onResume = { if (gameMode == GameModeType.SURVIVAL) survivalMode.resume() else matchState.resume() },
            onRestartMatch = {
                monetization.tryShowInterstitialBetweenMatches(totalElapsedSeconds) { restartFullMatch() }
            },
            onOpenPreMatch = {
                matchState.resume()
                survivalMode.resume()
                menuOverlay.screen = AppScreen.MAIN_MENU
                menuOverlay.mainMenuView.onEnter(skipIntro = true)
                touchOverlay.p1Cluster.reset()
                touchOverlay.p2Cluster.reset()
            },
            onStartMatch = {
                menuOverlay.screen = AppScreen.IN_GAME
                restartFullMatch()
            },
            onToggleMode = { gameMode = gameMode.next(); syncModeFlags() },
            onSwapSides = ::swapSides,
            onCycleP1Char = { p1CharId = nextUnlockedCharacterId(p1CharId); saveManager.setLastP1Char(p1CharId) },
            onCycleP2Char = { p2CharId = characterRegistry.nextId(p2CharId); saveManager.setLastP2Char(p2CharId) },
            onChangeMap = {
                currentMapId = mapRegistry.nextId(currentMapId)
                saveManager.setLastMapId(currentMapId)
                loadMap(currentMapId)
            },
            onCycleDifficulty = {
                currentDifficulty = currentDifficulty.next()
                aiController.difficulty = aiConfig.get(currentDifficulty)
                restartFullMatch()
            },
            onCycleP1Weapon = { p1WeaponId = weaponRegistry.nextId(p1WeaponId); saveManager.setLastP1Weapon(p1WeaponId); p1.weapon = weaponRegistry.create(p1WeaponId) },
            onCycleP2Weapon = { p2WeaponId = weaponRegistry.nextId(p2WeaponId); saveManager.setLastP2Weapon(p2WeaponId); p2.weapon = weaponRegistry.create(p2WeaponId) },
            onSelectBuff = { idx -> survivalMode.selectBuff(idx, p1, builtMap) },
            onOpenShop = { menuOverlay.screen = AppScreen.SHOP },
            onCloseShop = { menuOverlay.screen = AppScreen.MAIN_MENU },
            onShopPrevChar = { val n = characterRegistry.all.size; shopCharIndex = (shopCharIndex - 1 + n) % n },
            onShopNextChar = { shopCharIndex = (shopCharIndex + 1) % characterRegistry.all.size },
            onShopUnlockOrEquip = ::unlockOrEquipShopCharacter,
            onDoubleCoinsAd = {
                monetization.showRewardedAd(onRewardEarned = {
                    if (!touchOverlay.doubleCoinsClaimed) {
                        touchOverlay.doubleCoinsClaimed = true
                        val bonus = if (gameMode == GameModeType.SURVIVAL) survivalMode.coinsEarned else lastMatchCoins
                        saveManager.addCoins(bonus)
                    }
                })
            },
            onSurvivalReviveAd = {
                monetization.showRewardedAd(onRewardEarned = {
                    survivalMode.revivePlayer(p1, builtMap)
                })
            },
            onSelectMapAndPlay = { offset ->
                val maps = mapRegistry.maps
                val curIdx = maps.indexOfFirst { it.id == currentMapId }.coerceAtLeast(0)
                val targetIdx = (curIdx + offset + maps.size) % maps.size
                currentMapId = maps[targetIdx].id
                saveManager.setLastMapId(currentMapId)
                loadMap(currentMapId)
                monetization.tryShowInterstitialBetweenMatches(totalElapsedSeconds) { restartFullMatch() }
            }
        )
        syncModeFlags()
        applySavedSettings()

        val backHandler = object : InputAdapter() {
            override fun keyDown(keycode: Int): Boolean {
                if (keycode == Input.Keys.G) {
                    menuOverlay.screen = if (menuOverlay.screen == AppScreen.DESIGN_GALLERY) AppScreen.MAIN_MENU else AppScreen.DESIGN_GALLERY
                    return true
                }
                if (keycode == Input.Keys.W && menuOverlay.screen == AppScreen.IN_GAME) {
                    p1WeaponId = weaponRegistry.nextId(p1WeaponId)
                    p1.weapon = weaponRegistry.create(p1WeaponId)
                    return true
                }
                if (keycode == Input.Keys.T && menuOverlay.screen == AppScreen.IN_GAME) {
                    p2.hurtbox.maxHp = 10000f
                    p2.hurtbox.hp = 10000f
                    p2.hurtbox.lagHp = 10000f
                    return true
                }
                if (keycode != Input.Keys.BACK && keycode != Input.Keys.ESCAPE) return false
                if (menuOverlay.screen == AppScreen.IN_GAME) {
                    if (gameMode == GameModeType.SURVIVAL) {
                        if (survivalMode.state == SurvivalState.PAUSED) survivalMode.resume()
                        else if (survivalMode.state == SurvivalState.FIGHTING) survivalMode.pause()
                    } else {
                        if (matchState.phase == MatchPhase.PAUSED) matchState.resume()
                        else if (matchState.phase != MatchPhase.MATCH_END) matchState.pause()
                    }
                    return true
                }
                return menuOverlay.handleBackKey()
            }
        }

        val activeUiRouter = object : InputAdapter() {
            override fun touchDown(screenX: Int, screenY: Int, pointer: Int, button: Int): Boolean {
                return when (menuOverlay.screen) {
                    AppScreen.IN_GAME -> touchOverlay.touchDown(screenX, screenY, pointer, button)
                    AppScreen.MAP_EDITOR -> mapEditorOverlay.touchDown(screenX, screenY, pointer, button)
                    AppScreen.DESIGN_GALLERY -> {
                        menuOverlay.screen = AppScreen.MAIN_MENU
                        true
                    }
                    else -> menuOverlay.touchDown(screenX, screenY, pointer, button)
                }
            }

            override fun touchDragged(screenX: Int, screenY: Int, pointer: Int): Boolean {
                return if (menuOverlay.screen == AppScreen.IN_GAME) {
                    touchOverlay.touchDragged(screenX, screenY, pointer)
                } else {
                    menuOverlay.touchDragged(screenX, screenY, pointer)
                }
            }

            override fun touchUp(screenX: Int, screenY: Int, pointer: Int, button: Int): Boolean {
                return if (menuOverlay.screen == AppScreen.IN_GAME) {
                    touchOverlay.touchUp(screenX, screenY, pointer, button)
                } else {
                    menuOverlay.touchUp(screenX, screenY, pointer, button)
                }
            }
        }

        Gdx.input.setCatchKey(Input.Keys.BACK, true)
        Gdx.input.inputProcessor = InputMultiplexer(backHandler, activeUiRouter)

        p1Input = CompositeInputSource(listOf(touchOverlay.p1InputSource, KeyboardInputSource()))
        p2HumanInput = CompositeInputSource(listOf(touchOverlay.p2InputSource, P2KeyboardInputSource()))

        eventBus.subscribe { event ->
            when (event) {
                is CombatEvent.HitEvent -> {
                    audioManager.playHit()
                    val allFighters = listOf(p1, p2) + survivalMode.activeEnemies.map { it.fighter }
                    val attacker = allFighters.firstOrNull { it.fighterId == event.attackerId }
                    val target = allFighters.firstOrNull { it.fighterId == event.targetId }
                    if (attacker != null && target != null) {
                        target.triggerImpactFlash()
                        val ctx = if (attacker.fighterId == 1) p1WeaponCtx else if (attacker.fighterId == 2) p2WeaponCtx else survivalMode.activeEnemies.firstOrNull { it.fighter.fighterId == attacker.fighterId }?.weaponCtx
                        if (ctx != null) attacker.weapon.onHit(ctx, target.hurtbox, event)
                        target.character?.let { ch ->
                            effectManager.addImpactBurst(event.hitX, event.hitY, ch.trailColor)
                        }
                    }
                }
                is CombatEvent.RoundEndEvent -> {
                    if (gameMode != GameModeType.SURVIVAL) {
                        matchState.onRoundKO(event.winnerId)
                    }
                }
                is CombatEvent.KOEvent -> audioManager.playKo()
            }
        }

        loadMap(currentMapId)
    }

    private fun applySavedSettings() {
        touchOverlay.applySettings(
            joyScale = saveManager.getJoystickScale(),
            joyOpacity = saveManager.getJoystickOpacity(),
            leftHanded = saveManager.isLeftHanded(),
            showFps = saveManager.isShowFps(),
            textScale = saveManager.getTextScale(),
            colorSafeBars = saveManager.isColorSafeBars()
        )
        audioManager.syncMusicState()
    }

    override fun pause() {
        audioManager.onAppPause()
        if (menuOverlay.screen == AppScreen.IN_GAME) {
            if (gameMode == GameModeType.SURVIVAL) survivalMode.pause() else matchState.pause()
        }
    }

    override fun resume() {
        audioManager.onAppResume()
    }

    private fun swapSides() {
        val tmpChar = p1CharId; p1CharId = p2CharId; p2CharId = tmpChar
        val tmpWpn = p1WeaponId; p1WeaponId = p2WeaponId; p2WeaponId = tmpWpn
        saveManager.setLastP1Char(p1CharId)
        saveManager.setLastP2Char(p2CharId)
        saveManager.setLastP1Weapon(p1WeaponId)
        saveManager.setLastP2Weapon(p2WeaponId)
        p1.weapon = weaponRegistry.create(p1WeaponId)
        p2.weapon = weaponRegistry.create(p2WeaponId)
    }

    private fun unlockOrEquipShopCharacter() {
        val ch = characterRegistry.all[shopCharIndex]
        if (saveManager.isCharacterUnlocked(ch) || saveManager.unlockCharacter(ch)) {
            p1CharId = ch.id
            saveManager.setLastP1Char(p1CharId)
        }
    }

    private fun nextUnlockedCharacterId(currentId: String): String {
        val all = characterRegistry.all
        val start = all.indexOfFirst { it.id == currentId }.coerceAtLeast(0)
        for (offset in 1..all.size) {
            val candidate = all[(start + offset) % all.size]
            if (saveManager.isCharacterUnlocked(candidate)) return candidate.id
        }
        return all.first().id
    }

    private fun syncModeFlags() {
        val isSports = gameMode == GameModeType.FOOTBALL || gameMode == GameModeType.BASKETBALL
        touchOverlay.twoPlayerMode = (gameMode == GameModeType.TWO_PLAYER_LOCAL ||
            gameMode == GameModeType.THREE_PLAYER_LOCAL ||
            gameMode == GameModeType.FOUR_PLAYER_LOCAL ||
            (isSports && sportsTwoPlayer))
        touchOverlay.survivalModeEnabled = (gameMode == GameModeType.SURVIVAL)
        touchOverlay.modeLabelText = gameMode.label()
        matchState.p2DisplayName = if (touchOverlay.twoPlayerMode) "P2" else "AI"
        if (gameMode == GameModeType.FOOTBALL) sportsMode.kind = SportsKind.FOOTBALL
        if (gameMode == GameModeType.BASKETBALL) sportsMode.kind = SportsKind.BASKETBALL
        sportsMode.matchDurationSeconds = saveManager.getSportsDurationSeconds().toFloat()
        sportsMode.targetScore = saveManager.getSportsTargetScore()
        touchOverlay.showHealthBarsEnabled = saveManager.isShowHealthBars()
    }

    private fun loadMap(mapId: String) {
        if (::builtMap.isInitialized) {
            builtMap.destroy(physicsWorld.world)
        }
        currentMap = if (gameMode == GameModeType.FOOTBALL || gameMode == GameModeType.BASKETBALL) {
            sportsMode.currentArena()
        } else {
            mapRegistry.get(mapId)
        }
        builtMap = MapBuilder.build(physicsWorld.world, currentMap, balance.ragdoll)
        oobDetector = OutOfBoundsDetector(currentMap.bounds)
        cameraController.snapToMap(currentMap)
        restartFullMatch()
    }

    private fun restartFullMatch() {
        versusCoinsAwarded = false
        touchOverlay.doubleCoinsClaimed = false
        matchState.startNewMatch()
        touchOverlay.p1Cluster.reset()
        touchOverlay.p2Cluster.reset()
        respawnFighters()
        if (gameMode == GameModeType.SURVIVAL) {
            survivalMode.startRun(physicsWorld.world, builtMap, p1, p1WeaponId)
        } else {
            survivalMode.clearEnemies(physicsWorld.world)
        }
        if (gameMode == GameModeType.FOOTBALL || gameMode == GameModeType.BASKETBALL) {
            sportsMode.start(physicsWorld.world)
        } else {
            sportsMode.destroyBall(physicsWorld.world)
        }
    }

    private fun respawnFighters() {
        if (::p1.isInitialized) p1.rig.destroy(physicsWorld.world)
        if (::p2.isInitialized) p2.rig.destroy(physicsWorld.world)
        extraPlayers.forEach { it.rig.destroy(physicsWorld.world) }
        extraPlayers.clear()
        survivalMode.clearEnemies(physicsWorld.world)
        activeHitboxes.clear()
        projectileManager.clear()
        effectManager.clear()
        hitStop.reset()
        screenShake.reset()
        aiController.reset()

        val sp1 = currentMap.spawnPoints[0]
        val sp2 = currentMap.spawnPoints[1]

        val base1 = characterRegistry.get(p1CharId)
        val base2 = characterRegistry.get(p2CharId)
        val c1 = base1.copy(
            bodyColorHex = saveManager.getP1ColorHex(),
            accentColorHex = saveManager.getP1AccentHex(),
            accessory = saveManager.getP1HeadStyle()
        )
        val c2 = base2.copy(
            bodyColorHex = saveManager.getP2ColorHex(),
            accentColorHex = saveManager.getP2AccentHex(),
            accessory = saveManager.getP2HeadStyle()
        )

        val rig1 = RagdollBuilder.build(physicsWorld.world, 1, Vector2(sp1.x, sp1.y), balance.ragdoll)
        val rig2 = RagdollBuilder.build(physicsWorld.world, 2, Vector2(sp2.x, sp2.y), balance.ragdoll)

        val hurt1 = HurtboxComponent(1, rig1, balance.combat.baseMaxHp * c1.stats.hpMultiplier, c1.stats.armorReduction)
        val hurt2 = HurtboxComponent(2, rig2, balance.combat.baseMaxHp * c2.stats.hpMultiplier, c2.stats.armorReduction)

        p1 = FighterController(1, rig1, hurt1, balance, weaponRegistry.create(p1WeaponId), c1)
        p2 = FighterController(2, rig2, hurt2, balance, weaponRegistry.create(p2WeaponId), c2)

        val hurtboxProvider = {
            if (gameMode == GameModeType.SURVIVAL) {
                listOf(p1.hurtbox) + survivalMode.activeEnemies.map { it.fighter.hurtbox }
            } else {
                listOf(p1.hurtbox, p2.hurtbox) + extraPlayers.map { it.hurtbox }
            }
        }
        p1WeaponCtx = WeaponContext(p1, physicsWorld.world, activeHitboxes, projectileManager, explosionSystem, effectManager, hurtboxProvider)
        p2WeaponCtx = WeaponContext(p2, physicsWorld.world, activeHitboxes, projectileManager, explosionSystem, effectManager, hurtboxProvider)

        val extraCount = when (gameMode) {
            GameModeType.THREE_PLAYER_LOCAL -> 1
            GameModeType.FOUR_PLAYER_LOCAL -> 2
            else -> 0
        }
        for (i in 0 until extraCount) {
            val sp = currentMap.spawnPoints[(2 + i) % currentMap.spawnPoints.size]
            val ch = characterRegistry.all[(2 + i) % characterRegistry.all.size]
            val rig = RagdollBuilder.build(physicsWorld.world, 3 + i, Vector2(sp.x, sp.y), balance.ragdoll)
            val hurt = HurtboxComponent(3 + i, rig, balance.combat.baseMaxHp * ch.stats.hpMultiplier, ch.stats.armorReduction)
            extraPlayers.add(FighterController(3 + i, rig, hurt, balance, weaponRegistry.create(p1WeaponId), ch))
        }
    }

    override fun resize(width: Int, height: Int) {
        viewport.update(width, height, false)
        cameraController.snapToMap(currentMap)
        touchOverlay.resize(width, height)
        menuOverlay.resize(width, height)
        mapEditorOverlay.resize(width, height)
        designGallery.resize(width, height)
    }

    override fun render() {
        val delta = Gdx.graphics.deltaTime
        totalElapsedSeconds += delta

        if (menuOverlay.screen == AppScreen.DESIGN_GALLERY) {
            designGallery.update(delta)
            ScreenUtils.clear(0.04f, 0.08f, 0.16f, 1f)
            Gdx.gl.glEnable(GL20.GL_BLEND)
            Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)
            designGallery.render(shapeRenderer)
            return
        }

        if (menuOverlay.screen == AppScreen.MAP_EDITOR) {
            ScreenUtils.clear(0.06f, 0.08f, 0.12f, 1f)
            Gdx.gl.glEnable(GL20.GL_BLEND)
            Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)
            mapEditorOverlay.render(shapeRenderer)
            return
        }

        if (menuOverlay.screen != AppScreen.IN_GAME) {
            menuOverlay.update(delta)
            ScreenUtils.clear(0.07f, 0.09f, 0.14f, 1f)
            Gdx.gl.glEnable(GL20.GL_BLEND)
            Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)
            val shopChar = characterRegistry.all[shopCharIndex]
            menuOverlay.render(
                sr = shapeRenderer,
                stickmanRenderer = stickmanRenderer,
                mode = gameMode,
                p1Char = characterRegistry.get(p1CharId),
                p2Char = characterRegistry.get(p2CharId),
                p1WpnName = weaponRegistry.create(p1WeaponId).definition.name,
                p2WpnName = weaponRegistry.create(p2WeaponId).definition.name,
                map = currentMap,
                difficulty = currentDifficulty,
                shopChar = shopChar,
                shopUnlocked = saveManager.isCharacterUnlocked(shopChar),
                shopEquipped = shopChar.id == p1CharId
            )
            return
        }

        if (gameMode == GameModeType.SURVIVAL) {
            renderSurvivalFrame(delta)
        } else {
            renderVersusFrame(delta)
        }
    }

    private fun spawnMovementTrailIfFast(f: FighterController) {
        if (f.justLanded) {
            f.justLanded = false
            effectManager.addDust(f.rig.torso.position.x, f.rig.torso.position.y - 0.9f, 0f)
        }
        if (f.justDashed) {
            f.justDashed = false
            effectManager.addDust(f.rig.torso.position.x, f.rig.torso.position.y - 0.5f, f.facingDir)
        }
        val ch = f.character ?: return
        val vel = f.rig.torso.linearVelocity
        if (kotlin.math.hypot(vel.x, vel.y) > balance.movement.moveSpeed * 1.15f) {
            val pos = f.rig.torso.position
            effectManager.addTrail(pos.x, pos.y, pos.x - vel.x * 0.04f, pos.y - vel.y * 0.04f, ch.trailColor, 0.18f)
        }
    }

    private fun renderSurvivalFrame(delta: Float) {
        if (survivalMode.state == SurvivalState.FIGHTING) {
            p1.captureFrameInput(p1Input.poll())
            survivalMode.update(
                dt = delta,
                world = physicsWorld.world,
                builtMap = builtMap,
                oobDetector = oobDetector,
                player = p1,
                playerWeaponId = p1WeaponId,
                activeHitboxes = activeHitboxes,
                projectileManager = projectileManager,
                explosionSystem = explosionSystem,
                effectManager = effectManager
            )

            screenShake.update(delta)
            effectManager.update(delta)
            val frozen = hitStop.update(delta)

            if (!frozen && survivalMode.state == SurvivalState.FIGHTING) {
                val enemies = survivalMode.activeEnemies
                val allFighters = listOf(p1) + enemies.map { it.fighter }
                val allHurtboxes = allFighters.map { it.hurtbox }

                physicsWorld.step(delta) { fixedDt ->
                    builtMap.movingDocks.forEach { it.update(fixedDt) }
                    builtMap.bouncePads.forEach { it.update(fixedDt, allFighters) }
                    builtMap.portals.forEach { it.update(fixedDt, allFighters) }
                    builtMap.directionalBlocks.forEach { it.update(allFighters) }
                    builtMap.hazards.forEach { it.update(fixedDt, allFighters, balance.combat, eventBus) }
                    builtMap.breakablePlatforms.forEach { it.update(fixedDt, allFighters) }
                    builtMap.rotatingBlades.forEach { it.update(fixedDt, allFighters, balance.combat, eventBus) }
                    builtMap.conveyors.forEach { it.update(allFighters) }

                    val g1 = standUpController.update(physicsWorld.world, p1.rig)
                    p1.updateFixed(fixedDt, g1, p1WeaponCtx)
                    for (e in enemies) {
                        val ge = standUpController.update(physicsWorld.world, e.fighter.rig)
                        e.fighter.updateFixed(fixedDt, ge, e.weaponCtx)
                    }
                    projectileManager.update(physicsWorld.world, fixedDt, allFighters, activeHitboxes)
                    combatResolver.resolve(activeHitboxes, allHurtboxes, fixedDt)
                }
                spawnMovementTrailIfFast(p1)
            }
        }

        val activeFighters = listOf(p1) + survivalMode.activeEnemies.map { it.fighter }
        ScreenUtils.clear(0.06f, 0.07f, 0.10f, 1f)
        cameraController.update(delta, currentMap, activeFighters, screenShake.offset)

        Gdx.gl.glEnable(GL20.GL_BLEND)
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)

        val c1 = characterRegistry.get(p1CharId)
        MapRenderer.renderBackground(shapeRenderer, worldBatch, mapAssets, camera, currentMap, totalElapsedSeconds.toFloat())
        shapeRenderer.projectionMatrix = camera.combined
        shapeRenderer.begin(ShapeRenderer.ShapeType.Filled)
        MapRenderer.renderMapEntities(shapeRenderer, worldBatch, mapAssets, builtMap)
        stickmanRenderer.renderRagdoll(shapeRenderer, p1.rig, balance.ragdoll.dimensions, c1.bodyColor, c1, p1.facingDir)
        WeaponRenderer.render(shapeRenderer, p1)
        for (e in survivalMode.activeEnemies) {
            stickmanRenderer.renderRagdoll(shapeRenderer, e.fighter.rig, balance.ragdoll.dimensions, e.color)
            WeaponRenderer.render(shapeRenderer, e.fighter)
        }
        shapeRenderer.end()

        projectileManager.render(shapeRenderer, activeFighters)
        effectManager.render(shapeRenderer)
        if (touchOverlay.debugEnabled) debugRenderer.render(physicsWorld.world, camera.combined)

        touchOverlay.renderSurvival(shapeRenderer, survivalMode, p1, c1.bodyColor, currentMap.name)
    }

    private fun renderVersusFrame(delta: Float) {
        matchState.update(
            dt = delta,
            p1HpRatio = p1.hurtbox.hp / p1.hurtbox.maxHp,
            p2HpRatio = p2.hurtbox.hp / p2.hurtbox.maxHp,
            onReadyForNextRound = ::respawnFighters
        )

        var sportsIn1 = FighterInputState()
        var sportsIn2 = FighterInputState()
        val isSports = gameMode == GameModeType.FOOTBALL || gameMode == GameModeType.BASKETBALL
        if (matchState.canFightersAct) {
            sportsIn1 = p1Input.poll()
            sportsIn2 = if (isSports) {
                if (sportsTwoPlayer) p2HumanInput.poll() else sportsMode.pollCpuInput(p2, currentDifficulty, p1)
            } else if (gameMode == GameModeType.TWO_PLAYER_LOCAL) {
                p2HumanInput.poll()
            } else {
                aiController.update(delta)
                aiController.poll()
            }
            if (isSports && sportsMode.unarmedOnly) {
                p1.captureFrameInput(sportsIn1.copy(attackPressed = false, attackHeld = false))
                p2.captureFrameInput(sportsIn2.copy(attackPressed = false, attackHeld = false))
            } else {
                p1.captureFrameInput(sportsIn1)
                p2.captureFrameInput(sportsIn2)
            }
        } else {
            p1.captureFrameInput(DummyInputSource.poll())
            p2.captureFrameInput(DummyInputSource.poll())
        }

        if (matchState.phase != MatchPhase.PAUSED) {
            screenShake.update(delta)
            effectManager.update(delta)
        }

        val frozen = matchState.phase == MatchPhase.PAUSED || hitStop.update(delta)
        val fighters = listOf(p1, p2) + extraPlayers

        if (!frozen && (matchState.isSimulationActive || matchState.phase == MatchPhase.INTRO)) {
            val hurtboxes = fighters.map { it.hurtbox }
            physicsWorld.step(
                delta,
                beforeStep = { fighters.forEach { it.rig.capturePrevTransforms() } }
            ) { fixedDt ->
                builtMap.movingDocks.forEach { it.update(fixedDt) }
                builtMap.bouncePads.forEach { it.update(fixedDt, fighters) }
                builtMap.portals.forEach { it.update(fixedDt, fighters) }
                builtMap.directionalBlocks.forEach { it.update(fighters) }
                if (matchState.canFightersAct) {
                    builtMap.hazards.forEach { it.update(fixedDt, fighters, balance.combat, eventBus) }
                    builtMap.breakablePlatforms.forEach { it.update(fixedDt, fighters) }
                    builtMap.rotatingBlades.forEach { it.update(fixedDt, fighters, balance.combat, eventBus) }
                    builtMap.conveyors.forEach { it.update(fighters) }
                }

                val g1 = standUpController.update(physicsWorld.world, p1.rig)
                val g2 = standUpController.update(physicsWorld.world, p2.rig)
                p1.updateFixed(fixedDt, g1, p1WeaponCtx)
                if (matchState.canFightersAct && !isSports) {
                    p1.autoAttackIfInRange(p2, p1WeaponCtx)
                }
                p2.updateFixed(fixedDt, g2, p2WeaponCtx)
                for (ep in extraPlayers) {
                    ep.captureFrameInput(DummyInputSource.poll())
                    ep.updateFixed(fixedDt, standUpController.update(physicsWorld.world, ep.rig), p1WeaponCtx)
                }

                if (matchState.canFightersAct) {
                    projectileManager.update(physicsWorld.world, fixedDt, fighters, activeHitboxes)
                    combatResolver.resolve(activeHitboxes, hurtboxes, fixedDt)
                    if (isSports) {
                        sportsMode.update(fixedDt, currentMap.bounds, listOf(p1, p2), listOf(sportsIn1, sportsIn2))
                        if (sportsMode.isFinished && matchState.phase == MatchPhase.ROUND) {
                            matchState.onRoundKO(if (sportsMode.p1Score >= sportsMode.p2Score) 1 else 2)
                        }
                    }
                }
            }

            spawnMovementTrailIfFast(p1)
            spawnMovementTrailIfFast(p2)

            if (matchState.canFightersAct) {
                checkOob(p1, 2)
                checkOob(p2, 1)
            }
        }

        val diffCfg = aiConfig.get(currentDifficulty)
        val coinsEarned = if (matchState.bo3.matchWinnerId == 1) diffCfg.winCoins else diffCfg.loseCoins
        lastMatchCoins = coinsEarned
        if (matchState.phase == MatchPhase.MATCH_END && !versusCoinsAwarded) {
            versusCoinsAwarded = true
            saveManager.incrementLevel()
            monetization.recordMatchCompleted()
            if (gameMode == GameModeType.ONE_VS_AI) {
                saveManager.addCoins(coinsEarned)
                touchOverlay.spawnFloatingCoin(coinsEarned)
            }
        }

        ScreenUtils.clear(0.06f, 0.07f, 0.10f, 1f)
        cameraController.update(delta, currentMap, fighters, screenShake.offset)

        Gdx.gl.glEnable(GL20.GL_BLEND)
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)

        val base1 = characterRegistry.get(p1CharId)
        val base2 = characterRegistry.get(p2CharId)
        val c1 = base1.copy(
            bodyColorHex = saveManager.getP1ColorHex(),
            accentColorHex = saveManager.getP1AccentHex(),
            accessory = saveManager.getP1HeadStyle()
        )
        val c2 = base2.copy(
            bodyColorHex = saveManager.getP2ColorHex(),
            accentColorHex = saveManager.getP2AccentHex(),
            accessory = saveManager.getP2HeadStyle()
        )

        val alpha = physicsWorld.interpolationAlpha
        MapRenderer.renderBackground(shapeRenderer, worldBatch, mapAssets, camera, currentMap, totalElapsedSeconds.toFloat())
        shapeRenderer.projectionMatrix = camera.combined
        shapeRenderer.begin(ShapeRenderer.ShapeType.Filled)
        MapRenderer.renderMapEntities(shapeRenderer, worldBatch, mapAssets, builtMap)
        stickmanRenderer.renderRagdoll(
            shapeRenderer, p1.rig, balance.ragdoll.dimensions, c1.bodyColor, c1, p1.facingDir,
            alpha, p1.squashTimer, p1.impactFlashTimer, p1.animTime, p1.isGrounded, p1.attackAnimTimer
        )
        stickmanRenderer.renderRagdoll(
            shapeRenderer, p2.rig, balance.ragdoll.dimensions, c2.bodyColor, c2, p2.facingDir,
            alpha, p2.squashTimer, p2.impactFlashTimer, p2.animTime, p2.isGrounded, p2.attackAnimTimer
        )
        for (ep in extraPlayers) {
            stickmanRenderer.renderRagdoll(shapeRenderer, ep.rig, balance.ragdoll.dimensions, ep.character?.bodyColor, ep.character, ep.facingDir)
            WeaponRenderer.render(shapeRenderer, ep)
        }
        if (!(sportsMode.unarmedOnly && (gameMode == GameModeType.FOOTBALL || gameMode == GameModeType.BASKETBALL))) {
            WeaponRenderer.render(shapeRenderer, p1)
            WeaponRenderer.render(shapeRenderer, p2)
        }
        if (gameMode == GameModeType.FOOTBALL || gameMode == GameModeType.BASKETBALL) {
            sportsMode.render(shapeRenderer)
        }
        shapeRenderer.end()

        projectileManager.render(shapeRenderer, fighters)
        effectManager.render(shapeRenderer)
        if (touchOverlay.debugEnabled) debugRenderer.render(physicsWorld.world, camera.combined)

        touchOverlay.recordFrameTime(delta, physicsWorld.lastPhysicsStepMs, glProfiler.drawCalls)
        glProfiler.reset()

        val mapsList = mapRegistry.maps
        val curMapIdx = mapsList.indexOfFirst { it.id == currentMapId }.coerceAtLeast(0)
        val prevMap = mapsList[(curMapIdx - 1 + mapsList.size) % mapsList.size]
        val nextMap = mapsList[(curMapIdx + 1) % mapsList.size]

        // Project fighter head world positions for floating health bars
        val p1Proj = camera.project(com.badlogic.gdx.math.Vector3(p1.rig.head.position.x, p1.rig.head.position.y + 0.95f, 0f))
        val p1Sx = p1Proj.x
        val p1Sy = p1Proj.y
        val p2Proj = camera.project(com.badlogic.gdx.math.Vector3(p2.rig.head.position.x, p2.rig.head.position.y + 0.95f, 0f))
        val p2Sx = p2Proj.x
        val p2Sy = p2Proj.y

        touchOverlay.render(
            shapeRenderer = shapeRenderer,
            match = matchState,
            p1 = p1,
            p2 = p2,
            p1Hurtbox = p1.hurtbox,
            p2Hurtbox = p2.hurtbox,
            p1CharName = c1.name,
            p2CharName = c2.name,
            p1Color = c1.bodyColor,
            p2Color = c2.bodyColor,
            difficultyLabel = diffCfg.label,
            mapName = currentMap.name,
            coinsEarned = coinsEarned,
            playerLevel = saveManager.getPlayerLevel(),
            playerCoins = saveManager.getCoins(),
            p1ScreenX = p1Sx,
            p1ScreenY = p1Sy,
            p2ScreenX = p2Sx,
            p2ScreenY = p2Sy,
            prevMap = prevMap,
            currMap = currentMap,
            nextMap = nextMap
        )
    }

    private fun checkOob(fighter: FighterController, otherId: Int) {
        oobDetector.check(fighter.rig) {
            eventBus.publish(CombatEvent.KOEvent(fighter.fighterId, fighter.hurtbox.lastAttackerId ?: otherId, KOCause.OUT_OF_BOUNDS))
            eventBus.publish(CombatEvent.RoundEndEvent(fighter.hurtbox.lastAttackerId ?: otherId, fighter.fighterId, KOCause.OUT_OF_BOUNDS))
        }
    }

    override fun dispose() {
        wifiLan.stop()
        audioManager.dispose()
        shapeRenderer.dispose()
        worldBatch.dispose()
        mapAssets.dispose()
        debugRenderer.dispose()
        touchOverlay.dispose()
        menuOverlay.dispose()
        mapEditorOverlay.dispose()
        designGallery.dispose()
        physicsWorld.dispose()
    }
}
