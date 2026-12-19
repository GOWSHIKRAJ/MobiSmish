package com.mobismish.app

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import com.mobismish.app.detect.Level
import com.mobismish.app.detect.ModelSettings
import com.mobismish.app.detect.RuleEngine
import com.mobismish.app.detect.ScamDetector
import com.mobismish.app.detect.TextCleaner
import com.mobismish.app.detect.Tokenizer
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.util.Locale

/**
 * Measures the rules, the AI model and both together with the app's own code, for the report:
 *
 *   gradlew testDebugUnitTest --tests "*SystemEvaluation" -Pevaluate=true
 *
 * The data sets hide links as "<url>" and have no senders, so the rules get less to work with here
 * than in real use. Their results are a lower limit.
 */
class SystemEvaluation {
    private class Row(val text: String, val scam: Boolean, val group: String)

    @Test
    fun compare() {
        assumeTrue(System.getProperty("evaluate") == "true")
        val assets = File("src/main/assets/model")
        val settings = ModelSettings(File(assets, "settings.properties").reader())
        val tokenizer = Tokenizer(
            File(assets, "vocabulary.bin").readBytes(), settings.prefix, settings.maxTokens,
        )
        val environment = OrtEnvironment.getEnvironment()
        val session = environment.createSession(File(assets, "mobismish.onnx").path)

        fun score(text: String): Float {
            val ids = arrayOf(tokenizer.encode(TextCleaner.clean(text)))
            val ones = arrayOf(LongArray(ids[0].size) { 1L })
            OnnxTensor.createTensor(environment, ids).use { input ->
                OnnxTensor.createTensor(environment, ones).use { mask ->
                    session.run(mapOf("input_ids" to input, "attention_mask" to mask)).use {
                        return (it[0].value as FloatArray)[0]
                    }
                }
            }
        }

        val lines = mutableListOf(
            "part,system,action,group,messages,scams,caught,genuine,wrongly_flagged,precision,recall,f1",
        )
        for (part in listOf("val", "test")) {
            val rows = read(File("../ml/data/built/$part.csv"))
            val levels = rows.map { row ->
                val rules = RuleEngine.check(sender = "", row.text)
                val score = score(row.text)
                val model = when {
                    score >= settings.scamFrom -> Level.SCAM
                    score >= settings.suspiciousFrom -> Level.SUSPICIOUS
                    else -> Level.SAFE
                }
                // The data sets have no senders, so each message is judged like a stranger's.
                val both = ScamDetector.combine(rules, score, false, false, settings, senderIsStranger = true)
                mapOf("Rules" to rules.level, "AI model" to model, "Both" to both.level)
            }
            val groups = listOf("All Indian languages") + rows.map { it.group }.distinct()
            for (system in listOf("Rules", "AI model", "Both")) {
                for (action in listOf(Level.SUSPICIOUS, Level.SCAM)) {
                    for (group in groups) {
                        val chosen = rows.zip(levels).filter { (row, _) ->
                            row.group == group ||
                                group == "All Indian languages" && !row.group.startsWith("english")
                        }
                        val flagged = chosen.filter { (_, level) -> level.getValue(system) >= action }
                        val scams = chosen.count { it.first.scam }
                        val caught = flagged.count { it.first.scam }
                        val wrong = flagged.size - caught
                        val precision = if (flagged.isEmpty()) 0.0 else caught.toDouble() / flagged.size
                        val recall = caught.toDouble() / scams
                        val f1 = if (caught == 0) 0.0 else 2 * precision * recall / (precision + recall)
                        val name = if (action == Level.SCAM) "Quarantine" else "Warning or quarantine"
                        lines += "$part,$system,$name,$group,${chosen.size},$scams,$caught," +
                            "${chosen.size - scams},$wrong," +
                            "%.3f,%.3f,%.3f".format(Locale.ROOT, precision, recall, f1)
                    }
                }
            }
        }
        File("../ml/results/system_results.csv").writeText(lines.joinToString("\n", postfix = "\n"))
    }

    /**
     * Writes one line per message (label, AI score, rule result) for tuning in Python, and the
     * honest messages that the rules flag in the training set. The rules were written by hand and
     * never saw the training set, so it is fair to study their mistakes there; the test set stays
     * untouched until the end.
     */
    @Test
    fun export() {
        assumeTrue(System.getProperty("evaluate") == "true")
        val assets = File("src/main/assets/model")
        val settings = ModelSettings(File(assets, "settings.properties").reader())
        val tokenizer = Tokenizer(
            File(assets, "vocabulary.bin").readBytes(), settings.prefix, settings.maxTokens,
        )
        val environment = OrtEnvironment.getEnvironment()
        val session = environment.createSession(File(assets, "mobismish.onnx").path)
        fun score(text: String): Float {
            val ids = arrayOf(tokenizer.encode(TextCleaner.clean(text)))
            val ones = arrayOf(LongArray(ids[0].size) { 1L })
            OnnxTensor.createTensor(environment, ids).use { input ->
                OnnxTensor.createTensor(environment, ones).use { mask ->
                    session.run(mapOf("input_ids" to input, "attention_mask" to mask)).use {
                        return (it[0].value as FloatArray)[0]
                    }
                }
            }
        }
        fun quote(text: String) = "\"" + text.replace("\"", "\"\"") + "\""
        for (part in listOf("val", "test")) {
            val lines = mutableListOf("index,scam,group,score,rules,rule_score,signals")
            read(File("../ml/data/built/$part.csv")).forEachIndexed { i, row ->
                val rules = RuleEngine.check(sender = "", row.text)
                lines += listOf(
                    "$i", if (row.scam) "1" else "0", quote(row.group),
                    "%.6f".format(Locale.ROOT, score(row.text)), rules.level.name, "${rules.score}",
                    quote(rules.reasons.joinToString(" ") { it.signal.name }),
                ).joinToString(",")
            }
            File("../ml/results/scores_$part.csv").writeText(lines.joinToString("\n", postfix = "\n"))
        }
        val flagged = mutableListOf("group,rules,signals,text")
        read(File("../ml/data/built/train.csv")).filter { !it.scam }.forEach { row ->
            val rules = RuleEngine.check(sender = "", row.text)
            if (rules.level != Level.SAFE) {
                flagged += listOf(
                    quote(row.group), rules.level.name,
                    quote(rules.reasons.joinToString(" ") { "${it.signal.name}=${it.match}" }),
                    quote(row.text),
                ).joinToString(",")
            }
        }
        File("../ml/results/rules_train_false_alarms.csv")
            .writeText(flagged.joinToString("\n", postfix = "\n"))
    }

    private fun read(file: File): List<Row> {
        val rows = parseCsv(file.readText())
        val column = rows.first().withIndex().associate { (i, name) -> name to i }
        return rows.drop(1).map {
            val group = it[column.getValue("group")]
            val lang = it[column.getValue("lang")]
            Row(
                it[column.getValue("text")], it[column.getValue("label")] == "1",
                if (group.startsWith("english")) group else "$lang synthetic",
            )
        }
    }

    private fun parseCsv(text: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        val field = StringBuilder()
        var quoted = false
        var i = 0
        while (i < text.length) {
            val c = text[i]
            when {
                quoted && c == '"' && text.getOrNull(i + 1) == '"' -> { field.append('"'); i++ }
                c == '"' -> quoted = !quoted
                !quoted && (c == ',' || c == '\n') -> {
                    row += field.toString()
                    field.clear()
                    if (c == '\n') { rows += row; row = mutableListOf() }
                }
                !quoted && c == '\r' -> Unit
                else -> field.append(c)
            }
            i++
        }
        return rows
    }
}
