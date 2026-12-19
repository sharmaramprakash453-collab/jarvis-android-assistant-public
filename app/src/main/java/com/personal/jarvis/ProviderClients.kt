package com.personal.jarvis

import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

object ProviderClients {
    fun askOpenAi(apiKey: String, question: String): String {
        val body = JSONObject()
            .put("model", "gpt-4o-mini")
            .put(
                "messages",
                org.json.JSONArray().put(
                    JSONObject()
                        .put("role", "user")
                        .put("content", "Answer briefly in the language used by the user: $question")
                )
            )
            .toString()
        val response = request(
            "https://api.openai.com/v1/chat/completions",
            "POST",
            mapOf("Authorization" to "Bearer $apiKey", "Content-Type" to "application/json"),
            body.toByteArray()
        )
        return JSONObject(response)
            .getJSONArray("choices")
            .getJSONObject(0)
            .getJSONObject("message")
            .getString("content")
            .trim()
    }

    fun createElevenLabsVoice(apiKey: String, sample: File): String {
        val boundary = "Jarvis-${UUID.randomUUID()}"
        val output = ByteArrayOutputStream()
        fun field(name: String, value: String) {
            output.write("--$boundary\r\n".toByteArray())
            output.write("Content-Disposition: form-data; name=\"$name\"\r\n\r\n".toByteArray())
            output.write(value.toByteArray())
            output.write("\r\n".toByteArray())
        }
        field("name", "Personal Jarvis Voice")
        output.write("--$boundary\r\n".toByteArray())
        output.write(
            "Content-Disposition: form-data; name=\"files\"; filename=\"voice-sample.m4a\"\r\n".toByteArray()
        )
        output.write("Content-Type: audio/mp4\r\n\r\n".toByteArray())
        sample.inputStream().use { it.copyTo(output) }
        output.write("\r\n--$boundary--\r\n".toByteArray())

        val response = request(
            "https://api.elevenlabs.io/v1/voices/add",
            "POST",
            mapOf("xi-api-key" to apiKey, "Content-Type" to "multipart/form-data; boundary=$boundary"),
            output.toByteArray()
        )
        return JSONObject(response).getString("voice_id")
    }

    fun synthesizeElevenLabs(apiKey: String, voiceId: String, text: String): ByteArray {
        val body = JSONObject()
            .put("text", text)
            .put("model_id", "eleven_multilingual_v2")
            .toString()
        return requestBytes(
            "https://api.elevenlabs.io/v1/text-to-speech/$voiceId",
            mapOf(
                "xi-api-key" to apiKey,
                "Content-Type" to "application/json",
                "Accept" to "audio/mpeg"
            ),
            body.toByteArray()
        )
    }

    private fun request(
        endpoint: String,
        method: String,
        headers: Map<String, String>,
        body: ByteArray
    ): String = requestBytes(endpoint, headers, body, method).toString(Charsets.UTF_8)

    private fun requestBytes(
        endpoint: String,
        headers: Map<String, String>,
        body: ByteArray,
        method: String = "POST"
    ): ByteArray {
        val connection = URL(endpoint).openConnection() as HttpURLConnection
        connection.requestMethod = method
        connection.connectTimeout = 20_000
        connection.readTimeout = 45_000
        connection.doOutput = true
        headers.forEach { (name, value) -> connection.setRequestProperty(name, value) }
        connection.outputStream.use { it.write(body) }
        val status = connection.responseCode
        val stream = if (status in 200..299) connection.inputStream else connection.errorStream
        val bytes = stream?.use { it.readBytes() } ?: ByteArray(0)
        connection.disconnect()
        if (status !in 200..299) {
            val detail = runCatching { JSONObject(bytes.toString(Charsets.UTF_8)).toString() }
                .getOrDefault("HTTP $status")
            throw IllegalStateException("Provider request failed ($status): $detail")
        }
        return bytes
    }
}
