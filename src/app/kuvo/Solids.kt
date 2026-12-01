package app.kuvo

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** One 3D object Kuvo can build from code. [keywords] are the spoken words that pick it in Auto 3D. */
class Solid(val id: String, val name: String, val keywords: List<String>, internal val build: (MeshBuilder, Int, Int) -> Unit)

object Solids {
    private const val WHITE = 0xFFF5F5F5.toInt()
    private const val GOLD = 0xFFFFC21A.toInt()
    private const val DARK = 0xFF23252E.toInt()
    private const val RED = 0xFFE5322D.toInt()
    private const val GREEN = 0xFF2DBE60.toInt()

    private fun shade(c: Int, k: Float): Int {
        fun ch(s: Int) = (((c shr s) and 255) * k).toInt().coerceIn(0, 255)
        return (0xFF shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }

    private fun ngon(n: Int, r: Float, start: Float = (PI / 2).toFloat()) = (0 until n).map { i ->
        val a = start + (2 * PI * i / n).toFloat(); (r * cos(a)) to (r * sin(a))
    }

    private fun starOutline(points: Int, outer: Float, inner: Float) = (0 until points * 2).map { i ->
        val a = (PI / 2 + PI * i / points).toFloat(); val r = if (i % 2 == 0) outer else inner
        (r * cos(a)) to (r * sin(a))
    }

    private fun heart(): List<Pair<Float, Float>> = (0 until 64).map { i ->
        val t = (2 * PI * i / 64).toFloat()
        val x = 16f * sin(t) * sin(t) * sin(t)
        val y = 13f * cos(t) - 5f * cos(2 * t) - 2f * cos(3 * t) - cos(4 * t)
        (x / 17f) to (y / 17f)
    }

    private fun crescent(): List<Pair<Float, Float>> {
        // outer circle r=0.5 at x=-0.1, cut by an inner circle r=0.4 at x=0.08: the horns meet where the circles cross
        var t0 = 0.3f
        while (t0 < 3.1f) {
            val x = -0.1f + 0.5f * cos(t0) - 0.08f; val y = 0.5f * sin(t0)
            if (kotlin.math.sqrt(x * x + y * y) >= 0.4f) break
            t0 += 0.002f
        }
        val out = ArrayList<Pair<Float, Float>>()
        val n = 36
        for (i in 0..n) { val a = t0 + ((2 * PI).toFloat() - 2 * t0) * i / n; out += (-0.1f + 0.5f * cos(a)) to (0.5f * sin(a)) }
        val xu = -0.1f + 0.5f * cos(t0) - 0.08f; val yu = 0.5f * sin(t0)
        val up = kotlin.math.atan2(yu, xu); val low = (2 * PI).toFloat() - up
        for (i in 1 until n) { val a = low + (up - low) * i / n; out += (0.08f + 0.4f * cos(a)) to (0.4f * sin(a)) }
        return out
    }

    val all: List<Solid> = listOf(
        Solid("coin", "Coin", listOf("money", "cash", "paisa", "paise", "rupee", "rupay", "dollar", "price", "daulat", "sale", "coin", "پیسہ", "पैसा")) { b, c, _ ->
            b.lathe(listOf(0f to -0.08f, 1f to -0.08f, 1f to 0.08f, 0f to 0.08f), c, 48, false)
            b.lathe(listOf(0.62f to 0.08f, 0.66f to 0.13f, 0.8f to 0.13f, 0.84f to 0.08f), shade(c, 1.25f), 48)
            b.lathe(listOf(0.62f to -0.08f, 0.66f to -0.13f, 0.8f to -0.13f, 0.84f to -0.08f), shade(c, 1.25f), 48)
            b.rotateX(90f)
        },
        Solid("star", "Star", listOf("star", "best", "top", "winner", "champion", "pehla", "number", "one", "sitara", "tara", "ستارہ", "सितारा")) { b, c, _ ->
            b.extrude(starOutline(5, 0.5f, 0.22f), 0.2f, c, shade(c, 0.7f))
        },
        Solid("heart", "Heart", listOf("love", "dil", "pyar", "mohabbat", "like", "heart", "دل", "प्यार", "pasand")) { b, c, _ ->
            b.extrude(heart(), 0.28f, c, shade(c, 0.7f))
        },
        Solid("bolt", "Lightning", listOf("fast", "power", "energy", "bijli", "tez", "shock", "boom", "electric", "taqat", "zor")) { b, c, _ ->
            b.extrude(listOf(0.05f to 0.5f, -0.3f to -0.02f, -0.02f to -0.02f, -0.12f to -0.5f, 0.32f to 0.08f, 0.04f to 0.08f), 0.22f, c, shade(c, 0.7f))
        },
        Solid("arrow", "Arrow", listOf("go", "next", "chalo", "aage", "arrow", "direction", "up", "growth", "raasta", "jao", "click", "subscribe")) { b, c, _ ->
            b.extrude(listOf(-0.5f to 0.14f, 0.1f to 0.14f, 0.1f to 0.34f, 0.5f to 0f, 0.1f to -0.34f, 0.1f to -0.14f, -0.5f to -0.14f), 0.24f, c, shade(c, 0.7f))
        },
        Solid("gem", "Diamond", listOf("diamond", "gem", "hira", "special", "khaas", "rare", "premium", "gold", "sona", "ہیرا", "हीरा", "value", "qeemat")) { b, c, _ ->
            b.lathe(listOf(0f to -0.5f, 0.2f to -0.3f, 0.45f to 0.0f, 0.45f to 0.0f), c, 8, false)
            b.lathe(listOf(0.45f to 0.0f, 0.3f to 0.22f, 0.3f to 0.22f), shade(c, 1.3f), 8, false)
            b.lathe(listOf(0.3f to 0.22f, 0f to 0.22f), shade(c, 1.5f), 8, false)
        },
        Solid("ring", "Ring", listOf("ring", "circle", "round", "gol", "target", "focus", "forever", "hamesha", "shadi", "wedding", "angoothi")) { b, c, _ ->
            b.torus(0.38f, 0.1f, GOLD)
            b.rotateX(90f)
            b.sphere(0f, 0.5f, 0f, 0.14f, color = c, seg = 16)
        },
        Solid("globe", "Globe", listOf("world", "duniya", "earth", "globe", "planet", "international", "country", "mulk", "internet", "online")) { b, c, _ ->
            b.sphere(0f, 0f, 0f, 0.46f, color = c, seg = 36)
            b.torus(0.5f, 0.018f, WHITE, tube = 8)
            b.rotateX(65f)
        },
        Solid("ball", "Ball", listOf("ball", "goal", "football", "cricket", "game", "match", "sport", "khel", "play")) { b, c, _ ->
            b.sphere(0f, 0f, 0f, 0.46f, color = c, seg = 32)
            b.torus(0.46f, 0.012f, DARK, tube = 6)
        },
        Solid("trophy", "Trophy", listOf("trophy", "award", "win", "jeet", "victory", "champion", "cup", "inam", "first")) { b, c, _ ->
            b.lathe(listOf(0f to 0.0f, 0.3f to 0.0f, 0.3f to 0.1f, 0.12f to 0.14f, 0.07f to 0.4f, 0.12f to 0.5f), shade(c, 0.8f), 28)
            b.lathe(listOf(0.1f to 0.5f, 0.38f to 0.64f, 0.42f to 0.98f, 0.36f to 1.0f, 0.3f to 0.74f, 0f to 0.7f), c, 32)
            b.torus(0.12f, 0.035f, c, cx = -0.44f, cy = 0.82f, seg = 20, tube = 8)
            b.torus(0.12f, 0.035f, c, cx = 0.44f, cy = 0.82f, seg = 20, tube = 8)
        },
        Solid("crown", "Crown", listOf("king", "queen", "crown", "raja", "badshah", "boss", "royal", "leader", "malik")) { b, c, _ ->
            b.extrude(listOf(-0.5f to -0.3f, 0.5f to -0.3f, 0.5f to 0.3f, 0.25f to 0.0f, 0f to 0.4f, -0.25f to 0.0f, -0.5f to 0.3f), 0.3f, c, shade(c, 0.75f))
            b.sphere(-0.5f, 0.3f, 0f, 0.07f, color = WHITE, seg = 12); b.sphere(0f, 0.4f, 0f, 0.07f, color = WHITE, seg = 12); b.sphere(0.5f, 0.3f, 0f, 0.07f, color = WHITE, seg = 12)
        },
        Solid("rocket", "Rocket", listOf("rocket", "launch", "start", "viral", "fly", "space", "udaan", "tarakki", "boost", "fast")) { b, c, _ ->
            b.lathe(listOf(0f to -0.5f, 0.12f to -0.5f, 0.2f to -0.2f, 0.2f to 0.15f, 0.12f to 0.38f, 0f to 0.58f), WHITE, 28)
            b.lathe(listOf(0.12f to 0.38f, 0.06f to 0.5f, 0f to 0.58f), c, 28)
            b.extrude(listOf(0.18f to -0.1f, 0.42f to -0.42f, 0.18f to -0.3f), 0.06f, c, c, cx = 0f)
            b.extrude(listOf(-0.18f to -0.1f, -0.42f to -0.42f, -0.18f to -0.3f), 0.06f, c, c)
            b.sphere(0f, 0.12f, 0.19f, 0.07f, color = 0xFF38BDF8.toInt(), seg = 14)
        },
        Solid("gift", "Gift Box", listOf("gift", "box", "surprise", "new", "naya", "tohfa", "dabba", "birthday", "eid", "present", "offer")) { b, c, _ ->
            b.box(0f, -0.1f, 0f, 0.7f, 0.5f, 0.7f, c)
            b.box(0f, 0.2f, 0f, 0.76f, 0.14f, 0.76f, shade(c, 0.85f))
            b.box(0f, 0f, 0f, 0.12f, 0.9f, 0.78f, WHITE); b.box(0f, 0f, 0f, 0.78f, 0.9f, 0.12f, WHITE)
            b.torus(0.1f, 0.04f, WHITE, cx = -0.1f, cy = 0.34f, tube = 8); b.torus(0.1f, 0.04f, WHITE, cx = 0.1f, cy = 0.34f, tube = 8)
        },
        Solid("cube", "Cube", listOf("block", "cube", "square", "dabba", "structure", "build")) { b, c, _ ->
            b.box(0f, 0f, 0f, 0.8f, 0.8f, 0.8f, c)
        },
        Solid("moon", "Moon", listOf("night", "raat", "chand", "moon", "eid", "ramzan", "dream", "khwab", "خواب", "چاند", "चाँद", "islam")) { b, c, _ ->
            b.extrude(crescent(), 0.22f, c, shade(c, 0.7f))
        },
        Solid("drop", "Drop", listOf("water", "paani", "pani", "rain", "barish", "tear", "aansu", "oil", "drop")) { b, c, _ ->
            b.lathe(listOf(0f to -0.4f, 0.2f to -0.38f, 0.34f to -0.22f, 0.36f to -0.05f, 0.28f to 0.14f, 0.14f to 0.34f, 0f to 0.55f), c, 32)
        },
        Solid("bulb", "Idea Bulb", listOf("idea", "soch", "think", "tip", "trick", "light", "roshni", "smart", "tarkeeb", "solution")) { b, c, _ ->
            b.sphere(0f, 0.15f, 0f, 0.34f, color = c, seg = 28)
            b.lathe(listOf(0.14f to -0.1f, 0.2f to -0.2f, 0.2f to -0.4f, 0.14f to -0.46f), 0xFF9AA0AA.toInt(), 20)
            b.lathe(listOf(0f to -0.5f, 0.12f to -0.5f, 0.14f to -0.46f), DARK, 20)
        },
        Solid("shield", "Shield", listOf("safe", "secure", "protect", "security", "hifazat", "mehfooz", "trust", "bharosa", "guard")) { b, c, _ ->
            b.extrude(listOf(-0.4f to 0.45f, 0.4f to 0.45f, 0.4f to 0.05f, 0.3f to -0.2f, 0f to -0.5f, -0.3f to -0.2f, -0.4f to 0.05f), 0.2f, c, shade(c, 0.7f))
            b.extrude(listOf(-0.28f to 0.33f, 0.28f to 0.33f, 0.28f to 0.04f, 0.2f to -0.14f, 0f to -0.36f, -0.2f to -0.14f, -0.28f to 0.04f), 0.26f, shade(c, 1.3f), shade(c, 1.1f))
        },
        Solid("pin", "Location Pin", listOf("location", "place", "jagah", "map", "address", "shehar", "city", "pata", "yahan", "here")) { b, c, _ ->
            b.lathe(listOf(0f to -0.55f, 0.08f to -0.3f, 0.25f to -0.05f, 0.3f to 0.1f), c, 28)
            b.sphere(0f, 0.18f, 0f, 0.32f, color = c, seg = 28)
            b.sphere(0f, 0.2f, 0.2f, 0.13f, color = WHITE, seg = 16)
        },
        Solid("check", "Check Mark", listOf("done", "correct", "sahi", "yes", "haan", "verified", "pass", "complete", "ok", "theek")) { b, c, _ ->
            b.extrude(listOf(-0.45f to 0.0f, -0.3f to -0.15f, -0.1f to -0.0f, -0.1f to -0.0f, 0.3f to 0.4f, 0.45f to 0.25f, -0.1f to -0.35f), 0.22f, GREEN.let { if (c == 0) it else c }, shade(c, 0.7f))
        },
        Solid("plus", "Plus", listOf("plus", "more", "aur", "add", "health", "sehat", "help", "madad", "bonus", "medical")) { b, c, _ ->
            b.extrude(listOf(-0.14f to 0.5f, 0.14f to 0.5f, 0.14f to 0.14f, 0.5f to 0.14f, 0.5f to -0.14f, 0.14f to -0.14f, 0.14f to -0.5f, -0.14f to -0.5f, -0.14f to -0.14f, -0.5f to -0.14f, -0.5f to 0.14f, -0.14f to 0.14f), 0.24f, c, shade(c, 0.7f))
        },
        Solid("cloud", "Cloud", listOf("cloud", "badal", "weather", "mausam", "sky", "aasman", "storage", "upload", "download")) { b, c, _ ->
            b.sphere(-0.22f, -0.05f, 0f, 0.26f, color = c, seg = 24); b.sphere(0.05f, 0.1f, 0f, 0.32f, color = c, seg = 24); b.sphere(0.3f, -0.07f, 0f, 0.24f, color = c, seg = 24)
            b.box(0.04f, -0.2f, 0f, 0.7f, 0.2f, 0.4f, c)
        },
        Solid("house", "House", listOf("home", "ghar", "house", "makaan", "property", "real", "estate", "family", "parivar")) { b, c, _ ->
            b.box(0f, -0.15f, 0f, 0.7f, 0.5f, 0.7f, c)
            b.lathe(listOf(0.62f to 0.1f, 0f to 0.52f), RED, 4, false);
            b.box(0f, -0.28f, 0.355f, 0.16f, 0.24f, 0.02f, DARK)
        },
        Solid("tree", "Tree", listOf("tree", "darakht", "nature", "green", "environment", "jungle", "plant", "paudha", "organic")) { b, c, _ ->
            b.lathe(listOf(0f to -0.5f, 0.09f to -0.5f, 0.09f to -0.2f, 0f to -0.2f), 0xFF8A5A2B.toInt(), 14)
            b.lathe(listOf(0.4f to -0.25f, 0.0f to 0.15f), c, 24); b.lathe(listOf(0.32f to 0.0f, 0.0f to 0.4f), shade(c, 1.1f), 24); b.lathe(listOf(0.22f to 0.25f, 0.0f to 0.6f), shade(c, 1.2f), 24)
        },
        Solid("bell", "Bell", listOf("bell", "notification", "alert", "ghanti", "reminder", "notify", "alarm", "yaad")) { b, c, _ ->
            b.lathe(listOf(0.5f to -0.3f, 0.46f to -0.2f, 0.36f to 0.05f, 0.24f to 0.3f, 0.1f to 0.42f, 0f to 0.45f), c, 32)
            b.sphere(0f, -0.38f, 0f, 0.1f, color = shade(c, 0.8f), seg = 14)
            b.sphere(0f, 0.5f, 0f, 0.06f, color = shade(c, 0.8f), seg = 10)
        },
        Solid("play", "Play Button", listOf("video", "watch", "youtube", "channel", "play", "dekho", "vlog", "reel", "short", "series")) { b, c, _ ->
            b.extrude(ngon(4, 0.7f, (PI / 4).toFloat()).map { (it.first * 1.0f) to (it.second * 0.7f) }, 0.2f, c, shade(c, 0.7f))
            b.extrude(listOf(-0.14f to 0.22f, 0.26f to 0f, -0.14f to -0.22f), 0.28f, WHITE, WHITE)
        },
        Solid("phone", "Phone", listOf("phone", "mobile", "call", "app", "online", "whatsapp", "number", "contact", "fone")) { b, c, _ ->
            b.box(0f, 0f, 0f, 0.46f, 0.86f, 0.07f, DARK)
            b.box(0f, 0.02f, 0.04f, 0.4f, 0.72f, 0.02f, c)
            b.sphere(0f, -0.36f, 0.05f, 0.03f, color = WHITE, seg = 10)
        },
        Solid("clock", "Clock", listOf("time", "waqt", "clock", "ghari", "deadline", "late", "jaldi", "hours", "minute", "second", "ab")) { b, c, _ ->
            b.lathe(listOf(0f to -0.07f, 0.5f to -0.07f, 0.5f to 0.07f, 0f to 0.07f), c, 40, false)
            b.lathe(listOf(0.4f to 0.07f, 0.4f to 0.09f, 0f to 0.09f), WHITE, 40, false)
            b.box(0f, 0.12f, 0.11f, 0.04f, 0.26f, 0.03f, DARK); b.box(0.09f, 0f, 0.11f, 0.2f, 0.04f, 0.03f, DARK)
            b.rotateX(90f)
        },
        Solid("dumbbell", "Dumbbell", listOf("gym", "fit", "fitness", "workout", "strong", "muscle", "exercise", "wazan", "weight", "body")) { b, c, _ ->
            b.lathe(listOf(0.06f to -0.4f, 0.06f to 0.4f), DARK, 12)
            b.lathe(listOf(0f to 0.26f, 0.22f to 0.26f, 0.22f to 0.4f, 0f to 0.4f), c, 24, false); b.lathe(listOf(0f to -0.4f, 0.22f to -0.4f, 0.22f to -0.26f, 0f to -0.26f), c, 24, false)
            b.rotateX(0f)
            b.rotateAround()
        },
    )

    private fun MeshBuilder.rotateAround() {
        // lay the bar horizontally: rotate about Z by 90 degrees
        for (v in 0 until vertexCount) {
            val x = pos[v * 3]; val y = pos[v * 3 + 1]
            pos[v * 3] = -y; pos[v * 3 + 1] = x
            val nx = nor[v * 3]; val ny = nor[v * 3 + 1]
            nor[v * 3] = -ny; nor[v * 3 + 1] = nx
        }
    }

    fun byId(id: String) = all.firstOrNull { it.id == id }

    private val index: Map<String, Solid> by lazy {
        val m = HashMap<String, Solid>()
        for (s in all) for (k in s.keywords) m.putIfAbsent(k.lowercase(), s)
        m
    }

    /** The model a spoken word calls for, or null. */
    fun forWord(word: String): Solid? {
        val w = word.lowercase().trim { !it.isLetterOrDigit() }
        if (w.length < 2) return null
        return index[w]
    }

    /** Builds the solid as .glb bytes, fitted to a unit box. */
    fun glb(solid: Solid, color: Int): ByteArray {
        val b = MeshBuilder()
        solid.build(b, color or (0xFF shl 24), 0)
        b.normalise()
        return b.toGlb()
    }

    fun stats(solid: Solid, color: Int): Pair<Int, Int> {
        val b = MeshBuilder(); solid.build(b, color or (0xFF shl 24), 0); return b.vertexCount to b.triangleCount
    }
}
