package com.ercan.dijitsukumanda.pc

import java.awt.*
import java.awt.datatransfer.StringSelection
import java.awt.event.*
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import javax.swing.*
import javax.swing.border.EmptyBorder
import javax.swing.text.JTextComponent

const val VERSION = "1.0 (PC)"

private val crashFile get() = File(Prefs.dir, "hata.txt")

fun main() {
    System.setProperty("awt.useSystemAAFontSettings", "on")
    System.setProperty("swing.aatext", "true")
    Thread.setDefaultUncaughtExceptionHandler { t, e ->
        try {
            val sw = StringWriter()
            e.printStackTrace(PrintWriter(sw))
            crashFile.writeText("Dijitsu Kumanda $VERSION\nİş parçacığı: ${t.name}\n\n$sw")
        } catch (_: Exception) {}
    }
    Tv.init()
    SwingUtilities.invokeLater {
        Theme.install()
        MainWindow().start()
    }
}

class MainWindow {
    private val frame = JFrame("Dijitsu Kumanda")
    private val status = JLabel("Bağlı değil")
    private val connectBtn = button("Bağlan", Theme.ACCENT) { toggleConnect() }
    private val tabs = ArrayList<RButton>()
    private val content = JPanel(BorderLayout()).apply { background = Theme.BG }
    private var currentTab = 0
    private var commandField: JTextField? = null

    fun start() {
        frame.defaultCloseOperation = WindowConstants.DO_NOTHING_ON_CLOSE
        frame.addWindowListener(object : WindowAdapter() {
            override fun windowClosing(e: WindowEvent) = quit()
        })
        frame.iconImages = listOf(16, 32, 48, 64).map { appIcon(it) }
        val root = JPanel(BorderLayout()).apply { background = Theme.BG }

        // Üst şerit: durum + bağlan
        val top = JPanel(BorderLayout(8, 0)).apply {
            background = Theme.BG
            border = EmptyBorder(10, 12, 4, 12)
        }
        val title = JLabel("Dijitsu Kumanda").apply {
            foreground = Theme.TEXT
            font = Theme.font.deriveFont(Font.BOLD, 18f)
        }
        status.foreground = Theme.DIM
        status.font = Theme.font.deriveFont(12.5f)
        top.add(JPanel(GridLayout(2, 1)).apply { isOpaque = false; add(title); add(status) }, BorderLayout.CENTER)
        connectBtn.preferredSize = Dimension(96, 42)
        top.add(connectBtn, BorderLayout.EAST)

        val tabRow = JPanel(GridLayout(1, 5, 4, 0)).apply {
            background = Theme.BG
            border = EmptyBorder(4, 12, 4, 12)
        }
        listOf("Kumanda", "Touchpad", "Uygulama", "Makro", "Ayarlar").forEachIndexed { i, name ->
            val b = button(name) { showTab(i) }
            b.font = Theme.font.deriveFont(12.5f)
            b.margin = Insets(2, 0, 2, 0)
            tabs.add(b)
            tabRow.add(b)
        }
        root.add(JPanel(BorderLayout()).apply { isOpaque = false; add(top, BorderLayout.NORTH); add(tabRow, BorderLayout.SOUTH) }, BorderLayout.NORTH)
        root.add(content, BorderLayout.CENTER)
        frame.contentPane = root

        Tv.stateListeners.add { s, msg -> updateStatus(s, msg) }
        installKeyboard()
        showTab(0)

        frame.minimumSize = Dimension(400, 560)
        restoreBounds()
        frame.isAlwaysOnTop = Prefs.alwaysOnTop
        frame.isVisible = true

        showCrash(force = false)
        if (Prefs.host.isBlank()) showTab(4)
        else if (Prefs.autoConnect) Tv.connect()
    }

    private fun quit() {
        saveBounds()
        frame.isVisible = false
        Tv.shutdown()
        frame.dispose()
        System.exit(0)
    }

    private fun restoreBounds() {
        val p = Prefs.window.split(",").mapNotNull { it.toIntOrNull() }
        if (p.size == 4) {
            val r = Rectangle(p[0], p[1], p[2], p[3])
            val onScreen = GraphicsEnvironment.getLocalGraphicsEnvironment().screenDevices
                .any { it.defaultConfiguration.bounds.intersects(r) }
            if (onScreen) { frame.bounds = r; return }
        }
        frame.setSize(450, 860)
        frame.setLocationRelativeTo(null)
    }

