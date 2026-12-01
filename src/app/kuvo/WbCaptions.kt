package app.kuvo

import kotlin.math.max
import kotlin.math.min

/** One Wordbeat template, exactly as listed in the Wordbeat tool. */
data class WbRow(
    val pack: String, val name: String, val font: String, val eng: String,
    val text: Int, val act: Int, val upper: Boolean, val per: Int, val size: Float, val weight: Int,
    val depth: Float, val enter: String, val tex: String,
)

enum class WbEnter { None, Pop, Bounce, SlideUp, SlideDown, SlideLeft, Zoom, Shake, Fade, Flip, Rotate, Glitch, Float, Drop, Slam, Swing, Rise }
enum class WbBox { None, Active, All }

/** How one template behaves. Built from the Wordbeat engine code of the template. */
data class WbProfile(
    val enter: WbEnter = WbEnter.Pop,
    val actScale: Float = 1f,
    val actFill: Boolean = true,
    val box: WbBox = WbBox.None,
    val boxColor: Int? = null,          // null = use the template's active colour
    val boxText: Int? = null,           // text colour on the box (null = white or black by contrast)
    val glow: Boolean = false,
    val stroke: Float = 0.12f,          // outline as a fraction of the font size
    val strokeColor: Int = 0xFF000000.toInt(),
    val hardShadow: Int? = null,        // solid offset shadow colour
    val oneWord: Boolean = false,
    val activeWhite: Boolean = false,   // neon: active word turns white
    val rainbow: Boolean = false,       // cycle template colours per word
)

object WbCaptions {
    val all: List<WbRow> get() = WbData.rows
    val packs: List<String> by lazy { all.map { it.pack }.distinct() }
    fun pack(name: String) = all.filter { it.pack == name }
    fun find(pack: String, name: String) = all.firstOrNull { it.pack == pack && it.name == name }
    fun key(r: WbRow) = r.pack + "/" + r.name

    private const val BLACK = 0xFF000000.toInt()
    private const val WHITE = 0xFFFFFFFF.toInt()

