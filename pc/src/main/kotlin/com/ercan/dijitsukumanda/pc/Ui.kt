package com.ercan.dijitsukumanda.pc

import java.awt.*
import java.awt.event.*
import java.awt.geom.RoundRectangle2D
import javax.swing.*
import javax.swing.border.EmptyBorder
import kotlin.math.abs
import kotlin.math.roundToInt

object Theme {
    val BG = Color(0x12, 0x14, 0x1A)
    val CARD = Color(0x23, 0x27, 0x31)
    val CARD_HOVER = Color(0x2D, 0x32, 0x3F)
    val ACCENT = Color(0x2F, 0x80, 0xED)
    val RED = Color(0xC6, 0x3B, 0x3B)
    val TEXT = Color(0xEC, 0xEF, 0xF4)
    val DIM = Color(0x9A, 0xA3, 0xB2)
    val FIELD = Color(0x1B, 0x1F, 0x27)

    val font: Font = Font("Segoe UI", Font.PLAIN, 14).let { if (it.family == "Dialog") Font(Font.DIALOG, Font.PLAIN, 14) else it }
    val symbolFont: Font = font.deriveFont(14.5f)

    fun install() {
        val d = UIManager.getDefaults()
        d["Panel.background"] = BG
        d["OptionPane.background"] = BG
        d["OptionPane.messageForeground"] = TEXT
        d["Label.foreground"] = TEXT
        d["Label.font"] = font
        d["TextField.font"] = font
        d["TextArea.font"] = font
        d["CheckBox.font"] = font
        d["Button.font"] = font
        d["List.font"] = font
        d["ScrollBar.width"] = 10
        d["ToolTip.background"] = CARD
        d["ToolTip.foreground"] = TEXT
    }
}

/** Yuvarlak köşeli koyu düğme. */
open class RButton(text: String, var bg: Color = Theme.CARD) : JButton(text) {
    var hover = false
    var pressed = false

    init {
        isContentAreaFilled = false
        isFocusPainted = false
        isBorderPainted = false
        isOpaque = false
        foreground = Theme.TEXT
        font = Theme.symbolFont
        cursor = Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)
        isFocusable = false // klavye kısayolları düğmeye değil kumandaya gitsin
        margin = Insets(6, 8, 6, 8)
        addMouseListener(object : MouseAdapter() {
            override fun mouseEntered(e: MouseEvent) { hover = true; repaint() }
            override fun mouseExited(e: MouseEvent) { hover = false; pressed = false; repaint() }
            override fun mousePressed(e: MouseEvent) { pressed = true; repaint() }
            override fun mouseReleased(e: MouseEvent) { pressed = false; repaint() }
        })
    }

    override fun paintComponent(g: Graphics) {
        val g2 = g.create() as Graphics2D
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        var c = bg
        if (hover) c = if (bg == Theme.CARD) Theme.CARD_HOVER else c.brighter()
        if (pressed) c = c.darker()
        g2.color = c
        g2.fill(RoundRectangle2D.Float(2f, 2f, width - 4f, height - 4f, 18f, 18f))
        g2.dispose()
        super.paintComponent(g)
    }

    override fun getPreferredSize(): Dimension {
        val d = super.getPreferredSize()
        return Dimension(d.width + 8, maxOf(d.height, 42))
    }
}

/**
 * TV tuşu gönderen düğme. repeat=true ise basılı tutulunca tekrar eder;
 * bırakınca bekleyen tekrarlar silinir, böylece TV'de "kendi kendine devam etme" olmaz.
 */
class KeyButton(text: String, code: Int, bg: Color = Theme.CARD, repeat: Boolean = false) : RButton(text, bg) {
    init {
        val timer = Timer(120) { if (!Tv.hasPendingKeys()) Tv.key(code) }
        timer.initialDelay = 450
        addMouseListener(object : MouseAdapter() {
            override fun mousePressed(e: MouseEvent) {
                if (!SwingUtilities.isLeftMouseButton(e)) return
                Tv.key(code)
                if (repeat) timer.restart()
            }
            override fun mouseReleased(e: MouseEvent) {
                if (repeat) { timer.stop(); Tv.clearPendingKeys() }
            }
        })
    }
}

