package app.kuvo

import app.absentmotion.platform.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.Base64

/**
 * Optional AI jobs on a free Kaggle GPU.  Kuvo pushes a private notebook with the user's own Kaggle account,
 * waits for it to finish, then downloads what it wrote.  Nothing runs unless the user starts a job.
 */
object Kaggle {
    private const val API = "https://www.kaggle.com/api/v1"

    fun saved(context: Context): Pair<String, String> {
        val p = context.getSharedPreferences("kuvo", 0)
        return (p.getString("kaggle_user", "") ?: "") to (p.getString("kaggle_key", "") ?: "")
    }

    fun save(context: Context, user: String, key: String) {
        context.getSharedPreferences("kuvo", 0).edit().putString("kaggle_user", user.trim()).putString("kaggle_key", key.trim()).apply()
    }

    private fun open(url: String, user: String, key: String, post: String? = null): HttpURLConnection {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 30000; c.readTimeout = 60000
        c.setRequestProperty("Authorization", if (key.startsWith("KGAT_")) "Bearer $key" else "Basic " + Base64.getEncoder().encodeToString("$user:$key".toByteArray()))
        c.setRequestProperty("User-Agent", "Kuvo")
        if (post != null) {
            c.requestMethod = "POST"; c.doOutput = true
            c.setRequestProperty("Content-Type", "application/json")
            c.outputStream.use { it.write(post.toByteArray()) }
        }
        return c
    }

    private fun read(c: HttpURLConnection): String {
        val code = c.responseCode
        val body = (if (code in 200..299) c.inputStream else c.errorStream)?.use { it.readBytes().toString(Charsets.UTF_8) } ?: ""
        if (code !in 200..299) throw IllegalStateException("Kaggle said $code. " + body.take(200))
        return body
    }

    private fun download(url: String): ByteArray {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 30000; c.readTimeout = 120000; c.instanceFollowRedirects = true
        if (c.responseCode !in 200..299) throw IllegalStateException("Download failed (${c.responseCode}).")
        val out = ByteArrayOutputStream()
        c.inputStream.use { it.copyTo(out) }
        return out.toByteArray()
    }

    /** Pushes [script] as a GPU notebook, waits for it, and returns the files it produced. */
    suspend fun run(context: Context, script: String, onStatus: (String) -> Unit): Map<String, ByteArray> = withContext(Dispatchers.IO) {
        val (user, key) = saved(context)
        if (user.isEmpty() || key.isEmpty()) throw IllegalStateException("Add your Kaggle username and key first.")
        val slug = "kuvo-job-" + System.currentTimeMillis() / 1000
        val body = JSONObject().put("id", "$user/$slug").put("slug", "$user/$slug").put("newTitle", slug).put("text", script)
            .put("language", "python").put("kernelType", "script").put("isPrivate", true).put("enableGpu", true).put("enableInternet", true)
            .put("datasetDataSources", JSONArray()).put("competitionDataSources", JSONArray()).put("kernelDataSources", JSONArray()).put("categoryIds", JSONArray())
        onStatus("Sending the job to Kaggle...")
        val pushed = JSONObject(read(open("$API/kernels/push", user, key, body.toString())))
        val err = pushed.optString("error", "")
        if (err.isNotEmpty()) throw IllegalStateException(err.take(300))
        val started = System.currentTimeMillis()
        var state = ""
        while (true) {
            delay(15000)
            val st = JSONObject(read(open("$API/kernels/status?userName=$user&kernelSlug=$slug", user, key))).optString("status", "").lowercase()
            state = st
            val mins = (System.currentTimeMillis() - started) / 60000
            onStatus("Kaggle is working ($mins min)... $st")
            if ("complete" in st) break
            if ("error" in st || "cancel" in st) {
                val msg = JSONObject(read(open("$API/kernels/status?userName=$user&kernelSlug=$slug", user, key))).optString("failureMessage", "")
                throw IllegalStateException("The Kaggle job failed. " + msg.take(240))
            }
            if (System.currentTimeMillis() - started > 50 * 60000L) throw IllegalStateException("Timed out after 50 minutes (last state: $state).")
        }
        onStatus("Downloading the result...")
        val out = JSONObject(read(open("$API/kernels/output?userName=$user&kernelSlug=$slug", user, key)))
        val files = out.optJSONArray("files") ?: JSONArray()
        val result = LinkedHashMap<String, ByteArray>()
        for (i in 0 until files.length()) {
            val f = files.getJSONObject(i)
            val name = f.optString("fileName", f.optString("name", "file$i")).substringAfterLast('/')
            val url = f.optString("url", "")
            if (url.isNotEmpty()) result[name] = download(url)
        }
        if (result.isEmpty()) throw IllegalStateException("The job finished but wrote no files. " + out.optString("log", "").takeLast(200))
        result
    }

