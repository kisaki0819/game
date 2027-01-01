package com.example.data

import android.content.Context
import android.net.wifi.WifiManager
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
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
import java.util.concurrent.atomic.AtomicBoolean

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
class LanCoopManager(context: Context? = null) {
    private val appContext = context?.applicationContext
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

    private val _localIp = MutableStateFlow("查询中...")
    val localIp: StateFlow<String> = _localIp.asStateFlow()

    private val _sessionSeed = MutableStateFlow(1000L)
    val sessionSeed: StateFlow<Long> = _sessionSeed.asStateFlow()

    private val _sessionMode = MutableStateFlow("ENDLESS")

    @Volatile
    private var hostedRoomCode: String = "LAN"

    private var discoveryJob: Job? = null
    private var beaconJob: Job? = null
    private var serverJob: Job? = null
    private var clientJob: Job? = null

    private var discoverySocket: DatagramSocket? = null
    private var multicastLock: WifiManager.MulticastLock? = null
    private var serverSocket: ServerSocket? = null
    private var clientSocket: Socket? = null
    private val clientSockets = CopyOnWriteArrayList<Socket>()
    private val clientWriters = CopyOnWriteArrayList<PrintWriter>()
    @Volatile
    private var outboundClientWriter: PrintWriter? = null
    private val sendInFlight = AtomicBoolean(false)

    private fun acquireMulticastLock() {
        val ctx = appContext ?: return
        runCatching {
            if (multicastLock == null) {
                val wm = ctx.getSystemService(Context.WIFI_SERVICE) as? WifiManager
                multicastLock = wm?.createMulticastLock("spireblade_lan_udp")?.apply {
                    setReferenceCounted(false)
                }
            }
            if (multicastLock?.isHeld == false) multicastLock?.acquire()
        }
    }

    private fun releaseMulticastLock() {
        runCatching {
            if (multicastLock?.isHeld == true) multicastLock?.release()
        }
    }

