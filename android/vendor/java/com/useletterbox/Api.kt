package com.useletterbox

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** What went wrong talking to Letterbox. */
public class LetterboxException internal constructor(
    public val kind: Kind,
    message: String,
) : Exception(message) {
    public enum class Kind {
        /** `Letterbox.configure` hasn't been called. */
        NotConfigured,
        /** The chat is off, or the app key is wrong. */
        Unavailable,
        /** The chat session ended; the SDK opens a new one by itself. */
        SessionEnded,
        /** Letterbox said no, in words to show the person. */
        Server,
        /** No connection. */
        Network,
    }
}

/** Sends a POST; the status and the response's text. Throws [IOException] with no connection. */
internal fun interface Transport {
    suspend fun post(url: String, contentType: String, body: ByteArray): Pair<Int, String>
}

internal class HttpTransport : Transport {
    override suspend fun post(url: String, contentType: String, body: ByteArray): Pair<Int, String> =
        withContext(Dispatchers.IO) {
            val connection = URL(url).openConnection() as HttpURLConnection
            try {
                connection.requestMethod = "POST"
                connection.connectTimeout = 15_000
                connection.readTimeout = 20_000
                connection.useCaches = false
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", contentType)
                connection.setRequestProperty("Accept", "application/json")
                connection.setFixedLengthStreamingMode(body.size)
                connection.outputStream.use { it.write(body) }
                val status = connection.responseCode
                val stream = if (status in 200..299) connection.inputStream else connection.errorStream
                status to (stream?.bufferedReader()?.use { it.readText() } ?: "")
            } finally {
                connection.disconnect()
            }
        }
}

/** The in-app chat API: one action per path, always POST with JSON. */
internal class Api(baseUrl: String, private val transport: Transport = HttpTransport()) {
    private val base = baseUrl.trimEnd('/')

    suspend fun post(action: String, body: JSONObject): JSONObject {
        val (status, text) = try {
            transport.post("$base/api/sdk/v1/$action", "application/json", body.toString().toByteArray())
        } catch (error: IOException) {
            throw LetterboxException(LetterboxException.Kind.Network, "Can't connect.")
        }
        if (status in 200..299) {
            return try {
                if (text.isBlank() || text.trim() == "null") JSONObject() else JSONObject(text)
            } catch (error: JSONException) {
                throw LetterboxException(LetterboxException.Kind.Server, "Unexpected response")
            }
        }
        val problem = try { JSONObject(text) } catch (error: JSONException) { null }
        val code = problem?.str("code")
        val message = problem?.str("error")
        if (status == 401 || code == "session") {
            throw LetterboxException(LetterboxException.Kind.SessionEnded, "The chat session ended.")
        }
        if (status == 404 || code == "unavailable") {
            throw LetterboxException(LetterboxException.Kind.Unavailable, message ?: "Chat isn't available right now.")
        }
        throw LetterboxException(LetterboxException.Kind.Server, message ?: "Something went wrong.")
    }

    /** Uploads a file to the address `upload-url` gave, returning its id. */
    suspend fun upload(data: ByteArray, contentType: String, address: String): String {
        val (status, text) = try {
            transport.post(address, contentType, data)
        } catch (error: IOException) {
            throw LetterboxException(LetterboxException.Kind.Network, "Can't connect.")
        }
        if (status != 200) throw LetterboxException(LetterboxException.Kind.Server, "Upload failed")
        return try {
            JSONObject(text).getString("storageId")
        } catch (error: JSONException) {
            throw LetterboxException(LetterboxException.Kind.Server, "Upload failed")
        }
    }
}
