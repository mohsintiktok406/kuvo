package app.kuvo

import kotlin.math.max
import kotlin.math.min

/** A 3D object Kuvo builds from code: a shape layer plus a real AbsentMotion 3D effect (extrude, cube, cylinder, bevel). */
data class Model3D(val id: String, val name: String, val keywords: List<String>)

object Models3D {
    val all: List<Model3D> = listOf(
        Model3D("cube", "Cube", listOf("gift", "box", "surprise", "new", "naya", "tohfa", "dabba", "block", "cube")),
        Model3D("coin", "Coin", listOf("money", "cash", "paisa", "paise", "rupee", "rupay", "dollar", "price", "dolat", "daulat", "sale", "پیسہ", "पैसा")),
        Model3D("star", "Star", listOf("star", "best", "top", "winner", "champion", "pehla", "number", "one", "sitara", "tara", "ستارہ", "सितारा")),
        Model3D("arrow", "Arrow", listOf("go", "next", "chalo", "aage", "arrow", "direction", "up", "growth", "raasta", "jao")),
        Model3D("hex", "Hexagon", listOf("tech", "data", "code", "app", "ai", "system", "network", "future")),
        Model3D("plus", "Plus", listOf("plus", "more", "aur", "add", "health", "sehat", "help", "madad", "bonus")),
        Model3D("moon", "Moon", listOf("night", "raat", "chand", "moon", "eid", "ramzan", "dream", "khwab", "خواب", "چاند", "चाँद")),
        Model3D("drop", "Drop", listOf("water", "paani", "pani", "rain", "barish", "tear", "aansu", "fire", "aag", "hot", "garam", "oil")),
        Model3D("ball", "Ball", listOf("world", "duniya", "earth", "ball", "goal", "football", "cricket", "game", "match", "dil", "love", "pyar", "mohabbat", "دل", "प्यार")),
        Model3D("gem", "Gem", listOf("diamond", "gem", "hira", "special", "khaas", "rare", "premium", "gold", "sona", "ہیرا", "हीरा")),
        Model3D("ring", "Ring", listOf("ring", "circle", "round", "gol", "target", "focus", "forever", "hamesha", "shadi", "wedding")),
    )

    fun byId(id: String) = all.firstOrNull { it.id == id }

    private fun f(v: Float) = MotionPlanner.f(v)

    /** AbsentMotion extrude effect: pushes the layer's picture out into a lit solid block. */
    fun extrude(color: Int, depth: Float, rotX: Float, rotY: Float, lenMs: Int, sway: Float = 0f): FxSpec {
        val dark = Wb3dColor.dark(color, 0.45f)
        val values = linkedMapOf(
            "rotX" to ("float" to f(rotX)), "rotZ" to ("float" to f(0f)),
            "depth" to ("float" to f(depth)), "interior" to ("color" to hex(dark)),
            "scale" to ("float" to f(1f)), "perspective" to ("float" to f(0.5f)),
            "shading" to ("float" to f(0.7f)), "shine" to ("float" to f(0.45f)),
        )
        val keys = if (sway != 0f) mapOf("rotY" to MotionPlanner.keys(lenMs,
            Triple(0, f(rotY - sway), null), Triple(lenMs / 2, f(rotY + sway), Ease.INOUT), Triple(lenMs, f(rotY - sway), Ease.INOUT)))
        else emptyMap()
        return FxSpec("absent.rasterextrude", if (sway == 0f) values + ("rotY" to ("float" to f(rotY))) else values, keys)
    }

    private fun hex(c: Int) = "#" + (c.toLong() and 0xFFFFFFFFL).toString(16).padStart(8, '0')

    private fun spin(lenMs: Int, turns: Float): List<Key> =
        MotionPlanner.keys(lenMs, Triple(0, f(0f), null), Triple(lenMs, f(360f * turns), null))

