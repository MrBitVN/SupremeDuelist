// Mirrors: core/src/main/kotlin/com/stickclasharena/core/StickClashGame.kt
//          core/src/main/kotlin/com/stickclasharena/characters/StickmanRenderer.kt
//          core/src/main/kotlin/com/stickclasharena/maps/MapBuilder.kt
//          core/src/main/kotlin/com/stickclasharena/modes/SportsMode.kt
//          core/src/main/kotlin/com/stickclasharena/modes/SurvivalMode.kt

import SpriteKit
import SwiftUI

final class ArenaMatchState: ObservableObject {
    @Published var p1Score: Int = 0
    @Published var p2Score: Int = 0
    @Published var p1Hp: CGFloat = 100
    @Published var p2Hp: CGFloat = 100
    @Published var timeRemaining: Int = 90
    @Published var survivalWave: Int = 1
    @Published var isPaused: Bool = false
    @Published var isFinished: Bool = false
    @Published var winnerText: String = ""
    @Published var coinsEarned: Int = 0
}

private final class FighterEntity {
    let index: Int
    let root: SKNode
    let weaponNode: SKShapeNode
    let hpFill: SKShapeNode
    let lagFill: SKShapeNode
    let barBg: SKShapeNode
    let shieldNode: SKShapeNode
    let weapon: WeaponCfg
    var hp: CGFloat = 100
    var maxHp: CGFloat = 100
    var facingRight: Bool
    var cooldownTimer: TimeInterval = 0
    var portalCooldown: TimeInterval = 0
    var jumpsRemaining: Int = 2
    var shieldEnergy: CGFloat = 1.0
    var isBlocking: Bool = false
    var skillStateIndex: Int = 0

    init(index: Int, root: SKNode, weaponNode: SKShapeNode, barBg: SKShapeNode, hpFill: SKShapeNode, lagFill: SKShapeNode, shieldNode: SKShapeNode, weapon: WeaponCfg, facingRight: Bool) {
        self.index = index
        self.root = root
        self.weaponNode = weaponNode
        self.barBg = barBg
        self.hpFill = hpFill
        self.lagFill = lagFill
        self.shieldNode = shieldNode
        self.weapon = weapon
        self.facingRight = facingRight
    }
}

private final class ProjectileEntity {
    let node: SKShapeNode
    let ownerIdx: Int
    let damage: CGFloat
    let knockback: CGFloat
    var vx: CGFloat
    var vy: CGFloat
    var life: TimeInterval = 2.0

    init(node: SKShapeNode, ownerIdx: Int, damage: CGFloat, knockback: CGFloat, vx: CGFloat, vy: CGFloat) {
        self.node = node
        self.ownerIdx = ownerIdx
        self.damage = damage
        self.knockback = knockback
        self.vx = vx
        self.vy = vy
    }
}

final class ArenaScene: SKScene, SKPhysicsContactDelegate {
    private let map: MapCfg
    private let mode: GameModeType
    private let difficulty: AiDifficulty
    private let gravityY: CGFloat
    private let p1Color: SKColor
    private let p1Accent: SKColor
    private let p2Color: SKColor
    private let p2Accent: SKColor
    private let p1HeadStyle: String
    private let p2HeadStyle: String
    private let p1Weapon: WeaponCfg
    private let p2Weapon: WeaponCfg
    private let sportsUnarmed: Bool
    private let showHealthBars: Bool
    private let sportsTargetScore: Int
    private let state: ArenaMatchState
    private let audio: AudioManager
    private let onFinish: (Bool, Int) -> Void

    private var didSetup = false
    private var fighters: [FighterEntity] = []
    private var projectiles: [ProjectileEntity] = []
    private var ballNode: SKShapeNode?
    private var bannerLabel: SKLabelNode?
    private var timerAcc: TimeInterval = 0
    private var lastTime: TimeInterval = 0

    var p1MoveX: CGFloat = 0
    var p2MoveX: CGFloat = 0

