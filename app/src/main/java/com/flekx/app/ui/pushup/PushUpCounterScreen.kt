package com.flekx.app.ui.pushup

import android.Manifest
import android.content.ContentValues
import android.content.pm.PackageManager
import android.media.AudioManager
import android.media.ToneGenerator
import android.graphics.Bitmap
import android.os.Environment
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.MediaStoreOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.flekx.app.domain.engine.CompletedPushUpSet
import com.flekx.app.domain.engine.PushUpPhase
import com.flekx.app.domain.engine.RepEvent
import com.flekx.app.ui.theme.CyanTonal
import com.flekx.app.ui.theme.LimeTonal
import com.flekx.app.ui.theme.MacroCoral
import com.flekx.app.ui.theme.NeonCyan
import com.flekx.app.ui.theme.NeonLime
import com.flekx.app.ui.theme.OledBlack
import com.flekx.app.ui.theme.OnLime
import com.flekx.app.ui.theme.OutlineSubtle
import com.flekx.app.ui.theme.Surface1
import com.flekx.app.ui.theme.Surface2
import com.flekx.app.ui.theme.Surface3
import com.flekx.app.ui.theme.Surface4
import com.flekx.app.ui.theme.TextMuted
import com.flekx.app.ui.theme.TextPrimary
import com.flekx.app.ui.theme.TextSecondary
import com.flekx.app.ui.theme.WarnAmber
import com.flekx.app.ui.theme.tabular
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.pose.PoseDetection
import com.google.mlkit.vision.pose.defaults.PoseDetectorOptions
import java.util.concurrent.Executors
import kotlin.math.roundToInt

@Composable
fun PushUpCounterScreen(
    onBack: () -> Unit,
    viewModel: PushUpCounterViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasCameraPermission = granted
    }

    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            viewModel.analyzeRecordedVideo(uri)
        }
    }

    val voiceFeedback = remember { PushUpVoiceFeedback(context) }
    val latestSoundEnabled by rememberUpdatedState(state.soundEnabled)

    DisposableEffect(Unit) {
        onDispose { voiceFeedback.release() }
    }

    LaunchedEffect(Unit) {
        viewModel.audioCues.collect { cue ->
            when (cue) {
                is PushUpAudioCue.RepCompleted -> {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    if (latestSoundEnabled) {
                        voiceFeedback.announceRep(cue.repNumber)
                    }
                }
                is PushUpAudioCue.SetBanked -> {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    if (latestSoundEnabled) {
                        voiceFeedback.announceSetBanked(cue.setNumber, cue.reps)
                    }
                }
                is PushUpAudioCue.GoalReached -> {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    if (latestSoundEnabled) {
                        voiceFeedback.announceGoalReached(cue.totalReps)
                    }
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(OledBlack),
    ) {
        // Top App Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Surface1)
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                }
                Text("AI Push-Up Counter", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = viewModel::toggleSound) {
                    Icon(
                        if (state.soundEnabled) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                        contentDescription = "Toggle audio cue",
                        tint = if (state.soundEnabled) NeonLime else TextMuted,
                    )
                }
                if (state.mode == PushUpMode.LIVE_CAMERA) {
                    IconButton(onClick = viewModel::toggleCameraFacing) {
                        Icon(Icons.Rounded.Cameraswitch, contentDescription = "Flip camera", tint = TextPrimary)
                    }
                }
            }
        }

        // Mode Switcher
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Surface1)
                .padding(start = 16.dp, end = 16.dp, bottom = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PushUpMode.entries.forEach { mode ->
                val selected = state.mode == mode
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { viewModel.setMode(mode) },
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) NeonLime else Surface3,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            if (mode == PushUpMode.LIVE_CAMERA) Icons.Rounded.Videocam else Icons.Rounded.VideoLibrary,
                            contentDescription = null,
                            tint = if (selected) OnLime else TextSecondary,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = mode.label,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (selected) OnLime else TextSecondary,
                        )
                    }
                }
            }
        }

        if (state.mode == PushUpMode.LIVE_CAMERA) {
            if (!hasCameraPermission) {
                CameraPermissionEmptyState(
                    onRequestPermission = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) },
                    onSwitchToVideo = {
                        viewModel.setMode(PushUpMode.FROM_VIDEO)
                        videoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly),
                        )
                    },
                )
            } else {
                LiveCameraPushUpContent(
                    state = state,
                    voiceFeedback = voiceFeedback,
                    onPoseDetected = { pose, w, h, front ->
                        viewModel.onPoseDetected(pose, w, h, front)
                    },
                    onCountdownStateChanged = viewModel::setCountdownState,
                    onCountdownGo = viewModel::onCountdownGo,
                    onPauseLive = viewModel::pauseLiveCounting,
                    onRecordingChanged = viewModel::onRecordingStateChanged,
                    onSnapshotCaptured = viewModel::onSnapshotCaptured,
                    onBankSet = viewModel::bankCurrentSet,
                    onReset = viewModel::resetCounter,
                    onSave = { bmp -> viewModel.saveToWorkoutLog(bmp) },
                    onAnalyzeSavedVideo = { uri -> viewModel.analyzeRecordedVideo(uri) },
                )
            }
        } else {
            FromVideoPushUpContent(
                state = state,
                onPickVideo = {
                    videoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly),
                    )
                },
                onSave = { viewModel.saveToWorkoutLog() },
            )
        }
    }
}

