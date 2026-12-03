package com.stickclasharena.data

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.utils.JsonReader
import com.badlogic.gdx.utils.JsonValue

/**
 * Loads and parses shared JSON configuration files from assets/config/.
 * All gameplay and physics constants originate here; no magic numbers in code.
 */
object ConfigLoader {
    private val reader = JsonReader()

    fun loadBalance(path: String = "config/balance.json"): BalanceConfig {
        val json = Gdx.files.internal(path).readString("UTF-8")
        return parseBalance(json)
    }

    fun loadMaps(path: String = "config/maps.json"): MapsConfig {
        val json = Gdx.files.internal(path).readString("UTF-8")
        return parseMaps(json)
    }

    fun loadWeapons(path: String = "config/weapons.json"): WeaponsConfig {
        val json = Gdx.files.internal(path).readString("UTF-8")
        return parseWeapons(json)
    }

    fun loadCosmetics(path: String = "config/cosmetics.json"): CosmeticsConfig {
        val json = Gdx.files.internal(path).readString("UTF-8")
        return parseCosmetics(json)
    }

    fun loadAi(path: String = "config/ai.json"): AiConfig {
        val json = Gdx.files.internal(path).readString("UTF-8")
        return parseAi(json)
    }

    fun loadCharacters(path: String = "config/characters.json"): CharactersConfig {
        val json = Gdx.files.internal(path).readString("UTF-8")
        return parseCharacters(json)
    }

    fun loadMonetization(path: String = "config/monetization.json"): MonetizationConfig {
        val json = Gdx.files.internal(path).readString("UTF-8")
        return parseMonetization(json)
    }

