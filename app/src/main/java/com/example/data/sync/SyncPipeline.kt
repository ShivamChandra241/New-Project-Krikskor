package com.example.data.sync

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

object SyncPipeline {
    private const val TAG = "SyncPipeline"
    
    // Default Firebase RTDB URL placeholder (easily customizable or dynamic)
    private const val DEFAULT_FIREBASE_BASE_URL = "https://krikscor-default-rtdb.firebaseio.com"

    /**
     * Syncs match state to Firebase Realtime Database
     * using a zero-cost HTTP PATCH without pulling in any heavy Firebase SDK.
     */
    suspend fun syncMatchToFirebase(
        matchId: String, 
        matchDataJson: String,
        baseUrl: String = DEFAULT_FIREBASE_BASE_URL
    ): Boolean = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        try {
            val cleanBaseUrl = baseUrl.removeSuffix("/")
            val urlString = "$cleanBaseUrl/matches/$matchId.json"
            val url = URL(urlString)
            
            connection = url.openConnection() as HttpURLConnection
            connection.apply {
                // Java net HttpURLConnection on Android sometimes raises ProtocolException on "PATCH".
                // We handle this gracefully by defaulting to PATCH natively, but we can fall back
                // to POST with X-HTTP-Method-Override header.
                try {
                    requestMethod = "PATCH"
                } catch (e: Exception) {
                    requestMethod = "POST"
                    setRequestProperty("X-HTTP-Method-Override", "PATCH")
                }
                
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                setRequestProperty("Accept", "application/json")
                doOutput = true
                doInput = true
                connectTimeout = 10000
                readTimeout = 10000
            }

            // Write JSON pay-load
            OutputStreamWriter(connection.outputStream, "UTF-8").use { writer ->
                writer.write(matchDataJson)
                writer.flush()
            }

            val responseCode = connection.responseCode
            if (responseCode in 200..299) {
                Log.d(TAG, "Sync successful for match $matchId. Response code: $responseCode")
                true
            } else {
                Log.e(TAG, "Sync failed for match $matchId. Response code: $responseCode")
                false
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error syncing match $matchId to Firebase", e)
            false
        } finally {
            connection?.disconnect()
        }
    }
}
