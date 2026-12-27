package ir.gamedns

import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress

data class Server(val name: String, val ip: String, val ip2: String = "", val custom: Boolean = false)

/** Unfiltered public resolvers: name, primary, secondary. */
val SERVERS = listOf(
    Server("Cloudflare", "1.1.1.1", "1.0.0.1"),
    Server("Google", "8.8.8.8", "8.8.4.4"),
    Server("Quad9", "9.9.9.9", "149.112.112.112"),
    Server("OpenDNS", "208.67.222.222", "208.67.220.220"),
    Server("Control D", "76.76.2.0", "76.76.10.0"),
    Server("DNS.SB", "185.222.222.222", "45.11.45.11"),
    Server("Yandex", "77.88.8.8", "77.88.8.1"),
    Server("Level3", "4.2.2.1", "4.2.2.2"),
    Server("Comodo", "8.26.56.26", "8.20.247.20"),
    Server("Verisign", "64.6.64.6", "64.6.65.6")
)

/** Time in ms for one real DNS query (A record of google.com), or null on failure. */
fun ping(ip: String): Long? = try {
    val name = byteArrayOf(6) + "google".toByteArray() + byteArrayOf(3) + "com".toByteArray() + byteArrayOf(0)
    val query = byteArrayOf(0x12, 0x34, 1, 0, 0, 1, 0, 0, 0, 0, 0, 0) + name + byteArrayOf(0, 1, 0, 1)
    DatagramSocket().use { s ->
        s.soTimeout = 1500
        s.connect(InetAddress.getByName(ip), 53)
        val start = System.nanoTime()
        s.send(DatagramPacket(query, query.size))
        val reply = DatagramPacket(ByteArray(512), 512)
        s.receive(reply)
        val ok = reply.data[0] == query[0] && reply.data[1] == query[1] && (reply.data[3].toInt() and 0x0F) == 0
        if (ok) (System.nanoTime() - start) / 1_000_000 else null
    }
} catch (e: Exception) { null }

/** Average of the successful tries; a server that fails 2 of 3 is rejected. */
fun test(ip: String): Long? {
    val times = (1..3).mapNotNull { ping(ip) }
    return if (times.size >= 2) times.average().toLong() else null
}