    fun parseBalance(jsonString: String): BalanceConfig {
        val root = reader.parse(jsonString)
        val p = root.get("physics")
        val r = root.get("ragdoll")
        val pm = r.get("partMassRatios")
        val dim = r.get("dimensions")
        val jl = r.get("jointLimitsDeg")
        val su = root.get("standUp")
        val mv = root.get("movement")
        val cb = root.get("combat")
        val ua = cb.get("unarmed")
        val ct = root.get("controls")
        val dt = root.get("debugTest")

        return BalanceConfig(
            physics = PhysicsConfig(
                fixedTimeStep = p.getFloat("fixedTimeStep"),
                maxFrameDelta = p.getFloat("maxFrameDelta"),
                velocityIterations = p.getInt("velocityIterations"),
                positionIterations = p.getInt("positionIterations"),
                gravityX = p.getFloat("gravityX"),
                gravityY = p.getFloat("gravityY"),
                maxVelocityX = p.getFloat("maxVelocityX"),
                maxVelocityY = p.getFloat("maxVelocityY")
            ),
            ragdoll = RagdollConfig(
                totalMass = r.getFloat("totalMass"),
                restitution = r.getFloat("restitution"),
                friction = r.getFloat("friction"),
                linearDamping = r.getFloat("linearDamping"),
                angularDamping = r.getFloat("angularDamping"),
                categoryBits = r.getInt("categoryBits").toShort(),
                terrainCategoryBits = r.getInt("terrainCategoryBits").toShort(),
                wallCategoryBits = r.getInt("wallCategoryBits").toShort(),
                partMassRatios = PartMassRatios(
                    head = pm.getFloat("head"),
                    torso = pm.getFloat("torso"),
                    upperArm = pm.getFloat("upperArm"),
                    forearm = pm.getFloat("forearm"),
                    thigh = pm.getFloat("thigh"),
                    shin = pm.getFloat("shin")
                ),
                dimensions = RagdollDimensions(
                    headRadius = dim.getFloat("headRadius"),
                    torsoWidth = dim.getFloat("torsoWidth"),
                    torsoHeight = dim.getFloat("torsoHeight"),
                    upperArmWidth = dim.getFloat("upperArmWidth"),
                    upperArmLength = dim.getFloat("upperArmLength"),
                    forearmWidth = dim.getFloat("forearmWidth"),
                    forearmLength = dim.getFloat("forearmLength"),
                    thighWidth = dim.getFloat("thighWidth"),
                    thighLength = dim.getFloat("thighLength"),
                    shinWidth = dim.getFloat("shinWidth"),
                    shinLength = dim.getFloat("shinLength"),
                    shoulderOffsetY = dim.getFloat("shoulderOffsetY"),
                    hipOffsetY = dim.getFloat("hipOffsetY"),
                    neckOffsetY = dim.getFloat("neckOffsetY")
                ),
                jointLimitsDeg = JointLimitsDeg(
                    neckMin = jl.getFloat("neckMin"),
                    neckMax = jl.getFloat("neckMax"),
                    shoulderMin = jl.getFloat("shoulderMin"),
                    shoulderMax = jl.getFloat("shoulderMax"),
                    elbowMin = jl.getFloat("elbowMin"),
                    elbowMax = jl.getFloat("elbowMax"),
                    hipMin = jl.getFloat("hipMin"),
                    hipMax = jl.getFloat("hipMax"),
                    kneeMin = jl.getFloat("kneeMin"),
                    kneeMax = jl.getFloat("kneeMax")
                )
            ),
            standUp = StandUpConfig(
                targetTorsoHeightAboveGround = su.getFloat("targetTorsoHeightAboveGround"),
                maxGroundRayDistance = su.getFloat("maxGroundRayDistance"),
                standSpringStiffness = su.getFloat("standSpringStiffness"),
                standSpringDamping = su.getFloat("standSpringDamping"),
                maxStandForce = su.getFloat("maxStandForce"),
                torsoUprightStiffness = su.getFloat("torsoUprightStiffness"),
                torsoUprightDamping = su.getFloat("torsoUprightDamping"),
                maxTorsoTorque = su.getFloat("maxTorsoTorque"),
                headUprightStiffness = su.getFloat("headUprightStiffness"),
                headUprightDamping = su.getFloat("headUprightDamping"),
                maxHeadTorque = su.getFloat("maxHeadTorque"),
                legUprightStiffness = su.getFloat("legUprightStiffness"),
                legUprightDamping = su.getFloat("legUprightDamping"),
                maxLegTorque = su.getFloat("maxLegTorque")
            ),
            movement = MovementConfig(
                moveSpeed = mv.getFloat("moveSpeed"),
                moveAcceleration = mv.getFloat("moveAcceleration"),
                airControlMultiplier = mv.getFloat("airControlMultiplier"),
                coyoteTimeSeconds = mv.getFloat("coyoteTimeSeconds"),
                jumpImpulse = mv.getFloat("jumpImpulse"),
                doubleJumpEnabled = mv.getBoolean("doubleJumpEnabled"),
                doubleJumpImpulse = mv.getFloat("doubleJumpImpulse"),
                jumpCutVelocityMultiplier = mv.getFloat("jumpCutVelocityMultiplier"),
                dashImpulse = mv.getFloat("dashImpulse"),
                dashCooldown = mv.getFloat("dashCooldown"),
                dashDuration = mv.getFloat("dashDuration"),
                dashInvulnerabilitySeconds = mv.getFloat("dashInvulnerabilitySeconds")
            ),
            combat = CombatConfig(
                baseMaxHp = cb.getFloat("baseMaxHp"),
                knockbackScale = cb.getFloat("knockbackScale"),
                knockbackHpMinScale = cb.getFloat("knockbackHpMinScale"),
                knockbackHpMaxScale = cb.getFloat("knockbackHpMaxScale"),
                hitStopBaseSeconds = cb.getFloat("hitStopBaseSeconds"),
                screenShakeScale = cb.getFloat("screenShakeScale"),
                screenShakeDuration = cb.getFloat("screenShakeDuration"),
                screenShakeIntensity = cb.getFloat("screenShakeIntensity"),
                roundDurationSeconds = cb.getInt("roundDurationSeconds"),
                roundsToWin = cb.getInt("roundsToWin"),
                introCountdownSeconds = cb.getFloat("introCountdownSeconds"),
                introFightBannerSeconds = cb.getFloat("introFightBannerSeconds"),
                roundRespawnDelaySeconds = cb.getFloat("roundRespawnDelaySeconds"),
                maxConsecutiveStunChain = cb.getInt("maxConsecutiveStunChain"),
                stunChainWindowSeconds = cb.getFloat("stunChainWindowSeconds"),
                stunImmunitySeconds = cb.getFloat("stunImmunitySeconds"),
                unarmed = UnarmedAttackConfig(
                    damage = ua.getFloat("damage"),
                    baseKnockback = ua.getFloat("baseKnockback"),
                    knockbackAngleDeg = ua.getFloat("knockbackAngleDeg"),
                    reach = ua.getFloat("reach"),
                    offsetY = ua.getFloat("offsetY"),
                    hitboxRadius = ua.getFloat("hitboxRadius"),
                    activeSeconds = ua.getFloat("activeSeconds"),
                    cooldownSeconds = ua.getFloat("cooldownSeconds"),
                    hitStunSeconds = ua.getFloat("hitStunSeconds"),
                    armSwingImpulse = ua.getFloat("armSwingImpulse")
                )
            ),
            controls = ControlsConfig(
                joystickDeadZone = ct.getFloat("joystickDeadZone"),
                joystickBaseRadiusDp = ct.getFloat("joystickBaseRadiusDp"),
                joystickKnobRadiusDp = ct.getFloat("joystickKnobRadiusDp"),
                joystickMarginLeftDp = ct.getFloat("joystickMarginLeftDp"),
                joystickMarginBottomDp = ct.getFloat("joystickMarginBottomDp"),
                dashButtonRadiusDp = ct.getFloat("dashButtonRadiusDp"),
                dashButtonOffsetXFromJoystickDp = ct.getFloat("dashButtonOffsetXFromJoystickDp"),
                attackButtonRadiusDp = ct.getFloat("attackButtonRadiusDp"),
                jumpButtonRadiusDp = ct.getFloat("jumpButtonRadiusDp"),
                actionMarginRightDp = ct.getFloat("actionMarginRightDp"),
                actionMarginBottomDp = ct.getFloat("actionMarginBottomDp"),
                jumpButtonOffsetXFromAttackDp = ct.getFloat("jumpButtonOffsetXFromAttackDp"),
                jumpButtonOffsetYFromAttackDp = ct.getFloat("jumpButtonOffsetYFromAttackDp"),
                twoPlayerScale = ct.getFloat("twoPlayerScale"),
                twoPlayerDividerAlpha = ct.getFloat("twoPlayerDividerAlpha")
            ),
            debugTest = DebugTestConfig(
                testImpulseX = dt.getFloat("testImpulseX"),
                testImpulseY = dt.getFloat("testImpulseY"),
                testStunSeconds = dt.getFloat("testStunSeconds"),
                cameraViewportWidth = dt.getFloat("cameraViewportWidth"),
                cameraViewportHeight = dt.getFloat("cameraViewportHeight"),
                cameraOffsetY = dt.getFloat("cameraOffsetY"),
                hudScale = dt.getFloat("hudScale"),
                buttonWidth = dt.getFloat("buttonWidth"),
                buttonHeight = dt.getFloat("buttonHeight"),
                buttonMargin = dt.getFloat("buttonMargin"),
                extraSpawnSpreadX = dt.getFloat("extraSpawnSpreadX")
            )
        )
    }

