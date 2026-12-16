package com.example.ui.screens

import android.app.Activity
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import com.example.BuildConfig
import com.example.R
import com.example.core.security.LockoutState
import com.example.core.security.findFragmentActivity
import com.example.ui.components.IslamicGeometricWatermark
import com.example.ui.components.LuxuryDialogContainer
import com.example.ui.components.pressScale
import com.example.ui.components.shakeOnError
import com.example.ui.components.staggeredReveal
import com.example.ui.theme.AppThemes
import com.example.ui.theme.LocalReduceMotion
import com.example.ui.viewmodel.AuthSessionState
import com.example.ui.icons.AppIcons

@Composable
fun SplashScreen() {
    val reduceMotion = LocalReduceMotion.current
    val outerAngle: Float
    val innerAngle: Float
    if (reduceMotion) {
        outerAngle = 0f
        innerAngle = 0f
    } else {
        val infinite = rememberInfiniteTransition(label = "splash")
        val animOuter by infinite.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Restart),
            label = "outer"
        )
        val animInner by infinite.animateFloat(
            initialValue = 360f,
            targetValue = 0f,
            animationSpec = infiniteRepeatable(tween(1900, easing = LinearEasing), RepeatMode.Restart),
            label = "inner"
        )
        outerAngle = animOuter
        innerAngle = animInner
    }

    val splashGradient = Brush.linearGradient(
        colors = listOf(
            Color(0xFF1D4ED8),
            Color(0xFF2563EB),
            Color(0xFF3B82F6),
            Color(0xFF60A5FA)
        )
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(splashGradient)
            .statusBarsPadding()
            .padding(24.dp)
            .testTag("splash_screen"),
        contentAlignment = Alignment.Center
    ) {
        IslamicGeometricWatermark(
            modifier = Modifier.fillMaxSize(),
            tint = Color.White,
            alpha = 0.06f
        )
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp),
            modifier = Modifier.widthIn(max = 460.dp)
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(128.dp)) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    rotate(outerAngle) {
                        drawArc(
                            color = Color.White.copy(alpha = 0.85f),
                            startAngle = 0f,
                            sweepAngle = 250f,
                            useCenter = false,
                            style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                    rotate(innerAngle) {
                        val inset = 16.dp.toPx()
                        drawArc(
                            color = Color(0xFFDBEAFE),
                            startAngle = 40f,
                            sweepAngle = 220f,
                            useCenter = false,
                            topLeft = androidx.compose.ui.geometry.Offset(inset, inset),
                            size = androidx.compose.ui.geometry.Size(size.width - inset * 2, size.height - inset * 2),
                            style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.2f),
                    modifier = Modifier.size(72.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("💰", fontSize = 36.sp)
                    }
                }
            }

            Text(
                text = stringResource(R.string.app_full_title),
                color = Color.White,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center
            )
            Text(
                text = stringResource(R.string.author_name_spaced),
                color = Color(0xFFDBEAFE),
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.splash_loading),
                color = Color.White.copy(alpha = 0.9f),
                style = MaterialTheme.typography.bodyMedium
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = stringResource(R.string.splash_rights),
                color = Color.White.copy(alpha = 0.85f),
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center
            )
            Text(
                text = stringResource(R.string.splash_version, BuildConfig.VERSION_NAME),
                color = Color(0xFFDBEAFE),
                style = MaterialTheme.typography.labelSmall
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AuthAndJoinScreen(
    authState: AuthSessionState,
    lockoutState: LockoutState,
    activeFamilyId: String,
    onGoogleSignIn: (Activity) -> Unit,
    onCreateFamily: (familyName: String, displayName: String, managerPassword: String) -> Unit,
    onViewerLogin: (visitorName: String, viewerPassword: String) -> Unit,
    onContinueOffline: (ownerName: String, managerPassword: String) -> Unit,
    onSecretSingleUserLogin: (visitorName: String, password: String) -> Unit = { _, _ -> },
    onJoinByInvite: (code: String, visitorName: String) -> Unit = { _, _ -> },
    onSignOut: (android.content.Context) -> Unit = {}
) {
    val context = LocalContext.current
    val activity = context as? Activity
    var visitorName by remember { mutableStateOf("") }
    var viewerPassword by remember { mutableStateOf("") }
    var viewerPasswordVisible by remember { mutableStateOf(false) }
    var newFamilyName by remember { mutableStateOf("عائلتي") }
    var ownerDisplayName by remember(authState.firebaseUid, authState.displayName) { mutableStateOf(authState.displayName ?: "") }
    var managerPassword by remember { mutableStateOf("") }
    var managerPasswordVisible by remember { mutableStateOf(false) }
    var offlineName by remember(authState.firebaseUid, authState.displayName) { mutableStateOf(authState.displayName ?: "") }
    var offlinePassword by remember { mutableStateOf("") }
    var offlinePasswordVisible by remember { mutableStateOf(false) }
    var secretTapCount by remember { mutableIntStateOf(0) }
    var lastSecretTapMs by remember { mutableLongStateOf(0L) }
    var showSecretDialog by remember { mutableStateOf(false) }
    var showJoinInviteDialog by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        IslamicGeometricWatermark(
            modifier = Modifier.fillMaxSize(),
            tint = MaterialTheme.colorScheme.primary,
            alpha = 0.045f
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(80.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text("💰", fontSize = 40.sp)
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.Center,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier.heightIn(min = 48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "💰 نظام إدارة مصاريف ",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Center
                    )
                }
                Box(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            val now = System.currentTimeMillis()
                            secretTapCount = if (now - lastSecretTapMs <= 2500L) secretTapCount + 1 else 1
                            lastSecretTapMs = now
                            if (secretTapCount >= 7) {
                                secretTapCount = 0
                                showSecretDialog = true
                            }
                        }
                        .testTag("secret_family_word_trigger"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "العائلة",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Center
                    )
                }
            }
            Text(
                text = "نظام متكامل لإدارة مصاريف العائلة والميزانيات السائلة والمزامنة السحابية الآمنة",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            if (lockoutState.isLocked()) {
                Surface(
                    color = AppThemes.DangerRed.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("lockout_banner")
                ) {
                    Text(
                        text = "🔒 تم قفل الدخول مؤقتاً لمدة ${lockoutState.remainingMinutes()} دقيقة بسبب تكرار المحاولات الخاطئة (3 مرات)",
                        color = AppThemes.DangerRed,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }

            authState.errorMessage?.let { err ->
                Surface(
                    color = AppThemes.DangerRed.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(err, color = AppThemes.DangerRed, modifier = Modifier.padding(12.dp))
                }
            }

            if (authState.firebaseUid == null) {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .staggeredReveal(0, "auth_pre")
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            "تسجيل الدخول الآمن",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "سجّل دخولك أولاً بحساب Google الآمن. بعد التسجيل ستظهر لك نافذة الدخول والصلاحيات لاختيار دورك وإدخال كلمة المرور.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val googleInteraction = remember { MutableInteractionSource() }
                        Button(
                            onClick = { activity?.let(onGoogleSignIn) },
                            enabled = !authState.isSigningIn && !lockoutState.isLocked(),
                            interactionSource = googleInteraction,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .pressScale(googleInteraction, enabled = !authState.isSigningIn)
                                .testTag("google_sign_in_button")
                        ) {
                            if (authState.isSigningIn) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = Color.White,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(Icons.Default.AccountCircle, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("تسجيل الدخول بحساب Google", fontWeight = FontWeight.Bold)
                            }
                        }

                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    Icons.Default.Info,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "بعد تسجيل الدخول بحساب Google، لن يفتح التطبيق إلا بعد اختيار صلاحيتك: «مدير العائلة» (الاسم + كلمة المرور) أو «مشاهد / زائر» (كلمة المرور).",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            } else if (activeFamilyId.isBlank()) {
                // Signed in legitimately -> user explicitly picks Create Family (OWNER), Join by Invite Code, or Local Mode
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "تم تسجيل الدخول بنجاح",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = authState.email ?: authState.displayName ?: authState.firebaseUid,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(
                            onClick = { onSignOut(context) },
                            enabled = !authState.isSigningIn,
                            modifier = Modifier.testTag("sign_out_button")
                        ) {
                            Icon(AppIcons.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("تغيير الحساب")
                        }
                    }
                }

                Text(
                    text = "نافذة الدخول والصلاحيات — اختر دورك للمتابعة",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.fillMaxWidth()
                )

                // Option 1: Manager (OWNER) -> Name + Manager Password
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            "1) مدير العائلة (صلاحية كاملة)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "أدخل اسمك المعروض في السجل وكلمة مرور المدير للدخول أو إنشاء مساحة العائلة.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedTextField(
                            value = newFamilyName,
                            onValueChange = { newFamilyName = it },
                            label = { Text("اسم العائلة") },
                            singleLine = true,
                            enabled = !authState.isSigningIn && !lockoutState.isLocked(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("family_name_input")
                        )
                        OutlinedTextField(
                            value = ownerDisplayName,
                            onValueChange = { ownerDisplayName = it },
                            label = { Text("الاسم المعروض في السجل *") },
                            placeholder = { Text("مثال: أبو محمد") },
                            singleLine = true,
                            enabled = !authState.isSigningIn && !lockoutState.isLocked(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("owner_display_name_input")
                        )
                        OutlinedTextField(
                            value = managerPassword,
                            onValueChange = { managerPassword = it },
                            label = { Text("كلمة مرور المدير *") },
                            singleLine = true,
                            enabled = !authState.isSigningIn && !lockoutState.isLocked(),
                            visualTransformation = if (managerPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            trailingIcon = {
                                IconButton(onClick = { managerPasswordVisible = !managerPasswordVisible }) {
                                    Icon(
                                        imageVector = if (managerPasswordVisible) AppIcons.VisibilityOff else AppIcons.Visibility,
                                        contentDescription = if (managerPasswordVisible) "إخفاء كلمة المرور" else "إظهار كلمة المرور"
                                    )
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("manager_password_input")
                        )
                        Button(
                            onClick = { onCreateFamily(newFamilyName, ownerDisplayName, managerPassword) },
                            enabled = !authState.isSigningIn && !lockoutState.isLocked(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("create_family_button")
                        ) {
                            if (authState.isSigningIn) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = Color.White,
                                    strokeWidth = 2.dp
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("جاري التحقق والدخول...")
                            } else {
                                Icon(AppIcons.AddBusiness, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("دخول كمدير العائلة", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // Option 2: Viewer / Visitor -> Password gated (No invite code)
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            "2) مشاهد / زائر (للعرض والمتابعة)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "أدخل كلمة مرور المشاهد للدخول واستعراض المصاريف والتقارير.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedTextField(
                            value = visitorName,
                            onValueChange = { visitorName = it },
                            label = { Text("الاسم المعروض في السجل (اختياري)") },
                            placeholder = { Text("مثال: أحمد") },
                            singleLine = true,
                            enabled = !authState.isSigningIn && !lockoutState.isLocked(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("visitor_name_input")
                        )
                        OutlinedTextField(
                            value = viewerPassword,
                            onValueChange = { viewerPassword = it },
                            label = { Text("كلمة مرور المشاهد *") },
                            singleLine = true,
                            enabled = !authState.isSigningIn && !lockoutState.isLocked(),
                            visualTransformation = if (viewerPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            trailingIcon = {
                                IconButton(onClick = { viewerPasswordVisible = !viewerPasswordVisible }) {
                                    Icon(
                                        imageVector = if (viewerPasswordVisible) AppIcons.VisibilityOff else AppIcons.Visibility,
                                        contentDescription = if (viewerPasswordVisible) "إخفاء كلمة المرور" else "إظهار كلمة المرور"
                                    )
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("viewer_password_input")
                        )
                        OutlinedButton(
                            onClick = { onViewerLogin(visitorName, viewerPassword) },
                            enabled = !authState.isSigningIn && !lockoutState.isLocked(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("viewer_login_button")
                        ) {
                            Icon(AppIcons.GroupAdd, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("دخول كمشاهد / زائر", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // Option 3: Work locally offline (gated by Manager Name + Password)
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            "3) العمل محلياً على هذا الجهاز",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "أدخل اسمك في السجل المحلي وكلمة مرور المدير للعمل دون اتصال بالإنترنت.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedTextField(
                            value = offlineName,
                            onValueChange = { offlineName = it },
                            label = { Text("الاسم المعروض في السجل المحلي *") },
                            singleLine = true,
                            enabled = !authState.isSigningIn && !lockoutState.isLocked(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("offline_name_input")
                        )
                        OutlinedTextField(
                            value = offlinePassword,
                            onValueChange = { offlinePassword = it },
                            label = { Text("كلمة مرور المدير *") },
                            singleLine = true,
                            enabled = !authState.isSigningIn && !lockoutState.isLocked(),
                            visualTransformation = if (offlinePasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            trailingIcon = {
                                IconButton(onClick = { offlinePasswordVisible = !offlinePasswordVisible }) {
                                    Icon(
                                        imageVector = if (offlinePasswordVisible) AppIcons.VisibilityOff else AppIcons.Visibility,
                                        contentDescription = if (offlinePasswordVisible) "إخفاء كلمة المرور" else "إظهار كلمة المرور"
                                    )
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("offline_manager_password_input")
                        )
                        OutlinedButton(
                            onClick = { onContinueOffline(offlineName, offlinePassword) },
                            enabled = !authState.isSigningIn && !lockoutState.isLocked(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("offline_mode_button")
                        ) {
                            Icon(AppIcons.PhoneAndroid, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("بدء العمل محلياً دون اتصال")
                        }
                    }
                }

                // Option 4: Join an existing family via Invite Code (dialog-gated)
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            "4) الانضمام برمز دعوة عائلة",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "إذا وصلك رمز دعوة من مدير العائلة، اضغط أدناه لإدخال الرمز والانضمام مباشرة.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(
                            onClick = { showJoinInviteDialog = true },
                            enabled = !authState.isSigningIn && !lockoutState.isLocked(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("open_join_invite_dialog_button")
                        ) {
                            Icon(AppIcons.GroupAdd, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("الانضمام برمز دعوة", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
        }
    }

    if (showJoinInviteDialog) {
        JoinByInviteCodeDialog(
            initialDisplayName = authState.displayName.orEmpty(),
            isSubmitting = authState.isSigningIn,
            onSubmit = { code, name ->
                onJoinByInvite(code, name)
                showJoinInviteDialog = false
            },
            onDismiss = { showJoinInviteDialog = false }
        )
    }

    if (showSecretDialog) {
        SecretSinglePersonLoginDialog(
            authError = authState.errorMessage,
            isLocked = lockoutState.isLocked(),
            remainingLockMinutes = lockoutState.remainingMinutes(),
            onSubmit = { name, pass ->
                onSecretSingleUserLogin(name, pass)
            },
            onDismiss = { showSecretDialog = false }
        )
    }
}

@Composable
private fun JoinByInviteCodeDialog(
    initialDisplayName: String,
    isSubmitting: Boolean,
    onSubmit: (code: String, visitorName: String) -> Unit,
    onDismiss: () -> Unit
) {
    var inviteCode by remember { mutableStateOf("") }
    var displayName by remember { mutableStateOf(initialDisplayName) }
    var localError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("join_invite_dialog"),
        title = {
            Text(
                text = "الانضمام إلى عائلة برمز الدعوة",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "أدخل رمز الدعوة الذي أنشأه مدير العائلة واسمك المعروض.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = inviteCode,
                    onValueChange = {
                        inviteCode = it
                        localError = null
                    },
                    label = { Text("رمز الدعوة *") },
                    placeholder = { Text("مثال: A7B9C2") },
                    singleLine = true,
                    enabled = !isSubmitting,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("join_invite_code_input")
                )
                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it },
                    label = { Text("الاسم المعروض في السجل") },
                    singleLine = true,
                    enabled = !isSubmitting,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("join_invite_name_input")
                )
                localError?.let { msg ->
                    Text(
                        text = msg,
                        color = AppThemes.DangerRed,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmed = inviteCode.trim()
                    if (trimmed.isBlank()) {
                        localError = "⚠️ يرجى إدخال رمز الدعوة أولاً"
                    } else {
                        onSubmit(trimmed, displayName.trim())
                    }
                },
                enabled = !isSubmitting,
                modifier = Modifier.testTag("join_invite_submit_button")
            ) {
                Text("انضمام")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء")
            }
        }
    )
}

@Composable
private fun SecretSinglePersonLoginDialog(
    authError: String?,
    isLocked: Boolean,
    remainingLockMinutes: Int,
    onSubmit: (visitorName: String, password: String) -> Unit,
    onDismiss: () -> Unit
) {
    var visitorName by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }
    var errorPulseCount by remember { mutableIntStateOf(0) }
    androidx.compose.runtime.LaunchedEffect(authError) {
        if (!authError.isNullOrBlank()) errorPulseCount++
    }

    LuxuryDialogContainer {
        AlertDialog(
            onDismissRequest = onDismiss,
            modifier = Modifier
                .shakeOnError(errorPulseCount)
                .testTag("secret_login_dialog"),
            icon = {
                Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            },
            title = {
                Text("الدخول الخاص", fontWeight = FontWeight.Bold)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "أدخل الاسم الذي سيظهر في سجل الزوار وكلمة المرور للمتابعة.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = visitorName,
                        onValueChange = {
                            visitorName = it
                            localError = null
                        },
                        label = { Text("اسم المستخدم في سجل الزوار") },
                        singleLine = true,
                        enabled = !isLocked,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("secret_visitor_name_input")
                    )
                    OutlinedTextField(
                        value = password,
                        onValueChange = {
                            password = it
                            localError = null
                        },
                        label = { Text("كلمة المرور") },
                        singleLine = true,
                        enabled = !isLocked,
                        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        trailingIcon = {
                            IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                Icon(
                                    imageVector = if (passwordVisible) AppIcons.VisibilityOff else AppIcons.Visibility,
                                    contentDescription = if (passwordVisible) "إخفاء كلمة المرور" else "إظهار كلمة المرور"
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("secret_password_input")
                    )
                    val shownError = localError ?: if (isLocked) {
                        "🔒 تم قفل الدخول مؤقتاً لمدة $remainingLockMinutes دقيقة"
                    } else {
                        authError
                    }
                    shownError?.let { msg ->
                        Text(
                            text = msg,
                            color = AppThemes.DangerRed,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (visitorName.trim().isBlank()) {
                            localError = "⚠️ أدخل اسم المستخدم للظهور في سجل الزوار"
                            errorPulseCount++
                        } else if (password.trim().isBlank()) {
                            localError = "⚠️ أدخل كلمة المرور"
                            errorPulseCount++
                        } else {
                            onSubmit(visitorName, password)
                        }
                    },
                    enabled = !isLocked,
                    modifier = Modifier.testTag("secret_login_submit_button")
                ) {
                    Text("دخول")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("secret_login_cancel_button")
                ) {
                    Text("إلغاء")
                }
            }
        )
    }
}

@Composable
fun AppLockOverlayScreen(
    biometricEnabled: Boolean,
    lockoutState: LockoutState,
    lockErrorMessage: String? = null,
    onUnlockWithPin: (String) -> Unit,
    onUnlockWithBiometric: (FragmentActivity) -> Unit
) {
    val context = LocalContext.current
    val fragActivity = remember(context) { context.findFragmentActivity() }
    var pin by remember { mutableStateOf("") }
    var autoPrompted by remember { mutableStateOf(false) }

    androidx.compose.runtime.LaunchedEffect(biometricEnabled, fragActivity, lockoutState.lockedUntilMillis) {
        if (biometricEnabled && fragActivity != null && !lockoutState.isLocked() && !autoPrompted) {
            autoPrompted = true
            onUnlockWithBiometric(fragActivity)
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag("app_lock_overlay"),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(64.dp))
            Spacer(Modifier.height(12.dp))
            Text("التطبيق مقفل لحماية بياناتك", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(16.dp))
            if (lockoutState.isLocked()) {
                Text("⏳ مقفل مؤقتاً (${lockoutState.remainingMinutes()} دقيقة)", color = AppThemes.DangerRed)
            } else {
                if (biometricEnabled && fragActivity != null) {
                    Button(
                        onClick = { onUnlockWithBiometric(fragActivity) },
                        modifier = Modifier
                            .widthIn(max = 320.dp)
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("app_lock_biometric_button")
                    ) {
                        Icon(AppIcons.Fingerprint, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("الفتح بالبصمة", fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(14.dp))
                }
                OutlinedTextField(
                    value = pin,
                    onValueChange = { pin = it },
                    label = { Text("رمز الأمان PIN") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier
                        .widthIn(max = 320.dp)
                        .fillMaxWidth()
                        .testTag("app_lock_pin_input")
                )
                Spacer(Modifier.height(12.dp))
                if (biometricEnabled && fragActivity != null) {
                    OutlinedButton(
                        onClick = { onUnlockWithPin(pin) },
                        modifier = Modifier
                            .widthIn(max = 320.dp)
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("app_lock_pin_submit_button")
                    ) {
                        Text("فتح القفل بالرمز")
                    }
                } else {
                    Button(
                        onClick = { onUnlockWithPin(pin) },
                        modifier = Modifier
                            .widthIn(max = 320.dp)
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("app_lock_pin_submit_button")
                    ) {
                        Text("فتح القفل")
                    }
                }
                if (!lockErrorMessage.isNullOrBlank()) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = lockErrorMessage,
                        color = AppThemes.DangerRed,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag("app_lock_error_text")
                    )
                }
            }
        }
    }
}

@Composable
fun BlockedViewersScreen(
    onSignOut: () -> Unit
) {
    Surface(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("🚫", fontSize = 56.sp)
            Spacer(Modifier.height(12.dp))
            Text(
                text = "تم حظر وصول المشاهدين مؤقتاً من قبل مدير العائلة",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(16.dp))
            Button(onClick = onSignOut) {
                Text("تسجيل الخروج")
            }
        }
    }
}
