package com.example.securanet.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.securanet.R
import com.example.securanet.presentation.onboarding.TrustOnboardingState
import com.example.securanet.presentation.onboarding.TrustOnboardingViewModel
import com.example.securanet.ui.components.AppTextField
import com.example.securanet.ui.components.ErrorBanner
import com.example.securanet.ui.components.PrimaryButton
import com.example.securanet.ui.theme.CardBorder
import com.example.securanet.ui.theme.SosRed
import com.example.securanet.ui.theme.Spacing
import com.example.securanet.ui.theme.WarningColor

/** EXP-03 · variant B — "Agrega a tu primera persona de confianza" (3 steps). */
@Composable
fun TrustOnboardingScreen(viewModel: TrustOnboardingViewModel, onFinished: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.finished) { if (state.finished) onFinished() }
    BackHandler(enabled = state.step > 1) { viewModel.back() }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .imePadding()
                .padding(horizontal = Spacing.lg, vertical = Spacing.md)
        ) {
            Column(Modifier.widthIn(max = 520.dp).weight(1f)) {
                // Progress + skip
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.trust_step, state.step, 3),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = viewModel::skip, enabled = !state.isSaving) {
                        Text(stringResource(R.string.trust_later), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                LinearProgressIndicator(
                    progress = { state.step / 3f },
                    color = MaterialTheme.colorScheme.secondary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth().clip(CircleShape)
                )
                Spacer(Modifier.height(Spacing.lg))

                AnimatedContent(
                    targetState = state.step,
                    transitionSpec = {
                        val dir = if (targetState > initialState) 1 else -1
                        slideInHorizontally { it * dir } togetherWith slideOutHorizontally { -it * dir }
                    },
                    label = "trustStep",
                    modifier = Modifier.weight(1f)
                ) { step ->
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                        when (step) {
                            1 -> IntroStep()
                            2 -> ContactStep(state, viewModel)
                            else -> PrivacyStep(state)
                        }
                    }
                }
            }

            Column(Modifier.widthIn(max = 520.dp), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                state.saveError?.let { ErrorBanner(stringResource(it), detail = state.saveErrorDetail) }
                PrimaryButton(
                    text = stringResource(
                        when (state.step) {
                            1 -> R.string.trust_start
                            2 -> R.string.trust_next
                            else -> R.string.trust_save
                        }
                    ),
                    onClick = viewModel::next,
                    isLoading = state.isSaving
                )
                if (state.step > 1) {
                    TextButton(onClick = viewModel::back, enabled = !state.isSaving, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.back), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun IntroStep() {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(120.dp)
                .clip(RoundedCornerShape(36.dp))
                .background(MaterialTheme.colorScheme.secondaryContainer)
        ) {
            Icon(painterResource(R.drawable.person_add_24px), contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(56.dp))
        }
        Spacer(Modifier.height(Spacing.lg))
        Text(stringResource(R.string.trust_intro_title), style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onBackground)
        Spacer(Modifier.height(Spacing.sm))
        Text(stringResource(R.string.trust_intro_body), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(Spacing.lg))
        listOf(R.string.trust_intro_point_1, R.string.trust_intro_point_2, R.string.trust_intro_point_3).forEach {
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(painterResource(R.drawable.check_circle_24px), contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(20.dp))
                Text(stringResource(it), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ContactStep(state: TrustOnboardingState, viewModel: TrustOnboardingViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Text(stringResource(R.string.trust_contact_title), style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onBackground)
        Text(stringResource(R.string.trust_contact_body), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(Spacing.xs))
        AppTextField(
            value = state.name, onValueChange = viewModel::onName,
            label = stringResource(R.string.full_name), leadingIcon = R.drawable.person_24px,
            errorText = state.nameError?.let { stringResource(it) }
        )
        AppTextField(
            value = state.phone, onValueChange = viewModel::onPhone,
            label = stringResource(R.string.phone_number), leadingIcon = R.drawable.call_24px,
            prefix = "+51 ", keyboardType = KeyboardType.Phone,
            errorText = state.phoneError?.let { stringResource(it) }
        )
        Text(stringResource(R.string.contact_relationship), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
        val options = listOf(
            stringResource(R.string.relationship_family), stringResource(R.string.relationship_partner),
            stringResource(R.string.relationship_friend), stringResource(R.string.relationship_classmate)
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            options.forEach { option ->
                val selected = state.relationship == option
                FilterChip(
                    selected = selected,
                    onClick = { viewModel.onRelationship(option) },
                    label = { Text(option) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                    ),
                    border = FilterChipDefaults.filterChipBorder(true, selected, borderColor = CardBorder, selectedBorderColor = MaterialTheme.colorScheme.secondary),
                    modifier = Modifier.heightIn(min = Spacing.touchTarget)
                )
            }
        }
        state.relationshipError?.let {
            Text(stringResource(it), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
    }
}

/** US22 — what the contact will receive and when. */
@Composable
private fun PrivacyStep(state: TrustOnboardingState) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        Text(stringResource(R.string.trust_privacy_title, state.name.substringBefore(" ")), style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onBackground)
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.secondaryContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(Modifier.padding(Spacing.md), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(painterResource(R.drawable.shield_check_24px), contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(24.dp))
                Text(
                    stringResource(R.string.trust_privacy_rule),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
        }
        Text(stringResource(R.string.trust_privacy_example), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        // Example of the notification the contact gets (illustrative)
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 4.dp,
            border = BorderStroke(1.dp, CardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.Top) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(SosRed)
                ) {
                    Icon(painterResource(R.drawable.notifications_active_24px), contentDescription = null, tint = androidx.compose.ui.graphics.Color.White, modifier = Modifier.size(20.dp))
                }
                Column(Modifier.padding(start = 12.dp)) {
                    Text(stringResource(R.string.trust_example_app), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(stringResource(R.string.trust_example_title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                    Text(stringResource(R.string.trust_example_body), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(painterResource(R.drawable.star_filled_24px), contentDescription = null, tint = WarningColor, modifier = Modifier.size(20.dp))
            Text(stringResource(R.string.trust_priority_note), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}
