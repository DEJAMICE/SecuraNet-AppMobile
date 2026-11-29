package com.example.securanet.ui.reports

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.securanet.R
import com.example.securanet.domain.model.LimaDemoData
import com.example.securanet.domain.model.Report
import com.example.securanet.domain.model.ReportCategory
import com.example.securanet.presentation.reports.ReportFormState
import com.example.securanet.presentation.reports.ReportsTab
import com.example.securanet.presentation.reports.ReportsViewModel
import com.example.securanet.ui.components.ErrorBanner
import com.example.securanet.ui.components.Pill
import com.example.securanet.ui.components.PrimaryButton
import com.example.securanet.ui.components.formatApiDate
import com.example.securanet.ui.contacts.CenteredLoading
import com.example.securanet.ui.contacts.StateMessage
import com.example.securanet.ui.map.MapCamera
import com.example.securanet.ui.map.MapIcons
import com.example.securanet.ui.map.MapMarker
import com.example.securanet.ui.map.SecuraMap
import com.example.securanet.ui.theme.CardBorder
import com.example.securanet.ui.theme.SosRed
import com.example.securanet.ui.theme.Spacing
import com.example.securanet.ui.theme.WarningColor

// ─────────────────────────────────────────────────────────────────────────────
// Reports screen
// ─────────────────────────────────────────────────────────────────────────────

