package com.example.ui

import android.view.ViewGroup
import android.webkit.WebView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Business
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.security.IntegrityResult
import com.example.ui.components.CompanyAndPeriodDialog
import com.example.ui.components.ExportReadyDialog
import com.example.ui.components.SecurityInfoDialog
import com.example.ui.components.ToolsBottomSheet
import com.example.ui.model.BmSection
import com.example.ui.theme.BmNavy
import com.example.ui.theme.BmNavyDark
import com.example.ui.viewmodel.MainUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    uiState: MainUiState,
    createWebView: () -> WebView,
    onSelectSection: (BmSection) -> Unit,
    onSelectSubTab: (BmSection, String) -> Unit,
    onSelectCompany: (String) -> Unit,
    onSelectPeriod: (String, Int) -> Unit,
    onSelectCompare: (String) -> Unit,
    onSelectCurrency: (String) -> Unit,
    onImportExcel: () -> Unit,
    onExportExcel: () -> Unit,
    onDownloadTemplate: () -> Unit,
    onExportPdf: () -> Unit,
    onPrint: () -> Unit,
    onSaveSnapshot: () -> Unit,
    onRestoreSnapshot: () -> Unit,
    onDeleteSnapshot: () -> Unit,
    onRetryIntegrity: () -> Unit,
    onSaveExportToDevice: () -> Unit,
    onShareExport: () -> Unit,
    onDismissExport: () -> Unit,
    onSetShowToolsSheet: (Boolean) -> Unit,
    onSetShowSecurityDialog: (Boolean) -> Unit,
    onSetShowContextDialog: (Boolean) -> Unit,
    onResolveConfirm: (Boolean) -> Unit,
    onClearMessage: () -> Unit
) {
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.userMessage) {
        val msg = uiState.userMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        onClearMessage()
    }

    // Return to primary Financial Statements section when pressing back from a secondary tab.
    BackHandler(enabled = uiState.selectedSection != BmSection.STATEMENTS ||
        uiState.selectedSubTabId != BmSection.STATEMENTS.subTabs.first().id
    ) {
        if (uiState.selectedSection != BmSection.STATEMENTS) {
            onSelectSection(BmSection.STATEMENTS)
        } else {
            onSelectSubTab(BmSection.STATEMENTS, BmSection.STATEMENTS.subTabs.first().id)
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 840.dp

        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                ) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = if (uiState.isErrorMessage) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                        contentColor = Color.White,
                        shape = MaterialTheme.shapes.medium
                    )
                }
            },
            bottomBar = {
                if (!useRail) {
                    BmBottomNavigationBar(
                        selectedSection = uiState.selectedSection,
                        onSelectSection = onSelectSection
                    )
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    BmSideNavigationRail(
                        selectedSection = uiState.selectedSection,
                        onSelectSection = onSelectSection
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.background)
                ) {
                    BmExecutiveHeader(
                        uiState = uiState,
                        onOpenContext = { onSetShowContextDialog(true) },
                        onOpenSecurity = { onSetShowSecurityDialog(true) },
                        onPrint = onPrint,
                        onOpenTools = { onSetShowToolsSheet(true) }
                    )

                    BmSubTabStrip(
                        section = uiState.selectedSection,
                        selectedSubTabId = uiState.selectedSubTabId,
                        onSelectSubTab = { subTabId -> onSelectSubTab(uiState.selectedSection, subTabId) }
                    )

                    AnimatedVisibility(visible = uiState.isVerifying || (uiState.integrityResult is IntegrityResult.Verified && !uiState.isEngineReady)) {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp),
                            color = MaterialTheme.colorScheme.secondary,
                            trackColor = MaterialTheme.colorScheme.primaryContainer
                        )
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        when (val integrity = uiState.integrityResult) {
                            null -> EngineLoadingState()
                            is IntegrityResult.Failed -> IntegrityFailedCard(
                                reason = integrity.reason,
                                expectedSha = integrity.expectedSha256,
                                actualSha = integrity.actualSha256,
                                onRetry = onRetryIntegrity
                            )
                            is IntegrityResult.Verified -> {
                                if (uiState.engineError != null) {
                                    EngineErrorCard(
                                        error = uiState.engineError,
                                        onRetry = onRetryIntegrity
                                    )
                                } else {
                                    AndroidView(
                                        factory = {
                                            createWebView().apply {
                                                layoutParams = ViewGroup.LayoutParams(
                                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                                    ViewGroup.LayoutParams.MATCH_PARENT
                                                )
                                            }
                                        },
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .testTag("bm_engine_webview")
                                    )
                                    if (!uiState.isEngineReady) {
                                        EngineLoadingState()
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (uiState.showToolsSheet) {
        ToolsBottomSheet(
            uiState = uiState,
            onDismiss = { onSetShowToolsSheet(false) },
            onImportExcel = onImportExcel,
            onExportExcel = onExportExcel,
            onDownloadTemplate = onDownloadTemplate,
            onExportPdf = onExportPdf,
            onPrint = onPrint,
            onSaveSnapshot = onSaveSnapshot,
            onRestoreSnapshot = onRestoreSnapshot,
            onDeleteSnapshot = onDeleteSnapshot,
            onOpenSecurityInfo = { onSetShowSecurityDialog(true) }
        )
    }

    if (uiState.showSecurityDialog) {
        SecurityInfoDialog(
            uiState = uiState,
            onDismiss = { onSetShowSecurityDialog(false) }
        )
    }

    if (uiState.showContextDialog) {
        CompanyAndPeriodDialog(
            uiState = uiState,
            onDismiss = { onSetShowContextDialog(false) },
            onSelectCompany = onSelectCompany,
            onSelectPeriod = onSelectPeriod,
            onSelectCompare = onSelectCompare,
            onSelectCurrency = onSelectCurrency
        )
    }

    uiState.pendingExport?.let { exported ->
        ExportReadyDialog(
            exportedFile = exported,
            onDismiss = onDismissExport,
            onSaveToDevice = onSaveExportToDevice,
            onShare = onShareExport
        )
    }

    uiState.confirmDialogMessage?.let { msg ->
        AlertDialog(
            onDismissRequest = { onResolveConfirm(false) },
            title = { Text("تأكيد الإجراء") },
            text = { Text(msg) },
            confirmButton = {
                Button(onClick = { onResolveConfirm(true) }) {
                    Text("تأكيد")
                }
            },
            dismissButton = {
                TextButton(onClick = { onResolveConfirm(false) }) {
                    Text("إلغاء")
                }
            }
        )
    }
}

@Composable
private fun BmExecutiveHeader(
    uiState: MainUiState,
    onOpenContext: () -> Unit,
    onOpenSecurity: () -> Unit,
    onPrint: () -> Unit,
    onOpenTools: () -> Unit
) {
    val headerBrush = Brush.horizontalGradient(listOf(BmNavyDark, BmNavy))
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(headerBrush)
            .windowInsetsPadding(WindowInsets.statusBars)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color.White.copy(alpha = 0.14f),
                    modifier = Modifier.size(40.dp)
                ) {
                    Image(
                        painter = painterResource(R.drawable.ic_bm_logo_fg_1797883125827),
                        contentDescription = stringResource(R.string.app_name),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(10.dp))
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(R.string.app_subtitle),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.78f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = onOpenSecurity,
                    modifier = Modifier.testTag("header_security_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.VerifiedUser,
                        contentDescription = stringResource(R.string.cd_security_info),
                        tint = if (uiState.integrityResult is IntegrityResult.Verified) {
                            Color(0xFF7BF280)
                        } else {
                            Color.White
                        }
                    )
                }
                IconButton(
                    onClick = onPrint,
                    modifier = Modifier.testTag("header_print_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Print,
                        contentDescription = stringResource(R.string.cd_print),
                        tint = Color.White
                    )
                }
                IconButton(
                    onClick = onOpenTools,
                    modifier = Modifier.testTag("header_tools_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Tune,
                        contentDescription = stringResource(R.string.cd_tools_menu),
                        tint = Color.White
                    )
                }
            }

            // Compact context bar displaying active company, period, currency, and demo badge
            Surface(
                onClick = onOpenContext,
                shape = RoundedCornerShape(12.dp),
                color = Color.White.copy(alpha = 0.11f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("context_bar_button")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Business,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.9f),
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = uiState.activeCompanyName.ifBlank { "جارٍ تحميل الشركات…" },
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = Icons.Outlined.CalendarMonth,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.8f),
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "${uiState.periodLabel} · ${uiState.currency}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.9f),
                        maxLines = 1
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (uiState.isDemoData) Color(0xFFE07B1E) else Color(0xFF2E9A34)
                    ) {
                        Text(
                            text = if (uiState.isDemoData) stringResource(R.string.demo_badge) else stringResource(R.string.loaded_badge),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BmSubTabStrip(
    section: BmSection,
    selectedSubTabId: String,
    onSelectSubTab: (String) -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            section.subTabs.forEach { tab ->
                val selected = tab.id == selectedSubTabId
                FilterChip(
                    selected = selected,
                    onClick = { onSelectSubTab(tab.id) },
                    label = {
                        Text(
                            text = stringResource(tab.labelRes),
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.testTag("subtab_${tab.id}")
                )
            }
        }
    }
}

@Composable
private fun BmBottomNavigationBar(
    selectedSection: BmSection,
    onSelectSection: (BmSection) -> Unit
) {
    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 4.dp,
        windowInsets = WindowInsets.navigationBars
    ) {
        BmSection.entries.forEach { section ->
            val selected = selectedSection == section
            NavigationBarItem(
                selected = selected,
                onClick = { onSelectSection(section) },
                icon = {
                    Icon(
                        imageVector = if (selected) section.selectedIcon else section.unselectedIcon,
                        contentDescription = stringResource(section.labelRes),
                        modifier = Modifier.size(22.dp)
                    )
                },
                label = {
                    Text(
                        text = stringResource(section.labelRes),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                alwaysShowLabel = true,
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                ),
                modifier = Modifier.testTag("nav_${section.id}")
            )
        }
    }
}

@Composable
private fun BmSideNavigationRail(
    selectedSection: BmSection,
    onSelectSection: (BmSection) -> Unit
) {
    NavigationRail(
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxHeight()
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        Spacer(Modifier.height(12.dp))
        BmSection.entries.forEach { section ->
            val selected = selectedSection == section
            NavigationRailItem(
                selected = selected,
                onClick = { onSelectSection(section) },
                icon = {
                    Icon(
                        imageVector = if (selected) section.selectedIcon else section.unselectedIcon,
                        contentDescription = stringResource(section.labelRes)
                    )
                },
                label = {
                    Text(
                        text = stringResource(section.labelRes),
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1
                    )
                },
                modifier = Modifier.testTag("rail_${section.id}")
            )
        }
    }
}

@Composable
private fun EngineLoadingState() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(24.dp)
        ) {
            CircularProgressIndicator(
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(38.dp)
            )
            Text(
                text = stringResource(R.string.engine_loading),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun IntegrityFailedCard(
    reason: String,
    expectedSha: String?,
    actualSha: String?,
    onRetry: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.errorContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.ErrorOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(40.dp)
                )
                Text(
                    text = stringResource(R.string.integrity_failed_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = stringResource(R.string.integrity_failed_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = reason,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
                if (!expectedSha.isNullOrBlank()) {
                    Text(
                        text = "المتوقع: $expectedSha",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
                if (!actualSha.isNullOrBlank()) {
                    Text(
                        text = "الفعلي: $actualSha",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
                Button(
                    onClick = onRetry,
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                    modifier = Modifier.testTag("integrity_retry_button")
                ) {
                    Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.action_retry))
                }
            }
        }
    }
}

@Composable
private fun EngineErrorCard(
    error: String,
    onRetry: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.ErrorOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(36.dp)
                )
                Text(
                    text = error,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center
                )
                Button(
                    onClick = onRetry,
                    modifier = Modifier.testTag("engine_retry_button")
                ) {
                    Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.action_retry))
                }
            }
        }
    }
}
