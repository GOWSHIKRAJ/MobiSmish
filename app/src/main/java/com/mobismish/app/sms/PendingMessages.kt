package com.mobismish.app.sms

import android.util.Log
import org.json.JSONException
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.util.UUID

/**
 * Android hands over each SMS only once. This keeps a private copy while a message is being
 * checked, so that it is not lost if the app is stopped at that moment.
 */
class PendingMessages(private val folder: File) {
    class Pending(
        val file: File,
        val address: String,
        val body: String,
        val sentAt: Long,
        val subscriptionId: Int,
    )

    /** Returns null if the copy could not be written; the message is then handled without one. */
    fun add(address: String, body: String, sentAt: Long, subscriptionId: Int): File? = try {
        folder.mkdirs()
        val json = JSONObject()
            .put("address", address).put("body", body)
            .put("sentAt", sentAt).put("subscriptionId", subscriptionId)
        // Written under another name first, so that a half-written file is never read.
        val unfinished = File(folder, "${UUID.randomUUID()}.tmp")
        unfinished.writeText(json.toString())
        val file = File(folder, "${unfinished.nameWithoutExtension}.json")
        if (unfinished.renameTo(file)) file else null
    } catch (e: IOException) {
        Log.e("PendingMessages", "Could not keep a copy", e)
        null
    }

    fun files(): List<File> = folder.listFiles { file -> file.extension == "json" }.orEmpty().toList()

    fun read(file: File): Pending? = try {
        val json = JSONObject(file.readText())
        Pending(
            file, json.getString("address"), json.getString("body"),
            json.getLong("sentAt"), json.getInt("subscriptionId"),
        )
    } catch (e: IOException) {
        Log.e("PendingMessages", "Could not read a copy", e)
        null
    } catch (e: JSONException) {
        Log.e("PendingMessages", "Could not read a copy", e)
        null
    }
}