    private fun saveBounds() {
        val b = frame.bounds
        Prefs.window = "${b.x},${b.y},${b.width},${b.height}"
    }

    private fun toggleConnect() {
        if (Tv.isConnected) Tv.disconnect() else Tv.connect()
    }

    private fun updateStatus(s: Tv.State, msg: String) {
        when (s) {
            Tv.State.BAGLI -> {
                status.text = "● Bağlı: ${Prefs.host}"
                status.foreground = Color(0x5C, 0xD6, 0x7A)
                connectBtn.text = "Kes"; connectBtn.bg = Theme.CARD
            }
            Tv.State.BAGLANIYOR -> { status.text = "Bağlanıyor… $msg"; status.foreground = Theme.DIM }
            Tv.State.ONAY_BEKLENIYOR -> {
                status.text = "TV'de onay bekleniyor…"; status.foreground = Color(0xF2, 0xC9, 0x4C)
                message("TV'de onay gerekiyor", msg + "\n\nBu bilgisayar TV'ye ilk kez bağlanıyor; telefondaki uygulamadan ayrı bir izin ister.")
            }
            Tv.State.KOPUK -> {
                status.text = if (msg.isNotEmpty()) "Bağlı değil — $msg" else "Bağlı değil"
                status.foreground = if (msg.isNotEmpty()) Color(0xF0, 0x80, 0x80) else Theme.DIM
                status.toolTipText = msg
                connectBtn.text = "Bağlan"; connectBtn.bg = Theme.ACCENT
            }
        }
        connectBtn.repaint()
    }

    private fun showTab(i: Int) {
        currentTab = i
        tabs.forEachIndexed { idx, b -> b.bg = if (idx == i) Theme.ACCENT else Theme.CARD; b.repaint() }
        content.removeAll()
        val page = when (i) {
            0 -> scroll(remotePage())
            1 -> touchPage()
            2 -> scroll(appsPage())
            3 -> scroll(macrosPage())
            else -> scroll(settingsPage())
        }
        content.add(page, BorderLayout.CENTER)
        content.revalidate(); content.repaint()
        if (page is JScrollPane) SwingUtilities.invokeLater { page.verticalScrollBar.value = 0 }
        frame.rootPane.requestFocusInWindow()
    }

    // ===================== KUMANDA =====================

