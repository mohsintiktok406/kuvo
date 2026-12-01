package app.kuvo

import app.absentmotion.ai.Chunk
import app.absentmotion.ai.SPEECH_RATE
import app.absentmotion.ai.captionWrap
import app.absentmotion.ai.speechChunks
import app.absentmotion.audio.Beats
import app.absentmotion.audio.OfflineMix
import app.absentmotion.audio.Resampler
import app.absentmotion.audio.soundUri
import app.absentmotion.editor.EditorState
import app.absentmotion.fonts.FontName
import app.absentmotion.model.Layer
import app.absentmotion.model.Scene
import app.absentmotion.model.content
import app.absentmotion.platform.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.Closeable
import kotlin.math.roundToInt

/** Settings shared between the caption sheet and the caption pipeline. */
object KuvoBridge {
    /** The chosen Wordbeat template; null = AbsentMotion's own caption look. */
    @JvmField var wb: WbRow? = null
    @JvmField var roman: Boolean = true
    /** Real word times from the last recognition, so templates can highlight the exact spoken word. */
    @JvmField var lastWords: List<WordT> = emptyList()
}

internal fun Chunk.romanIf(on: Boolean): Chunk = if (on) copy(text = RomanUrdu.convert(text)) else this

private fun splitWords(text: String, startMs: Int, endMs: Int): List<WordT> {
    val parts = text.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (parts.isEmpty()) return emptyList()
    val step = (endMs - startMs).coerceAtLeast(parts.size) / parts.size
    return parts.mapIndexed { i, p -> WordT(p, startMs + i * step, if (i == parts.lastIndex) endMs else startMs + (i + 1) * step) }
}

private fun EditorState.addSpecs(specs: List<Spec>, font: String) {
    if (specs.isEmpty()) return
    val wrap = captionWrap(scene.width)
    val layers = specs.map { it.toLayer(scene, font, wrap) }
    edit { s -> layers.fold(s) { acc, layer -> acc.add(layer) } }
    selectedId = null
    frame = scene.frameAt(layers.first().startTime)
    addOpen = false
}

/** Called from addCaptions: puts the chosen Wordbeat template on the recognised captions. */
internal fun EditorState.addKuvoWb(chunks: List<Chunk>, row: WbRow) {
    if (chunks.isEmpty()) return
    val spoken = KuvoBridge.lastWords.filter { w -> chunks.any { w.startMs >= it.startMs - 50 && w.startMs <= it.endMs + 50 } }
    val words = (if (spoken.size >= chunks.size) spoken else chunks.flatMap { splitWords(it.text, it.startMs, it.endMs) })
        .map { if (KuvoBridge.roman) it.copy(text = RomanUrdu.convert(it.text)) else it }
    val total = maxOf(scene.totalTime, chunks.last().endMs + 500)
    // Urdu in its own script needs a Nastaliq font; Latin-script (Roman Urdu) keeps the template font.
    val urdu = words.any { w -> w.text.any { it in '\u0600'..'\u06FF' } }
    val specs = WbCaptions.specs(row, words, scene.width, scene.height, total)
        .let { list -> if (urdu) list.map { if (it.kind == "text") it.copy(font = "googlefonts?name=Noto+Nastaliq+Urdu&weight=700") else it } else list }
    addSpecs(specs, FontName.Default.xml)
}

private suspend fun EditorState.kuvoBeats(context: Context, layer: Layer): List<Int> {
    val fps = scene.fps
    val alone = Scene(scene.node.copy(children = scene.node.children.filter { it.name !in Scene.LAYER_TAGS } +
        layer.node.with("hidden", null).let { it.copy(children = it.children.filterNot { c -> c.name == "gain" }) }))
    val mix = withContext(Dispatchers.IO) { OfflineMix.of(context, alone, Resampler.HIGH) } ?: return emptyList()
    val stream = Beats.Stream(SPEECH_RATE)
    try {
        withContext(Dispatchers.IO) { speechChunks(mix, layer.startTime, layer.endTime + 1, {}) { chunk, count -> stream.add(chunk, count) } }
    } finally {
        (mix as? Closeable)?.close()
    }
    val beats = withContext(Dispatchers.Default) { stream.beats() }
    return beats.map { layer.startTime + it.roundToInt() }.filter { it in layer.startTime..layer.endTime }.distinct().also { fps.hashCode() }
}

