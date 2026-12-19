package com.mobismish.app

import android.Manifest
import android.app.Application
import android.app.role.RoleManager
import android.content.ContentProvider
import android.content.ContentUris
import android.content.ContentValues
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import android.provider.Telephony.Sms
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowContentResolver

/** A small copy of Android's SMS storage, which Robolectric does not have. */
class FakeSmsProvider : ContentProvider() {
    private val database = SQLiteDatabase.create(null).apply {
        execSQL(
            "CREATE TABLE sms (_id INTEGER PRIMARY KEY AUTOINCREMENT, thread_id INTEGER, address TEXT, " +
                "body TEXT, date INTEGER, date_sent INTEGER, type INTEGER, read INTEGER DEFAULT 0, " +
                "seen INTEGER DEFAULT 0, sub_id INTEGER)",
        )
        execSQL("CREATE TABLE threads (_id INTEGER PRIMARY KEY AUTOINCREMENT, address TEXT UNIQUE)")
    }

    override fun onCreate() = true
    override fun getType(uri: Uri): String? = null

    private fun where(uri: Uri, selection: String?): String? {
        val id = uri.lastPathSegment?.toLongOrNull() ?: return selection
        return if (selection == null) "_id = $id" else "_id = $id AND ($selection)"
    }

    override fun query(
        uri: Uri, columns: Array<String>?, selection: String?, arguments: Array<String>?, order: String?,
    ): Cursor {
        if (uri.authority == "sms") {
            return database.query("sms", columns, where(uri, selection), arguments, null, null, order)
        }
        val address = uri.getQueryParameter("recipient").orEmpty()
        database.execSQL("INSERT OR IGNORE INTO threads (address) VALUES (?)", arrayOf(address))
        return database.rawQuery("SELECT _id FROM threads WHERE address = ?", arrayOf(address))
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri {
        val row = ContentValues(values)
        if (uri == Sms.Inbox.CONTENT_URI) row.put(Sms.TYPE, Sms.MESSAGE_TYPE_INBOX)
        return ContentUris.withAppendedId(Sms.CONTENT_URI, database.insertOrThrow("sms", null, row))
            .also(::changed)
    }

    override fun update(uri: Uri, values: ContentValues?, selection: String?, arguments: Array<String>?) =
        database.update("sms", values, where(uri, selection), arguments).also { changed(uri) }

    override fun delete(uri: Uri, selection: String?, arguments: Array<String>?) =
        database.delete("sms", where(uri, selection), arguments).also { changed(uri) }

    private fun changed(uri: Uri) {
        context!!.contentResolver.notifyChange(uri, null)
    }

    companion object {
        /** Makes MobiSmish the default SMS app of the simulated phone. */
        fun install(app: Application) {
            val provider =
                Robolectric.buildContentProvider(FakeSmsProvider::class.java).create("sms").get()
            ShadowContentResolver.registerProviderInternal("mms-sms", provider)
            shadowOf(app).grantPermissions(Manifest.permission.READ_SMS, Manifest.permission.SEND_SMS)
            shadowOf(app.getSystemService(RoleManager::class.java)).addHeldRole(RoleManager.ROLE_SMS)
        }
    }
}