    fun parseMaps(jsonString: String): MapsConfig {
        val root = reader.parse(jsonString)
        val mapList = mutableListOf<MapDefinition>()
        var mapNode: JsonValue? = root.get("maps").child
        while (mapNode != null) {
            val b = mapNode.get("bounds")
            val cam = mapNode.get("camera")
            val spawns = mutableListOf<Vec2Config>()
            var sp: JsonValue? = mapNode.get("spawnPoints").child
            while (sp != null) {
                spawns.add(Vec2Config(sp.getFloat("x"), sp.getFloat("y")))
                sp = sp.next
            }
            val platforms = mutableListOf<PlatformConfig>()
            var pl: JsonValue? = mapNode.get("platforms").child
            while (pl != null) {
                platforms.add(
                    PlatformConfig(
                        x = pl.getFloat("x"),
                        y = pl.getFloat("y"),
                        width = pl.getFloat("width"),
                        height = pl.getFloat("height"),
                        friction = pl.getFloat("friction"),
                        restitution = pl.getFloat("restitution"),
                        oneWay = pl.getBoolean("oneWay", false),
                        surface = pl.getString("surface", "NORMAL"),
                        conveyorSpeed = pl.getFloat("conveyorSpeed", 0f)
                    )
                )
                pl = pl.next
            }
            val docks = mutableListOf<MovingDockConfig>()
            var dk: JsonValue? = mapNode.get("movingDocks")?.child
            while (dk != null) {
                docks.add(
                    MovingDockConfig(
                        startX = dk.getFloat("startX"),
                        startY = dk.getFloat("startY"),
                        endX = dk.getFloat("endX"),
                        endY = dk.getFloat("endY"),
                        width = dk.getFloat("width"),
                        height = dk.getFloat("height"),
                        speed = dk.getFloat("speed"),
                        friction = dk.getFloat("friction")
                    )
                )
                dk = dk.next
            }
            val pads = mutableListOf<BouncePadConfig>()
            var bp: JsonValue? = mapNode.get("bouncePads")?.child
            while (bp != null) {
                pads.add(
                    BouncePadConfig(
                        x = bp.getFloat("x"),
                        y = bp.getFloat("y"),
                        width = bp.getFloat("width"),
                        height = bp.getFloat("height"),
                        launchVelocityY = bp.getFloat("launchVelocityY"),
                        cooldownSeconds = bp.getFloat("cooldownSeconds")
                    )
                )
                bp = bp.next
            }
            val hazards = mutableListOf<HazardConfig>()
            var hz: JsonValue? = mapNode.get("hazards")?.child
            while (hz != null) {
                hazards.add(
                    HazardConfig(
                        kind = hz.getString("kind"),
                        x = hz.getFloat("x"),
                        y = hz.getFloat("y"),
                        width = hz.getFloat("width"),
                        height = hz.getFloat("height"),
                        cycleSeconds = hz.getFloat("cycleSeconds"),
                        telegraphSeconds = hz.getFloat("telegraphSeconds"),
                        activeSeconds = hz.getFloat("activeSeconds"),
                        damage = hz.getFloat("damage"),
                        knockbackX = hz.getFloat("knockbackX"),
                        knockbackY = hz.getFloat("knockbackY"),
                        hitStunSeconds = hz.getFloat("hitStunSeconds"),
                        cooldownSeconds = hz.getFloat("cooldownSeconds")
                    )
                )
                hz = hz.next
            }
            val portals = mutableListOf<PortalPairConfig>()
            var pt: JsonValue? = mapNode.get("portals")?.child
            while (pt != null) {
                portals.add(
                    PortalPairConfig(
                        ax = pt.getFloat("ax"),
                        ay = pt.getFloat("ay"),
                        bx = pt.getFloat("bx"),
                        by = pt.getFloat("by"),
                        radius = pt.getFloat("radius", 0.85f),
                        cooldownSeconds = pt.getFloat("cooldownSeconds", 1.1f)
                    )
                )
                pt = pt.next
            }
            val dirBlocks = mutableListOf<DirectionalBlockConfig>()
            var db: JsonValue? = mapNode.get("directionalBlocks")?.child
            while (db != null) {
                dirBlocks.add(
                    DirectionalBlockConfig(
                        x = db.getFloat("x"),
                        y = db.getFloat("y"),
                        width = db.getFloat("width"),
                        height = db.getFloat("height"),
                        dirX = db.getFloat("dirX"),
                        dirY = db.getFloat("dirY"),
                        force = db.getFloat("force")
                    )
                )
                db = db.next
            }
            val breakables = mutableListOf<BreakablePlatformConfig>()
            var br: JsonValue? = mapNode.get("breakablePlatforms")?.child
            while (br != null) {
                breakables.add(
                    BreakablePlatformConfig(
                        x = br.getFloat("x"),
                        y = br.getFloat("y"),
                        width = br.getFloat("width"),
                        height = br.getFloat("height"),
                        maxHp = br.getFloat("maxHp", 30f),
                        respawnSeconds = br.getFloat("respawnSeconds", 4.0f)
                    )
                )
                br = br.next
            }
            val blades = mutableListOf<RotatingBladeConfig>()
            var bl: JsonValue? = mapNode.get("rotatingBlades")?.child
            while (bl != null) {
                blades.add(
                    RotatingBladeConfig(
                        x = bl.getFloat("x"),
                        y = bl.getFloat("y"),
                        radius = bl.getFloat("radius", 0.85f),
                        angularSpeedDeg = bl.getFloat("angularSpeedDeg", 180f),
                        damage = bl.getFloat("damage", 14f),
                        knockback = bl.getFloat("knockback", 65f),
                        cooldownSeconds = bl.getFloat("cooldownSeconds", 0.7f)
                    )
                )
                bl = bl.next
            }
            mapList.add(
                MapDefinition(
                    id = mapNode.getString("id"),
                    name = mapNode.getString("name"),
                    theme = mapNode.getString("theme", "CLASSIC"),
                    bounds = MapBounds(
                        minX = b.getFloat("minX"),
                        maxX = b.getFloat("maxX"),
                        minY = b.getFloat("minY"),
                        maxY = b.getFloat("maxY"),
                        oobY = b.getFloat("oobY"),
                        wallThickness = b.getFloat("wallThickness")
                    ),
                    camera = MapCameraConfig(
                        minWidth = cam.getFloat("minWidth"),
                        minHeight = cam.getFloat("minHeight"),
                        maxWidth = cam.getFloat("maxWidth"),
                        padding = cam.getFloat("padding"),
                        smoothSpeed = cam.getFloat("smoothSpeed"),
                        offsetY = cam.getFloat("offsetY")
                    ),
                    spawnPoints = spawns,
                    platforms = platforms,
                    movingDocks = docks,
                    bouncePads = pads,
                    hazards = hazards,
                    portals = portals,
                    directionalBlocks = dirBlocks,
                    breakablePlatforms = breakables,
                    rotatingBlades = blades,
                    musicTag = mapNode.getString("musicTag", "battle_theme")
                )
            )
            mapNode = mapNode.next
        }
        return MapsConfig(maps = mapList)
    }