    private fun remotePage(): JComponent {
        val c = column()
        c.add(row(
            button("Güç", Theme.RED) { Tv.key(Keys.POWER) },
            button("Kaynak") { Tv.key(Keys.INPUT) },
            button("Girişler") { showInputs(assign = false) }
        ))
        c.add(row(button("HDMI 1") { Tv.hdmi(1) }, button("HDMI 2") { Tv.hdmi(2) }, button("HDMI 3") { Tv.hdmi(3) }))
        c.add(Box.createVerticalStrut(8))
        val h = 62
        c.add(row(null, KeyButton("▲", Keys.UP, repeat = true), null, height = h))
        c.add(row(KeyButton("◄", Keys.LEFT, repeat = true), KeyButton("OK", Keys.OK, Theme.ACCENT), KeyButton("►", Keys.RIGHT, repeat = true), height = h))
        c.add(row(null, KeyButton("▼", Keys.DOWN, repeat = true), null, height = h))
        c.add(Box.createVerticalStrut(8))
        c.add(row(KeyButton("Geri", Keys.BACK), KeyButton("Ana sayfa", Keys.HOME), KeyButton("Menü", Keys.MENU), KeyButton("Ayarlar", Keys.SETTINGS)))
        c.add(Box.createVerticalStrut(4))
        c.add(VolumeBar())
        c.add(row(HoldButton("Ses −") { Tv.volumeStep(-1) }, KeyButton("Sessiz", Keys.MUTE), HoldButton("Ses +") { Tv.volumeStep(1) }))
        c.add(row(KeyButton("Kanal −", Keys.CH_DOWN), KeyButton("Son uyg.", Keys.RECENTS), KeyButton("Kanal +", Keys.CH_UP)))
        c.add(row(KeyButton("Geri sar", Keys.REWIND, repeat = true), KeyButton("Oynat / Dur", Keys.PLAY_PAUSE), KeyButton("İleri sar", Keys.FORWARD, repeat = true)))

        // Klavye
        c.add(label("Klavye"))
        val input = field()
        input.alignmentX = Component.LEFT_ALIGNMENT
        input.maximumSize = Dimension(Int.MAX_VALUE, 40)
        input.toolTipText = "Yaz ve Enter'a bas: metin TV'ye gider"
        input.addActionListener { sendText(input) }
        c.add(input)
        c.add(row(
            button("Gönder", Theme.ACCENT) { sendText(input) },
            KeyButton("Sil", Keys.DEL, repeat = true),
            KeyButton("Enter", Keys.ENTER)
        ))
        c.add(row(
            button("Sesle yaz (Win+H)") { dictate(input) },
            check("Canlı klavye", Prefs.liveKeyboard) { Prefs.liveKeyboard = it }.apply { horizontalAlignment = SwingConstants.CENTER }
        ))
        c.add(hint(
            "Bilgisayar klavyesi kumanda gibi çalışır (bir yazı kutusunda değilken): " +
                "oklar = yön, Enter = OK, Esc/Geri al = Geri, Home = Ana sayfa, PgUp/PgDn ya da +/− = ses, " +
                "Boşluk = oynat/duraklat, M = sessiz, F1–F3 = HDMI 1–3.\n" +
                "Canlı klavye açıkken bastığın harfler doğrudan TV'ye yazılır (Geri al = sil)."
        ))

        // Sesli komut
        c.add(label("Sesli / yazılı komut"))
        val cmd = field()
        cmd.alignmentX = Component.LEFT_ALIGNMENT
        cmd.maximumSize = Dimension(Int.MAX_VALUE, 40)
        cmd.toolTipText = "Komutu yaz ya da söyle, Enter'a bas"
        commandField = cmd
        val result = hint("")
        cmd.addActionListener {
            val t = cmd.text.trim()
            if (t.isNotEmpty()) {
                val r = Voice.handle(t) { msg -> SwingUtilities.invokeLater { result.text = msg } }
                result.text = "“$t” → $r"
                cmd.text = ""
            }
        }
        c.add(cmd)
        c.add(row(
            button("Sesli komut (Win+H)", Theme.ACCENT) { dictate(cmd) },
            button("Çalıştır") { cmd.postActionEvent() }
        ))
        c.add(result)
        c.add(hint(
            Voice.HELP + "\nSesli düğmeler Windows'un sesle yazma özelliğini (Win+H) açar; konuştuğun metin kutuya yazılır, " +
                "sonra Enter'a bas. Windows'ta Türkçe sesle yazma yoksa komutu klavyeyle yazabilirsin."
        ))
        c.add(hint("Türkçe harfler (ş, ğ, ı…) TV'ye düz harf olarak gider; adb'nin yazı komutu yalnızca İngilizce karakterleri destekliyor."))

        // Favoriler
        val favs = Prefs.favorites
        if (favs.isNotEmpty()) {
            c.add(label("Favori uygulamalar"))
            val items = favs.map { pkg -> Prefs.apps.firstOrNull { it.pkg == pkg } ?: AppItem(pkg, null) }
            items.chunked(3).forEach { chunk ->
                val views = chunk.map { a -> button(a.label) { launch(a) } as Component? }.toMutableList()
                while (views.size < 3) views.add(null)
                c.add(row(*views.toTypedArray()))
            }
        }
        return c
    }

    private fun sendText(input: JTextField) {
        val t = input.text
        if (t.isNotEmpty()) {
            Tv.text(t)
            input.text = ""
        }
    }

    /** Kutuya odaklanıp Windows sesle yazmayı (Win+H) açar. */
    private fun dictate(target: JTextField) {
        target.requestFocusInWindow()
        Timer(250) {
            try {
                val r = Robot()
                r.keyPress(KeyEvent.VK_WINDOWS); r.keyPress(KeyEvent.VK_H)
                r.keyRelease(KeyEvent.VK_H); r.keyRelease(KeyEvent.VK_WINDOWS)
            } catch (_: Exception) {
                message("Sesle yazma", "Windows sesle yazma açılamadı. Kutuya tıklayıp Win+H tuşlarına kendin basabilirsin.")
            }
        }.apply { isRepeats = false }.start()
    }

