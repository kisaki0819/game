package com.example.data

import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.PrintWriter
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import java.util.concurrent.CopyOnWriteArrayList

data class LanSessionInit(
    val seed: Long,
    val mode: String,
    val roomCode: String
)

data class LanRoomBeacon(
    val hostIp: String,
    val port: Int,
    val hostName: String,
    val roomCode: String,
    val mode: String,
    val seed: Long,
    val lastSeenMs: Long
)

data class RemotePeerPacket(
    val peerId: String,
    val playerName: String,
    val heroId: String,
    val skinId: String,
    val x: Float,
    val y: Float,
    val aimAngle: Float,
    val hp: Int,
    val maxHp: Int,
    val weaponName: String,
    val firing: Boolean,
    val skillActive: Boolean,
    val kills: Int,
    val alive: Boolean
)

/**
 * Real LAN Co-op manager using UDP broadcast discovery (port 45888) and TCP socket sync (port 45889).
 */
class LanCoopManager {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _discoveredRooms = MutableStateFlow<List<LanRoomBeacon>>(emptyList())
    val discoveredRooms: StateFlow<List<LanRoomBeacon>> = _discoveredRooms.asStateFlow()

    private val _remotePeers = MutableStateFlow<Map<String, RemotePeerPacket>>(emptyMap())
    val remotePeers: StateFlow<Map<String, RemotePeerPacket>> = _remotePeers.asStateFlow()

    private val _lanStatus = MutableStateFlow("未连接局域网")
    val lanStatus: StateFlow<String> = _lanStatus.asStateFlow()

    private val _isLanActive = MutableStateFlow(false)
    val isLanActive: StateFlow<Boolean> = _isLanActive.asStateFlow()

    private val _isLanHost = MutableStateFlow(false)
    val isLanHost: StateFlow<Boolean> = _isLanHost.asStateFlow()

    private val _localIp = MutableStateFlow(resolveLocalIpAddress())
    val localIp: StateFlow<String> = _localIp.asStateFlow()

    private val _sessionSeed = MutableStateFlow(1000L)
    val sessionSeed: StateFlow<Long> = _sessionSeed.asStateFlow()

    private val _sessionMode = MutableStateFlow("ENDLESS")
    val sessionMode: StateFlow<String> = _sessionMode.asStateFlow()

    @Volatile
    private var hostedRoomCode: String = "LAN"

    private var discoveryJob: Job? = null
    private var beaconJob: Job? = null
    private var serverJob: Job? = null
    private var clientJob: Job? = null

    private var serverSocket: ServerSocket? = null
    private var clientSocket: Socket? = null
    private val clientSockets = CopyOnWriteArrayList<Socket>()
    private val clientWriters = CopyOnWriteArrayList<PrintWriter>()
    @Volatile
    private var outboundClientWriter: PrintWriter? = null

    fun startDiscovery() {
        discoveryJob?.cancel()
        _localIp.value = resolveLocalIpAddress()
        discoveryJob = scope.launch {
            var socket: DatagramSocket? = null
            try {
                socket = DatagramSocket(UDP_PORT).apply {
                    broadcast = true
                    soTimeout = 1200
                }
                val buffer = ByteArray(1024)
                val map = LinkedHashMap<String, LanRoomBeacon>()
                while (isActive) {
                    try {
                        val packet = DatagramPacket(buffer, buffer.size)
                        socket.receive(packet)
                        val text = String(packet.data, 0, packet.length)
                        val json = JSONObject(text)
                        if (json.optString("app") == "SPIREBLADE_LAN") {
                            val ip = packet.address.hostAddress ?: continue
                            if (ip == _localIp.value && _isLanHost.value) continue
                            val beacon = LanRoomBeacon(
                                hostIp = ip,
                                port = json.optInt("port", TCP_PORT),
                                hostName = json.optString("hostName", "局域网房主"),
                                roomCode = json.optString("roomCode", "LAN"),
                                mode = json.optString("mode", "ENDLESS"),
                                seed = json.optLong("seed", 1000L),
                                lastSeenMs = System.currentTimeMillis()
                            )
                            map[ip] = beacon
                        }
                    } catch (_: Exception) {
                        // Socket receive timeout is expected for periodic pruning
                    }
                    val now = System.currentTimeMillis()
                    map.entries.removeIf { now - it.value.lastSeenMs > 5000L }
                    _discoveredRooms.value = map.values.toList()
                }
            } catch (e: Exception) {
                Log.w(TAG, "LAN discovery unavailable: ${e.message}")
            } finally {
                socket?.close()
            }
        }
    }

    fun stopDiscovery() {
        discoveryJob?.cancel()
        discoveryJob = null
    }

