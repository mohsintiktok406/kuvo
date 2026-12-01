package app.kuvo

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** Pure geometry: builds solid 3D meshes from code and writes them as binary glTF (.glb), which the editor loads as a real 3D model layer. */
class MeshBuilder {
    internal val pos = ArrayList<Float>()
    internal val nor = ArrayList<Float>()
    internal val col = ArrayList<Float>()
    internal val idx = ArrayList<Int>()
    val vertexCount get() = pos.size / 3
    val triangleCount get() = idx.size / 3

    private fun vert(x: Float, y: Float, z: Float, nx: Float, ny: Float, nz: Float, c: Int): Int {
        pos += x; pos += y; pos += z
        val l = sqrt(nx * nx + ny * ny + nz * nz).let { if (it < 1e-8f) 1f else it }
        nor += nx / l; nor += ny / l; nor += nz / l
        col += ((c shr 16) and 255) / 255f; col += ((c shr 8) and 255) / 255f; col += (c and 255) / 255f
        return vertexCount - 1
    }

    private fun tri(a: Int, b: Int, c: Int) { idx += a; idx += b; idx += c }

    /** A flat-shaded triangle with its own normal. */
    fun flatTri(a: FloatArray, b: FloatArray, c: FloatArray, color: Int) {
        val ux = b[0] - a[0]; val uy = b[1] - a[1]; val uz = b[2] - a[2]
        val vx = c[0] - a[0]; val vy = c[1] - a[1]; val vz = c[2] - a[2]
        val nx = uy * vz - uz * vy; val ny = uz * vx - ux * vz; val nz = ux * vy - uy * vx
        val i = vert(a[0], a[1], a[2], nx, ny, nz, color)
        vert(b[0], b[1], b[2], nx, ny, nz, color); vert(c[0], c[1], c[2], nx, ny, nz, color)
        tri(i, i + 1, i + 2)
    }

    fun box(cx: Float, cy: Float, cz: Float, sx: Float, sy: Float, sz: Float, color: Int) {
        val x0 = cx - sx / 2; val x1 = cx + sx / 2; val y0 = cy - sy / 2; val y1 = cy + sy / 2; val z0 = cz - sz / 2; val z1 = cz + sz / 2
        fun p(x: Float, y: Float, z: Float) = floatArrayOf(x, y, z)
        fun quad(a: FloatArray, b: FloatArray, c: FloatArray, d: FloatArray) { flatTri(a, b, c, color); flatTri(a, c, d, color) }
        quad(p(x0, y0, z1), p(x1, y0, z1), p(x1, y1, z1), p(x0, y1, z1))
        quad(p(x1, y0, z0), p(x0, y0, z0), p(x0, y1, z0), p(x1, y1, z0))
        quad(p(x0, y0, z0), p(x0, y0, z1), p(x0, y1, z1), p(x0, y1, z0))
        quad(p(x1, y0, z1), p(x1, y0, z0), p(x1, y1, z0), p(x1, y1, z1))
        quad(p(x0, y1, z1), p(x1, y1, z1), p(x1, y1, z0), p(x0, y1, z0))
        quad(p(x0, y0, z0), p(x1, y0, z0), p(x1, y0, z1), p(x0, y0, z1))
    }

    fun sphere(cx: Float, cy: Float, cz: Float, rx: Float, ry: Float = rx, rz: Float = rx, color: Int, seg: Int = 24) {
        val rings = max(6, seg / 2)
        val base = vertexCount
        for (i in 0..rings) {
            val v = i.toFloat() / rings
            val phi = (PI * v).toFloat()
            for (j in 0..seg) {
                val th = (2 * PI * j / seg).toFloat()
                val nx = sin(phi) * cos(th); val ny = cos(phi); val nz = sin(phi) * sin(th)
                vert(cx + rx * nx, cy + ry * ny, cz + rz * nz, nx / rx, ny / ry, nz / rz, color)
            }
        }
        for (i in 0 until rings) for (j in 0 until seg) {
            val a = base + i * (seg + 1) + j; val b = a + seg + 1
            tri(a, b, a + 1); tri(a + 1, b, b + 1)
        }
    }

