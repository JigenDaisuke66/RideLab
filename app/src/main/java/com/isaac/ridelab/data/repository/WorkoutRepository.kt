package com.isaac.ridelab.data.repository

import android.content.Context
import android.util.Log
import com.isaac.ridelab.workout.BuiltInWorkouts
import com.isaac.ridelab.workout.WorkoutDefinition
import com.isaac.ridelab.workout.WorkoutSource
import com.isaac.ridelab.workout.ZwoParseError
import com.isaac.ridelab.workout.ZwoParseResult
import com.isaac.ridelab.workout.ZwoParser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.io.InputStream
import java.util.UUID

sealed interface WorkoutImportResult {
    data class Imported(val definition: WorkoutDefinition) : WorkoutImportResult
    data class ParseFailed(val error: ZwoParseError) : WorkoutImportResult
    data object IoFailed : WorkoutImportResult
}

/**
 * File-backed repository for built-in and imported `.zwo` workouts.
 * Stores validated raw `.zwo` files inside app-private storage (no Room schema migration needed).
 */
class WorkoutRepository(private val storageDir: File) {
    constructor(context: Context) : this(File(context.applicationContext.filesDir, "workouts"))

    private val lock = Any()
    private val mutableWorkouts = MutableStateFlow<List<WorkoutDefinition>>(BuiltInWorkouts.all)
    val workouts: StateFlow<List<WorkoutDefinition>> = mutableWorkouts.asStateFlow()

    init {
        reload()
    }

    fun reload() {
        synchronized(lock) {
            val imported = loadImportedLocked()
            mutableWorkouts.value = BuiltInWorkouts.all + imported
        }
    }

    fun find(key: String): WorkoutDefinition? =
        BuiltInWorkouts.findByKey(key) ?: mutableWorkouts.value.firstOrNull { it.key == key }

    fun importZwo(input: InputStream, displayName: String? = null): WorkoutImportResult {
        val raw = try {
            readBounded(input, ZwoParser.MAX_BYTES + 1)
        } catch (e: Exception) {
            runCatching { Log.e("RideLabWorkout", "Failed to read .zwo stream", e) }
            return WorkoutImportResult.IoFailed
        }
        if (raw.size > ZwoParser.MAX_BYTES) return WorkoutImportResult.ParseFailed(ZwoParseError.FILE_TOO_LARGE)

        val id = UUID.randomUUID().toString()
        val key = keyForImportedId(id)
        val parsed = ZwoParser.parse(raw, key = key, fallbackName = displayName)
        if (parsed is ZwoParseResult.Failure) return WorkoutImportResult.ParseFailed(parsed.error)
        val definition = (parsed as ZwoParseResult.Success).definition

        synchronized(lock) {
            try {
                if (!storageDir.exists() && !storageDir.mkdirs()) return WorkoutImportResult.IoFailed
                val temp = File(storageDir, "$id.zwo.tmp")
                val target = File(storageDir, "$id.zwo")
                temp.writeBytes(raw)
                if (!temp.renameTo(target)) {
                    target.writeBytes(raw)
                    temp.delete()
                }
                mutableWorkouts.value = BuiltInWorkouts.all + loadImportedLocked()
            } catch (e: Exception) {
                runCatching { Log.e("RideLabWorkout", "Failed to persist .zwo workout", e) }
                return WorkoutImportResult.IoFailed
            }
        }
        return WorkoutImportResult.Imported(definition)
    }

    fun deleteImported(key: String): Boolean {
        val id = importedIdFromKey(key) ?: return false
        synchronized(lock) {
            val file = File(storageDir, "$id.zwo")
            val deleted = !file.exists() || file.delete()
            mutableWorkouts.value = BuiltInWorkouts.all + loadImportedLocked()
            return deleted
        }
    }

    private fun loadImportedLocked(): List<WorkoutDefinition> {
        if (!storageDir.isDirectory) return emptyList()
        val files = storageDir.listFiles { file ->
            file.isFile && file.name.endsWith(".zwo", ignoreCase = true)
        }?.sortedByDescending { it.lastModified() } ?: return emptyList()

        return files.mapNotNull { file ->
            val id = file.name.removeSuffix(".zwo")
            if (!SAFE_ID.matches(id)) return@mapNotNull null
            try {
                val bytes = file.readBytes()
                when (val result = ZwoParser.parse(bytes, key = keyForImportedId(id), fallbackName = id)) {
                    is ZwoParseResult.Success -> result.definition.takeIf { it.source == WorkoutSource.IMPORTED_ZWO }
                    is ZwoParseResult.Failure -> null
                }
            } catch (_: Exception) {
                null
            }
        }
    }

    private fun readBounded(input: InputStream, limit: Int): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var total = 0
        while (total < limit) {
            val n = input.read(buffer, 0, minOf(buffer.size, limit - total))
            if (n <= 0) break
            out.write(buffer, 0, n)
            total += n
        }
        return out.toByteArray()
    }

    companion object {
        private const val IMPORTED_PREFIX = "zwo:"
        private val SAFE_ID = Regex("^[a-zA-Z0-9_-]{1,64}$")

        fun keyForImportedId(id: String): String = "$IMPORTED_PREFIX$id"
        fun importedIdFromKey(key: String): String? =
            key.takeIf { it.startsWith(IMPORTED_PREFIX) }?.removePrefix(IMPORTED_PREFIX)?.takeIf { SAFE_ID.matches(it) }
    }
}