    fun parseWeapons(jsonString: String): WeaponsConfig {
        val root = reader.parse(jsonString)
        val list = mutableListOf<WeaponDefinition>()
        var node: JsonValue? = root.get("weapons").child
        while (node != null) {
            val specialMap = mutableMapOf<String, Float>()
            var sp: JsonValue? = node.get("special")?.child
            while (sp != null) {
                specialMap[sp.name] = sp.asFloat()
                sp = sp.next
            }
            list.add(
                WeaponDefinition(
                    id = node.getString("id"),
                    name = node.getString("name"),
                    type = node.getString("type"),
                    damage = node.getFloat("damage"),
                    knockback = node.getFloat("knockback"),
                    knockbackAngleDeg = node.getFloat("knockbackAngleDeg"),
                    cooldown = node.getFloat("cooldown"),
                    range = node.getFloat("range"),
                    hitboxRadius = node.getFloat("hitboxRadius"),
                    activeSeconds = node.getFloat("activeSeconds"),
                    hitStunSeconds = node.getFloat("hitStunSeconds"),
                    hitStopSeconds = node.getFloat("hitStopSeconds"),
                    trailDuration = node.getFloat("trailDuration"),
                    colorHex = node.getString("color"),
                    special = specialMap,
                    unlockCost = node.getInt("unlockCost", 0),
                    behavior = node.getString("behavior", "MELEE_SWING")
                )
            )
            node = node.next
        }
        return WeaponsConfig(weapons = list)
    }

