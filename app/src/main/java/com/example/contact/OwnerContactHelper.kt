package com.example.contact

import android.content.Context
import android.content.Intent
import android.net.Uri

/**
 * Handles owner WhatsApp and Gmail/email purchase intents.
 * CRITICAL PRIVACY RULE: Never render the phone number or email address as visible text in user UI.
 */
object OwnerContactHelper {

    // Normalized Pakistan number (03462455545 -> 923462455545) and owner email used strictly inside intents.
    private const val DEFAULT_WHATSAPP_E164 = "923462455545"
    private const val DEFAULT_OWNER_EMAIL = "aneesmalik1172@gmail.com"

    fun normalizePakistanWhatsApp(rawNumber: String): String {
        val digits = rawNumber.filter { it.isDigit() }
        return when {
            digits.startsWith("92") -> digits
            digits.startsWith("0") && digits.length >= 10 -> "92" + digits.drop(1)
            digits.isNotBlank() -> digits
            else -> DEFAULT_WHATSAPP_E164
        }
    }

    fun buildWhatsAppMessage(userId: String, selectedPlanLabel: String): String =
        """
        Hello NET FAST Owner,
        I want to purchase NET FAST Premium.
        My NET FAST User ID: $userId
        Selected Plan: $selectedPlanLabel
        Please provide payment instructions and activate my Premium subscription.
        Thank you.
        """.trimIndent()

    fun buildEmailSubject(): String = "NET FAST Premium Purchase Request"

    fun buildEmailBody(userId: String, selectedPlanLabel: String): String =
        """
        Hello NET FAST Owner,
        I want to purchase NET FAST Premium.
        My User ID: $userId
        Selected Plan: $selectedPlanLabel
        Please provide payment instructions and activation details.
        Thank you.
        """.trimIndent()

    fun createWhatsAppIntent(
        userId: String,
        selectedPlanLabel: String,
        configuredNumber: String? = null,
    ): Intent {
        val e164 = normalizePakistanWhatsApp(configuredNumber ?: DEFAULT_WHATSAPP_E164)
        val encodedText = Uri.encode(buildWhatsAppMessage(userId, selectedPlanLabel))
        val uri = Uri.parse("https://wa.me/$e164?text=$encodedText")
        return Intent(Intent.ACTION_VIEW, uri)
    }

    fun createEmailIntent(
        userId: String,
        selectedPlanLabel: String,
        configuredEmail: String? = null,
        preferGmailPackage: Boolean = true,
    ): Intent {
        val targetEmail = configuredEmail?.takeIf { it.contains("@") } ?: DEFAULT_OWNER_EMAIL
        return Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:")).apply {
            putExtra(Intent.EXTRA_EMAIL, arrayOf(targetEmail))
            putExtra(Intent.EXTRA_SUBJECT, buildEmailSubject())
            putExtra(Intent.EXTRA_TEXT, buildEmailBody(userId, selectedPlanLabel))
            if (preferGmailPackage) {
                setPackage("com.google.android.gm")
            }
        }
    }

    fun launchWhatsApp(
        context: Context,
        userId: String,
        selectedPlanLabel: String,
        configuredNumber: String? = null,
    ): Boolean {
        val pm = context.packageManager
        val intent = createWhatsAppIntent(userId, selectedPlanLabel, configuredNumber)
        // Prefer official WhatsApp or WhatsApp Business if installed, else browser/wa.me handler
        for (pkg in listOf("com.whatsapp", "com.whatsapp.w4b")) {
            val pkgIntent = Intent(intent).setPackage(pkg)
            if (pkgIntent.resolveActivity(pm) != null) {
                context.startActivity(pkgIntent)
                return true
            }
        }
        return if (intent.resolveActivity(pm) != null) {
            context.startActivity(intent)
            true
        } else {
            false
        }
    }

    fun launchEmail(
        context: Context,
        userId: String,
        selectedPlanLabel: String,
        configuredEmail: String? = null,
    ): Boolean {
        val pm = context.packageManager
        val gmailIntent = createEmailIntent(userId, selectedPlanLabel, configuredEmail, preferGmailPackage = true)
        if (gmailIntent.resolveActivity(pm) != null) {
            context.startActivity(gmailIntent)
            return true
        }
        val genericIntent = createEmailIntent(userId, selectedPlanLabel, configuredEmail, preferGmailPackage = false)
        return if (genericIntent.resolveActivity(pm) != null) {
            context.startActivity(Intent.createChooser(genericIntent, "Send Purchase Request"))
            true
        } else {
            false
        }
    }
}
