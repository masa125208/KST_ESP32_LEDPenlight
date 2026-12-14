package com.example.lightcontroller

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** http://host+path をGETしてJSONを返す。失敗(非2xx・例外・JSON不正)はnull。 */
suspend fun httpGetJson(host: String, path: String, connectMs: Int = 1500, readMs: Int = 3000): JSONObject? =
    withContext(Dispatchers.IO) {
        try {
            val c = URL("http://$host$path").openConnection() as HttpURLConnection
            c.connectTimeout = connectMs
            c.readTimeout = readMs
            try {
                if (c.responseCode !in 200..299) return@withContext null
                JSONObject(c.inputStream.bufferedReader().use { it.readText() })
            } finally {
                c.disconnect()
            }
        } catch (e: Exception) {
            null
        }
    }
