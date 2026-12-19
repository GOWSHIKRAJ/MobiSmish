package com.mobismish.app.detect

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import android.util.Log
import java.io.Reader
import java.nio.LongBuffer
import java.nio.channels.FileChannel
import java.util.Properties

/** The model's cut-off points, chosen on validation messages during training. */
class ModelSettings(reader: Reader) {
    private val values = Properties().apply { reader.use(::load) }
    val prefix: String = values.getProperty("prefix")
    val maxTokens: Int = values.getProperty("maxTokens").toInt()

    /** Above this, scam is the more likely answer. */
    val likelyScamFrom: Float = values.getProperty("likelyScamFrom").toFloat()
    val suspiciousFrom: Float = values.getProperty("suspiciousFrom").toFloat()
    val scamFrom: Float = values.getProperty("scamFrom").toFloat()
}

/**
 * Detection layer 2: the fine-tuned indic-e5-small model, run on the phone with ONNX Runtime.
 * It is loaded when first needed and can be unloaded again to free memory.
 */
class ScamModel(private val context: Context) {
    private class Loaded(val session: OrtSession, val tokenizer: Tokenizer)

    private var loaded: Loaded? = null

    val settings by lazy { ModelSettings(asset("settings.properties")) }

    /** A number from 0 (looks genuine) to 1 (looks like a scam). */
    @Synchronized
    fun score(message: String): Float {
        val model = loaded ?: load().also { loaded = it }
        return run(model, model.tokenizer.encode(TextCleaner.clean(message)))
    }

    @Synchronized
    fun unload() {
        val model = loaded ?: return
        loaded = null
        model.session.close()
        Log.i("ScamModel", "Unloaded")
    }

    private fun run(model: Loaded, tokens: LongArray): Float {
        val environment = OrtEnvironment.getEnvironment()
        val shape = longArrayOf(1, tokens.size.toLong())
        OnnxTensor.createTensor(environment, LongBuffer.wrap(tokens), shape).use { ids ->
            val ones = LongBuffer.wrap(LongArray(tokens.size) { 1L })
            OnnxTensor.createTensor(environment, ones, shape).use { mask ->
                model.session.run(mapOf("input_ids" to ids, "attention_mask" to mask)).use { output ->
                    val score = (output[0].value as FloatArray)[0]
                    check(score in 0f..1f) { "The model returned $score" }
                    return score
                }
            }
        }
    }

    private fun load(): Loaded {
        val started = System.nanoTime()
        // The model is stored uncompressed in the APK, so it can be read without copying it first.
        val bytes = context.assets.openFd("$FOLDER/mobismish.onnx").use { file ->
            file.createInputStream().use {
                it.channel.map(FileChannel.MapMode.READ_ONLY, file.startOffset, file.declaredLength)
            }
        }
        val session = OrtSession.SessionOptions().use { options ->
            options.setIntraOpNumThreads(THREADS)
            OrtEnvironment.getEnvironment().createSession(bytes, options)
        }
        val sessionMs = (System.nanoTime() - started) / 1_000_000
        val tokenizer = Tokenizer(
            context.assets.open("$FOLDER/vocabulary.bin").use { it.readBytes() },
            settings.prefix, settings.maxTokens,
        )
        Log.i("ScamModel", "Loaded in ${(System.nanoTime() - started) / 1_000_000} ms (model $sessionMs ms)")
        return Loaded(session, tokenizer)
    }

    private fun asset(name: String) = context.assets.open("$FOLDER/$name").bufferedReader()

    private companion object {
        const val FOLDER = "model"
        const val THREADS = 4
    }
}