/** Basılı tutulunca işlemi tekrar eden düğme (ses +/- için). */
class HoldButton(text: String, action: () -> Unit) : RButton(text) {
    init {
        val timer = Timer(130) { action() }
        timer.initialDelay = 400
        addMouseListener(object : MouseAdapter() {
            override fun mousePressed(e: MouseEvent) {
                if (!SwingUtilities.isLeftMouseButton(e)) return
                action(); timer.restart()
            }
            override fun mouseReleased(e: MouseEvent) { timer.stop() }
        })
    }
}

fun button(text: String, bg: Color = Theme.CARD, action: () -> Unit): RButton =
    RButton(text, bg).apply { addActionListener { action() } }

fun label(s: String) = JLabel(s).apply {
    foreground = Theme.ACCENT.brighter()
    font = Theme.font.deriveFont(Font.BOLD, 14f)
    border = EmptyBorder(12, 4, 4, 4)
    alignmentX = Component.LEFT_ALIGNMENT
}

/** Satır kaydırmalı açıklama metni. */
fun hint(s: String) = JTextArea(s).apply {
    isEditable = false
    lineWrap = true
    wrapStyleWord = true
    isOpaque = false
    foreground = Theme.DIM
    font = Theme.font.deriveFont(12.5f)
    border = EmptyBorder(4, 4, 4, 4)
    isFocusable = false
    alignmentX = Component.LEFT_ALIGNMENT
    // metin değişince sayfa aşağı kaymasın
    (caret as? javax.swing.text.DefaultCaret)?.updatePolicy = javax.swing.text.DefaultCaret.NEVER_UPDATE
}

fun field(text: String = "", cols: Int = 20) = JTextField(text, cols).apply {
    background = Theme.FIELD
    foreground = Theme.TEXT
    caretColor = Theme.TEXT
    border = BorderFactory.createCompoundBorder(
        BorderFactory.createLineBorder(Theme.CARD_HOVER, 1, true), EmptyBorder(6, 8, 6, 8)
    )
}

fun check(text: String, value: Boolean, onChange: (Boolean) -> Unit) = JCheckBox(text, value).apply {
    isOpaque = false
    foreground = Theme.TEXT
    isFocusable = false
    alignmentX = Component.LEFT_ALIGNMENT
    addActionListener { onChange(isSelected) }
}

/** Eşit genişlikte yan yana bileşenler. null = boşluk. */
fun row(vararg items: Component?, height: Int = 46): JPanel {
    val p = JPanel(GridLayout(1, items.size, 4, 0))
    p.isOpaque = false
    for (c in items) p.add(c ?: JPanel().apply { isOpaque = false })
    p.alignmentX = Component.LEFT_ALIGNMENT
    p.maximumSize = Dimension(Int.MAX_VALUE, height)
    p.preferredSize = Dimension(360, height)
    p.border = EmptyBorder(2, 0, 2, 0)
    return p
}

/** Dikey sütun paneli. */
fun column(): JPanel = object : JPanel(), Scrollable {
    override fun getPreferredScrollableViewportSize(): Dimension = preferredSize
    override fun getScrollableUnitIncrement(r: Rectangle, o: Int, d: Int) = 24
    override fun getScrollableBlockIncrement(r: Rectangle, o: Int, d: Int) = r.height - 40
    override fun getScrollableTracksViewportWidth() = true
    override fun getScrollableTracksViewportHeight() = false
}.apply {
    layout = BoxLayout(this, BoxLayout.Y_AXIS)
    background = Theme.BG
    border = EmptyBorder(8, 12, 12, 12)
}

fun scroll(c: JComponent) = JScrollPane(c).apply {
    border = null
    viewport.background = Theme.BG
    horizontalScrollBarPolicy = ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER
    verticalScrollBar.unitIncrement = 24
    verticalScrollBar.background = Theme.BG
}

/**
 * "-------" şeklinde ses çubuğu: tıklanan/sürüklenen noktaya göre ses doğrudan ayarlanır.
 * Fare tekerleği de sesi değiştirir.
 */
class VolumeBar : JComponent() {
    private var level = -1
    private var max = 15

