package com.deepshare.app.data

import com.deepshare.app.BuildConfig
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Panggilan langsung ke API Stripe memakai secret key TEST dari BuildConfig.
 * CATATAN: untuk aplikasi produksi/live, PaymentIntent HARUS dibuat oleh backend,
 * jangan pernah menaruh secret key live di dalam APK.
 */
object StripeApi {
    private val http = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    data class PaymentIntentResult(val clientSecret: String, val id: String)

    /** Minimum tagihan Stripe adalah $0.50 USD. */
    const val MIN_CHARGE_CENTS = 50L

    /** Buat PaymentIntent, kembalikan client_secret untuk PaymentSheet. */
    fun createPaymentIntent(amountCents: Long, description: String): PaymentIntentResult {
        val charge = maxOf(amountCents, MIN_CHARGE_CENTS)
        val body = FormBody.Builder()
            .add("amount", charge.toString())
            .add("currency", "usd")
            .add("description", description)
            .add("automatic_payment_methods[enabled]", "true")
            .build()
        val req = Request.Builder()
            .url("https://api.stripe.com/v1/payment_intents")
            .header("Authorization", "Bearer ${BuildConfig.STRIPE_SK}")
            .post(body)
            .build()
        http.newCall(req).execute().use { r ->
            val text = r.body?.string() ?: ""
            if (!r.isSuccessful) {
                val msg = runCatching {
                    JSONObject(text).getJSONObject("error").getString("message")
                }.getOrDefault("Stripe error ${r.code}")
                throw StripeException(msg)
            }
            val o = JSONObject(text)
            return PaymentIntentResult(o.getString("client_secret"), o.getString("id"))
        }
    }
}

class StripeException(message: String) : Exception(message)
