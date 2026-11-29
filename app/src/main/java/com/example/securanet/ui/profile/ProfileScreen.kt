package com.example.securanet.ui.profile

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.foundation.selection.toggleable
import com.example.securanet.domain.model.CountdownOptions
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.securanet.BuildConfig
import com.example.securanet.R
import com.example.securanet.data.remote.dto.parseApiInstant
import com.example.securanet.domain.model.Alert
import com.example.securanet.domain.model.AlertStatus
import com.example.securanet.domain.model.SubscriptionPlan
import com.example.securanet.domain.model.ThemeMode
import com.example.securanet.domain.model.User
import com.example.securanet.presentation.profile.EditProfileForm
import com.example.securanet.presentation.profile.PasswordForm
import com.example.securanet.presentation.profile.ProfileViewModel
import com.example.securanet.ui.auth.ProfileTypeSelector
import com.example.securanet.ui.auth.labelRes
import com.example.securanet.ui.components.AppTextField
import com.example.securanet.ui.components.ErrorBanner
import com.example.securanet.ui.components.Pill
import com.example.securanet.ui.components.PrimaryButton
import com.example.securanet.ui.components.SecondaryButton
import com.example.securanet.ui.theme.CardBorder
import com.example.securanet.ui.theme.SosRed
import com.example.securanet.ui.theme.Spacing
import com.example.securanet.ui.theme.WarningColor
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** M12 — Perfil: datos, plan, historial reciente, seguridad, apariencia y sesión. */
@Composable
fun ProfileScreen(viewModel: ProfileViewModel, onOpenHistory: () -> Unit = {}) {
    val user by viewModel.user.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val flags by viewModel.flags.collectAsStateWithLifecycle()
    val qaForceB by viewModel.qaForceVariantB.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    LaunchedEffect(ui.message) {
        ui.message?.let {
            snackbarHostState.showSnackbar(context.getString(it))
            viewModel.consumeMessage()
        }
    }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.md)
        ) {
            Text(
                text = stringResource(R.string.nav_profile),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground
            )
            if (ui.isRefreshing || ui.isUpdatingPlan) {
                LinearProgressIndicator(
                    color = MaterialTheme.colorScheme.secondary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            user?.let { ProfileHeaderCard(it, onEdit = viewModel::openEditProfile) }

            SectionCard(title = stringResource(R.string.subscription_title), icon = R.drawable.workspace_premium_24px) {
                PlanSelector(
                    current = user?.subscriptionPlan ?: SubscriptionPlan.FREE,
                    enabled = !ui.isUpdatingPlan,
                    onSelect = viewModel::selectPlan
                )
            }

            if (flags.configurableCountdown) {
                LaunchedEffect(Unit) { viewModel.onAutoAlertSettingsViewed() }
                SectionCard(title = stringResource(R.string.auto_alerts_title), icon = R.drawable.timer_24px) {
                    CountdownSelector(
                        selected = user?.autoAlertCountdownSeconds ?: CountdownOptions.DEFAULT_VARIANT_B_SECONDS,
                        saving = ui.savingCountdown,
                        onSelect = viewModel::setCountdownSeconds
                    )
                }
            }

            SectionCard(title = stringResource(R.string.privacy_title), icon = R.drawable.shield_check_24px) {
                ConsentRow(
                    checked = user?.analyticsConsentGranted == true,
                    enabled = !ui.isSavingConsent,
                    onCheckedChange = viewModel::setAnalyticsConsent
                )
            }

            SectionCard(title = stringResource(R.string.alert_history_title), icon = R.drawable.notifications_active_24px) {
                RecentAlerts(alerts = ui.recentAlerts, isLoading = ui.isLoadingAlerts)
                TextButton(onClick = onOpenHistory, modifier = Modifier.padding(start = Spacing.sm)) {
                    Text(stringResource(R.string.alert_history_see_all))
                }
            }

            SectionCard(title = stringResource(R.string.security_title), icon = R.drawable.lock_24px) {
                SettingsRow(text = stringResource(R.string.change_password), onClick = viewModel::openChangePassword)
            }

            SectionCard(title = stringResource(R.string.appearance_title), icon = R.drawable.dark_mode_24px) {
                ThemeModeSelector(selected = themeMode, onSelect = viewModel::setThemeMode)
            }

            if (BuildConfig.DEBUG) {
                SectionCard(title = stringResource(R.string.qa_tools_title), icon = R.drawable.info_24px) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .toggleable(value = qaForceB, role = Role.Switch, onValueChange = viewModel::setQaForceVariantB)
                            .padding(horizontal = Spacing.md, vertical = 4.dp)
                    ) {
                        Column(Modifier.weight(1f).padding(end = Spacing.md)) {
                            Text(stringResource(R.string.qa_force_b), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                            Text(stringResource(R.string.qa_force_b_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = qaForceB, onCheckedChange = null, colors = SwitchDefaults.colors(checkedTrackColor = WarningColor))
                    }
                }
            }

            SecondaryButton(
                text = stringResource(R.string.logout),
                onClick = viewModel::requestLogout,
                icon = R.drawable.logout_24px,
                contentColor = SosRed,
                borderColor = SosRed.copy(alpha = 0.5f)
            )
            Text(
                text = stringResource(R.string.app_version, BuildConfig.VERSION_NAME),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
            Spacer(Modifier.height(Spacing.sm))
        }

        SnackbarHost(snackbarHostState, modifier = Modifier.align(Alignment.BottomCenter))
    }

    ui.editForm?.let { form ->
        EditProfileSheet(
            form = form,
            onName = viewModel::onEditName,
            onPhone = viewModel::onEditPhone,
            onProfileType = viewModel::onEditProfileType,
            onSave = viewModel::saveProfile,
            onDismiss = viewModel::closeEditProfile
        )
    }
    ui.passwordForm?.let { form ->
        ChangePasswordSheet(
            form = form,
            onCurrent = viewModel::onCurrentPassword,
            onNew = viewModel::onNewPassword,
            onConfirm = viewModel::onConfirmPassword,
            onToggleVisibility = viewModel::togglePasswordVisibility,
            onSave = viewModel::savePassword,
            onDismiss = viewModel::closeChangePassword
        )
    }
    ui.pendingPlan?.let { plan ->
        AlertDialog(
            onDismissRequest = viewModel::dismissPlanChange,
            title = { Text(stringResource(R.string.plan_change_title)) },
            text = {
                Text(
                    stringResource(
                        if (plan == SubscriptionPlan.PREMIUM) R.string.plan_change_to_premium else R.string.plan_change_to_free
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = viewModel::confirmPlanChange) {
                    Text(stringResource(R.string.confirm), fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = { TextButton(onClick = viewModel::dismissPlanChange) { Text(stringResource(R.string.cancel)) } }
        )
    }
    if (ui.isLogoutDialogOpen) {
        AlertDialog(
            onDismissRequest = viewModel::dismissLogout,
            title = { Text(stringResource(R.string.logout_dialog_title)) },
            text = { Text(stringResource(R.string.logout_dialog_message)) },
            confirmButton = {
                TextButton(onClick = viewModel::confirmLogout) {
                    Text(stringResource(R.string.logout), color = SosRed, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = { TextButton(onClick = viewModel::dismissLogout) { Text(stringResource(R.string.cancel)) } }
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun ProfileHeaderCard(user: User, onEdit: () -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, CardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(56.dp)
                        .background(MaterialTheme.colorScheme.primary, CircleShape)
                ) {
                    Text(user.initials, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimary)
                }
                Column(modifier = Modifier.padding(start = Spacing.md).weight(1f)) {
                    Text(
                        text = user.fullName.ifBlank { user.email },
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(user.email, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (user.phoneNumber.isNotBlank()) {
                        Text(
                            text = "+51 ${user.phoneNumber}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                Pill(
                    text = stringResource(user.profileType.labelRes()),
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                )
                val isPremium = user.subscriptionPlan == SubscriptionPlan.PREMIUM
                Pill(
                    text = stringResource(if (isPremium) R.string.plan_premium else R.string.plan_free),
                    containerColor = if (isPremium) WarningColor.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = if (isPremium) WarningColor else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onEdit) {
                    Icon(painterResource(R.drawable.edit_24px), contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(stringResource(R.string.edit_profile), modifier = Modifier.padding(start = 6.dp))
                }
            }
        }
    }
}

@Composable
private fun SectionCard(title: String, @DrawableRes icon: Int, content: @Composable () -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, CardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(vertical = Spacing.md)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = Spacing.md)) {
                Icon(painterResource(icon), contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(20.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(start = Spacing.sm)
                )
            }
            Spacer(Modifier.height(Spacing.sm))
            content()
        }
    }
}

/** EXP-01 (US17): 5 / 7 / 10 s segmented choice for automatic alerts. */
@Composable
private fun CountdownSelector(selected: Int, saving: Int?, onSelect: (Int) -> Unit) {
    Column(modifier = Modifier.padding(horizontal = Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Text(
            stringResource(R.string.auto_alerts_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), modifier = Modifier.fillMaxWidth().selectableGroup()) {
            CountdownOptions.choices.forEach { seconds ->
                val isSelected = seconds == (saving ?: selected)
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, if (isSelected) MaterialTheme.colorScheme.primary else CardBorder),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = Spacing.ctaHeight)
                        .selectable(selected = isSelected, enabled = saving == null, role = Role.RadioButton, onClick = { onSelect(seconds) })
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = stringResource(R.string.seconds_short, seconds),
                            style = MaterialTheme.typography.titleMedium,
                            color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

/** US26: "Participar en mejoras del producto" (anonymous analytics). */
@Composable
private fun ConsentRow(checked: Boolean, enabled: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(horizontal = Spacing.md, vertical = 4.dp)
    ) {
        Column(Modifier.weight(1f).padding(end = Spacing.md)) {
            Text(stringResource(R.string.consent_switch_title), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            Text(stringResource(R.string.consent_switch_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(
            checked = checked,
            onCheckedChange = null,
            enabled = enabled,
            colors = SwitchDefaults.colors(checkedTrackColor = MaterialTheme.colorScheme.secondary)
        )
    }
}

@Composable
private fun SettingsRow(text: String, onClick: () -> Unit) {
    Surface(onClick = onClick, color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .heightIn(min = Spacing.touchTarget)
                .padding(horizontal = Spacing.md)
        ) {
            Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
            Icon(painterResource(R.drawable.chevron_right_24px), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun PlanSelector(current: SubscriptionPlan, enabled: Boolean, onSelect: (SubscriptionPlan) -> Unit) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.md)
            .selectableGroup()
    ) {
        listOf(
            Triple(SubscriptionPlan.FREE, R.string.plan_free, R.string.plan_free_benefits),
            Triple(SubscriptionPlan.PREMIUM, R.string.plan_premium, R.string.plan_premium_benefits)
        ).forEach { (plan, title, benefits) ->
            val selected = plan == current
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface,
                border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) MaterialTheme.colorScheme.secondary else CardBorder),
                modifier = Modifier
                    .weight(1f)
                    .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = { onSelect(plan) })
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(title), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                    Text(stringResource(benefits), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (selected) {
                        Text(
                            stringResource(R.string.plan_current),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RecentAlerts(alerts: List<Alert>, isLoading: Boolean) {
    Column(modifier = Modifier.padding(horizontal = Spacing.md)) {
        when {
            isLoading -> LinearProgressIndicator(
                color = MaterialTheme.colorScheme.secondary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            )
            alerts.isEmpty() -> Text(
                stringResource(R.string.alert_history_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            else -> alerts.forEachIndexed { index, alert ->
                if (index > 0) HorizontalDivider(color = CardBorder)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp)
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            stringResource(R.string.alert_history_item_title),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            formatAlertDate(alert.createdAt),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    AlertStatusPill(alert.status)
                }
            }
        }
    }
}

@Composable
private fun AlertStatusPill(status: AlertStatus) {
    val (label, bg, fg) = when (status) {
        AlertStatus.ACTIVE -> Triple(R.string.alert_status_active, MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer)
        AlertStatus.RESOLVED -> Triple(R.string.alert_status_resolved, MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
        AlertStatus.CANCELLED -> Triple(R.string.alert_status_cancelled, MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
        AlertStatus.UNKNOWN -> Triple(R.string.alert_status_unknown, MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Pill(text = stringResource(label), containerColor = bg, contentColor = fg)
}

private val alertDateFormatter = DateTimeFormatter.ofPattern("d MMM yyyy · HH:mm", Locale.getDefault())

private fun formatAlertDate(raw: String): String =
    parseApiInstant(raw)?.atZone(ZoneId.systemDefault())?.format(alertDateFormatter) ?: raw

@Composable
private fun ThemeModeSelector(selected: ThemeMode, onSelect: (ThemeMode) -> Unit) {
    Column(modifier = Modifier.selectableGroup()) {
        ThemeMode.entries.forEach { mode ->
            val (label, hint) = when (mode) {
                ThemeMode.AUTO_NIGHT -> R.string.theme_auto_night to R.string.theme_auto_night_hint
                ThemeMode.SYSTEM -> R.string.theme_system to null
                ThemeMode.LIGHT -> R.string.theme_light to null
                ThemeMode.DARK -> R.string.theme_dark to null
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = Spacing.touchTarget)
                    .selectable(selected = mode == selected, role = Role.RadioButton, onClick = { onSelect(mode) })
                    .padding(horizontal = Spacing.md, vertical = 4.dp)
            ) {
                RadioButton(
                    selected = mode == selected,
                    onClick = null,
                    colors = RadioButtonDefaults.colors(selectedColor = MaterialTheme.colorScheme.secondary)
                )
                Column(modifier = Modifier.padding(start = Spacing.sm)) {
                    Text(stringResource(label), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                    if (hint != null) {
                        Text(stringResource(hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

// ── Sheets ──────────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditProfileSheet(
    form: EditProfileForm,
    onName: (String) -> Unit,
    onPhone: (String) -> Unit,
    onProfileType: (com.example.securanet.domain.model.ProfileType) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        SheetColumn {
            Text(stringResource(R.string.edit_profile), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
            AppTextField(
                value = form.fullName,
                onValueChange = onName,
                label = stringResource(R.string.full_name),
                leadingIcon = R.drawable.person_24px,
                errorText = form.nameError?.let { stringResource(it) }
            )
            AppTextField(
                value = form.phone,
                onValueChange = onPhone,
                label = stringResource(R.string.phone_number),
                leadingIcon = R.drawable.call_24px,
                prefix = "+51 ",
                keyboardType = KeyboardType.Phone,
                imeAction = ImeAction.Done,
                errorText = form.phoneError?.let { stringResource(it) }
            )
            Text(stringResource(R.string.profile_type_question), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
            ProfileTypeSelector(selected = form.profileType, onSelect = onProfileType)
            form.saveError?.let { ErrorBanner(message = stringResource(it), detail = form.saveErrorDetail) }
            PrimaryButton(text = stringResource(R.string.save_changes), onClick = onSave, isLoading = form.isSaving)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChangePasswordSheet(
    form: PasswordForm,
    onCurrent: (String) -> Unit,
    onNew: (String) -> Unit,
    onConfirm: (String) -> Unit,
    onToggleVisibility: () -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        SheetColumn {
            Text(stringResource(R.string.change_password), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
            AppTextField(
                value = form.current,
                onValueChange = onCurrent,
                label = stringResource(R.string.current_password),
                leadingIcon = R.drawable.lock_24px,
                keyboardType = KeyboardType.Password,
                isPassword = true,
                isPasswordVisible = form.isVisible,
                onTogglePasswordVisibility = onToggleVisibility,
                errorText = form.currentError?.let { stringResource(it) }
            )
            AppTextField(
                value = form.new,
                onValueChange = onNew,
                label = stringResource(R.string.new_password),
                leadingIcon = R.drawable.lock_24px,
                keyboardType = KeyboardType.Password,
                isPassword = true,
                isPasswordVisible = form.isVisible,
                supportingText = stringResource(R.string.password_rules_hint),
                errorText = form.newError?.let { stringResource(it) }
            )
            AppTextField(
                value = form.confirm,
                onValueChange = onConfirm,
                label = stringResource(R.string.confirm_password),
                leadingIcon = R.drawable.lock_24px,
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Done,
                isPassword = true,
                isPasswordVisible = form.isVisible,
                errorText = form.confirmError?.let { stringResource(it) }
            )
            form.saveError?.let { ErrorBanner(message = stringResource(it)) }
            PrimaryButton(text = stringResource(R.string.update_password), onClick = onSave, isLoading = form.isSaving)
        }
    }
}

@Composable
private fun SheetColumn(content: @Composable () -> Unit) {
    Column(
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .navigationBarsPadding()
            .padding(start = Spacing.lg, end = Spacing.lg, bottom = Spacing.lg)
    ) { content() }
}
