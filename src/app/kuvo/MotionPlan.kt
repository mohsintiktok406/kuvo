package app.kuvo

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** One keyframe. [t] is 0..1 of the layer's own length (AbsentMotion's keyframe time), [e] is the easing INTO this key. */
data class Key(val t: Float, val v: String, val e: String? = null)

/** A graphic the planner wants on the timeline. The app turns it into a real layer. */
data class Spec(
    val kind: String,                 // "text" or "shape"
    val label: String,
    val startMs: Int,
    val endMs: Int,
    val x: Float,
    val y: Float,
    val color: Int,
    val shape: String = ".rect",      // .rect .roundrect .circle
    val w: Float = 0f,
    val h: Float = 0f,
    val text: String = "",
    val textSize: Float = 0f,         // same unit as AbsentMotion captions (pixels / 3)
    val tracks: Map<String, List<Key>> = emptyMap(),   // scale, location, opacity, rotation, tilt
    val outlineColor: Int? = null,
    val outlineSize: Int = 0,
    val cornerRadius: Float = 0f,
    val font: String? = null,                          // AbsentMotion font string, null = caption default
    val effects: List<FxSpec> = emptyList(),           // real AbsentMotion effects (3D extrude, cube, bevel ...)
    val shapeProps: Map<String, String> = emptyMap(),  // extra shape properties, e.g. sideCount, pointCount, outerRadius
)

/** One AbsentMotion effect on a layer. [values] are name -> (type, value); [keys] animate a float/angle parameter. */
data class FxSpec(
    val id: String,
    val values: Map<String, Pair<String, String>> = emptyMap(),
    val keys: Map<String, List<Key>> = emptyMap(),
)

data class WordT(val text: String, val startMs: Int, val endMs: Int)

data class MotionInput(
    val durationMs: Int,
    val width: Int,
    val height: Int,
    val beats: List<Int> = emptyList(),
    val words: List<WordT> = emptyList(),
)

enum class MotionStyle(
    val title: String, val accent: Int, val accent2: Int, val pulse: Float, val ringEvery: Int,
    val flashEvery: Int, val keywordGapMs: Int, val lineOnGaps: Boolean,
) {
    Punchy("Punchy", 0xFFFFE14D.toInt(), 0xFFFF4D6D.toInt(), 0.06f, 2, 8, 1800, true),
    Clean("Clean", 0xFFFFFFFF.toInt(), 0xFF2EE6C5.toInt(), 0.03f, 0, 0, 2600, false),
    Neon("Neon", 0xFF00E5FF.toInt(), 0xFFFF2E93.toInt(), 0.05f, 2, 4, 2000, true),
    Cinematic("Cinematic", 0xFFE8D8B0.toInt(), 0xFFB08D57.toInt(), 0.02f, 0, 0, 3200, true),
    Desi("Desi", 0xFFF2B531.toInt(), 0xFF0E7C5A.toInt(), 0.05f, 4, 8, 2200, true),
}

data class MotionPlan(val specs: List<Spec>, val pulseBeats: List<Int>, val notes: List<String>)

object Ease {
    const val OUT = "cubicBezier 0.16 1 0.3 1"
    const val IN = "cubicBezier 0.7 0 0.84 0"
    const val INOUT = "cubicBezier 0.65 0 0.35 1"
    const val BACK = "cubicBezier 0.34 1.56 0.64 1"
}

object MotionPlanner {
    private val stop = setOf("about", "after", "again", "being", "could", "every", "their", "there", "these", "those",
        "which", "while", "would", "other", "where", "still", "kyunke", "lekin", "magar", "bohat", "abhi", "wahan", "yahan",
        "jaise", "taake", "yaani", "aisa", "aise", "kitna", "kitni", "mujhe", "tumhein", "humein", "unhein")

    fun f(v: Float) = String.format(java.util.Locale.US, "%.4f", v)
    fun v2(a: Float, b: Float) = "${f(a)},${f(b)}"
    fun v3(a: Float, b: Float) = "${f(a)},${f(b)},0.0000"

