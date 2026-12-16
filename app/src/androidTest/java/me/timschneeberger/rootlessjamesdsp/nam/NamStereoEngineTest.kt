package me.timschneeberger.rootlessjamesdsp.nam

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicInteger

@RunWith(AndroidJUnit4::class)
class NamStereoEngineTest {
    private fun modelFile(): File {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val f = File(context.cacheDir, "lstm.nam")
        if (!f.exists()) {
            context.assets.open("nam/lstm.nam").use { input ->
                f.outputStream().use { output -> input.copyTo(output) }
            }
        }
        return f
    }

    @Test
    fun dualMonoProcessesStereoBlock() {
        val mf = modelFile()
        NamStereoEngine(mf.absolutePath, 48000.0, 512).use { engine ->
            assertTrue(engine.expectedSampleRate == 48000.0)
            assertTrue(engine.inputChannels == 1)
            assertTrue(engine.outputChannels == 1)
            val frames = 256
            val input = FloatArray(frames * 2) { idx ->
                kotlin.math.sin(2.0 * Math.PI * 440.0 * (idx / 2) / 48000.0).toFloat()
            }
            val output = FloatArray(frames * 2)
            val r = engine.process(input, output, frames)
            assertTrue(r == 0)
            assertTrue(output.any { it != 0.0f })
            assertTrue(output.all { it.isFinite() })
        }
    }

    @Test
    fun processesBlocks256_512_1024() {
        val mf = modelFile()
        for (frames in listOf(256, 512, 1024)) {
            NamStereoEngine(mf.absolutePath, 48000.0, 512).use { engine ->
                val input = FloatArray(frames * 2) { idx ->
                    kotlin.math.sin(2.0 * Math.PI * 220.0 * (idx / 2) / 48000.0).toFloat()
                }
                val output = FloatArray(frames * 2)
                val r = engine.process(input, output, frames)
                assertTrue(r == 0)
                assertTrue(output.all { it.isFinite() })
            }
        }
    }

    @Test
    fun chunksBlocksLargerThanMaxBufferSize() {
        val mf = modelFile()
        NamStereoEngine(mf.absolutePath, 48000.0, 256).use { engine ->
            val frames = 1024
            val input = FloatArray(frames * 2) { idx ->
                kotlin.math.sin(2.0 * Math.PI * 330.0 * (idx / 2) / 48000.0).toFloat()
            }
            val output = FloatArray(frames * 2)
            val r = engine.process(input, output, frames)
            assertTrue(r == 0)
            assertTrue(output.all { it.isFinite() })
        }
    }

    @Test
    fun concurrentSetCloseStress() {
        val mf = modelFile()
        val engine = NamStereoEngine(mf.absolutePath, 48000.0, 512)
        val errors = AtomicInteger(0)
        val latch = CountDownLatch(2)
        val t1 = Thread {
            try {
                repeat(200) {
                    val input = FloatArray(64 * 2)
                    val output = FloatArray(64 * 2)
                    engine.process(input, output, 64)
                }
            } catch (e: Throwable) {
                errors.incrementAndGet()
            } finally {
                latch.countDown()
            }
        }
        val t2 = Thread {
            try {
                repeat(50) {
                    // simulate close/reopen by toggling inFlight safety: just call process on a fresh instance
                    NamStereoEngine(mf.absolutePath, 48000.0, 512).use { e2 ->
                        val input = FloatArray(32 * 2)
                        val output = FloatArray(32 * 2)
                        e2.process(input, output, 32)
                    }
                }
            } catch (e: Throwable) {
                errors.incrementAndGet()
            } finally {
                latch.countDown()
            }
        }
        t1.start()
        t2.start()
        latch.await()
        engine.close()
        assertTrue(errors.get() == 0)
    }
}
