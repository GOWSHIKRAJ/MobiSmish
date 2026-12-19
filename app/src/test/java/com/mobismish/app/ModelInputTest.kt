package com.mobismish.app

import com.mobismish.app.detect.ModelSettings
import com.mobismish.app.detect.TextCleaner
import com.mobismish.app.detect.Tokenizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The app must prepare text exactly as Python did for training. */
class ModelInputTest {
    private fun lines(name: String) =
        javaClass.getResourceAsStream("/$name")!!.bufferedReader().readLines().map { it.split('\t') }

    private fun unescape(text: String) = Regex("""\\(.)""").replace(text) {
        when (val c = it.groupValues[1]) { "n" -> "\n"; "r" -> "\r"; "t" -> "\t"; else -> c }
    }

    @Test
    fun `cleaning gives the same text as Python`() {
        val checks = lines("cleaning_checks.tsv")
        assertTrue(checks.size > 600)
        checks.forEach { (raw, expected) -> assertEquals(expected, TextCleaner.clean(unescape(raw))) }
    }

    @Test
    fun `tokenizer gives the same numbers as Python`() {
        val assets = File("src/main/assets/model")
        val settings = ModelSettings(File(assets, "settings.properties").reader())
        val tokenizer = Tokenizer(
            File(assets, "vocabulary.bin").readBytes(), settings.prefix, settings.maxTokens,
        )
        val checks = lines("model_checks.tsv")
        assertTrue(checks.size > 200)
        checks.forEach { (text, ids) ->
            assertEquals(text, ids, tokenizer.encode(unescape(text)).joinToString(" "))
        }
    }
}