@Composable
private fun CameraPermissionEmptyState(
    onRequestPermission: () -> Unit,
    onSwitchToVideo: () -> Unit,
) {
    Box(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = Surface1,
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(Icons.Rounded.Videocam, contentDescription = null, tint = NeonLime, modifier = Modifier.size(44.dp))
                Text(
                    "Camera Access Needed",
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                )
                Text(
                    "Flekx runs pose detection 100% on-device using ML Kit so your push-up reps and sets are counted automatically while recording.",
                    fontSize = 13.5.sp,
                    color = TextSecondary,
                    textAlign = TextAlign.Center,
                )
                Button(
                    onClick = onRequestPermission,
                    colors = ButtonDefaults.buttonColors(containerColor = NeonLime, contentColor = OnLime),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Allow Camera", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = onSwitchToVideo,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Or Count From Saved Video", color = NeonCyan)
                }
            }
        }
    }
}

@androidx.annotation.OptIn(ExperimentalGetImage::class)
@Composable
private fun LiveCameraPushUpContent(
    state: PushUpCounterUiState,
    voiceFeedback: PushUpVoiceFeedback,
    onPoseDetected: (com.google.mlkit.vision.pose.Pose, Int, Int, Boolean) -> Unit,
    onCountdownStateChanged: (Int?, Boolean) -> Unit,
    onCountdownGo: () -> Unit,
    onPauseLive: () -> Unit,
    onRecordingChanged: (Boolean, android.net.Uri?) -> Unit,
    onSnapshotCaptured: (Bitmap) -> Unit,
    onBankSet: () -> Unit,
    onReset: () -> Unit,
    onSave: (Bitmap?) -> Unit,
    onAnalyzeSavedVideo: (android.net.Uri) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val latestSoundEnabled by rememberUpdatedState(state.soundEnabled)
    val latestOnPoseDetected by rememberUpdatedState(onPoseDetected)
    var countdownJob by remember { mutableStateOf<Job?>(null) }
    var showRepFlash by remember { mutableStateOf(false) }
    var cameraStatusError by remember { mutableStateOf<String?>(null) }
    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    LaunchedEffect(state.lastRepFlashTimestampMs) {
        if (state.lastRepFlashTimestampMs > 0L) {
            showRepFlash = true
            delay(120L)
            // Auto-capture a clean proof frame on first rep (and update on goal hit)
            if (state.capturedPreviewBitmap == null || state.counter.totalReps == state.goalTotalReps) {
                runCatching { previewView.bitmap?.let(onSnapshotCaptured) }
            }
            delay(140L)
            showRepFlash = false
        }
    }

    val repScale by animateFloatAsState(
        targetValue = if (showRepFlash) 1.24f else 1f,
        animationSpec = tween(durationMillis = 160),
        label = "rep_pop_scale",
    )

    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
    val poseDetector = remember {
        PoseDetection.getClient(
            PoseDetectorOptions.Builder()
                .setDetectorMode(PoseDetectorOptions.STREAM_MODE)
                .build(),
        )
    }
    var videoCapture by remember { mutableStateOf<VideoCapture<Recorder>?>(null) }
    var activeRecording by remember { mutableStateOf<Recording?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            countdownJob?.cancel()
            onCountdownStateChanged(null, false)
            runCatching { activeRecording?.stop() }
            runCatching { poseDetector.close() }
            analysisExecutor.shutdown()
        }
    }

    LaunchedEffect(state.isFrontCamera) {
        val providerFuture = ProcessCameraProvider.getInstance(context)
        providerFuture.addListener(
            {
                runCatching {
                    val provider = providerFuture.get()
                    provider.unbindAll()

                    val preview = Preview.Builder().build().also {
                        it.surfaceProvider = previewView.surfaceProvider
                    }

                    val imageAnalysis = ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build()

                    imageAnalysis.setAnalyzer(analysisExecutor) { imageProxy ->
                        val mediaImage = imageProxy.image
                        if (mediaImage == null) {
                            imageProxy.close()
                            return@setAnalyzer
                        }
                        val rotation = imageProxy.imageInfo.rotationDegrees
                        val rotatedW = if (rotation == 90 || rotation == 270) imageProxy.height else imageProxy.width
                        val rotatedH = if (rotation == 90 || rotation == 270) imageProxy.width else imageProxy.height
                        val inputImage = InputImage.fromMediaImage(mediaImage, rotation)

                        poseDetector.process(inputImage)
                            .addOnSuccessListener { pose ->
                                latestOnPoseDetected(pose, rotatedW, rotatedH, state.isFrontCamera)
                            }
                            .addOnCompleteListener {
                                imageProxy.close()
                            }
                    }

                    val recorder = Recorder.Builder()
                        .setQualitySelector(QualitySelector.from(Quality.HD))
                        .build()
                    val vc = VideoCapture.withOutput(recorder)

                    val selector = if (state.isFrontCamera) {
                        CameraSelector.DEFAULT_FRONT_CAMERA
                    } else {
                        CameraSelector.DEFAULT_BACK_CAMERA
                    }

                    val threeStreamResult = runCatching {
                        provider.bindToLifecycle(lifecycleOwner, selector, preview, imageAnalysis, vc)
                    }
                    if (threeStreamResult.isSuccess) {
                        videoCapture = vc
                        cameraStatusError = null
                    } else {
                        videoCapture = null
                        val twoStreamResult = runCatching {
                            provider.unbindAll()
                            provider.bindToLifecycle(lifecycleOwner, selector, preview, imageAnalysis)
                        }
                        cameraStatusError = if (twoStreamResult.isSuccess) {
                            "Live counting active (video recording unavailable on this lens)"
                        } else {
                            "Camera failed to start: ${twoStreamResult.exceptionOrNull()?.message ?: "unknown error"}"
                        }
                    }
                }.onFailure { err ->
                    cameraStatusError = "Camera failed to start: ${err.message ?: "unknown error"}"
                }
            },
            ContextCompat.getMainExecutor(context),
        )
    }

    val startActualRecording: () -> Unit = {
        val vc = videoCapture
        if (vc != null) {
            val fileName = "flekx_pushups_${System.currentTimeMillis()}"
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/Flekx")
            }
            val outputOpts = MediaStoreOutputOptions.Builder(
                context.contentResolver,
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
            ).setContentValues(values).build()

            activeRecording = vc.output
                .prepareRecording(context, outputOpts)
                .start(ContextCompat.getMainExecutor(context)) { event ->
                    when (event) {
                        is VideoRecordEvent.Start -> onRecordingChanged(true, null)
                        is VideoRecordEvent.Finalize -> {
                            activeRecording = null
                            val uri = if (!event.hasError()) event.outputResults.outputUri else null
                            onRecordingChanged(false, uri)
                        }
                    }
                }
        }
    }

    val startCountdownAndArm: (Boolean) -> Unit = { alsoStartRecording ->
        val pendingCountdown = countdownJob
        if (pendingCountdown != null && pendingCountdown.isActive) {
            pendingCountdown.cancel()
            countdownJob = null
            onCountdownStateChanged(null, false)
        } else {
            countdownJob = scope.launch {
                val steps = listOf(3 to "Three", 2 to "Two", 1 to "One")
                for ((num, word) in steps) {
                    onCountdownStateChanged(num, true)
                    if (latestSoundEnabled) voiceFeedback.speakCountdown(word, isGo = false)
                    delay(1_000L)
                }
                onCountdownGo()
                if (latestSoundEnabled) voiceFeedback.speakCountdown("Go!", isGo = true)
                if (alsoStartRecording) startActualRecording()
                delay(550L)
                onCountdownStateChanged(null, false)
                countdownJob = null
            }
        }
    }

    val toggleRecording: () -> Unit = {
        val currentRec = activeRecording
        val pendingCountdown = countdownJob
        when {
            currentRec != null -> {
                currentRec.stop()
                activeRecording = null
            }
            pendingCountdown != null && pendingCountdown.isActive -> {
                pendingCountdown.cancel()
                countdownJob = null
                onCountdownStateChanged(null, false)
            }
            state.isLiveArmed -> {
                startActualRecording()
            }
            else -> {
                startCountdownAndArm(true)
            }
        }
    }

    val counter = state.counter
    val angleColor = when {
        counter.phase == PushUpPhase.BOTTOM -> NeonLime
        counter.isShallowAttempt -> WarnAmber
        else -> NeonCyan
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(
                if (showRepFlash) Modifier.border(5.dp, NeonLime) else Modifier,
            ),
    ) {
        // Camera Preview
        AndroidView(
            factory = { previewView },
            modifier = Modifier.fillMaxSize(),
        )

        // Live Neon Skeleton Overlay
        Canvas(modifier = Modifier.fillMaxSize()) {
            state.overlay.bones.forEach { (a, b) ->
                drawLine(
                    color = angleColor.copy(alpha = 0.85f),
                    start = Offset(a.x * size.width, a.y * size.height),
                    end = Offset(b.x * size.width, b.y * size.height),
                    strokeWidth = 4.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
            state.overlay.points.forEach { pt ->
                drawCircle(
                    color = if (counter.phase == PushUpPhase.BOTTOM) NeonLime else TextPrimary,
                    radius = 6.dp.toPx(),
                    center = Offset(pt.x * size.width, pt.y * size.height),
                )
            }
        }

        // Top HUD Strip
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = OledBlack.copy(alpha = 0.72f),
                ) {
                    Text(
                        text = "SET ${counter.currentSetNumber}/${state.goalSetsCount} · ${counter.totalReps}/${state.goalTotalReps}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = NeonLime,
                        style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold).tabular(),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (state.isRecordingVideo) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MacroCoral.copy(alpha = 0.9f),
                        ) {
                            val m = state.recordingElapsedSec / 60
                            val s = state.recordingElapsedSec % 60
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(TextPrimary))
                                Text(
                                    text = "REC %d:%02d".format(m, s),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary,
                                    style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold).tabular(),
                                )
                            }
                        }
                    }
                    val displayDeg = if (state.isLiveArmed) {
                        counter.smoothedElbowDeg
                    } else {
                        state.standbyElbowDeg ?: counter.smoothedElbowDeg
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = OledBlack.copy(alpha = 0.68f),
                    ) {
                        Text(
                            text = "${displayDeg.roundToInt()}° elbow",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = angleColor,
                            style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold).tabular(),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                }
            }

            // 3-Set / 100-Rep Goal Progress Strip
            val goalPct = (counter.totalReps.toFloat() / state.goalTotalReps.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
            val remaining = (state.goalTotalReps - counter.totalReps).coerceAtLeast(0)
            val setsLeft = (state.goalSetsCount - counter.completedSets.size).coerceAtLeast(1)
            val paceNote = if (remaining == 0) {
                "100/100 Goal Hit!"
            } else {
                val perSet = kotlin.math.ceil(remaining.toDouble() / setsLeft.toDouble()).toInt()
                "$remaining left · ~$perSet/set for $setsLeft set${if (setsLeft > 1) "s" else ""}"
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = OledBlack.copy(alpha = 0.68f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Goal: ${state.goalSetsCount} sets / ${state.goalTotalReps}",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = TextSecondary,
                        )
                        Text(
                            text = paceNote,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (remaining == 0) NeonLime else NeonCyan,
                            style = TextStyle(fontSize = 11.5.sp, fontWeight = FontWeight.Bold).tabular(),
                        )
                    }
                    LinearProgressIndicator(
                        progress = { goalPct },
                        modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(99.dp)),
                        color = NeonLime,
                        trackColor = Surface4,
                    )
                }
            }

            // Giant Rep Counter
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "${counter.currentSetReps}",
                    fontSize = 72.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (showRepFlash) NeonLime else TextPrimary,
                    style = TextStyle(fontSize = 72.sp, fontWeight = FontWeight.ExtraBold).tabular(),
                    modifier = Modifier.scale(repScale),
                )
                if (counter.completedSets.isNotEmpty()) {
                    Text(
                        text = "Total: ${counter.totalReps} reps",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = NeonLime,
                        style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Bold).tabular(),
                        modifier = Modifier.padding(bottom = 4.dp),
                    )
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = OledBlack.copy(alpha = 0.72f),
                ) {
                    Text(
                        text = when {
                            !state.isLiveArmed && state.countdownValue == null -> "Position phone, then tap Ready"
                            counter.phase == PushUpPhase.RESTING -> "Rest ${counter.restSecondsElapsed}s · ${counter.formCue}"
                            else -> counter.formCue
                        },
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (!state.isLiveArmed && state.countdownValue == null) NeonLime else angleColor,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
                cameraStatusError?.let { errText ->
                    Spacer(Modifier.height(4.dp))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = OledBlack.copy(alpha = 0.78f),
                    ) {
                        Text(
                            text = errText,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = WarnAmber,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
            }
        }

        // Bottom Controls & Banked Sets Panel
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .background(OledBlack.copy(alpha = 0.78f))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (counter.completedSets.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    counter.completedSets.forEach { set ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = LimeTonal,
                        ) {
                            Text(
                                text = "Set ${set.setNumber}: ${set.reps} reps",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = NeonLime,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            )
                        }
                    }
                }
            }

            if (state.saveMessage != null || state.capturedPreviewBitmap != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    state.capturedPreviewBitmap?.let { bmp ->
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Push-up proof snapshot",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .border(1.dp, NeonLime.copy(alpha = 0.6f), RoundedCornerShape(8.dp)),
                        )
                    }
                    if (state.saveMessage != null) {
                        Text(state.saveMessage, fontSize = 12.sp, color = NeonCyan, modifier = Modifier.weight(1f))
                    }
                    if (state.lastSavedVideoUri != null && state.saveMessage?.contains("Movies/Flekx") == true) {
                        Text(
                            text = "Re-analyze",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = NeonLime,
                            modifier = Modifier.clickable { onAnalyzeSavedVideo(state.lastSavedVideoUri) }.padding(start = 4.dp),
                        )
                    }
                }
            }

            // Explicit Ready / Pause control for Live Mode
            if (!state.isLiveArmed && state.countdownValue == null) {
                Button(
                    onClick = { startCountdownAndArm(false) },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NeonLime,
                        contentColor = OnLime,
                    ),
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Ready · Start Counting", fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
                }
            } else if (state.isLiveArmed) {
                FilledTonalButton(
                    onClick = onPauseLive,
                    modifier = Modifier.fillMaxWidth().height(40.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = Surface3,
                        contentColor = WarnAmber,
                    ),
                ) {
                    Icon(Icons.Rounded.Pause, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Pause Counting", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }

            // Elbow angle gauge bar (180° top -> 90° bottom)
            val depthPct = ((175f - counter.smoothedElbowDeg) / 85f).coerceIn(0f, 1f)
            Box(
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(99.dp)).background(Surface4),
            ) {
                Box(
                    modifier = Modifier.fillMaxWidth(depthPct).height(6.dp).clip(RoundedCornerShape(99.dp)).background(angleColor),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilledTonalButton(
                    onClick = toggleRecording,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = if (state.isRecordingVideo || state.countdownValue != null) MacroCoral else Surface3,
                        contentColor = TextPrimary,
                    ),
                ) {
                    Icon(
                        if (state.isRecordingVideo || state.countdownValue != null) Icons.Rounded.Stop else Icons.Rounded.FiberManualRecord,
                        contentDescription = null,
                        tint = if (state.isRecordingVideo || state.countdownValue != null) TextPrimary else MacroCoral,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        when {
                            state.isRecordingVideo -> "Stop"
                            state.countdownValue != null -> "Cancel"
                            else -> "Rec"
                        },
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }

                FilledTonalButton(
                    onClick = onBankSet,
                    enabled = counter.currentSetReps > 0,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = Surface3,
                        contentColor = NeonCyan,
                    ),
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("End Set", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }

                IconButton(onClick = { runCatching { previewView.bitmap?.let(onSnapshotCaptured) } }) {
                    Icon(Icons.Rounded.CameraAlt, contentDescription = "Snap proof photo", tint = NeonCyan)
                }

                IconButton(onClick = onReset) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Reset", tint = TextSecondary)
                }

                Button(
                    onClick = { onSave(runCatching { previewView.bitmap }.getOrNull()) },
                    enabled = counter.totalReps > 0 && !state.isSaving,
                    colors = ButtonDefaults.buttonColors(containerColor = NeonLime, contentColor = OnLime),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Save", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Bold 3-2-1-GO Voice-Over Countdown Overlay
        val cd = state.countdownValue
        if (cd != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(OledBlack.copy(alpha = 0.45f)),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = if (cd == 0) "GO!" else "$cd",
                        fontSize = 112.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = NeonLime,
                        style = TextStyle(fontSize = 112.sp, fontWeight = FontWeight.ExtraBold).tabular(),
                    )
                    Text(
                        text = if (cd == 0) "Recording started" else "Get into plank position",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TextPrimary,
                    )
                }
            }
        }
    }
}

