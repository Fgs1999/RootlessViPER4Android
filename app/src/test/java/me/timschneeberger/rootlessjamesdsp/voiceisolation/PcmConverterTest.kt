package me.timschneeberger.rootlessjamesdsp.voiceisolation

import org.junit.Assert.assertEquals
import org.junit.Test

class PcmConverterTest {
    @Test
    fun toFloatRange_scalesBy32768() {
        val input = shortArrayOf(32767, -32768, 0)
        val output = FloatArray(3)
        PcmConverter.toFloatRange(input, output, 0, 3)
        assertEquals(32767f / 32768f, output[0], 1e-6f)
        assertEquals(-1f, output[1], 1e-6f)
        assertEquals(0f, output[2], 1e-6f)
    }

    @Test
    fun toShortRange_clampsAboveOne() {
        val input = floatArrayOf(2.0f, -2.0f, 0.5f)
        val output = ShortArray(3)
        PcmConverter.toShortRange(input, output, 0, 3)
        assertEquals(32767.toShort(), output[0])
        assertEquals((-32768).toShort(), output[1])
        assertEquals((0.5f * 32768f).toInt().toShort(), output[2])
    }
}
