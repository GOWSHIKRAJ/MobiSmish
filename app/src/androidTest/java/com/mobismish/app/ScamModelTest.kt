package com.mobismish.app

import android.os.Debug
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.mobismish.app.detect.ScamModel
import com.mobismish.app.detect.TextCleaner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.abs

/** Runs the real model on the phone and compares its scores with the ones from Colab. */
@RunWith(AndroidJUnit4::class)
class ScamModelTest {
    private fun lines(name: String) =
        javaClass.getResourceAsStream("/$name")!!.bufferedReader().readLines().map { it.split('\t') }

    private fun unescape(text: String) = Regex("""\\(.)""").replace(text) {
        when (val c = it.groupValues[1]) { "n" -> "\n"; "r" -> "\r"; "t" -> "\t"; else -> c }
    }

    /** Android's regular expressions and Unicode tables differ from the PC's, so check here too. */
    @Test
    fun cleaningMatchesPython() {
        lines("cleaning_checks.tsv").forEach { (raw, expected) ->
            assertEquals(expected, TextCleaner.clean(unescape(raw)))
        }
    }

    @Test
    fun scoresMatchColab() {
        val model = ScamModel(InstrumentationRegistry.getInstrumentation().targetContext)
        val checks = lines("model_checks.tsv")
        val loadStarted = System.nanoTime()
        model.score("Hello")
        val firstMs = (System.nanoTime() - loadStarted) / 1_000_000

        val settings = model.settings
        fun level(score: Float) = when {
            score >= settings.scamFrom -> 2
            score >= settings.suspiciousFrom -> 1
            else -> 0
        }
        val times = ArrayList<Long>()
        val differences = ArrayList<Float>()
        var sameLevel = 0
        for ((text, _, expected) in checks) {
            val started = System.nanoTime()
            val score = model.score(unescape(text))
            times += (System.nanoTime() - started) / 1_000_000
            differences += abs(score - expected.toFloat())
            if (level(score) == level(expected.toFloat())) sameLevel++
        }
        val memoryMb = Debug.getPss() / 1024
        model.unload()
        times.sort()
        differences.sort()
        Log.i(
            "ScamModelTest",
            "first=${firstMs}ms median=${times[times.size / 2]}ms p95=${times[times.size * 95 / 100]}ms " +
                "max=${times.last()}ms memory=${memoryMb}MB sameLevel=$sameLevel/${checks.size} " +
                "difference median=${differences[differences.size / 2]} " +
                "p95=${differences[differences.size * 95 / 100]} max=${differences.last()}",
        )
        assertTrue("Same level for only $sameLevel", sameLevel >= checks.size * 0.97)
    }
}
