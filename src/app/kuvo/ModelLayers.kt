package app.kuvo

import app.absentmotion.editor.EditorState
import app.absentmotion.library.ProjectStore
import app.absentmotion.media.MODEL_SKIN_POSE
import app.absentmotion.model.Keyframe
import app.absentmotion.model.Layer
import app.absentmotion.model.Scene
import app.absentmotion.model.XmlNode
import app.absentmotion.model.formatFloats
import app.absentmotion.model.withKeyframes
import app.absentmotion.platform.Context
import java.io.File
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** Where and when one 3D object appears. */
class Placement(val solid: Solid, val color: Int, val startMs: Int, val endMs: Int, val x: Float, val y: Float)

object SolidPlanner {
    val palette = intArrayOf(0xFFFFD60A.toInt(), 0xFF38BDF8.toInt(), 0xFFFF4D9D.toInt(), 0xFF7CFF6B.toInt(), 0xFFFF8A3D.toInt(), 0xFFA78BFA.toInt())

    /**
     * Auto 3D: a spoken keyword picks its model (money -> coin, pyar -> heart ...).  When nothing matches for a while,
     * a model still lands on the nearest beat so the edit never feels empty.
     */
    fun plan(words: List<WordT>, beats: List<Int>, totalMs: Int, width: Int, height: Int, maxCount: Int = 14, extra: Map<String, Solid> = emptyMap()): List<Placement> {
        val out = ArrayList<Placement>()
        var last = -100000
        var n = 0
        val used = HashMap<String, Int>()
        fun place(s: Solid, at: Int) {
            if (n >= maxCount || at - last < 2600 || at + 800 > totalMs) return
            val x = width * (if (n % 2 == 0) 0.24f else 0.76f)
            val y = height * 0.30f
            val color = palette[(n + (used[s.id] ?: 0)) % palette.size]
            out += Placement(s, color, at, min(totalMs, at + 1900), x, y)
            used[s.id] = (used[s.id] ?: 0) + 1
            last = at; n++
        }
        for (w in words) (extra[w.text.lowercase().trim { !it.isLetterOrDigit() }] ?: Solids.forWord(w.text))?.let { place(it, w.startMs) }
        var t = 1500
        var rot = 0
        while (t + 1900 < totalMs && n < maxCount) {
            if (out.none { it.startMs in (t - 2400)..(t + 2400) }) {
                val at = beats.minByOrNull { abs(it - t) }?.takeIf { abs(it - t) < 900 } ?: t
                place(Solids.all[rot % Solids.all.size], at)
                rot += 7
            }
            t += 5000
        }
        return out.sortedBy { it.startMs }
    }
}

private fun f(v: Float) = MotionPlanner.f(v)

private fun element(name: String, keys: List<Key>?, fallback: String?): XmlNode? = when {
    keys != null && keys.isNotEmpty() -> XmlNode(name).withKeyframes(keys.map { Keyframe(it.t, it.v, it.e) })
    fallback != null -> XmlNode(name, mapOf("value" to fallback))
    else -> null
}

/** Writes the solid as a .glb into the project's media folder and builds a real 3D model layer for it. */
internal fun EditorState.solidLayer(context: Context, p: Placement, sizePx: Float, spinDegPerSec: Float): Layer =
    glbLayer(context, p.solid.id, p.solid.name, Solids.glb(p.solid, p.color), p, sizePx, spinDegPerSec)

/** A model layer for any .glb bytes (code-built or downloaded), timed and animated like the code-built ones. */
internal fun EditorState.glbLayer(context: Context, id: String, name: String, glb: ByteArray, p: Placement, sizePx: Float, spinDegPerSec: Float): Layer {
    val folder = File(ProjectStore(context).mediaDir(projectId), "kuvo-$id-${System.nanoTime()}")
    folder.mkdirs()
    val file = File(folder, "$id.glb")
    file.writeBytes(glb)
    val first = scene.frameAt(p.startMs)
    val last = max(first, scene.frameAt(p.endMs - 1))
    val len = max(400, p.endMs - p.startMs)
    val attrs = linkedMapOf(
        "id" to "${Layer.newId()}", "label" to "Kuvo 3D $name",
        "startTime" to "${scene.frameStart(first)}", "endTime" to "${scene.frameEnd(last)}",
        "src" to file.toURI().toString(), "pose" to MODEL_SKIN_POSE,
    )
    val scaleKeys = MotionPlanner.keys(len,
        Triple(0, MotionPlanner.v2(0.2f, 0.2f), null), Triple(220, MotionPlanner.v2(1.1f, 1.1f), Ease.BACK),
        Triple(360, MotionPlanner.v2(1f, 1f), Ease.OUT), Triple(max(361, len - 240), MotionPlanner.v2(1f, 1f), null),
        Triple(len, MotionPlanner.v2(0.1f, 0.1f), Ease.IN))
    val moveKeys = MotionPlanner.keys(len, Triple(0, MotionPlanner.v3(p.x, p.y), null), Triple(len, MotionPlanner.v3(p.x, p.y - 22f), Ease.INOUT))
    fun prop(name: String, v: Float) = XmlNode("property", linkedMapOf("name" to name, "type" to "float", "value" to formatFloats(floatArrayOf(v))))
    val children = listOf(
        XmlNode("transform", children = listOfNotNull(element("location", moveKeys, null), element("scale", scaleKeys, null))),
        prop("size", sizePx), prop("lightAngle", 135f), prop("ambient", 0.4f), prop("intensity", 1.05f), prop("spin", spinDegPerSec),
    )
    return Layer(XmlNode("model", attrs, children))
}
