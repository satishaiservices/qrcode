package `in`.satishyadav.sanket.ui.generate

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import `in`.satishyadav.sanket.core.BarcodeOptions
import `in`.satishyadav.sanket.core.CodeGenerator
import `in`.satishyadav.sanket.core.ExportFormat
import `in`.satishyadav.sanket.core.MediaExporter
import `in`.satishyadav.sanket.core.QrErrorCorrection
import `in`.satishyadav.sanket.core.QrOptions
import `in`.satishyadav.sanket.core.SvgExporter
import `in`.satishyadav.sanket.data.HistoryEntry
import `in`.satishyadav.sanket.ui.components.SanketTopBar
import `in`.satishyadav.sanket.ui.theme.ThemeMode
import `in`.satishyadav.sanket.util.BarcodeValidator
import `in`.satishyadav.sanket.util.BarcodeValidator.BarcodeFormat
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class GenerateMode(val label: String) {
    QR("QR Code"),
    BARCODE("Barcode")
}

private val RESOLUTION_STEPS = listOf(256, 512, 768, 800, 1024, 1536, 2048, 3072, 4096)

/**
 * Screen 3 — Offline QR Code & 1D Barcode Generator with live preview, full customization,
 * and PNG / SVG / JPEG export via MediaStore or FileProvider Share Sheet.
 */