    /** Keys from (ms, value, easing) triples inside a layer that lasts [durMs]. */
    fun keys(durMs: Int, vararg k: Triple<Int, String, String?>): List<Key> {
        val d = max(1, durMs).toFloat()
        var last = -1f
        return k.map { (ms, v, e) ->
            var t = (ms / d).coerceIn(0f, 1f)
            if (t <= last) t = min(1f, last + 0.0001f)
            last = t
            Key(t, v, e)
        }
    }

    fun luminance(argb: Int): Float {
        val r = (argb shr 16 and 255) / 255f; val g = (argb shr 8 and 255) / 255f; val b = (argb and 255) / 255f
        return 0.2126f * r + 0.7152f * g + 0.0722f * b
    }
    fun inkFor(bg: Int) = if (luminance(bg) > 0.55f) 0xFF111111.toInt() else 0xFFFFFFFF.toInt()

    /** Scale keys for the main clip: a short push on each chosen beat. Times are relative to the clip. */
    fun pulseKeys(beatsMs: List<Int>, clipStartMs: Int, clipEndMs: Int, amount: Float, minGapMs: Int = 360): List<Key> {
        val len = max(1, clipEndMs - clipStartMs)
        val hits = ArrayList<Int>()
        for (b in beatsMs.sorted()) {
            if (b < clipStartMs || b > clipEndMs - 120) continue
            if (hits.isEmpty() || b - hits.last() >= minGapMs) hits += b
        }
        val out = ArrayList<Key>()
        fun add(ms: Int, s: Float, e: String?) {
            val t = ((ms - clipStartMs) / len.toFloat()).coerceIn(0f, 1f)
            if (out.isNotEmpty() && t <= out.last().t) return
            out += Key(t, v2(s, s), e)
        }
        add(clipStartMs, 1f, null)
        for (b in hits) {
            add(max(clipStartMs, b - 20), 1f, Ease.INOUT)
            add(b + 70, 1f + amount, Ease.OUT)
            add(b + 330, 1f, Ease.INOUT)
        }
        add(clipEndMs, 1f, Ease.INOUT)
        return out
    }

