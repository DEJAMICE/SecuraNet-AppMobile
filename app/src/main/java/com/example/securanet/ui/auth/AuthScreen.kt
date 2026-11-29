package com.example.securanet.ui.auth

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.securanet.R
import com.example.securanet.domain.model.ProfileType
import com.example.securanet.presentation.auth.AuthState
import com.example.securanet.presentation.auth.AuthTab
import com.example.securanet.presentation.auth.AuthViewModel
import com.example.securanet.ui.components.AppTextField
import com.example.securanet.ui.components.BrandMark
import com.example.securanet.ui.components.ErrorBanner
import com.example.securanet.ui.components.PrimaryButton
import com.example.securanet.ui.theme.CardBorder
import com.example.securanet.ui.theme.Spacing
import kotlinx.coroutines.delay

/**
 * M02 — "Crear cuenta / Iniciar sesión" in a single screen with a segmented
 * switch, following the Figma mock-up. Successful auth persists the session;
 * the root navigation then moves to the main app.
 */
@Composable
fun AuthScreen(
    viewModel: AuthViewModel,
    showSessionExpired: Boolean,
    onSessionExpiredShown: () -> Unit,
    initialTab: AuthTab = AuthTab.LOGIN
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var initialTabApplied by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!initialTabApplied) {
            viewModel.selectTab(initialTab)
            initialTabApplied = true
        }
    }
    val snackbarHostState = remember { SnackbarHostState() }
    val expiredMessage = stringResource(R.string.session_expired)

    LaunchedEffect(showSessionExpired) {
        if (showSessionExpired) {
            snackbarHostState.showSnackbar(expiredMessage)
            onSessionExpiredShown()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Soft teal glow at the top (brand atmosphere, like the mock-ups)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(280.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(MaterialTheme.colorScheme.secondary.copy(alpha = 0.14f), MaterialTheme.colorScheme.background)
                    )
                )
        )

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.lg, vertical = Spacing.lg)
        ) {
            Column(modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth()) {
                BrandMark()
                Spacer(Modifier.height(Spacing.lg))

                Text(
                    text = stringResource(
                        if (state.tab == AuthTab.REGISTER) R.string.auth_register_title else R.string.auth_login_title
                    ),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(
                        if (state.tab == AuthTab.REGISTER) R.string.auth_register_subtitle else R.string.auth_login_subtitle
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(Modifier.height(Spacing.lg))
                AuthTabSwitch(selected = state.tab, onSelect = viewModel::selectTab)
                Spacer(Modifier.height(Spacing.lg))

                AnimatedContent(
                    targetState = state.tab,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "authForm"
                ) { tab ->
                    when (tab) {
                        AuthTab.LOGIN -> LoginForm(state, viewModel)
                        AuthTab.REGISTER -> RegisterForm(state, viewModel)
                    }
                }

                Spacer(Modifier.height(Spacing.lg))
                Text(
                    text = stringResource(R.string.auth_terms_notice),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .systemBarsPadding()
                .padding(Spacing.md)
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun AuthTabSwitch(selected: AuthTab, onSelect: (AuthTab) -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .padding(4.dp)
                .selectableGroup()
        ) {
            listOf(AuthTab.REGISTER to R.string.auth_tab_register, AuthTab.LOGIN to R.string.auth_tab_login)
                .forEach { (tab, label) ->
                    val isSelected = tab == selected
                    val bg by animateColorAsState(
                        if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        label = "tabBg"
                    )
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = Spacing.touchTarget)
                            .clip(MaterialTheme.shapes.small)
                            .background(bg)
                            .selectable(selected = isSelected, role = Role.Tab, onClick = { onSelect(tab) })
                    ) {
                        Text(
                            text = stringResource(label),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
        }
    }
}

@Composable
private fun LoginForm(state: AuthState, viewModel: AuthViewModel) {
    val focusManager = LocalFocusManager.current
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        AppTextField(
            value = state.loginEmail,
            onValueChange = viewModel::onLoginEmailChange,
            label = stringResource(R.string.email),
            leadingIcon = R.drawable.mail_24px,
            keyboardType = KeyboardType.Email,
            errorText = state.emailError?.let { stringResource(it) },
            onFocusLost = viewModel::validateEmailField
        )
        AppTextField(
            value = state.loginPassword,
            onValueChange = viewModel::onLoginPasswordChange,
            label = stringResource(R.string.password),
            leadingIcon = R.drawable.lock_24px,
            keyboardType = KeyboardType.Password,
            imeAction = ImeAction.Done,
            onImeAction = { focusManager.clearFocus(); viewModel.login() },
            isPassword = true,
            isPasswordVisible = state.isPasswordVisible,
            onTogglePasswordVisibility = viewModel::togglePasswordVisibility,
            errorText = state.passwordError?.let { stringResource(it) }
        )
        FormFooter(
            state = state,
            ctaText = stringResource(R.string.auth_login_cta),
            onSubmit = { focusManager.clearFocus(); viewModel.login() }
        )
    }
}

@Composable
private fun RegisterForm(state: AuthState, viewModel: AuthViewModel) {
    val focusManager = LocalFocusManager.current
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        AppTextField(
            value = state.fullName,
            onValueChange = viewModel::onFullNameChange,
            label = stringResource(R.string.full_name),
            leadingIcon = R.drawable.person_24px,
            errorText = state.fullNameError?.let { stringResource(it) }
        )
        AppTextField(
            value = state.phone,
            onValueChange = viewModel::onPhoneChange,
            label = stringResource(R.string.phone_number),
            leadingIcon = R.drawable.call_24px,
            prefix = "+51 ",
            keyboardType = KeyboardType.Phone,
            errorText = state.phoneError?.let { stringResource(it) },
            onFocusLost = viewModel::validatePhoneField
        )
        AppTextField(
            value = state.registerEmail,
            onValueChange = viewModel::onRegisterEmailChange,
            label = stringResource(R.string.email),
            leadingIcon = R.drawable.mail_24px,
            keyboardType = KeyboardType.Email,
            errorText = state.emailError?.let { stringResource(it) },
            onFocusLost = viewModel::validateEmailField
        )
        AppTextField(
            value = state.registerPassword,
            onValueChange = viewModel::onRegisterPasswordChange,
            label = stringResource(R.string.password),
            leadingIcon = R.drawable.lock_24px,
            keyboardType = KeyboardType.Password,
            imeAction = ImeAction.Done,
            onImeAction = { focusManager.clearFocus() },
            isPassword = true,
            isPasswordVisible = state.isPasswordVisible,
            onTogglePasswordVisibility = viewModel::togglePasswordVisibility,
            supportingText = stringResource(R.string.password_rules_hint),
            errorText = state.passwordError?.let { stringResource(it) }
        )

        Text(
            text = stringResource(R.string.profile_type_question),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(top = Spacing.xs)
        )
        ProfileTypeSelector(selected = state.profileType, onSelect = viewModel::onProfileTypeChange)

        FormFooter(
            state = state,
            ctaText = stringResource(R.string.auth_register_cta),
            onSubmit = { focusManager.clearFocus(); viewModel.register() }
        )
    }
}

@Composable
fun ProfileTypeSelector(selected: ProfileType, onSelect: (ProfileType) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), modifier = Modifier.fillMaxWidth()) {
        listOf(ProfileType.STUDENT, ProfileType.NIGHT_WORKER, ProfileType.STANDARD).forEach { type ->
            val isSelected = type == selected
            FilterChip(
                selected = isSelected,
                onClick = { onSelect(type) },
                label = {
                    Text(
                        text = stringResource(type.labelRes()),
                        style = MaterialTheme.typography.labelMedium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                },
                shape = MaterialTheme.shapes.small,
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = isSelected,
                    borderColor = CardBorder,
                    selectedBorderColor = MaterialTheme.colorScheme.secondary
                ),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = Spacing.touchTarget)
            )
        }
    }
}

