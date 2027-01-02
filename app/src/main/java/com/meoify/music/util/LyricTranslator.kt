package com.meoify.music.util

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Lightweight, cached lyrics translator supporting free public endpoints.
 * Falls back cleanly to alternate providers and finally to the original text.
 */
object LyricTranslator {

    enum class Provider(val label: String, val subtitle: String) {
        GOOGLE("Google Translate", "Fast automatic translation via Google"),
        LINGVA("Lingva Translate", "Privacy-friendly open-source Google proxy"),
        LIBRETRANSLATE("LibreTranslate", "Free open-source machine translation"),
        MYMEMORY("MyMemory", "Free community translation fallback"),
    }

    data class Language(val code: String, val label: String)

    val supportedLanguages: List<Language> = listOf(
        Language("en", "English"),
        Language("hi", "Hindi"),
        Language("ta", "Tamil"),
        Language("ml", "Malayalam"),
        Language("ar", "Arabic"),
        Language("es", "Spanish"),
        Language("fr", "French"),
        Language("de", "German"),
        Language("ja", "Japanese"),
        Language("ko", "Korean"),
        Language("pt", "Portuguese"),
        Language("id", "Indonesian"),
    )

    fun languageLabel(code: String): String =
        supportedLanguages.firstOrNull { it.code.equals(code, ignoreCase = true) }?.label ?: code.uppercase()

    fun providerFromName(name: String): Provider =
        runCatching { Provider.valueOf(name) }.getOrDefault(Provider.GOOGLE)

    private val client = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    private val json = Json { ignoreUnknownKeys = true }
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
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

