// Mirrors: core/src/main/kotlin/com/stickclasharena/core/WifiLanService.kt

import Combine
import Foundation
import Network

struct FighterInputPacket {
    var moveX: Float = 0
    var jumpPressed: Bool = false
    var jumpHeld: Bool = false
    var dashPressed: Bool = false
    var attackPressed: Bool = false
    var attackHeld: Bool = false
}

final class WifiLanService: ObservableObject {
    static let port: UInt16 = 24680
    static let unlockLevel: Int = 9

    @Published var statusText: String = "Offline"
    @Published var isConnected: Bool = false
    @Published var remoteInput = FighterInputPacket()

    private var listener: NWListener?
    private var connection: NWConnection?

    func hostRoom(onConnected: @escaping () -> Void = {}) {
        stop()
        statusText = "Hosting on port \(Self.port)..."
        do {
            let nwPort = NWEndpoint.Port(rawValue: Self.port)!
            let l = try NWListener(using: .tcp, on: nwPort)
            listener = l
            l.stateUpdateHandler = { [weak self] state in
                DispatchQueue.main.async {
                    if case .ready = state {
                        self?.statusText = "Room Ready (Port \(Self.port)) - Waiting..."
                    } else if case .failed(let err) = state {
                        self?.statusText = "LAN Host Error: \(err.localizedDescription)"
                    }
                }
            }
            l.newConnectionHandler = { [weak self] conn in
                self?.attachConnection(conn, role: "Host", onConnected: onConnected)
            }
            l.start(queue: .global(qos: .userInitiated))
        } catch {
            statusText = "LAN Host Error: \(error.localizedDescription)"
        }
    }

    func joinRoom(hostIp: String, onConnected: @escaping () -> Void = {}) {
        stop()
        statusText = "Joining \(hostIp):\(Self.port)..."
        let host = NWEndpoint.Host(hostIp)
        let port = NWEndpoint.Port(rawValue: Self.port)!
        let conn = NWConnection(host: host, port: port, using: .tcp)
        attachConnection(conn, role: "Client", onConnected: onConnected)
    }

    private func attachConnection(_ conn: NWConnection, role: String, onConnected: @escaping () -> Void) {
        connection = conn
        conn.stateUpdateHandler = { [weak self] state in
            DispatchQueue.main.async {
                switch state {
                case .ready:
                    self?.isConnected = true
                    self?.statusText = "Connected (\(role))"
                    onConnected()
                    self?.receiveLoop(conn)
                case .failed(let err):
                    self?.isConnected = false
                    self?.statusText = "LAN \(role) Error: \(err.localizedDescription)"
                case .cancelled:
                    self?.isConnected = false
                    self?.statusText = "Offline"
                default:
                    break
                }
            }
        }
        conn.start(queue: .global(qos: .userInitiated))
    }

    func sendInput(_ pkt: FighterInputPacket) {
        guard let conn = connection, isConnected else { return }
        let line = "\(pkt.moveX),\(pkt.jumpPressed),\(pkt.jumpHeld),\(pkt.dashPressed),\(pkt.attackPressed),\(pkt.attackHeld)\n"
        if let data = line.data(using: .utf8) {
            conn.send(content: data, completion: .contentProcessed { _ in })
        }
    }

    private func receiveLoop(_ conn: NWConnection) {
        conn.receive(minimumIncompleteLength: 1, maximumLength: 256) { [weak self] data, _, isComplete, _ in
            if let data = data, let text = String(data: data, encoding: .utf8) {
                for line in text.split(separator: "\n") {
                    let parts = line.split(separator: ",")
                    if parts.count >= 6 {
                        let pkt = FighterInputPacket(
                            moveX: Float(parts[0]) ?? 0,
                            jumpPressed: Bool(String(parts[1])) ?? false,
                            jumpHeld: Bool(String(parts[2])) ?? false,
                            dashPressed: Bool(String(parts[3])) ?? false,
                            attackPressed: Bool(String(parts[4])) ?? false,
                            attackHeld: Bool(String(parts[5])) ?? false
                        )
                        DispatchQueue.main.async { self?.remoteInput = pkt }
                    }
                }
            }
            if !isComplete {
                self?.receiveLoop(conn)
            }
        }
    }

    func stop() {
        connection?.cancel()
        connection = nil
        listener?.cancel()
        listener = nil
        isConnected = false
        statusText = "Offline"
    }
}
