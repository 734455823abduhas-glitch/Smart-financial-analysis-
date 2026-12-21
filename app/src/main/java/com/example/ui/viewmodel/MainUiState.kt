package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.io.ExportedFile
import com.example.security.AssetIntegrityChecker
import com.example.security.IntegrityResult
import com.example.security.SecureSnapshotStore
import com.example.security.SnapshotMetadata
import com.example.security.SnapshotResult
import com.example.ui.model.BmSection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONObject

data class CompanyOption(
    val id: String,
    val name: String,
    val industry: String,
    val currency: String,
    val isDemo: Boolean
)

data class MainUiState(
    val selectedSection: BmSection = BmSection.STATEMENTS,
    val selectedSubTabId: String = BmSection.STATEMENTS.subTabs.first().id,
    val integrityResult: IntegrityResult? = null,
    val isEngineReady: Boolean = false,
    val isVerifying: Boolean = true,
    val engineError: String? = null,
    val activeCompanyId: String = "",
    val activeCompanyName: String = "",
    val isDemoData: Boolean = true,
    val periodType: String = "year",
    val periodValue: Int = 0,
    val periodLabel: String = "السنة المالية 2026",
    val compareMode: String = "budget",
    val currency: String = "SAR",
    val companies: List<CompanyOption> = emptyList(),
    val currencies: List<String> = listOf("SAR", "EGP", "USD", "EUR", "AED"),
    val hasXlsxCdn: Boolean = false,
    val hasChartsCdn: Boolean = false,
    val hasPdfCdn: Boolean = false,
    val snapshotMetadata: SnapshotMetadata? = null,
    val pendingExport: ExportedFile? = null,
    val showToolsSheet: Boolean = false,
    val showSecurityDialog: Boolean = false,
    val showContextDialog: Boolean = false,
    val userMessage: String? = null,
    val isErrorMessage: Boolean = false,
    val confirmDialogMessage: String? = null
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val snapshotStore = SecureSnapshotStore(application)
    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private var pendingJsConfirmCallback: ((Boolean) -> Unit)? = null

    init {
        verifyEngineIntegrity()
        refreshSnapshotMetadata()
    }

    fun verifyEngineIntegrity() {
        _uiState.update { it.copy(isVerifying = true, engineError = null) }
        viewModelScope.launch(Dispatchers.IO) {
            val result = AssetIntegrityChecker.verifyAssets(getApplication())
            _uiState.update {
                it.copy(
                    integrityResult = result,
                    isVerifying = false,
                    isEngineReady = false
                )
            }
        }
    }

    fun refreshSnapshotMetadata() {
        viewModelScope.launch(Dispatchers.IO) {
            val meta = snapshotStore.getMetadata()
            _uiState.update { it.copy(snapshotMetadata = meta) }
        }
    }

    fun selectSection(section: BmSection) {
        val firstTab = section.subTabs.first()
        _uiState.update {
            it.copy(
                selectedSection = section,
                selectedSubTabId = firstTab.id
            )
        }
    }

    fun selectSubTab(section: BmSection, subTabId: String) {
        _uiState.update {
            it.copy(
                selectedSection = section,
                selectedSubTabId = subTabId
            )
        }
    }

    fun onEnginePageReady() {
        _uiState.update { it.copy(isEngineReady = true, engineError = null) }
    }

    fun onEngineError(message: String) {
        _uiState.update { it.copy(engineError = message) }
    }

    fun onStateChangedJson(rawJson: String) {
        try {
            val obj = JSONObject(rawJson)
            val companiesJson = obj.optJSONArray("companies")
            val companiesList = buildList {
                if (companiesJson != null) {
                    for (i in 0 until companiesJson.length()) {
                        val c = companiesJson.optJSONObject(i) ?: continue
                        add(
                            CompanyOption(
                                id = c.optString("id"),
                                name = c.optString("name"),
                                industry = c.optString("industry"),
                                currency = c.optString("currency", "SAR"),
                                isDemo = c.optBoolean("demo", true)
                            )
                        )
                    }
                }
            }
            val currenciesJson = obj.optJSONArray("currencies")
            val currenciesList = buildList {
                if (currenciesJson != null) {
                    for (i in 0 until currenciesJson.length()) {
                        val code = currenciesJson.optString(i)
                        if (code.isNotBlank()) add(code)
                    }
                }
            }.ifEmpty { listOf("SAR", "EGP", "USD", "EUR", "AED") }

            _uiState.update { current ->
                current.copy(
                    activeCompanyId = obj.optString("companyId", current.activeCompanyId),
                    activeCompanyName = obj.optString("companyName", current.activeCompanyName),
                    isDemoData = obj.optBoolean("isDemo", current.isDemoData),
                    periodType = obj.optString("periodType", current.periodType),
                    periodValue = obj.optInt("periodValue", current.periodValue),
                    periodLabel = obj.optString("periodLabel", current.periodLabel),
                    compareMode = obj.optString("compare", current.compareMode),
                    currency = obj.optString("currency", current.currency),
                    companies = companiesList.ifEmpty { current.companies },
                    currencies = currenciesList,
                    hasXlsxCdn = obj.optBoolean("hasXlsx", current.hasXlsxCdn),
                    hasChartsCdn = obj.optBoolean("hasCharts", current.hasChartsCdn),
                    hasPdfCdn = obj.optBoolean("hasPdf", current.hasPdfCdn)
                )
            }
        } catch (e: Exception) {
            postMessage("تعذر تحديث حالة الواجهة: ${e.message ?: "خطأ في JSON"}", isError = true)
        }
    }

    fun saveEncryptedSnapshot(jsonPayload: String) {
        viewModelScope.launch(Dispatchers.IO) {
            when (val res = snapshotStore.saveSnapshot(jsonPayload)) {
                is SnapshotResult.Success -> {
                    _uiState.update {
                        it.copy(
                            snapshotMetadata = res.value,
                            userMessage = "تم حفظ اللقطة المالية المشفرة (AES-GCM) — ${res.value.charCount} حرف.",
                            isErrorMessage = false
                        )
                    }
                }
                is SnapshotResult.Error -> {
                    _uiState.update {
                        it.copy(
                            userMessage = "فشل التخزين المشفر (${res.code.name}): ${res.message}",
                            isErrorMessage = true
                        )
                    }
                }
            }
        }
    }

    fun loadEncryptedSnapshot(onLoaded: (String) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            when (val res = snapshotStore.loadSnapshot()) {
                is SnapshotResult.Success -> {
                    launch(Dispatchers.Main) {
                        onLoaded(res.value)
                    }
                }
                is SnapshotResult.Error -> {
                    _uiState.update {
                        it.copy(
                            userMessage = res.message,
                            isErrorMessage = true
                        )
                    }
                }
            }
        }
    }

    fun clearEncryptedSnapshot() {
        viewModelScope.launch(Dispatchers.IO) {
            when (val res = snapshotStore.clearSnapshot()) {
                is SnapshotResult.Success -> {
                    _uiState.update {
                        it.copy(
                            snapshotMetadata = null,
                            userMessage = "تم حذف اللقطة المشفرة من الجهاز.",
                            isErrorMessage = false
                        )
                    }
                }
                is SnapshotResult.Error -> {
                    _uiState.update {
                        it.copy(
                            userMessage = res.message,
                            isErrorMessage = true
                        )
                    }
                }
            }
        }
    }

    fun setPendingExport(exportedFile: ExportedFile?) {
        _uiState.update { it.copy(pendingExport = exportedFile) }
    }

    fun setShowToolsSheet(show: Boolean) {
        _uiState.update { it.copy(showToolsSheet = show) }
    }

    fun setShowSecurityDialog(show: Boolean) {
        _uiState.update { it.copy(showSecurityDialog = show) }
    }

    fun setShowContextDialog(show: Boolean) {
        _uiState.update { it.copy(showContextDialog = show) }
    }

    fun showConfirmDialog(message: String, onDecision: (Boolean) -> Unit) {
        pendingJsConfirmCallback?.invoke(false)
        pendingJsConfirmCallback = onDecision
        _uiState.update { it.copy(confirmDialogMessage = message) }
    }

    fun resolveConfirmDialog(confirmed: Boolean) {
        val cb = pendingJsConfirmCallback
        pendingJsConfirmCallback = null
        _uiState.update { it.copy(confirmDialogMessage = null) }
        cb?.invoke(confirmed)
    }

    fun postMessage(message: String, isError: Boolean = false) {
        _uiState.update { it.copy(userMessage = message, isErrorMessage = isError) }
    }

    fun clearMessage() {
        _uiState.update { it.copy(userMessage = null, isErrorMessage = false) }
    }

    override fun onCleared() {
        super.onCleared()
        pendingJsConfirmCallback?.invoke(false)
        pendingJsConfirmCallback = null
    }
}