    fun profile(r: WbRow): WbProfile = when (r.pack) {
        "Viral creators", "Creator looks" -> when (r.eng) {
            "box" -> WbProfile(WbEnter.Pop, box = WbBox.Active, actFill = false, stroke = 0f, boxText = WHITE)
            "neon" -> WbProfile(WbEnter.Fade, glow = true, activeWhite = true, stroke = 0f)
            "scale" -> WbProfile(WbEnter.Fade, stroke = 0f)
            "bounce" -> WbProfile(WbEnter.Bounce)
            "pop" -> WbProfile(WbEnter.Pop, actScale = 1.06f)
            "wipe" -> WbProfile(WbEnter.Fade, actFill = true, stroke = 0.04f)
            else -> WbProfile(WbEnter.None, actScale = 1.1f)             // hl
        }
        "Desi pack" -> when (r.eng) {
            "truck" -> WbProfile(WbEnter.Pop, stroke = 0.14f, strokeColor = 0xFF1A0A00.toInt(), hardShadow = 0xFFE11D48.toInt(), rainbow = true, actFill = false)
            "gold" -> WbProfile(WbEnter.Fade, stroke = 0.05f, strokeColor = 0xFF3A2203.toInt(), glow = true, actFill = false)
            "ramzan" -> WbProfile(WbEnter.Fade, glow = true, stroke = 0f, activeWhite = true)
            "pak" -> WbProfile(WbEnter.Pop, box = WbBox.Active, boxColor = 0xFF15803D.toInt(), boxText = WHITE, stroke = 0.12f, strokeColor = 0xFF064E2B.toInt(), actFill = false)
            "cricket" -> WbProfile(WbEnter.SlideLeft, actScale = 1.08f, stroke = 0.16f, strokeColor = 0xFF0B3D1E.toInt())
            "mehndi" -> WbProfile(WbEnter.Fade, stroke = 0.035f, strokeColor = 0xFF5C2A0A.toInt())
            "filmy" -> WbProfile(WbEnter.Pop, actScale = 1.1f, stroke = 0.18f, strokeColor = 0xFF7F0F2E.toInt(), hardShadow = 0xFFE11D48.toInt(), actFill = false)
            "shayari" -> WbProfile(WbEnter.Fade, stroke = 0f)
            "neon" -> WbProfile(WbEnter.Fade, glow = true, stroke = 0f, activeWhite = true)
            "bazaar" -> WbProfile(WbEnter.SlideUp, actScale = 1.06f, box = WbBox.All, boxText = WHITE, stroke = 0f, rainbow = true)
            "naat" -> WbProfile(WbEnter.Fade, glow = true, stroke = 0f)
            "news" -> WbProfile(WbEnter.None, box = WbBox.All, boxColor = 0xE6141418.toInt(), boxText = WHITE, stroke = 0f)
            "dhaba" -> WbProfile(WbEnter.Fade, glow = true, stroke = 0f, actFill = false)
            "bridal" -> WbProfile(WbEnter.Fade, stroke = 0f)
            "chai" -> WbProfile(WbEnter.SlideUp, stroke = 0.06f, strokeColor = 0xFF3B1F0A.toInt())
            else -> WbProfile(WbEnter.SlideLeft, actScale = 1.08f, stroke = 0.14f, strokeColor = 0xFF3A1D00.toInt())
        }
        "Motion pack" -> when (r.eng) {
            "shake" -> WbProfile(WbEnter.Shake)
            "zoom", "flash" -> WbProfile(WbEnter.Zoom)
            "single" -> WbProfile(WbEnter.Pop, oneWord = true, actFill = false)
            "typew", "fade", "blurin", "hand", "spot" -> WbProfile(WbEnter.Fade, stroke = if (r.eng == "typew") 0f else 0.06f)
            "up" -> WbProfile(WbEnter.SlideUp)
            "down" -> WbProfile(WbEnter.SlideDown)
            "flip" -> WbProfile(WbEnter.Flip)
            "rot", "tilt" -> WbProfile(WbEnter.Rotate)
            "glitch", "vhs" -> WbProfile(WbEnter.Glitch, hardShadow = 0xFF22D3EE.toInt())
            "float", "wave" -> WbProfile(WbEnter.Float)
            "under" -> WbProfile(WbEnter.SlideUp, stroke = 0.06f)
            "paper", "pill" -> WbProfile(WbEnter.Pop, box = WbBox.All, boxColor = WHITE, boxText = BLACK, stroke = 0f)
            "boxh" -> WbProfile(WbEnter.Pop, box = WbBox.Active, stroke = 0f, actFill = false, boxText = WHITE)
            "bounce2", "pulse", "hype", "spark", "three" -> WbProfile(WbEnter.Bounce)
            "fire", "holo" -> WbProfile(WbEnter.Rise, glow = true)
            "graff" -> WbProfile(WbEnter.Slam, stroke = 0.16f)
            else -> WbProfile(WbEnter.Pop)
        }
        "Platform" -> when (r.eng) {
            "ks" -> WbProfile(WbEnter.Zoom, actScale = 1.2f)
            "kb" -> WbProfile(WbEnter.None, box = WbBox.Active, actFill = false, stroke = 0f, boxText = WHITE)
            "kbo" -> WbProfile(WbEnter.Bounce)
            "kc" -> WbProfile(WbEnter.None)
            "scr", "mask" -> WbProfile(WbEnter.Fade, stroke = 0.04f)
            "sl" -> WbProfile(WbEnter.SlideLeft)
            "fcard" -> WbProfile(WbEnter.Flip)
            "fup" -> WbProfile(WbEnter.Flip, box = WbBox.All, boxColor = 0xFF1A1A1A.toInt(), boxText = WHITE, stroke = 0f)
            "np" -> WbProfile(WbEnter.Fade, glow = true, stroke = 0f, activeWhite = true)
            "flash" -> WbProfile(WbEnter.Pop, stroke = 0.2f)
            "pb" -> WbProfile(WbEnter.Drop, oneWord = true, stroke = 0.15f)
            "tape" -> WbProfile(WbEnter.None, box = WbBox.Active, boxText = BLACK, actFill = false)
            "glass" -> WbProfile(WbEnter.Fade, box = WbBox.All, boxColor = 0x38FFFFFF, boxText = WHITE, stroke = 0f)
            "pix" -> WbProfile(WbEnter.None, stroke = 0.1f, strokeColor = 0xFF0A2A00.toInt(), hardShadow = 0xFF2D6A00.toInt())
            "sq" -> WbProfile(WbEnter.Bounce)
            "retro" -> WbProfile(WbEnter.None, stroke = 0.14f, hardShadow = BLACK)
            else -> WbProfile(WbEnter.Fade, box = WbBox.All, boxColor = WHITE, boxText = BLACK, stroke = 0f)    // quote
        }
        "Repo looks" -> when (r.eng) {
            "aarit" -> WbProfile(WbEnter.Zoom)
            "alert" -> WbProfile(WbEnter.Shake, hardShadow = BLACK)
            "apple", "soft", "love" -> WbProfile(WbEnter.Fade, stroke = 0f, glow = r.eng == "love")
            "banger", "impact" -> WbProfile(WbEnter.Slam, stroke = 0.16f)
            "flick" -> WbProfile(WbEnter.Glitch)
            "gaming" -> WbProfile(WbEnter.Fade, glow = true, stroke = 0f, activeWhite = true)
            "goldt" -> WbProfile(WbEnter.Fade, stroke = 0.06f, strokeColor = 0xFF3A2203.toInt(), glow = true)
            "grape" -> WbProfile(WbEnter.Pop, box = WbBox.All, boxColor = 0xFF7C3AED.toInt(), boxText = WHITE, stroke = 0f)
            "hiphop" -> WbProfile(WbEnter.Pop, rainbow = true, actFill = false)
            "hustle" -> WbProfile(WbEnter.SlideLeft)
            "news" -> WbProfile(WbEnter.None, box = WbBox.All, boxColor = 0xE6141418.toInt(), boxText = WHITE, stroke = 0f)
            else -> WbProfile(WbEnter.Pop)
        }
        "3D Master" -> WbProfile(
            enter = when (r.enter) {
                "rise" -> WbEnter.Rise; "drop" -> WbEnter.Drop; "slam" -> WbEnter.Slam; "flip" -> WbEnter.Flip
                "zoom" -> WbEnter.Zoom; "swing" -> WbEnter.Swing; else -> WbEnter.Pop
            }, actFill = false, stroke = 0.04f, strokeColor = WHITE,
        )
        else -> when (r.eng) {                                              // hand made styles
            "neon" -> WbProfile(WbEnter.Fade, glow = true, stroke = 0f, activeWhite = true)
            "pop" -> WbProfile(WbEnter.Bounce, actScale = 1.06f)
            else -> WbProfile(WbEnter.Pop, actScale = 1.05f)
        }
    }

