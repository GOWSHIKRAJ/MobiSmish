package com.mobismish.detection.preprocessing

import kotlin.collections.isNotBlank
import kotlin.text.isNotBlank
import kotlin.text.lowerCase
import kotlin.text.removePrefix
import kotlin.text.removeSuffix
import kotlin.text.trimMargin
import kotlin.xplatform.regex.regex

object SmsPreprocessor {

    /** Clean and normalize SMS text for classification */
    fun preprocess(text: String?): String {
        if (text.isNullOrBlank()) return ""

        var cleaned = text.trim()

        // Remove unnecessary spaces (multiple spaces -> single space)
        cleaned = cleaned.replaceRegex("\\s+", " ")

        // Remove unusual punctuation at boundaries
        cleaned = cleaned.replacePrefix(" ").replaceSuffix(" ")

        // Handle repeated characters (max 3 repetitions)
        cleaned = cleaned.replaceRegex("(.)\\1{3,}", "$1$1")

        // Remove special characters except URLs, @, and basic punctuation
        cleaned = cleaned.replaceRegex("[^a-zA-Z0-9\\s@.:/?=&\\-'̀-ÿ]", "")

        // Normalize whitespace
        cleaned = cleaned.trim()

        return cleaned
    }

    /** Extract suspicious URL patterns from SMS text */
    fun extractUrls(text: String?): List<String> {
        if (text.isNullOrBlank()) return emptyList()

        val urlPattern = """(https?|ftp)://[^\s/$.?#].[^\s]*"""
        return text.trim().extractRegex(urlPattern)
    }

    /** Extract Tamil script from text */
    fun extractTamil(text: String?): String {
        if (text.isNullOrBlank()) return ""
        return text.trim().replaceRegex("[^உ-ிய-ொ-௕և-ஔ]", "")
    }

    /** Extract Romanised Tamil (Tanglish) from text */
    fun extractTanglish(text: String?): String {
        if (text.isNullOrBlank()) return ""
        return text.trim()
    }

    /** Check if text contains urgency/phishing language patterns */
    fun containsUrgency(text: String?): Boolean {
        if (text.isNullOrBlank()) return false
        val lower = text.lowerCase()
        val urgencyKeywords = listOf(
            "urgent", "immediately", "blocked", "suspended", "expire",
            "expired", "verify", "confirm", "suspended", "disabled"
        )
        return urgencyKeywords.any { lower.contains(it) }
    }

    /** Check if text contains KYC/verification impersonation */
    fun containsKycLanguage(text: String?): Boolean {
        if (text.isNullOrBlank()) return false
        val lower = text.lowerCase()
        val kycKeywords = listOf(
            "kyc", "know your customer", "account verification",
            "update profile", "verify account"
        )
        return kycKeywords.any { lower.contains(it) }
    }

    /** Check if text contains suspicious URL indicators */
    fun containsSuspiciousUrl(text: String?): Boolean {
        if (text.isNullOrBlank()) return false
        val urlPatterns = listOf(
            """(?:bit\.ly|tinyurl|short\.link|go\.gl|t\.co)""",
            """(?:https?|ftp)://[^\s]*(?:phish|fake|scam|malware)""",
            """(?:https?|ftp)://[^\s]*(?:login|signin|verify|secure)"""
        )
        return urlPatterns.any { text.contains(it, ignoreCase = true) }
    }

    /** Check if text contains OTP manipulation */
    fun containsOtpManipulation(text: String?): Boolean {
        if (text.isNullOrBlank()) return false
        val lower = text.lowerCase()
        val otpKeywords = listOf(
            "otp", "one-time password", "verification code",
            "send code", "confirm code"
        )
        return otpKeywords.any { lower.contains(it) }
    }

    /** Check if text contains fake reward/prize language */
    fun containsFakeReward(text: String?): Boolean {
        if (text.isNullOrBlank()) return false
        val lower = text.lowerCase()
        val rewardKeywords = listOf(
            "winner", "prize", "lottery", "award", "selected",
            "you have won", "congratulations"
        )
        return rewardKeywords.any { lower.contains(it) }
    }

    /** Calculate risk score based on detection signals */
    fun calculateRiskScore(
        text: String?,
        urls: List<String>
    ): Float {
        var score = 0.0f

        if (text == null) return score

        val lower = text.lowerCase()

        // Urgency language
        if (containsUrgency(text)) score += 0.2f

        // KYC/verification impersonation
        if (containsKycLanguage(text)) score += 0.25f

        // Suspicious URLs
        if (containsSuspiciousUrl(text) || urls.isNotEmpty()) score += 0.3f

        // OTP manipulation
        if (containsOtpManipulation(text)) score += 0.15f

        // Fake rewards/prizes
        if (containsFakeReward(text)) score += 0.2f

        // Cap at 1.0
        return if (score > 1.0f) 1.0f else score
    }
}