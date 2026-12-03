package com.stickclasharena.polish

import com.badlogic.gdx.ApplicationAdapter
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.OrthographicCamera
import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.PixmapIO
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.physics.box2d.Box2D
import com.badlogic.gdx.utils.ScreenUtils
import com.stickclasharena.ai.AiController
import com.stickclasharena.characters.FighterController
import com.stickclasharena.characters.StickmanRenderer
import com.stickclasharena.combat.CombatEffectManager
import com.stickclasharena.combat.CombatEventBus
import com.stickclasharena.combat.CombatResolver
import com.stickclasharena.combat.ExplosionSystem
import com.stickclasharena.combat.HitStopController
import com.stickclasharena.combat.HitboxComponent
import com.stickclasharena.combat.HurtboxComponent
import com.stickclasharena.combat.ProjectileManager
import com.stickclasharena.combat.ScreenShakeController
import com.stickclasharena.core.GameModeType
import com.stickclasharena.core.MatchStateMachine
import com.stickclasharena.data.AiDifficulty
import com.stickclasharena.data.ConfigLoader
import com.stickclasharena.data.InMemorySaveStorage
import com.stickclasharena.data.SaveManager
import com.stickclasharena.maps.MapBuilder
import com.stickclasharena.modes.SurvivalMode
import com.stickclasharena.modes.SurvivalState
import com.stickclasharena.physics.OutOfBoundsDetector
import com.stickclasharena.physics.PhysicsWorld
import com.stickclasharena.physics.RagdollBuilder
import com.stickclasharena.physics.StandUpController
import com.stickclasharena.ui.MainMenuView
import com.stickclasharena.ui.MatchHudView
import com.stickclasharena.ui.MatchSetupView
import com.stickclasharena.ui.PickerKind
import com.stickclasharena.ui.PickerPanelView
import com.stickclasharena.ui.TouchCluster
import com.stickclasharena.weapons.WeaponContext
import com.stickclasharena.weapons.WeaponRegistry
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class VisualAndPerfQaTest {
    private fun loadAsset(relPath: String): String {
        val f = listOf(File("../android/assets/$relPath"), File("android/assets/$relPath"))
            .firstOrNull { it.exists() } ?: error("$relPath not found")
        return f.readText(Charsets.UTF_8)
    }

    @Test
    fun captureNotchedPhoneAndTabletScreenshots() {
        Box2D.init()
        val qaDir = File(if (File("../android/assets").exists()) "../docs/qa" else "docs/qa").apply { mkdirs() }
        val balance = ConfigLoader.parseBalance(loadAsset("config/balance.json"))
        val chars = ConfigLoader.parseCharacters(loadAsset("config/characters.json")).characters
        val maps = ConfigLoader.parseMaps(loadAsset("config/maps.json")).maps
        val weaponsCfg = ConfigLoader.parseWeapons(loadAsset("config/weapons.json"))
        val cosmetics = ConfigLoader.parseCosmetics(loadAsset("config/cosmetics.json"))
        val wpnRegistry = WeaponRegistry(weaponsCfg)

        data class Profile(val tag: String, val w: Int, val h: Int, val sL: Float, val sR: Float, val sT: Float, val sB: Float)
        val profiles = listOf(
            Profile("notch", 2400, 1080, 96f, 96f, 24f, 36f),
            Profile("tablet", 2048, 1536, 0f, 0f, 40f, 40f)
        )

        for (prof in profiles) {
            var done = false
            val config = Lwjgl3ApplicationConfiguration().apply {
                setWindowedMode(prof.w, prof.h)
                setInitialVisible(false)
                setTitle("QA_${prof.tag}")
            }
            val app = object : ApplicationAdapter() {
                private lateinit var sr: ShapeRenderer
                private lateinit var cam: OrthographicCamera
                private lateinit var save: SaveManager
                private lateinit var menu: MainMenuView
                private lateinit var setup: MatchSetupView
                private lateinit var picker: PickerPanelView
                private lateinit var hud: MatchHudView
                private lateinit var cluster: TouchCluster
                private lateinit var stick: StickmanRenderer
                private lateinit var world: PhysicsWorld
                private lateinit var p1: FighterController
                private lateinit var p2: FighterController
                private lateinit var match: MatchStateMachine
                private var step = 0

                override fun create() {
                    sr = ShapeRenderer()
                    cam = OrthographicCamera().apply { setToOrtho(false, prof.w.toFloat(), prof.h.toFloat()); update() }
                    save = SaveManager(InMemorySaveStorage()).apply { addCoins(275); recordSurvivalWave("sword", 5) }
                    menu = MainMenuView(save, {}, {}, {}, {}, {}).apply {
                        resize(prof.w, prof.h, prof.sL, prof.sR, prof.sT, prof.sB)
                        onEnter(skipIntro = true)
                    }
                    setup = MatchSetupView(save, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}).apply {
                        resize(prof.w, prof.h, prof.sL, prof.sR, prof.sT, prof.sB)
                        onEnter()
                    }
                    picker = PickerPanelView(save, weaponsCfg.weapons, cosmetics, { _, _ -> }, { _, _, _ -> }, { _, _ -> }, {}).apply {
                        resize(prof.w, prof.h, prof.sL, prof.sR, prof.sT, prof.sB)
                        open(PickerKind.WEAPON, 0, "sword", skipSlide = true)
                    }
                    hud = MatchHudView().apply { resize(prof.w, prof.h, prof.sL, prof.sR, prof.sT, prof.sB) }
                    cluster = TouchCluster(balance.controls, false, Color(0.18f, 0.62f, 0.96f, 1f)).apply {
                        layout(prof.sL, prof.w - prof.sR, prof.sB, 1.0f, (prof.h / 480f).coerceAtLeast(1f))
                    }
                    stick = StickmanRenderer()
                    world = PhysicsWorld(balance.physics)
                    val rig1 = RagdollBuilder.build(world.world, 1, Vector2(-3f, 2f), balance.ragdoll)
                    val rig2 = RagdollBuilder.build(world.world, 2, Vector2(3f, 2f), balance.ragdoll)
                    p1 = FighterController(1, rig1, HurtboxComponent(1, rig1, 100f), balance, wpnRegistry.create("sword")).apply { hurtbox.hp = 82f; hurtbox.lagHp = 94f }
                    p2 = FighterController(2, rig2, HurtboxComponent(2, rig2, 100f), balance, wpnRegistry.create("hammer")).apply { hurtbox.hp = 68f; hurtbox.lagHp = 86f }
                    match = MatchStateMachine(balance.combat).apply { bo3.recordRoundWin(1); update(5f, 0.82f, 0.68f) {} }
                }

                private fun capture(name: String) {
                    val pm = Pixmap.createFromFrameBuffer(0, 0, prof.w, prof.h)
                    val fl = Pixmap(prof.w, prof.h, Pixmap.Format.RGBA8888)
                    for (y in 0 until prof.h) for (x in 0 until prof.w) fl.drawPixel(x, y, pm.getPixel(x, prof.h - 1 - y))
                    PixmapIO.writePNG(Gdx.files.absolute(File(qaDir, name).absolutePath), fl)
                    pm.dispose(); fl.dispose()
                }

                override fun render() {
                    ScreenUtils.clear(0.05f, 0.12f, 0.28f, 1f)
                    Gdx.gl.glEnable(GL20.GL_BLEND)
                    Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)
                    step++
                    when (step) {
                        2 -> { menu.update(0.016f); menu.render(sr, cam); capture("qa_menu_${prof.tag}.png") }
                        4 -> { setup.update(0.016f); setup.render(sr, cam, GameModeType.ONE_VS_AI, chars[0], chars[1], "Sword", "Hammer", maps[0], AiDifficulty.EASY); capture("qa_setup_${prof.tag}.png") }
                        6 -> { picker.update(0.016f); setup.render(sr, cam, GameModeType.ONE_VS_AI, chars[0], chars[1], "Sword", "Hammer", maps[0], AiDifficulty.EASY); picker.render(sr, cam); capture("qa_pickers_${prof.tag}.png") }
                        8 -> {
                            sr.projectionMatrix = cam.combined
                            sr.begin(ShapeRenderer.ShapeType.Filled)
                            sr.rect(0f, 0f, prof.w.toFloat(), prof.h.toFloat(), Color.valueOf("#84C2FF"), Color.valueOf("#84C2FF"), Color.valueOf("#2B7DE0"), Color.valueOf("#2B7DE0"))
                            cluster.renderShapes(sr, p1)
                            sr.end()
                            hud.renderHud(sr, cam, match, p1.hurtbox, p2.hurtbox, prof.w * 0.42f, prof.h * 0.56f, prof.w * 0.58f, prof.h * 0.62f, 2, 27, false)
                            capture("qa_hud_${prof.tag}.png")
                        }
                        10 -> {
                            match.onRoundKO(1); match.update(5f, 0.82f, 0f) {}; hud.skipResultAnimation()
                            hud.renderResultOverlay(sr, cam, match, false, 2, false, maps[0], maps[1], maps[2])
                            capture("qa_result_${prof.tag}.png")
                            done = true; Gdx.app.exit()
                        }
                    }
                }

                override fun dispose() {
                    sr.dispose(); menu.dispose(); setup.dispose(); picker.dispose(); hud.dispose(); world.dispose()
                }
            }
            Lwjgl3Application(app, config)
            assertTrue("QA screenshots generated for ${prof.tag}", done)
        }
    }

    @Test
    fun profile60sSurvivalAnd60sHeavy2pMatch() {
        Box2D.init()
        val balance = ConfigLoader.parseBalance(loadAsset("config/balance.json"))
        val aiCfg = ConfigLoader.parseAi(loadAsset("config/ai.json"))
        val hazardMap = ConfigLoader.parseMaps(loadAsset("config/maps.json")).maps.first { it.id == "hazard_zone" }
        val weapons = WeaponRegistry(ConfigLoader.parseWeapons(loadAsset("config/weapons.json")))

        fun runProfile(label: String, isSurvival: Boolean): DoubleArray {
            val world = PhysicsWorld(balance.physics)
            val builtMap = MapBuilder.build(world.world, hazardMap, balance.ragdoll)
            val standUp = StandUpController(balance.standUp)
            val oob = OutOfBoundsDetector(hazardMap.bounds)
            val bus = CombatEventBus()
            val effects = CombatEffectManager()
            val hitStop = HitStopController()
            val shake = ScreenShakeController(1f)
            val explosions = ExplosionSystem(balance.combat, bus, hitStop, shake, effects)
            val projectiles = ProjectileManager(balance.physics, explosions, effects)
            val resolver = CombatResolver(balance.combat, bus, hitStop, shake)
            val hitboxes = mutableListOf<HitboxComponent>()

            val rig1 = RagdollBuilder.build(world.world, 1, Vector2(-4f, 0.2f), balance.ragdoll)
            val rig2 = RagdollBuilder.build(world.world, 2, Vector2(4f, 0.2f), balance.ragdoll)
            val p1 = FighterController(1, rig1, HurtboxComponent(1, rig1, 10000f), balance, weapons.create("sword"))
            val p2 = FighterController(2, rig2, HurtboxComponent(2, rig2, 10000f), balance, weapons.create("hammer"))
            val save = SaveManager(InMemorySaveStorage())
            val survival = SurvivalMode(balance, aiCfg, weapons, save)
            if (isSurvival) survival.startRun(world.world, builtMap, p1, "sword")

            val ai1 = AiController(aiCfg.get(AiDifficulty.HARD), { p1 }, { p2 }, { builtMap })
            val ai2 = AiController(aiCfg.get(AiDifficulty.HARD), { p2 }, { p1 }, { builtMap })
            val ctx1 = WeaponContext(p1, world.world, hitboxes, projectiles, explosions, effects) { listOf(p1.hurtbox, p2.hurtbox) }
            val ctx2 = WeaponContext(p2, world.world, hitboxes, projectiles, explosions, effects) { listOf(p1.hurtbox, p2.hurtbox) }

            val totalFrames = 3600 // 60s @ 60Hz
            val samples = DoubleArray(totalFrames)
            val fixedDt = 1f / 60f
            Runtime.getRuntime().gc()
            val memBefore = Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()

            for (f in 0 until totalFrames) {
                val t0 = System.nanoTime()
                hitboxes.clear()
                if (isSurvival) {
                    if (survival.state == SurvivalState.BUFF_SELECT) survival.selectBuff(0, p1, builtMap)
                    val target = survival.activeEnemies.firstOrNull()?.fighter ?: p2
                    val survAi = AiController(aiCfg.get(AiDifficulty.NORMAL), { p1 }, { target }, { builtMap })
                    survAi.update(fixedDt)
                    p1.captureFrameInput(survAi.poll())
                    world.step(fixedDt, beforeStep = { p1.rig.capturePrevTransforms() }) {
                        builtMap.movingDocks.forEach { it.update(fixedDt) }
                        builtMap.hazards.forEach { it.update(fixedDt, listOf(p1), balance.combat, bus) }
                        p1.updateFixed(fixedDt, standUp.update(world.world, p1.rig), ctx1)
                        survival.update(fixedDt, world.world, builtMap, oob, p1, "sword", hitboxes, projectiles, explosions, effects)
                    }
                } else {
                    ai1.update(fixedDt)
                    ai2.update(fixedDt)
                    p1.captureFrameInput(ai1.poll())
                    p2.captureFrameInput(ai2.poll())
                    world.step(fixedDt, beforeStep = { p1.rig.capturePrevTransforms(); p2.rig.capturePrevTransforms() }) {
                        builtMap.movingDocks.forEach { it.update(fixedDt) }
                        builtMap.hazards.forEach { it.update(fixedDt, listOf(p1, p2), balance.combat, bus) }
                        p1.updateFixed(fixedDt, standUp.update(world.world, p1.rig), ctx1)
                        p2.updateFixed(fixedDt, standUp.update(world.world, p2.rig), ctx2)
                        projectiles.update(world.world, fixedDt, listOf(p1, p2), hitboxes)
                        resolver.resolve(hitboxes, listOf(p1.hurtbox, p2.hurtbox), fixedDt)
                    }
                }
                effects.update(fixedDt)
                samples[f] = (System.nanoTime() - t0) / 1_000_000.0
            }

            val memAfter = Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()
            val sorted = samples.sortedArray()
            val avg = samples.average()
            val p50 = sorted[(totalFrames * 0.50).toInt()]
            val p95 = sorted[(totalFrames * 0.95).toInt()]
            val p99 = sorted[(totalFrames * 0.99).toInt()]
            val max = sorted.last()
            val deltaMb = (memAfter - memBefore) / (1024.0 * 1024.0)
            println("QA_PERF[$label]: frames=$totalFrames avg=${"%.3f".format(avg)}ms p50=${"%.3f".format(p50)}ms p95=${"%.3f".format(p95)}ms p99=${"%.3f".format(p99)}ms max=${"%.3f".format(max)}ms heapDelta=${"%.2f".format(deltaMb)}MB")
            builtMap.destroy(world.world)
            world.dispose()
            return doubleArrayOf(avg, p50, p95, p99, max)
        }

        val surv = runProfile("60S_SURVIVAL_HAZARD", isSurvival = true)
        val pvp = runProfile("60S_2P_HAZARD", isSurvival = false)
        assertTrue("Survival avg frame < 5ms", surv[0] < 5.0)
        assertTrue("2P Heavy avg frame < 5ms", pvp[0] < 5.0)
    }
}