    init(
        size: CGSize,
        map: MapCfg,
        mode: GameModeType,
        difficulty: AiDifficulty,
        gravityY: CGFloat,
        p1Hex: String,
        p1AccentHex: String,
        p2Hex: String,
        p2AccentHex: String,
        p1HeadStyle: String,
        p2HeadStyle: String,
        p1Weapon: WeaponCfg,
        p2Weapon: WeaponCfg,
        sportsUnarmed: Bool,
        showHealthBars: Bool,
        sportsDuration: Int,
        sportsTargetScore: Int,
        state: ArenaMatchState,
        audio: AudioManager,
        onFinish: @escaping (Bool, Int) -> Void
    ) {
        self.map = map
        self.mode = mode
        self.difficulty = difficulty
        self.gravityY = gravityY
        self.p1Color = SKColor(Color(hex: p1Hex))
        self.p1Accent = SKColor(Color(hex: p1AccentHex))
        self.p2Color = SKColor(Color(hex: p2Hex))
        self.p2Accent = SKColor(Color(hex: p2AccentHex))
        self.p1HeadStyle = p1HeadStyle
        self.p2HeadStyle = p2HeadStyle
        self.p1Weapon = p1Weapon
        self.p2Weapon = p2Weapon
        self.sportsUnarmed = sportsUnarmed
        self.showHealthBars = showHealthBars
        self.sportsTargetScore = sportsTargetScore
        self.state = state
        self.audio = audio
        self.onFinish = onFinish
        super.init(size: size)
        state.timeRemaining = sportsDuration
        self.scaleMode = .aspectFill
        self.backgroundColor = SKColor(red: 0.06, green: 0.14, blue: 0.30, alpha: 1.0)
    }

    required init?(coder aDecoder: NSCoder) {
        fatalError("init(coder:) has not been implemented")
    }

    override func didMove(to view: SKView) {
        guard !didSetup else { return }
        didSetup = true
        physicsWorld.gravity = CGVector(dx: 0, dy: gravityY * 0.45)
        physicsWorld.contactDelegate = self

        loadParallaxBackdrop()
        buildPlatformsAndHazards()
        spawnFightersAndBall()
    }

    private func loadParallaxBackdrop() {
        let folder = (mode == .football) ? "pitch_bridge" : ((mode == .basketball) ? "court_dino" : map.id)
        for (idx, layerName) in ["far", "mid", "near"].enumerated() {
            if let path = Bundle.main.path(forResource: layerName, ofType: "png", inDirectory: "maps/\(folder)"),
               let img = UIImage(contentsOfFile: path) {
                let node = SKSpriteNode(texture: SKTexture(image: img))
                node.size = size
                node.position = CGPoint(x: size.width * 0.5, y: size.height * 0.5)
                node.zPosition = CGFloat(-10 + idx)
                addChild(node)
            }
        }
    }

