package com.isaac.ridelab.ui.workout

import android.app.Application
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.isaac.ridelab.RideLabApplication
import com.isaac.ridelab.data.repository.WorkoutImportResult
import com.isaac.ridelab.workout.WorkoutDefinition
import com.isaac.ridelab.workout.ZwoParseError
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface WorkoutLibraryNotice {
    data class Imported(val name: String) : WorkoutLibraryNotice
    data class Failed(val error: ZwoParseError?) : WorkoutLibraryNotice
}

/** Owns workout library list observation, .zwo document import, and deletion off the UI thread. */
class WorkoutLibraryViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = (application as RideLabApplication).workoutRepository
    val workouts: StateFlow<List<WorkoutDefinition>> = repository.workouts

    private val mutableBusy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = mutableBusy.asStateFlow()

    private val mutableNotice = MutableStateFlow<WorkoutLibraryNotice?>(null)
    val notice: StateFlow<WorkoutLibraryNotice?> = mutableNotice.asStateFlow()

    fun dismissNotice() {
        mutableNotice.value = null
    }

    fun importZwo(uri: Uri) {
        if (mutableBusy.value) return
        mutableBusy.value = true
        viewModelScope.launch(Dispatchers.IO) {
            val resolver = getApplication<Application>().contentResolver
            val displayName = queryDisplayName(uri)
            val result = try {
                resolver.openInputStream(uri)?.use { stream ->
                    repository.importZwo(stream, displayName)
                } ?: WorkoutImportResult.IoFailed
            } catch (_: Exception) {
                WorkoutImportResult.IoFailed
            }
            mutableNotice.value = when (result) {
                is WorkoutImportResult.Imported -> WorkoutLibraryNotice.Imported(result.definition.customName ?: "")
                is WorkoutImportResult.ParseFailed -> WorkoutLibraryNotice.Failed(result.error)
                WorkoutImportResult.IoFailed -> WorkoutLibraryNotice.Failed(null)
            }
            mutableBusy.value = false
        }
    }

    fun deleteImported(key: String, onDone: (Boolean) -> Unit = {}) {
        if (mutableBusy.value) return
        mutableBusy.value = true
        viewModelScope.launch(Dispatchers.IO) {
            val ok = repository.deleteImported(key)
            mutableBusy.value = false
            launch(Dispatchers.Main.immediate) { onDone(ok) }
        }
    }

    private fun queryDisplayName(uri: Uri): String? = runCatching {
        getApplication<Application>().contentResolver.query(
            uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null
        )?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull()
}
