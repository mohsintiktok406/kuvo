package app.kuvo

import app.absentmotion.editor.EditorState
import app.absentmotion.platform.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import kotlin.math.max
import kotlin.math.min

/** One-tap looks for Auto Edit. */
enum class EditPreset(val title: String, val style: MotionStyle, val models: Boolean, val about: String) {
    Shorts("Shorts", MotionStyle.Punchy, true, "Fast and loud: beat pulse, pops, rings and 3D objects on your words."),
    Neon("Neon", MotionStyle.Neon, true, "Glowing lines and 3D objects, good for tech and music."),
    YouTube("YouTube", MotionStyle.Clean, false, "Calm: gentle beat pulse and clean keyword pop-ups."),
    Desi("Desi", MotionStyle.Desi, true, "Warm gold and green, with 3D objects for Urdu and Hindi speech."),
}

/** Auto Edit: reads the selected clip and builds motion graphics, a beat pulse and (optionally) 3D objects in one go. */
suspend fun EditorState.kuvoAutoEdit(context: Context, preset: EditPreset): String {
    val motion = kuvoAutoMotion(context, preset.style, true)
    if (motion.startsWith("Select a video")) return motion
    val models = if (preset.models) kuvoAutoModels(context) else ""
    return listOf(motion, models).filter { it.isNotBlank() }.joinToString(" ")
}

/** AI 3D on Kaggle: text to a real .glb, placed at the playhead. */
suspend fun EditorState.kuvoAi3d(context: Context, prompt: String, onStatus: (String) -> Unit): String {
    if (prompt.isBlank()) return "Type what you want, for example: red sports car."
    val files = Kaggle.run(context, Kaggle.script3d(prompt.trim()), onStatus)
    val glb = files.entries.firstOrNull { it.key.endsWith(".glb", true) }?.value ?: return "The job finished but made no 3D file."
    val start = timeMs
    val end = min(max(scene.totalTime, start + 2400), start + 3000)
    val size = min(scene.width, scene.height) * 0.42f
    val p = Placement(Solids.all.first(), 0, start, end, scene.width / 2f, scene.height * 0.38f)
    val layer = withContext(Dispatchers.IO) { glbLayer(context, "ai", prompt.trim().take(24), glb, p, size, 70f) }
    addLayers(listOf(layer))
    return "Added your AI model."
}

/** AI Edit on Kaggle: a language model reads the transcript and picks the style and which words get which 3D object. */
suspend fun EditorState.kuvoAiEdit(context: Context, wish: String, onStatus: (String) -> Unit): String {
    val clip = selectedId?.let(scene::layer) ?: return "Select a video clip first."
    val words = scene.captionWordsFor(clip)
    if (words.isEmpty()) return "Run Auto Captions first so the AI has a transcript to read."
    val transcript = words.take(400).joinToString("; ") { "${it.text}@${it.startMs}" }
    val files = Kaggle.run(context, Kaggle.scriptEdit(wish.ifBlank { "Make it exciting for short video" }, transcript), onStatus)
    val raw = files.entries.firstOrNull { it.key.endsWith("plan.json") }?.value?.toString(Charsets.UTF_8) ?: return "The job finished but gave no plan."
    val plan = JSONObject(raw)
    val style = MotionStyle.entries.firstOrNull { it.title.equals(plan.optString("style"), true) } ?: MotionStyle.Punchy
    val extra = HashMap<String, Solid>()
    val list = plan.optJSONArray("models")
    if (list != null) for (i in 0 until list.length()) {
        val o = list.optJSONObject(i) ?: continue
        val solid = Solids.byId(o.optString("solid").lowercase()) ?: continue
        extra[o.optString("word").lowercase().trim { !it.isLetterOrDigit() }] = solid
    }
    val motion = kuvoAutoMotion(context, style, true)
    val models = kuvoAutoModels(context, extra)
    val summary = plan.optString("summary", "")
    return listOf(summary, motion, models).filter { it.isNotBlank() }.joinToString(" ")
}
