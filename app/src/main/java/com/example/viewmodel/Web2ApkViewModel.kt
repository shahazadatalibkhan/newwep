package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.SiteInspectionResult
import com.example.data.SiteInspectorService
import com.example.data.WebProjectRepository
import com.example.generator.GeneratedSourceFile
import com.example.generator.ProjectCodeGenerator
import com.example.model.WebProject
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface SiteInspectState {
    data object Idle : SiteInspectState
    data object Inspecting : SiteInspectState
    data class Inspected(val result: SiteInspectionResult) : SiteInspectState
    data class Failed(val message: String) : SiteInspectState
}

class Web2ApkViewModel(
    private val repository: WebProjectRepository,
    private val siteInspector: SiteInspectorService,
    private val currentUserId: String,
) : ViewModel() {

    val projectsState: StateFlow<UiState<List<WebProject>>> = repository.observeProjects(currentUserId)
        .map<List<WebProject>, UiState<List<WebProject>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing projects", rootError)
            emit(UiState.Error(rootError.message ?: "Failed to load projects"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading,
        )

    private val _draftProject = MutableStateFlow(
        WebProject(
            userId = currentUserId,
            appName = "My Web App",
            packageName = "com.web2apk.myapp",
            websiteUrl = "https://en.m.wikipedia.org",
            description = "Responsive mobile web app wrapped with Android WebView.",
        )
    )
    val draftProject: StateFlow<WebProject> = _draftProject.asStateFlow()

    val generatedFiles: StateFlow<List<GeneratedSourceFile>> = _draftProject
        .map { ProjectCodeGenerator.generateProjectFiles(it) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = ProjectCodeGenerator.generateProjectFiles(_draftProject.value),
        )

    private val _inspectorState = MutableStateFlow<SiteInspectState>(SiteInspectState.Idle)
    val inspectorState: StateFlow<SiteInspectState> = _inspectorState.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun showMessage(message: String) {
        _statusMessage.value = message
    }

    fun updateDraft(transform: (WebProject) -> WebProject) {
        _draftProject.value = transform(_draftProject.value)
    }

    fun loadProjectIntoStudio(project: WebProject) {
        _draftProject.value = project
        _inspectorState.value = SiteInspectState.Idle
    }

    fun createNewBlankDraft() {
        _draftProject.value = WebProject(
            id = "",
            userId = currentUserId,
            appName = "New Web App",
            packageName = "com.web2apk.newapp",
            websiteUrl = "https://example.com",
            description = "",
        )
        _inspectorState.value = SiteInspectState.Idle
    }

    fun applyPresetToDraft(preset: WebProject) {
        _draftProject.value = preset.copy(id = "", userId = currentUserId)
        _inspectorState.value = SiteInspectState.Idle
    }

    fun inspectCurrentUrl() {
        val target = _draftProject.value.websiteUrl
        viewModelScope.launch {
            _inspectorState.value = SiteInspectState.Inspecting
            val result = siteInspector.inspect(target)
            result.onSuccess { info ->
                _draftProject.value = siteInspector.applyInspectionToProject(_draftProject.value, info)
                _inspectorState.value = SiteInspectState.Inspected(info)
                val pwaBadge = if (info.pwaManifestFound) " + PWA manifest" else ""
                _statusMessage.value = "Fetched ${info.title} (HTTP ${info.httpStatusCode}$pwaBadge)"
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "Could not inspect URL"
                _inspectorState.value = SiteInspectState.Failed(msg)
                _statusMessage.value = msg
            }
        }
    }

    fun saveDraftProject(onSaved: (() -> Unit)? = null) {
        val current = _draftProject.value
        val validationError = WebProject.validateForSave(current)
        if (validationError != null) {
            _statusMessage.value = validationError
            return
        }

        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.saveProject(current)
            _isSaving.value = false
            result.onSuccess { savedId ->
                _draftProject.value = current.copy(id = savedId, userId = currentUserId)
                _statusMessage.value = if (current.id.isBlank()) {
                    "Saved \"${current.appName}\" to cloud projects"
                } else {
                    "Updated \"${current.appName}\""
                }
                onSaved?.invoke()
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Failed to save project"
            }
        }
    }

    fun duplicateProject(project: WebProject) {
        val copyName = "${project.appName.take(24)} Copy".trim().take(30)
        val duplicate = project.copy(
            id = "",
            userId = currentUserId,
            appName = copyName,
            createdAt = null,
            updatedAt = null,
        )
        viewModelScope.launch {
            val result = repository.saveProject(duplicate)
            result.onSuccess {
                _statusMessage.value = "Duplicated as \"$copyName\""
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Failed to duplicate project"
            }
        }
    }

    fun deleteProject(project: WebProject) {
        if (project.id.isBlank()) return
        viewModelScope.launch {
            val result = repository.deleteProject(project.id)
            result.onSuccess {
                if (_draftProject.value.id == project.id) {
                    _draftProject.value = _draftProject.value.copy(id = "")
                }
                _statusMessage.value = "Deleted \"${project.appName}\""
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Failed to delete project"
            }
        }
    }

    private companion object {
        const val TAG = "Web2ApkVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
