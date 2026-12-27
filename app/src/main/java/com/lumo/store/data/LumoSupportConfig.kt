package com.lumo.store.data

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import java.net.URLEncoder

/**
 * Creator & community support channels for Lumo Store (Direct UPI + Cashfree gateway option).
 */
object LumoSupportConfig {
    const val CREATOR_NAME = "Aditya Saini"
    const val CREATOR_HANDLE = "adityasaini404"
    const val CREATOR_UPI_ID = "adityasaini404@ptaxis"

    // Optional hosted Cashfree Payment Form URL from Cashfree Merchant Dashboard
    // (e.g. "https://payments.cashfree.com/forms/lumostore"). When blank, Cashfree option
    // opens Cashfree Payments / guides cleanly alongside instant UPI checkout.
    const val CASHFREE_PAYMENT_URL = ""
    const val GITHUB_SPONSORS_REPO = "https://github.com/adityasaini404/LumoStore"

    val presetAmountsInr: List<Int> = listOf(29, 49, 99, 199)

    fun buildUpiPayUrl(amountInr: Int? = null, note: String = "Support Lumo Store"): String {
        fun enc(v: String) = URLEncoder.encode(v, "UTF-8").replace("+", "%20")
        return buildString {
            append("upi://pay?pa=").append(enc(CREATOR_UPI_ID))
            append("&pn=").append(enc(CREATOR_NAME))
            append("&cu=INR")
            append("&tn=").append(enc(note))
            if (amountInr != null && amountInr > 0) {
                append("&am=").append(amountInr)
            }
        }
    }

    fun copyUpiId(context: Context) {
        runCatching {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            cm?.setPrimaryClip(ClipData.newPlainText("UPI ID", CREATOR_UPI_ID))
            Toast.makeText(context, "Copied UPI ID: $CREATOR_UPI_ID", Toast.LENGTH_SHORT).show()
        }
    }

    fun launchUpiPayment(context: Context, amountInr: Int? = null, note: String = "Support Lumo Store") {
        val uri = Uri.parse(buildUpiPayUrl(amountInr = amountInr, note = note))
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching {
            context.startActivity(Intent.createChooser(intent, "Pay $CREATOR_NAME via UPI"))
        }.onFailure {
            copyUpiId(context)
            Toast.makeText(
                context,
                "No UPI app found — UPI ID $CREATOR_UPI_ID copied to clipboard",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    fun launchCashfreeSupport(context: Context, amountInr: Int? = null) {
        val configuredUrl = CASHFREE_PAYMENT_URL.trim()
        if (configuredUrl.startsWith("https://", ignoreCase = true)) {
            val targetUrl = if (amountInr != null && amountInr > 0 && !configuredUrl.contains("amount=")) {
                val sep = if (configuredUrl.contains("?")) "&" else "?"
                "$configuredUrl${sep}amount=$amountInr"
            } else configuredUrl
            runCatching {
                context.startActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                )
                return
            }
        }
        // Fallback when hosted Cashfree form URL isn't configured yet: open Cashfree Payments or launch UPI
        copyUpiId(context)
        launchUpiPayment(
            context = context,
            amountInr = amountInr,
            note = "Support $CREATOR_NAME (Lumo Store)"
        )
    }
}
