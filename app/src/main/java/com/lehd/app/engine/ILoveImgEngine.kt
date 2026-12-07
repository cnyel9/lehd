package com.lehd.app.engine

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import kotlin.random.Random

class ILoveImgException(message: String) : Exception(message)

data class UpscaleOutput(
    val bytes: ByteArray,
    val filename: String
)

/**
 * Port persis alur iLoveIMG dari iloveimg.mjs dan klien web LeHD:
 * scrape ilovepdfConfig dari halaman upscale-image, upload, process, download.
 * Semua langsung dari perangkat ke server iLoveIMG, tanpa server perantara.
 */
object ILoveImgEngine {

    private const val PAGE_URL = "https://www.iloveimg.com/upscale-image"
    private const val USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Safari/537.36"

    private val client = OkHttpClient.Builder()
        .connectTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(300, TimeUnit.SECONDS)
        .readTimeout(300, TimeUnit.SECONDS)
        .build()

    private class Session(
        val token: String,
        val taskId: String,
        val server: String,
        val tool: String,
        val subtool: String?,
        val defaultOptions: JSONObject
    )

    suspend fun upscale(fileBytes: ByteArray, filename: String, mime: String, multiplier: Int): UpscaleOutput =
        withContext(Dispatchers.IO) {
            val session = fetchSession()

            // Upload
            val uploadBody = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("name", filename)
                .addFormDataPart("chunk", "0")
                .addFormDataPart("chunks", "1")
                .addFormDataPart("task", session.taskId)
                .addFormDataPart("preview", "0")
                .addFormDataPart("v", "web.0")
                .addFormDataPart(
                    "file", filename,
                    fileBytes.toRequestBody(mime.toMediaTypeOrNull())
                )
                .build()
            val uploadReq = Request.Builder()
                .url("${session.server}/v1/upload")
                .header("Authorization", "Bearer ${session.token}")
                .header("Accept", "application/json")
                .post(uploadBody)
                .build()
            val serverFilename: String
            client.newCall(uploadReq).execute().use { res ->
                val text = res.body?.string().orEmpty()
                val data = runCatching { JSONObject(text) }.getOrNull()
                val sf = data?.optString("server_filename").orEmpty()
                if (!res.isSuccessful || sf.isEmpty()) {
                    throw ILoveImgException(
                        "Upload ke pemroses gagal. Detail: " + text.take(200)
                    )
                }
                serverFilename = sf
            }

            // Process: gabung defaultOptions dengan opsi upscale, persis klien web.
            val merged = LinkedHashMap<String, Any?>()
            val defKeys = session.defaultOptions.keys()
            while (defKeys.hasNext()) {
                val k = defKeys.next()
                merged[k] = if (session.defaultOptions.isNull(k)) null else session.defaultOptions.get(k)
            }
            merged["multiplier"] = multiplier
            merged["output_filename"] = "{filename}_upscaled"
            merged["packaged_filename"] = "iloveimg-upscaled"

            val procBuilder = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("task", session.taskId)
                .addFormDataPart("tool", session.tool)
            if (session.subtool != null) {
                procBuilder.addFormDataPart("subtool", session.subtool)
            }
            for ((key, value) in merged) {
                if (value == null) continue
                if (key == "elements" || key == "watermark" || key == "elementArray") continue
                val text = when (value) {
                    is Boolean -> if (value) "1" else "0"
                    else -> value.toString()
                }
                procBuilder.addFormDataPart(key, text)
            }
            procBuilder.addFormDataPart("files[0][server_filename]", serverFilename)
            procBuilder.addFormDataPart("files[0][filename]", filename)

            val procReq = Request.Builder()
                .url("${session.server}/v1/process")
                .header("Authorization", "Bearer ${session.token}")
                .header("Accept", "application/json")
                .header("Origin", "https://www.iloveimg.com")
                .header("Referer", PAGE_URL)
                .post(procBuilder.build())
                .build()
            val procData: JSONObject
            client.newCall(procReq).execute().use { res ->
                val text = res.body?.string().orEmpty()
                val data = runCatching { JSONObject(text) }.getOrNull()
                if (!res.isSuccessful || data == null || data.optString("status") != "TaskSuccess") {
                    throw ILoveImgException(
                        "Upscale gagal diproses, coba lagi. Detail: " + text.take(200)
                    )
                }
                procData = data
            }

            // Download
            val dlReq = Request.Builder()
                .url("${session.server}/v1/download/${session.taskId}")
                .header("Authorization", "Bearer ${session.token}")
                .get()
                .build()
            val outBytes: ByteArray
            client.newCall(dlReq).execute().use { res ->
                if (!res.isSuccessful) {
                    throw ILoveImgException("Unduh hasil gagal: HTTP ${res.code}")
                }
                outBytes = res.body?.bytes() ?: throw ILoveImgException("Hasil unduhan kosong")
            }

            var outExt = "png"
            val rawExt = procData.optString("output_extensions")
            if (rawExt.isNotEmpty()) {
                val parsed = runCatching {
                    val arr = org.json.JSONArray(rawExt)
                    if (arr.length() > 0) arr.optString(0) else ""
                }.getOrDefault("")
                outExt = parsed.ifEmpty { rawExt }
            }
            val baseName = filename.replace(Regex("\\.[a-z0-9]+$", RegexOption.IGNORE_CASE), "")
            val outName = "${baseName}_upscaled_${multiplier}x.$outExt"
            UpscaleOutput(outBytes, outName)
        }

    private fun fetchSession(): Session {
        val req = Request.Builder()
            .url(PAGE_URL)
            .header("User-Agent", USER_AGENT)
            .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
            .get()
            .build()
        client.newCall(req).execute().use { res ->
            if (!res.isSuccessful) {
                throw ILoveImgException("Gagal menyiapkan sesi pemroses: HTTP ${res.code}")
            }
            val html = res.body?.string().orEmpty()
            val configMatch = Regex(
                """var ilovepdfConfig = (\{.*?});""",
                RegexOption.DOT_MATCHES_ALL
            ).find(html) ?: throw ILoveImgException("Konfigurasi pemroses tidak ditemukan")
            val taskMatch = Regex(
                """ilovepdfConfig\.taskId\s*=\s*['"]([a-zA-Z0-9]+)['"]"""
            ).find(html) ?: throw ILoveImgException("Konfigurasi pemroses tidak ditemukan")
            val config = JSONObject(configMatch.groupValues[1])
            val token = config.optString("token")
            val servers = config.optJSONArray("servers")
            if (token.isEmpty() || servers == null || servers.length() == 0) {
                throw ILoveImgException("Server pemroses tidak tersedia")
            }
            val chosen = servers.getString(Random.nextInt(servers.length()))
            val site = config.optString("site").ifEmpty { "iloveimg" }
            val base = if (chosen.contains(".com")) {
                "https://$chosen"
            } else {
                "https://$chosen.$site.com"
            }
            val subtoolRaw = if (config.has("subtool") && !config.isNull("subtool")) {
                config.optString("subtool")
            } else {
                null
            }
            return Session(
                token = token,
                taskId = taskMatch.groupValues[1],
                server = base,
                tool = config.optString("tool"),
                subtool = subtoolRaw,
                defaultOptions = config.optJSONObject("defaultOptions") ?: JSONObject()
            )
        }
    }
}
