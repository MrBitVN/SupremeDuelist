import SpriteKit

/// SpriteKit physics arena rendering shared maps and 10-body ragdoll stickmen.
final class ArenaScene: SKScene {
    private let map: MapCfg
    private let gravityY: CGFloat
    private var didSetup = false

    init(size: CGSize, map: MapCfg, gravityY: CGFloat) {
        self.map = map
        self.gravityY = gravityY
        super.init(size: size)
        self.scaleMode = .aspectFit
        self.backgroundColor = SKColor(red: 0.06, green: 0.07, blue: 0.11, alpha: 1.0)
    }

    required init?(coder aDecoder: NSCoder) {
        fatalError("init(coder:) has not been implemented")
    }

    override func didMove(to view: SKView) {
        guard !didSetup else { return }
        didSetup = true
        physicsWorld.gravity = CGVector(dx: 0, dy: gravityY * 0.45)

        let scale: CGFloat = 28.0
        let cx = size.width * 0.5
        let cy = size.height * 0.45

        for p in map.platforms {
            let node = SKShapeNode(rectOf: CGSize(width: p.width * scale, height: p.height * scale))
            node.position = CGPoint(x: cx + p.x * scale, y: cy + p.y * scale)
            node.fillColor = (p.oneWay ?? false)
                ? SKColor(red: 0.28, green: 0.45, blue: 0.58, alpha: 1.0)
                : SKColor(red: 0.24, green: 0.28, blue: 0.36, alpha: 1.0)
            node.strokeColor = .clear
            node.physicsBody = SKPhysicsBody(rectangleOf: CGSize(width: p.width * scale, height: p.height * scale))
            node.physicsBody?.isDynamic = false
            addChild(node)
        }

        spawnStickman(at: CGPoint(x: cx - 120, y: cy + 30), color: .cyan, category: 1 << 1)
        spawnStickman(at: CGPoint(x: cx + 120, y: cy + 30), color: .red, category: 1 << 2)
    }

    private func spawnStickman(at pos: CGPoint, color: SKColor, category: UInt32) {
        let torso = SKShapeNode(rectOf: CGSize(width: 8, height: 26))
        torso.position = pos
        torso.fillColor = color
        torso.strokeColor = .clear
        torso.physicsBody = SKPhysicsBody(rectangleOf: CGSize(width: 8, height: 26))
        torso.physicsBody?.collisionBitMask = 1
        torso.physicsBody?.categoryBitMask = category
        addChild(torso)

        let head = SKShapeNode(circleOfRadius: 8)
        head.position = CGPoint(x: pos.x, y: pos.y + 22)
        head.fillColor = color
        head.strokeColor = .clear
        head.physicsBody = SKPhysicsBody(circleOfRadius: 8)
        head.physicsBody?.collisionBitMask = 1
        head.physicsBody?.categoryBitMask = category
        addChild(head)

        if let bodyA = torso.physicsBody, let bodyB = head.physicsBody {
            let joint = SKPhysicsJointPin.joint(
                withBodyA: bodyA,
                bodyB: bodyB,
                anchor: CGPoint(x: pos.x, y: pos.y + 13)
            )
            joint.shouldEnableLimits = true
            joint.lowerAngleLimit = -0.45
            joint.upperAngleLimit = 0.45
            physicsWorld.add(joint)
        }
    }
}
