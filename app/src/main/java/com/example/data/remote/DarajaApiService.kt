package com.example.data.remote

import android.util.Base64
import com.example.BuildConfig
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Query
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class DarajaTokenResponse(
    @Json(name = "access_token") val accessToken: String?,
    @Json(name = "expires_in") val expiresIn: String?
)

@JsonClass(generateAdapter = true)
data class StkPushRequest(
    @Json(name = "BusinessShortCode") val businessShortCode: String,
    @Json(name = "Password") val password: String,
    @Json(name = "Timestamp") val timestamp: String,
    @Json(name = "TransactionType") val transactionType: String = "CustomerPayBillOnline",
    @Json(name = "Amount") val amount: Int,
    @Json(name = "PartyA") val partyA: String,
    @Json(name = "PartyB") val partyB: String,
    @Json(name = "PhoneNumber") val phoneNumber: String,
    @Json(name = "CallBackURL") val callBackUrl: String,
    @Json(name = "AccountReference") val accountReference: String,
    @Json(name = "TransactionDesc") val transactionDesc: String
)

@JsonClass(generateAdapter = true)
data class StkPushResponse(
    @Json(name = "MerchantRequestID") val merchantRequestId: String?,
    @Json(name = "CheckoutRequestID") val checkoutRequestId: String?,
    @Json(name = "ResponseCode") val responseCode: String?,
    @Json(name = "ResponseDescription") val responseDescription: String?,
    @Json(name = "CustomerMessage") val customerMessage: String?
)

@JsonClass(generateAdapter = true)
data class StkQueryRequest(
    @Json(name = "BusinessShortCode") val businessShortCode: String,
    @Json(name = "Password") val password: String,
    @Json(name = "Timestamp") val timestamp: String,
    @Json(name = "CheckoutRequestID") val checkoutRequestId: String
)

@JsonClass(generateAdapter = true)
data class StkQueryResponse(
    @Json(name = "ResponseCode") val responseCode: String?,
    @Json(name = "ResponseDescription") val responseDescription: String?,
    @Json(name = "MerchantRequestID") val merchantRequestId: String?,
    @Json(name = "CheckoutRequestID") val checkoutRequestId: String?,
    @Json(name = "ResultCode") val resultCode: String?,
    @Json(name = "ResultDesc") val resultDesc: String?
)

interface DarajaApiService {
    @GET("oauth/v1/generate")
    suspend fun getAccessToken(
        @Header("Authorization") basicAuth: String,
        @Query("grant_type") grantType: String = "client_credentials"
    ): DarajaTokenResponse

    @POST("mpesa/stkpush/v1/processrequest")
    suspend fun initiateStkPush(
        @Header("Authorization") bearerAuth: String,
        @Body request: StkPushRequest
    ): StkPushResponse

    @POST("mpesa/stkpushquery/v1/query")
    suspend fun queryStkStatus(
        @Header("Authorization") bearerAuth: String,
        @Body request: StkQueryRequest
    ): StkQueryResponse
}

object DarajaClient {
    private const val SANDBOX_BASE_URL = "https://sandbox.safaricom.co.ke/"

    fun hasLiveCredentials(): Boolean {
        val key = BuildConfig.DARAJA_CONSUMER_KEY
        val secret = BuildConfig.DARAJA_CONSUMER_SECRET
        val passkey = BuildConfig.DARAJA_PASSKEY
        return key.isNotBlank() &&
            secret.isNotBlank() &&
            passkey.isNotBlank() &&
            !key.startsWith("YOUR_") &&
            !secret.startsWith("YOUR_") &&
            !passkey.startsWith("YOUR_")
    }

    fun buildTimestamp(date: Date = Date()): String =
        SimpleDateFormat("yyyyMMddHHmmss", Locale.US).format(date)

    fun buildStkPassword(shortCode: String, passkey: String, timestamp: String): String {
        val raw = "$shortCode$passkey$timestamp"
        return Base64.encodeToString(raw.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
    }

    fun buildBasicAuthHeader(consumerKey: String, consumerSecret: String): String {
        val creds = "$consumerKey:$consumerSecret"
        return "Basic " + Base64.encodeToString(creds.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
    }

    fun normalizeKenyanPhone(phone: String): String {
        val digits = phone.filter { it.isDigit() }
        return when {
            digits.startsWith("254") && digits.length == 12 -> digits
            digits.startsWith("0") && digits.length == 10 -> "254" + digits.drop(1)
            digits.length == 9 && (digits.startsWith("7") || digits.startsWith("1")) -> "254$digits"
            else -> digits
        }
    }

    val api: DarajaApiService by lazy {
        val logger = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
        }
        val okHttp = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .addInterceptor(logger)
            .build()
        val moshi = Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()
        Retrofit.Builder()
            .baseUrl(SANDBOX_BASE_URL)
            .client(okHttp)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(DarajaApiService::class.java)
    }
}
