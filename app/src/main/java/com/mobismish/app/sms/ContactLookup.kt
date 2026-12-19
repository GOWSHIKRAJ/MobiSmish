package com.mobismish.app.sms

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.provider.ContactsContract.PhoneLookup
import java.util.concurrent.ConcurrentHashMap

data class Contact(val name: String, val number: String)

class ContactLookup(private val context: Context) {
    /** Address to contact name. An empty name means "not in contacts". */
    private val names = ConcurrentHashMap<String, String>()

    private val allowed: Boolean
        get() = context.checkSelfPermission(Manifest.permission.READ_CONTACTS) ==
            PackageManager.PERMISSION_GRANTED

    /** Contact name, or the address itself when there is no such contact. */
    fun nameFor(address: String): String = savedName(address).ifEmpty { address }

    fun isContact(address: String): Boolean = savedName(address).isNotEmpty()

    private fun savedName(address: String): String {
        if (!allowed || !Addresses.canReplyTo(address)) return ""
        return names.getOrPut(address) { find(address).orEmpty() }
    }

    /** Forget cached names so that contacts edited in another app are picked up. */
    fun refresh() = names.clear()

    private fun find(address: String): String? {
        val uri = Uri.withAppendedPath(PhoneLookup.CONTENT_FILTER_URI, Uri.encode(address))
        return context.contentResolver
            .query(uri, arrayOf(PhoneLookup.DISPLAY_NAME), null, null, null)
            ?.use { if (it.moveToFirst()) it.getString(0) else null }
    }

    fun search(text: String, limit: Int = 30): List<Contact> {
        if (!allowed || text.isBlank()) return emptyList()
        val uri = Uri.withAppendedPath(Phone.CONTENT_FILTER_URI, Uri.encode(text.trim()))
        val found = mutableListOf<Contact>()
        context.contentResolver.query(
            uri, arrayOf(Phone.DISPLAY_NAME, Phone.NUMBER), null, null, Phone.DISPLAY_NAME,
        )?.use { cursor ->
            while (cursor.moveToNext() && found.size < limit) {
                val number = cursor.getString(1) ?: continue
                found += Contact(cursor.getString(0) ?: number, number)
            }
        }
        // The same number is often stored twice (SIM + WhatsApp), with different spacing.
        return found.distinctBy { it.name to it.number.filter(Char::isDigit).takeLast(10) }
    }
}
