package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Login
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.core.view.WindowCompat
import com.example.data.auth.findActivity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppStrings
import com.example.core.i18n.LocalAppStrings
import com.example.data.auth.AccountSession
import com.example.data.auth.AccountStore
import com.example.data.auth.AuthErrorCode
import com.example.data.auth.AuthOpResult
import com.example.data.auth.attemptAutoSignIn
import com.example.data.auth.onGoogleSignInClicked
import com.example.ui.components.BrandLogoMark
import com.example.ui.components.TricolorDivider
import kotlinx.coroutines.launch

private enum class AuthTab { LOGIN, CREATE }

private val CardGradientBorder = Brush.linearGradient(
    colors = listOf(Color(0xFFFF6B1A), Color(0xFFFF3D81), Color(0xFF7C3AED), Color(0xFF10B981))
)

private val LoginCardFill = Brush.linearGradient(
    colors = listOf(Color(0xFFFFF5EE), Color(0xFFFFF0F6), Color(0xFFF3F0FF))
)

private val CreateCardFill = Brush.linearGradient(
    colors = listOf(Color(0xFFECFDF5), Color(0xFFF0F9FF), Color(0xFFFFF7ED))
)

private val LoginButtonGradient = Brush.horizontalGradient(
    colors = listOf(Color(0xFFFF6B1A), Color(0xFFEC4899), Color(0xFF7C3AED))
)

private val CreateButtonGradient = Brush.horizontalGradient(
    colors = listOf(Color(0xFF059669), Color(0xFF0EA5E9), Color(0xFFFF6B1A))
)

private val BrandWordmarkBrush = Brush.horizontalGradient(
    colors = listOf(Color(0xFFFF6B1A), Color(0xFFEC4899), Color(0xFF059669))
)

