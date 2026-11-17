package com.willone.willdesign.render

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class GlbPickerTest {

    /** A 2×2 m floor quad (y = 0, facing +Y) under a node translated by (10, 0, 0). */
    private fun floorGlb(): ByteBuffer {
        val positions = floatArrayOf(-1f, 0f, -1f, 1f, 0f, -1f, 1f, 0f, 1f, -1f, 0f, 1f)
        // Counter-clockwise when seen from +Y.
        val indices = shortArrayOf(0, 2, 1, 0, 3, 2)
        val bin = ByteBuffer.allocate(48 + 12).order(ByteOrder.LITTLE_ENDIAN)
        positions.forEach { bin.putFloat(it) }
        indices.forEach { bin.putShort(it) }
        val json = """
            {"asset":{"version":"2.0"},"scene":0,"scenes":[{"nodes":[0]}],
             "nodes":[{"mesh":0,"translation":[10,0,0]}],
             "meshes":[{"primitives":[{"attributes":{"POSITION":0},"indices":1}]}],
             "buffers":[{"byteLength":60}],
             "bufferViews":[{"buffer":0,"byteOffset":0,"byteLength":48},{"buffer":0,"byteOffset":48,"byteLength":12}],
             "accessors":[{"bufferView":0,"componentType":5126,"count":4,"type":"VEC3"},
                          {"bufferView":1,"componentType":5123,"count":6,"type":"SCALAR"}]}
        """.trimIndent().toByteArray()
        val jsonPadded = json.size + (4 - json.size % 4) % 4
        val total = 12 + 8 + jsonPadded + 8 + 60
        val out = ByteBuffer.allocate(total).order(ByteOrder.LITTLE_ENDIAN)
        out.putInt(0x46546C67).putInt(2).putInt(total)
        out.putInt(jsonPadded).putInt(0x4E4F534A).put(json)
        repeat(jsonPadded - json.size) { out.put(' '.code.toByte()) }
        out.putInt(60).putInt(0x004E4942).put(bin.array())
        out.flip()
        return out
    }

    @Test fun `ray from above hits the translated floor`() {
        val picker = GlbPicker.fromGlb(floorGlb())
        assertEquals(2, picker.triangleCount)
        val hit = picker.raycast(10.3f, 5f, -0.4f, 0f, -1f, 0f)
        assertNotNull(hit)
        assertEquals(10.3f, hit!![0], 1e-4f)
        assertEquals(0f, hit[1], 1e-4f)
        assertEquals(-0.4f, hit[2], 1e-4f)
    }

    @Test fun `ray from below passes through the back face`() {
        val picker = GlbPicker.fromGlb(floorGlb())
        assertNull(picker.raycast(10f, -5f, 0f, 0f, 1f, 0f))
    }

    @Test fun `ray outside the quad misses`() {
        val picker = GlbPicker.fromGlb(floorGlb())
        assertNull(picker.raycast(0f, 5f, 0f, 0f, -1f, 0f))
    }
}
