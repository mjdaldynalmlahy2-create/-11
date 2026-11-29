package com.example.ui.components

import android.net.Uri
import android.util.Size
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material3.Button
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import coil.compose.rememberAsyncImagePainter
import com.example.core.audio.LocalSoundManager
import com.example.core.audio.ModalSoundEffect
import com.example.core.audio.SoundEvent
import com.example.core.database.AttachmentEntity
import java.io.File

@Composable
fun CameraCaptureDialog(
    onCaptured: (Uri) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val sound = LocalSoundManager.current
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    ModalSoundEffect()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            val previewView = remember { PreviewView(context) }

            DisposableEffect(lifecycleOwner) {
                val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
                val listener = Runnable {
                    val cameraProvider = cameraProviderFuture.get()
                    val preview = Preview.Builder().build().also {
                        it.surfaceProvider = previewView.surfaceProvider
                    }
                    val capture = ImageCapture.Builder()
                        .setTargetResolution(Size(1600, 1200))
                        .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                        .build()
                    imageCapture = capture
                    runCatching {
                        cameraProvider.unbindAll()
                        cameraProvider.bindToLifecycle(
                            lifecycleOwner,
                            CameraSelector.DEFAULT_BACK_CAMERA,
                            preview,
                            capture
                        )
                    }
                }
                cameraProviderFuture.addListener(listener, ContextCompat.getMainExecutor(context))
                onDispose {
                    runCatching { cameraProviderFuture.get().unbindAll() }
                }
            }

            AndroidView(
                factory = { previewView },
                modifier = Modifier.fillMaxSize()
            )

            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(16.dp)
            ) {
                Icon(Icons.Default.Close, contentDescription = "إغلاق الكاميرا", tint = Color.White)
            }

            FloatingActionButton(
                onClick = {
                    val cap = imageCapture ?: return@FloatingActionButton
                    val outFile = File(context.cacheDir, "cam_${System.currentTimeMillis()}.jpg")
                    val outputOptions = ImageCapture.OutputFileOptions.Builder(outFile).build()
                    cap.takePicture(
                        outputOptions,
                        ContextCompat.getMainExecutor(context),
                        object : ImageCapture.OnImageSavedCallback {
                            override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                                sound?.play(SoundEvent.CAMERA_SHUTTER)
                                onCaptured(Uri.fromFile(outFile))
                            }

                            override fun onError(exception: ImageCaptureException) {
                                onDismiss()
                            }
                        }
                    )
                },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 32.dp)
                    .testTag("camerax_capture_button")
            ) {
                Icon(Icons.Default.CameraAlt, contentDescription = "التقاط صورة")
            }
        }
    }
}

@Composable
fun ImageZoomAndCropDialog(
    attachment: AttachmentEntity,
    canEdit: Boolean,
    onCropApplied: (Float, Float, Float, Float) -> Unit,
    onDismiss: () -> Unit
) {
    var cropMode by remember { mutableStateOf(false) }
    var scale by remember { mutableFloatStateOf(1f) }
    var leftFrac by remember { mutableFloatStateOf(0.08f) }
    var topFrac by remember { mutableFloatStateOf(0.08f) }
    var rightFrac by remember { mutableFloatStateOf(0.92f) }
    var bottomFrac by remember { mutableFloatStateOf(0.92f) }
    ModalSoundEffect()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Color.Black
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "إغلاق", tint = Color.White)
                    }
                    if (canEdit) {
                        Row {
                            TextButton(onClick = { cropMode = !cropMode }) {
                                Icon(Icons.Default.Crop, contentDescription = null, tint = Color.White)
                                Spacer(Modifier.width(4.dp))
                                Text(if (cropMode) "إلغاء القص" else "قص الصورة", color = Color.White)
                            }
                            if (cropMode) {
                                Button(onClick = {
                                    onCropApplied(leftFrac, topFrac, rightFrac, bottomFrac)
                                    cropMode = false
                                }) {
                                    Icon(Icons.Default.Check, contentDescription = null)
                                    Spacer(Modifier.width(4.dp))
                                    Text("تطبيق")
                                }
                            }
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .pointerInput(cropMode) {
                            if (!cropMode) {
                                detectTransformGestures { _, _, zoom, _ ->
                                    scale = (scale * zoom).coerceIn(1f, 4f)
                                }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = rememberAsyncImagePainter(File(attachment.localPath)),
                        contentDescription = "صورة الفاتورة",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer(scaleX = scale, scaleY = scale)
                    )
                    if (cropMode) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val l = leftFrac * size.width
                            val t = topFrac * size.height
                            val r = rightFrac * size.width
                            val b = bottomFrac * size.height
                            drawRect(
                                color = Color.Yellow,
                                topLeft = Offset(l, t),
                                size = androidx.compose.ui.geometry.Size(r - l, b - t),
                                style = Stroke(width = 4f)
                            )
                        }
                    }
                }

                if (cropMode) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("ضبط إطار القص:", style = MaterialTheme.typography.titleMedium)
                            Text("أفقي (اليسار ← اليمين)")
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Slider(value = leftFrac, onValueChange = { leftFrac = it.coerceAtMost(rightFrac - 0.15f) }, valueRange = 0f..0.8f, modifier = Modifier.weight(1f))
                                Slider(value = rightFrac, onValueChange = { rightFrac = it.coerceAtLeast(leftFrac + 0.15f) }, valueRange = 0.2f..1f, modifier = Modifier.weight(1f))
                            }
                            Text("عمودي (الأعلى ← الأسفل)")
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Slider(value = topFrac, onValueChange = { topFrac = it.coerceAtMost(bottomFrac - 0.15f) }, valueRange = 0f..0.8f, modifier = Modifier.weight(1f))
                                Slider(value = bottomFrac, onValueChange = { bottomFrac = it.coerceAtLeast(topFrac + 0.15f) }, valueRange = 0.2f..1f, modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}