    /**
     * Revolves a profile of (radius, height) points, bottom to top, around the vertical axis.
     * [smooth] false gives a faceted look (gems), true a round one.
     */
    fun lathe(profile: List<Pair<Float, Float>>, color: Int, seg: Int = 32, smooth: Boolean = true, cx: Float = 0f, cy: Float = 0f, cz: Float = 0f) {
        if (profile.size < 2) return
        if (!smooth) {
            for (j in 0 until seg) {
                val t0 = (2 * PI * j / seg).toFloat(); val t1 = (2 * PI * (j + 1) / seg).toFloat()
                for (i in 0 until profile.size - 1) {
                    val (r0, y0) = profile[i]; val (r1, y1) = profile[i + 1]
                    fun p(r: Float, y: Float, t: Float) = floatArrayOf(cx + r * cos(t), cy + y, cz + r * sin(t))
                    if (r0 < 1e-5f) flatTri(p(r0, y0, t0), p(r1, y1, t1), p(r1, y1, t0), color)
                    else if (r1 < 1e-5f) flatTri(p(r0, y0, t0), p(r0, y0, t1), p(r1, y1, t0), color)
                    else { flatTri(p(r0, y0, t0), p(r1, y1, t1), p(r1, y1, t0), color); flatTri(p(r0, y0, t0), p(r0, y0, t1), p(r1, y1, t1), color) }
                }
            }
            return
        }
        val base = vertexCount
        for (i in profile.indices) {
            val (r, y) = profile[i]
            val (pr, py) = profile[max(0, i - 1)]; val (nr, ny) = profile[min(profile.size - 1, i + 1)]
            val dr = nr - pr; val dy = ny - py
            var nrad = dy; var nyy = -dr
            if (abs(dr) < 1e-6f && abs(dy) < 1e-6f) { nrad = 1f; nyy = 0f }
            for (j in 0..seg) {
                val t = (2 * PI * j / seg).toFloat()
                vert(cx + r * cos(t), cy + y, cz + r * sin(t), nrad * cos(t), nyy, nrad * sin(t), color)
            }
        }
        for (i in 0 until profile.size - 1) for (j in 0 until seg) {
            val a = base + i * (seg + 1) + j; val b = a + seg + 1
            tri(a, a + 1, b); tri(a + 1, b + 1, b)
        }
    }

    fun torus(major: Float, minor: Float, color: Int, cx: Float = 0f, cy: Float = 0f, cz: Float = 0f, seg: Int = 40, tube: Int = 16) {
        val base = vertexCount
        for (i in 0..seg) {
            val u = (2 * PI * i / seg).toFloat()
            for (j in 0..tube) {
                val v = (2 * PI * j / tube).toFloat()
                val nx = cos(v) * cos(u); val ny = sin(v); val nz = cos(v) * sin(u)
                vert(cx + (major + minor * cos(v)) * cos(u), cy + minor * sin(v), cz + (major + minor * cos(v)) * sin(u), nx, ny, nz, color)
            }
        }
        for (i in 0 until seg) for (j in 0 until tube) {
            val a = base + i * (tube + 1) + j; val b = a + tube + 1
            tri(a, b, a + 1); tri(a + 1, b, b + 1)
        }
    }

    /** Extrudes a simple (hole-free) outline in the XY plane along Z, with flat caps and flat sides. */
    fun extrude(outline: List<Pair<Float, Float>>, depth: Float, color: Int, sideColor: Int = color, cx: Float = 0f, cy: Float = 0f, cz: Float = 0f) {
        val pts = Poly.cleaned(outline)
        if (pts.size < 3) return
        val tris = Poly.triangulate(pts)
        val z0 = cz - depth / 2; val z1 = cz + depth / 2
        fun p(i: Int, z: Float) = floatArrayOf(cx + pts[i].first, cy + pts[i].second, z)
        for ((a, b, c) in tris) {
            flatTri(p(a, z1), p(b, z1), p(c, z1), color)
            flatTri(p(c, z0), p(b, z0), p(a, z0), color)
        }
        val ccw = Poly.area(pts) > 0
        for (i in pts.indices) {
            val j = (i + 1) % pts.size
            if (ccw) { flatTri(p(i, z0), p(j, z0), p(j, z1), sideColor); flatTri(p(i, z0), p(j, z1), p(i, z1), sideColor) }
            else { flatTri(p(j, z0), p(i, z0), p(i, z1), sideColor); flatTri(p(j, z0), p(i, z1), p(j, z1), sideColor) }
        }
    }

