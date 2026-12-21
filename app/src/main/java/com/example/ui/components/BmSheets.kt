package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.io.ExportedFile
import com.example.security.IntegrityResult
import com.example.security.WebViewOriginPolicy
import com.example.ui.viewmodel.MainUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToolsBottomSheet(
    uiState: MainUiState,
    onDismiss: () -> Unit,
    onImportExcel: () -> Unit,
    onExportExcel: () -> Unit,
    onDownloadTemplate: () -> Unit,
    onExportPdf: () -> Unit,
    onPrint: () -> Unit,
    onSaveSnapshot: () -> Unit,
    onRestoreSnapshot: () -> Unit,
    onDeleteSnapshot: () -> Unit,
    onOpenSecurityInfo: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = stringResource(R.string.tools_sheet_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary
            )

            Text(
                text = "استيراد وتصدير Excel والطباعة",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            SheetActionRow(
                icon = Icons.Outlined.UploadFile,
                title = stringResource(R.string.action_import_excel),
                subtitle = "يدعم ملفات XLSX وXLS وXLSM عبر منتقي النظام الآمن",
                tag = "sheet_import_excel_button",
                onClick = {
                    onDismiss()
                    onImportExcel()
                }
            )
            SheetActionRow(
                icon = Icons.Outlined.TableChart,
                title = stringResource(R.string.action_export_excel),
                subtitle = "تصدير دفتر الحسابات وبيانات الشركة الحالية إلى Excel",
                tag = "sheet_export_excel_button",
                onClick = {
                    onDismiss()
                    onExportExcel()
                }
            )
            SheetActionRow(
                icon = Icons.Outlined.CloudDownload,
                title = "تحميل قالب Excel الفارغ",
                subtitle = "دليل حسابات كامل (+5,000 حساب) مع أوراق المطابقة",
                tag = "sheet_download_template_button",
                onClick = {
                    onDismiss()
                    onDownloadTemplate()
                }
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onExportPdf()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("sheet_export_pdf_button")
                ) {
                    Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("حفظ PDF", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Button(
                    onClick = {
                        onDismiss()
                        onPrint()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("sheet_print_button")
                ) {
                    Icon(Icons.Outlined.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("طباعة", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

            Text(
                text = "التخزين المشفر المحلي (Keystore / AES-GCM)",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    val meta = uiState.snapshotMetadata
                    Text(
                        text = if (meta != null) {
                            stringResource(R.string.snapshot_meta_format, meta.formattedTimestamp(), meta.charCount.toString())
                        } else {
                            stringResource(R.string.snapshot_none)
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.snapshot_encryption_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        onDismiss()
                        onSaveSnapshot()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("sheet_save_snapshot_button")
                ) {
                    Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("حفظ مشفر", maxLines = 1)
                }
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onRestoreSnapshot()
                    },
                    enabled = uiState.snapshotMetadata != null,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("sheet_restore_snapshot_button")
                ) {
                    Icon(Icons.Outlined.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("استرجاع", maxLines = 1)
                }
            }

            if (uiState.snapshotMetadata != null) {
                TextButton(
                    onClick = {
                        onDismiss()
                        onDeleteSnapshot()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("sheet_delete_snapshot_button")
                ) {
                    Icon(
                        Icons.Outlined.DeleteOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.action_delete_snapshot),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

            SheetActionRow(
                icon = Icons.Outlined.VerifiedUser,
                title = stringResource(R.string.action_security_status),
                subtitle = "التحقق من بصمة SHA-256، العزل الأمني، ومكتبات CDN",
                tag = "sheet_security_info_button",
                onClick = {
                    onDismiss()
                    onOpenSecurityInfo()
                }
            )
        }
    }
}

@Composable
private fun SheetActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(9.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun SecurityInfoDialog(
    uiState: MainUiState,
    onDismiss: () -> Unit
) {
    val integrity = uiState.integrityResult
    val shaText = when (integrity) {
        is IntegrityResult.Verified -> integrity.actualSha256
        is IntegrityResult.Failed -> integrity.actualSha256 ?: "غير متاح"
        null -> "جارٍ التحقق…"
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Outlined.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = stringResource(R.string.security_sheet_title),
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                InfoCardBlock(
                    label = stringResource(R.string.security_sha_label),
                    value = shaText,
                    monospace = true
                )
                InfoCardBlock(
                    label = stringResource(R.string.security_origin_label),
                    value = WebViewOriginPolicy.ALLOWED_ORIGIN,
                    monospace = true
                )
                InfoCardBlock(
                    label = stringResource(R.string.security_storage_label),
                    value = stringResource(R.string.security_storage_value)
                )
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = stringResource(R.string.security_cdn_title),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                        Text(
                            text = stringResource(R.string.security_cdn_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.security_local_list),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.security_cdn_list),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val cdnStatus = buildString {
                    append("حالة تحميل CDN الآن: ")
                    append("Chart.js=").append(if (uiState.hasChartsCdn) "متصل" else "غير محمّل")
                    append(" · XLSX=").append(if (uiState.hasXlsxCdn) "متصل" else "غير محمّل")
                    append(" · PDF=").append(if (uiState.hasPdfCdn) "متصل" else "غير محمّل")
                }
                Text(
                    text = cdnStatus,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                modifier = Modifier.testTag("security_dialog_close_button")
            ) {
                Text(stringResource(R.string.action_close))
            }
        }
    )
}

@Composable
private fun InfoCardBlock(
    label: String,
    value: String,
    monospace: Boolean = false
) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = if (monospace) FontFamily.Monospace else MaterialTheme.typography.bodySmall.fontFamily,
                    fontWeight = FontWeight.Medium
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
fun CompanyAndPeriodDialog(
    uiState: MainUiState,
    onDismiss: () -> Unit,
    onSelectCompany: (String) -> Unit,
    onSelectPeriod: (String, Int) -> Unit,
    onSelectCompare: (String) -> Unit,
    onSelectCurrency: (String) -> Unit
) {
    val periodOptions = listOf(
        "year" to 0 to "السنة المالية",
        "quarter" to 0 to "Q1",
        "quarter" to 1 to "Q2",
        "quarter" to 2 to "Q3",
        "quarter" to 3 to "Q4",
        "half" to 0 to "H1",
        "half" to 1 to "H2"
    )
    val compareOptions = listOf(
        "budget" to "مقابل الموازنة",
        "py" to "مقابل العام السابق",
        "prev" to "مقابل الفترة السابقة"
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("اختيار الشركة والفترة والمقارنة", style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(stringResource(R.string.company_label), style = MaterialTheme.typography.labelLarge)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    uiState.companies.forEach { company ->
                        val selected = company.id == uiState.activeCompanyId
                        Surface(
                            onClick = { onSelectCompany(company.id) },
                            shape = MaterialTheme.shapes.small,
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            border = BorderStroke(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("company_option_${company.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = company.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (company.isDemo) stringResource(R.string.demo_badge) else stringResource(R.string.loaded_badge),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (company.isDemo) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                    }
                }

                Text(stringResource(R.string.period_label), style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    periodOptions.forEach { (pair, label) ->
                        val (type, value) = pair
                        FilterChip(
                            selected = uiState.periodType == type && uiState.periodValue == value,
                            onClick = { onSelectPeriod(type, value) },
                            label = { Text(label) }
                        )
                    }
                }

                Text(stringResource(R.string.compare_label), style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    compareOptions.forEach { (mode, label) ->
                        FilterChip(
                            selected = uiState.compareMode == mode,
                            onClick = { onSelectCompare(mode) },
                            label = { Text(label) }
                        )
                    }
                }

                Text(stringResource(R.string.currency_label), style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    uiState.currencies.forEach { code ->
                        FilterChip(
                            selected = uiState.currency == code,
                            onClick = { onSelectCurrency(code) },
                            label = { Text(code) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                modifier = Modifier.testTag("context_dialog_done_button")
            ) {
                Text(stringResource(R.string.action_close))
            }
        }
    )
}

@Composable
fun ExportReadyDialog(
    exportedFile: ExportedFile,
    onDismiss: () -> Unit,
    onSaveToDevice: () -> Unit,
    onShare: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Outlined.Download,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary
            )
        },
        title = {
            Text(stringResource(R.string.export_dialog_title), style = MaterialTheme.typography.titleMedium)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(exportedFile.fileName, style = MaterialTheme.typography.labelLarge)
                val kb = (exportedFile.sizeBytes / 1024L).coerceAtLeast(1L)
                Text(
                    text = "الحجم: $kb كيلوبايت — النوع: ${if (exportedFile.mimeType.contains("pdf")) "PDF" else "Excel (XLSX)"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onSaveToDevice,
                modifier = Modifier.testTag("export_save_button")
            ) {
                Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.action_save_to_device))
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                OutlinedButton(
                    onClick = onShare,
                    modifier = Modifier.testTag("export_share_button")
                ) {
                    Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.action_share))
                }
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.action_close))
                }
            }
        }
    )
}
