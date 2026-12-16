package me.timschneeberger.rootlessjamesdsp.nam

import java.util.concurrent.atomic.AtomicBoolean

class NamEngine(
    modelPath: String,
    sampleRate: Double,
    maxBufferSize: Int = 1024,
) : AutoCloseable {
    val handle: Long = NamNative.nativeCreate(modelPath, sampleRate, maxBufferSize)
    val expectedSampleRate: Double = NamNative.nativeExpectedSampleRate(handle)
    val inputChannels: Int = NamNative.nativeInputChannels(handle)
    val outputChannels: Int = NamNative.nativeOutputChannels(handle)
    val maxBufferSize: Int = NamNative.nativeMaxBufferSize(handle)

    private val destroyed = AtomicBoolean(false)

    init {
        require(handle != 0L) { "NAM instance could not be created" }
    }

    fun process(input: FloatArray, output: FloatArray, frames: Int): Int {
        if (destroyed.get()) return 0
        return NamNative.nativeProcess(handle, input, output, frames)
    }

    override fun close() {
        if (!destroyed.compareAndSet(false, true)) return
        NamNative.nativeDestroy(handle)
    }

    fun reset(sampleRate: Double, maxBufferSize: Int) {
        NamNative.nativeReset(handle, sampleRate, maxBufferSize)
    }
}