    private fun launch(a: AppItem) {
        status.text = "${a.label} açılıyor…"
        Thread { try { Tv.await { Tv.launchSync(a) } } catch (_: Exception) {} }.apply { isDaemon = true }.start()
    }

    // ===================== TOUCHPAD =====================

    private fun touchPage(): JComponent {
        val c = JPanel(BorderLayout(0, 6)).apply {
            background = Theme.BG
            border = EmptyBorder(8, 12, 12, 12)
        }
        c.add(TouchPad(), BorderLayout.CENTER)
        val bottom = column().apply { border = EmptyBorder(0, 0, 0, 0) }
        bottom.add(VolumeBar())
        bottom.add(row(KeyButton("Geri", Keys.BACK), KeyButton("Ana sayfa", Keys.HOME), KeyButton("Oynat/Dur", Keys.PLAY_PAUSE), KeyButton("Sessiz", Keys.MUTE)))
        c.add(bottom, BorderLayout.SOUTH)
        return c
    }

    // ===================== UYGULAMALAR =====================

    private fun appsPage(): JComponent {
        val c = column()
        val box = column().apply { border = EmptyBorder(0, 0, 0, 0); alignmentX = Component.LEFT_ALIGNMENT }
        c.add(row(button("TV'deki uygulamaları getir", Theme.ACCENT) { loadApps(box) }))
        c.add(hint("Sol tık: aç • Sağ tık: favorilere ekle/çıkar (mavi olanlar favori; Kumanda sekmesinde görünür)"))
        c.add(box)
        fillApps(box, Prefs.apps)
        return c
    }

    private fun loadApps(box: JPanel) {
        box.removeAll(); box.add(hint("Uygulamalar okunuyor…")); box.revalidate(); box.repaint()
        Tv.run(
            "cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.LEANBACK_LAUNCHER"
        ) { out ->
            var apps = AppItem.parse(out)
            if (apps.isEmpty()) {
                Tv.run("pm list packages -3") { out2 ->
                    apps = out2.lines().filter { it.startsWith("package:") }
                        .map { AppItem(it.removePrefix("package:").trim(), null) }
                    Prefs.apps = apps
                    fillApps(box, apps)
                }
            } else {
                Prefs.apps = apps
                fillApps(box, apps)
            }
        }
    }

    private fun fillApps(box: JPanel, apps: List<AppItem>) {
        box.removeAll()
        if (apps.isEmpty()) {
            box.add(hint("Henüz liste yok. TV'ye bağlıyken yukarıdaki düğmeye bas."))
        } else {
            val favs = Prefs.favorites
            apps.sortedBy { it.label.lowercase() }.chunked(2).forEach { chunk ->
                val views = chunk.map { a ->
                    button(a.label, if (favs.contains(a.pkg)) Color(0x2A, 0x4A, 0x7A) else Theme.CARD) { launch(a) }.apply {
                        toolTipText = a.pkg
                        addMouseListener(object : MouseAdapter() {
                            override fun mouseReleased(e: MouseEvent) {
                                if (!SwingUtilities.isRightMouseButton(e)) return
                                val f = Prefs.favorites.toMutableList()
                                if (f.contains(a.pkg)) f.remove(a.pkg) else f.add(a.pkg)
                                Prefs.favorites = f
                                fillApps(box, apps)
                            }
                        })
                    } as Component?
                }.toMutableList()
                while (views.size < 2) views.add(null)
                box.add(row(*views.toTypedArray()))
            }
        }
        box.revalidate(); box.repaint()
    }

    // ===================== MAKROLAR =====================