    private func buildPlatformsAndHazards() {
        let scale: CGFloat = 28.0
        let cx = size.width * 0.5
        let cy = size.height * 0.42
        let outline = SKColor(Color(hex: "#0A1526"))

        for p in map.platforms {
            let w = p.width * scale
            let h = p.height * scale
            let node = SKShapeNode(rectOf: CGSize(width: w, height: h), cornerRadius: 4)
            node.position = CGPoint(x: cx + p.x * scale, y: cy + p.y * scale)
            node.fillColor = (p.oneWay ?? false)
                ? SKColor(red: 0.28, green: 0.48, blue: 0.65, alpha: 1.0)
                : SKColor(red: 0.22, green: 0.27, blue: 0.36, alpha: 1.0)
            node.strokeColor = outline
            node.lineWidth = 2.5

            // Top-edge highlight matching Android MapRenderer
            let topEdge = SKShapeNode(rectOf: CGSize(width: max(4, w - 4), height: 3))
            topEdge.fillColor = SKColor(red: 0.55, green: 0.78, blue: 0.98, alpha: 0.75)
            topEdge.strokeColor = .clear
            topEdge.position = CGPoint(x: 0, y: h * 0.5 - 2)
            node.addChild(topEdge)

            node.physicsBody = SKPhysicsBody(rectangleOf: CGSize(width: w, height: h))
            node.physicsBody?.isDynamic = false
            node.physicsBody?.categoryBitMask = 1
            addChild(node)
        }

        for b in map.bouncePads ?? [] {
            let pad = SKShapeNode(rectOf: CGSize(width: b.width * scale, height: 10), cornerRadius: 3)
            pad.position = CGPoint(x: cx + b.x * scale, y: cy + b.y * scale)
            pad.fillColor = SKColor(DesignTokens.Colors.tileGreen)
            pad.strokeColor = outline
            pad.lineWidth = 2
            addChild(pad)
        }

        for h in map.hazards ?? [] {
            let hz = SKShapeNode(rectOf: CGSize(width: h.width * scale, height: h.height * scale), cornerRadius: 2)
            hz.position = CGPoint(x: cx + h.x * scale, y: cy + h.y * scale)
            hz.fillColor = SKColor(DesignTokens.Colors.tileRed.opacity(0.78))
            hz.strokeColor = outline
            hz.lineWidth = 1.5
            addChild(hz)
        }

        for p in map.portals ?? [] {
            for (px, py, col) in [(p.ax, p.ay, SKColor.cyan), (p.bx, p.by, SKColor.magenta)] {
                let ring = SKShapeNode(circleOfRadius: 16)
                ring.position = CGPoint(x: cx + px * scale, y: cy + py * scale)
                ring.fillColor = col.withAlphaComponent(0.35)
                ring.strokeColor = col
                ring.lineWidth = 3
                addChild(ring)
            }
        }

        if mode == .football {
            buildFootballGoals(cx: cx, cy: cy)
        } else if mode == .basketball {
            buildBasketballHoops(cx: cx, cy: cy)
        }
    }

    private func buildFootballGoals(cx: CGFloat, cy: CGFloat) {
        for side in [-1.0, 1.0] {
            let gx = cx + CGFloat(side) * (size.width * 0.42)
            let goal = SKShapeNode(rectOf: CGSize(width: 22, height: 84), cornerRadius: 3)
            goal.position = CGPoint(x: gx, y: cy - 12)
            goal.fillColor = SKColor.white.withAlphaComponent(0.18)
            goal.strokeColor = .white
            goal.lineWidth = 3
            addChild(goal)
        }
    }

    private func buildBasketballHoops(cx: CGFloat, cy: CGFloat) {
        for side in [-1.0, 1.0] {
            let hx = cx + CGFloat(side) * (size.width * 0.39)
            let rim = SKShapeNode(rectOf: CGSize(width: 34, height: 6), cornerRadius: 2)
            rim.position = CGPoint(x: hx, y: cy + 56)
            rim.fillColor = SKColor(DesignTokens.Colors.tileOrange)
            rim.strokeColor = .white
            rim.lineWidth = 2
            addChild(rim)
        }
    }

    private func spawnFightersAndBall() {
        let cx = size.width * 0.5
        let cy = size.height * 0.55
        let count: Int
        switch mode {
        case .threePlayerLocal: count = 3
        case .fourPlayerLocal: count = 4
        default: count = 2
        }

        let colors: [SKColor] = [p1Color, p2Color, SKColor(DesignTokens.Colors.tileGreen), SKColor(DesignTokens.Colors.tileOrange)]
        let accents: [SKColor] = [p1Accent, p2Accent, .white, .yellow]
        let heads = [p1HeadStyle, p2HeadStyle, "NONE", "NONE"]
        let wpns = [p1Weapon, p2Weapon, p1Weapon, p2Weapon]

        for i in 0..<count {
            let offsetX = CGFloat(i - (count - 1) / 2) * 140 - (count == 2 ? 60 : 0)
            let entity = createStickmanEntity(
                index: i,
                color: colors[i % colors.count],
                accent: accents[i % accents.count],
                headStyle: heads[i % heads.count],
                weapon: wpns[i % wpns.count],
                facingRight: i % 2 == 0,
                category: UInt32(1 << (i + 1))
            )
            entity.root.position = CGPoint(x: cx + offsetX, y: cy)
            addChild(entity.root)
            fighters.append(entity)
        }

        if mode == .football || mode == .basketball {
            let radius: CGFloat = (mode == .football) ? 14 : 15
            let ball = SKShapeNode(circleOfRadius: radius)
            ball.fillColor = (mode == .football) ? .white : SKColor(DesignTokens.Colors.tileOrange)
            ball.strokeColor = SKColor(Color(hex: "#0A1526"))
            ball.lineWidth = 2.5
            ball.position = CGPoint(x: cx, y: cy + 40)
            ball.physicsBody = SKPhysicsBody(circleOfRadius: radius)
            ball.physicsBody?.restitution = 0.72
            ball.physicsBody?.friction = 0.35
            ball.physicsBody?.linearDamping = 0.4
            addChild(ball)
            ballNode = ball
        }
    }

