package com.ercan.dijitsukumanda.pc

import java.io.File
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.Socket
import java.util.Collections
import java.util.Properties
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/** Android tuş kodları ve makrolarda kullanılan Türkçe adları. */
object Keys {
    const val UP = 19; const val DOWN = 20; const val LEFT = 21; const val RIGHT = 22; const val OK = 23
    const val BACK = 4; const val HOME = 3; const val MENU = 82; const val POWER = 26; const val WAKEUP = 224
    const val VOL_UP = 24; const val VOL_DOWN = 25; const val MUTE = 164
    const val CH_UP = 166; const val CH_DOWN = 167; const val INPUT = 178; const val SETTINGS = 176
    const val PLAY_PAUSE = 85; const val REWIND = 89; const val FORWARD = 90; const val RECENTS = 187
    const val DEL = 67; const val ENTER = 66; const val INFO = 165; const val GUIDE = 172

    val names = mapOf(
        "YUKARI" to UP, "ASAGI" to DOWN, "SOL" to LEFT, "SAG" to RIGHT, "OK" to OK,
        "GERI" to BACK, "ANASAYFA" to HOME, "HOME" to HOME, "MENU" to MENU, "GUC" to POWER, "UYAN" to WAKEUP,
        "SESAC" to VOL_UP, "SESKIS" to VOL_DOWN, "SESSIZ" to MUTE, "KANALARTI" to CH_UP, "KANALEKSI" to CH_DOWN,
        "KAYNAK" to INPUT, "AYARLAR" to SETTINGS, "OYNAT" to PLAY_PAUSE, "GERISAR" to REWIND, "ILERISAR" to FORWARD,
        "SONUYG" to RECENTS, "SIL" to DEL, "ENTER" to ENTER, "BILGI" to INFO, "REHBER" to GUIDE
    )

    const val SPACE = 62; const val TAB = 61; const val ESCAPE = 111; const val FORWARD_DEL = 112
    const val MOVE_HOME = 122; const val MOVE_END = 123

    fun parse(s: String): Int? = s.trim().uppercase().let { u ->
        u.toIntOrNull() ?: names[Tv.turkceSadele(u).uppercase()]
    }

    /** monkey'nin "press" komutu tuşun adını ister. */
    private val monkeyNames = mapOf(
        UP to "DPAD_UP", DOWN to "DPAD_DOWN", LEFT to "DPAD_LEFT", RIGHT to "DPAD_RIGHT", OK to "DPAD_CENTER",
        BACK to "BACK", HOME to "HOME", MENU to "MENU", POWER to "POWER", WAKEUP to "WAKEUP",
        VOL_UP to "VOLUME_UP", VOL_DOWN to "VOLUME_DOWN", MUTE to "VOLUME_MUTE",
        CH_UP to "CHANNEL_UP", CH_DOWN to "CHANNEL_DOWN", INPUT to "TV_INPUT", SETTINGS to "SETTINGS",
        PLAY_PAUSE to "MEDIA_PLAY_PAUSE", REWIND to "MEDIA_REWIND", FORWARD to "MEDIA_FAST_FORWARD",
        RECENTS to "APP_SWITCH", DEL to "DEL", ENTER to "ENTER", INFO to "INFO", GUIDE to "GUIDE",
        SPACE to "SPACE", TAB to "TAB", ESCAPE to "ESCAPE", FORWARD_DEL to "FORWARD_DEL",
        MOVE_HOME to "MOVE_HOME", MOVE_END to "MOVE_END"
    )

    fun monkeyName(code: Int): String? = monkeyNames[code]?.let { "KEYCODE_$it" }
}

data class AppItem(val pkg: String, val component: String?) {
    val label: String get() = known[pkg] ?: pkg.substringAfterLast('.').replaceFirstChar { it.uppercase() }