        val chunkSize = when (provider) {
            Provider.MYMEMORY -> 6
            Provider.LINGVA -> 10
            Provider.LIBRETRANSLATE -> 10
            Provider.GOOGLE -> 18
        }
        val chunkResults = coroutineScope {
            missing.chunked(chunkSize).map { chunk ->
                async {
                    val joined = chunk.joinToString("\n")
                    val translatedJoined = translateWithFallback(joined, provider, targetLanguage)
                    val split = translatedJoined?.split("\n")?.map { it.trim() }
                    val pairs = mutableListOf<Pair<String, String>>()
                    if (split != null && split.size == chunk.size) {
                        chunk.forEachIndexed { idx, original ->
                            val candidate = split[idx]
                            val valid = candidate.isNotEmpty() && !isInvalidTranslation(candidate)
                            val translated = if (valid) candidate else original
                            if (valid) cache["${provider.name}|$targetLanguage|$original"] = translated
                            pairs.add(original to translated)
                        }
                    } else {
                        // Line-break count drifted — translate each line in parallel so no song loses lines.
                        val perLine = coroutineScope {
                            chunk.map { original ->
                                async {
                                    val candidate = translateWithFallback(original, provider, targetLanguage)
                                        ?.trim()
                                        .orEmpty()
                                    val valid = candidate.isNotEmpty() && !isInvalidTranslation(candidate)
                                    val translated = if (valid) candidate else original
                                    if (valid) cache["${provider.name}|$targetLanguage|$original"] = translated
                                    original to translated
                                }
                            }.awaitAll()
                        }
                        pairs.addAll(perLine)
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

    private fun translateWithFallback(
        text: String,
        preferred: Provider,
        targetLang: String,
    ): String? {
        val order = when (preferred) {
            Provider.GOOGLE -> listOf(Provider.GOOGLE, Provider.LINGVA, Provider.LIBRETRANSLATE, Provider.MYMEMORY)
            Provider.LINGVA -> listOf(Provider.LINGVA, Provider.GOOGLE, Provider.LIBRETRANSLATE, Provider.MYMEMORY)
            Provider.LIBRETRANSLATE -> listOf(Provider.LIBRETRANSLATE, Provider.GOOGLE, Provider.LINGVA, Provider.MYMEMORY)
            Provider.MYMEMORY -> listOf(Provider.MYMEMORY, Provider.GOOGLE, Provider.LINGVA)
        }
        for (p in order) {
            val out = when (p) {
                Provider.GOOGLE -> translateWithGoogle(text, targetLang)
                Provider.LINGVA -> translateWithLingva(text, targetLang)
                Provider.LIBRETRANSLATE -> translateWithLibreTranslate(text, targetLang)
                Provider.MYMEMORY -> translateWithMyMemory(text, targetLang)
            }
            if (!out.isNullOrBlank() && !isInvalidTranslation(out)) return out
        }
        return null
    }

    private fun isInvalidTranslation(text: String): Boolean {
        val upper = text.uppercase()
        return upper.contains("PLEASE SELECT TWO DISTINCT LANGUAGES") ||
            upper.contains("MYMEMORY WARNING") ||
            upper.contains("INVALID LANGUAGE PAIR") ||
            upper.contains("QUERY LENGTH LIMIT EXCEEDED") ||
            upper.contains("YOU USED ALL AVAILABLE FREE TRANSLATIONS")
    }

    private fun translateWithGoogle(text: String, targetLang: String): String? {
        return translateWithGoogleGtx(text, targetLang)
            ?: translateWithGoogleClients5(text, targetLang)
    }

    private fun translateWithGoogleGtx(text: String, targetLang: String): String? = runCatching {
        val body = FormBody.Builder()
            .add("client", "gtx")
            .add("sl", "auto")
            .add("tl", targetLang)
            .add("dt", "t")
            .add("q", text)
            .build()
        val req = Request.Builder()
            .url("https://translate.googleapis.com/translate_a/single")
            .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36")
            .post(body)
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@runCatching null
            val raw = resp.body?.string().orEmpty()
            val arr = json.parseToJsonElement(raw).jsonArray
            val segments = arr.firstOrNull() as? JsonArray ?: return@runCatching null
            buildString {
                segments.forEach { seg ->
                    val part = (seg as? JsonArray)?.firstOrNull()?.jsonPrimitive?.contentOrNull
                    if (!part.isNullOrEmpty()) append(part)
                }
            }.ifBlank { null }
        }
    }.getOrNull()

    private fun translateWithGoogleClients5(text: String, targetLang: String): String? = runCatching {
        val body = FormBody.Builder()
            .add("client", "dict-chrome-ex")
            .add("sl", "auto")
            .add("tl", targetLang)
            .add("q", text)
            .build()
        val req = Request.Builder()
            .url("https://clients5.google.com/translate_a/t")
            .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36")
            .post(body)
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@runCatching null
            val raw = resp.body?.string().orEmpty()
            val arr = json.parseToJsonElement(raw).jsonArray
            when (val first = arr.firstOrNull()) {
                is JsonPrimitive -> first.contentOrNull?.takeIf { it.isNotBlank() }
                is JsonArray -> first.firstOrNull()?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
                else -> null
            }
        }
    }.getOrNull()

    private fun translateWithLingva(text: String, targetLang: String): String? {
        val encoded = URLEncoder.encode(text, "UTF-8").replace("+", "%20")
        val hosts = listOf("https://lingva.ml", "https://lingva.lunar.icu")
        for (host in hosts) {
            val out = runCatching {
                val req = Request.Builder()
                    .url("$host/api/v1/auto/$targetLang/$encoded")
                    .header("User-Agent", "Meoify-Android")
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@runCatching null
                    val obj = json.parseToJsonElement(resp.body?.string().orEmpty()).jsonObject
                    obj["translation"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
                }
            }.getOrNull()
            if (out != null) return out
        }
        return null
    }

    private fun translateWithLibreTranslate(text: String, targetLang: String): String? {
        val payload = buildJsonObject {
            put("q", text)
            put("source", "auto")
            put("target", targetLang)
            put("format", "text")
        }.toString()
        val endpoints = listOf(
            "https://libretranslate.de/translate",
            "https://translate.argosopentech.com/translate",
        )
        for (endpoint in endpoints) {
            val out = runCatching {
                val req = Request.Builder()
                    .url(endpoint)
                    .header("User-Agent", "Meoify-Android")
                    .post(payload.toRequestBody(jsonMediaType))
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@runCatching null
                    val obj = json.parseToJsonElement(resp.body?.string().orEmpty()).jsonObject
                    obj["translatedText"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
                }
            }.getOrNull()
            if (out != null) return out
        }
        return null
    }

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
            val status = obj["responseStatus"]?.jsonPrimitive?.contentOrNull
            if (status != null && status != "200") return@runCatching null
            val translated = obj["responseData"]?.jsonObject?.get("translatedText")?.jsonPrimitive?.contentOrNull
                ?.trim()
                ?: return@runCatching null
            if (translated.isBlank() || isInvalidTranslation(translated)) null else translated
        }
    }.getOrNull()
}