    fun plan(input: MotionInput, style: MotionStyle): MotionPlan {
        val w = input.width.toFloat(); val h = input.height.toFloat(); val m = min(w, h)
        val dur = input.durationMs
        val notes = ArrayList<String>()
        val beats = input.beats.sorted().fold(ArrayList<Int>()) { acc, b -> if (b in 0 until dur && (acc.isEmpty() || b - acc.last() >= 250)) acc += b; acc }
        val specs = ArrayList<Spec>()
        val budget = max(10, (dur / 1000f * 2.4f).roundToInt())

        // 1. keyword pops (highest priority)
        val keywordSpecs = ArrayList<Spec>()
        var lastPop = -style.keywordGapMs
        var sentenceStart = true
        var prevEnd = 0
        for ((i, wd) in input.words.withIndex()) {
            val clean = wd.text.trim().trim('.', ',', '!', '?', '"', '\'', ':', ';', '…')
            val pause = wd.startMs - prevEnd
            val first = sentenceStart || pause >= 350
            sentenceStart = wd.text.trimEnd().lastOrNull() in setOf('.', '!', '?', '…')
            prevEnd = wd.endMs
            val numeric = clean.isNotEmpty() && clean.all { it.isDigit() || it == '%' || it == '$' }
            val strong = numeric || (clean.length >= 5 && clean.lowercase() !in stop && clean.all { it.isLetterOrDigit() })
            if (!strong || !first && !numeric && clean.length < 7) continue
            if (wd.startMs - lastPop < style.keywordGapMs) continue
            val shown = clean.uppercase()
            val start = max(0, wd.startMs - 60)
            val end = min(dur, max(start + 900, wd.endMs + 500)).coerceAtMost(start + 1900)
            if (end - start < 500) continue
            val px = 0.085f * m
            val tw = shown.length * px * 0.62f
            val cw = min(tw + px * 1.1f, w * 0.9f)
            val cx = w / 2f
            val cy = h * (if ((keywordSpecs.size / 2) % 2 == 0) 0.2f else 0.3f)
            val len = end - start
            val pop = keys(len,
                Triple(0, v2(0.4f, 0.4f), null), Triple(240, v2(1.12f, 1.12f), Ease.BACK), Triple(400, v2(1f, 1f), Ease.OUT),
                Triple(len - 220, v2(1f, 1f), null), Triple(len, v2(0.9f, 0.9f), Ease.IN))
            val fade = keys(len, Triple(0, "0.0000", null), Triple(120, "1.0000", Ease.OUT), Triple(len - 200, "1.0000", null), Triple(len, "0.0000", Ease.IN))
            val tr = mapOf("scale" to pop, "opacity" to fade)
            val chip = style.accent
            keywordSpecs += Spec("shape", "Kuvo Chip", start, end, cx, cy, chip, ".roundrect", w = cw, h = px * 1.55f, tracks = tr, cornerRadius = px * 0.35f)
            keywordSpecs += Spec("text", "Kuvo Keyword", start, end, cx, cy, inkFor(chip), text = shown, textSize = px / 3f, tracks = tr)
            lastPop = wd.startMs
            if (i < 0) break
        }
        specs += keywordSpecs.take(budget)
        val pops = keywordSpecs.size / 2

        // 2. rings on downbeats
        var rings = 0
        if (style.ringEvery > 0) beats.forEachIndexed { i, b ->
            if (i % style.ringEvery != 0 || specs.size >= budget) return@forEachIndexed
            val len = 520
            val right = rings % 2 == 0
            val cx = w * (if (right) 0.82f else 0.18f); val cy = h * (0.14f + 0.06f * (rings % 3))
            val big = (m / 100f) * 1.6f
            val s = keys(len, Triple(0, v2(0.2f, 0.2f), null), Triple(len, v2(big, big), Ease.OUT))
            val o = keys(len, Triple(0, "0.7000", null), Triple(len, "0.0000", Ease.OUT))
            specs += Spec("shape", "Kuvo Ring", b, min(dur, b + len), cx, cy, if (rings % 2 == 0) style.accent else style.accent2, ".circle", w = 100f, h = 100f, tracks = mapOf("scale" to s, "opacity" to o))
            rings++
        }

        // 3. white flashes on strong beats
        var flashes = 0
        if (style.flashEvery > 0) beats.forEachIndexed { i, b ->
            if (i == 0 || i % style.flashEvery != 0 || specs.size >= budget) return@forEachIndexed
            val len = 170
            val o = keys(len, Triple(0, "0.0000", null), Triple(40, "0.3200", Ease.OUT), Triple(len, "0.0000", Ease.OUT))
            specs += Spec("shape", "Kuvo Flash", b, min(dur, b + len), w / 2f, h / 2f, 0xFFFFFFFF.toInt(), ".rect", w = w, h = h, tracks = mapOf("opacity" to o))
            flashes++
        }

        // 4. accent line when speech restarts after a long pause
        var lines = 0
        if (style.lineOnGaps) {
            var end = 0
            for (wd in input.words) {
                if (wd.startMs - end >= 1200 && end > 0 && specs.size < budget + 4) {
                    val len = 800
                    val sx = keys(len, Triple(0, v2(0.0f, 1f), null), Triple(300, v2(1f, 1f), Ease.OUT), Triple(len, v2(1f, 1f), null))
                    val o = keys(len, Triple(0, "1.0000", null), Triple(500, "1.0000", null), Triple(len, "0.0000", Ease.IN))
                    specs += Spec("shape", "Kuvo Line", wd.startMs, min(dur, wd.startMs + len), w / 2f, h * 0.36f, style.accent2, ".rect", w = w * 0.7f, h = max(4f, m * 0.008f), tracks = mapOf("scale" to sx, "opacity" to o))
                    lines++
                }
                end = wd.endMs
            }
        }
        notes += "$pops keyword pops, $rings beat rings, $flashes flashes, $lines accent lines, ${beats.size} beats"
        return MotionPlan(specs.filter { it.endMs > it.startMs }, beats, notes)
    }
}
