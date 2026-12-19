package com.slowdns.checker

import java.io.ByteArrayOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.Random

data class DnsResult(
    val responded: Boolean,
    val latencyMs: Long,
    val rcode: Int,
    val answers: List<String>,
    val truncated: Boolean,
    val size: Int,
    val error: String?
) {
    /** Support = resolver membalas, NOERROR, dan ada jawaban TXT. */
    val supported: Boolean get() = responded && rcode == 0 && answers.isNotEmpty()
}

/** Query DNS mentah lewat UDP port 53 (pengganti `dig` di script bash). */
object DnsChecker {
    const val TYPE_A = 1
    const val TYPE_TXT = 16
    const val TYPE_AAAA = 28

    fun rcodeName(rc: Int): String = when (rc) {
        0 -> "NOERROR"
        1 -> "FORMERR"
        2 -> "SERVFAIL"
        3 -> "NXDOMAIN"
        4 -> "NOTIMP"
        5 -> "REFUSED"
        else -> "RCODE$rc"
    }

    fun query(resolver: String, domain: String, type: Int, timeoutMs: Int = 3000): DnsResult {
        val id = Random().nextInt(0x10000)
        val packet = buildQuery(id, domain, type)
        val start = System.nanoTime()
        return try {
            var result: DnsResult? = null
            DatagramSocket().use { socket ->
                val addr = InetAddress.getByName(resolver)
                socket.send(DatagramPacket(packet, packet.size, addr, 53))
                val buf = ByteArray(4096)
                val deadline = start + timeoutMs * 1_000_000L
                while (result == null) {
                    val remaining = (deadline - System.nanoTime()) / 1_000_000L
                    if (remaining <= 0) throw SocketTimeoutException()
                    socket.soTimeout = remaining.toInt()
                    val resp = DatagramPacket(buf, buf.size)
                    socket.receive(resp)
                    val latency = (System.nanoTime() - start) / 1_000_000L
                    if (resp.length < 12) continue
                    val rid = ((buf[0].toInt() and 0xFF) shl 8) or (buf[1].toInt() and 0xFF)
                    if (rid != id) continue
                    result = parse(buf, resp.length, latency)
                }
            }
            result!!
        } catch (e: SocketTimeoutException) {
            DnsResult(false, (System.nanoTime() - start) / 1_000_000L, -1, emptyList(), false, 0, "Timeout (tidak ada balasan)")
        } catch (e: UnknownHostException) {
            DnsResult(false, 0, -1, emptyList(), false, 0, "Alamat resolver tidak valid")
        } catch (e: Exception) {
            DnsResult(false, 0, -1, emptyList(), false, 0, e.message ?: e.javaClass.simpleName)
        }
    }

    private fun buildQuery(id: Int, domain: String, type: Int): ByteArray {
        val out = ByteArrayOutputStream()
        fun w16(v: Int) {
            out.write((v shr 8) and 0xFF)
            out.write(v and 0xFF)
        }
        w16(id)
        w16(0x0100) // RD
        w16(1)      // QDCOUNT
        w16(0)
        w16(0)
        w16(1)      // ARCOUNT (EDNS0 OPT)
        for (label in domain.trim('.').split('.')) {
            val bytes = label.toByteArray(Charsets.UTF_8)
            out.write(bytes.size)
            out.write(bytes)
        }
        out.write(0)
        w16(type)
        w16(1) // IN
        // EDNS0 OPT: payload 4096, seperti yang dipakai dig & DNSTT
        out.write(0)
        w16(41)
        w16(4096)
        w16(0)
        w16(0)
        w16(0)
        return out.toByteArray()
    }

    private fun u16(b: ByteArray, p: Int) = ((b[p].toInt() and 0xFF) shl 8) or (b[p + 1].toInt() and 0xFF)

    private fun skipName(b: ByteArray, start: Int, len: Int): Int {
        var p = start
        while (p < len) {
            val l = b[p].toInt() and 0xFF
            if (l == 0) return p + 1
            if (l and 0xC0 == 0xC0) return p + 2
            p += l + 1
        }
        return p
    }

    private fun parse(b: ByteArray, len: Int, latency: Long): DnsResult {
        val flags = u16(b, 2)
        val rcode = flags and 0xF
        val tc = (flags and 0x200) != 0
        val qd = u16(b, 4)
        val an = u16(b, 6)
        val answers = mutableListOf<String>()
        try {
            var pos = 12
            repeat(qd) { pos = skipName(b, pos, len) + 4 }
            for (i in 0 until an) {
                pos = skipName(b, pos, len)
                val type = u16(b, pos)
                val rdlen = u16(b, pos + 8)
                val rd = pos + 10
                if (rd + rdlen > len) break
                when (type) {
                    TYPE_TXT -> {
                        val sb = StringBuilder()
                        var p = rd
                        while (p < rd + rdlen) {
                            val l = b[p].toInt() and 0xFF
                            p++
                            val n = minOf(l, rd + rdlen - p)
                            sb.append(String(b, p, n, Charsets.UTF_8))
                            p += l
                        }
                        answers.add("TXT: $sb")
                    }
                    TYPE_A -> if (rdlen == 4) {
                        answers.add("A: " + (0..3).joinToString(".") { (b[rd + it].toInt() and 0xFF).toString() })
                    }
                    TYPE_AAAA -> if (rdlen == 16) {
                        answers.add("AAAA: " + InetAddress.getByAddress(b.copyOfRange(rd, rd + 16)).hostAddress)
                    }
                    else -> answers.add("${QTypes.nameOf(type)} ($rdlen byte)")
                }
                pos = rd + rdlen
            }
        } catch (_: Exception) {
        }
        return DnsResult(true, latency, rcode, answers, tc, len, null)
    }
}