    fun parseCosmetics(jsonString: String): CosmeticsConfig {
        val root = reader.parse(jsonString)
        val colors = mutableListOf<ColorCosmetic>()
        var cNode: JsonValue? = root.get("colors")?.child
        while (cNode != null) {
            colors.add(
                ColorCosmetic(
                    id = cNode.getString("id"),
                    name = cNode.getString("name"),
                    hex = cNode.getString("hex"),
                    unlockCost = cNode.getInt("unlockCost", 0)
                )
            )
            cNode = cNode.next
        }
        val heads = mutableListOf<HeadCosmetic>()
        var hNode: JsonValue? = root.get("heads")?.child
        while (hNode != null) {
            heads.add(
                HeadCosmetic(
                    id = hNode.getString("id"),
                    name = hNode.getString("name"),
                    style = hNode.getString("style"),
                    unlockCost = hNode.getInt("unlockCost", 0)
                )
            )
            hNode = hNode.next
        }
        return CosmeticsConfig(colors = colors, heads = heads)
    }

    fun parseAi(jsonString: String): AiConfig {
        val root = reader.parse(jsonString)
        val diffs = root.get("difficulties")
        val map = mutableMapOf<AiDifficulty, AiDifficultyConfig>()
        for (diff in AiDifficulty.values()) {
            val node = diffs.get(diff.key)
            map[diff] = AiDifficultyConfig(
                label = node.getString("label"),
                reactionDelaySeconds = node.getFloat("reactionDelaySeconds"),
                aimErrorDegrees = node.getFloat("aimErrorDegrees"),
                aggression = node.getFloat("aggression"),
                dodgeChance = node.getFloat("dodgeChance"),
                blockChance = node.getFloat("blockChance"),
                jumpProbability = node.getFloat("jumpProbability"),
                recoveryJumpProbability = node.getFloat("recoveryJumpProbability"),
                hazardAvoidRadius = node.getFloat("hazardAvoidRadius"),
                preferredRangeScale = node.getFloat("preferredRangeScale"),
                winCoins = node.getInt("winCoins"),
                loseCoins = node.getInt("loseCoins")
            )
        }
        val s = root.get("survival")
        val enemyTypes = mutableListOf<SurvivalEnemyTypeConfig>()
        var et: JsonValue? = s.get("enemyTypes").child
        while (et != null) {
            val wpns = mutableListOf<String>()
            var wNode: JsonValue? = et.get("weapons").child
            while (wNode != null) {
                wpns.add(wNode.asString())
                wNode = wNode.next
            }
            enemyTypes.add(
                SurvivalEnemyTypeConfig(
                    id = et.getString("id"),
                    name = et.getString("name"),
                    hpMultiplier = et.getFloat("hpMultiplier"),
                    damageMultiplier = et.getFloat("damageMultiplier"),
                    speedMultiplier = et.getFloat("speedMultiplier"),
                    difficulty = AiDifficulty.valueOf(et.getString("difficulty")),
                    weapons = wpns,
                    colorHex = et.getString("colorHex")
                )
            )
            et = et.next
        }
        val buffs = mutableListOf<SurvivalBuffConfig>()
        var bf: JsonValue? = s.get("buffs").child
        while (bf != null) {
            buffs.add(
                SurvivalBuffConfig(
                    id = bf.getString("id"),
                    label = bf.getString("label"),
                    value = bf.getFloat("value")
                )
            )
            bf = bf.next
        }
        val survival = SurvivalConfig(
            maxSimultaneousEnemies = s.getInt("maxSimultaneousEnemies"),
            baseEnemyCount = s.getInt("baseEnemyCount"),
            enemiesPerWaveStep = s.getInt("enemiesPerWaveStep"),
            maxEnemiesPerWave = s.getInt("maxEnemiesPerWave"),
            hpScalePerWave = s.getFloat("hpScalePerWave"),
            damageScalePerWave = s.getFloat("damageScalePerWave"),
            speedScalePerWave = s.getFloat("speedScalePerWave"),
            bossWaveInterval = s.getInt("bossWaveInterval"),
            coinsPerWaveCleared = s.getInt("coinsPerWaveCleared"),
            offStageRelocateSeconds = s.getFloat("offStageRelocateSeconds"),
            spawnDelaySeconds = s.getFloat("spawnDelaySeconds"),
            enemyTypes = enemyTypes,
            buffs = buffs
        )
        return AiConfig(difficulties = map, survival = survival)
    }