    private func createStickmanEntity(
        index: Int,
        color: SKColor,
        accent: SKColor,
        headStyle: String,
        weapon: WeaponCfg,
        facingRight: Bool,
        category: UInt32
    ) -> FighterEntity {
        let root = SKNode()
        let outline = SKColor(Color(hex: "#0A1526"))

        // Articulated stickman parts: legs, torso, arms, head, hat, weapon, and floating HP bar
        for legSide in [-1.0, 1.0] {
            let leg = SKShapeNode(rectOf: CGSize(width: 7, height: 22), cornerRadius: 3.5)
            leg.position = CGPoint(x: CGFloat(legSide) * 7, y: -20)
            leg.zRotation = CGFloat(legSide) * -0.22
            leg.fillColor = color
            leg.strokeColor = outline
            leg.lineWidth = 2
            root.addChild(leg)
        }

        let torso = SKShapeNode(rectOf: CGSize(width: 11, height: 28), cornerRadius: 5)
        torso.fillColor = color
        torso.strokeColor = outline
        torso.lineWidth = 2.5
        root.addChild(torso)

        let sash = SKShapeNode(rectOf: CGSize(width: 11, height: 6), cornerRadius: 2)
        sash.fillColor = accent
        sash.strokeColor = .clear
        sash.position = CGPoint(x: 0, y: -4)
        root.addChild(sash)

        let arm = SKShapeNode(rectOf: CGSize(width: 18, height: 6), cornerRadius: 3)
        arm.position = CGPoint(x: facingRight ? 10 : -10, y: 6)
        arm.fillColor = color
        arm.strokeColor = outline
        arm.lineWidth = 2
        root.addChild(arm)

        let head = SKShapeNode(circleOfRadius: 11)
        head.position = CGPoint(x: 0, y: 23)
        head.fillColor = color
        head.strokeColor = outline
        head.lineWidth = 2.5
        root.addChild(head)

        if headStyle != "NONE" {
            let hat = SKShapeNode(rectOf: CGSize(width: 18, height: headStyle == "CROWN" ? 10 : 12), cornerRadius: 2)
            hat.position = CGPoint(x: 0, y: 36)
            hat.fillColor = (headStyle == "CROWN" || headStyle == "HALO") ? SKColor(DesignTokens.Colors.tileYellow) : accent
            hat.strokeColor = outline
            hat.lineWidth = 2
            root.addChild(hat)
        }

        let showWpn = !((mode == .football || mode == .basketball) && sportsUnarmed)
        let wpnNode = buildWeaponShape(weapon: weapon, outline: outline)
        wpnNode.position = CGPoint(x: facingRight ? 18 : -18, y: 8)
        wpnNode.xScale = facingRight ? 1 : -1
        wpnNode.isHidden = !showWpn
        root.addChild(wpnNode)

        // Floating HP bar above head (green for P1, red for enemy)
        let barW: CGFloat = 44
        let barBg = SKShapeNode(rectOf: CGSize(width: barW + 4, height: 9), cornerRadius: 3)
        barBg.position = CGPoint(x: 0, y: 48)
        barBg.fillColor = outline
        barBg.strokeColor = .clear
        barBg.isHidden = !showHealthBars
        root.addChild(barBg)

        let lagFill = SKShapeNode(rectOf: CGSize(width: barW, height: 5), cornerRadius: 2)
        lagFill.fillColor = .white
        lagFill.strokeColor = .clear
        barBg.addChild(lagFill)

        let hpFill = SKShapeNode(rectOf: CGSize(width: barW, height: 5), cornerRadius: 2)
        hpFill.fillColor = (index == 0) ? SKColor(DesignTokens.Colors.tileGreen) : SKColor(DesignTokens.Colors.tileRed)
        hpFill.strokeColor = .clear
        barBg.addChild(hpFill)

        // Shrinking defensive shield bubble
        let shieldNode = SKShapeNode(circleOfRadius: 34)
        shieldNode.fillColor = SKColor.cyan.withAlphaComponent(0.22)
        shieldNode.strokeColor = .cyan
        shieldNode.lineWidth = 2.5
        shieldNode.isHidden = true
        root.addChild(shieldNode)

        root.physicsBody = SKPhysicsBody(rectangleOf: CGSize(width: 24, height: 58))
        root.physicsBody?.allowsRotation = false
        root.physicsBody?.categoryBitMask = category
        root.physicsBody?.collisionBitMask = 1
        root.physicsBody?.contactTestBitMask = 1
        return FighterEntity(index: index, root: root, weaponNode: wpnNode, barBg: barBg, hpFill: hpFill, lagFill: lagFill, shieldNode: shieldNode, weapon: weapon, facingRight: facingRight)
    }