    /** Google Fonts name and the heaviest weight it really has. */
    private fun gfont(key: String): Pair<String, Int> = when (key) {
        "anton" -> "Anton" to 400; "mont" -> "Montserrat" to 900; "bangers" -> "Bangers" to 400; "pop" -> "Poppins" to 800
        "puffy" -> "Lilita One" to 400; "script" -> "Dancing Script" to 700; "hand" -> "Kalam" to 700; "lora" -> "Lora" to 700
        "mono" -> "Space Mono" to 700; "open" -> "Open Sans" to 800; "oswald" -> "Oswald" to 700; "bungee" -> "Bungee" to 400
        "lucky" -> "Luckiest Guy" to 400; "cinzel" -> "Cinzel" to 900; "alfa" -> "Alfa Slab One" to 400
        "playfair" -> "Playfair Display" to 900; "inter" -> "Inter" to 900; "exo" -> "Exo 2" to 900; "saira" -> "Saira" to 900
        "orbitron" -> "Orbitron" to 900; "lato" -> "Lato" to 900; else -> "Montserrat" to 800
    }

    fun fontXml(r: WbRow): String {
        val (name, top) = gfont(r.font)
        return "googlefonts?name=${name.replace(' ', '+')}&weight=${min(r.weight, top)}"
    }

    private val rainbowColors = intArrayOf(0xFFFFD400.toInt(), 0xFFFF2D55.toInt(), 0xFF22C55E.toInt(), 0xFF38BDF8.toInt(), 0xFFF472B6.toInt())

    private fun s(v: Float) = MotionPlanner.v2(v, v)