    companion object {
        val known = mapOf(
            "com.google.android.youtube.tv" to "YouTube",
            "com.google.android.youtube.tvkids" to "YouTube Kids",
            "com.google.android.youtube.tvmusic" to "YouTube Music",
            "com.netflix.ninja" to "Netflix",
            "com.amazon.amazonvideo.livingroom" to "Prime Video",
            "com.disney.disneyplus" to "Disney+",
            "com.spotify.tv.android" to "Spotify",
            "com.android.vending" to "Play Store",
            "com.google.android.tvlauncher" to "Ana ekran",
            "com.android.tv.settings" to "Ayarlar",
            "com.google.android.videos" to "Google TV",
            "com.mediatek.wwtv.tvcenter" to "TV (Canlı yayın)",
            "com.google.android.tv" to "Canlı TV",
            "com.android.chrome" to "Chrome"
        )

        /** query-activities --brief çıktısından "paket/sınıf" satırlarını çıkarır. */
        fun parse(out: String): List<AppItem> {
            val list = LinkedHashMap<String, AppItem>()
            for (line in out.lines()) {
                val m = Regex("""^\s*([A-Za-z0-9_.]+)/([A-Za-z0-9_.$]+)\s*$""").find(line) ?: continue
                val pkg = m.groupValues[1]
                if (!list.containsKey(pkg)) list[pkg] = AppItem(pkg, "$pkg/${m.groupValues[2]}")
            }
            return list.values.toList()
        }
    }
}

data class Macro(val name: String, val script: String)

/** Ayarlar: %APPDATA%\DijitsuKumanda\ayarlar.properties */
object Prefs {
    val dir: File = File(System.getenv("APPDATA") ?: System.getProperty("user.home"), "DijitsuKumanda").apply { mkdirs() }
    private val file = File(dir, "ayarlar.properties")
    private val p = Properties().apply {
        try { if (file.exists()) file.reader(Charsets.UTF_8).use { load(it) } } catch (_: Exception) {}
    }

    @Synchronized private fun save() {
        try { file.writer(Charsets.UTF_8).use { p.store(it, "Dijitsu Kumanda PC") } } catch (_: Exception) {}
    }
    private fun get(k: String, d: String = "") = p.getProperty(k, d)
    private fun put(k: String, v: String) { p.setProperty(k, v); save() }
    private fun list(k: String, d: List<String> = emptyList()): List<String> =
        p.getProperty(k)?.let { s -> s.split('\n').filter { it.isNotBlank() } } ?: d
    private fun putList(k: String, l: List<String>) = put(k, l.joinToString("\n"))

    val host get() = get("host")
    val port get() = get("port", "5555").toIntOrNull() ?: 5555
    fun setHost(h: String, port: Int) { p.setProperty("host", h); put("port", port.toString()) }

    var fastKeys: Boolean
        get() = get("fastkeys", "true") == "true"
        set(v) = put("fastkeys", v.toString())

    var liveKeyboard: Boolean
        get() = get("livekeyboard", "false") == "true"
        set(v) = put("livekeyboard", v.toString())

    var alwaysOnTop: Boolean
        get() = get("ontop", "false") == "true"
        set(v) = put("ontop", v.toString())

    var autoConnect: Boolean
        get() = get("autoconnect", "true") == "true"
        set(v) = put("autoconnect", v.toString())

    fun hdmiId(n: Int) = get("hdmi$n")
    fun setHdmiId(n: Int, id: String) = put("hdmi$n", id)

    var inputs: List<String>
        get() = list("inputs")
        set(v) = putList("inputs", v)

    var apps: List<AppItem>
        get() = list("apps").map { AppItem(it.substringBefore('|'), it.substringAfter('|', "").ifEmpty { null }) }
        set(v) = putList("apps", v.map { it.pkg + "|" + (it.component ?: "") })

    var favorites: List<String>
        get() = list("favs", listOf("com.google.android.youtube.tv", "com.netflix.ninja")).let {
            if (p.getProperty("favs") == "") emptyList() else it
        }
        set(v) = put("favs", v.joinToString("\n"))

    var macros: List<Macro>
        get() {
            val n = p.getProperty("macro.count")?.toIntOrNull() ?: return defaultMacros
            return (0 until n).map { Macro(get("macro.$it.name"), get("macro.$it.script")) }
        }
        set(v) {
            p.stringPropertyNames().filter { it.startsWith("macro.") }.forEach { p.remove(it) }
            v.forEachIndexed { i, m -> p.setProperty("macro.$i.name", m.name); p.setProperty("macro.$i.script", m.script) }
            put("macro.count", v.size.toString())
        }

    var window: String
        get() = get("window")
        set(v) = put("window", v)

    val defaultMacros = listOf(
        Macro("Akşam modu", "# TV'yi uyandır, YouTube'u aç, sesi 15 yap\ntus UYAN\nbekle 1500\nuygulama com.google.android.youtube.tv\nbekle 3000\nses 15"),
        Macro("Uydu / HDMI 1", "hdmi 1\nbekle 1500\nses 12"),
        Macro("YouTube'da ara", "uygulama com.google.android.youtube.tv\nbekle 4000\ntus SOL\nbekle 500\ntus YUKARI\nbekle 500\ntus OK")
    )
}

