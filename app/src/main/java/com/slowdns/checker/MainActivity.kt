package com.slowdns.checker

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.os.Bundle
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

class MainActivity : Activity() {

    private lateinit var etResolver: EditText
    private lateinit var etDomain: EditText
    private lateinit var etBulk: EditText
    private lateinit var tvOutput: TextView
    private lateinit var tvStatus: TextView
    private lateinit var scroll: ScrollView
    private lateinit var panelSingle: LinearLayout
    private lateinit var panelBulk: LinearLayout
    private lateinit var btnTabSingle: Button
    private lateinit var btnTabBulk: Button
    private lateinit var btnTest: Button
    private lateinit var btnDetect: Button
    private lateinit var btnTestProvider: Button
    private lateinit var btnPaste: Button
    private lateinit var btnBulkStart: Button
    private lateinit var btnBulkStop: Button
    private lateinit var btnCopySupported: Button
    private lateinit var btnCopy: Button
    private lateinit var btnClear: Button
    private lateinit var btnTabQ: Button
    private lateinit var panelQ: LinearLayout
    private lateinit var etQResolver: EditText
    private lateinit var btnQStart: Button
    private lateinit var btnQStop: Button
    private lateinit var btnCopyQ: Button

    // Warna teks log
    private val green = Color.parseColor("#66BB6A")
    private val red = Color.parseColor("#EF5350")
    private val cyan = Color.parseColor("#4DD0E1")
    private val white = Color.WHITE

    // Warna bar status
    private val statusGreen = Color.parseColor("#2E7D32")
    private val statusRed = Color.parseColor("#C62828")
    private val statusNeutral = Color.parseColor("#546E7A")

    private val line = "========================================="

    @Volatile private var providerDns: List<String> = emptyList()
    @Volatile private var bulkStop = false
    @Volatile private var lastSupported: List<String> = emptyList()
    @Volatile private var lastQSupported: List<String> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        etResolver = findViewById(R.id.etResolver)
        etDomain = findViewById(R.id.etDomain)
        etBulk = findViewById(R.id.etBulk)
        tvOutput = findViewById(R.id.tvOutput)
        tvStatus = findViewById(R.id.tvStatus)
        scroll = findViewById(R.id.scroll)
        panelSingle = findViewById(R.id.panelSingle)
        panelBulk = findViewById(R.id.panelBulk)
        btnTabSingle = findViewById(R.id.btnTabSingle)
        btnTabBulk = findViewById(R.id.btnTabBulk)
        btnTest = findViewById(R.id.btnTest)
        btnDetect = findViewById(R.id.btnDetect)
        btnTestProvider = findViewById(R.id.btnTestProvider)
        btnPaste = findViewById(R.id.btnPaste)
        btnBulkStart = findViewById(R.id.btnBulkStart)
        btnBulkStop = findViewById(R.id.btnBulkStop)
        btnCopySupported = findViewById(R.id.btnCopySupported)
        btnCopy = findViewById(R.id.btnCopy)
        btnClear = findViewById(R.id.btnClear)
        btnTabQ = findViewById(R.id.btnTabQ)
        panelQ = findViewById(R.id.panelQ)
        etQResolver = findViewById(R.id.etQResolver)
        btnQStart = findViewById(R.id.btnQStart)
        btnQStop = findViewById(R.id.btnQStop)
        btnCopyQ = findViewById(R.id.btnCopyQ)

        printHeader()
        showTab(0)

        btnTabSingle.setOnClickListener { showTab(0) }
        btnTabBulk.setOnClickListener { showTab(1) }
        btnTabQ.setOnClickListener { showTab(2) }
        btnTest.setOnClickListener { onTestResolver() }
        btnDetect.setOnClickListener { runAsync { detectProvider() } }
        btnTestProvider.setOnClickListener { onTestProvider() }
        btnPaste.setOnClickListener { onPaste() }
        btnBulkStart.setOnClickListener { onBulkStart() }
        btnBulkStop.setOnClickListener {
            bulkStop = true
            toast("Menghentikan...")
        }
        btnCopySupported.setOnClickListener {
            val list = lastSupported
            if (list.isEmpty()) toast("Belum ada resolver yang SUPPORT")
            else copyText("resolver-support", list.joinToString("\n"), "${list.size} resolver SUPPORT disalin")
        }
        btnCopy.setOnClickListener {
            val t = tvOutput.text.toString()
            if (t.isBlank()) toast("Belum ada hasil") else copyText("hasil-cek-dns", t, "Hasil disalin")
        }
        btnClear.setOnClickListener {
            tvOutput.text = ""
            printHeader()
            setStatus("SIAP", statusNeutral)
        }

