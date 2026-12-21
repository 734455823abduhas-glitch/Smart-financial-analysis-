package com.example

import android.net.Uri
import android.os.Bundle
import android.webkit.ValueCallback
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.io.DocumentIoHelper
import com.example.io.IoResult
import com.example.ui.MainScreen
import com.example.ui.model.BmSection
import com.example.ui.theme.BmFinancialTheme
import com.example.ui.viewmodel.MainViewModel
import com.example.webview.BmBridgeListener
import com.example.webview.BmEngineWebViewController
import com.example.webview.WebViewCallbacks

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()
    private lateinit var engineController: BmEngineWebViewController
    private var pendingWebFileCallback: ValueCallback<Array<Uri>>? = null

    private val excelPickerLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        val webCallback = pendingWebFileCallback
        pendingWebFileCallback = null
        if (uri == null) {
            webCallback?.onReceiveValue(null)
            return@registerForActivityResult
        }
        val displayName = DocumentIoHelper.resolveDisplayName(this, uri)
        if (!DocumentIoHelper.isAllowedExcelFileName(displayName)) {
            webCallback?.onReceiveValue(null)
            viewModel.postMessage(getString(R.string.msg_unsupported_excel), isError = true)
            return@registerForActivityResult
        }
        if (webCallback != null) {
            webCallback.onReceiveValue(arrayOf(uri))
            viewModel.postMessage(getString(R.string.msg_file_imported, displayName), isError = false)
        } else {
            viewModel.postMessage("افتح تبويب استيراد Excel داخل ميزان المراجعة ثم ارفع الملف.", isError = false)
        }
    }

    private val saveExportLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("*/*")
    ) { uri: Uri? ->
        val pending = viewModel.uiState.value.pendingExport
        if (uri == null || pending == null) {
            return@registerForActivityResult
        }
        when (val result = DocumentIoHelper.writeBytesToUri(this, uri, pending.bytes)) {
            is IoResult.Success -> {
                viewModel.setPendingExport(null)
                viewModel.postMessage(getString(R.string.msg_file_saved), isError = false)
            }
            is IoResult.Failure -> {
                viewModel.postMessage(result.message, isError = true)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        engineController = BmEngineWebViewController(
            context = this,
            bridgeListener = object : BmBridgeListener {
                override fun onStateChangedJson(json: String) {
                    runOnUiThread { viewModel.onStateChangedJson(json) }
                }

                override fun onExportFile(fileName: String, mimeType: String, bytes: ByteArray) {
                    runOnUiThread { handleExportFile(fileName, mimeType, bytes) }
                }

                override fun onRequestPrint(jobName: String) {
                    runOnUiThread { triggerPrint(jobName) }
                }

                override fun onSaveSnapshot(jsonPayload: String) {
                    viewModel.saveEncryptedSnapshot(jsonPayload)
                }

                override fun onInfo(message: String) {
                    runOnUiThread { viewModel.postMessage(message, isError = false) }
                }

                override fun onError(message: String) {
                    runOnUiThread { viewModel.postMessage(message, isError = true) }
                }
            },
            callbacks = WebViewCallbacks(
                onPageReady = {
                    viewModel.onEnginePageReady()
                    val state = viewModel.uiState.value
                    val activeTab = state.selectedSection.subTabs.firstOrNull {
                        it.id == state.selectedSubTabId
                    } ?: state.selectedSection.subTabs.first()
                    engineController.openPage(activeTab.enginePageId, activeTab.compareOverride)
                },
                onExternalUrlBlocked = { blockedUrl ->
                    viewModel.postMessage(
                        getString(R.string.msg_blocked_external_url, blockedUrl),
                        isError = true
                    )
                },
                onRequestExcelPicker = { fileCallback ->
                    pendingWebFileCallback?.onReceiveValue(null)
                    pendingWebFileCallback = fileCallback
                    excelPickerLauncher.launch(DocumentIoHelper.EXCEL_PICKER_MIME_TYPES)
                },
                onEngineError = { err ->
                    viewModel.onEngineError(err)
                },
                onJsConfirm = { message, onDecision ->
                    viewModel.showConfirmDialog(message, onDecision)
                }
            )
        )

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            BmFinancialTheme {
                MainScreen(
                    uiState = uiState,
                    createWebView = { engineController.getOrCreateWebView() },
                    onSelectSection = { section ->
                        viewModel.selectSection(section)
                        val firstTab = section.subTabs.first()
                        engineController.openPage(firstTab.enginePageId, firstTab.compareOverride)
                    },
                    onSelectSubTab = { section, subTabId ->
                        viewModel.selectSubTab(section, subTabId)
                        val tab = section.subTabs.firstOrNull { it.id == subTabId }
                            ?: section.subTabs.first()
                        engineController.openPage(tab.enginePageId, tab.compareOverride)
                    },
                    onSelectCompany = { id -> engineController.setCompany(id) },
                    onSelectPeriod = { type, value -> engineController.setPeriod(type, value) },
                    onSelectCompare = { mode -> engineController.setCompare(mode) },
                    onSelectCurrency = { code -> engineController.setCurrency(code) },
                    onImportExcel = {
                        viewModel.selectSubTab(BmSection.TRIAL_BALANCE, "import")
                        engineController.openPage("import")
                        viewModel.postMessage("اضغط زر رفع ملف البيانات لاختيار ملف XLSX أو XLS أو XLSM.", isError = false)
                    },
                    onExportExcel = { engineController.exportExcel() },
                    onDownloadTemplate = { engineController.downloadTemplate() },
                    onExportPdf = { engineController.exportCurrentPdf() },
                    onPrint = {
                        val activeState = viewModel.uiState.value
                        triggerPrint("BM_${activeState.selectedSubTabId}_${activeState.currency}")
                    },
                    onSaveSnapshot = { engineController.captureSnapshot() },
                    onRestoreSnapshot = {
                        viewModel.loadEncryptedSnapshot { json ->
                            engineController.restoreSnapshot(json)
                        }
                    },
                    onDeleteSnapshot = { viewModel.clearEncryptedSnapshot() },
                    onRetryIntegrity = {
                        viewModel.verifyEngineIntegrity()
                        engineController.reloadEngine()
                    },
                    onSaveExportToDevice = {
                        val pending = viewModel.uiState.value.pendingExport
                        if (pending != null) {
                            saveExportLauncher.launch(pending.fileName)
                        }
                    },
                    onShareExport = {
                        val pending = viewModel.uiState.value.pendingExport ?: return@MainScreen
                        when (val res = DocumentIoHelper.shareExportedFile(this, pending)) {
                            is IoResult.Success -> viewModel.setPendingExport(null)
                            is IoResult.Failure -> viewModel.postMessage(res.message, isError = true)
                        }
                    },
                    onDismissExport = { viewModel.setPendingExport(null) },
                    onSetShowToolsSheet = { viewModel.setShowToolsSheet(it) },
                    onSetShowSecurityDialog = { viewModel.setShowSecurityDialog(it) },
                    onSetShowContextDialog = { viewModel.setShowContextDialog(it) },
                    onResolveConfirm = { viewModel.resolveConfirmDialog(it) },
                    onClearMessage = { viewModel.clearMessage() }
                )
            }
        }
    }

    private fun handleExportFile(fileName: String, mimeType: String, bytes: ByteArray) {
        when (val staged = DocumentIoHelper.stageCacheFileForSharing(this, fileName, mimeType, bytes)) {
            is IoResult.Success -> {
                viewModel.setPendingExport(staged.value)
                viewModel.postMessage(getString(R.string.msg_export_ready, staged.value.fileName), isError = false)
            }
            is IoResult.Failure -> {
                viewModel.postMessage(getString(R.string.msg_export_failed, staged.message), isError = true)
            }
        }
    }

    private fun triggerPrint(jobName: String) {
        val wv = engineController.getWebView()
        if (wv == null) {
            viewModel.postMessage(getString(R.string.msg_print_failed, "المحرك غير جاهز بعد"), isError = true)
            return
        }
        when (val res = DocumentIoHelper.printWebView(this, wv, jobName)) {
            is IoResult.Success -> viewModel.postMessage(getString(R.string.msg_print_started), isError = false)
            is IoResult.Failure -> viewModel.postMessage(getString(R.string.msg_print_failed, res.message), isError = true)
        }
    }

    override fun onDestroy() {
        pendingWebFileCallback?.onReceiveValue(null)
        pendingWebFileCallback = null
        engineController.destroy()
        super.onDestroy()
    }
}