    private fun macrosPage(): JComponent {
        val c = column()
        val log = hint("")
        c.add(row(button("+ Yeni makro", Theme.ACCENT) { editMacro(-1) }))
        Prefs.macros.forEachIndexed { i, m ->
            val run = button("Çalıştır: ${m.name}") {
                if (!Tv.isConnected && Prefs.host.isBlank()) { log.text = "Önce TV'ye bağlan"; return@button }
                log.text = "${m.name} çalışıyor…"
                MacroRunner.run(m.script) { msg -> SwingUtilities.invokeLater { log.text = msg } }
            }
            val p = JPanel(BorderLayout(4, 0)).apply {
                isOpaque = false
                alignmentX = Component.LEFT_ALIGNMENT
                maximumSize = Dimension(Int.MAX_VALUE, 46)
                border = EmptyBorder(2, 0, 2, 0)
                add(run, BorderLayout.CENTER)
                add(button("Düzenle") { editMacro(i) }.apply { preferredSize = Dimension(100, 42) }, BorderLayout.EAST)
            }
            c.add(p)
        }
        c.add(log)
        c.add(label("Makro dili"))
        c.add(hint(MacroRunner.HELP))
        return c
    }

    private fun editMacro(index: Int) {
        val list = Prefs.macros.toMutableList()
        val m = list.getOrNull(index) ?: Macro("", "")
        val d = dialog(if (index < 0) "Yeni makro" else "Makroyu düzenle")
        val name = field(m.name)
        val script = JTextArea(m.script, 14, 40).apply {
            background = Theme.FIELD; foreground = Theme.TEXT; caretColor = Theme.TEXT
            font = Font(Font.MONOSPACED, Font.PLAIN, 13)
            border = EmptyBorder(6, 8, 6, 8)
        }
        val body = JPanel(BorderLayout(0, 8)).apply {
            background = Theme.BG
            border = EmptyBorder(12, 12, 12, 12)
            add(JPanel(BorderLayout(6, 0)).apply { isOpaque = false; add(JLabel("Ad:"), BorderLayout.WEST); add(name) }, BorderLayout.NORTH)
            add(JScrollPane(script).apply { border = BorderFactory.createLineBorder(Theme.CARD_HOVER) }, BorderLayout.CENTER)
            val btns = arrayListOf<Component?>()
            if (index >= 0) btns.add(button("Sil", Theme.RED) {
                list.removeAt(index); Prefs.macros = list; d.dispose(); showTab(3)
            }) else btns.add(null)
            btns.add(button("İptal") { d.dispose() })
            btns.add(button("Kaydet", Theme.ACCENT) {
                val nm = name.text.trim().ifEmpty { "Makro" }
                val nw = Macro(nm, script.text)
                if (index < 0) list.add(nw) else list[index] = nw
                Prefs.macros = list
                d.dispose(); showTab(3)
            })
            add(row(*btns.toTypedArray()), BorderLayout.SOUTH)
        }
        d.contentPane = body
        d.pack(); d.setLocationRelativeTo(frame); d.isVisible = true
    }

    // ===================== AYARLAR =====================

