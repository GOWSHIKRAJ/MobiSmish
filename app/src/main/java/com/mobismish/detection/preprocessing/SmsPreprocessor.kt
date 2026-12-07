package com.mobismish.detection.preprocessing

object SmsPreprocessor {

    /** Clean and normalize SMS text for classification */
    fun preprocess(text: String?): String {
        if (text.isNullOrBlank()) return ""

        var cleaned = text.trim()
        cleaned = cleaned.replace(" ", " ")
        cleaned = cleaned.replace("\\s+", " ")
        cleaned = cleaned.trim()
        return cleaned
    }

    /** Extract suspicious URL patterns from SMS text */
    fun extractUrls(text: String?): List<String> {
        if (text.isNullOrBlank()) return emptyList()
        val urls = mutableListOf<String>()
        val pattern = Regex("(https?|ftp)://[^\\s/$.?#].[^\\s]*")
        pattern.find(text).forEach { urls.add(it.value) }
        return urls
    }

    /** Extract Tamil script characters from text */
    fun extractTamil(text: String?): String {
        if (text.isNullOrBlank()) return ""
        return text.filter { it.code in 0x0B80..0x0BFF }
    }

    /** Check if text contains urgency language */
    fun containsUrgency(text: String?): Boolean {
        if (text.isNullOrBlank()) return false
        val lower = text.lowercase()
        val urgencyKeywords = listOf("urgent", "immediately", "blocked", "suspended", "expire", "expired", "verify", "confirm", "disabled")
        return urgencyKeywords.any { lower.contains(it) }
    }

    /** Check if text contains KYC/verification impersonation */
    fun containsKycLanguage(text: String?): Boolean {
        if (text.isNullOrBlank()) return false
        val lower = text.lowercase()
        val kycKeywords = listOf("kyc", "know your customer", "account verification", "update profile", "verify account")
        return kycKeywords.any { lower.contains(it) }
    }

    /** Check if text contains suspicious URL indicators */
    fun containsSuspiciousUrl(text: String?): Boolean {
        if (text.isNullOrBlank()) return false
        val patterns = listOf("bit.ly", "tinyurl", "short.link", "go.gl", "t.co", "phish", "fake", "scam", "malware")
        val lower = text.lowercase()
        return patterns.any { lower.contains(it) }
    }

    /** Check if text contains OTP manipulation */
    fun containsOtpManipulation(text: String?): Boolean {
        if (text.isNullOrBlank()) return false
        val lower = text.lowercase()
        val otpKeywords = listOf("otp", "one-time password", "verification code", "send code", "confirm code")
        return otpKeywords.any { lower.contains(it) }
    }

    /** Check if text contains fake reward/prize language */
    fun containsFakeReward(text: String?): Boolean {
        if (text.isNullOrBlank()) return false
        val lower = text.lowercase()
        val rewardKeywords = listOf("winner", "prize", "lottery", "award", "selected", "you have won", "congratulations")
        return rewardKeywords.any { lower.contains(it) }
    }

    /** Calculate risk score based on detection signals */
    fun calculateRiskScore(text: String?, urls: List<String>): Float {
        var score = 0.0f
        if (text == null) return score

        val lower = text.lowercase()

        if (containsUrgency(text)) score += 0.2f
        if (containsKycLanguage(text)) score += 0.25f
        if (containsSuspiciousUrl(text) || urls.isNotEmpty()) score += 0.3f
        if (containsOtpManipulation(text)) score += 0.15f
        if (containsFakeReward(text)) score += 0.2f

        return if (score > 1.0f) 1.0f else score
    }
}