@Composable
private fun FromVideoPushUpContent(
    state: PushUpCounterUiState,
    onPickVideo: () -> Unit,
    onSave: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = Surface1,
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        "Count Reps From Recorded Video",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                    )
                    Text(
                        "Pick any push-up video from your gallery (or one recorded in Live Camera). Flekx scans it on-device at 5 FPS and automatically groups reps into sets using rest pauses.",
                        fontSize = 13.sp,
                        color = TextSecondary,
                    )
                    Button(
                        onClick = onPickVideo,
                        enabled = !state.isAnalyzingVideo,
                        colors = ButtonDefaults.buttonColors(containerColor = NeonLime, contentColor = OnLime),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.VideoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (state.isAnalyzingVideo) "Analyzing…" else "Choose Push-Up Video",
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }

        if (state.isAnalyzingVideo || state.videoStatusText.isNotEmpty()) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = Surface2,
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (state.isAnalyzingVideo) {
                            LinearProgressIndicator(
                                progress = { state.videoProgress },
                                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(99.dp)),
                                color = NeonLime,
                                trackColor = Surface4,
                            )
                        }
                        Text(state.videoStatusText, fontSize = 13.sp, color = TextPrimary)
                    }
                }
            }
        }

        if (state.analyzedVideoSets.isNotEmpty()) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = CyanTonal,
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp).fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text("Total Detected", fontSize = 12.sp, color = NeonCyan, fontWeight = FontWeight.SemiBold)
                            Text(
                                "${state.analyzedVideoTotalReps} reps · ${state.analyzedVideoSets.size} sets",
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary,
                                style = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold).tabular(),
                            )
                        }
                        Button(
                            onClick = onSave,
                            enabled = !state.isSaving,
                            colors = ButtonDefaults.buttonColors(containerColor = NeonLime, contentColor = OnLime),
                        ) {
                            Text("Save Log", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            items(state.analyzedVideoSets, key = { it.setNumber }) { set ->
                AnalyzedSetRow(set = set)
            }
        }

        if (state.saveMessage != null) {
            item {
                Text(state.saveMessage, fontSize = 13.sp, color = NeonLime, fontWeight = FontWeight.SemiBold)
            }
        }

        state.capturedPreviewBitmap?.let { bmp ->
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = Surface1,
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = if (state.savedSnapshotUri != null) {
                                "Saved Proof Photo (Pictures/Flekx)"
                            } else {
                                "Snapshot Preview (saved when you tap Save Log)"
                            },
                            fontSize = 12.sp,
                            color = TextSecondary,
                        )
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Video snapshot preview",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(200.dp)
                                .clip(RoundedCornerShape(12.dp)),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AnalyzedSetRow(set: CompletedPushUpSet) {
    val startS = (set.startedAtMs / 1000L).toInt()
    val endS = (set.endedAtMs / 1000L).toInt()
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = Surface1,
    ) {
        Row(
            modifier = Modifier.padding(16.dp).fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text("Set ${set.setNumber}", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                Text(
                    "%d:%02d – %d:%02d · avg depth %d°".format(startS / 60, startS % 60, endS / 60, endS % 60, set.avgMinElbowDeg),
                    fontSize = 12.sp,
                    color = TextSecondary,
                    style = TextStyle(fontSize = 12.sp).tabular(),
                )
            }
            Text(
                "${set.reps} reps",
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                color = NeonLime,
                style = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.ExtraBold).tabular(),
            )
        }
    }
}
