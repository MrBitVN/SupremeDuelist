// Mirrors: core/src/main/kotlin/com/stickclasharena/core/StickClashGame.kt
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

final class ArenaScene: SKScene, SKPhysicsContactDelegate {
    private let map: MapCfg
    private let mode: GameModeType
    private let gravityY: CGFloat
    private let p1Color: SKColor
    private let p2Color: SKColor
    private let state: ArenaMatchState
    private let audio: AudioManager
    private let onFinish: (Bool, Int) -> Void

    private var didSetup = false
    private var fighters: [SKNode] = []
    private var ballNode: SKShapeNode?
    private var timerAcc: TimeInterval = 0
    private var lastTime: TimeInterval = 0

    var p1MoveX: CGFloat = 0
    var p2MoveX: CGFloat = 0

    init(
        size: CGSize,
        map: MapCfg,
        mode: GameModeType,
        gravityY: CGFloat,
        p1Hex: String,
        p2Hex: String,
        state: ArenaMatchState,
        audio: AudioManager,
        onFinish: @escaping (Bool, Int) -> Void
    ) {
        self.map = map
        self.mode = mode
        self.gravityY = gravityY
        self.p1Color = SKColor(Color(hex: p1Hex))
        self.p2Color = SKColor(Color(hex: p2Hex))
        self.state = state
        self.audio = audio
        self.onFinish = onFinish
        super.init(size: size)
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

        for p in map.platforms {
            let node = SKShapeNode(rectOf: CGSize(width: p.width * scale, height: p.height * scale), cornerRadius: 4)
            node.position = CGPoint(x: cx + p.x * scale, y: cy + p.y * scale)
            node.fillColor = (p.oneWay ?? false)
                ? SKColor(red: 0.28, green: 0.48, blue: 0.65, alpha: 1.0)
                : SKColor(red: 0.22, green: 0.27, blue: 0.36, alpha: 1.0)
            node.strokeColor = SKColor(Color(hex: "#0A1526"))
            node.lineWidth = 2
            node.physicsBody = SKPhysicsBody(rectangleOf: CGSize(width: p.width * scale, height: p.height * scale))
            node.physicsBody?.isDynamic = false
            node.physicsBody?.categoryBitMask = 1
            addChild(node)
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

        let colors: [SKColor] = [p1Color, p2Color, .green, .orange]
        for i in 0..<count {
            let offsetX = CGFloat(i - (count - 1) / 2) * 140 - (count == 2 ? 60 : 0)
            let node = createStickmanNode(color: colors[i % colors.count], category: UInt32(1 << (i + 1)))
            node.position = CGPoint(x: cx + offsetX, y: cy)
            addChild(node)
            fighters.append(node)
        }

        if mode == .football || mode == .basketball {
            let radius: CGFloat = (mode == .football) ? 14 : 15
            let ball = SKShapeNode(circleOfRadius: radius)
            ball.fillColor = (mode == .football) ? .white : .orange
            ball.strokeColor = .black
            ball.lineWidth = 2
            ball.position = CGPoint(x: cx, y: cy + 40)
            ball.physicsBody = SKPhysicsBody(circleOfRadius: radius)
            ball.physicsBody?.restitution = 0.72
            ball.physicsBody?.friction = 0.35
            addChild(ball)
            ballNode = ball
        }
    }

    private func createStickmanNode(color: SKColor, category: UInt32) -> SKNode {
        let root = SKNode()
        let torso = SKShapeNode(rectOf: CGSize(width: 12, height: 34), cornerRadius: 5)
        torso.fillColor = color
        torso.strokeColor = SKColor(Color(hex: "#0A1526"))
        torso.lineWidth = 2.5
        root.addChild(torso)

        let head = SKShapeNode(circleOfRadius: 11)
        head.position = CGPoint(x: 0, y: 26)
        head.fillColor = color
        head.strokeColor = SKColor(Color(hex: "#0A1526"))
        head.lineWidth = 2.5
        root.addChild(head)

        root.physicsBody = SKPhysicsBody(rectangleOf: CGSize(width: 24, height: 52))
        root.physicsBody?.allowsRotation = false
        root.physicsBody?.categoryBitMask = category
        root.physicsBody?.collisionBitMask = 1
        return root
    }

    func triggerJump(player: Int) {
        guard player < fighters.count else { return }
        fighters[player].physicsBody?.applyImpulse(CGVector(dx: 0, dy: 24))
        audio.haptic(.light)
    }

    func triggerAttack(player: Int) {
        guard player < fighters.count else { return }
        audio.playSfx("swing")
        audio.haptic(.medium)
        let attacker = fighters[player]
        let targetIdx = (player == 0) ? 1 : 0
        guard targetIdx < fighters.count else { return }
        let target = fighters[targetIdx]
        let dist = hypot(attacker.position.x - target.position.x, attacker.position.y - target.position.y)
        if dist < 95 {
            audio.playSfx("hit_1")
            let dir: CGFloat = (target.position.x >= attacker.position.x) ? 1 : -1
            target.physicsBody?.applyImpulse(CGVector(dx: dir * 20, dy: 12))
            DispatchQueue.main.async {
                if player == 0 {
                    self.state.p2Hp = max(0, self.state.p2Hp - 18)
                    if self.state.p2Hp == 0 { self.finishMatch(p1Won: true) }
                } else {
                    self.state.p1Hp = max(0, self.state.p1Hp - 18)
                    if self.state.p1Hp == 0 { self.finishMatch(p1Won: false) }
                }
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

        if !fighters.isEmpty {
            fighters[0].physicsBody?.velocity.dx = p1MoveX * 220
        }
        if fighters.count > 1 {
            if mode == .oneVsAi || mode == .survival {
                let dx = fighters[0].position.x - fighters[1].position.x
                let aiMove: CGFloat = abs(dx) > 48 ? (dx > 0 ? 0.65 : -0.65) : 0
                fighters[1].physicsBody?.velocity.dx = aiMove * 185
            } else {
                fighters[1].physicsBody?.velocity.dx = p2MoveX * 220
            }
        }

        // Sports 90s timer
        if mode == .football || mode == .basketball {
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
}