    /** Rotates everything built so far about X (degrees); used to stand flat objects up to face the viewer. */
    fun rotateX(deg: Float, from: Int = 0) {
        val c = cos(Math.toRadians(deg.toDouble())).toFloat(); val s = sin(Math.toRadians(deg.toDouble())).toFloat()
        for (v in from until vertexCount) {
            val y = pos[v * 3 + 1]; val z = pos[v * 3 + 2]
            pos[v * 3 + 1] = y * c - z * s; pos[v * 3 + 2] = y * s + z * c
            val ny = nor[v * 3 + 1]; val nz = nor[v * 3 + 2]
            nor[v * 3 + 1] = ny * c - nz * s; nor[v * 3 + 2] = ny * s + nz * c
        }
    }

    fun scaleAll(k: Float) { for (i in pos.indices) pos[i] = pos[i] * k }

    /** Fits the mesh to a unit box centred on the origin so every model has the same on-screen size. */
    fun normalise() {
        if (vertexCount == 0) return
        val lo = FloatArray(3) { Float.MAX_VALUE }; val hi = FloatArray(3) { -Float.MAX_VALUE }
        for (v in 0 until vertexCount) for (k in 0..2) { lo[k] = min(lo[k], pos[v * 3 + k]); hi[k] = max(hi[k], pos[v * 3 + k]) }
        val span = max(hi[0] - lo[0], max(hi[1] - lo[1], hi[2] - lo[2])).let { if (it < 1e-6f) 1f else it }
        for (v in 0 until vertexCount) for (k in 0..2) pos[v * 3 + k] = (pos[v * 3 + k] - (lo[k] + hi[k]) / 2) / span
    }

    fun toGlb(): ByteArray {
        val n = vertexCount
        val lo = FloatArray(3) { Float.MAX_VALUE }; val hi = FloatArray(3) { -Float.MAX_VALUE }
        for (v in 0 until n) for (k in 0..2) { lo[k] = min(lo[k], pos[v * 3 + k]); hi[k] = max(hi[k], pos[v * 3 + k]) }
        val posBytes = n * 12; val colBytes = n * 12; val idxBytes = idx.size * 4
        val bin = ByteBuffer.allocate(posBytes * 2 + colBytes + idxBytes).order(ByteOrder.LITTLE_ENDIAN)
        for (f in pos) bin.putFloat(f)
        for (f in nor) bin.putFloat(f)
        for (f in col) bin.putFloat(f)
        for (i in idx) bin.putInt(i)
        fun fl(v: Float) = String.format(java.util.Locale.US, "%.6f", v)
        val json = """{"asset":{"version":"2.0","generator":"Kuvo"},"scene":0,"scenes":[{"nodes":[0]}],"nodes":[{"mesh":0,"name":"Kuvo"}],""" +
            """"meshes":[{"primitives":[{"attributes":{"POSITION":0,"NORMAL":1,"COLOR_0":2},"indices":3,"material":0,"mode":4}]}],""" +
            """"materials":[{"pbrMetallicRoughness":{"baseColorFactor":[1,1,1,1],"metallicFactor":0.15,"roughnessFactor":0.4},"doubleSided":true}],""" +
            """"accessors":[{"bufferView":0,"componentType":5126,"count":$n,"type":"VEC3","min":[${fl(lo[0])},${fl(lo[1])},${fl(lo[2])}],"max":[${fl(hi[0])},${fl(hi[1])},${fl(hi[2])}]},""" +
            """{"bufferView":1,"componentType":5126,"count":$n,"type":"VEC3"},{"bufferView":2,"componentType":5126,"count":$n,"type":"VEC3"},""" +
            """{"bufferView":3,"componentType":5125,"count":${idx.size},"type":"SCALAR"}],""" +
            """"bufferViews":[{"buffer":0,"byteOffset":0,"byteLength":$posBytes,"target":34962},{"buffer":0,"byteOffset":$posBytes,"byteLength":$posBytes,"target":34962},""" +
            """{"buffer":0,"byteOffset":${posBytes * 2},"byteLength":$colBytes,"target":34962},{"buffer":0,"byteOffset":${posBytes * 2 + colBytes},"byteLength":$idxBytes,"target":34963}],""" +
            """"buffers":[{"byteLength":${bin.capacity()}}]}"""
        var jb = json.toByteArray(Charsets.UTF_8)
        val jpad = (4 - jb.size % 4) % 4
        jb += ByteArray(jpad) { ' '.code.toByte() }
        val out = ByteArrayOutputStream()
        fun le(v: Int) = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(v).array()
        val total = 12 + 8 + jb.size + 8 + bin.capacity()
        out.write("glTF".toByteArray()); out.write(le(2)); out.write(le(total))
        out.write(le(jb.size)); out.write(le(0x4E4F534A)); out.write(jb)
        out.write(le(bin.capacity())); out.write(le(0x004E4942)); out.write(bin.array())
        return out.toByteArray()
    }
}