    private fun cube(color: Int, lenMs: Int, turns: Float) = FxSpec("absent.cube",
        mapOf("rotX" to ("float" to f(-22f)), "rotZ" to ("float" to f(0f)), "edge" to ("float" to f(0.7f)), "smoothing" to ("float" to f(0.18f)),
            "scale" to ("float" to f(1f)), "perspective" to ("float" to f(0.5f)), "shading" to ("float" to f(0.65f)), "shine" to ("float" to f(0.35f))),
        mapOf("rotY" to spin(lenMs, turns)))

    private fun cylinder(lenMs: Int, turns: Float) = FxSpec("absent.cylinder",
        mapOf("rotX" to ("float" to f(-24f)), "rotZ" to ("float" to f(0f)), "radius" to ("float" to f(0.6f)), "height" to ("float" to f(0.2f)),
            "smoothing" to ("float" to f(0.2f)), "scale" to ("float" to f(1f)), "perspective" to ("float" to f(0.5f)), "shading" to ("float" to f(0.65f)), "shine" to ("float" to f(0.5f))),
        mapOf("rotY" to spin(lenMs, turns)))

    private fun bevel(depth: Float, blur: Float) = FxSpec("absent.smoothbevel",
        mapOf("blur" to ("float" to f(blur)), "angle" to ("float" to f(135f)), "depth" to ("float" to f(depth)), "intensity" to ("float" to f(0.75f))))

    private fun popTracks(lenMs: Int, x: Float, y: Float): Map<String, List<Key>> = mapOf(
        "scale" to MotionPlanner.keys(lenMs, Triple(0, MotionPlanner.v2(0.2f, 0.2f), null), Triple(220, MotionPlanner.v2(1.12f, 1.12f), Ease.BACK),
            Triple(360, MotionPlanner.v2(1f, 1f), Ease.OUT), Triple(max(361, lenMs - 220), MotionPlanner.v2(1f, 1f), null), Triple(lenMs, MotionPlanner.v2(0.1f, 0.1f), Ease.IN)),
        "location" to MotionPlanner.keys(lenMs, Triple(0, MotionPlanner.v3(x, y), null), Triple(lenMs, MotionPlanner.v3(x, y - 24f), Ease.INOUT)),
    )

    /** One model as timeline specs. [size] is the edge in pixels. */
    fun specs(model: Model3D, color: Int, startMs: Int, endMs: Int, x: Float, y: Float, size: Float, spinTurns: Float = 1f): List<Spec> {
        val len = max(400, endMs - startMs)
        val tr = popTracks(len, x, y)
        val label = "Kuvo 3D ${model.name}"
        fun shape(kind: String, extra: Map<String, String> = emptyMap(), w: Float = size, h: Float = size, fx: List<FxSpec>, fill: Int = color, outline: Int? = null, ow: Int = 0, corner: Float = 0f) =
            Spec("shape", label, startMs, endMs, x, y, fill, kind, w = w, h = h, tracks = tr, outlineColor = outline, outlineSize = ow,
                cornerRadius = corner, effects = fx, shapeProps = extra)
        val sway = 28f
        return when (model.id) {
            "cube" -> listOf(shape(".roundrect", fx = listOf(cube(color, len, spinTurns)), corner = size * 0.08f))
            "coin" -> listOf(shape(".circle", fx = listOf(cylinder(len, spinTurns)), fill = color))
            "star" -> listOf(shape(".star", mapOf("pointCount" to "5.000000", "outerRadius" to f(size / 2f), "innerRadius" to f(size / 4.2f)), fx = listOf(extrude(color, 0.32f, -10f, -20f, len, sway))))
            "arrow" -> listOf(shape(".arrow", mapOf("end" to "${f(size * 0.45f)},${f(0f)}", "lineWidth" to f(size * 0.26f), "headWidth" to f(size * 0.7f), "headLength" to f(size * 0.45f)), fx = listOf(extrude(color, 0.3f, -10f, -25f, len, sway))))
            "hex" -> listOf(shape(".poly", mapOf("sideCount" to "6.000000", "radius" to f(size / 2f), "offsetAngle" to "0.000000"), fx = listOf(extrude(color, 0.35f, -18f, -22f, len, sway))))
            "plus" -> listOf(shape(".plus", fx = listOf(extrude(color, 0.3f, -12f, -24f, len, sway))))
            "moon" -> listOf(shape(".moon", mapOf("radius" to f(size / 2f)), fx = listOf(extrude(color, 0.3f, -8f, -26f, len, sway))))
            "drop" -> listOf(shape(".teardrop", mapOf("radius" to f(size * 0.32f), "tail" to f(size * 0.7f)), fx = listOf(extrude(color, 0.3f, -8f, -22f, len, sway))))
            "ball" -> listOf(shape(".circle", fx = listOf(bevel(2.2f, size * 0.5f))))
            "gem" -> listOf(shape(".poly", mapOf("sideCount" to "4.000000", "radius" to f(size / 2f), "offsetAngle" to "0.000000"), fx = listOf(bevel(1.6f, size * 0.35f), extrude(color, 0.25f, -14f, -30f, len, sway))))
            else -> listOf(shape(".circle", fx = listOf(extrude(color, 0.3f, -16f, -24f, len, sway)), fill = 0x00000000, outline = color, ow = max(6, (size * 0.18f).toInt())))
        }
    }

