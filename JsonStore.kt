package com.agon.app.data

import android.content.Context
import kotlinx.serialization.json.Json
import java.io.File

/** Tiny JSON-file persistence layer — no database dependency, minimal footprint. */
object JsonStore {
    val json: Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    inline fun <reified T> load(context: Context, name: String, fallback: T): T {
        return try {
            val file = File(context.filesDir, name)
            if (file.exists()) json.decodeFromString<T>(file.readText()) else fallback
        } catch (e: Exception) {
            fallback
        }
    }

    inline fun <reified T> save(context: Context, name: String, value: T) {
        try {
            val file = File(context.filesDir, name)
            val tmp = File(context.filesDir, "$name.tmp")
            tmp.writeText(json.encodeToString(value))
            tmp.renameTo(file)
        } catch (e: Exception) {
            // Storage full or unavailable — keep in-memory state, fail silently.
        }
    }
}