    private fun enterTracks(e: WbEnter, len: Int, x: Float, y: Float, fp: Float): Map<String, List<Key>> {
        fun k(vararg ks: Triple<Int, String, String?>) = MotionPlanner.keys(len, *ks)
        fun p(dx: Float, dy: Float) = MotionPlanner.v3(x + dx, y + dy)
        val fadeIn = "opacity" to k(Triple(0, "0.0000", null), Triple(90, "1.0000", Ease.OUT))
        return when (e) {
            WbEnter.None -> mapOf(fadeIn)
            WbEnter.Pop -> mapOf("scale" to k(Triple(0, s(0.7f), null), Triple(150, s(1.08f), Ease.BACK), Triple(260, s(1f), Ease.OUT)), fadeIn)
            WbEnter.Bounce -> mapOf("scale" to k(Triple(0, s(0.4f), null), Triple(150, s(1.25f), Ease.OUT), Triple(250, s(0.93f), Ease.INOUT), Triple(340, s(1.04f), Ease.INOUT), Triple(420, s(1f), Ease.OUT)), fadeIn)
            WbEnter.SlideUp -> mapOf("location" to k(Triple(0, p(0f, fp * 0.5f), null), Triple(280, p(0f, 0f), Ease.OUT)), fadeIn)
            WbEnter.SlideDown -> mapOf("location" to k(Triple(0, p(0f, -fp * 0.5f), null), Triple(280, p(0f, 0f), Ease.OUT)), fadeIn)
            WbEnter.SlideLeft -> mapOf("location" to k(Triple(0, p(-fp * 0.8f, 0f), null), Triple(280, p(0f, 0f), Ease.OUT)), fadeIn)
            WbEnter.Zoom -> mapOf("scale" to k(Triple(0, s(1.7f), null), Triple(230, s(1f), Ease.OUT)), fadeIn)
            WbEnter.Shake -> mapOf("rotation" to k(Triple(0, "0.0000", null), Triple(60, "5.0000", Ease.OUT), Triple(120, "-5.0000", Ease.INOUT), Triple(180, "3.0000", Ease.INOUT), Triple(240, "0.0000", Ease.OUT)), fadeIn)
            WbEnter.Fade -> mapOf("opacity" to k(Triple(0, "0.0000", null), Triple(320, "1.0000", Ease.OUT)))
            WbEnter.Flip -> mapOf("scale" to k(Triple(0, MotionPlanner.v2(0.05f, 1f), null), Triple(260, MotionPlanner.v2(1f, 1f), Ease.OUT)), fadeIn)
            WbEnter.Rotate -> mapOf("rotation" to k(Triple(0, "-16.0000", null), Triple(300, "0.0000", Ease.BACK)), "scale" to k(Triple(0, s(0.6f), null), Triple(260, s(1f), Ease.OUT)), fadeIn)
            WbEnter.Glitch -> mapOf("location" to k(Triple(0, p(fp * 0.2f, 0f), null), Triple(50, p(-fp * 0.15f, fp * 0.04f), null), Triple(100, p(fp * 0.08f, 0f), null), Triple(160, p(0f, 0f), Ease.OUT)), "opacity" to k(Triple(0, "0.0000", null), Triple(40, "1.0000", null)))
            WbEnter.Float -> mapOf("location" to k(Triple(0, p(0f, fp * 0.3f), null), Triple(300, p(0f, 0f), Ease.OUT), Triple(900, p(0f, -fp * 0.05f), Ease.INOUT)), fadeIn)
            WbEnter.Drop -> mapOf("location" to k(Triple(0, p(0f, -fp * 0.9f), null), Triple(300, p(0f, 0f), Ease.BACK)), fadeIn)
            WbEnter.Slam -> mapOf("scale" to k(Triple(0, s(2.2f), null), Triple(140, s(0.95f), Ease.OUT), Triple(220, s(1f), Ease.OUT)), fadeIn)
            WbEnter.Swing -> mapOf("rotation" to k(Triple(0, "10.0000", null), Triple(320, "0.0000", Ease.BACK)), "scale" to k(Triple(0, s(0.7f), null), Triple(250, s(1f), Ease.OUT)), fadeIn)
            WbEnter.Rise -> mapOf("location" to k(Triple(0, p(0f, fp * 0.45f), null), Triple(300, p(0f, 0f), Ease.OUT)), "scale" to k(Triple(0, s(0.8f), null), Triple(300, s(1f), Ease.OUT)), fadeIn)
        }
    }

