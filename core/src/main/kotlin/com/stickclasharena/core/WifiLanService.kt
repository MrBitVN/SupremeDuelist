package com.stickclasharena.core

import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.PrintWriter
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

/**
 * Local WiFi LAN (Beta) room host/client over TCP sockets on the same WiFi network.
 * Unlocks at Player Level 9 (or available in Beta lobby).
 */
class WifiLanService {
    companion object {
        const val PORT = 24680
        const val UNLOCK_LEVEL = 9
    }

    private var serverSocket: ServerSocket? = null
    private var clientSocket: Socket? = null
    private var writer: PrintWriter? = null
    private val running = AtomicBoolean(false)

    @Volatile
    var statusText: String = "Offline"
        private set

    @Volatile
    var remoteInput: FighterInputState = FighterInputState()
        private set

    fun hostRoom(onConnected: () -> Unit = {}) {
        stop()
        running.set(true)
        statusText = "Hosting on port $PORT..."
        thread(isDaemon = true) {
            try {
                val ss = ServerSocket(PORT)
                serverSocket = ss
                val localIp = InetAddress.getLocalHost().hostAddress
                statusText = "Room: $localIp:$PORT (Waiting...)"
                val sock = ss.accept()
                clientSocket = sock
                writer = PrintWriter(sock.getOutputStream(), true)
                statusText = "Connected (Host)"
                onConnected()
                readLoop(sock)
            } catch (e: Exception) {
                if (running.get()) statusText = "LAN Host Error: ${e.message}"
            }
        }
    }

    fun joinRoom(hostIp: String, onConnected: () -> Unit = {}) {
        stop()
        running.set(true)
        statusText = "Joining $hostIp:$PORT..."
        thread(isDaemon = true) {
            try {
                val sock = Socket(hostIp, PORT)
                clientSocket = sock
                writer = PrintWriter(sock.getOutputStream(), true)
                statusText = "Connected (Client)"
                onConnected()
                readLoop(sock)
            } catch (e: Exception) {
                if (running.get()) statusText = "LAN Join Error: ${e.message}"
            }
        }
    }

    fun sendInput(input: FighterInputState) {
        val w = writer ?: return
        val line = "${input.moveX},${input.jumpPressed},${input.jumpHeld},${input.dashPressed},${input.attackPressed},${input.attackHeld}"
        w.println(line)
    }

    private fun readLoop(sock: Socket) {
        val reader = BufferedReader(InputStreamReader(sock.getInputStream()))
        while (running.get()) {
            val line = reader.readLine() ?: break
            val parts = line.split(",")
            if (parts.size >= 6) {
                remoteInput = FighterInputState(
                    moveX = parts[0].toFloatOrNull() ?: 0f,
                    jumpPressed = parts[1].toBoolean(),
                    jumpHeld = parts[2].toBoolean(),
                    dashPressed = parts[3].toBoolean(),
                    attackPressed = parts[4].toBoolean(),
                    attackHeld = parts[5].toBoolean()
                )
            }
        }
        statusText = "Disconnected"
    }

    fun stop() {
        running.set(false)
        runCatching { writer?.close() }
        runCatching { clientSocket?.close() }
        runCatching { serverSocket?.close() }
        writer = null
        clientSocket = null
        serverSocket = null
        statusText = "Offline"
    }
}