    private func buildWeaponShape(weapon: WeaponCfg, outline: SKColor) -> SKShapeNode {
        let col = SKColor(Color(hex: weapon.color))
        let len = CGFloat(min(38.0, max(18.0, weapon.range * 14.0)))
        let id = weapon.id.lowercased()
        let base: SKShapeNode

        if id == "energy_shield" || id == "football" || id == "basketball" || id == "snowball" {
            base = SKShapeNode(circleOfRadius: id == "energy_shield" ? 13 : 9)
        } else if id == "hammer" || id == "axe" || id == "anchor" || id == "laptop" {
            base = SKShapeNode(rectOf: CGSize(width: len, height: 5), cornerRadius: 2)
            let head = SKShapeNode(rectOf: CGSize(width: id == "laptop" ? 16 : 12, height: id == "laptop" ? 12 : 18), cornerRadius: 3)
            head.position = CGPoint(x: len * 0.45, y: 0)
            head.fillColor = col
            head.strokeColor = outline
            head.lineWidth = 2
            base.addChild(head)
        } else if id == "bow" || id == "harp" || id == "boomerang" {
            base = SKShapeNode(rectOf: CGSize(width: 8, height: 26), cornerRadius: 4)
        } else if id == "scepter" || id == "thunderbolt" || id == "magnet" || id == "ice_cream" {
            base = SKShapeNode(rectOf: CGSize(width: len, height: 4), cornerRadius: 2)
            let orb = SKShapeNode(circleOfRadius: 7)
            orb.position = CGPoint(x: len * 0.5, y: 0)
            orb.fillColor = col
            orb.strokeColor = outline
            orb.lineWidth = 2
            base.addChild(orb)
        } else {
            // Sword, Katana, Rapier, Dagger, Lance, Gun, Warp Gun, Kunai, Guitar, Boxing Gloves
            base = SKShapeNode(rectOf: CGSize(width: len, height: 6), cornerRadius: 2.5)
            let guardNode = SKShapeNode(rectOf: CGSize(width: 4, height: 14), cornerRadius: 1.5)
            guardNode.position = CGPoint(x: -len * 0.32, y: 0)
            guardNode.fillColor = SKColor(DesignTokens.Colors.tileYellow)
            guardNode.strokeColor = outline
            guardNode.lineWidth = 1.5
            base.addChild(guardNode)
        }
        base.fillColor = col
        base.strokeColor = outline
        base.lineWidth = 2
        return base
    }

    func didBegin(_ contact: SKPhysicsContact) {
        let maskA = contact.bodyA.categoryBitMask
        let maskB = contact.bodyB.categoryBitMask
        if maskA == 1 || maskB == 1 {
            let fighterMask = (maskA == 1) ? maskB : maskA
            for f in fighters where f.root.physicsBody?.categoryBitMask == fighterMask {
                f.jumpsRemaining = 2
            }
        }
    }

