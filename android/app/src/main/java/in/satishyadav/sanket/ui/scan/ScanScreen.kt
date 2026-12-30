package `in`.satishyadav.sanket.ui.scan

import android.Manifest
import android.content.pm.PackageManager
import android.util.Size
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.PauseCircleOutline
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import `in`.satishyadav.sanket.data.preferences.UserPreferences
import `in`.satishyadav.sanket.ui.components.SanketTopBar
import `in`.satishyadav.sanket.util.IntentLauncher
import java.util.concurrent.Executors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val IDLE_TIMEOUT_MS = 30_000L

/**
 * Default launch screen: lightning-fast, ultra-low-battery QR & Barcode scanner.
 *
 * Strict battery & lifecycle safeguards:
 * - Unbinds CameraX (`unbindAll()`) whenever leaving this screen, backgrounding (`ON_PAUSE`/
 *   `ON_STOP`), idle-pausing after 30s, OR while [ScanResultSheet] is open.
 * - Caps `ImageAnalysis` resolution to 1280×720 with `STRATEGY_KEEP_ONLY_LATEST`.
 * - Throttles ML Kit analysis via [BarcodeAnalyzer] (~120 ms cooldown, ~8 FPS).
 * - Automatically turns off the torch/flash when pausing or leaving the screen.
 * - Closes `ImageProxy` inside `addOnCompleteListener` to prevent leaks.
 */