internal fun Scene.captionWordsFor(layer: Layer): List<WordT> =
    layers.filter { it.kind == "text" && (!it.label.startsWith("Kuvo") || it.label == "Kuvo Word") && it.startTime < layer.endTime && it.endTime > layer.startTime }
        .sortedBy { it.startTime }
        .flatMap { splitWords(it.content, it.startTime, it.endTime) }

/** Kuvo Auto Motion: reads the clip's beats and the captions already on the timeline, then builds graphics. */
suspend fun EditorState.kuvoAutoMotion(context: Context, style: MotionStyle, pulse: Boolean): String {
    val layer = selectedId?.let(scene::layer)?.takeIf { it.soundUri != null } ?: return "Select a video clip first."
    val beats = try { kuvoBeats(context, layer) } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { emptyList() }
    val words = scene.captionWordsFor(layer)
    val plan = MotionPlanner.plan(MotionInput(layer.endTime + 1, scene.width, scene.height, beats, words), style)
    val font = FontName.Default.xml
    val wrap = captionWrap(scene.width)
    val layers = plan.specs.map { it.toLayer(scene, font, wrap) }
    val keys = if (pulse && beats.isNotEmpty() && style.pulse > 0f) MotionPlanner.pulseKeys(beats, layer.startTime, layer.endTime, style.pulse) else emptyList()
    if (layers.isEmpty() && keys.isEmpty()) return "Nothing to add. Run Auto Captions first, or use a clip with music or speech."
    edit { s ->
        val withLayers = layers.fold(s) { acc, l -> acc.add(l) }
        if (keys.isEmpty()) withLayers else withLayers.update(layer.id) { it.withPulse(keys) }
    }
    val hint = if (words.isEmpty()) " Tip: run Auto Captions first to get keyword pop-ups." else ""
    return plan.notes.joinToString() + hint
}

internal fun EditorState.addLayers(layers: List<Layer>) {
    if (layers.isEmpty()) return
    edit { sc -> layers.fold(sc) { acc, l -> acc.add(l) } }
    selectedId = null
    frame = scene.frameAt(layers.first().startTime)
    addOpen = false
}

/** Puts one real 3D model (built from code) at the playhead. */
fun EditorState.kuvoAddSolid(context: Context, solid: Solid, color: Int) {
    val start = timeMs
    val end = minOf(maxOf(scene.totalTime, start + 2400), start + 2800)
    val size = minOf(scene.width, scene.height) * 0.42f
    addLayers(listOf(solidLayer(context, Placement(solid, color, start, end, scene.width / 2f, scene.height * 0.38f), size, 70f)))
}

/** Kuvo Auto 3D: reads what is said and the beats, then builds fitting real 3D models on its own. */
suspend fun EditorState.kuvoAutoModels(context: Context, extra: Map<String, Solid> = emptyMap()): String {
    val layer = selectedId?.let(scene::layer)?.takeIf { it.soundUri != null } ?: return "Select a video clip first."
    val beats = try { kuvoBeats(context, layer) } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { emptyList() }
    val words = scene.captionWordsFor(layer)
    val plan = SolidPlanner.plan(words, beats, layer.endTime + 1, scene.width, scene.height, extra = extra)
    if (plan.isEmpty()) return "No room for models. Try a longer clip."
    val size = minOf(scene.width, scene.height) * 0.42f
    val layers = withContext(Dispatchers.IO) { plan.map { solidLayer(context, it, size, 70f) } }
    addLayers(layers)
    val hint = if (words.isEmpty()) " Tip: run Auto Captions first so models match your words." else ""
    return "Added ${layers.size} 3D models.$hint"
}