    private fun settingsPage(): JComponent {
        val c = column()
        c.add(label("TV bağlantısı"))
        val ip = field(Prefs.host).apply { toolTipText = "TV'nin IP adresi (ör. 192.168.1.35)" }
        val port = field(Prefs.port.toString(), 5)
        c.add(JPanel(BorderLayout(6, 0)).apply {
            isOpaque = false
            alignmentX = Component.LEFT_ALIGNMENT
            maximumSize = Dimension(Int.MAX_VALUE, 40)
            add(JLabel("IP:"), BorderLayout.WEST); add(ip, BorderLayout.CENTER)
            add(JPanel(BorderLayout(4, 0)).apply { isOpaque = false; add(JLabel("Port:"), BorderLayout.WEST); add(port) }, BorderLayout.EAST)
        })
        val found = column().apply { border = EmptyBorder(0, 0, 0, 0); alignmentX = Component.LEFT_ALIGNMENT }
        fun portNo() = port.text.trim().toIntOrNull() ?: 5555
        c.add(row(
            button("Bağlan", Theme.ACCENT) {
                Prefs.setHost(ip.text.trim(), portNo())
                Tv.connect(ip.text.trim(), portNo())
            },
            button("Ağda TV'yi ara") {
                found.removeAll(); found.add(hint("Aranıyor… (en fazla 25 sn)")); found.revalidate(); found.repaint()
                Thread {
                    val list = Scanner.scan(portNo())
                    SwingUtilities.invokeLater {
                        found.removeAll()
                        if (list.isEmpty()) found.add(hint("5555 portu açık cihaz bulunamadı. TV'de ADB hata ayıklamanın açık olduğundan ve bilgisayarın TV ile aynı ağda olduğundan emin ol."))
                        list.forEach { h ->
                            found.add(row(button("TV: $h  → bağlan") {
                                ip.text = h
                                Prefs.setHost(h, portNo())
                                Tv.connect(h, portNo())
                            }))
                        }
                        found.revalidate(); found.repaint()
                    }
                }.apply { isDaemon = true }.start()
            }
        ))
        c.add(found)
        c.add(hint(
            "Bilgisayarın adresi: " + Scanner.localIps().ifEmpty { listOf("bulunamadı") }.joinToString(", ") + "\n" +
                "TV'de ilk kurulum (telefonda yaptıysan tekrar gerekmez):\n" +
                "1) Ayarlar > Cihaz Tercihleri > Hakkında > Yapı (Build) satırına 7 kez bas.\n" +
                "2) Geliştirici seçenekleri > USB hata ayıklama ve (varsa) Ağ/ADB hata ayıklamayı aç.\n" +
                "3) İlk bağlantıda TV ekranında çıkan soruda 'Her zaman izin ver'i işaretleyip Tamam'a bas. " +
                "Bilgisayar telefondan ayrı bir anahtar kullandığı için bu soru bir kez daha çıkar."
        ))
        c.add(check("Program açılınca TV'ye otomatik bağlan", Prefs.autoConnect) { Prefs.autoConnect = it })

        c.add(label("Hızlı tuş modu"))
        c.add(check("Tuşları anında gönder (önerilir)", Prefs.fastKeys) { Prefs.fastKeys = it; Tv.fastModeChanged() })
        c.add(hint("Açıkken program, TV'de tuşları bekletmeden işleyen küçük bir dinleyici (monkey) çalıştırır; tuşlar yaklaşık 0,9 sn yerine anında gider. Program kapanınca dinleyici de kapanır. Bir TV uygulaması tuhaf davranırsa bunu kapat."))

        c.add(label("Pencere"))
        c.add(check("Her zaman üstte", Prefs.alwaysOnTop) { Prefs.alwaysOnTop = it; frame.isAlwaysOnTop = it })

        c.add(label("HDMI girişleri"))
        val hdmiInfo = hint(hdmiSummary())
        c.add(hdmiInfo)
        c.add(row(button("Girişleri TV'den bul / ata") { showInputs(assign = true) { hdmiInfo.text = hdmiSummary() } }))
        c.add(hint("HDMI düğmeleri, TV'nin giriş listesinden bulunan kimliklere göre çalışır. Yanlış girişe geçiyorsa buradan doğrusunu ata. Kimlik bulunamazsa standart HDMI tuş kodları denenir."))

        c.add(label("Diğer"))
        c.add(row(
            button("Son çökme kaydı") { showCrash(force = true) },
            button("TV bilgisi") {
                Tv.run("getprop ro.product.manufacturer; getprop ro.product.model; getprop ro.build.version.release") { out ->
                    message("TV bilgisi", out.trim())
                }
            },
            button("Ayar klasörü") { try { Desktop.getDesktop().open(Prefs.dir) } catch (_: Exception) {} }
        ))
        c.add(hint("Dijitsu Kumanda $VERSION"))
        return c
    }

    private fun hdmiSummary(): String = (1..3).joinToString("\n") { n ->
        val id = Prefs.hdmiId(n)
        "HDMI $n: " + (if (id.isEmpty()) "atanmadı (tuş kodu kullanılacak)" else id.substringAfterLast('/').let { "$it  ($id)" })
    }

