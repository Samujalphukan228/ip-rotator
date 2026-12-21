package com.iprotator.app.vpn

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

/** Returns the public IP as seen by the internet, or null if it could not be fetched. */
suspend fun fetchPublicIp(timeoutMs: Int = 3500): String? = withContext(Dispatchers.IO) {
    var connection: HttpURLConnection? = null
    try {
        connection = (URL("https://api.ipify.org").openConnection() as HttpURLConnection).apply {
            connectTimeout = timeoutMs
            readTimeout = timeoutMs
            requestMethod = "GET"
            setRequestProperty("Accept", "text/plain")
        }
        if (connection.responseCode == HttpURLConnection.HTTP_OK) {
            val text = connection.inputStream.bufferedReader().use { it.readText() }.trim()
            if (text.isNotEmpty() && text.length <= 45 && text.matches(Regex("[0-9a-fA-F:.]+"))) text else null
        } else {
            null
        }
    } catch (_: Exception) {
        null
    } finally {
        connection?.disconnect()
    }
}