@Composable
fun GenerateScreen(
    themeMode: ThemeMode,
    onCycleThemeMode: () -> Unit,
    onAboutClick: () -> Unit,
    onBackClick: () -> Unit,
    onSaveHistory: (HistoryEntry) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    // ALWAYS defaults to QR Code mode.
    var generateMode by remember { mutableStateOf(GenerateMode.QR) }

    // QR Code template state
    var selectedTemplate by remember { mutableStateOf(QrTemplate.DEFAULT) }
    var urlInput by remember { mutableStateOf("") }
    var textInput by remember { mutableStateOf("") }
    var wifiSsid by remember { mutableStateOf("") }
    var wifiPassword by remember { mutableStateOf("") }
    var wifiAuth by remember { mutableStateOf("WPA") }
    var wifiHidden by remember { mutableStateOf(false) }
    var upiVpa by remember { mutableStateOf("") }
    var upiName by remember { mutableStateOf("") }
    var upiAmount by remember { mutableStateOf("") }
    var upiNote by remember { mutableStateOf("") }
    var vCardName by remember { mutableStateOf("") }
    var vCardPhone by remember { mutableStateOf("") }
    var vCardEmail by remember { mutableStateOf("") }
    var vCardOrg by remember { mutableStateOf("") }
    var vCardWebsite by remember { mutableStateOf("") }
    var emailTo by remember { mutableStateOf("") }
    var emailSubject by remember { mutableStateOf("") }
    var emailBody by remember { mutableStateOf("") }
    var smsPhone by remember { mutableStateOf("") }
    var smsBody by remember { mutableStateOf("") }
    var phoneInput by remember { mutableStateOf("") }

    var errorCorrection by remember { mutableStateOf(QrErrorCorrection.DEFAULT) }
    var quietZoneMargin by remember { mutableFloatStateOf(QrOptions.DEFAULT_QUIET_ZONE.toFloat()) }

    // Barcode state (defaults to EAN-13, Book/Retail text ON)
    var barcodeFormat by remember { mutableStateOf(BarcodeFormat.EAN_13) }
    var barcodeInput by remember { mutableStateOf("") }
    var showBarcodeText by remember { mutableStateOf(true) }

    // Shared customization & export state
    var foregroundColor by remember { mutableIntStateOf(QrOptions.DEFAULT_FOREGROUND_COLOR) }
    var backgroundColor by remember { mutableIntStateOf(QrOptions.DEFAULT_BACKGROUND_COLOR) }
    var qrSizePx by remember { mutableFloatStateOf(QrOptions.DEFAULT_SIZE_PX.toFloat()) }
    var barcodeWidthPx by remember { mutableFloatStateOf(BarcodeOptions.DEFAULT_WIDTH_PX.toFloat()) }
    var exportFormat by remember { mutableStateOf(ExportFormat.DEFAULT) }
    var transparentBackground by remember { mutableStateOf(false) }

    // Derived payload & validation
    val qrPayload = remember(
        selectedTemplate,
        urlInput, textInput,
        wifiSsid, wifiPassword, wifiAuth, wifiHidden,
        upiVpa, upiName, upiAmount, upiNote,
        vCardName, vCardPhone, vCardEmail, vCardOrg, vCardWebsite,
        emailTo, emailSubject, emailBody,
        smsPhone, smsBody, phoneInput
    ) {
        when (selectedTemplate) {
            QrTemplate.URL -> QrTemplateEncoder.encodeUrl(urlInput)
            QrTemplate.TEXT -> QrTemplateEncoder.encodeText(textInput)
            QrTemplate.WIFI -> QrTemplateEncoder.encodeWifi(wifiSsid, wifiPassword, wifiAuth, wifiHidden)
            QrTemplate.UPI -> QrTemplateEncoder.encodeUpi(upiVpa, upiName, upiAmount, upiNote)
            QrTemplate.VCARD -> QrTemplateEncoder.encodeVCard(vCardName, vCardPhone, vCardEmail, vCardOrg, vCardWebsite)
            QrTemplate.EMAIL -> QrTemplateEncoder.encodeEmail(emailTo, emailSubject, emailBody)
            QrTemplate.SMS -> QrTemplateEncoder.encodeSms(smsPhone, smsBody)
            QrTemplate.PHONE -> QrTemplateEncoder.encodePhone(phoneInput)
        }
    }

    val barcodeValidation = remember(barcodeFormat, barcodeInput) {
        if (barcodeInput.isBlank()) null else BarcodeValidator.validate(barcodeFormat, barcodeInput)
    }

    val isReadyToGenerate = if (generateMode == GenerateMode.QR) {
        qrPayload.isNotBlank()
    } else {
        barcodeValidation?.isValid == true
    }

    val effectiveTransparent = when (exportFormat) {
        ExportFormat.SVG -> true
        ExportFormat.JPEG -> false
        ExportFormat.PNG -> transparentBackground
    }

    // Live preview bitmap (generated off main thread with small debounce at preview resolution)
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var previewError by remember { mutableStateOf<String?>(null) }
    var isExporting by remember { mutableStateOf(false) }

    LaunchedEffect(
        generateMode,
        qrPayload,
        errorCorrection,
        quietZoneMargin,
        barcodeFormat,
        barcodeInput,
        showBarcodeText,
        foregroundColor,
        backgroundColor,
        effectiveTransparent
    ) {
        if (!isReadyToGenerate) {
            previewBitmap = null
            previewError = null
            return@LaunchedEffect
        }
        delay(160L)
        val result = if (generateMode == GenerateMode.QR) {
            CodeGenerator.generateQrBitmap(
                content = qrPayload,
                options = QrOptions(
                    errorCorrection = errorCorrection,
                    quietZoneMargin = quietZoneMargin.roundToInt(),
                    sizePx = 512,
                    foregroundColor = foregroundColor,
                    backgroundColor = backgroundColor,
                    transparentBackground = effectiveTransparent
                )
            )
        } else {
            CodeGenerator.generateBarcodeBitmap(
                content = barcodeInput,
                options = BarcodeOptions(
                    format = barcodeFormat,
                    widthPx = 800,
                    heightPx = 320,
                    showHumanReadableText = showBarcodeText,
                    foregroundColor = foregroundColor,
                    backgroundColor = backgroundColor,
                    transparentBackground = effectiveTransparent
                )
            )
        }
        result.onSuccess {
            previewBitmap = it
            previewError = null
        }.onFailure {
            previewBitmap = null
            previewError = it.message
        }
    }

    fun buildQrExportOptions(): QrOptions = QrOptions(
        errorCorrection = errorCorrection,
        quietZoneMargin = quietZoneMargin.roundToInt(),
        sizePx = qrSizePx.roundToInt(),
        foregroundColor = foregroundColor,
        backgroundColor = backgroundColor,
        transparentBackground = effectiveTransparent
    )

    fun buildBarcodeExportOptions(): BarcodeOptions {
        val width = barcodeWidthPx.roundToInt()
        val height = (width * 0.4f).roundToInt().coerceIn(BarcodeOptions.MIN_HEIGHT_PX, BarcodeOptions.MAX_HEIGHT_PX)
        return BarcodeOptions(
            format = barcodeFormat,
            widthPx = width,
            heightPx = height,
            showHumanReadableText = showBarcodeText,
            foregroundColor = foregroundColor,
            backgroundColor = backgroundColor,
            transparentBackground = effectiveTransparent
        )
    }

    fun performSave() {
        if (!isReadyToGenerate || isExporting) return
        isExporting = true
        scope.launch {
            val exportResult = if (generateMode == GenerateMode.QR) {
                MediaExporter.saveQrToGallery(
                    context = context,
                    content = qrPayload,
                    format = exportFormat,
                    options = buildQrExportOptions()
                )
            } else {
                MediaExporter.saveBarcodeToGallery(
                    context = context,
                    content = barcodeInput,
                    format = exportFormat,
                    options = buildBarcodeExportOptions()
                )
            }

            exportResult.onSuccess { output ->
                val historyEntry = if (generateMode == GenerateMode.QR) {
                    HistoryEntry(
                        mode = HistoryEntry.MODE_QR,
                        direction = HistoryEntry.DIRECTION_GENERATED,
                        format = selectedTemplate.formatKey,
                        rawContent = qrPayload
                    )
                } else {
                    HistoryEntry(
                        mode = HistoryEntry.MODE_BARCODE,
                        direction = HistoryEntry.DIRECTION_GENERATED,
                        format = barcodeFormat.formatKey,
                        rawContent = barcodeValidation?.normalizedContent ?: barcodeInput.trim()
                    )
                }
                onSaveHistory(historyEntry)
                snackbarHostState.showSnackbar("Saved ${output.fileName} to ${output.savedLocation}")
            }.onFailure { error ->
                snackbarHostState.showSnackbar(error.message ?: "Export failed.")
            }
            isExporting = false
        }
    }

    fun performShare() {
        if (!isReadyToGenerate || isExporting) return
        isExporting = true
        scope.launch {
            val shareResult = when {
                exportFormat == ExportFormat.SVG && generateMode == GenerateMode.QR -> {
                    val svg = SvgExporter.generateQrSvg(qrPayload, buildQrExportOptions().copy(transparentBackground = true))
                    svg.fold(
                        onSuccess = { MediaExporter.prepareSvgShareUri(context, it) },
                        onFailure = { Result.failure(it) }
                    )
                }

                exportFormat == ExportFormat.SVG && generateMode == GenerateMode.BARCODE -> {
                    val svg = SvgExporter.generateBarcodeSvg(barcodeInput, buildBarcodeExportOptions().copy(transparentBackground = true))
                    svg.fold(
                        onSuccess = { MediaExporter.prepareSvgShareUri(context, it) },
                        onFailure = { Result.failure(it) }
                    )
                }

                generateMode == GenerateMode.QR -> {
                    val bmp = CodeGenerator.generateQrBitmap(qrPayload, buildQrExportOptions())
                    bmp.fold(
                        onSuccess = { bitmap ->
                            try {
                                MediaExporter.prepareBitmapShareUri(context, bitmap, exportFormat, backgroundColor)
                            } finally {
                                bitmap.recycle()
                            }
                        },
                        onFailure = { Result.failure(it) }
                    )
                }

                else -> {
                    val bmp = CodeGenerator.generateBarcodeBitmap(barcodeInput, buildBarcodeExportOptions())
                    bmp.fold(
                        onSuccess = { bitmap ->
                            try {
                                MediaExporter.prepareBitmapShareUri(context, bitmap, exportFormat, backgroundColor)
                            } finally {
                                bitmap.recycle()
                            }
                        },
                        onFailure = { Result.failure(it) }
                    )
                }
            }

            shareResult.onSuccess { output ->
                context.startActivity(MediaExporter.createShareIntent(output))
            }.onFailure { error ->
                snackbarHostState.showSnackbar(error.message ?: "Unable to prepare share file.")
            }
            isExporting = false
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            SanketTopBar(
                title = "Generate",
                themeMode = themeMode,
                onCycleThemeMode = onCycleThemeMode,
                onAboutClick = onAboutClick,
                showBackButton = true,
                onBackClick = onBackClick
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top segmented toggle: [ QR Code | Barcode ]
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Row(modifier = Modifier.padding(4.dp)) {
                    GenerateMode.entries.forEach { mode ->
                        val selected = mode == generateMode
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(CircleShape)
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primary else Color.Transparent
                                )
                                .clickable { generateMode = mode }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (selected) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }
                }
            }

            // Live Preview Card
            PreviewCard(
                bitmap = previewBitmap,
                isQrMode = generateMode == GenerateMode.QR,
                showCheckerboard = effectiveTransparent,
                placeholderText = if (generateMode == GenerateMode.QR) {
                    "Enter details below to preview your QR code"
                } else {
                    barcodeValidation?.errorMessage ?: "Enter ${barcodeFormat.displayName} digits below"
                },
                errorText = previewError
            )

            // Mode-specific Template / Format Chips + Inputs
            if (generateMode == GenerateMode.QR) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(horizontal = 2.dp)
                ) {
                    items(QrTemplate.entries) { template ->
                        FilterChip(
                            selected = template == selectedTemplate,
                            onClick = { selectedTemplate = template },
                            label = { Text(template.label) }
                        )
                    }
                }

                QrInputCard(
                    template = selectedTemplate,
                    urlInput = urlInput, onUrlChange = { urlInput = it },
                    textInput = textInput, onTextChange = { textInput = it },
                    wifiSsid = wifiSsid, onWifiSsidChange = { wifiSsid = it },
                    wifiPassword = wifiPassword, onWifiPasswordChange = { wifiPassword = it },
                    wifiAuth = wifiAuth, onWifiAuthChange = { wifiAuth = it },
                    wifiHidden = wifiHidden, onWifiHiddenChange = { wifiHidden = it },
                    upiVpa = upiVpa, onUpiVpaChange = { upiVpa = it },
                    upiName = upiName, onUpiNameChange = { upiName = it },
                    upiAmount = upiAmount, onUpiAmountChange = { upiAmount = it },
                    upiNote = upiNote, onUpiNoteChange = { upiNote = it },
                    vCardName = vCardName, onVCardNameChange = { vCardName = it },
                    vCardPhone = vCardPhone, onVCardPhoneChange = { vCardPhone = it },
                    vCardEmail = vCardEmail, onVCardEmailChange = { vCardEmail = it },
                    vCardOrg = vCardOrg, onVCardOrgChange = { vCardOrg = it },
                    vCardWebsite = vCardWebsite, onVCardWebsiteChange = { vCardWebsite = it },
                    emailTo = emailTo, onEmailToChange = { emailTo = it },
                    emailSubject = emailSubject, onEmailSubjectChange = { emailSubject = it },
                    emailBody = emailBody, onEmailBodyChange = { emailBody = it },
                    smsPhone = smsPhone, onSmsPhoneChange = { smsPhone = it },
                    smsBody = smsBody, onSmsBodyChange = { smsBody = it },
                    phoneInput = phoneInput, onPhoneChange = { phoneInput = it }
                )

                // QR Error Correction & Quiet-Zone Margin Card
                SectionCard(title = "QR Options") {
                    Text(
                        text = "Error Correction Level",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(QrErrorCorrection.entries) { level ->
                            FilterChip(
                                selected = level == errorCorrection,
                                onClick = { errorCorrection = level },
                                label = { Text("${level.label} (${level.recoveryPercent})") }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Quiet-Zone Margin",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${quietZoneMargin.roundToInt()} modules",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Slider(
                        value = quietZoneMargin,
                        onValueChange = { quietZoneMargin = it },
                        valueRange = 0f..10f,
                        steps = 9
                    )
                }
            } else {
                // Barcode Format Chips
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(horizontal = 2.dp)
                ) {
                    items(BarcodeFormat.entries) { fmt ->
                        FilterChip(
                            selected = fmt == barcodeFormat,
                            onClick = { barcodeFormat = fmt },
                            label = { Text(fmt.displayName) }
                        )
                    }
                }

                // Barcode Input Card with inline digit helper & Book/Retail toggle
                SectionCard(title = "${barcodeFormat.displayName} Data") {
                    val helperText = barcodeHelperText(barcodeFormat, barcodeInput, barcodeValidation)
                    val isError = barcodeValidation != null && !barcodeValidation.isValid

                    OutlinedTextField(
                        value = barcodeInput,
                        onValueChange = { raw ->
                            barcodeInput = if (barcodeFormat == BarcodeFormat.CODE_39) {
                                raw.uppercase(java.util.Locale.ROOT)
                            } else {
                                raw
                            }
                        },
                        label = { Text("Enter ${barcodeFormat.displayName} value") },
                        singleLine = true,
                        isError = isError,
                        supportingText = {
                            Text(
                                text = helperText,
                                color = if (isError) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = when (barcodeFormat) {
                                BarcodeFormat.EAN_13,
                                BarcodeFormat.UPC_A,
                                BarcodeFormat.EAN_8,
                                BarcodeFormat.ITF -> KeyboardType.Number
                                else -> KeyboardType.Ascii
                            }
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Show numbers below",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Book / retail style digits under vertical bars",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = showBarcodeText,
                            onCheckedChange = { showBarcodeText = it }
                        )
                    }
                }
            }

            // Shared Customization & Export Card
            SectionCard(title = "Customize & Export") {
                ColorPickerControl(
                    label = "Foreground",
                    colorArgb = foregroundColor,
                    onColorChange = { foregroundColor = it }
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                ColorPickerControl(
                    label = "Background",
                    colorArgb = backgroundColor,
                    enabled = !effectiveTransparent,
                    onColorChange = { backgroundColor = it }
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Resolution slider (256 px .. 4096 px)
                val activeSize = if (generateMode == GenerateMode.QR) {
                    qrSizePx.roundToInt()
                } else {
                    barcodeWidthPx.roundToInt()
                }
                val sizeLabel = if (generateMode == GenerateMode.QR) {
                    "$activeSize × $activeSize px"
                } else {
                    val h = (activeSize * 0.4f).roundToInt().coerceIn(BarcodeOptions.MIN_HEIGHT_PX, BarcodeOptions.MAX_HEIGHT_PX)
                    "$activeSize × $h px"
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Export Resolution",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (exportFormat == ExportFormat.SVG) "Vector (∞)" else sizeLabel,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Slider(
                    value = if (generateMode == GenerateMode.QR) qrSizePx else barcodeWidthPx,
                    onValueChange = { raw ->
                        val snapped = snapResolution(raw.roundToInt()).toFloat()
                        if (generateMode == GenerateMode.QR) {
                            qrSizePx = snapped
                        } else {
                            barcodeWidthPx = snapped
                        }
                    },
                    valueRange = 256f..4096f,
                    enabled = exportFormat != ExportFormat.SVG
                )

                // Export format chips
                Text(
                    text = "Export Format",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExportFormat.entries.forEach { format ->
                        FilterChip(
                            selected = format == exportFormat,
                            onClick = { exportFormat = format },
                            label = { Text(format.displayName) }
                        )
                    }
                }

                // Transparency switch (PNG configurable; SVG always transparent; JPEG always solid)
                if (exportFormat == ExportFormat.PNG) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Transparent Background",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Saves PNG with alpha = 0 background",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = transparentBackground,
                            onCheckedChange = { transparentBackground = it }
                        )
                    }
                } else {
                    Text(
                        text = if (exportFormat == ExportFormat.SVG) {
                            "SVG exports are infinite vector XML with no background fill."
                        } else {
                            "JPEG exports always use a solid background color."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                // Save & Share Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { performSave() },
                        enabled = isReadyToGenerate && !isExporting,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp),
                        shape = CircleShape
                    ) {
                        if (isExporting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Save")
                        }
                    }

                    OutlinedButton(
                        onClick = { performShare() },
                        enabled = isReadyToGenerate && !isExporting,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp),
                        shape = CircleShape
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Share")
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun PreviewCard(
    bitmap: Bitmap?,
    isQrMode: Boolean,
    showCheckerboard: Boolean,
    placeholderText: String,
    errorText: String?
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
                .aspectRatio(if (isQrMode) 1.25f else 2.2f),
            contentAlignment = Alignment.Center
        ) {
            if (showCheckerboard && bitmap != null) {
                CheckerboardBackground(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(MaterialTheme.shapes.medium)
                )
            }

            when {
                bitmap != null -> Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = if (isQrMode) "Generated QR code preview" else "Generated barcode preview",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
                errorText != null -> Text(
                    text = errorText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
                else -> Text(
                    text = placeholderText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun CheckerboardBackground(modifier: Modifier = Modifier) {
    val light = MaterialTheme.colorScheme.surfaceContainerLowest
    val dark = MaterialTheme.colorScheme.surfaceContainerHigh
    Canvas(modifier = modifier) {
        val tile = 14.dp.toPx()
        val cols = (size.width / tile).toInt() + 1
        val rows = (size.height / tile).toInt() + 1
        for (r in 0..rows) {
            for (c in 0..cols) {
                drawRect(
                    color = if ((r + c) % 2 == 0) light else dark,
                    topLeft = Offset(c * tile, r * tile),
                    size = Size(tile, tile)
                )
            }
        }
    }
}

@Composable
private fun SectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
            content()
        }
    }
}

@Composable
private fun QrInputCard(
    template: QrTemplate,
    urlInput: String, onUrlChange: (String) -> Unit,
    textInput: String, onTextChange: (String) -> Unit,
    wifiSsid: String, onWifiSsidChange: (String) -> Unit,
    wifiPassword: String, onWifiPasswordChange: (String) -> Unit,
    wifiAuth: String, onWifiAuthChange: (String) -> Unit,
    wifiHidden: Boolean, onWifiHiddenChange: (Boolean) -> Unit,
    upiVpa: String, onUpiVpaChange: (String) -> Unit,
    upiName: String, onUpiNameChange: (String) -> Unit,
    upiAmount: String, onUpiAmountChange: (String) -> Unit,
    upiNote: String, onUpiNoteChange: (String) -> Unit,
    vCardName: String, onVCardNameChange: (String) -> Unit,
    vCardPhone: String, onVCardPhoneChange: (String) -> Unit,
    vCardEmail: String, onVCardEmailChange: (String) -> Unit,
    vCardOrg: String, onVCardOrgChange: (String) -> Unit,
    vCardWebsite: String, onVCardWebsiteChange: (String) -> Unit,
    emailTo: String, onEmailToChange: (String) -> Unit,
    emailSubject: String, onEmailSubjectChange: (String) -> Unit,
    emailBody: String, onEmailBodyChange: (String) -> Unit,
    smsPhone: String, onSmsPhoneChange: (String) -> Unit,
    smsBody: String, onSmsBodyChange: (String) -> Unit,
    phoneInput: String, onPhoneChange: (String) -> Unit
) {
    SectionCard(title = "${template.label} Details") {
        when (template) {
            QrTemplate.URL -> {
                OutlinedTextField(
                    value = urlInput,
                    onValueChange = onUrlChange,
                    label = { Text("Website URL") },
                    placeholder = { Text("https://example.com") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AssistChip(
                        onClick = {
                            if (!urlInput.startsWith("https://", ignoreCase = true)) {
                                onUrlChange("https://" + urlInput.removePrefix("http://"))
                            }
                        },
                        label = { Text("https://") }
                    )
                    AssistChip(
                        onClick = {
                            if (!urlInput.contains("www.", ignoreCase = true)) {
                                val stripped = urlInput
                                    .replaceFirst(Regex("^https?://", RegexOption.IGNORE_CASE), "")
                                onUrlChange("https://www.$stripped")
                            }
                        },
                        label = { Text("www.") }
                    )
                }
            }

            QrTemplate.TEXT -> {
                OutlinedTextField(
                    value = textInput,
                    onValueChange = onTextChange,
                    label = { Text("Plain text") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            QrTemplate.WIFI -> {
                var showPw by remember { mutableStateOf(false) }
                OutlinedTextField(
                    value = wifiSsid,
                    onValueChange = onWifiSsidChange,
                    label = { Text("Network name (SSID)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("WPA", "WEP", "nopass").forEach { auth ->
                        FilterChip(
                            selected = wifiAuth == auth,
                            onClick = { onWifiAuthChange(auth) },
                            label = { Text(if (auth == "nopass") "Open" else auth) }
                        )
                    }
                }
                if (wifiAuth != "nopass") {
                    OutlinedTextField(
                        value = wifiPassword,
                        onValueChange = onWifiPasswordChange,
                        label = { Text("Password") },
                        singleLine = true,
                        visualTransformation = if (showPw) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showPw = !showPw }) {
                                Icon(
                                    imageVector = if (showPw) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = if (showPw) "Hide password" else "Show password"
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Hidden network", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = wifiHidden, onCheckedChange = onWifiHiddenChange)
                }
            }

            QrTemplate.UPI -> {
                OutlinedTextField(
                    value = upiVpa,
                    onValueChange = onUpiVpaChange,
                    label = { Text("UPI ID (VPA)") },
                    placeholder = { Text("name@upi") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = upiName,
                    onValueChange = onUpiNameChange,
                    label = { Text("Payee name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = upiAmount,
                    onValueChange = onUpiAmountChange,
                    label = { Text("Amount (optional, INR)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = upiNote,
                    onValueChange = onUpiNoteChange,
                    label = { Text("Note (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            QrTemplate.VCARD -> {
                OutlinedTextField(
                    value = vCardName,
                    onValueChange = onVCardNameChange,
                    label = { Text("Full name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = vCardPhone,
                    onValueChange = onVCardPhoneChange,
                    label = { Text("Phone") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = vCardEmail,
                    onValueChange = onVCardEmailChange,
                    label = { Text("Email") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = vCardOrg,
                    onValueChange = onVCardOrgChange,
                    label = { Text("Organization (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = vCardWebsite,
                    onValueChange = onVCardWebsiteChange,
                    label = { Text("Website (optional)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            QrTemplate.EMAIL -> {
                OutlinedTextField(
                    value = emailTo,
                    onValueChange = onEmailToChange,
                    label = { Text("Recipient email") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = emailSubject,
                    onValueChange = onEmailSubjectChange,
                    label = { Text("Subject") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = emailBody,
                    onValueChange = onEmailBodyChange,
                    label = { Text("Message") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            QrTemplate.SMS -> {
                OutlinedTextField(
                    value = smsPhone,
                    onValueChange = onSmsPhoneChange,
                    label = { Text("Phone number") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = smsBody,
                    onValueChange = onSmsBodyChange,
                    label = { Text("SMS message") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            QrTemplate.PHONE -> {
                OutlinedTextField(
                    value = phoneInput,
                    onValueChange = onPhoneChange,
                    label = { Text("Phone number") },
                    placeholder = { Text("+919876543210") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

private fun barcodeHelperText(
    format: BarcodeFormat,
    input: String,
    validation: BarcodeValidator.ValidationResult?
): String {
    if (validation != null && !validation.isValid) {
        return validation.errorMessage ?: "Invalid ${format.displayName} input."
    }
    val len = input.trim().length
    return when (format) {
        BarcodeFormat.EAN_13 -> when {
            validation?.isValid == true -> "Valid EAN-13 • Check digit: ${validation.checkDigit} (${validation.normalizedContent})"
            else -> "$len / 12 digits (13th check digit auto-calculated)"
        }
        BarcodeFormat.UPC_A -> when {
            validation?.isValid == true -> "Valid UPC-A • Check digit: ${validation.checkDigit} (${validation.normalizedContent})"
            else -> "$len / 11 digits (12th check digit auto-calculated)"
        }
        BarcodeFormat.EAN_8 -> when {
            validation?.isValid == true -> "Valid EAN-8 • Check digit: ${validation.checkDigit} (${validation.normalizedContent})"
            else -> "$len / 7 digits (8th check digit auto-calculated)"
        }
        BarcodeFormat.CODE_128 -> "Variable length printable ASCII ($len chars)"
        BarcodeFormat.CODE_39 -> "Uppercase A–Z, digits 0–9, symbols - . space $ / + %"
        BarcodeFormat.ITF -> "Even number of digits only ($len digits)"
    }
}

private fun snapResolution(value: Int): Int =
    RESOLUTION_STEPS.minByOrNull { kotlin.math.abs(it - value) } ?: value.coerceIn(256, 4096)
