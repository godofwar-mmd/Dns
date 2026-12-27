package ir.gamedns

import android.content.Intent
import android.net.VpnService
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.system.Os
import android.system.OsConstants
import android.system.StructPollfd
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.*
import java.util.concurrent.Executors
import kotlin.concurrent.thread

/** Only DNS packets enter the tunnel. Each query is raced across all upstreams; first good answer wins. */
class DnsVpnService : VpnService() {
    private var tun: ParcelFileDescriptor? = null
    @Volatile private var running = false
    private val pool = Executors.newFixedThreadPool(16)

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val ips = intent?.getStringArrayExtra("ips")
        if (ips == null) { close(); stopSelf(); return START_NOT_STICKY }
        upstreams = ips.toList()           // live switch: no reconnect needed
        name = intent?.getStringExtra("name") ?: ""
        if (tun == null) {
            val t = try {
                Builder().setSession("Kora DNS").addAddress("10.111.222.1", 32)
                    .addDnsServer("10.111.222.2").addRoute("10.111.222.2", 32)
                    .allowFamily(OsConstants.AF_INET6).establish()
            } catch (e: Exception) { null }
            if (t != null) { tun = t; running = true; deadline = SystemClock.elapsedRealtime() + SESSION_MS; connected = true; loop(t) }
        }
        return START_NOT_STICKY
    }

    private fun loop(t: ParcelFileDescriptor) = thread {
        val input = FileInputStream(t.fileDescriptor)
        val output = FileOutputStream(t.fileDescriptor)
        val buf = ByteArray(32767)
        val poll = arrayOf(StructPollfd().apply { fd = t.fileDescriptor; events = OsConstants.POLLIN.toShort() })
        try {
            while (running && tun === t) {
                if (SystemClock.elapsedRealtime() >= deadline) { close(); stopSelf(); break }
                if (Os.poll(poll, 300) <= 0) continue
                val n = input.read(buf)
                if (n < 28 || (buf[0].toInt() shr 4) != 4 || buf[9].toInt() != 17) continue
                val h = (buf[0].toInt() and 15) * 4
                if (n < h + 20 || u16(buf, h + 2) != 53) continue
                val packet = buf.copyOf(n)
                pool.execute { resolve(packet, h, output) }
            }
        } catch (e: Exception) { }
    }

    private class Entry(val data: ByteArray, val expires: Long)
    private val cache = java.util.concurrent.ConcurrentHashMap<String, Entry>()

    private fun resolve(p: ByteArray, h: Int, out: FileOutputStream) {
        val query = p.copyOfRange(h + 8, p.size)
        if (query.size < 12) return
        var servers = upstreams
        // the profile is part of the key, so switching never serves another profile's answer
        val key = servers.joinToString() + String(query, 2, query.size - 2, Charsets.ISO_8859_1)
        val old = cache[key]
        if (old != null && SystemClock.elapsedRealtime() < old.expires) {
            send(p, h, old.data, query, out); synchronized(times) { cached++ }; return
        }
        val backup = if (locked || servers.any { it.startsWith("94.140.") || it == "1.1.1.3" || it == "1.0.0.3" }) emptyList() else listOf("1.1.1.1", "8.8.8.8")
        val start = System.nanoTime()
        try {
            DatagramSocket().use { s ->
                protect(s)
                s.soTimeout = 500
                fun ask() = servers.forEach { try { s.send(DatagramPacket(query, query.size, InetAddress.getByName(it), 53)) } catch (e: Exception) { } }
                ask()
                val r = DatagramPacket(ByteArray(4096), 4096)
                var waits = 0
                var errors = 0
                while (waits < 5 && errors < 4) {
                    r.length = 4096
                    try { s.receive(r) } catch (e: SocketTimeoutException) {
                        waits++
                        // 1.5 s of silence: move to the backup servers. Otherwise resend the lost packet.
                        if (waits == 3 && backup.isNotEmpty()) servers = backup
                        ask()
                        continue
                    }
                    val from = r.address.hostAddress ?: continue
                    if (from !in servers || r.length < 12 || r.data[0] != query[0] || r.data[1] != query[1]) continue
                    val code = r.data[3].toInt() and 15
                    if (code != 0 && code != 3 && servers.size > 1 && errors++ == 0) continue
                    val data = r.data.copyOf(r.length)
                    send(p, h, data, query, out)
                    val ttl = ttl(data)
                    if (code == 0 && ttl > 0 && from in upstreams) {
                        if (cache.size > 500) cache.clear()
                        cache[key] = Entry(data, SystemClock.elapsedRealtime() + ttl * 1000L)
                    }
                    record(from, (System.nanoTime() - start) / 1_000_000)
                    return
                }
            }
        } catch (e: Exception) { }
        // nothing answered: an answer expired less than an hour ago is better than an error
        if (old != null && SystemClock.elapsedRealtime() - old.expires < 3_600_000) send(p, h, old.data, query, out)
        else synchronized(times) { failed++ }
    }

    private fun send(p: ByteArray, h: Int, data: ByteArray, query: ByteArray, out: FileOutputStream) {
        val d = data.copyOf(); d[0] = query[0]; d[1] = query[1]
        try { synchronized(out) { if (running) out.write(packet(p, h, d)) } } catch (e: Exception) { }
    }

    /** Smallest TTL among the answers, capped at 10 minutes; 0 means do not cache. */
    private fun ttl(d: ByteArray): Int = try {
        fun skip(from: Int): Int {
            var i = from
            while (true) {
                val n = d[i].toInt() and 255
                if (n == 0) return i + 1
                if (n >= 192) return i + 2
                i += n + 1
            }
        }
        var i = 12
        repeat(u16(d, 4)) { i = skip(i) + 4 }
        var min = 600
        val answers = u16(d, 6)
        repeat(answers) {
            i = skip(i)
            val t = (u16(d, i + 4) shl 16) or u16(d, i + 6)
            min = minOf(min, maxOf(t, 0))
            i += 10 + u16(d, i + 8)
        }
        if (answers == 0 || (d[2].toInt() and 2) != 0) 0 else min
    } catch (e: Exception) { 0 }

    private fun u16(b: ByteArray, i: Int) = ((b[i].toInt() and 255) shl 8) or (b[i + 1].toInt() and 255)
    private fun put(b: ByteArray, i: Int, v: Int) { b[i] = (v shr 8).toByte(); b[i + 1] = v.toByte() }

    /** Builds the IPv4 + UDP reply with source and destination swapped. */
    private fun packet(q: ByteArray, h: Int, data: ByteArray): ByteArray {
        val r = ByteArray(28 + data.size)
        r[0] = 0x45; r[8] = 64; r[9] = 17
        put(r, 2, r.size)
        q.copyInto(r, 12, 16, 20); q.copyInto(r, 16, 12, 16)
        var sum = (0 until 20 step 2).sumOf { u16(r, it) }
        while (sum > 0xFFFF) sum = (sum and 0xFFFF) + (sum shr 16)
        put(r, 10, sum.inv() and 0xFFFF)
        put(r, 20, 53); put(r, 22, u16(q, h)); put(r, 24, 8 + data.size)
        data.copyInto(r, 28)
        return r
    }

    private fun close() { running = false; connected = false; tun?.close(); tun = null }
    override fun onRevoke() { close(); stopSelf() }
    override fun onDestroy() { close(); pool.shutdown() }

    companion object {
        const val SESSION_MS = 90 * 60 * 1000L
        @Volatile var deadline = 0L
        @Volatile var connected = false
        @Volatile var locked = false
        @Volatile var name = ""
        @Volatile var upstreams = listOf<String>()
        val times = ArrayList<Long>()
        val wins = HashMap<String, Int>()
        var total = 0
        var failed = 0
        var cached = 0
        fun record(ip: String, ms: Long) = synchronized(times) {
            total++; wins[ip] = (wins[ip] ?: 0) + 1
            times.add(ms); if (times.size > 40) times.removeAt(0)
        }
    }
}