/** Polygon helpers: ear-clipping triangulation for simple outlines. */
internal object Poly {
    fun area(p: List<Pair<Float, Float>>): Float {
        var a = 0f
        for (i in p.indices) { val j = (i + 1) % p.size; a += p[i].first * p[j].second - p[j].first * p[i].second }
        return a / 2f
    }

    fun cleaned(p: List<Pair<Float, Float>>): List<Pair<Float, Float>> {
        val out = ArrayList<Pair<Float, Float>>()
        for (q in p) if (out.isEmpty() || abs(out.last().first - q.first) + abs(out.last().second - q.second) > 1e-5f) out += q
        if (out.size > 1 && abs(out.first().first - out.last().first) + abs(out.first().second - out.last().second) < 1e-5f) out.removeAt(out.size - 1)
        return out
    }

    private fun cross(o: Pair<Float, Float>, a: Pair<Float, Float>, b: Pair<Float, Float>) =
        (a.first - o.first) * (b.second - o.second) - (a.second - o.second) * (b.first - o.first)

    private fun inside(p: Pair<Float, Float>, a: Pair<Float, Float>, b: Pair<Float, Float>, c: Pair<Float, Float>): Boolean {
        val d1 = cross(a, b, p); val d2 = cross(b, c, p); val d3 = cross(c, a, p)
        return !((d1 < 0 || d2 < 0 || d3 < 0) && (d1 > 0 || d2 > 0 || d3 > 0))
    }

    fun triangulate(p: List<Pair<Float, Float>>): List<Triple<Int, Int, Int>> {
        val ids = p.indices.toMutableList()
        if (area(p) < 0) ids.reverse()
        val out = ArrayList<Triple<Int, Int, Int>>()
        var guard = 0
        while (ids.size > 3 && guard++ < 10000) {
            var cut = false
            for (k in ids.indices) {
                val a = ids[(k + ids.size - 1) % ids.size]; val b = ids[k]; val c = ids[(k + 1) % ids.size]
                if (cross(p[a], p[b], p[c]) <= 1e-9f) continue
                if (ids.any { it != a && it != b && it != c && inside(p[it], p[a], p[b], p[c]) }) continue
                out += Triple(a, b, c); ids.removeAt(k); cut = true; break
            }
            if (!cut) { out += Triple(ids[0], ids[1], ids[2]); ids.removeAt(1) }
        }
        if (ids.size == 3) out += Triple(ids[0], ids[1], ids[2])
        return out
    }
}
