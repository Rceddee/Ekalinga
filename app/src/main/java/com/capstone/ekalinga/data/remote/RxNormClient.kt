package com.capstone.ekalinga.data.remote

import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlinx.coroutines.CancellationException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class RxNormCandidate(
    val rxcui: String,
    val name: String,
    val score: String
)

@Singleton
class RxNormClient @Inject constructor() {

    suspend fun search(term: String): Result<List<RxNormCandidate>> = withContext(Dispatchers.IO) {
        if (term.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Enter a medication name to search"))
        }

        try {
            val encodedTerm = URLEncoder.encode(term.trim(), Charsets.UTF_8.name())
            val connection = URL(
                "https://rxnav.nlm.nih.gov/REST/approximateTerm.json?term=$encodedTerm&maxEntries=8"
            ).openConnection() as HttpURLConnection
            try {
                connection.requestMethod = "GET"
                connection.connectTimeout = 10_000
                connection.readTimeout = 10_000
                connection.setRequestProperty("Accept", "application/json")

                val status = connection.responseCode
                val responseStream = if (status in 200..299) {
                    connection.inputStream
                } else {
                    connection.errorStream
                }
                val responseBody = responseStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                check(status in 200..299) { "RxNorm lookup failed (HTTP $status)" }
                Result.success(parseCandidates(responseBody))
            } finally {
                connection.disconnect()
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Result.failure(error)
        }
    }

    internal fun parseCandidates(response: String): List<RxNormCandidate> {
        val candidatesArray = Regex("\"candidate\"\\s*:\\s*\\[")
            .find(response) ?: return emptyList()
        val candidates = mutableListOf<RxNormCandidate>()
        var depth = 0
        var objectStart = -1
        var inString = false
        var escaped = false

        for (index in candidatesArray.range.last + 1 until response.length) {
            val char = response[index]
            if (inString) {
                if (escaped) escaped = false
                else if (char == '\\') escaped = true
                else if (char == '"') inString = false
                continue
            }
            when (char) {
                '"' -> inString = true
                '{' -> {
                    if (depth == 0) objectStart = index
                    depth++
                }
                '}' -> {
                    depth--
                    if (depth == 0 && objectStart >= 0) {
                        parseCandidate(response.substring(objectStart, index + 1))?.let(candidates::add)
                        objectStart = -1
                    }
                }
                ']' -> if (depth == 0) break
            }
        }
        return candidates.distinctBy(RxNormCandidate::rxcui)
    }

    private fun parseCandidate(json: String): RxNormCandidate? {
        val rxcui = readJsonField(json, "rxcui")?.trim().orEmpty()
        val name = readJsonField(json, "name")?.trim().orEmpty()
        if (rxcui.isBlank() || name.isBlank()) return null
        return RxNormCandidate(rxcui, name, readJsonField(json, "score").orEmpty())
    }

    private fun readJsonField(json: String, field: String): String? {
        val valuePattern = Regex(
            "\"${Regex.escape(field)}\"\\s*:\\s*(\"(?:\\\\.|[^\"\\\\])*\"|[^,}\\s]+)"
        )
        val token = valuePattern.find(json)?.groupValues?.get(1) ?: return null
        if (!token.startsWith('"')) return token

        val output = StringBuilder()
        var index = 1
        while (index < token.lastIndex) {
            val char = token[index++]
            if (char != '\\') {
                output.append(char)
                continue
            }
            if (index >= token.lastIndex) return null
            when (val escaped = token[index++]) {
                '"', '\\', '/' -> output.append(escaped)
                'b' -> output.append('\b')
                'f' -> output.append('\u000C')
                'n' -> output.append('\n')
                'r' -> output.append('\r')
                't' -> output.append('\t')
                'u' -> {
                    if (index + 4 > token.lastIndex) return null
                    val codePoint = token.substring(index, index + 4).toIntOrNull(16) ?: return null
                    output.append(codePoint.toChar())
                    index += 4
                }
                else -> return null
            }
        }
        return output.toString()
    }
}