    fun startHost(hostName: String, roomCode: String, mode: String, seed: Long) {
        stopSession()
        _isLanHost.value = true
        _isLanActive.value = true
        _sessionSeed.value = seed
        _sessionMode.value = mode
        hostedRoomCode = roomCode
        _localIp.value = resolveLocalIpAddress()
        _lanStatus.value = "局域网主机已开启 (${_localIp.value}:$TCP_PORT)"

        // UDP beacon broadcaster
        beaconJob = scope.launch {
            var udp: DatagramSocket? = null
            try {
                udp = DatagramSocket().apply { broadcast = true }
                val payload = JSONObject().apply {
                    put("app", "SPIREBLADE_LAN")
                    put("port", TCP_PORT)
                    put("hostName", hostName)
                    put("roomCode", roomCode)
                    put("mode", mode)
                    put("seed", seed)
                }.toString().toByteArray()
                val broadcastAddr = InetAddress.getByName("255.255.255.255")
                while (isActive) {
                    try {
                        udp.send(DatagramPacket(payload, payload.size, broadcastAddr, UDP_PORT))
                    } catch (_: Exception) {
                    }
                    delay(1000L)
                }
            } catch (e: Exception) {
                Log.w(TAG, "LAN beacon error: ${e.message}")
            } finally {
                udp?.close()
            }
        }

        // TCP accept loop
        serverJob = scope.launch {
            try {
                val ss = ServerSocket(TCP_PORT)
                serverSocket = ss
                while (isActive) {
                    val sock = ss.accept()
                    val writer = PrintWriter(sock.getOutputStream(), true)
                    val reader = BufferedReader(InputStreamReader(sock.getInputStream()))
                    writer.println(encodeSessionInit(_sessionSeed.value, _sessionMode.value, hostedRoomCode))
                    clientSockets.add(sock)
                    clientWriters.add(writer)
                    _lanStatus.value = "局域网主机在线，已连入 ${clientWriters.size} 位队友"
                    launch {
                        handleIncomingStream(sock, reader, writer, isHostSide = true)
                    }
                }
            } catch (e: Exception) {
                if (isActive) {
                    _lanStatus.value = "局域网主机已停止"
                }
            }
        }
    }

    fun joinHost(
        hostIp: String,
        port: Int = TCP_PORT,
        initialSeed: Long? = null,
        initialMode: String? = null,
        onConnected: (seed: Long, mode: String) -> Unit = { _, _ -> },
        onError: (String) -> Unit = {}
    ) {
        val cleanIp = hostIp.trim()
        if (cleanIp.isEmpty()) {
            onError("请输入有效的主机 IP 地址")
            return
        }
        stopSession()
        _isLanHost.value = false
        _lanStatus.value = "正在连接 $cleanIp:$port ..."
        clientJob = scope.launch {
            try {
                val sock = Socket().apply {
                    connect(InetSocketAddress(cleanIp, port), 4_000)
                }
                clientSocket = sock
                val writer = PrintWriter(sock.getOutputStream(), true)
                val reader = BufferedReader(InputStreamReader(sock.getInputStream()))
                outboundClientWriter = writer

                var resolvedSeed = initialSeed?.takeIf { it > 0L } ?: 1000L
                var resolvedMode = initialMode?.takeIf { it.isNotBlank() } ?: "ENDLESS"
                sock.soTimeout = 800
                val firstLine = try {
                    reader.readLine()
                } catch (_: SocketTimeoutException) {
                    null
                } finally {
                    runCatching { sock.soTimeout = 0 }
                }
                if (firstLine != null) {
                    val init = parseSessionInit(firstLine)
                    if (init != null) {
                        resolvedSeed = init.seed
                        resolvedMode = init.mode
                    } else {
                        parsePacket(firstLine)?.let { packet ->
                            _remotePeers.value = _remotePeers.value + (packet.peerId to packet)
                        }
                    }
                }

                _sessionSeed.value = resolvedSeed
                _sessionMode.value = resolvedMode
                _isLanActive.value = true
                _lanStatus.value = "已加入局域网主机 $cleanIp"
                kotlinx.coroutines.withContext(Dispatchers.Main) { onConnected(resolvedSeed, resolvedMode) }
                handleIncomingStream(sock, reader, writer, isHostSide = false)
            } catch (e: Exception) {
                _isLanActive.value = false
                _lanStatus.value = "局域网连接失败"
                val msg = e.localizedMessage ?: "无法连接到局域网主机"
                kotlinx.coroutines.withContext(Dispatchers.Main) { onError(msg) }
            }
        }
    }

