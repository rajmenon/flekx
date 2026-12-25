package com.flekx.app.data.camera

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import com.flekx.app.domain.engine.CompletedPushUpSet
import com.flekx.app.domain.engine.Landmark2D
import com.flekx.app.domain.engine.PoseFrameSnapshot
import com.flekx.app.domain.engine.PushUpCounterEngine
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.pose.Pose
import com.google.mlkit.vision.pose.PoseDetection
import com.google.mlkit.vision.pose.PoseLandmark
import com.google.mlkit.vision.pose.defaults.PoseDetectorOptions
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

data class VideoAnalysisProgress(
    val fraction: Float,
    val currentTimeMs: Long,
    val durationMs: Long,
    val repsFoundSoFar: Int,
    val setsFoundSoFar: Int,
)

data class VideoAnalysisResult(
    val sets: List<CompletedPushUpSet>,
    val totalReps: Int,
    val durationSec: Int,
    val keyFrameBitmap: Bitmap? = null,
)

@Singleton
class PushUpVideoAnalyzer @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    suspend fun analyzeVideo(
        uri: Uri,
        sampleStepMs: Long = 125L, // 8 FPS
        onProgress: (VideoAnalysisProgress) -> Unit = {},
    ): Result<VideoAnalysisResult> = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        val detector = PoseDetection.getClient(
            PoseDetectorOptions.Builder()
                .setDetectorMode(PoseDetectorOptions.SINGLE_IMAGE_MODE)
                .build(),
        )
        runCatching {
            retriever.setDataSource(context, uri)
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()
                ?.coerceAtLeast(0L)
                ?: error("Could not read video duration.")
            if (durationMs < 500L) error("Video is too short to analyze.")

            val origW = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 640
            val origH = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 480
            val targetMaxDim = 480
            val scale = if (maxOf(origW, origH) > targetMaxDim) {
                targetMaxDim.toFloat() / maxOf(origW, origH).toFloat()
            } else {
                1f
            }
            val dstW = (origW * scale).toInt().coerceAtLeast(160)
            val dstH = (origH * scale).toInt().coerceAtLeast(160)

            val engine = PushUpCounterEngine(autoSetRestMs = 8_000L, emaAlpha = 0.68f)
            var capturedKeyFrame: Bitmap? = null
            val midPointMs = durationMs / 2L

            var tMs = 0L
            while (tMs <= durationMs) {
                val bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                    retriever.getScaledFrameAtTime(
                        tMs * 1000L,
                        MediaMetadataRetriever.OPTION_CLOSEST,
                        dstW,
                        dstH,
                    )
                } else {
                    retriever.getFrameAtTime(tMs * 1000L, MediaMetadataRetriever.OPTION_CLOSEST)
                }

                if (bitmap != null) {
                    try {
                        val image = InputImage.fromBitmap(bitmap, 0)
                        val pose = detector.process(image).await()
                        val evt = engine.processFrame(pose.toSnapshot(tMs))
                        if (capturedKeyFrame == null && (evt != null || tMs >= midPointMs)) {
                            capturedKeyFrame = bitmap.copy(Bitmap.Config.ARGB_8888, false)
                        }
                    } finally {
                        bitmap.recycle()
                    }
                } else {
                    engine.tick(tMs)
                }

                val st = engine.currentState()
                onProgress(
                    VideoAnalysisProgress(
                        fraction = (tMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f),
                        currentTimeMs = tMs,
                        durationMs = durationMs,
                        repsFoundSoFar = st.totalReps,
                        setsFoundSoFar = st.completedSets.size + if (st.currentSetReps > 0) 1 else 0,
                    ),
                )
                tMs += sampleStepMs
            }

            engine.bankCurrentSet(durationMs)
            val finalState = engine.currentState()
            VideoAnalysisResult(
                sets = finalState.completedSets,
                totalReps = finalState.totalReps,
                durationSec = (durationMs / 1000L).toInt(),
                keyFrameBitmap = capturedKeyFrame,
            )
        }.also {
            runCatching { retriever.release() }
            runCatching { detector.close() }
        }
    }
}

fun Pose.toSnapshot(timestampMs: Long): PoseFrameSnapshot {
    fun lm(type: Int): Landmark2D? = getPoseLandmark(type)?.let {
        Landmark2D(it.position.x, it.position.y, it.inFrameLikelihood)
    }
    return PoseFrameSnapshot(
        timestampMs = timestampMs,
        leftShoulder = lm(PoseLandmark.LEFT_SHOULDER),
        rightShoulder = lm(PoseLandmark.RIGHT_SHOULDER),
        leftElbow = lm(PoseLandmark.LEFT_ELBOW),
        rightElbow = lm(PoseLandmark.RIGHT_ELBOW),
        leftWrist = lm(PoseLandmark.LEFT_WRIST),
        rightWrist = lm(PoseLandmark.RIGHT_WRIST),
        leftHip = lm(PoseLandmark.LEFT_HIP),
        rightHip = lm(PoseLandmark.RIGHT_HIP),
        nose = lm(PoseLandmark.NOSE),
    )
}