    fun parseCharacters(jsonString: String): CharactersConfig {
        val root = reader.parse(jsonString)
        val list = mutableListOf<CharacterDefinition>()
        var node: JsonValue? = root.get("characters").child
        while (node != null) {
            val st = node.get("stats")
            list.add(
                CharacterDefinition(
                    id = node.getString("id"),
                    name = node.getString("name"),
                    bodyColorHex = node.getString("bodyColor"),
                    accentColorHex = node.getString("accentColor"),
                    trailColorHex = node.getString("trailColor"),
                    accessory = node.getString("accessory"),
                    trailType = node.getString("trailType"),
                    statSummary = node.getString("statSummary"),
                    unlockCost = node.getInt("unlockCost"),
                    stats = CharacterStats(
                        hpMultiplier = st?.getFloat("hpMultiplier", 1f) ?: 1f,
                        damageMultiplier = st?.getFloat("damageMultiplier", 1f) ?: 1f,
                        speedMultiplier = st?.getFloat("speedMultiplier", 1f) ?: 1f,
                        knockbackMultiplier = st?.getFloat("knockbackMultiplier", 1f) ?: 1f,
                        dashMultiplier = st?.getFloat("dashMultiplier", 1f) ?: 1f,
                        rangeMultiplier = st?.getFloat("rangeMultiplier", 1f) ?: 1f,
                        attackSpeedMultiplier = st?.getFloat("attackSpeedMultiplier", 1f) ?: 1f,
                        healMultiplier = st?.getFloat("healMultiplier", 1f) ?: 1f,
                        armorReduction = st?.getFloat("armorReduction", 0f) ?: 0f,
                        jumpMultiplier = st?.getFloat("jumpMultiplier", 1f) ?: 1f
                    )
                )
            )
            node = node.next
        }
        return CharactersConfig(characters = list)
    }