/** Reportes de la comunidad: list (community / mine) with Validar · Refutar · Ver en mapa. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsScreen(viewModel: ReportsViewModel, onBack: (() -> Unit)? = null) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    LaunchedEffect(state.message) {
        state.message?.let {
            snackbarHostState.showSnackbar(context.getString(it))
            viewModel.consumeMessage()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = viewModel::openForm,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                icon = { Icon(painterResource(R.drawable.add_24px), contentDescription = null) },
                text = { Text(stringResource(R.string.report_new)) }
            )
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = Spacing.xs, end = Spacing.md, top = Spacing.sm)) {
                if (onBack != null) {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(R.drawable.arrow_back_24px), contentDescription = stringResource(R.string.back))
                    }
                } else Spacer(Modifier.size(Spacing.sm))
                Column {
                    Text(stringResource(R.string.reports_title), style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onBackground)
                    Text(stringResource(R.string.reports_subtitle), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            TabSwitch(
                selected = state.tab,
                onSelect = viewModel::selectTab,
                modifier = Modifier.padding(horizontal = Spacing.md, vertical = Spacing.sm)
            )
            PullToRefreshBox(
                isRefreshing = state.isRefreshing,
                onRefresh = viewModel::refresh,
                modifier = Modifier.fillMaxSize()
            ) {
                when {
                    state.isLoading -> CenteredLoading()
                    state.loadError != null -> StateMessage(
                        icon = R.drawable.cloud_off_24px,
                        title = stringResource(R.string.reports_load_error),
                        message = stringResource(state.loadError!!),
                        actionLabel = stringResource(R.string.retry),
                        onAction = viewModel::refresh
                    )
                    state.visible.isEmpty() -> StateMessage(
                        icon = R.drawable.warning_24px,
                        title = stringResource(if (state.tab == ReportsTab.MINE) R.string.reports_empty_mine else R.string.reports_empty),
                        message = stringResource(R.string.reports_empty_hint),
                        actionLabel = stringResource(R.string.report_new),
                        onAction = viewModel::openForm
                    )
                    else -> LazyColumn(
                        contentPadding = PaddingValues(start = Spacing.md, end = Spacing.md, bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(state.visible, key = { it.id }) { report ->
                            ReportCard(
                                report = report,
                                isMine = viewModel.isMine(report),
                                isVoting = report.id in state.votingIds,
                                onValidate = { viewModel.validate(report) },
                                onRefute = { viewModel.refute(report) },
                                onShowMap = { viewModel.showOnMap(report) },
                                onDelete = { viewModel.requestDelete(report) },
                                modifier = Modifier.animateItem()
                            )
                        }
                    }
                }
            }
        }
    }

    ReportDialogs(viewModel)
}

/** Form sheet, delete confirmation and map preview — shared with the Home map. */
@Composable
fun ReportDialogs(viewModel: ReportsViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    state.form?.let { ReportFormSheet(it, viewModel) }
    state.reportToDelete?.let {
        AlertDialog(
            onDismissRequest = viewModel::dismissDelete,
            title = { Text(stringResource(R.string.report_delete_title)) },
            text = { Text(stringResource(R.string.report_delete_message)) },
            confirmButton = {
                TextButton(onClick = viewModel::confirmDelete) {
                    Text(stringResource(R.string.delete), color = SosRed, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = { TextButton(onClick = viewModel::dismissDelete) { Text(stringResource(R.string.cancel)) } }
        )
    }
    state.mapPreview?.let { MapPreviewSheet(it, onDismiss = { viewModel.showOnMap(null) }) }
}

@Composable
private fun TabSwitch(selected: ReportsTab, onSelect: (ReportsTab) -> Unit, modifier: Modifier = Modifier) {
    Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceVariant, modifier = modifier.fillMaxWidth()) {
        Row(Modifier.padding(4.dp).selectableGroup()) {
            listOf(ReportsTab.COMMUNITY to R.string.reports_tab_community, ReportsTab.MINE to R.string.reports_tab_mine).forEach { (tab, label) ->
                val isSelected = tab == selected
                val bg by animateColorAsState(
                    if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                    label = "reportsTab"
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp)
                        .clip(MaterialTheme.shapes.small)
                        .background(bg)
                        .selectable(isSelected, role = Role.Tab, onClick = { onSelect(tab) })
                ) {
                    Text(
                        stringResource(label),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun ReportCard(
    report: Report,
    isMine: Boolean,
    isVoting: Boolean,
    onValidate: () -> Unit,
    onRefute: () -> Unit,
    onShowMap: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, CardBorder),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                CategoryPill(report.category)
                report.secondaryCategory?.let { CategoryPill(it, secondary = true) }
                if (isMine) Pill(stringResource(R.string.report_yours), MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.weight(1f))
                Text(formatApiDate(report.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(R.drawable.place_24px), contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                Text(
                    report.address.ifBlank { stringResource(R.string.report_no_address) },
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(start = 6.dp)
                )
            }
            if (report.description.isNotBlank()) {
                Text(report.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.small, modifier = Modifier.fillMaxWidth()) {
                Text(
                    stringResource(R.string.report_confirmations, report.confirmedCount, report.refutedCount),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                if (isMine) {
                    ActionButton(stringResource(R.string.delete), R.drawable.delete_24px, onDelete, contentColor = SosRed, modifier = Modifier.weight(1f))
                } else {
                    ActionButton(
                        text = stringResource(if (report.validatedByMe) R.string.report_validated else R.string.report_validate),
                        icon = R.drawable.check_circle_24px,
                        onClick = onValidate,
                        enabled = !isVoting && !report.validatedByMe,
                        highlighted = report.validatedByMe,
                        modifier = Modifier.weight(1f)
                    )
                    ActionButton(stringResource(R.string.report_refute), R.drawable.close_24px, onRefute, enabled = !isVoting, modifier = Modifier.weight(1f))
                }
                if (report.location != null) {
                    ActionButton(stringResource(R.string.report_view_map), R.drawable.map_24px, onShowMap, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun ActionButton(
    text: String,
    icon: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    highlighted: Boolean = false,
    contentColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = MaterialTheme.shapes.small,
        border = BorderStroke(1.dp, if (highlighted) MaterialTheme.colorScheme.secondary else CardBorder),
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = if (highlighted) MaterialTheme.colorScheme.secondary else contentColor,
            disabledContentColor = if (highlighted) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
        ),
        contentPadding = PaddingValues(horizontal = 8.dp),
        modifier = modifier.heightIn(min = 44.dp)
    ) {
        Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(16.dp))
        Text(text, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(start = 4.dp), maxLines = 1)
    }
}

@Composable
fun CategoryPill(category: ReportCategory, secondary: Boolean = false) {
    val (bg, fg) = if (secondary) WarningColor.copy(alpha = 0.16f) to WarningColor
    else MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
    Pill(stringResource(category.labelRes()), bg, fg)
}

fun ReportCategory.labelRes(): Int = when (this) {
    ReportCategory.ROBBERY -> R.string.report_cat_robbery
    ReportCategory.DARK_ZONE -> R.string.report_cat_dark_zone
    ReportCategory.HARASSMENT -> R.string.report_cat_harassment
    ReportCategory.SUSPICIOUS -> R.string.report_cat_suspicious
    ReportCategory.OTHER -> R.string.report_cat_other
}

// ─────────────────────────────────────────────────────────────────────────────
// M11 — Report sheet
// ─────────────────────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ReportFormSheet(form: ReportFormState, viewModel: ReportsViewModel) {
    ModalBottomSheet(
        onDismissRequest = viewModel::closeForm,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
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
            Text(stringResource(R.string.report_form_title), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
            Text(stringResource(R.string.report_form_subtitle), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

            Text(stringResource(R.string.report_form_type), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(top = Spacing.sm))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                ReportCategory.selectable.forEach { category ->
                    val selected = category in form.categories
                    FilterChip(
                        selected = selected,
                        onClick = { viewModel.toggleCategory(category) },
                        label = { Text(stringResource(category.labelRes())) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.errorContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onErrorContainer
                        ),
                        border = FilterChipDefaults.filterChipBorder(true, selected, borderColor = CardBorder, selectedBorderColor = SosRed),
                        modifier = Modifier.heightIn(min = Spacing.touchTarget)
                    )
                }
            }
            Text(stringResource(R.string.report_form_type_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

            Text(stringResource(R.string.report_form_location), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(top = Spacing.sm))
            Surface(shape = MaterialTheme.shapes.medium, border = BorderStroke(1.dp, CardBorder), modifier = Modifier.fillMaxWidth().height(130.dp)) {
                Box {
                    val point = form.location ?: LimaDemoData.UPC_SAN_ISIDRO.location
                    SecuraMap(
                        camera = MapCamera(center = point, zoom = 16.5, key = point),
                        markers = listOf(MapMarker("report", point, SosRed, MapIcons.danger, 30)),
                        interactive = false,
                        modifier = Modifier.fillMaxSize()
                    )
                    if (form.isLocating) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.secondary,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.align(Alignment.Center).size(28.dp)
                        )
                    }
                }
            }
            FormField(
                value = form.address,
                onValueChange = viewModel::onAddressChange,
                label = stringResource(if (form.isLocating) R.string.report_locating else R.string.report_form_address),
                error = form.addressError?.let { stringResource(it) },
                singleLine = true
            )
            if (form.isLocationSimulated && !form.isLocating) {
                Text(stringResource(R.string.report_demo_location_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            FormField(
                value = form.description,
                onValueChange = viewModel::onDescriptionChange,
                label = stringResource(R.string.report_form_description),
                error = form.descriptionError?.let { stringResource(it) },
                singleLine = false,
                supporting = "${form.description.length}/500"
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(vertical = 4.dp)) {
                Icon(painterResource(R.drawable.info_24px), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                Text(stringResource(R.string.report_form_privacy), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            form.saveError?.let { ErrorBanner(message = stringResource(it), detail = form.saveErrorDetail) }
            PrimaryButton(
                text = stringResource(R.string.report_send),
                onClick = viewModel::submit,
                isLoading = form.isSaving,
                enabled = !form.isLocating,
                containerColor = SosRed,
                contentColor = androidx.compose.ui.graphics.Color.White
            )
        }
    }
}

@Composable
private fun FormField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    error: String?,
    singleLine: Boolean,
    supporting: String? = null
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        isError = error != null,
        singleLine = singleLine,
        minLines = if (singleLine) 1 else 3,
        maxLines = if (singleLine) 1 else 6,
        supportingText = (error ?: supporting)?.let { { Text(it) } },
        shape = MaterialTheme.shapes.medium,
        colors = OutlinedTextFieldDefaults.colors(
            unfocusedBorderColor = CardBorder,
            focusedBorderColor = MaterialTheme.colorScheme.secondary,
            focusedLabelColor = MaterialTheme.colorScheme.secondary
        ),
        modifier = Modifier.fillMaxWidth()
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MapPreviewSheet(report: Report, onDismiss: () -> Unit) {
    val point = report.location ?: return
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surface) {
        Column(
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
            modifier = Modifier
                .navigationBarsPadding()
                .padding(start = Spacing.lg, end = Spacing.lg, bottom = Spacing.lg)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                CategoryPill(report.category)
                report.secondaryCategory?.let { CategoryPill(it, secondary = true) }
            }
            Text(report.address, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Surface(shape = MaterialTheme.shapes.large, border = BorderStroke(1.dp, CardBorder), modifier = Modifier.fillMaxWidth().height(280.dp)) {
                SecuraMap(
                    camera = MapCamera(center = point, zoom = 16.0),
                    riskZones = LimaDemoData.riskZones,
                    markers = listOf(MapMarker(report.id, point, SosRed, MapIcons.danger, 32)),
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}