/** Makro betiğini satır satır çalıştırır. */
object MacroRunner {
    const val HELP = """Her satır bir komut (# ile başlayan satırlar açıklamadır):
tus ANASAYFA      → tuşa bas (YUKARI ASAGI SOL SAG OK GERI ANASAYFA MENU GUC UYAN SESAC SESKIS SESSIZ KANALARTI KANALEKSI KAYNAK AYARLAR OYNAT GERISAR ILERISAR SIL ENTER ya da sayı)
tus SAG 3         → tuşa 3 kez bas
yaz merhaba       → yazı yaz
uygulama com.netflix.ninja → uygulama aç
hdmi 2            → HDMI 2'ye geç
ses 15            → ses seviyesini ayarla
bekle 1000        → 1000 ms bekle
kabuk <komut>     → TV'de kabuk komutu çalıştır"""

    fun run(script: String, log: (String) -> Unit) {
        Thread {
            for ((i, raw) in script.lines().withIndex()) {
                val line = raw.trim()
                if (line.isEmpty() || line.startsWith("#")) continue
                val cmd = Tv.turkceSadele(line.substringBefore(' ')).lowercase()
                val arg = line.substringAfter(' ', "").trim()
                try {
                    when (cmd) {
                        "tus" -> {
                            val parts = arg.split(Regex("\\s+"))
                            val code = Keys.parse(parts[0]) ?: throw IllegalArgumentException("Bilinmeyen tuş: ${parts[0]}")
                            val times = parts.getOrNull(1)?.toIntOrNull() ?: 1
                            repeat(times) { Tv.await { Tv.keySync(code) }; Thread.sleep(150) }
                        }
                        "yaz" -> Tv.await { Tv.textSync(arg) }
                        "uygulama" -> {
                            val pkg = arg.substringBefore('/')
                            val item = if (arg.contains('/')) AppItem(pkg, arg) else AppItem(pkg, null)
                            Tv.await { Tv.launchSync(item) }
                        }
                        "hdmi" -> Tv.await { Tv.hdmiSync(arg.toInt()) }
                        "ses" -> Tv.await { Tv.volumeSync(arg.toInt()) }
                        "bekle" -> Thread.sleep(arg.toLong())
                        "kabuk" -> Tv.await { Tv.execSync(arg) }
                        else -> throw IllegalArgumentException("Bilinmeyen komut: $cmd")
                    }
                } catch (e: Exception) {
                    log("Satır ${i + 1}: ${e.message ?: e.javaClass.simpleName}")
                    return@Thread
                }
            }
            log("Makro bitti")
        }.apply { isDaemon = true }.start()
    }
}

/** Aynı ağda 5555 portu açık cihazları arar. */
object Scanner {
    /** Bilgisayarın yerel ağ adresleri (sanal adaptörler hariç). */
    fun localIps(): List<String> {
        val out = ArrayList<String>()
        try {
            for (ni in NetworkInterface.getNetworkInterfaces()) {
                if (!ni.isUp || ni.isLoopback || ni.isVirtual) continue
                val name = (ni.displayName + " " + ni.name).lowercase()
                if (listOf("virtualbox", "vmware", "hyper-v", "vethernet", "wsl", "docker", "tap", "tun").any { name.contains(it) }) continue
                for (a in ni.inetAddresses) {
                    if (a is Inet4Address && a.isSiteLocalAddress) out.add(a.hostAddress)
                }
            }
        } catch (_: Exception) {}
        return out.sortedBy { if (it.startsWith("192.168.")) 0 else 1 }
    }

    fun scan(port: Int = 5555): List<String> {
        val mine = localIps()
        if (mine.isEmpty()) return emptyList()
        val found = Collections.synchronizedList(ArrayList<String>())
        val pool = Executors.newFixedThreadPool(64)
        for (ip in mine) {
            val prefix = ip.substringBeforeLast('.')
            for (i in 1..254) {
                val host = "$prefix.$i"
                if (host == ip) continue
                pool.execute {
                    try {
                        Socket().use { s -> s.connect(InetSocketAddress(host, port), 500); found.add(host) }
                    } catch (_: Exception) {}
                }
            }
        }
        pool.shutdown()
        pool.awaitTermination(25, TimeUnit.SECONDS)
        return found.distinct().sortedBy { it.substringAfterLast('.').toInt() }
    }
}