    func triggerJump(player: Int) {
        guard player < fighters.count else { return }
        let f = fighters[player]
        guard f.jumpsRemaining > 0 else { return }
        f.jumpsRemaining -= 1
        f.physicsBody?.velocity.dy = 0
        f.physicsBody?.applyImpulse(CGVector(dx: 0, dy: 24))
        audio.haptic(.light)
    }

    func toggleShield(player: Int) {
        guard player < fighters.count else { return }
        let f = fighters[player]
        if f.shieldEnergy > 0.12 {
            f.isBlocking.toggle()
        } else {
            f.isBlocking = false
        }
        f.shieldNode.isHidden = !f.isBlocking
    }

    func triggerAttack(player: Int) {
        guard player < fighters.count else { return }
        let attacker = fighters[player]
        guard attacker.cooldownTimer <= 0 else { return }
        attacker.cooldownTimer = max(0.18, attacker.weapon.cooldown)
        attacker.skillStateIndex = (attacker.skillStateIndex + 1) % 3
        let skillColors: [SKColor] = [SKColor(Color(hex: attacker.weapon.color)), .cyan, .yellow]
        attacker.weaponNode.strokeColor = skillColors[attacker.skillStateIndex]

        audio.playSfx("swing")
        audio.haptic(.medium)

        // Swing animation
        let dir: CGFloat = attacker.facingRight ? 1 : -1
        let swing = SKAction.sequence([
            SKAction.rotate(byAngle: -dir * 1.1, duration: 0.07),
            SKAction.rotate(byAngle: dir * 1.1, duration: 0.12)
        ])
        attacker.weaponNode.run(swing)

        // Ranged / Thrown weapons spawn a projectile
        let wType = attacker.weapon.type.uppercased()
        if wType == "RANGED" || wType == "THROWN" || wType == "MAGIC" {
            let proj = SKShapeNode(circleOfRadius: 6)
            proj.fillColor = SKColor(Color(hex: attacker.weapon.color))
            proj.strokeColor = SKColor(Color(hex: "#0A1526"))
            proj.lineWidth = 2
            proj.position = CGPoint(x: attacker.root.position.x + dir * 24, y: attacker.root.position.y + 8)
            addChild(proj)
            projectiles.append(ProjectileEntity(
                node: proj,
                ownerIdx: player,
                damage: CGFloat(attacker.weapon.damage),
                knockback: CGFloat(attacker.weapon.knockback),
                vx: dir * 420,
                vy: (wType == "THROWN") ? 130 : 0
            ))
            return
        }

        // Melee / area check against other fighters
        let hitRange = CGFloat(max(78.0, attacker.weapon.range * 48.0))
        for target in fighters where target.index != player {
            let dist = hypot(attacker.root.position.x - target.root.position.x, attacker.root.position.y - target.root.position.y)
            if dist <= hitRange {
                applyHit(attackerIdx: player, target: target, damage: CGFloat(attacker.weapon.damage), knockback: CGFloat(attacker.weapon.knockback))
            }
        }
    }

    private func applyHit(attackerIdx: Int, target: FighterEntity, damage: CGFloat, knockback: CGFloat) {
        audio.playSfx("hit_1")
        let attackerX = fighters[attackerIdx].root.position.x
        let dir: CGFloat = (target.root.position.x >= attackerX) ? 1 : -1
        let blocked = target.isBlocking && target.shieldEnergy > 0.05
        let effectiveDmg = blocked ? damage * 0.35 : damage
        let effectiveKb = blocked ? knockback * 0.45 : knockback
        target.root.physicsBody?.applyImpulse(CGVector(dx: dir * max(10, effectiveKb * 1.8), dy: 11))
        target.hp = max(0, target.hp - effectiveDmg)

        let ratio = max(0, target.hp / target.maxHp)
        target.hpFill.xScale = ratio
        target.lagFill.run(SKAction.scaleX(to: ratio, duration: 0.35))

        DispatchQueue.main.async {
            if target.index == 0 {
                self.state.p1Hp = target.hp
                if target.hp == 0 { self.finishMatch(p1Won: false) }
            } else if target.index == 1 {
                self.state.p2Hp = target.hp
                if target.hp == 0 { self.finishMatch(p1Won: true) }
            }
        }
    }