    private fun py(s: String) = s.trimIndent()

    /** Text prompt to a .glb (SDXL-Turbo picture, background removal, TripoSR mesh).  A template: Kaggle images change, so expect small fixes. */
    fun script3d(prompt: String): String = py("""
        import subprocess, sys, os
        def sh(c):
            print(c, flush=True); subprocess.run(c, shell=True, check=False)
        sh("pip install -q diffusers transformers accelerate rembg onnxruntime omegaconf einops trimesh xatlas moderngl")
        sh("git clone -q https://github.com/VAST-AI-Research/TripoSR /kaggle/working/TripoSR")
        sh("pip install -q git+https://github.com/tatsy/torchmcubes.git")
        sys.path.insert(0, "/kaggle/working/TripoSR")
        import torch, rembg
        from diffusers import AutoPipelineForText2Image
        from PIL import Image
        pipe = AutoPipelineForText2Image.from_pretrained("stabilityai/sdxl-turbo", torch_dtype=torch.float16, variant="fp16").to("cuda")
        img = pipe("a single " + ${pyStr(prompt)} + ", centered, plain white background, studio lighting, 3d render", num_inference_steps=4, guidance_scale=0.0).images[0]
        img = rembg.remove(img)
        bg = Image.new("RGBA", img.size, (127, 127, 127, 255)); bg.alpha_composite(img.convert("RGBA")); img = bg.convert("RGB")
        del pipe; torch.cuda.empty_cache()
        from tsr.system import TSR
        model = TSR.from_pretrained("stabilityai/TripoSR", config_name="config.yaml", weight_name="model.ckpt")
        model.renderer.set_chunk_size(8192); model.to("cuda")
        with torch.no_grad():
            codes = model([img], device="cuda")
        mesh = model.extract_mesh(codes, True, resolution=256)[0]
        mesh.export("/kaggle/working/model.glb")
        print("done", flush=True)
    """)

    /** Transcript to an edit plan (JSON) from a small open model. */
    fun scriptEdit(instruction: String, transcript: String): String = py("""
        import subprocess, json
        subprocess.run("pip install -q transformers accelerate", shell=True)
        import torch
        from transformers import AutoModelForCausalLM, AutoTokenizer
        name = "Qwen/Qwen2.5-3B-Instruct"
        tok = AutoTokenizer.from_pretrained(name)
        model = AutoModelForCausalLM.from_pretrained(name, torch_dtype=torch.float16, device_map="cuda")
        styles = "Punchy, Clean, Neon, Cinematic, Desi"
        solids = "coin, star, heart, bolt, arrow, gem, ring, globe, ball, trophy, crown, rocket, gift, cube, moon, drop, bulb, shield, pin, check, plus, cloud, house, tree, bell, play, phone, clock, dumbbell"
        msg = ("You plan a short video edit. Transcript (word and start time in ms):\n" + ${pyStr(transcript)} +
               "\nUser wish: " + ${pyStr(instruction)} +
               "\nAnswer with JSON only: {\"style\": one of [" + styles + "], \"models\": [{\"word\": a word from the transcript, \"solid\": one of [" + solids + "]}], \"summary\": one short sentence}")
        ids = tok.apply_chat_template([{"role": "user", "content": msg}], add_generation_prompt=True, return_tensors="pt").to("cuda")
        out = model.generate(ids, max_new_tokens=500, do_sample=False)
        text = tok.decode(out[0][ids.shape[1]:], skip_special_tokens=True)
        a, b = text.find("{"), text.rfind("}")
        plan = json.loads(text[a:b + 1])
        json.dump(plan, open("/kaggle/working/plan.json", "w"))
        print(plan, flush=True)
    """)

    /** A Python string literal for [s]. */
    private fun pyStr(s: String): String = "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "") + "\""
}
