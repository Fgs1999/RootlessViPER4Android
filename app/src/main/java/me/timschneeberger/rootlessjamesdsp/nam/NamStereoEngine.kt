package me.timschneeberger.rootlessjamesdsp.nam

import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/**
 * Stereo adapter for NAM.
 *
 * A single NAM model is almost always mono. To process a stereo stream with one
 * mono .nam file, two independent NAM instances are created (one per channel)
 * and run on deinterleaved buffers. Stereo models (2/2) are supported as a
 * single instance.
 *
 * States of the two mono instances are fully independent: each holds its own JNI
 * handle and internal DSP state. No weight sharing is performed.
 */
class NamStereoEngine(
    modelPath: String,
    sampleRate: Double,
    maxBufferSize: Int = 8192,
) : AutoCloseable {
    val expectedSampleRate: Double
    val modelChannels: Int
    val inputChannels: Int = 2
    val outputChannels: Int = 2

    private val monoLeft: NamEngine?
    private val monoRight: NamEngine?
    private val stereo: NamEngine?

    private var leftIn = FloatArray(0)
    private var rightIn = FloatArray(0)
    private var leftOut = FloatArray(0)
    private var rightOut = FloatArray(0)

    private val closed = AtomicBoolean(false)
    val inFlight = AtomicInteger(0)

    fun isClosed(): Boolean = closed.get()

    init {
        // Inspect the model with a single instance first.
        val probe = NamEngine(modelPath, sampleRate, maxBufferSize)
        val ch = probe.inputChannels
        val outCh = probe.outputChannels
        expectedSampleRate = probe.expectedSampleRate
        if (ch == 1 && outCh == 1) {
            modelChannels = 1
            // Two independent instances, same file, independent state.
            monoLeft = NamEngine(modelPath, sampleRate, maxBufferSize)
            monoRight = NamEngine(modelPath, sampleRate, maxBufferSize)
            stereo = null
            probe.close()
            leftIn = FloatArray(maxBufferSize)
            rightIn = FloatArray(maxBufferSize)
            leftOut = FloatArray(maxBufferSize)
            rightOut = FloatArray(maxBufferSize)
        } else if (ch == 2 && outCh == 2) {
            modelChannels = 2
            monoLeft = null
            monoRight = null
            stereo = probe
        } else {
            probe.close()
            throw IllegalArgumentException("Unsupported NAM channel layout: $ch/$outCh")
        }
    }

    fun process(input: FloatArray, output: FloatArray, frames: Int): Int {
        if (frames <= 0) return 0
        inFlight.incrementAndGet()
        if (closed.get()) {
            inFlight.decrementAndGet()
            return 0
        }
        try {
        val stereoInstance = stereo
        if (stereoInstance != null) {
            val maxFrames = stereoInstance.maxBufferSize
            val tmpIn = FloatArray(maxFrames * 2)
            val tmpOut = FloatArray(maxFrames * 2)
            var offset = 0
            var nonFinite = false
            while (offset < frames) {
                val chunk = if (frames - offset > maxFrames) maxFrames else frames - offset
                System.arraycopy(input, offset * 2, tmpIn, 0, chunk * 2)
                val r = stereoInstance.process(tmpIn, tmpOut, chunk)
                if (r != 0) nonFinite = true
                if (nonFinite) {
                    for (i in 0 until chunk * 2) output[offset * 2 + i] = 0f
                } else {
                    System.arraycopy(tmpOut, 0, output, offset * 2, chunk * 2)
                }
                offset += chunk
            }
            return if (nonFinite) 1 else 0
        }
        // Chunking: process in sub-blocks <= maxBufferSize if needed.
        val maxFrames = monoLeft!!.maxBufferSize
        var offset = 0
        var nonFinite = false
        while (offset < frames) {
            val chunk = if (frames - offset > maxFrames) maxFrames else frames - offset
            if (leftIn.size < chunk) {
                leftIn = FloatArray(chunk)
                rightIn = FloatArray(chunk)
                leftOut = FloatArray(chunk)
                rightOut = FloatArray(chunk)
            }
            var i = 0
            while (i < chunk) {
                leftIn[i] = input[(offset + i) * 2]
                rightIn[i] = input[(offset + i) * 2 + 1]
                i++
            }
            val rL = monoLeft.process(leftIn, leftOut, chunk)
            val rR = monoRight!!.process(rightIn, rightOut, chunk)
            if (rL != 0 || rR != 0) nonFinite = true
            i = 0
            while (i < chunk) {
                if (nonFinite) {
                    output[(offset + i) * 2] = 0f
                    output[(offset + i) * 2 + 1] = 0f
                } else {
                    output[(offset + i) * 2] = leftOut[i]
                    output[(offset + i) * 2 + 1] = rightOut[i]
                }
                i++
            }
            offset += chunk
        }
        return if (nonFinite) 1 else 0
        } finally {
            inFlight.decrementAndGet()
        }
    }

    private val destroyed = AtomicBoolean(false)

    override fun close() {
        if (!destroyed.compareAndSet(false, true)) return
        closed.set(true)
        // Wait for in-flight blocks (bounded) without blocking audio/UI callers' threads beyond this.
        val deadline = System.currentTimeMillis() + 1000
        while (inFlight.get() > 0 && System.currentTimeMillis() < deadline) {
            try { Thread.sleep(1) } catch (_: InterruptedException) { Thread.currentThread().interrupt(); break }
        }
        try { monoLeft?.close() } catch (_: Exception) {}
        try { monoRight?.close() } catch (_: Exception) {}
        try { stereo?.close() } catch (_: Exception) {}
    }
}