    private fun showInputs(assign: Boolean, after: (() -> Unit)? = null) {
        status.text = "Girişler okunuyor…"
        Thread {
            val list = try {
                var l: List<String> = emptyList()
                Tv.await { l = Tv.discoverInputsSync() }
                l
            } catch (e: Exception) { emptyList() }
            SwingUtilities.invokeLater {
                updateStatus(Tv.state, "")
                if (list.isEmpty()) {
                    message("Girişler", "TV giriş listesi okunamadı. Bağlantıyı kontrol et; HDMI düğmeleri yine de standart tuş kodlarıyla çalışmayı dener.")
                    after?.invoke()
                    return@invokeLater
                }
                val labels = list.map { id -> id.substringAfterLast('/') + "  •  " + id.substringBefore('/') }
                val which = choose(if (assign) "Bir giriş seç" else "Girişe geç", labels) ?: return@invokeLater
                val id = list[which]
                if (!assign) {
                    Thread { try { Tv.await { Tv.switchInputSync(id) } } catch (_: Exception) {} }.apply { isDaemon = true }.start()
                } else {
                    val w = choose(id.substringAfterLast('/'), listOf("Şimdi bu girişe geç", "HDMI 1 olarak ata", "HDMI 2 olarak ata", "HDMI 3 olarak ata"))
                    if (w == 0) Thread { try { Tv.await { Tv.switchInputSync(id) } } catch (_: Exception) {} }.apply { isDaemon = true }.start()
                    else if (w != null) Prefs.setHdmiId(w, id)
                }
                after?.invoke()
            }
        }.apply { isDaemon = true }.start()
    }

    // ===================== KLAVYE =====================

    private fun installKeyboard() {
        val held = HashSet<Int>()
        KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher { e ->
            if (!frame.isActive) return@addKeyEventDispatcher false
            val focus = KeyboardFocusManager.getCurrentKeyboardFocusManager().focusOwner
            if (focus is JTextComponent) return@addKeyEventDispatcher false
            if (e.isControlDown || e.isAltDown || e.isMetaDown) return@addKeyEventDispatcher false
            val live = Prefs.liveKeyboard
            when (e.id) {
                KeyEvent.KEY_PRESSED -> {
                    val code = mapKey(e.keyCode, live)
                    if (code != null) {
                        // Basılı tutunca gelen tekrarlar: önceki gitmeden yenisini ekleme
                        val repeat = !held.add(e.keyCode)
                        if (!repeat || !Tv.hasPendingKeys()) code()
                        return@addKeyEventDispatcher true
                    }
                    false
                }
                KeyEvent.KEY_RELEASED -> {
                    if (held.remove(e.keyCode)) { Tv.clearPendingKeys(); return@addKeyEventDispatcher true }
                    false
                }
                KeyEvent.KEY_TYPED -> {
                    val ch = e.keyChar
                    if (live && ch.code >= 32 && ch != KeyEvent.CHAR_UNDEFINED && ch.code != 127) {
                        Tv.type(ch.toString())
                        return@addKeyEventDispatcher true
                    }
                    false
                }
                else -> false
            }
        }
    }

    /** PC tuşu → TV işlemi. Canlı klavyede harf/boşluk tuşları yazıya ayrılır. */
    private fun mapKey(k: Int, live: Boolean): (() -> Unit)? = when (k) {
        KeyEvent.VK_UP -> { { Tv.key(Keys.UP) } }
        KeyEvent.VK_DOWN -> { { Tv.key(Keys.DOWN) } }
        KeyEvent.VK_LEFT -> { { Tv.key(Keys.LEFT) } }
        KeyEvent.VK_RIGHT -> { { Tv.key(Keys.RIGHT) } }
        KeyEvent.VK_ENTER -> { { Tv.key(if (live) Keys.ENTER else Keys.OK) } }
        KeyEvent.VK_ESCAPE -> { { Tv.key(Keys.BACK) } }
        KeyEvent.VK_BACK_SPACE -> { { Tv.key(if (live) Keys.DEL else Keys.BACK) } }
        KeyEvent.VK_DELETE -> { { Tv.key(Keys.FORWARD_DEL) } }
        KeyEvent.VK_HOME -> { { Tv.key(Keys.HOME) } }
        KeyEvent.VK_PAGE_UP -> { { Tv.volumeStep(1) } }
        KeyEvent.VK_PAGE_DOWN -> { { Tv.volumeStep(-1) } }
        KeyEvent.VK_ADD -> { { Tv.volumeStep(1) } }
        KeyEvent.VK_SUBTRACT -> { { Tv.volumeStep(-1) } }
        KeyEvent.VK_F1 -> { { Tv.hdmi(1) } }
        KeyEvent.VK_F2 -> { { Tv.hdmi(2) } }
        KeyEvent.VK_F3 -> { { Tv.hdmi(3) } }
        KeyEvent.VK_CONTEXT_MENU -> { { Tv.key(Keys.MENU) } }
        else -> if (live) null else when (k) {
            KeyEvent.VK_SPACE -> { { Tv.key(Keys.PLAY_PAUSE) } }
            KeyEvent.VK_M -> { { Tv.key(Keys.MUTE) } }
            KeyEvent.VK_PLUS, KeyEvent.VK_EQUALS -> { { Tv.volumeStep(1) } }
            KeyEvent.VK_MINUS -> { { Tv.volumeStep(-1) } }
            else -> null
        }
    }