    fun parseMonetization(jsonString: String): MonetizationConfig {
        val root = reader.parse(jsonString)
        val inter = root.get("interstitial")
        val rew = root.get("rewarded")
        val ad = root.get("adUnits")
        val products = mutableListOf<IapProductConfig>()
        var pNode: JsonValue? = root.get("products").child
        while (pNode != null) {
            products.add(
                IapProductConfig(
                    id = pNode.getString("id"),
                    title = pNode.getString("title"),
                    priceDisplay = pNode.getString("priceDisplay"),
                    consumable = pNode.getBoolean("consumable"),
                    coins = pNode.getInt("coins")
                )
            )
            pNode = pNode.next
        }
        return MonetizationConfig(
            interstitial = InterstitialConfig(
                everyNMatches = inter.getInt("everyNMatches"),
                skipFirstNMatches = inter.getInt("skipFirstNMatches"),
                cooldownSeconds = inter.getFloat("cooldownSeconds")
            ),
            rewarded = RewardedConfig(
                doubleCoinsMultiplier = rew.getInt("doubleCoinsMultiplier"),
                survivalRevivesPerRun = rew.getInt("survivalRevivesPerRun")
            ),
            adUnits = AdUnitsConfig(
                androidInterstitialTestId = ad.getString("androidInterstitialTestId"),
                androidRewardedTestId = ad.getString("androidRewardedTestId"),
                iosInterstitialTestId = ad.getString("iosInterstitialTestId"),
                iosRewardedTestId = ad.getString("iosRewardedTestId"),
                maxAdContentRating = ad.getString("maxAdContentRating")
            ),
            products = products
        )
    }
}
