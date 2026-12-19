package com.slowdns.checker

/** Daftar QTYPE (nomor sesuai registry IANA DNS Parameters). */
object QTypes {
    val all: List<Pair<String, Int>> = listOf(
        "A" to 1, "SOA" to 6, "NS" to 2, "CNAME" to 5, "MR" to 9, "WKS" to 11,
        "MX" to 15, "MINFO" to 14, "RP" to 17, "NSAP" to 22, "KEY" to 25, "SIG" to 24,
        "TXT" to 16, "PX" to 26, "GPOS" to 27, "AAAA" to 28, "NXT" to 30, "EID" to 31,
        "ATMA" to 34, "LOC" to 29, "SRV" to 33, "MF" to 4, "NIMLOC" to 32, "MD" to 3,
        "RT" to 21, "PTR" to 12, "IPSECKEY" to 45, "DS" to 43, "NAPTR" to 35, "NULL" to 10,
        "RRSIG" to 46, "CERT" to 37, "MB" to 7, "DHCID" to 49, "X25" to 19, "DNSKEY" to 48,
        "NINFO" to 56, "NSEC3" to 50, "KX" to 36, "NSEC3PARAM" to 51, "AFSDB" to 18,
        "SMIMEA" to 53, "CDS" to 59, "CDNSKEY" to 60, "TALINK" to 58, "HIP" to 55,
        "SVCB" to 64, "ISDN" to 20, "SINK" to 40, "OPENPGPKEY" to 61, "NSEC" to 47,
        "HINFO" to 13, "APL" to 42, "A6" to 38, "HHIT" to 67, "DNAME" to 39, "TLSA" to 52,
        "BRID" to 68, "ZONEMD" to 63, "MG" to 8, "CSYNC" to 62, "NSAP-PTR" to 23,
        "HTTPS" to 65, "L64" to 106, "GID" to 102, "TSIG" to 250, "EUI64" to 109,
        "NID" to 104, "MAILB" to 253, "UNECE" to 69, "RKEY" to 57, "SPF" to 99,
        "L32" to 105, "DSYNC" to 66, "TKEY" to 249, "URI" to 256, "WALLET" to 262,
        "EUI48" to 108, "ANY" to 255, "SSHFP" to 44, "CAA" to 257, "AXFR" to 252,
        "IXFR" to 251, "UNSPEC" to 103, "MAILA" to 254, "AMTRELAY" to 260, "CLA" to 263,
        "TA" to 32768, "ISO" to 70, "RESINFO" to 261, "UINFO" to 100, "AVC" to 258,
        "DOA" to 259, "IPN" to 264, "UID" to 101, "LP" to 107, "DLV" to 32769
    )

    private val byCode: Map<Int, String> = all.associate { it.second to it.first }

    fun nameOf(code: Int): String = byCode[code] ?: "TYPE$code"

    /**
     * QTYPE dianggap SUPPORT kalau resolver membalas dengan benar:
     * NOERROR (ada data atau kosong) atau NXDOMAIN.
     * Timeout / REFUSED / NOTIMP / FORMERR / SERVFAIL = tidak support.
     */
    fun passed(r: DnsResult): Boolean = r.responded && (r.rcode == 0 || r.rcode == 3)
}