    // ===================== DİYALOGLAR =====================

    private fun dialog(title: String) = JDialog(frame, title, true).apply {
        defaultCloseOperation = WindowConstants.DISPOSE_ON_CLOSE
        background = Theme.BG
    }

    private fun message(title: String, text: String, extra: Pair<String, () -> Unit>? = null) {
        val d = dialog(title)
        val area = hint(text).apply { foreground = Theme.TEXT; font = Theme.font.deriveFont(13.5f); columns = 34 }
        val btns = arrayListOf<Component?>()
        if (extra != null) btns.add(button(extra.first) { extra.second(); d.dispose() })
        btns.add(button("Tamam", Theme.ACCENT) { d.dispose() })
        d.contentPane = JPanel(BorderLayout(0, 10)).apply {
            background = Theme.BG
            border = EmptyBorder(14, 14, 12, 14)
            add(JScrollPane(area).apply {
                border = null; viewport.background = Theme.BG
                preferredSize = Dimension(380, minOf(360, 40 + text.lines().size * 22 + text.length / 2))
            }, BorderLayout.CENTER)
            add(row(*btns.toTypedArray()), BorderLayout.SOUTH)
        }
        d.pack(); d.setLocationRelativeTo(frame); d.isVisible = true
    }

    /** Listeden seçim; iptal edilirse null. */
    private fun choose(title: String, items: List<String>): Int? {
        val d = dialog(title)
        var result: Int? = null
        val p = column()
        items.forEachIndexed { i, s ->
            p.add(row(button(s) { result = i; d.dispose() }.apply { horizontalAlignment = SwingConstants.LEFT }))
        }
        p.add(row(button("Kapat") { d.dispose() }))
        d.contentPane = scroll(p).apply { preferredSize = Dimension(420, minOf(520, 60 + items.size * 50)) }
        d.pack(); d.setLocationRelativeTo(frame); d.isVisible = true
        return result
    }

    private fun showCrash(force: Boolean) {
        val f = crashFile
        if (!f.exists()) {
            if (force) message("Çökme kaydı", "Çökme kaydı yok.")
            return
        }
        val txt = f.readText()
        message("Program son açılışta hata verdi", txt.take(4000), "Kopyala ve sil" to {
            Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(txt), null)
            f.delete()
        })
    }
}

/** Pencere simgesi: koyu yuvarlak kumanda. */
fun appIcon(size: Int): Image {
    val img = java.awt.image.BufferedImage(size, size, java.awt.image.BufferedImage.TYPE_INT_ARGB)
    val g = img.createGraphics()
    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
    val s = size.toFloat()
    g.color = Theme.ACCENT
    g.fillRoundRect(0, 0, size, size, (s * 0.3f).toInt(), (s * 0.3f).toInt())
    g.color = Color(0x1A, 0x1D, 0x24)
    val w = (s * 0.42f).toInt(); val h = (s * 0.8f).toInt()
    g.fillRoundRect((size - w) / 2, (size - h) / 2, w, h, w / 2, w / 2)
    g.color = Color.WHITE
    val r = (s * 0.16f).toInt()
    g.fillOval(size / 2 - r / 2, (size - h) / 2 + (s * 0.12f).toInt(), r, r)
    g.color = Theme.ACCENT.brighter()
    val d = maxOf(2, (s * 0.07f).toInt())
    for (i in 0 until 3) g.fillOval(size / 2 - d / 2, size / 2 + i * d * 2, d, d)
    g.dispose()
    return img
}