@Composable
fun ScanScreen(
    isActiveRoute: Boolean,
    preferences: UserPreferences,
    onCycleThemeMode: () -> Unit,
    onAboutClick: () -> Unit,
    onNavigateToGenerate: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onSaveScanResult: (ScannedCode) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var scanMode by remember { mutableStateOf(ScanMode.DEFAULT) }
    var isTorchOn by remember { mutableStateOf(false) }
    var hasFlashUnit by remember { mutableStateOf(false) }
    var isIdlePaused by remember { mutableStateOf(false) }
    var interactionTick by remember { mutableIntStateOf(0) }
    var pendingResult by remember { mutableStateOf<ScannedCode?>(null) }
    var isAppForeground by remember { mutableStateOf(true) }
    var cameraError by remember { mutableStateOf<String?>(null) }

    var cameraProvider by remember { mutableStateOf<ProcessCameraProvider?>(null) }
    var activeCamera by remember { mutableStateOf<Camera?>(null) }

    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }

    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    val handleDetectedCode by rememberUpdatedState<(ScannedCode) -> Unit> { code ->
        if (pendingResult != null) return@rememberUpdatedState
        if (preferences.vibrateOnScan) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
        if (preferences.copyToClipboardOnScan) {
            IntentLauncher.copyToClipboard(context, code.payload.displayTitle, code.rawValue)
        }
        if (preferences.saveScanHistory) {
            onSaveScanResult(code)
        }
        // Immediately pause/unbind camera & turn off torch while preview sheet is visible.
        isTorchOn = false
        pendingResult = code
    }

    val galleryPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        interactionTick++
        isIdlePaused = false
        scope.launch {
            val decoded = BarcodeAnalyzer.decodeImageUriOffline(context, uri)
            decoded.onSuccess { code ->
                handleDetectedCode(code)
            }.onFailure { error ->
                snackbarHostState.showSnackbar(
                    error.message ?: "No QR code or barcode detected in that image."
                )
            }
        }
    }

    // Track foreground lifecycle for immediate camera unbind & torch shutdown on ON_PAUSE/ON_STOP.
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START, Lifecycle.Event.ON_RESUME -> {
                    isAppForeground = true
                    hasCameraPermission = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.CAMERA
                    ) == PackageManager.PERMISSION_GRANTED
                }
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> {
                    isAppForeground = false
                    isTorchOn = false
                    activeCamera?.cameraControl?.enableTorch(false)
                    cameraProvider?.unbindAll()
                    activeCamera = null
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Request camera permission once on initial launch if not yet granted.
    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    // Obtain ProcessCameraProvider asynchronously without blocking the UI thread.
    DisposableEffect(context) {
        var isDisposed = false
        val future = ProcessCameraProvider.getInstance(context)
        val listener = Runnable {
            if (isDisposed) return@Runnable
            try {
                cameraProvider = future.get()
            } catch (_: Exception) {
                cameraError = "Unable to initialize camera."
            }
        }
        future.addListener(listener, ContextCompat.getMainExecutor(context))
        onDispose {
            isDisposed = true
            isTorchOn = false
            activeCamera?.cameraControl?.enableTorch(false)
            cameraProvider?.unbindAll()
            activeCamera = null
        }
    }

    val shouldRunCamera = hasCameraPermission &&
        isActiveRoute &&
        isAppForeground &&
        !isIdlePaused &&
        pendingResult == null

    val latestShouldRun by rememberUpdatedState(shouldRunCamera)

    val analyzer = remember {
        BarcodeAnalyzer(
            initialMode = scanMode,
            isPaused = { !latestShouldRun },
            onCodeDetected = { code ->
                ContextCompat.getMainExecutor(context).execute {
                    handleDetectedCode(code)
                }
            }
        )
    }

    LaunchedEffect(scanMode) {
        analyzer.updateScanMode(scanMode)
        interactionTick++
        if (isIdlePaused) isIdlePaused = false
    }

    DisposableEffect(Unit) {
        onDispose {
            analyzer.close()
            analysisExecutor.shutdown()
        }
    }

    // Bind or immediately unbind CameraX whenever running state changes.
    LaunchedEffect(cameraProvider, shouldRunCamera) {
        val provider = cameraProvider ?: return@LaunchedEffect
        if (!shouldRunCamera) {
            isTorchOn = false
            activeCamera?.cameraControl?.enableTorch(false)
            provider.unbindAll()
            activeCamera = null
            return@LaunchedEffect
        }

        try {
            val resolutionSelector = ResolutionSelector.Builder()
                .setResolutionStrategy(
                    ResolutionStrategy(
                        Size(1280, 720),
                        ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER
                    )
                )
                .build()

            val preview = Preview.Builder()
                .setResolutionSelector(resolutionSelector)
                .build()
                .also { it.surfaceProvider = previewView.surfaceProvider }

            val imageAnalysis = ImageAnalysis.Builder()
                .setResolutionSelector(resolutionSelector)
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()
                .also { it.setAnalyzer(analysisExecutor, analyzer) }

            val selector = if (provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)) {
                CameraSelector.DEFAULT_BACK_CAMERA
            } else {
                CameraSelector.DEFAULT_FRONT_CAMERA
            }

            provider.unbindAll()
            val camera = provider.bindToLifecycle(
                lifecycleOwner,
                selector,
                preview,
                imageAnalysis
            )
            activeCamera = camera
            hasFlashUnit = camera.cameraInfo.hasFlashUnit()
            cameraError = null
        } catch (_: Exception) {
            cameraError = "Camera preview unavailable on this device."
            activeCamera = null
            hasFlashUnit = false
        }
    }

    // Sync torch state safely with active camera.
    LaunchedEffect(activeCamera, isTorchOn) {
        val cam = activeCamera
        if (cam != null && cam.cameraInfo.hasFlashUnit()) {
            cam.cameraControl.enableTorch(isTorchOn)
        }
    }

    // 30-second idle pause timer to save battery when left open without scanning or touch.
    LaunchedEffect(shouldRunCamera, interactionTick) {
        if (shouldRunCamera) {
            delay(IDLE_TIMEOUT_MS)
            isTorchOn = false
            isIdlePaused = true
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(if (hasCameraPermission) Color.Black else MaterialTheme.colorScheme.background)
            .pointerInput(isIdlePaused) {
                detectTapGestures {
                    interactionTick++
                    if (isIdlePaused) {
                        isIdlePaused = false
                    }
                }
            }
    ) {
        if (hasCameraPermission && cameraError == null) {
            AndroidView(
                factory = { previewView },
                modifier = Modifier.fillMaxSize()
            )

            ScanViewfinderOverlay(
                scanMode = scanMode,
                modifier = Modifier.fillMaxSize()
            )

            // 30-second idle pause overlay
            if (isIdlePaused) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.76f))
                        .clickable {
                            interactionTick++
                            isIdlePaused = false
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(horizontal = 32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PauseCircleOutline,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(52.dp)
                        )
                        Text(
                            text = "Scanner paused to save battery",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = Color.White,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "Tap anywhere to resume scanning",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.8f),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            // Permission denied or camera unavailable fallback — Gallery scanning still works!
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = cameraError ?: "Camera access needed for live scanning",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Grant camera permission to scan instantly, or pick an image from your gallery offline.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(20.dp))
                if (cameraError == null) {
                    Button(
                        onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                        shape = CircleShape
                    ) {
                        Text("Allow Camera")
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }
                OutlinedButton(
                    onClick = {
                        galleryPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    shape = CircleShape
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PhotoLibrary,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Scan from Gallery")
                }
            }
        }

        // Permanent Global Top App Bar (ONLY theme toggle + circular "i" About icon on right)
        SanketTopBar(
            themeMode = preferences.themeMode,
            onCycleThemeMode = {
                interactionTick++
                onCycleThemeMode()
            },
            onAboutClick = {
                interactionTick++
                onAboutClick()
            },
            overlayOnCamera = hasCameraPermission && cameraError == null,
            modifier = Modifier.align(Alignment.TopCenter)
        )

        // Snackbar positioned above floating pill toolbar
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 96.dp, start = 16.dp, end = 16.dp)
        )

        // Bottom Floating Pill Toolbar
        ScanBottomPillToolbar(
            scanMode = scanMode,
            isTorchOn = isTorchOn,
            canToggleTorch = shouldRunCamera && hasFlashUnit,
            onToggleTorch = {
                interactionTick++
                isTorchOn = !isTorchOn
            },
            onOpenGallery = {
                interactionTick++
                galleryPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onScanModeSelected = { mode ->
                interactionTick++
                scanMode = mode
            },
            onGenerateClick = {
                interactionTick++
                isTorchOn = false
                onNavigateToGenerate()
            },
            onSettingsClick = {
                interactionTick++
                isTorchOn = false
                onNavigateToSettings()
            },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 16.dp)
        )
    }

    // Preview Bottom Sheet (CameraX is automatically unbound while pendingResult != null)
    pendingResult?.let { scanned ->
        ScanResultSheet(
            scannedCode = scanned,
            onDismiss = {
                pendingResult = null
                interactionTick++
                isIdlePaused = false
            },
            onFeedback = { message ->
                scope.launch { snackbarHostState.showSnackbar(message) }
            }
        )
    }
}