    fun startDiscovery() {
        stopDiscovery()
        acquireMulticastLock()
        discoveryJob = scope.launch {
            _localIp.value = resolveLocalIpAddress()
            var socket: DatagramSocket? = null
            try {
                socket = DatagramSocket(null).apply {
                    reuseAddress = true
                    broadcast = true
                    soTimeout = 1200
                    bind(InetSocketAddress(UDP_PORT))
                }
                discoverySocket = socket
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
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "LAN discovery unavailable: ${e.message}")
            } finally {
                if (discoverySocket === socket) discoverySocket = null
                runCatching { socket?.close() }
                releaseMulticastLock()
            }
        }
    }

    fun stopDiscovery() {
        discoveryJob?.cancel()
        discoveryJob = null
        val ds = discoverySocket
        discoverySocket = null
        runCatching { ds?.close() }
        releaseMulticastLock()
    }

    fun startHost(hostName: String, roomCode: String, mode: String, seed: Long) {
        stopSession()
        _isLanHost.value = true
        _isLanActive.value = true
        _sessionSeed.value = seed
        _sessionMode.value = mode
        hostedRoomCode = roomCode
        _lanStatus.value = "正在开启局域网主机..."

        // UDP beacon broadcaster across all active broadcast addresses + global broadcast
        beaconJob = scope.launch {
            val ip = resolveLocalIpAddress()
            _localIp.value = ip
            if (_isLanActive.value && _isLanHost.value) {
                _lanStatus.value = "局域网主机已开启 ($ip:$TCP_PORT)"
            }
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
                val targets = resolveBroadcastTargets()
                while (isActive) {
                    for (addr in targets) {
                        try {
                            udp.send(DatagramPacket(payload, payload.size, addr, UDP_PORT))
                        } catch (_: Exception) {
                        }
                    }
                    delay(1000L)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "LAN beacon error: ${e.message}")
            } finally {
                runCatching { udp?.close() }
            }
        }

        // TCP accept loop with per-client error isolation
        serverJob = scope.launch {
            var ss: ServerSocket? = null
            try {
                ss = ServerSocket().apply {
                    reuseAddress = true
                    bind(InetSocketAddress(TCP_PORT))
                }
                serverSocket = ss
                while (isActive) {
                    val sock = ss.accept()
                    try {
                        val writer = PrintWriter(sock.getOutputStream(), true)
                        val reader = BufferedReader(InputStreamReader(sock.getInputStream()))
                        writer.println(encodeSessionInit(_sessionSeed.value, _sessionMode.value, hostedRoomCode))
                        clientSockets.add(sock)
                        clientWriters.add(writer)
                        _lanStatus.value = "局域网主机在线，已连入 ${clientWriters.size} 位队友"
                        launch {
                            handleIncomingStream(sock, reader, writer, isHostSide = true)
                        }
                    } catch (_: Exception) {
                        runCatching { sock.close() }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                if (isActive) {
                    _lanStatus.value = "局域网主机已停止"
                }
            } finally {
                beaconJob?.cancel()
                beaconJob = null
                if (serverSocket === ss) serverSocket = null
                runCatching { ss?.close() }
                if (_isLanHost.value) {
                    _isLanActive.value = false
                    _isLanHost.value = false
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
            val sock = Socket()
            clientSocket = sock
            try {
                sock.connect(InetSocketAddress(cleanIp, port), 4_000)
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
                            _remotePeers.update { it + (packet.peerId to packet) }
                        }
                    }
                }

                _sessionSeed.value = resolvedSeed
                _sessionMode.value = resolvedMode
                _isLanActive.value = true
                _lanStatus.value = "已加入局域网主机 $cleanIp"
                kotlinx.coroutines.withContext(Dispatchers.Main) { onConnected(resolvedSeed, resolvedMode) }
                handleIncomingStream(sock, reader, writer, isHostSide = false)
            } catch (e: CancellationException) {
                if (clientSocket === sock) clientSocket = null
                runCatching { sock.close() }
                throw e
            } catch (e: Exception) {
                if (clientSocket === sock) clientSocket = null
                runCatching { sock.close() }
                outboundClientWriter = null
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
        var lastPeerId: String? = null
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
                lastPeerId = packet.peerId
                _remotePeers.update { it + (packet.peerId to packet) }
                if (isHostSide) {
                    // Relay to other connected LAN peers and prune dead writers
                    for (other in clientWriters) {
                        if (other !== writer) {
                            other.println(line)
                            if (other.checkError()) {
                                clientWriters.remove(other)
                            }
                        }
                    }
                }
            }
        } catch (_: Exception) {
        } finally {
            if (isHostSide) {
                clientWriters.remove(writer)
                clientSockets.remove(sock)
                if (lastPeerId != null) {
                    val peerToDrop = lastPeerId
                    _remotePeers.update { it - peerToDrop }
                }
                if (_isLanActive.value) {
                    _lanStatus.value = "局域网主机在线，已连入 ${clientWriters.size} 位队友"
                }
            } else {
                if (clientSocket === sock) clientSocket = null
                outboundClientWriter = null
                _remotePeers.value = emptyMap()
                _isLanActive.value = false
                _lanStatus.value = "与房主断开连接"
            }
            runCatching { sock.close() }
        }
    }

    fun sendLocalState(packet: RemotePeerPacket) {
        if (!_isLanActive.value) return
        if (!sendInFlight.compareAndSet(false, true)) return
        scope.launch {
            try {
                val safePacket = packet.copy(
                    x = if (packet.x.isFinite()) packet.x else 0f,
                    y = if (packet.y.isFinite()) packet.y else 0f,
                    aimAngle = if (packet.aimAngle.isFinite()) packet.aimAngle else 0f
                )
                val line = encodePacket(safePacket)
                if (_isLanHost.value) {
                    for (writer in clientWriters) {
                        writer.println(line)
                        if (writer.checkError()) {
                            clientWriters.remove(writer)
                        }
                    }
                } else {
                    val w = outboundClientWriter
                    if (w != null) {
                        w.println(line)
                        if (w.checkError()) {
                            outboundClientWriter = null
                        }
                    }
                }
            } catch (_: Exception) {
            } finally {
                sendInFlight.set(false)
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

    private fun resolveBroadcastTargets(): List<InetAddress> {
        val out = LinkedHashSet<InetAddress>()
        runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return@runCatching
            for (iface in interfaces) {
                if (!iface.isUp || iface.isLoopback) continue
                for (ia in iface.interfaceAddresses) {
                    val b = ia.broadcast
                    if (b is Inet4Address) out.add(b)
                }
            }
        }
        runCatching { out.add(InetAddress.getByName("255.255.255.255")) }
        return out.toList()
    }

    private fun resolveLocalIpAddress(): String {
        return try {
            val interfaces = NetworkInterface.getNetworkInterfaces()?.toList() ?: return "127.0.0.1"
            val preferred = mutableListOf<String>()
            val fallback = mutableListOf<String>()
            for (iface in interfaces) {
                if (!iface.isUp || iface.isLoopback) continue
                val n = iface.name.lowercase()
                val isLanIface = n.startsWith("wlan") || n.startsWith("ap") || n.startsWith("eth") || n.startsWith("wifi")
                val isVpnOrCell = n.startsWith("rmnet") || n.startsWith("tun") || n.startsWith("ppp") || n.startsWith("ccmni")
                for (addr in iface.inetAddresses) {
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        val host = addr.hostAddress ?: continue
                        if (isLanIface && addr.isSiteLocalAddress) return host
                        if (!isVpnOrCell && addr.isSiteLocalAddress) preferred.add(host)
                        else fallback.add(host)
                    }
                }
            }
            preferred.firstOrNull() ?: fallback.firstOrNull() ?: "127.0.0.1"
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
