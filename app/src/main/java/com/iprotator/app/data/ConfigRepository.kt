package com.iprotator.app.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.wireguard.config.Config
import java.io.File

data class ImportResult(val imported: Int, val errors: List<String>)

/**
 * Loads WireGuard configs from two places:
 *  1. assets/servers/NAME.conf  (bundled at build time, read-only)
 *  2. filesDir/servers/NAME.conf (imported at runtime, deletable)
 */
class ConfigRepository(private val context: Context) {

    private val importedDir: File = File(context.filesDir, "servers").apply { mkdirs() }

    fun loadAll(): List<ServerConfig> {
        val result = mutableListOf<ServerConfig>()

        runCatching {
            context.assets.list("servers")
                ?.filter { it.endsWith(".conf", ignoreCase = true) }
                ?.forEach { fileName ->
                    runCatching {
                        val text = context.assets.open("servers/$fileName")
                            .bufferedReader().use { it.readText() }
                        parse(fileName.removeSuffix(".conf"), text, imported = false)?.let(result::add)
                    }
                }
        }

        importedDir.listFiles { file -> file.isFile && file.name.endsWith(".conf", ignoreCase = true) }
            ?.sortedBy { it.name.lowercase() }
            ?.forEach { file ->
                runCatching {
                    parse(file.name.removeSuffix(".conf"), file.readText(), imported = true)?.let(result::add)
                }
            }

        return result.sortedWith(compareBy({ it.location.lowercase() }, { it.name.lowercase() }))
    }

    fun import(uris: List<Uri>): ImportResult {
        var count = 0
        val errors = mutableListOf<String>()
        for (uri in uris) {
            val display = displayName(uri)
            runCatching {
                val raw = context.contentResolver.openInputStream(uri)
                    ?.bufferedReader()?.use { it.readText() }
                    ?: error("Cannot read file")
                val base = sanitize(display ?: "imported-${System.currentTimeMillis()}")
                if (parse(base, raw, imported = true) == null) error("not a valid WireGuard config")
                var target = File(importedDir, "$base.conf")
                var n = 1
                while (target.exists()) {
                    target = File(importedDir, "${base}-${n++}.conf")
                }
                target.writeText(raw)
                count++
            }.onFailure { e ->
                errors += "${display ?: "file"}: ${e.message ?: "failed"}"
            }
        }
        return ImportResult(count, errors)
    }

    fun delete(server: ServerConfig) {
        if (!server.imported) return
        val file = File(importedDir, server.id.removePrefix("i_") + ".conf")
        if (file.parentFile?.canonicalPath == importedDir.canonicalPath) {
            file.delete()
        }
    }

    private fun displayName(uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull()

    private fun sanitize(name: String): String {
        val cleaned = name.substringBeforeLast('.')
            .replace(Regex("[^A-Za-z0-9._-]"), "-")
            .trim('-')
            .take(48)
        return cleaned.ifEmpty { "config" }
    }

    private fun parse(fileBase: String, text: String, imported: Boolean): ServerConfig? {
        // Validate with WireGuard's own parser so bad configs never reach the tunnel.
        val parsed = runCatching { Config.parse(text.byteInputStream()) }.getOrNull() ?: return null
        if (parsed.peers.isEmpty()) return null

        var name: String? = null
        var location: String? = null
        text.lineSequence().take(15).forEach { line ->
            val trimmed = line.trim()
            if (trimmed.startsWith("#")) {
                val body = trimmed.removePrefix("#").trim()
                if (body.startsWith("Name:", ignoreCase = true)) {
                    name = body.substringAfter(':').trim().ifEmpty { null }
                } else if (body.startsWith("Location:", ignoreCase = true)) {
                    location = body.substringAfter(':').trim().ifEmpty { null }
                }
            }
        }

        val fallbackName = fileBase
            .replace(Regex("[-_]+"), " ")
            .split(" ")
            .filter { it.isNotBlank() }
            .joinToString(" ") { word -> word.replaceFirstChar { it.uppercase() } }
            .ifEmpty { "Server" }

        return ServerConfig(
            id = (if (imported) "i_" else "a_") + fileBase,
            name = name ?: fallbackName,
            location = location ?: "Unknown",
            raw = text,
            imported = imported,
        )
    }
}
