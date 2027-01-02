package com.meoify.music.util

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Lightweight, cached lyrics translator supporting free public endpoints.
 * Falls back to the original text if offline or if a provider fails.
 */
object LyricTranslator {

    enum class Provider(val label: String, val subtitle: String) {
        GOOGLE("Google Translate", "Fast automatic translation via Google"),
        MYMEMORY("MyMemory", "Free community translation fallback"),
    }

    data class Language(val code: String, val label: String)

    val supportedLanguages: List<Language> = listOf(
        Language("en", "English"),
        Language("hi", "Hindi"),
        Language("ta", "Tamil"),
        Language("ml", "Malayalam"),
        Language("es", "Spanish"),
        Language("fr", "French"),
        Language("de", "German"),
        Language("ja", "Japanese"),
        Language("ko", "Korean"),
        Language("pt", "Portuguese"),
        Language("ar", "Arabic"),
        Language("id", "Indonesian"),
    )

    fun languageLabel(code: String): String =
        supportedLanguages.firstOrNull { it.code.equals(code, ignoreCase = true) }?.label ?: code.uppercase()

    fun providerFromName(name: String): Provider =
        runCatching { Provider.valueOf(name) }.getOrDefault(Provider.GOOGLE)

    private val client = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .build()

    private val json = Json { ignoreUnknownKeys = true }
    private val cache = ConcurrentHashMap<String, String>()

    suspend fun translateLines(
        lines: List<String>,
        provider: Provider,
        targetLanguage: String,
    ): Map<String, String> = withContext(Dispatchers.IO) {
        val unique = lines.map { it.trim() }.filter { it.isNotEmpty() && it != "♪" }.distinct()
        if (unique.isEmpty()) return@withContext emptyMap()
        val result = mutableMapOf<String, String>()
        val missing = mutableListOf<String>()
        for (line in unique) {
            val key = "${provider.name}|$targetLanguage|$line"
            val cached = cache[key]
            if (cached != null) {
                result[line] = cached
            } else {
                missing.add(line)
            }
        }
        if (missing.isEmpty()) return@withContext result

        // Translate larger chunks in parallel so an entire song loads quickly.
        val chunkResults = coroutineScope {
            missing.chunked(24).map { chunk ->
                async {
                    val joined = chunk.joinToString("\n")
                    val translatedJoined = when (provider) {
                        Provider.GOOGLE -> translateWithGoogle(joined, targetLanguage)
                        Provider.MYMEMORY -> translateWithMyMemory(joined, targetLanguage)
                    } ?: if (provider == Provider.GOOGLE) {
                        translateWithMyMemory(joined, targetLanguage)
                    } else {
                        null
                    }
                    val pairs = mutableListOf<Pair<String, String>>()
                    val split = translatedJoined?.split("\n")
                    if (split != null && split.size == chunk.size) {
                        chunk.forEachIndexed { idx, original ->
                            val translated = split[idx].trim().ifEmpty { original }
                            cache["${provider.name}|$targetLanguage|$original"] = translated
                            pairs.add(original to translated)
                        }
                    } else {
                        chunk.forEach { original ->
                            val single = when (provider) {
                                Provider.GOOGLE -> translateWithGoogle(original, targetLanguage)
                                Provider.MYMEMORY -> translateWithMyMemory(original, targetLanguage)
                            }?.trim().orEmpty().ifEmpty { original }
                            cache["${provider.name}|$targetLanguage|$original"] = single
                            pairs.add(original to single)
                        }
                    }
                    pairs
                }
            }.awaitAll()
        }
        chunkResults.forEach { pairs ->
            pairs.forEach { (original, translated) ->
                result[original] = translated
            }
        }
        result
    }

    private fun translateWithGoogle(text: String, targetLang: String): String? = runCatching {
        val encoded = URLEncoder.encode(text, "UTF-8")
        val url = "https://translate.googleapis.com/translate_a/single?client=gtx&sl=auto&tl=$targetLang&dt=t&q=$encoded"
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "Mozilla/5.0")
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@runCatching null
            val body = resp.body?.string().orEmpty()
            val arr = json.parseToJsonElement(body).jsonArray
            val segments = arr.firstOrNull()?.jsonArray ?: return@runCatching null
            buildString {
                segments.forEach { seg ->
                    val part = seg.jsonArray.firstOrNull()?.jsonPrimitive?.content
                    if (!part.isNullOrEmpty()) append(part)
                }
            }.ifBlank { null }
        }
    }.getOrNull()

    private fun translateWithMyMemory(text: String, targetLang: String): String? = runCatching {
        val encoded = URLEncoder.encode(text, "UTF-8")
        val url = "https://api.mymemory.translated.net/get?q=$encoded&langpair=Autodetect|$targetLang"
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "Meoify-Android")
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@runCatching null
            val body = resp.body?.string().orEmpty()
            val obj = json.parseToJsonElement(body).jsonObject
            obj["responseData"]?.jsonObject?.get("translatedText")?.jsonPrimitive?.content
                ?.takeIf { it.isNotBlank() }
        }
    }.getOrNull()
}