@Composable
fun AuthScreen(
    language: AppLanguage,
    accountStore: AccountStore,
    hasRegisteredAccounts: Boolean,
    onSelectLanguage: (AppLanguage) -> Unit,
    onLocalAuthSuccess: (AccountSession) -> Unit,
    onGoogleAuthSuccess: () -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    if (!view.isInEditMode) {
        SideEffect {
            val window = context.findActivity()?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = true
                controller.isAppearanceLightNavigationBars = true
            }
        }
    }

    var activeTab by remember(hasRegisteredAccounts) {
        mutableStateOf(if (hasRegisteredAccounts) AuthTab.LOGIN else AuthTab.CREATE)
    }

    // Login state
    var loginUsername by remember { mutableStateOf("") }
    var loginPassword by remember { mutableStateOf("") }

    // Create Account state
    var fullName by remember { mutableStateOf("") }
    var newUsername by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }

    var isSubmitting by remember { mutableStateOf(false) }
    var isGoogleLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            scope = scope,
            onAuthSuccess = onGoogleAuthSuccess,
            onUnauthenticated = { /* Remain on pure-white Login / Create screen */ }
        )
    }

    fun mapError(code: AuthErrorCode): String = when (code) {
        AuthErrorCode.EMPTY_FULL_NAME -> strings.errEmptyFullName
        AuthErrorCode.INVALID_USERNAME -> strings.errInvalidUsername
        AuthErrorCode.USERNAME_TAKEN -> strings.errUsernameTaken
        AuthErrorCode.PASSWORD_TOO_SHORT -> strings.errPasswordShort
        AuthErrorCode.PASSWORD_MISMATCH -> strings.errPasswordMismatch
        AuthErrorCode.ACCOUNT_NOT_FOUND -> strings.errAccountNotFound
        AuthErrorCode.WRONG_PASSWORD -> strings.errWrongPassword
        AuthErrorCode.UNKNOWN -> "Something went wrong. Please try again."
    }

    fun submitLogin() {
        errorMessage = null
        isSubmitting = true
        scope.launch {
            when (val res = accountStore.login(loginUsername, loginPassword)) {
                is AuthOpResult.Success -> {
                    isSubmitting = false
                    onLocalAuthSuccess(res.session)
                }
                is AuthOpResult.Error -> {
                    isSubmitting = false
                    errorMessage = mapError(res.code)
                }
            }
        }
    }

    fun submitCreateAccount() {
        errorMessage = null
        isSubmitting = true
        scope.launch {
            when (val res = accountStore.createAccount(fullName, newUsername, newPassword, confirmPassword)) {
                is AuthOpResult.Success -> {
                    isSubmitting = false
                    onLocalAuthSuccess(res.session)
                }
                is AuthOpResult.Error -> {
                    isSubmitting = false
                    errorMessage = mapError(res.code)
                }
            }
        }
    }

    // Pure white full-screen background per user requirement (#6)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top bar with pure white clean language toggle
            Row(
                modifier = Modifier.fillMaxWidth().widthIn(max = 1040.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = {
                        onSelectLanguage(
                            if (language == AppLanguage.ENGLISH) AppLanguage.HINDI else AppLanguage.ENGLISH
                        )
                    },
                    shape = RoundedCornerShape(50),
                    color = Color(0xFFF3F4F6),
                    modifier = Modifier
                        .border(1.dp, Color(0xFFE5E7EB), RoundedCornerShape(50))
                        .testTag("auth_language_toggle")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.Language,
                            contentDescription = "Switch language",
                            tint = Color(0xFFFF6B1A),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (language == AppLanguage.ENGLISH) "हिन्दी" else "English",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = Color(0xFF111827)
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // Responsive Mobile / Tablet / Desktop Layout (#10)
            BoxWithConstraints(
                modifier = Modifier.fillMaxWidth().widthIn(max = 1020.dp),
                contentAlignment = Alignment.Center
            ) {
                val isWide = maxWidth >= 780.dp

                if (isWide) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(48.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BrandIntroHeader(
                            strings = strings,
                            centered = false,
                            modifier = Modifier.weight(1f)
                        )
                        GradientAuthCard(
                            strings = strings,
                            activeTab = activeTab,
                            onSelectTab = {
                                activeTab = it
                                errorMessage = null
                            },
                            loginUsername = loginUsername,
                            onLoginUsernameChange = { loginUsername = sanitizeUsernameInput(it) },
                            loginPassword = loginPassword,
                            onLoginPasswordChange = { loginPassword = it },
                            fullName = fullName,
                            onFullNameChange = { fullName = it.take(60) },
                            newUsername = newUsername,
                            onNewUsernameChange = { newUsername = sanitizeUsernameInput(it) },
                            newPassword = newPassword,
                            onNewPasswordChange = { newPassword = it },
                            confirmPassword = confirmPassword,
                            onConfirmPasswordChange = { confirmPassword = it },
                            isSubmitting = isSubmitting,
                            isGoogleLoading = isGoogleLoading,
                            errorMessage = errorMessage,
                            onSubmitLogin = ::submitLogin,
                            onSubmitCreate = ::submitCreateAccount,
                            onGoogleClick = {
                                errorMessage = null
                                isGoogleLoading = true
                                onGoogleSignInClicked(
                                    context = context,
                                    credentialManager = credentialManager,
                                    scope = scope,
                                    onAuthSuccess = {
                                        isGoogleLoading = false
                                        onGoogleAuthSuccess()
                                    },
                                    onAuthError = { msg ->
                                        isGoogleLoading = false
                                        errorMessage = msg
                                    },
                                    onAuthCancelled = { isGoogleLoading = false }
                                )
                            },
                            modifier = Modifier.weight(1.1f).widthIn(max = 460.dp)
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxWidth().widthIn(max = 460.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        BrandIntroHeader(strings = strings, centered = true)
                        GradientAuthCard(
                            strings = strings,
                            activeTab = activeTab,
                            onSelectTab = {
                                activeTab = it
                                errorMessage = null
                            },
                            loginUsername = loginUsername,
                            onLoginUsernameChange = { loginUsername = sanitizeUsernameInput(it) },
                            loginPassword = loginPassword,
                            onLoginPasswordChange = { loginPassword = it },
                            fullName = fullName,
                            onFullNameChange = { fullName = it.take(60) },
                            newUsername = newUsername,
                            onNewUsernameChange = { newUsername = sanitizeUsernameInput(it) },
                            newPassword = newPassword,
                            onNewPasswordChange = { newPassword = it },
                            confirmPassword = confirmPassword,
                            onConfirmPasswordChange = { confirmPassword = it },
                            isSubmitting = isSubmitting,
                            isGoogleLoading = isGoogleLoading,
                            errorMessage = errorMessage,
                            onSubmitLogin = ::submitLogin,
                            onSubmitCreate = ::submitCreateAccount,
                            onGoogleClick = {
                                errorMessage = null
                                isGoogleLoading = true
                                onGoogleSignInClicked(
                                    context = context,
                                    credentialManager = credentialManager,
                                    scope = scope,
                                    onAuthSuccess = {
                                        isGoogleLoading = false
                                        onGoogleAuthSuccess()
                                    },
                                    onAuthError = { msg ->
                                        isGoogleLoading = false
                                        errorMessage = msg
                                    },
                                    onAuthCancelled = { isGoogleLoading = false }
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            Spacer(Modifier.height(20.dp))

            // Security footer badge
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xFFF0FDF4))
                    .border(1.dp, Color(0xFFBBF7D0), RoundedCornerShape(50))
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Icon(
                    Icons.Rounded.Security,
                    contentDescription = null,
                    tint = Color(0xFF15803D),
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = strings.passwordSecurityBadge,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                    color = Color(0xFF166534)
                )
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun BrandIntroHeader(
    strings: AppStrings,
    centered: Boolean,
    modifier: Modifier = Modifier
) {
    val align = if (centered) Alignment.CenterHorizontally else Alignment.Start
    val textAlign = if (centered) TextAlign.Center else TextAlign.Start

    Column(
        modifier = modifier,
        horizontalAlignment = align,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        BrandLogoMark(
            size = 80.dp,
            modifier = Modifier.shadow(
                elevation = 12.dp,
                shape = RoundedCornerShape(14.dp),
                ambientColor = Color(0xFFFF6B1A),
                spotColor = Color(0xFF7C3AED)
            )
        )

        Text(
            text = strings.appName,
            style = MaterialTheme.typography.displayLarge.copy(
                fontWeight = FontWeight.ExtraBold,
                brush = BrandWordmarkBrush
            ),
            textAlign = textAlign
        )

        TricolorDivider(modifier = Modifier.width(120.dp))

        Text(
            text = strings.tagline,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = Color(0xFF374151),
            textAlign = textAlign
        )

        if (!centered) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = strings.signInSubtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFF6B7280),
                textAlign = TextAlign.Start
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FeaturePill("Global Feed", Color(0xFFFFF7ED), Color(0xFFEA580C))
                FeaturePill("Reels & Stories", Color(0xFFFDF2F8), Color(0xFFDB2777))
                FeaturePill("Secure Chat", Color(0xFFECFDF5), Color(0xFF059669))
            }
        }
    }
}

@Composable
private fun FeaturePill(label: String, bg: Color, fg: Color) {
    Surface(shape = RoundedCornerShape(50), color = bg) {
        Text(
            label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = fg,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun GradientAuthCard(
    strings: AppStrings,
    activeTab: AuthTab,
    onSelectTab: (AuthTab) -> Unit,
    loginUsername: String,
    onLoginUsernameChange: (String) -> Unit,
    loginPassword: String,
    onLoginPasswordChange: (String) -> Unit,
    fullName: String,
    onFullNameChange: (String) -> Unit,
    newUsername: String,
    onNewUsernameChange: (String) -> Unit,
    newPassword: String,
    onNewPasswordChange: (String) -> Unit,
    confirmPassword: String,
    onConfirmPasswordChange: (String) -> Unit,
    isSubmitting: Boolean,
    isGoogleLoading: Boolean,
    errorMessage: String?,
    onSubmitLogin: () -> Unit,
    onSubmitCreate: () -> Unit,
    onGoogleClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cardFill = if (activeTab == AuthTab.LOGIN) LoginCardFill else CreateCardFill

    // Outer radiant gradient border wrapping the colorful gradient card (#7)
    Box(
        modifier = modifier
            .shadow(
                elevation = 20.dp,
                shape = RoundedCornerShape(30.dp),
                ambientColor = Color(0xFFEC4899).copy(alpha = 0.25f),
                spotColor = Color(0xFFFF6B1A).copy(alpha = 0.30f)
            )
            .clip(RoundedCornerShape(30.dp))
            .background(CardGradientBorder)
            .padding(2.5.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(cardFill)
                .padding(horizontal = 20.dp, vertical = 22.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Immediate Two-Option Switcher: Login / Create Account (#1)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White.copy(alpha = 0.82f))
                    .border(1.dp, Color(0xFFE5E7EB), RoundedCornerShape(16.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                GradientModeTab(
                    label = strings.loginTab,
                    icon = Icons.Rounded.Login,
                    selected = activeTab == AuthTab.LOGIN,
                    brush = LoginButtonGradient,
                    onClick = { onSelectTab(AuthTab.LOGIN) },
                    modifier = Modifier.weight(1f).testTag("auth_tab_login")
                )
                GradientModeTab(
                    label = strings.createAccountTab,
                    icon = Icons.Rounded.PersonAdd,
                    selected = activeTab == AuthTab.CREATE,
                    brush = CreateButtonGradient,
                    onClick = { onSelectTab(AuthTab.CREATE) },
                    modifier = Modifier.weight(1f).testTag("auth_tab_create")
                )
            }

            AnimatedContent(
                targetState = activeTab,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "auth_form_switch"
            ) { tab ->
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = if (tab == AuthTab.LOGIN) strings.welcomeBackTitle else strings.joinWorldTitle,
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color(0xFF111827)
                    )

                    if (tab == AuthTab.LOGIN) {
                        ColorfulInputField(
                            value = loginUsername,
                            onValueChange = onLoginUsernameChange,
                            label = strings.usernameLabel,
                            placeholder = "arjun_sharma",
                            icon = Icons.Rounded.AlternateEmail,
                            accentBrush = Brush.linearGradient(listOf(Color(0xFFFF6B1A), Color(0xFFEC4899))),
                            iconTint = Color(0xFFFF6B1A),
                            tintBg = Color(0xFFFFF7ED),
                            imeAction = ImeAction.Next,
                            modifier = Modifier.testTag("login_username_input")
                        )
                        ColorfulInputField(
                            value = loginPassword,
                            onValueChange = onLoginPasswordChange,
                            label = strings.passwordLabel,
                            placeholder = "••••••••",
                            icon = Icons.Rounded.Lock,
                            accentBrush = Brush.linearGradient(listOf(Color(0xFFEC4899), Color(0xFF7C3AED))),
                            iconTint = Color(0xFF9333EA),
                            tintBg = Color(0xFFF5F3FF),
                            isPassword = true,
                            imeAction = ImeAction.Done,
                            onDone = onSubmitLogin,
                            modifier = Modifier.testTag("login_password_input")
                        )
                    } else {
                        ColorfulInputField(
                            value = fullName,
                            onValueChange = onFullNameChange,
                            label = strings.fullNameLabel,
                            placeholder = "Arjun Sharma",
                            icon = Icons.Rounded.Badge,
                            accentBrush = Brush.linearGradient(listOf(Color(0xFF059669), Color(0xFF10B981))),
                            iconTint = Color(0xFF059669),
                            tintBg = Color(0xFFECFDF5),
                            imeAction = ImeAction.Next,
                            modifier = Modifier.testTag("signup_fullname_input")
                        )
                        ColorfulInputField(
                            value = newUsername,
                            onValueChange = onNewUsernameChange,
                            label = strings.usernameLabel,
                            placeholder = "unique_handle",
                            icon = Icons.Rounded.AlternateEmail,
                            accentBrush = Brush.linearGradient(listOf(Color(0xFF0284C7), Color(0xFF6366F1))),
                            iconTint = Color(0xFF0284C7),
                            tintBg = Color(0xFFF0F9FF),
                            imeAction = ImeAction.Next,
                            modifier = Modifier.testTag("signup_username_input")
                        )
                        ColorfulInputField(
                            value = newPassword,
                            onValueChange = onNewPasswordChange,
                            label = strings.passwordLabel,
                            placeholder = "Min 6 characters",
                            icon = Icons.Rounded.Lock,
                            accentBrush = Brush.linearGradient(listOf(Color(0xFFFF6B1A), Color(0xFFEC4899))),
                            iconTint = Color(0xFFEA580C),
                            tintBg = Color(0xFFFFF7ED),
                            isPassword = true,
                            imeAction = ImeAction.Next,
                            modifier = Modifier.testTag("signup_password_input")
                        )
                        ColorfulInputField(
                            value = confirmPassword,
                            onValueChange = onConfirmPasswordChange,
                            label = strings.confirmPasswordLabel,
                            placeholder = "Re-enter password",
                            icon = Icons.Rounded.CheckCircle,
                            accentBrush = Brush.linearGradient(listOf(Color(0xFFEC4899), Color(0xFF059669))),
                            iconTint = Color(0xFFDB2777),
                            tintBg = Color(0xFFFDF2F8),
                            isPassword = true,
                            imeAction = ImeAction.Done,
                            onDone = onSubmitCreate,
                            modifier = Modifier.testTag("signup_confirm_password_input")
                        )
                    }
                }
            }

            AnimatedVisibility(visible = errorMessage != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFFFEE2E2),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, Color(0xFFFCA5A5), RoundedCornerShape(14.dp))
                ) {
                    Text(
                        text = errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = Color(0xFF991B1B),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }

            // Primary Colorful Gradient CTA Button (#9)
            GradientCtaButton(
                label = if (activeTab == AuthTab.LOGIN) strings.loginButton else strings.createAccountButton,
                brush = if (activeTab == AuthTab.LOGIN) LoginButtonGradient else CreateButtonGradient,
                isLoading = isSubmitting,
                enabled = !isSubmitting && !isGoogleLoading,
                onClick = if (activeTab == AuthTab.LOGIN) onSubmitLogin else onSubmitCreate,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(if (activeTab == AuthTab.LOGIN) "login_submit_button" else "signup_submit_button")
            )

            // Quick switch text link
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                TextButton(
                    onClick = {
                        activeTabSwitch(activeTab, onSelectTab)
                    }
                ) {
                    Text(
                        text = if (activeTab == AuthTab.LOGIN) strings.noAccountPrompt else strings.haveAccountPrompt,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = if (activeTab == AuthTab.LOGIN) Color(0xFF059669) else Color(0xFFDB2777)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                HorizontalDivider(modifier = Modifier.weight(1f), color = Color(0xFFD1D5DB))
                Text(
                    strings.orContinueWith,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF6B7280)
                )
                HorizontalDivider(modifier = Modifier.weight(1f), color = Color(0xFFD1D5DB))
            }

            // Cloud Google Sign-In option (connects real Firebase Auth + Firestore)
            OutlinedButton(
                onClick = onGoogleClick,
                enabled = !isGoogleLoading && !isSubmitting,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = Color.White,
                    contentColor = Color(0xFF111827)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("google_sign_in_button")
            ) {
                if (isGoogleLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = Color(0xFFFF6B1A),
                        strokeWidth = 2.dp
                    )
                } else {
                    Text(
                        strings.signInWithGoogle,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                    )
                }
            }
        }
    }
}

private fun activeTabSwitch(current: AuthTab, onSelectTab: (AuthTab) -> Unit) {
    onSelectTab(if (current == AuthTab.LOGIN) AuthTab.CREATE else AuthTab.LOGIN)
}

@Composable
private fun GradientModeTab(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    brush: Brush,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgModifier = if (selected) {
        Modifier.background(brush, RoundedCornerShape(12.dp))
    } else {
        Modifier.background(Color.Transparent, RoundedCornerShape(12.dp))
    }
    Box(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .then(bgModifier)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) Color.White else Color(0xFF4B5563),
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = if (selected) Color.White else Color(0xFF374151),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ColorfulInputField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    icon: ImageVector,
    accentBrush: Brush,
    iconTint: Color,
    tintBg: Color,
    isPassword: Boolean = false,
    imeAction: ImeAction = ImeAction.Next,
    onDone: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }
    var passwordVisible by remember { mutableStateOf(false) }
    val borderWidth = if (focused) 2.2.dp else 1.4.dp

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = if (focused) iconTint else Color(0xFF374151),
            modifier = Modifier.padding(start = 4.dp)
        )
        Box(
            modifier = modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(accentBrush)
                .padding(borderWidth)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (focused) Color.White else tintBg.copy(alpha = 0.94f))
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(tintBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(Modifier.width(10.dp))
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) {
                        Text(
                            text = placeholder,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFF9CA3AF)
                        )
                    }
                    BasicTextField(
                        value = value,
                        onValueChange = onValueChange,
                        singleLine = true,
                        textStyle = TextStyle(
                            color = Color(0xFF111827),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        cursorBrush = SolidColor(iconTint),
                        visualTransformation = if (isPassword && !passwordVisible) {
                            PasswordVisualTransformation()
                        } else {
                            VisualTransformation.None
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = if (isPassword) KeyboardType.Password else KeyboardType.Text,
                            imeAction = imeAction
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = { onDone?.invoke() }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { focused = it.isFocused }
                    )
                }
                if (isPassword) {
                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                        Icon(
                            imageVector = if (passwordVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = if (passwordVisible) "Hide password" else "Show password",
                            tint = iconTint
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GradientCtaButton(
    label: String,
    brush: Brush,
    isLoading: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        contentPadding = PaddingValues(0.dp),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.Transparent,
            disabledContainerColor = Color.Transparent
        ),
        modifier = modifier
            .height(54.dp)
            .shadow(10.dp, RoundedCornerShape(16.dp))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(brush, RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    color = Color.White,
                    strokeWidth = 2.5.dp
                )
            } else {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color.White
                )
            }
        }
    }
}

private fun sanitizeUsernameInput(raw: String): String =
    raw.lowercase().filter { it.isLetterOrDigit() || it == '_' }.take(24)