@Composable
private fun ScanBottomPillToolbar(
    scanMode: ScanMode,
    isTorchOn: Boolean,
    canToggleTorch: Boolean,
    onToggleTorch: () -> Unit,
    onOpenGallery: () -> Unit,
    onScanModeSelected: (ScanMode) -> Unit,
    onGenerateClick: () -> Unit,
    onSettingsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        tonalElevation = 6.dp,
        shadowElevation = 8.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Torch toggle
            IconButton(
                onClick = onToggleTorch,
                enabled = canToggleTorch,
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    imageVector = if (isTorchOn) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff,
                    contentDescription = if (isTorchOn) "Turn off torch" else "Turn on torch",
                    tint = if (isTorchOn) {
                        MaterialTheme.colorScheme.primary
                    } else if (canToggleTorch) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)
                    },
                    modifier = Modifier.size(20.dp)
                )
            }

            // Gallery picker
            IconButton(
                onClick = onOpenGallery,
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.PhotoLibrary,
                    contentDescription = "Scan from gallery",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(20.dp)
                )
            }

            // Compact segmented toggle: [ QR | Barcode ]
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Row(
                    modifier = Modifier.padding(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ScanMode.entries.forEach { mode ->
                        val selected = mode == scanMode
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primary else Color.Transparent
                                )
                                .clickable { onScanModeSelected(mode) }
                                .padding(horizontal = 9.dp, vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = mode.label,
                                maxLines = 1,
                                softWrap = false,
                                style = MaterialTheme.typography.labelMedium.copy(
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

            // Prominent Generate button
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onGenerateClick)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.QrCode2,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Generate",
                        maxLines = 1,
                        softWrap = false,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }

            // Settings gear icon
            IconButton(
                onClick = onSettingsClick,
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = "Settings",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
