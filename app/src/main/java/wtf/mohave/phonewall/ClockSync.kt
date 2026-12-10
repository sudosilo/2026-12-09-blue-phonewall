package wtf.mohave.phonewall

import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress

object ClockSync {
    @Volatile var offsetMs: Long = 0L
    @Volatile private var lastSync = 0L
    private val servers = arrayOf("time.cloudflare.com", "pool.ntp.org")

    fun now(): Long = System.currentTimeMillis() + offsetMs

    fun maybeSync() {
        val t = System.currentTimeMillis()
        if (t - lastSync < 600_000L && lastSync != 0L) return
        for (s in servers) {
            val o = query(s) ?: continue
            offsetMs = o
            lastSync = t
            return
        }
    }

    private fun query(host: String): Long? = try {
        DatagramSocket().use { sock ->
            sock.soTimeout = 2000
            val buf = ByteArray(48)
            buf[0] = 0x1B
            val addr = InetAddress.getByName(host)
            val t0 = System.currentTimeMillis()
            sock.send(DatagramPacket(buf, buf.size, addr, 123))
            val resp = DatagramPacket(ByteArray(48), 48)
            sock.receive(resp)
            val t3 = System.currentTimeMillis()
            val d = resp.data
            fun ts(off: Int): Long {
                var sec = 0L; var frac = 0L
                for (i in 0..3) sec = (sec shl 8) or (d[off + i].toLong() and 0xFF)
                for (i in 4..7) frac = (frac shl 8) or (d[off + i].toLong() and 0xFF)
                return (sec - 2208988800L) * 1000L + (frac * 1000L shr 32)
            }
            val t1 = ts(32)
            val t2 = ts(40)
            ((t1 - t0) + (t2 - t3)) / 2
        }
    } catch (e: Exception) { null }
}