    init {
        preferredSize = Dimension(360, 54)
        maximumSize = Dimension(Int.MAX_VALUE, 54)
        alignmentX = Component.LEFT_ALIGNMENT
        cursor = Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)
        toolTipText = "Tıkla ya da sürükle: ses o noktaya ayarlanır • Tekerlek: ses ±1"
        val m = object : MouseAdapter() {
            override fun mousePressed(e: MouseEvent) = pick(e.x)
            override fun mouseDragged(e: MouseEvent) = pick(e.x)
            override fun mouseWheelMoved(e: MouseWheelEvent) = Tv.volumeStep(if (e.wheelRotation < 0) 1 else -1)
        }
        addMouseListener(m); addMouseMotionListener(m); addMouseWheelListener(m)
        Tv.volumeListeners.add { v, mx -> set(v, mx) }
        set(Tv.volume, Tv.volumeMax)
    }

    fun set(v: Int, mx: Int) { level = v; max = mx; repaint() }

    private val left = 46
    private val right = 14

    private fun pick(x: Int) {
        val w = width - left - right
        if (w <= 0) return
        val v = (((x - left).toFloat() / w) * max).roundToInt().coerceIn(0, max)
        if (v != level) Tv.setVolume(v)
    }

    override fun paintComponent(g: Graphics) {
        val g2 = g as Graphics2D
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g2.color = Theme.CARD
        g2.fillRoundRect(2, 2, width - 4, height - 4, 18, 18)
        g2.font = Theme.symbolFont.deriveFont(Font.BOLD, 14f)
        g2.color = Theme.TEXT
        g2.drawString(if (level < 0) "?" else level.toString(), 14, height / 2 + 5)
        val w = width - left - right
        val segs = max.coerceIn(1, 100)
        val gap = 3f
        val sw = (w - gap * (segs - 1)) / segs
        val h = 14
        val y = height / 2 - h / 2
        for (i in 0 until segs) {
            val x = left + i * (sw + gap)
            g2.color = if (level > i) Theme.ACCENT else Color(0x3A, 0x40, 0x4E)
            g2.fillRoundRect(x.toInt(), y, maxOf(2, sw.toInt()), h, 4, 4)
        }
    }
}

/**
 * Fareyle touchpad: sürükle = yön tuşları, sol tık = OK, sağ tık = Geri,
 * tekerlek = yukarı/aşağı, orta tık = Ana sayfa.
 */
class TouchPad : JComponent() {
    private var lastX = 0
    private var lastY = 0
    private var accX = 0
    private var accY = 0
    private var moved = false
    private val step = 45

    init {
        preferredSize = Dimension(360, 380)
        cursor = Cursor.getPredefinedCursor(Cursor.CROSSHAIR_CURSOR)
        val m = object : MouseAdapter() {
            override fun mousePressed(e: MouseEvent) {
                lastX = e.x; lastY = e.y; accX = 0; accY = 0; moved = false
            }
            override fun mouseDragged(e: MouseEvent) {
                accX += e.x - lastX; accY += e.y - lastY
                lastX = e.x; lastY = e.y
                if (abs(accX) > step || abs(accY) > step) {
                    moved = true
                    if (abs(accX) > abs(accY)) Tv.key(if (accX > 0) Keys.RIGHT else Keys.LEFT)
                    else Tv.key(if (accY > 0) Keys.DOWN else Keys.UP)
                    accX = 0; accY = 0
                }
            }
            override fun mouseReleased(e: MouseEvent) {
                if (moved) { Tv.clearPendingKeys(); return }
                when {
                    SwingUtilities.isLeftMouseButton(e) -> Tv.key(Keys.OK)
                    SwingUtilities.isRightMouseButton(e) -> Tv.key(Keys.BACK)
                    SwingUtilities.isMiddleMouseButton(e) -> Tv.key(Keys.HOME)
                }
            }
            override fun mouseWheelMoved(e: MouseWheelEvent) {
                if (!Tv.hasPendingKeys()) Tv.key(if (e.wheelRotation < 0) Keys.UP else Keys.DOWN)
            }
        }
        addMouseListener(m); addMouseMotionListener(m); addMouseWheelListener(m)
    }

    override fun paintComponent(g: Graphics) {
        val g2 = g as Graphics2D
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g2.color = Theme.CARD
        g2.fillRoundRect(0, 0, width, height, 28, 28)
        g2.color = Theme.DIM
        g2.font = Theme.font.deriveFont(16f)
        val lines = listOf("Touchpad", "", "Sürükle: yön tuşları", "Sol tık: OK  •  Sağ tık: Geri", "Tekerlek: yukarı/aşağı  •  Orta tık: Ana sayfa")
        var y = height / 2 - lines.size * 11
        for (l in lines) {
            val fw = g2.fontMetrics.stringWidth(l)
            g2.drawString(l, (width - fw) / 2, y)
            y += 24
            g2.font = Theme.font.deriveFont(13f)
        }
    }
}
