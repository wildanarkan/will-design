package com.willone.willdesign.render

import org.json.JSONArray
import org.json.JSONObject
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.max
import kotlin.math.min

/**
 * CPU ray picking against a GLB's triangles, in model space.
 *
 * Filament's GPU picking (View.pick) returns no hits on some mobile GPUs (observed on PowerVR GE8320), so
 * hit-testing is done here instead: positions are transformed by their node hierarchy once at load and kept
 * as compact float/int arrays per primitive with an AABB for early rejection. Only front faces count, so a
 * tap passes through walls that the renderer back-face culls, matching what the user sees.
 */
class GlbPicker private constructor(private val parts: List<Part>) {

    private class Part(val positions: FloatArray, val indices: IntArray, val min: FloatArray, val max: FloatArray)

    val triangleCount: Int get() = parts.sumOf { it.indices.size / 3 }

    /** Returns the closest front-facing hit along the ray, or null. */
    fun raycast(ox: Float, oy: Float, oz: Float, dx: Float, dy: Float, dz: Float): FloatArray? {
        var bestT = Float.MAX_VALUE
        for (p in parts) {
            if (!rayHitsBox(ox, oy, oz, dx, dy, dz, p.min, p.max, bestT)) continue
            val v = p.positions
            val idx = p.indices
            var i = 0
            while (i < idx.size) {
                val a = idx[i] * 3; val b = idx[i + 1] * 3; val c = idx[i + 2] * 3
                i += 3
                val e1x = v[b] - v[a]; val e1y = v[b + 1] - v[a + 1]; val e1z = v[b + 2] - v[a + 2]
                val e2x = v[c] - v[a]; val e2y = v[c + 1] - v[a + 1]; val e2z = v[c + 2] - v[a + 2]
                // Möller–Trumbore
                val px = dy * e2z - dz * e2y; val py = dz * e2x - dx * e2z; val pz = dx * e2y - dy * e2x
                val det = e1x * px + e1y * py + e1z * pz
                if (det < 1e-9f) continue // back-facing or parallel
                val inv = 1f / det
                val tx = ox - v[a]; val ty = oy - v[a + 1]; val tz = oz - v[a + 2]
                val u = (tx * px + ty * py + tz * pz) * inv
                if (u < 0f || u > 1f) continue
                val qx = ty * e1z - tz * e1y; val qy = tz * e1x - tx * e1z; val qz = tx * e1y - ty * e1x
                val w = (dx * qx + dy * qy + dz * qz) * inv
                if (w < 0f || u + w > 1f) continue
                val t = (e2x * qx + e2y * qy + e2z * qz) * inv
                if (t > 1e-4f && t < bestT) bestT = t
            }
        }
        return if (bestT == Float.MAX_VALUE) null else floatArrayOf(ox + dx * bestT, oy + dy * bestT, oz + dz * bestT)
    }

    private fun rayHitsBox(ox: Float, oy: Float, oz: Float, dx: Float, dy: Float, dz: Float, mn: FloatArray, mx: FloatArray, maxT: Float): Boolean {
        var t0 = 0f
        var t1 = maxT
        val o = floatArrayOf(ox, oy, oz)
        val d = floatArrayOf(dx, dy, dz)
        for (k in 0 until 3) {
            if (kotlin.math.abs(d[k]) < 1e-12f) {
                if (o[k] < mn[k] || o[k] > mx[k]) return false
            } else {
                var a = (mn[k] - o[k]) / d[k]
                var b = (mx[k] - o[k]) / d[k]
                if (a > b) { val s = a; a = b; b = s }
                t0 = max(t0, a); t1 = min(t1, b)
                if (t0 > t1) return false
            }
        }
        return true
    }

    companion object {
        private const val GLB_MAGIC = 0x46546C67
        private const val CHUNK_JSON = 0x4E4F534A
        private const val CHUNK_BIN = 0x004E4942

        /** Builds a picker from a GLB in memory (e.g. a read-only mapping). Throws on malformed input. */
        fun fromGlb(source: ByteBuffer): GlbPicker {
            val buf = source.duplicate().order(ByteOrder.LITTLE_ENDIAN)
            buf.position(0)
            require(buf.int == GLB_MAGIC) { "Not a GLB" }
            buf.int // version
            buf.int // length
            var json: JSONObject? = null
            var binStart = -1
            while (buf.remaining() >= 8) {
                val len = buf.int
                val type = buf.int
                val start = buf.position()
                when (type) {
                    CHUNK_JSON -> {
                        val bytes = ByteArray(len)
                        buf.get(bytes)
                        json = JSONObject(String(bytes, Charsets.UTF_8))
                    }
                    CHUNK_BIN -> binStart = start
                }
                buf.position(start + len)
            }
            val gltf = requireNotNull(json) { "GLB has no JSON chunk" }
            return GlbPicker(Builder(gltf, buf, binStart).build())
        }
    }

    private class Builder(val gltf: JSONObject, val buf: ByteBuffer, val binStart: Int) {
        val accessors: JSONArray = gltf.optJSONArray("accessors") ?: JSONArray()
        val views: JSONArray = gltf.optJSONArray("bufferViews") ?: JSONArray()
        val meshes: JSONArray = gltf.optJSONArray("meshes") ?: JSONArray()
        val nodes: JSONArray = gltf.optJSONArray("nodes") ?: JSONArray()
        val parts = ArrayList<Part>()

        fun build(): List<Part> {
            val scenes = gltf.optJSONArray("scenes")
            val sceneIndex = gltf.optInt("scene", 0)
            val roots = scenes?.optJSONObject(sceneIndex)?.optJSONArray("nodes") ?: JSONArray()
            for (i in 0 until roots.length()) visit(roots.getInt(i), identity())
            return parts
        }