    private val palette = intArrayOf(0xFFFFD60A.toInt(), 0xFF38BDF8.toInt(), 0xFFFF4D9D.toInt(), 0xFF7CFF6B.toInt(), 0xFFFF8A3D.toInt(), 0xFFA78BFA.toInt())

    private fun pickFor(word: String): Model3D? {
        val w = word.lowercase().trim { !it.isLetterOrDigit() }
        if (w.length < 2) return null
        return all.firstOrNull { m -> m.keywords.any { it == w } }
    }

    /**
     * Builds 3D models automatically from what is said: a keyword picks its model (money -> coin, love -> ball ...),
     * and when nothing matches, models still appear on strong beats or every few seconds so the edit never feels empty.
     */
    fun auto(words: List<WordT>, beats: List<Int>, totalMs: Int, width: Int, height: Int, maxCount: Int = 12): List<Spec> {
        val out = ArrayList<Spec>()
        val m = min(width, height).toFloat()
        val size = m * 0.2f
        var last = -100000
        var n = 0
        val used = HashMap<String, Int>()
        fun place(model: Model3D, at: Int) {
            if (n >= maxCount || at - last < 2600 || at + 600 > totalMs) return
            val left = n % 2 == 0
            val x = width * (if (left) 0.24f else 0.76f)
            val y = height * 0.30f
            val color = palette[(n + (used[model.id] ?: 0)) % palette.size]
            out += specs(model, color, at, min(totalMs, at + 1700), x, y, size, if (model.id == "cube" || model.id == "coin") 1f else 0f)
            used[model.id] = (used[model.id] ?: 0) + 1
            last = at
            n++
        }
        for (w in words) pickFor(w.text)?.let { place(it, w.startMs) }
        // fill gaps: every ~5 s a model on the nearest beat (or the plain time when there are no beats)
        var t = 1500
        var rot = 0
        while (t + 1700 < totalMs && n < maxCount) {
            if (out.none { it.startMs in (t - 2400)..(t + 2400) }) {
                val at = beats.minByOrNull { kotlin.math.abs(it - t) }?.takeIf { kotlin.math.abs(it - t) < 900 } ?: t
                place(all[rot % all.size], at)
                rot += 3
            }
            t += 5000
        }
        return out.sortedBy { it.startMs }
    }
}

internal object Wb3dColor {
    fun dark(c: Int, k: Float): Int {
        fun ch(s: Int) = (((c shr s) and 255) * k).toInt().coerceIn(0, 255)
        return (0xFF shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }
}
