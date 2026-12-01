#!/usr/bin/env python3
"""Applies Kuvo on top of an AbsentMotion v5.4.0 checkout.  Usage: python3 patch.py <AbsentMotion-dir> <kuvo-src-dir>"""
import glob, os, re, shutil, sys

am = os.path.abspath(sys.argv[1])
here = os.path.dirname(os.path.abspath(__file__))
src = os.path.abspath(sys.argv[2]) if len(sys.argv) > 2 else os.path.join(here, "src")
K = os.path.join(am, "shared/kotlin/app/absentmotion")

def rd(p):
    with open(p, encoding="utf-8") as f: return f.read()

def wr(p, s):
    with open(p, "w", encoding="utf-8") as f: f.write(s)

def edit(path, old, new, count=1):
    s = rd(path)
    n = s.count(old)
    if n != count:
        sys.exit(f"PATCH FAILED: {path}: expected {count} match(es), found {n} for:\n{old[:160]}")
    wr(path, s.replace(old, new))

# 1. Kuvo sources
dest = os.path.join(am, "shared/kotlin/app/kuvo")
if os.path.isdir(dest): shutil.rmtree(dest)
shutil.copytree(os.path.join(src, "app/kuvo"), dest)

# 2. Captions: template block in the sheet, template in addCaptions, real word times from the recogniser
sheet = os.path.join(K, "ui/editor/CaptionsSheet.kt")
edit(sheet,
     '                Steps(style.maxWords, 1..10, 1, "${style.maxWords}") { onStyle(style.copy(maxWords = it)) }\n            }\n',
     '                Steps(style.maxWords, 1..10, 1, "${style.maxWords}") { onStyle(style.copy(maxWords = it)) }\n            }\n            app.kuvo.KuvoCaptionOptions()\n')

cap = os.path.join(K, "ai/Captions.kt")
edit(cap, "package app.absentmotion.ai\n", "package app.absentmotion.ai\n\nimport app.kuvo.addKuvoWb\n")
edit(cap,
     "internal fun EditorState.addCaptions(chunks: List<Chunk>, style: CaptionStyle, fonts: FontLibrary) {\n",
     "internal fun EditorState.addCaptions(chunks: List<Chunk>, style: CaptionStyle, fonts: FontLibrary) {\n"
     "    app.kuvo.KuvoBridge.wb?.let { row -> addKuvoWb(chunks, row); return }\n")
edit(cap,
     "    return chunkWords(words, style.maxWords).map { it.copy(endMs = min(it.endMs, endMs)) }.ifEmpty { error(AppText.get(R.string.ai_no_speech)) }\n",
     "    app.kuvo.KuvoBridge.lastWords = words.map { app.kuvo.WordT(it.text, it.startMs, it.endMs) }\n"
     "    return chunkWords(words, style.maxWords).map { it.copy(endMs = min(it.endMs, endMs)) }.ifEmpty { error(AppText.get(R.string.ai_no_speech)) }\n")

# 3. Layer tools: Auto Motion and 3D Models tiles
lt = os.path.join(K, "ui/editor/LayerTools.kt")
edit(lt, "    var captions by remember(state.selectedId) { mutableStateOf(false) }\n",
     "    var captions by remember(state.selectedId) { mutableStateOf(false) }\n    var kuvo by remember(state.selectedId) { mutableStateOf(0) }\n")
edit(lt, "    if (captions) CaptionsSheet(state, clipId = state.selectedId) { captions = false }\n",
     "    if (captions) CaptionsSheet(state, clipId = state.selectedId) { captions = false }\n    if (kuvo != 0) app.kuvo.KuvoSheet(state, kuvo) { kuvo = 0 }\n")
