package io.github.vahuaer.bosshelper.util

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.ByteArrayInputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets
import java.util.zip.ZipInputStream

object ResumeParser {

    data class ParsedResume(
        val text: String,
        val type: String,
        val displayName: String
    )

    fun queryDisplayName(context: Context, uri: Uri): String {
        var name = ""
        try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) name = cursor.getString(idx) ?: ""
                }
            }
        } catch (_: Throwable) {
        }
        if (name.isBlank()) {
            name = uri.lastPathSegment?.substringAfterLast('/') ?: "resume"
        }
        return name
    }

    fun parse(context: Context, uri: Uri, displayNameInput: String? = null): ParsedResume {
        val displayName = displayNameInput?.takeIf { it.isNotBlank() } ?: queryDisplayName(context, uri)
        val mime = try {
            context.contentResolver.getType(uri) ?: ""
        } catch (_: Throwable) {
            ""
        }
        val ext = displayName.substringAfterLast('.', "").lowercase().ifBlank {
            when (mime) {
                "application/pdf" -> "pdf"
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document" -> "docx"
                "application/msword" -> "doc"
                "text/plain" -> "txt"
                else -> ""
            }
        }

        val text = when (ext) {
            "txt", "md" -> {
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: throw IllegalStateException("无法读取文件")
                decodeText(bytes)
            }
            "docx" -> {
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: throw IllegalStateException("无法读取文件")
                parseDocx(bytes)
            }
            "pdf" -> {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    parsePdf(context, input)
                } ?: throw IllegalStateException("无法读取文件")
            }
            "doc" -> throw IllegalArgumentException("暂不支持旧版 .doc，请另存为 .docx / PDF / TXT 后重新上传")
            else -> throw IllegalArgumentException("不支持的文件类型：${if (ext.isBlank()) mime.ifBlank { "未知" } else ".$ext"}")
        }.trim()

        if (text.length < 10) {
            throw IllegalStateException("未能从文件中提取到有效文字（扫描版 PDF 需先转为可复制文本）")
        }
        return ParsedResume(text = text, type = ext, displayName = displayName)
    }

    fun saveCopyToInternal(context: Context, uri: Uri, displayName: String): File {
        val dir = File(context.filesDir, "resumes").apply { mkdirs() }
        val safe = displayName.replace(Regex("[\\\\/:*?\"<>|\\s]+"), "_").take(80).ifBlank { "resume" }
        val file = File(dir, "${System.currentTimeMillis()}_$safe")
        context.contentResolver.openInputStream(uri)?.use { input ->
            file.outputStream().use { output -> input.copyTo(output) }
        }
        return file
    }

    private fun decodeText(bytes: ByteArray): String {
        return try {
            val decoder = StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
            decoder.decode(ByteBuffer.wrap(bytes)).toString()
        } catch (_: Throwable) {
            try {
                String(bytes, charset("GBK"))
            } catch (_: Throwable) {
                String(bytes, StandardCharsets.UTF_8)
            }
        }
    }

    private fun parsePdf(context: Context, input: java.io.InputStream): String {
        PDFBoxResourceLoader.init(context.applicationContext)
        PDDocument.load(input).use { doc ->
            if (doc.isEncrypted) {
                throw IllegalStateException("PDF 已加密，请先移除密码后再上传")
            }
            return PDFTextStripper().getText(doc)
        }
    }

    private fun parseDocx(bytes: ByteArray): String {
        var documentXml: String? = null
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                if (!entry.isDirectory && entry.name.replace('\\', '/') == "word/document.xml") {
                    documentXml = String(zip.readBytes(), StandardCharsets.UTF_8)
                    break
                }
                entry = zip.nextEntry
            }
        }
        val xml = documentXml ?: throw IllegalArgumentException("无效的 .docx 文件（缺少 word/document.xml）")
        val withBreaks = xml
            .replace(Regex("</w:p>"), "\n")
            .replace(Regex("<w:tab[^>]*/>"), "\t")
            .replace(Regex("<w:br[^>]*/>"), "\n")
        val matches = Regex("<w:t[^>]*>(.*?)</w:t>", RegexOption.DOT_MATCHES_ALL).findAll(withBreaks)
        val sb = StringBuilder()
        var lastEnd = 0
        for (m in matches) {
            // 在 <w:t> 之间插入换行/制表符标记
            val between = withBreaks.substring(lastEnd, m.range.first)
            if (between.contains("\n")) sb.append('\n')
            else if (between.contains("\t")) sb.append('\t')
            sb.append(unescapeXml(m.groupValues[1]))
            lastEnd = m.range.last + 1
        }
        return sb.toString()
    }

    private fun unescapeXml(s: String): String {
        return s.replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&apos;", "'")
            .replace("&amp;", "&")
    }
}