        private fun visit(nodeIndex: Int, parent: DoubleArray) {
            val node = nodes.getJSONObject(nodeIndex)
            val world = Mat4.multiply(parent, localMatrix(node))
            if (node.has("mesh")) addMesh(meshes.getJSONObject(node.getInt("mesh")), world)
            val children = node.optJSONArray("children") ?: return
            for (i in 0 until children.length()) visit(children.getInt(i), world)
        }

        private fun addMesh(mesh: JSONObject, m: DoubleArray) {
            val prims = mesh.getJSONArray("primitives")
            for (i in 0 until prims.length()) {
                val prim = prims.getJSONObject(i)
                if (prim.optInt("mode", 4) != 4) continue
                val posAcc = prim.getJSONObject("attributes").optInt("POSITION", -1)
                if (posAcc < 0) continue
                val local = readFloat3(posAcc) ?: continue
                val n = local.size / 3
                val world = FloatArray(local.size)
                val mn = floatArrayOf(Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE)
                val mx = floatArrayOf(-Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE)
                for (v in 0 until n) {
                    val x = local[v * 3].toDouble(); val y = local[v * 3 + 1].toDouble(); val z = local[v * 3 + 2].toDouble()
                    for (k in 0 until 3) {
                        val w = (m[k] * x + m[4 + k] * y + m[8 + k] * z + m[12 + k]).toFloat()
                        world[v * 3 + k] = w
                        if (w < mn[k]) mn[k] = w
                        if (w > mx[k]) mx[k] = w
                    }
                }
                val indices = if (prim.has("indices")) readIndices(prim.getInt("indices")) else IntArray(n) { it }
                // Mirrored transforms flip winding; restore counter-clockwise front faces.
                if (determinant3(m) < 0) {
                    var t = 0
                    while (t + 2 < indices.size) { val s = indices[t + 1]; indices[t + 1] = indices[t + 2]; indices[t + 2] = s; t += 3 }
                }
                parts += Part(world, indices, mn, mx)
            }
        }

        private fun viewOffset(acc: JSONObject): Pair<Int, Int> {
            val view = views.getJSONObject(acc.getInt("bufferView"))
            require(view.optInt("buffer", 0) == 0 && binStart >= 0) { "External buffers are not supported" }
            val offset = binStart + view.optInt("byteOffset", 0) + acc.optInt("byteOffset", 0)
            return offset to view.optInt("byteStride", 0)
        }

        private fun readFloat3(index: Int): FloatArray? {
            val acc = accessors.getJSONObject(index)
            if (acc.getString("type") != "VEC3" || acc.getInt("componentType") != 5126 || !acc.has("bufferView")) return null
            val count = acc.getInt("count")
            val (offset, strideRaw) = viewOffset(acc)
            val stride = if (strideRaw == 0) 12 else strideRaw
            val out = FloatArray(count * 3)
            for (i in 0 until count) {
                val p = offset + i * stride
                out[i * 3] = buf.getFloat(p)
                out[i * 3 + 1] = buf.getFloat(p + 4)
                out[i * 3 + 2] = buf.getFloat(p + 8)
            }
            return out
        }

        private fun readIndices(index: Int): IntArray {
            val acc = accessors.getJSONObject(index)
            val count = acc.getInt("count")
            val (offset, _) = viewOffset(acc)
            return when (acc.getInt("componentType")) {
                5121 -> IntArray(count) { buf.get(offset + it).toInt() and 0xFF }
                5123 -> IntArray(count) { buf.getShort(offset + it * 2).toInt() and 0xFFFF }
                5125 -> IntArray(count) { buf.getInt(offset + it * 4) }
                else -> IntArray(0)
            }
        }

        private fun localMatrix(node: JSONObject): DoubleArray {
            node.optJSONArray("matrix")?.let { a -> return DoubleArray(16) { a.getDouble(it) } }
            val t = node.optJSONArray("translation")
            val r = node.optJSONArray("rotation")
            val s = node.optJSONArray("scale")
            val tx = t?.getDouble(0) ?: 0.0; val ty = t?.getDouble(1) ?: 0.0; val tz = t?.getDouble(2) ?: 0.0
            val qx = r?.getDouble(0) ?: 0.0; val qy = r?.getDouble(1) ?: 0.0; val qz = r?.getDouble(2) ?: 0.0; val qw = r?.getDouble(3) ?: 1.0
            val sx = s?.getDouble(0) ?: 1.0; val sy = s?.getDouble(1) ?: 1.0; val sz = s?.getDouble(2) ?: 1.0
            return doubleArrayOf(
                (1 - 2 * (qy * qy + qz * qz)) * sx, (2 * (qx * qy + qz * qw)) * sx, (2 * (qx * qz - qy * qw)) * sx, 0.0,
                (2 * (qx * qy - qz * qw)) * sy, (1 - 2 * (qx * qx + qz * qz)) * sy, (2 * (qy * qz + qx * qw)) * sy, 0.0,
                (2 * (qx * qz + qy * qw)) * sz, (2 * (qy * qz - qx * qw)) * sz, (1 - 2 * (qx * qx + qy * qy)) * sz, 0.0,
                tx, ty, tz, 1.0,
            )
        }

        private fun identity() = doubleArrayOf(1.0, 0.0, 0.0, 0.0, 0.0, 1.0, 0.0, 0.0, 0.0, 0.0, 1.0, 0.0, 0.0, 0.0, 0.0, 1.0)

        private fun determinant3(m: DoubleArray) =
            m[0] * (m[5] * m[10] - m[9] * m[6]) - m[4] * (m[1] * m[10] - m[9] * m[2]) + m[8] * (m[1] * m[6] - m[5] * m[2])
    }
}
