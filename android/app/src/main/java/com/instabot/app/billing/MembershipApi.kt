package com.instabot.app.billing

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URI
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class MembershipApi(context: Context) {
    private val prefs = context.getSharedPreferences("instabot_membership", Context.MODE_PRIVATE)
    var baseUrl: String
        get() = prefs.getString("base", "").orEmpty()
        private set(value) { prefs.edit().putString("base", value).apply() }

    fun configure(url: String) {
        val uri = URI(url.trim().trimEnd('/'))
        require(uri.scheme == "https" && !uri.host.isNullOrBlank() && uri.userInfo == null &&
            uri.query == null && uri.fragment == null && (uri.path.isNullOrEmpty() || uri.path == "/")) {
            "Enter the HTTPS backend address, for example https://your-service.onrender.com"
        }
        val normalized = uri.toString().trimEnd('/')
        if (normalized != baseUrl) logout()
        baseUrl = normalized
    }

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val existing = store.getKey("instabot_membership_token", null) as? SecretKey
        if (existing != null) return existing
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder("instabot_membership_token", KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
        }.generateKey()
    }
    private fun token(): String = runCatching {
        val encrypted = prefs.getString("token", null) ?: return@runCatching ""
        val iv = Base64.decode(prefs.getString("iv", ""), Base64.NO_WRAP)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, iv))
        String(cipher.doFinal(Base64.decode(encrypted, Base64.NO_WRAP)), Charsets.UTF_8)
    }.getOrDefault("")
    fun loggedIn() = token().isNotBlank()
    fun logout() { prefs.edit().remove("token").remove("iv").apply() }

    suspend fun login(email: String, password: String, register: Boolean) {
        val result = request(if (register) "/api/auth/register" else "/api/auth/login", JSONObject().put("email", email).put("password", password), false)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val encrypted = cipher.doFinal(result.getString("token").toByteArray(Charsets.UTF_8))
        prefs.edit().putString("iv", Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
            .putString("token", Base64.encodeToString(encrypted, Base64.NO_WRAP)).apply()
    }
    suspend fun status() = request("/api/billing/status")
    suspend fun checkout(): String {
        val url = request("/api/billing/checkout", JSONObject()).getString("checkoutUrl")
        val target = URI(url); val backend = URI(baseUrl)
        require(target.scheme == "https" && target.host == backend.host && target.port == backend.port && target.userInfo == null) { "Unexpected checkout address" }
        return url
    }
    private suspend fun request(path: String, body: JSONObject? = null, authenticated: Boolean = true): JSONObject = withContext(Dispatchers.IO) {
        require(baseUrl.isNotBlank()) { "Save your backend address first" }
        val connection = URI(baseUrl + path).toURL().openConnection() as HttpURLConnection
        connection.instanceFollowRedirects = false
        connection.connectTimeout = 20000; connection.readTimeout = 120000
        connection.requestMethod = if (body == null) "GET" else "POST"
        connection.setRequestProperty("Accept", "application/json")
        if (authenticated) {
            val auth = token(); require(auth.isNotBlank()) { "Sign in first" }
            connection.setRequestProperty("Authorization", "Bearer $auth")
        }
        try {
            if (body != null) {
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json")
                connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            val result = runCatching { JSONObject(text) }.getOrElse { JSONObject().put("error", "Backend returned HTTP $code. Check its address and deployment.") }
            if (code == 401) logout()
            check(code in 200..299) { result.optString("error", "Request failed: $code") }
            result
        } finally { connection.disconnect() }
    }
}
