package me.timschneeberger.rootlessjamesdsp.nam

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

    init {
        require(handle != 0L) { "NAM instance could not be created" }
    }

    fun process(input: FloatArray, output: FloatArray, frames: Int) {
        NamNative.nativeProcess(handle, input, output, frames)
    }

    fun reset(sampleRate: Double, maxBufferSize: Int) {
        NamNative.nativeReset(handle, sampleRate, maxBufferSize)
    }

    override fun close() {
        NamNative.nativeDestroy(handle)
    }
}