fun ProfileType.labelRes(): Int = when (this) {
    ProfileType.STUDENT -> R.string.profile_type_student
    ProfileType.NIGHT_WORKER -> R.string.profile_type_night_worker
    ProfileType.STANDARD -> R.string.profile_type_standard
}

/** Error banner + CTA + "server is waking up" hint shown on slow requests. */
@Composable
private fun FormFooter(state: AuthState, ctaText: String, onSubmit: () -> Unit) {
    var showSlowHint by remember { mutableStateOf(false) }
    LaunchedEffect(state.isLoading) {
        showSlowHint = false
        if (state.isLoading) {
            delay(5_000)
            showSlowHint = true
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        AnimatedVisibility(visible = state.errorMessage != null) {
            state.errorMessage?.let { ErrorBanner(message = stringResource(it), detail = state.errorDetail) }
        }
        Spacer(Modifier.height(Spacing.xs))
        PrimaryButton(text = ctaText, onClick = onSubmit, isLoading = state.isLoading)
        AnimatedVisibility(visible = state.isLoading && showSlowHint) {
            Text(
                text = stringResource(R.string.server_waking_up),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/** Brand splash shown while the stored session is being read. */
@Composable
fun SplashScreen() {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            BrandMark(size = 72.dp, showName = false)
            Spacer(Modifier.height(Spacing.md))
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = stringResource(R.string.app_tagline),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
