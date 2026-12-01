package app.kuvo

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import app.absentmotion.editor.EditorState
import app.absentmotion.ui.theme.Am
import kotlinx.coroutines.launch

@Composable
private fun KField(value: String, hint: String, onChange: (String) -> Unit) {
    Box(Modifier.fillMaxWidth().padding(bottom = 8.dp).clip(RoundedCornerShape(12.dp)).background(Am.PanelInset).padding(horizontal = 12.dp, vertical = 10.dp)) {
        if (value.isEmpty()) Text(hint, color = Am.OnDark.copy(alpha = 0.45f), fontSize = 14.sp)
        BasicTextField(value, onChange, Modifier.fillMaxWidth(), textStyle = TextStyle(color = Am.OnDark, fontSize = 14.sp), cursorBrush = SolidColor(Am.Accent))
    }
}

@Composable
private fun KChip(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.padding(end = 6.dp).heightIn(min = 40.dp).clip(RoundedCornerShape(20.dp))
            .background(if (selected) Am.Accent else Am.PanelInset)
            .clickable(onClick = onClick).padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = if (selected) Color.Black else Am.OnDark, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

/** Extra block inside the Auto Captions sheet: the 235 Wordbeat templates. */
@Composable
fun KuvoCaptionOptions() {
    var row by remember { mutableStateOf(KuvoBridge.wb) }
    var pack by remember { mutableStateOf(KuvoBridge.wb?.pack ?: WbCaptions.packs.first()) }
    var roman by remember { mutableStateOf(KuvoBridge.roman) }
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Text("Kuvo templates (${WbCaptions.all.size})", color = Am.OnDark, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            KChip("Standard", row == null) { row = null; KuvoBridge.wb = null }
            for (p in WbCaptions.packs) KChip(p, row != null && pack == p) { pack = p }
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            for (r in WbCaptions.pack(pack)) {
                val on = row == r
                Box(
                    Modifier.padding(end = 8.dp).widthIn(min = 88.dp).heightIn(min = 64.dp).clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF14151B)).border(2.dp, if (on) Am.Accent else Color(0xFF2E303B), RoundedCornerShape(12.dp))
                        .clickable { row = r; KuvoBridge.wb = r }.padding(8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Row {
                            Text(if (r.upper) "AA " else "Aa ", color = Color(r.text), fontSize = 20.sp, fontWeight = FontWeight.Black)
                            Text(if (r.upper) "BB" else "Bb", color = Color(r.act), fontSize = 20.sp, fontWeight = FontWeight.Black)
                        }
                        Text(r.name, color = Color(0xFFC9CCD6), fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row {
            KChip("Roman Urdu: " + if (roman) "On" else "Off", roman) { roman = !roman; KuvoBridge.roman = roman }
        }
        Text(
            if (row == null) "Using the standard caption look." else "Each word appears when it is spoken. The active word is highlighted like in Wordbeat.",
            color = Am.OnDark, fontSize = 12.sp,
        )
    }
}

private val modelColors = listOf(0xFFFFD60A, 0xFF38BDF8, 0xFFFF4D9D, 0xFF7CFF6B, 0xFFFF8A3D, 0xFFA78BFA)

/** Sheet with Kuvo Auto Motion (page 1) and 3D Models (page 2). */
@Composable
fun KuvoSheet(state: EditorState, startPage: Int, onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var page by remember { mutableStateOf(startPage) }
    var style by remember { mutableStateOf(MotionStyle.entries.first()) }
    var pulse by remember { mutableStateOf(true) }
    var model by remember { mutableStateOf(Solids.all.first()) }
    var color by remember { mutableStateOf(modelColors.first()) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var preset by remember { mutableStateOf(EditPreset.entries.first()) }
    val saved = remember { Kaggle.saved(context) }
    var kUser by remember { mutableStateOf(saved.first) }
    var kKey by remember { mutableStateOf(saved.second) }
    var aiText by remember { mutableStateOf("") }
    Dialog(onDismissRequest = onClose) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Am.SheetBg).padding(16.dp).verticalScroll(rememberScrollState()),
        ) {
            Text("Kuvo", color = Am.Accent, fontSize = 22.sp, fontWeight = FontWeight.Black)
            Spacer(Modifier.height(8.dp))
            Row(Modifier.horizontalScroll(rememberScrollState())) {
                KChip("Auto Edit", page == 3) { page = 3; message = "" }
                KChip("Auto Motion", page == 1) { page = 1; message = "" }
                KChip("3D Models", page == 2) { page = 2; message = "" }
                KChip("AI (Kaggle)", page == 4) { page = 4; message = "" }
            }
            Spacer(Modifier.height(12.dp))
            if (page == 3) {
                Text("Select your video clip, pick a look, tap Build. Kuvo adds motion graphics, a beat pulse and 3D objects on your words. For keyword pop-ups, run Auto Captions first.", color = Am.OnDark, fontSize = 13.sp)
                Spacer(Modifier.height(8.dp))
                Row(Modifier.horizontalScroll(rememberScrollState())) {
                    for (p in EditPreset.entries) KChip(p.title, p == preset) { preset = p }
                }
                Text(preset.about, color = Am.OnDark, fontSize = 12.sp)
                Spacer(Modifier.height(8.dp))
                KChip(if (busy) "Working..." else "Build my edit", true) {
                    if (!busy) {
                        busy = true
                        state.playing = false
                        scope.launch {
                            message = try { state.kuvoAutoEdit(context, preset) } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { "Could not finish: " + (e.message ?: "unknown error") }
                            busy = false
                        }
                    }
                }
            } else if (page == 4) {
                Text("Optional. Uses your own free Kaggle account and its GPU. Nothing runs until you tap a button, and each job can take several minutes.", color = Am.OnDark, fontSize = 13.sp)
                Spacer(Modifier.height(8.dp))
                KField(kUser, "Kaggle username") { kUser = it }
                KField(kKey, "Kaggle key") { kKey = it }
                KChip("Save account", false) { Kaggle.save(context, kUser, kKey); message = "Saved on this phone." }
                Spacer(Modifier.height(8.dp))
                KField(aiText, "What to make (for example: red sports car) or how to edit") { aiText = it }
                Row(Modifier.horizontalScroll(rememberScrollState())) {
                    KChip(if (busy) "Working..." else "AI 3D model", true) {
                        if (!busy) {
                            busy = true
                            state.playing = false
                            scope.launch {
                                message = try { Kaggle.save(context, kUser, kKey); state.kuvoAi3d(context, aiText) { message = it } } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { "Could not finish: " + (e.message ?: "unknown error") }
                                busy = false
                            }
                        }
                    }
                    KChip(if (busy) "Working..." else "AI Edit", false) {
                        if (!busy) {
                            busy = true
                            state.playing = false
                            scope.launch {
                                message = try { Kaggle.save(context, kUser, kKey); state.kuvoAiEdit(context, aiText) { message = it } } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { "Could not finish: " + (e.message ?: "unknown error") }
                                busy = false
                            }
                        }
                    }
                }
            } else if (page == 1) {
                Text("Kuvo listens to the beat and your captions, then builds pops, rings, lines and a beat pulse on its own.", color = Am.OnDark, fontSize = 13.sp)
                Spacer(Modifier.height(8.dp))
                Row(Modifier.horizontalScroll(rememberScrollState())) {
                    for (s in MotionStyle.entries) KChip(s.title, s == style) { style = s }
                }
                Row { KChip("Beat pulse: " + if (pulse) "On" else "Off", pulse) { pulse = !pulse } }
                Spacer(Modifier.height(8.dp))
                KChip(if (busy) "Working..." else "Generate motion", true) {
                    if (!busy) {
                        busy = true
                        state.playing = false
                        scope.launch {
                            message = try { state.kuvoAutoMotion(context, style, pulse) } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { "Could not finish: " + (e.message ?: "unknown error") }
                            busy = false
                        }
                    }
                }
            } else {
                Text("Real 3D models built from code. They rotate and catch light like a real object. Pick one, or let Kuvo choose from your words.", color = Am.OnDark, fontSize = 13.sp)
                Spacer(Modifier.height(8.dp))
                Row(Modifier.horizontalScroll(rememberScrollState())) {
                    for (m in Solids.all) KChip(m.name, m == model) { model = m }
                }
                Row(Modifier.padding(vertical = 8.dp)) {
                    for (c in modelColors) {
                        Box(
                            Modifier.padding(end = 10.dp).size(36.dp).clip(CircleShape).background(Color(c))
                                .border(3.dp, if (c == color) Color.White else Color.Transparent, CircleShape).clickable { color = c },
                        )
                    }
                }
                Row {
                    KChip("Add at playhead", true) { state.kuvoAddSolid(context, model, color.toInt()); message = "Added ${model.name}." }
                    KChip(if (busy) "Working..." else "Auto 3D from video", false) {
                        if (!busy) {
                            busy = true
                            state.playing = false
                            scope.launch {
                                message = try { state.kuvoAutoModels(context) } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { "Could not finish: " + (e.message ?: "unknown error") }
                                busy = false
                            }
                        }
                    }
                }
            }
            if (message.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text(message, color = Am.OnDark, fontSize = 13.sp)
            }
        }
    }
}
