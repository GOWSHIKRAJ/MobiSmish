package com.mobismish.app.data

import com.mobismish.app.sms.Addresses
import kotlinx.coroutines.flow.Flow

/**
 * Remembers who sent a scam. Normal SMS apps forget: the next message from the same scammer lands
 * in the inbox again. Restoring a message from quarantine forgets its sender.
 */
class ScamSenders(private val dao: ScamSenderDao) {
    fun remember(address: String) = dao.add(ScamSender(key(address), System.currentTimeMillis()))

    fun forget(address: String) = dao.delete(key(address))

    fun contains(address: String): Boolean = dao.contains(key(address))

    fun observe(address: String): Flow<Boolean> = dao.observe(key(address))

    companion object {
        private val operatorPrefix = Regex("^[A-Z]{2}-")
        private val typeSuffix = Regex("-[A-Z]$")

        /**
         * The same sender written the same way: "+91 98765-43210" and "09876543210" are one number,
         * and "VM-FAKEBK-S" and "AD-FAKEBK" are one sender ID.
         */
        fun key(address: String): String {
            val number = Addresses.cleanNumber(address)
            if (number != null) {
                val digits = number.filter(Char::isDigit)
                return if (digits.length >= 10) digits.takeLast(10) else digits
            }
            return address.trim().uppercase().replace(operatorPrefix, "").replace(typeSuffix, "")
        }
    }
}
