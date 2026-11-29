package com.example.securanet.ui.contacts

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.securanet.R
import com.example.securanet.presentation.contacts.ContactFormState
import com.example.securanet.ui.components.AppTextField
import com.example.securanet.ui.components.ErrorBanner
import com.example.securanet.ui.components.PrimaryButton
import com.example.securanet.ui.theme.CardBorder
import com.example.securanet.ui.theme.SosRed
import com.example.securanet.ui.theme.Spacing
import com.example.securanet.ui.theme.WarningColor

/** Bottom sheet to add or edit a trusted contact (style guide: sheets over dialogs). */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ContactFormSheet(
    form: ContactFormState,
    onNameChange: (String) -> Unit,
    onPhoneChange: (String) -> Unit,
    onRelationshipChange: (String) -> Unit,
    onEmailChange: (String) -> Unit,
    onPriorityChange: (Boolean) -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val relationshipOptions = listOf(
        stringResource(R.string.relationship_family),
        stringResource(R.string.relationship_partner),
        stringResource(R.string.relationship_friend),
        stringResource(R.string.relationship_coworker),
        stringResource(R.string.relationship_classmate)
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .navigationBarsPadding()
                .padding(start = Spacing.lg, end = Spacing.lg, bottom = Spacing.lg)
        ) {
            Text(
                text = stringResource(if (form.isEditing) R.string.edit_contact else R.string.add_contact),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = stringResource(R.string.contact_form_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = Spacing.sm)
            )

            AppTextField(
                value = form.name,
                onValueChange = onNameChange,
                label = stringResource(R.string.full_name),
                leadingIcon = R.drawable.person_24px,
                errorText = form.nameError?.let { stringResource(it) }
            )
            AppTextField(
                value = form.phone,
                onValueChange = onPhoneChange,
                label = stringResource(R.string.phone_number),
                leadingIcon = R.drawable.call_24px,
                prefix = "+51 ",
                keyboardType = KeyboardType.Phone,
                errorText = form.phoneError?.let { stringResource(it) }
            )

            Text(
                text = stringResource(R.string.contact_relationship),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(top = Spacing.xs)
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                relationshipOptions.forEach { option ->
                    val selected = form.relationship.equals(option, ignoreCase = true)
                    FilterChip(
                        selected = selected,
                        onClick = { onRelationshipChange(option) },
                        label = { Text(option) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true, selected = selected,
                            borderColor = CardBorder, selectedBorderColor = MaterialTheme.colorScheme.secondary
                        ),
                        modifier = Modifier.heightIn(min = Spacing.touchTarget)
                    )
                }
            }
            AppTextField(
                value = form.relationship,
                onValueChange = onRelationshipChange,
                label = stringResource(R.string.relationship_other_hint),
                errorText = form.relationshipError?.let { stringResource(it) }
            )
            AppTextField(
                value = form.email,
                onValueChange = onEmailChange,
                label = stringResource(R.string.email_optional),
                leadingIcon = R.drawable.mail_24px,
                keyboardType = KeyboardType.Email,
                imeAction = ImeAction.Done,
                errorText = form.emailError?.let { stringResource(it) }
            )

            PriorityToggle(checked = form.isPriority, onCheckedChange = onPriorityChange)

            form.saveError?.let { ErrorBanner(message = stringResource(it), detail = form.saveErrorDetail) }

            PrimaryButton(
                text = stringResource(if (form.isEditing) R.string.save_changes else R.string.add_contact),
                onClick = onSave,
                isLoading = form.isSaving,
                modifier = Modifier.padding(top = Spacing.sm)
            )
            if (form.isEditing) {
                TextButton(
                    onClick = onDelete,
                    enabled = !form.isSaving,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = Spacing.touchTarget)
                ) {
                    Icon(painterResource(R.drawable.delete_24px), contentDescription = null, tint = SosRed, modifier = Modifier.size(18.dp))
                    Text(
                        text = stringResource(R.string.delete_contact),
                        color = SosRed,
                        modifier = Modifier.padding(start = Spacing.sm)
                    )
                }
            }
        }
    }
}

/** "Contacto prioritario" switch with the privacy explanation of what they will see. */
@Composable
private fun PriorityToggle(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = if (checked) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, if (checked) MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f) else CardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = Spacing.sm)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(14.dp)) {
            Icon(
                painter = painterResource(if (checked) R.drawable.star_filled_24px else R.drawable.star_outline_24px),
                contentDescription = null,
                tint = if (checked) WarningColor else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp)
            )
            Column(modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(stringResource(R.string.priority_contact_title), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                Text(stringResource(R.string.priority_contact_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(
                checked = checked,
                onCheckedChange = null,
                colors = SwitchDefaults.colors(checkedTrackColor = MaterialTheme.colorScheme.secondary)
            )
        }
    }
}