        btnQStart.setOnClickListener { onQTypeStart() }
        btnQStop.setOnClickListener {
            bulkStop = true
            toast("Menghentikan...")
        }
        btnCopyQ.setOnClickListener {
            val list = lastQSupported
            if (list.isEmpty()) toast("Belum ada QType yang SUPPORT")
            else copyText("qtype-support", list.joinToString(" • "), "${list.size} QType SUPPORT disalin")
        }

        runAsync { detectProvider() }
    }

    // ---------- UI helpers ----------

    private fun printHeader() {
        log(line, cyan)
        log("       SLOW DNS TUNNEL CHECKER V2", cyan)
        log(line, cyan)
    }

    private fun log(text: String, color: Int = white) {
        runOnUiThread {
            val sp = SpannableString(text + "\n")
            sp.setSpan(ForegroundColorSpan(color), 0, sp.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            tvOutput.append(sp)
            scroll.post { scroll.fullScroll(View.FOCUS_DOWN) }
        }
    }

    private fun setStatus(text: String, bg: Int) {
        runOnUiThread {
            tvStatus.text = text
            tvStatus.setBackgroundColor(bg)
        }
    }

    private fun toast(msg: String) {
        runOnUiThread { Toast.makeText(this, msg, Toast.LENGTH_SHORT).show() }
    }

    private fun showTab(tab: Int) {
        panelSingle.visibility = if (tab == 0) View.VISIBLE else View.GONE
        panelBulk.visibility = if (tab == 1) View.VISIBLE else View.GONE
        panelQ.visibility = if (tab == 2) View.VISIBLE else View.GONE
        btnTabSingle.alpha = if (tab == 0) 1f else 0.5f
        btnTabBulk.alpha = if (tab == 1) 1f else 0.5f
        btnTabQ.alpha = if (tab == 2) 1f else 0.5f
    }

    private fun setBusy(busy: Boolean, bulk: Boolean = false) {
        runOnUiThread {
            btnTest.isEnabled = !busy
            btnDetect.isEnabled = !busy
            btnTestProvider.isEnabled = !busy
            btnBulkStart.isEnabled = !busy
            btnPaste.isEnabled = !busy
            btnBulkStop.isEnabled = busy && bulk
            btnQStart.isEnabled = !busy
            btnQStop.isEnabled = busy && bulk
        }
    }

    private fun runAsync(bulk: Boolean = false, block: () -> Unit) {
        setBusy(true, bulk)
        Thread {
            try {
                block()
            } finally {
                setBusy(false)
            }
        }.start()
    }

    private fun copyText(label: String, text: String, msg: String) {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
        toast(msg)
    }

    private fun onPaste() {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val t = cm.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(this)?.toString()
        if (t.isNullOrBlank()) {
            toast("Clipboard kosong")
        } else {
            val cur = etBulk.text.toString()
            etBulk.setText(if (cur.isBlank()) t else cur.trimEnd() + "\n" + t)
        }
    }

    private fun domainInput(): String = etDomain.text.toString().trim().ifEmpty { "google.com" }

    // ---------- Aksi tombol ----------

    private fun onTestResolver() {
        val resolver = cleanHost(etResolver.text.toString())
        if (resolver.isEmpty()) {
            toast("Isi IP resolver dulu")
            return
        }
        val domain = domainInput()
        runAsync {
            showNetworkInfo()
            runTest(resolver, domain)
        }
    }

    private fun onTestProvider() {
        val domain = domainInput()
        runAsync {
            val info = showNetworkInfo()
            val list = info?.dnsServers.orEmpty()
            if (list.isEmpty()) {
                log("\n[!] DNS provider tidak terdeteksi (cek koneksi).", red)
                setStatus("DNS PROVIDER TIDAK TERDETEKSI", statusRed)
                return@runAsync
            }
            log("\n[*] Menguji ${list.size} DNS provider...", cyan)
            var ok = 0
            for (dns in list) if (runTest(dns, domain)) ok++
            setStatus(
                "DNS PROVIDER: $ok/${list.size} SUPPORT",
                if (ok > 0) statusGreen else statusRed
            )
        }
    }

    // ---------- Deteksi & info jaringan ----------

    private fun detectProvider() {
        val info = showNetworkInfo()
        val first = info?.dnsServers?.firstOrNull()
        if (first != null) {
            runOnUiThread {
                // selalu timpa kolom resolver dengan DNS provider utama
                etResolver.setText(first)
                etQResolver.setText(first)
                etResolver.setSelection(etResolver.text.length)
            }
        }
    }

    private fun showNetworkInfo(): NetInfo? {
        val info = NetworkInfoHelper.collect(this)
        providerDns = info?.dnsServers.orEmpty()
        log("\n---------- INFORMASI JARINGAN ----------", cyan)
        if (info == null) {
            log("  Tidak ada koneksi internet / info tidak terbaca", red)
            return null
        }
        val conn = buildString {
            append(info.transport)
            info.operator?.let { append(" - $it") }
            info.interfaceName?.let { append(" ($it)") }
        }
        log("  Koneksi    : $conn", white)
        log("  Local IP   : ${info.localIps.joinToString().ifEmpty { "Tidak terdeteksi" }}", white)
        log("  Gateway    : ${info.gateway ?: "Tidak terdeteksi"}", white)
        log("", white)
        log("  DNS PROVIDER (bawaan operator / DHCP):", cyan)
        if (info.dnsServers.isEmpty()) {
            log("    Tidak terdeteksi", red)
        } else {
            info.dnsServers.forEachIndexed { i, d ->
                log("    ${i + 1}. $d${if (i == 0) "  (utama)" else ""}", green)
            }
        }
        if (info.privateDns != null) {
            log("  Private DNS: AKTIF (${info.privateDns})", cyan)
            log("    Catatan: Private DNS memakai DoT, bukan UDP 53.", cyan)
        } else {
            log("  Private DNS: Nonaktif", white)
        }
        log("----------------------------------------", cyan)
        return info
    }

    // ---------- Tes resolver tunggal ----------

    private fun reason(r: DnsResult): String =
        if (!r.responded) (r.error ?: "tidak merespon")
        else "merespon (${DnsChecker.rcodeName(r.rcode)}), TXT kosong"

    private fun runTest(resolver: String, domain: String): Boolean {
        val kind = if (resolver in providerDns) "DNS bawaan provider" else "DNS luar / custom"
        log("\n[*] Target DNS : $resolver  [$kind]", cyan)
        log("[*] Query      : TXT $domain -> UDP port 53", cyan)
        log("    (Mohon tunggu maksimal 3 detik)...", cyan)
        setStatus("Memeriksa $resolver ...", statusNeutral)

        val r = DnsChecker.query(resolver, domain, DnsChecker.TYPE_TXT)

        log(line, cyan)
        if (r.supported) {
            log(" (SUPPORT) SlowDNS Tunnel is Supported!", green)
            log(line, cyan)
            log("  DNS Resolver : $resolver", green)
            r.answers.take(3).forEach { log("  Response     : ${it.take(70)}", green) }
            log("  Latency      : ${r.latencyMs} ms", green)
            log("  Ukuran balasan: ${r.size} byte${if (r.truncated) " (TRUNCATED)" else ""}", green)
            log("  Status       : AKTIF - Bisa dipakai untuk DNSTT", green)
            setStatus("SUPPORT  •  $resolver  •  ${r.latencyMs} ms", statusGreen)
        } else {
            log(" (TIDAK SUPPORT) SlowDNS Tunnel Not Supported!", red)
            log(line, cyan)
            log("  DNS Resolver : $resolver", red)
            log("  Detail       : ${reason(r)}", red)
            log("  Status       : BLOCKED / MATI / TIMEOUT", red)
            log("\nKemungkinan Penyebab:", white)
            if (!r.responded) {
                log("  1. IP Resolver memang mati/down.", white)
                log("  2. ISP Anda memblokir port 53 (DNS eksternal).", white)
                log("  3. Jaringan lambat / tidak stabil.", white)
                val a = DnsChecker.query(resolver, domain, DnsChecker.TYPE_A)
                if (a.responded) {
                    log("  * Query A tembus (${a.latencyMs} ms): hanya TXT yang diblokir.", white)
                } else {
                    log("  * Query A juga gagal: port 53 ke resolver ini terblokir.", white)
                }
            } else {
                log("  1. Resolver memfilter query TXT.", white)
                log("  2. Domain tes tidak punya record TXT.", white)
                log("  3. Resolver menolak query dari luar (REFUSED).", white)
            }
            setStatus("TIDAK SUPPORT  •  $resolver", statusRed)
        }
        log(line, cyan)
        return r.supported
    }

    // ---------- Bulk cek ----------

    private fun cleanHost(s: String): String {
        val t = s.trim()
        // buang ":53" di belakang IPv4, mis. 1.2.3.4:53
        val m = Regex("^(\\d{1,3}(?:\\.\\d{1,3}){3}):\\d+$").find(t)
        return m?.groupValues?.get(1) ?: t
    }

    private fun parseList(text: String): List<String> =
        text.split(Regex("[\\s,;]+"))
            .map { cleanHost(it) }
            .filter { it.isNotEmpty() }
            .distinct()

    private fun onBulkStart() {
        val list = parseList(etBulk.text.toString())
        if (list.isEmpty()) {
            toast("Isi daftar resolver dulu")
            return
        }
        val domain = domainInput()
        bulkStop = false
        runAsync(bulk = true) {
            val total = list.size
            val threads = minOf(30, total)
            log("\n[*] BULK CEK: $total resolver | TXT $domain | $threads thread", cyan)
            setStatus("Memeriksa 0/$total  •  Support 0", statusNeutral)

            val ok = Collections.synchronizedList(mutableListOf<Pair<String, Long>>())
            val done = AtomicInteger(0)
            val pool = Executors.newFixedThreadPool(threads)
            val latch = CountDownLatch(total)

            for (ip in list) {
                pool.execute {
                    try {
                        if (!bulkStop) {
                            val r = DnsChecker.query(ip, domain, DnsChecker.TYPE_TXT, 3000)
                            val n = done.incrementAndGet()
                            if (r.supported) {
                                ok.add(ip to r.latencyMs)
                                log("[SUPPORT]       $ip  ${r.latencyMs} ms", green)
                            } else {
                                log("[TIDAK SUPPORT] $ip  ${reason(r)}", red)
                            }
                            setStatus("Memeriksa $n/$total  •  Support ${ok.size}", statusNeutral)
                        }
                    } finally {
                        latch.countDown()
                    }
                }
            }
            latch.await()
            pool.shutdown()

            val sorted = synchronized(ok) { ok.sortedBy { it.second } }
            lastSupported = sorted.map { it.first }
            val checked = done.get()
            val stopped = bulkStop

            log("\n$line", cyan)
            log(if (stopped) " HASIL BULK (DIHENTIKAN)" else " HASIL BULK", cyan)
            log(line, cyan)
            log("  Dicek          : $checked / $total", white)
            log("  SUPPORT        : ${sorted.size}", if (sorted.isNotEmpty()) green else red)
            log("  TIDAK SUPPORT  : ${checked - sorted.size}", if (checked - sorted.size > 0) red else white)
            if (sorted.isNotEmpty()) {
                log("\nDaftar SUPPORT (tercepat dulu):", green)
                sorted.forEachIndexed { i, p -> log("  ${i + 1}. ${p.first}  ${p.second} ms", green) }
                log("\nTekan 'Salin Resolver yang SUPPORT' untuk menyalin daftar IP.", cyan)
            } else {
                log("\nTidak ada resolver yang SUPPORT.", red)
            }
            log(line, cyan)

            setStatus(
                "BULK: ${sorted.size}/$checked SUPPORT",
                if (sorted.isNotEmpty()) statusGreen else statusRed
            )
        }
    }

    // ---------- Cek semua QType ----------

    private fun onQTypeStart() {
        val resolver = cleanHost(etQResolver.text.toString())
        if (resolver.isEmpty()) {
            toast("Isi IP resolver dulu")
            return
        }
        val domain = domainInput()
        bulkStop = false
        runAsync(bulk = true) {
            val types = QTypes.all
            val total = types.size
            log("\n[*] CEK SEMUA QTYPE: $total tipe | $domain @ $resolver:53", cyan)
            setStatus("Cek awal resolver ...", statusNeutral)

            // Cek awal: kalau A dan TXT sama-sama tidak dibalas, hentikan (hemat waktu).
            val a = DnsChecker.query(resolver, domain, DnsChecker.TYPE_A, 3000)
            val alive = a.responded ||
                DnsChecker.query(resolver, domain, DnsChecker.TYPE_TXT, 3000).responded
            if (!alive) {
                log(line, cyan)
                log(" (TIDAK SUPPORT) Resolver tidak merespon!", red)
                log("  DNS Resolver : $resolver", red)
                log("  Detail       : ${a.error ?: "tidak ada balasan"}", red)
                log(line, cyan)
                setStatus("TIDAK SUPPORT  •  $resolver", statusRed)
                return@runAsync
            }

            val results = arrayOfNulls<DnsResult>(total)
            val done = AtomicInteger(0)
            val okCount = AtomicInteger(0)
            val pool = Executors.newFixedThreadPool(10)
            val latch = CountDownLatch(total)

            types.forEachIndexed { i, t ->
                pool.execute {
                    try {
                        if (!bulkStop) {
                            var r = DnsChecker.query(resolver, domain, t.second, 2500)
                            if (!r.responded) r = DnsChecker.query(resolver, domain, t.second, 2500) // coba ulang sekali
                            results[i] = r
                            val n = done.incrementAndGet()
                            if (QTypes.passed(r)) okCount.incrementAndGet()
                            setStatus("Memeriksa $n/$total  •  Support ${okCount.get()}", statusNeutral)
                        }
                    } finally {
                        latch.countDown()
                    }
                }
            }
            latch.await()
            pool.shutdown()

            val okNames = mutableListOf<String>()
            val noNames = mutableListOf<String>()
            var withData = 0
            var checked = 0

            log("\n$line", cyan)
            log(if (bulkStop) " HASIL QTYPE (DIHENTIKAN)" else " HASIL QTYPE  -  $resolver", cyan)
            log(line, cyan)
            log("  [OK] = SUPPORT   [NO] = TIDAK SUPPORT", white)
            types.forEachIndexed { i, t ->
                val r = results[i] ?: return@forEachIndexed
                checked++
                val head = t.first.padEnd(11) + t.second.toString().padStart(5)
                if (QTypes.passed(r)) {
                    okNames.add(t.first)
                    val data = if (r.answers.isNotEmpty()) {
                        withData++
                        "${r.answers.size} jwb"
                    } else "kosong"
                    log("  [OK] $head  ${DnsChecker.rcodeName(r.rcode)} $data ${r.latencyMs}ms", green)
                } else {
                    noNames.add(t.first)
                    log("  [NO] $head  ${reason(r)}", red)
                }
            }

            lastQSupported = okNames
            log("\n$line", cyan)
            log("  Dicek          : $checked / $total", white)
            log("  SUPPORT        : ${okNames.size}  (ada data: $withData)", if (okNames.isNotEmpty()) green else red)
            log("  TIDAK SUPPORT  : ${noNames.size}", if (noNames.isNotEmpty()) red else white)
            if (okNames.isNotEmpty()) {
                log("\nQType SUPPORT:", green)
                log(okNames.joinToString(" • "), green)
            }
            if (noNames.isNotEmpty()) {
                log("\nQType TIDAK SUPPORT:", red)
                log(noNames.joinToString(" • "), red)
            }
            log(line, cyan)

            setStatus(
                "QTYPE: ${okNames.size}/$checked SUPPORT",
                if (okNames.isNotEmpty()) statusGreen else statusRed
            )
        }
    }
}
