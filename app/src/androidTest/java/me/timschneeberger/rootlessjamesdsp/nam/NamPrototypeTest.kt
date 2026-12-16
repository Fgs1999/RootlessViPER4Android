package me.timschneeberger.rootlessjamesdsp.nam

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class NamPrototypeTest {
    @Test
    fun loadsLstmModelAndProcessesPcm() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val modelFile = File(context.cacheDir, "lstm.nam")
        context.assets.open("nam/lstm.nam").use { input ->
            modelFile.outputStream().use { output -> input.copyTo(output) }
        }

        NamEngine(modelFile.absolutePath, 48000.0, 512).use { engine ->
            assertTrue(engine.expectedSampleRate == 48000.0)
            assertTrue(engine.inputChannels == 1)
            assertTrue(engine.outputChannels == 1)

            val input = FloatArray(512) { index ->
                kotlin.math.sin(2.0 * Math.PI * 440.0 * index / 48000.0).toFloat()
            }
            val output = FloatArray(512)

            engine.process(input, output, 512)
            assertTrue(output.any { it != 0.0f })
            assertTrue(output.all { it.isFinite() })

            engine.process(input, output, 512)
            assertTrue(output.all { it.isFinite() })

            engine.reset(48000.0, 512)
        }
    }

    @Test
    fun rejectsInvalidModel() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val invalidModel = File(context.cacheDir, "invalid.nam")
        invalidModel.writeText("not a valid NAM model")

        var thrown = false
        try {
            NamEngine(invalidModel.absolutePath, 48000.0, 512).use { }
        } catch (exception: RuntimeException) {
            thrown = true
        }
        assertTrue(thrown)
    }
}