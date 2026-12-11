package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.MainActivity
import com.example.core.update.AppUpdateInfo
import com.example.core.update.AppUpdateManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Composable
fun AppUpdatePrompt(activity: MainActivity) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var availableUpdate by remember { mutableStateOf<AppUpdateInfo?>(null) }
    var isDownloading by remember { mutableStateOf(false) }
    var downloadProgress by remember { mutableIntStateOf(0) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(activity) {
        availableUpdate = runCatching {
            AppUpdateManager.checkForUpdate(context)
        }.getOrNull()
    }

    val update = availableUpdate ?: return

    AlertDialog(
        onDismissRequest = { if (!isDownloading) availableUpdate = null },
        title = { Text("يتوفر تحديث جديد للتطبيق") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("الإصدار الجديد: ${update.versionName}")
                if (update.releaseNotes.isNotBlank()) {
                    Text(update.releaseNotes, style = MaterialTheme.typography.bodyMedium)
                } else {
                    Text("يتضمن هذا الإصدار تحسينات وإصلاحات جديدة.")
                }
                if (isDownloading) {
                    CircularProgressIndicator()
                    Text("جارٍ تنزيل التحديث: $downloadProgress٪")
                }
                errorMessage?.let {
                    Spacer(Modifier.height(2.dp))
                    Text(it, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isDownloading,
                onClick = {
                    errorMessage = null
                    isDownloading = true
                    downloadProgress = 0
                    scope.launch {
                        try {
                            val apk = AppUpdateManager.downloadUpdate(context, update) { percent ->
                                scope.launch(Dispatchers.Main) { downloadProgress = percent }
                            }
                            activity.installDownloadedUpdate(apk)
                            availableUpdate = null
                        } catch (error: Exception) {
                            errorMessage = error.message ?: "تعذر تنزيل التحديث"
                        } finally {
                            isDownloading = false
                        }
                    }
                }
            ) {
                Text(if (isDownloading) "جارٍ التنزيل..." else "تنزيل وتثبيت")
            }
        },
        dismissButton = {
            TextButton(
                enabled = !isDownloading,
                onClick = { availableUpdate = null }
            ) {
                Text("لاحقاً")
            }
        }
    )
}