    private fun lerpColor(c: Int, to: Int, k: Float): Int {
        fun ch(sh: Int) = (((c shr sh) and 255) * (1 - k) + ((to shr sh) and 255) * k).toInt().coerceIn(0, 255)
        return (0xFF shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }

    private fun charW(ch: Char, bold: Boolean): Float = when {
        ch == ' ' -> 0.28f
        ch.code > 0x590 -> 0.62f                        // Arabic, Devanagari: wide average
        ch in "iljtfI.,;:'!|" -> 0.30f
        ch in "mwMW@" -> 0.9f
        ch.isUpperCase() -> if (bold) 0.68f else 0.64f
        else -> if (bold) 0.56f else 0.52f
    }

    private fun wordW(t: String, fp: Float, bold: Boolean) = t.sumOf { charW(it, bold).toDouble() }.toFloat() * fp + fp * 0.06f * t.length

    /** Groups words the way Wordbeat does: [per] words, a sentence end always starts a new screen. */
    private fun groups(words: List<WordT>, per: Int): List<List<WordT>> {
        val out = ArrayList<List<WordT>>()
        var cur = ArrayList<WordT>()
        for (w in words) {
            cur += w
            val end = w.text.trimEnd().lastOrNull() in setOf('.', '!', '?', '…', '۔', '؟', '।')
            if (cur.size >= per || end) { out += cur; cur = ArrayList() }
        }
        if (cur.isNotEmpty()) out += cur
        return out
    }

    /** Specs for a whole caption track in the given Wordbeat template. Z order is bottom to top. */
    fun specs(row: WbRow, words: List<WordT>, width: Int, height: Int, totalMs: Int, yFraction: Float = 0.78f): List<Spec> {
        val prof = profile(row)
        val m = min(width, height).toFloat()
        val is3d = row.pack == "3D Master"
        var fp = row.size * m * (if (prof.oneWord) 1.5f else 1f)
        if (fp < m * 0.05f) fp = m * 0.05f
        val font = fontXml(row)
        val bold = row.weight >= 700
        val per = if (prof.oneWord) 1 else max(1, row.per)
        val gs = groups(words, per)
        val out = ArrayList<Spec>()
        val maxLine = width * 0.9f
        gs.forEachIndexed { gi, g ->
            val texts = g.map { if (row.upper) it.text.trim().uppercase() else it.text.trim() }
            val ws = texts.map { wordW(it, fp, bold) }
            val gap = fp * 0.28f
            val total = ws.sum() + gap * (g.size - 1)
            // one line when it fits, else two balanced lines
            val lines: List<IntRange> = if (total <= maxLine || g.size < 2) listOf(g.indices) else {
                var best = 1; var bestDiff = Float.MAX_VALUE
                for (cut in 1 until g.size) { val a = ws.subList(0, cut).sum(); val b = ws.subList(cut, g.size).sum(); if (kotlin.math.abs(a - b) < bestDiff) { bestDiff = kotlin.math.abs(a - b); best = cut } }
                listOf(0 until best, best until g.size)
            }
            val gStart = max(0, g.first().startMs - 40)
            val next = gs.getOrNull(gi + 1)?.first()?.startMs ?: Int.MAX_VALUE
            val gEnd = min(totalMs, min(max(g.last().endMs + 300, gStart + 500), next))
            if (gEnd - gStart < 200) return@forEachIndexed
            val lineH = fp * 1.18f
            val top = height * yFraction - (lines.size - 1) * lineH / 2f
            lines.forEachIndexed { li, range ->
                val lw = range.sumOf { ws[it].toDouble() }.toFloat() + gap * (range.count() - 1)
                var cx = width / 2f - lw / 2f
                val y = top + li * lineH
                for (i in range) {
                    val x = cx + ws[i] / 2f
                    cx += ws[i] + gap
                    val w = g[i]
                    val wStart = if (prof.oneWord) max(gStart, w.startMs - 40) else max(gStart, w.startMs - 30)
                    val wEnd = if (prof.oneWord) min(gEnd, max(w.endMs + 200, wStart + 400)) else gEnd
                    if (wEnd - wStart < 120) continue
                    val len = wEnd - wStart
                    val base = if (prof.rainbow) rainbowColors[(gi + i) % rainbowColors.size] else row.text
                    val faceBase = if (is3d) row.act else base
                    val tr = enterTracks(prof.enter, len, x, y, fp)
                    val ts = fp / 3f
                    val boxPad = fp * 0.22f
                    val bw = ws[i] + boxPad * 2f
                    val bh = fp * 1.12f
                    if (prof.box == WbBox.All) {
                        val bc = prof.boxColor ?: if (prof.rainbow) rainbowColors[(gi + i) % rainbowColors.size] else row.act
                        out += Spec("shape", "Kuvo Box", wStart, wEnd, x, y, bc, ".roundrect", w = bw, h = bh, cornerRadius = fp * 0.18f, tracks = tr)
                    }
                    if (prof.glow) {
                        out += Spec("text", "Kuvo Glow", wStart, wEnd, x, y, row.act, text = texts[i], textSize = ts * 1.0f, font = font,
                            tracks = tr.filterKeys { it != "opacity" } + ("opacity" to MotionPlanner.keys(len, Triple(0, "0.0000", null), Triple(200, "0.5500", Ease.OUT))),
                            outlineColor = row.act, outlineSize = max(2, (fp * 0.22f).toInt() / 3))
                    }
                    if (is3d) {
                        // real 3D: handled on the word layer below with the AbsentMotion extrude effect
                    } else if (prof.hardShadow != null) {
                        out += Spec("text", "Kuvo Shadow", wStart, wEnd, x + fp * 0.05f, y + fp * 0.05f, prof.hardShadow, text = texts[i], textSize = ts, font = font,
                            tracks = Wb3d.shifted(tr, fp * 0.05f, fp * 0.05f))
                    }
                    val strokePx = if (prof.stroke > 0f) max(1, (fp * prof.stroke / 3f).toInt() * 2) else 0
                    out += Spec("text", "Kuvo Word", wStart, wEnd, x, y, faceBase, text = texts[i], textSize = ts, font = font, tracks = tr,
                        outlineColor = if (strokePx > 0) prof.strokeColor else null, outlineSize = strokePx,
                        effects = if (is3d) listOf(Models3D.extrude(row.act, row.depth.coerceAtLeast(0.2f), -8f, -14f, len)) else emptyList())
                    // active word: colour change / box / pulse lasts only while the word is spoken
                    if (!prof.oneWord && !is3d) {
                        val aStart = max(wStart, w.startMs)
                        val aEnd = min(wEnd, max(w.endMs, aStart + 150))
                        if (aEnd - aStart >= 100) {
                            val alen = aEnd - aStart
                            if (prof.box == WbBox.Active) {
                                val bc = prof.boxColor ?: row.act
                                out += Spec("shape", "Kuvo Active Box", aStart, aEnd, x, y, bc, ".roundrect", w = bw, h = bh, cornerRadius = fp * 0.18f,
                                    tracks = mapOf("scale" to MotionPlanner.keys(alen, Triple(0, s(0.8f), null), Triple(120, s(1f), Ease.BACK))))
                            }
                            val face = when {
                                prof.activeWhite -> WHITE
                                prof.box == WbBox.Active -> prof.boxText ?: WHITE
                                prof.box == WbBox.All -> prof.boxText ?: WHITE
                                prof.actFill -> row.act
                                else -> faceBase
                            }
                            if (face != faceBase || prof.actScale != 1f) {
                                val sc = prof.actScale
                                val atr = if (sc != 1f) mapOf("scale" to MotionPlanner.keys(alen, Triple(0, s(1f), null), Triple(100, s(sc), Ease.OUT)))
                                          else emptyMap()
                                out += Spec("text", "Kuvo Active", aStart, aEnd, x, y, face, text = texts[i], textSize = ts, font = font, tracks = atr,
                                    outlineColor = if (strokePx > 0 && prof.box != WbBox.Active) prof.strokeColor else null, outlineSize = if (prof.box != WbBox.Active) strokePx else 0)
                            }
                        }
                    }
                }
            }
        }
        return out
    }
}

internal object Wb3d {
    fun shifted(t: Map<String, List<Key>>, dx: Float, dy: Float): Map<String, List<Key>> =
        t.mapValues { (name, ks) -> if (name != "location") ks else ks.map { k ->
            val p = k.v.split(',').map { it.toFloat() }
            k.copy(v = MotionPlanner.v3(p[0] + dx, p[1] + dy))
        } }
}