    private func finishMatch(p1Won: Bool) {
        guard !state.isFinished else { return }
        audio.playSfx("ko")
        state.isFinished = true
        state.winnerText = p1Won ? "VICTORY!" : "DEFEAT"
        let reward = p1Won ? 30 : 10
        state.coinsEarned = reward
        onFinish(p1Won, reward)
    }

    override func update(_ currentTime: TimeInterval) {
        guard !state.isPaused, !state.isFinished else {
            lastTime = currentTime
            return
        }
        let dt = (lastTime == 0) ? (1.0 / 60.0) : min(0.05, currentTime - lastTime)
        lastTime = currentTime

        for f in fighters {
            if f.cooldownTimer > 0 { f.cooldownTimer = max(0, f.cooldownTimer - dt) }
            if f.portalCooldown > 0 { f.portalCooldown = max(0, f.portalCooldown - dt) }
            // Decaying shield energy
            if f.isBlocking {
                f.shieldEnergy = max(0, f.shieldEnergy - CGFloat(0.55 * dt))
                f.shieldNode.setScale(max(0.25, f.shieldEnergy))
                if f.shieldEnergy <= 0.02 {
                    f.isBlocking = false
                    f.shieldNode.isHidden = true
                }
            } else {
                f.shieldEnergy = min(1.0, f.shieldEnergy + CGFloat(0.35 * dt))
            }
            // Out-of-bounds pit check
            if f.root.position.y < -40 {
                if f.index == 0 { finishMatch(p1Won: false) } else if f.index == 1 { finishMatch(p1Won: true) }
            }
        }

        if !fighters.isEmpty {
            fighters[0].root.physicsBody?.velocity.dx = p1MoveX * 220
            if abs(p1MoveX) > 0.1 { fighters[0].facingRight = p1MoveX > 0 }
            // Intuitive auto-attack when opponent is inside weapon range
            if fighters.count > 1 && mode != .football && mode != .basketball {
                let p1 = fighters[0]
                let p2 = fighters[1]
                let hitRange = CGFloat(max(78.0, p1.weapon.range * 48.0))
                if p1.cooldownTimer <= 0 && hypot(p1.root.position.x - p2.root.position.x, p1.root.position.y - p2.root.position.y) <= hitRange {
                    triggerAttack(player: 0)
                }
            }
        }
        if fighters.count > 1 {
            if mode == .oneVsAi || mode == .survival {
                let p1 = fighters[0]
                let cpu = fighters[1]
                let dx = p1.root.position.x - cpu.root.position.x
                let dy = p1.root.position.y - cpu.root.position.y
                let speed: CGFloat = (difficulty == .hard) ? 215 : ((difficulty == .normal) ? 185 : 145)
                let aiMove: CGFloat = abs(dx) > 52 ? (dx > 0 ? 1 : -1) : 0
                cpu.root.physicsBody?.velocity.dx = aiMove * speed
                cpu.facingRight = dx >= 0
                if dy > 36 && cpu.jumpsRemaining > 0 && Int.random(in: 0..<24) == 0 {
                    triggerJump(player: 1)
                }
                if abs(dx) < 88 && cpu.cooldownTimer <= 0 && (difficulty != .easy || Int.random(in: 0..<18) == 0) {
                    triggerAttack(player: 1)
                }
            } else {
                fighters[1].root.physicsBody?.velocity.dx = p2MoveX * 220
                if abs(p2MoveX) > 0.1 { fighters[1].facingRight = p2MoveX > 0 }
                if fighters.count > 1 && mode != .football && mode != .basketball {
                    let p2 = fighters[1]
                    let p1 = fighters[0]
                    let hitRange = CGFloat(max(78.0, p2.weapon.range * 48.0))
                    if p2.cooldownTimer <= 0 && hypot(p2.root.position.x - p1.root.position.x, p2.root.position.y - p1.root.position.y) <= hitRange {
                        triggerAttack(player: 1)
                    }
                }
            }
        }

        // Update projectiles
        for idx in projectiles.indices.reversed() {
            let p = projectiles[idx]
            p.life -= dt
            p.node.position.x += p.vx * CGFloat(dt)
            p.node.position.y += p.vy * CGFloat(dt)
            var hit = false
            for target in fighters where target.index != p.ownerIdx {
                if hypot(p.node.position.x - target.root.position.x, p.node.position.y - target.root.position.y) < 26 {
                    applyHit(attackerIdx: p.ownerIdx, target: target, damage: p.damage, knockback: p.knockback)
                    hit = true
                    break
                }
            }
            if hit || p.life <= 0 {
                p.node.removeFromParent()
                projectiles.remove(at: idx)
            }
        }

        // Sports timer & Football goal / Basketball top-down rim scoring + contact kick
        if mode == .football || mode == .basketball {
            if let ball = ballNode {
                // Contact kick / dribble impulse from fighters
                for f in fighters {
                    let dx = ball.position.x - f.root.position.x
                    let dy = ball.position.y - f.root.position.y
                    if hypot(dx, dy) < 38 {
                        let dirX: CGFloat = dx >= 0 ? 1 : -1
                        if mode == .football {
                            ball.physicsBody?.applyImpulse(CGVector(dx: dirX * 14, dy: 9))
                        } else {
                            let targetHoopX = (f.index == 0) ? (size.width * 0.89) : (size.width * 0.11)
                            let shotDx = targetHoopX - ball.position.x
                            ball.physicsBody?.velocity = CGVector(dx: shotDx * 1.15, dy: 340)
                        }
                    }
                }

                let cx = size.width * 0.5
                let cy = size.height * 0.42
                if mode == .football && abs(ball.position.x - cx) > size.width * 0.41 {
                    let p1Scored = ball.position.x > cx
                    showGoalBanner("GOAL!")
                    ball.position = CGPoint(x: cx, y: size.height * 0.58)
                    ball.physicsBody?.velocity = .zero
                    DispatchQueue.main.async {
                        if p1Scored { self.state.p1Score += 1 } else { self.state.p2Score += 1 }
                        if self.sportsTargetScore > 0 && (self.state.p1Score >= self.sportsTargetScore || self.state.p2Score >= self.sportsTargetScore) {
                            self.finishMatch(p1Won: self.state.p1Score >= self.state.p2Score)
                        }
                    }
                } else if mode == .basketball,
                          let velY = ball.physicsBody?.velocity.dy,
                          velY < 0,
                          abs(ball.position.y - (cy + 56)) < 18,
                          abs(abs(ball.position.x - cx) - size.width * 0.39) < 22 {
                    let p1Scored = ball.position.x > cx
                    showGoalBanner("SCORE!")
                    ball.position = CGPoint(x: cx, y: size.height * 0.58)
                    ball.physicsBody?.velocity = .zero
                    DispatchQueue.main.async {
                        if p1Scored { self.state.p1Score += 2 } else { self.state.p2Score += 2 }
                        if self.sportsTargetScore > 0 && (self.state.p1Score >= self.sportsTargetScore || self.state.p2Score >= self.sportsTargetScore) {
                            self.finishMatch(p1Won: self.state.p1Score >= self.state.p2Score)
                        }
                    }
                }
            }
            timerAcc += dt
            if timerAcc >= 1.0 {
                timerAcc -= 1.0
                DispatchQueue.main.async {
                    if self.state.timeRemaining > 0 {
                        self.state.timeRemaining -= 1
                    } else {
                        self.finishMatch(p1Won: self.state.p1Score >= self.state.p2Score)
                    }
                }
            }
        }
    }

    private func showGoalBanner(_ text: String) {
        bannerLabel?.removeFromParent()
        let lbl = SKLabelNode(text: text)
        lbl.fontName = "AvenirNext-Heavy"
        lbl.fontSize = 34
        lbl.fontColor = SKColor(DesignTokens.Colors.tileYellow)
        lbl.position = CGPoint(x: size.width * 0.5, y: size.height * 0.72)
        lbl.zPosition = 50
        addChild(lbl)
        bannerLabel = lbl
        lbl.run(SKAction.sequence([SKAction.wait(forDuration: 1.1), SKAction.fadeOut(withDuration: 0.25), SKAction.removeFromParent()]))
    }
}

private extension FighterEntity {
    var physicsBody: SKPhysicsBody? { root.physicsBody }
}