edit(lt, "            if (app.absentmotion.platform.PlatformFeatures.ai && video) Tile(CaptionTools) { state.playing = false; captions = true } else null,\n",
     "            if (app.absentmotion.platform.PlatformFeatures.ai && video) Tile(CaptionTools) { state.playing = false; captions = true } else null,\n"
     "            if (video) Tile(KuvoMotionTool) { state.playing = false; kuvo = 1 } else null,\n"
     "            if (video) Tile(Kuvo3dTool) { state.playing = false; kuvo = 2 } else null,\n")
edit(lt, "private val CaptionTools = Tool(R.string.auto_captions, ChromeIcons.Captions, 19.4f)\n",
     "private val CaptionTools = Tool(R.string.auto_captions, ChromeIcons.Captions, 19.4f)\n"
     "private val KuvoMotionTool = Tool(R.string.kuvo_motion, PanelIcons.Star, 19.4f)\n"
     "private val Kuvo3dTool = Tool(R.string.kuvo_3d, PanelIcons.TabTilt, 19.4f)\n")

# 4. Strings
strings = os.path.join(am, "shared/res/values/strings.xml")
edit(strings, "</resources>", '    <string name="kuvo_motion">Auto Motion</string>\n    <string name="kuvo_3d">3D Models</string>\n</resources>')

# 5. Branding: every visible AbsentMotion becomes Kuvo.  Licence lines are left alone on purpose.
for f in glob.glob(os.path.join(am, "shared/res/values*/strings.xml")):
    out = []
    for line in rd(f).split("\n"):
        if "AbsentMotion" in line and not re.search(r"GPL|licen|Licen", line):
            line = line.replace("AbsentMotion", "Kuvo")
        out.append(line)
    wr(f, "\n".join(out))
for rel, old in [("ui/home/HomeScreen.kt", 'Text("AbsentMotion"'), ("ui/home/SettingsPage.kt", 'Text("AbsentMotion"'),
                 ("ui/home/SettingsDrawer.kt", 'Text("AbsentMotion"'), ("ui/home/AboutScreen.kt", 'Text("AbsentMotion"')]:
    edit(os.path.join(K, rel), old, old.replace("AbsentMotion", "Kuvo"))
edit(os.path.join(K, "ui/theme/Am.kt"), 'listOf("AbsentMotion" to AbsentMotion,', 'listOf("Kuvo" to AbsentMotion,')
edit(os.path.join(K, "ui/home/AboutScreen.kt"), 'internal const val HOME_PAGE ="https://github.com/Comett1225/AbsentMotion"',
     'internal const val HOME_PAGE ="https://github.com/mohsintiktok406/kuvo"')

# 6. App id, label, launcher icon
edit(os.path.join(am, "android/src/main/AndroidManifest.xml"), 'android:label="AbsentMotion"', 'android:label="Kuvo"')
edit(os.path.join(am, "android/build.gradle.kts"), 'applicationId = "app.absentmotion"', 'applicationId = "com.kuvo.app"')
res = os.path.join(am, "android/src/main/res/drawable")
wr(os.path.join(res, "ic_launcher_background.xml"),
   '<?xml version="1.0" encoding="utf-8"?>\n<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="108dp" android:height="108dp" android:viewportWidth="108" android:viewportHeight="108">\n<path android:fillColor="#1A1B22" android:pathData="M0,0h108v108h-108z"/>\n</vector>\n')
wr(os.path.join(res, "ic_launcher_foreground.xml"),
   '<?xml version="1.0" encoding="utf-8"?>\n<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="108dp" android:height="108dp" android:viewportWidth="108" android:viewportHeight="108">\n'
   '<path android:fillColor="#C8F560" android:pathData="M30,30h48a8,8 0 0 1 8,8v32a8,8 0 0 1 -8,8h-48a8,8 0 0 1 -8,-8v-32a8,8 0 0 1 8,-8z"/>\n'
   '<path android:strokeColor="#1A1B22" android:strokeWidth="6" android:strokeLineCap="round" android:strokeLineJoin="round" android:pathData="M44,40v28M45,54l17,-14M48,53l15,15"/>\n</vector>\n')
print("Kuvo patch applied")
