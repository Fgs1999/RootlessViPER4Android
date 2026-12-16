package me.timschneeberger.rootlessjamesdsp.nam

object NamNative {
    init {
        System.loadLibrary("nam")
    }

    @JvmStatic
    external fun nativeCreate(modelPath: String, sampleRate: Double, maxBufferSize: Int): Long

    @JvmStatic
    external fun nativeExpectedSampleRate(handle: Long): Double

    @JvmStatic
    external fun nativeInputChannels(handle: Long): Int

    @JvmStatic
    external fun nativeOutputChannels(handle: Long): Int

    @JvmStatic
    external fun nativeMaxBufferSize(handle: Long): Int

    @JvmStatic
    external fun nativeProcess(handle: Long, input: FloatArray, output: FloatArray, frames: Int): Int

    @JvmStatic
    external fun nativeReset(handle: Long, sampleRate: Double, maxBufferSize: Int)

    @JvmStatic
    external fun nativeDestroy(handle: Long)
}