    private fun handleIncomingStream(
        sock: Socket,
        reader: BufferedReader,
        writer: PrintWriter,
        isHostSide: Boolean
    ) {
        try {
            while (true) {
                val line = reader.readLine() ?: break
                val init = parseSessionInit(line)
                if (init != null) {
                    _sessionSeed.value = init.seed
                    _sessionMode.value = init.mode
                    continue
                }
                val packet = parsePacket(line) ?: continue
                _remotePeers.value = _remotePeers.value + (packet.peerId to packet)
                if (isHostSide) {
                    // Relay to other connected LAN peers
                    for (other in clientWriters) {
                        if (other !== writer) {
                            other.println(line)
                        }
                    }
                }
            }
        } catch (_: Exception) {
        } finally {
            clientWriters.remove(writer)
            clientSockets.remove(sock)
            try {
                sock.close()
            } catch (_: Exception) {
            }
            if (isHostSide && _isLanActive.value) {
                _lanStatus.value = "局域网主机在线，已连入 ${clientWriters.size} 位队友"
            }
        }
    }

    fun sendLocalState(packet: RemotePeerPacket) {
        if (!_isLanActive.value) return
        val line = encodePacket(packet)
        scope.launch {
            try {
                if (_isLanHost.value) {
                    for (writer in clientWriters) {
                        writer.println(line)
                    }
                } else {
                    outboundClientWriter?.println(line)
                }
            } catch (_: Exception) {
            }
        }
    }

    fun stopSession() {
        beaconJob?.cancel()
        serverJob?.cancel()
        clientJob?.cancel()
        beaconJob = null
        serverJob = null
        clientJob = null
        outboundClientWriter = null
        clientWriters.clear()
        for (sock in clientSockets) {
            try {
                sock.close()
            } catch (_: Exception) {
            }
        }
        clientSockets.clear()
        try {
            serverSocket?.close()
        } catch (_: Exception) {
        }
        try {
            clientSocket?.close()
        } catch (_: Exception) {
        }
        serverSocket = null
        clientSocket = null
        _remotePeers.value = emptyMap()
        _isLanActive.value = false
        _isLanHost.value = false
        _sessionSeed.value = 1000L
        _sessionMode.value = "ENDLESS"
        hostedRoomCode = "LAN"
        _lanStatus.value = "未连接局域网"
    }

    fun shutdown() {
        stopDiscovery()
        stopSession()
        scope.cancel()
    }

    private fun encodePacket(p: RemotePeerPacket): String = JSONObject().apply {
        put("peerId", p.peerId)
        put("playerName", p.playerName)
        put("heroId", p.heroId)
        put("skinId", p.skinId)
        put("x", p.x.toDouble())
        put("y", p.y.toDouble())
        put("aimAngle", p.aimAngle.toDouble())
        put("hp", p.hp)
        put("maxHp", p.maxHp)
        put("weaponName", p.weaponName)
        put("firing", p.firing)
        put("skillActive", p.skillActive)
        put("kills", p.kills)
        put("alive", p.alive)
    }.toString()

    private fun parsePacket(line: String): RemotePeerPacket? = try {
        val j = JSONObject(line)
        RemotePeerPacket(
            peerId = j.getString("peerId"),
            playerName = j.optString("playerName", "队友"),
            heroId = j.optString("heroId", "iceya"),
            skinId = j.optString("skinId", "iceya_default"),
            x = j.optDouble("x", 0.0).toFloat(),
            y = j.optDouble("y", 0.0).toFloat(),
            aimAngle = j.optDouble("aimAngle", 0.0).toFloat(),
            hp = j.optInt("hp", 100),
            maxHp = j.optInt("maxHp", 100),
            weaponName = j.optString("weaponName", "苍蓝脉冲刃"),
            firing = j.optBoolean("firing", false),
            skillActive = j.optBoolean("skillActive", false),
            kills = j.optInt("kills", 0),
            alive = j.optBoolean("alive", true)
        )
    } catch (_: Exception) {
        null
    }

    private fun resolveLocalIpAddress(): String {
        return try {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return "127.0.0.1"
            for (iface in interfaces) {
                if (!iface.isUp || iface.isLoopback) continue
                for (addr in iface.inetAddresses) {
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        return addr.hostAddress ?: "127.0.0.1"
                    }
                }
            }
            "127.0.0.1"
        } catch (_: Exception) {
            "127.0.0.1"
        }
    }

    companion object {
        private const val TAG = "LanCoop"
        const val UDP_PORT = 45888
        const val TCP_PORT = 45889

        fun encodeSessionInit(seed: Long, mode: String, roomCode: String): String = JSONObject().apply {
            put("type", "SESSION_INIT")
            put("seed", seed)
            put("mode", mode)
            put("roomCode", roomCode)
        }.toString()

        fun parseSessionInit(line: String): LanSessionInit? = try {
            val j = JSONObject(line)
            if (j.optString("type") != "SESSION_INIT") null
            else {
                val seed = j.optLong("seed", -1L)
                if (seed <= 0L) null else LanSessionInit(
                    seed = seed,
                    mode = j.optString("mode", "ENDLESS"),
                    roomCode = j.optString("roomCode", "LAN")
                )
            }
        } catch (_: Exception) {
            null
        }
    }
}
