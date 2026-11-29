package com.example.securanet.ui.contacts

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.securanet.R
import com.example.securanet.presentation.contacts.ContactsState
import com.example.securanet.presentation.contacts.ContactsViewModel
import com.example.securanet.ui.components.SecondaryButton
import com.example.securanet.ui.theme.BannerAttentionBackground
import com.example.securanet.ui.theme.BannerAttentionText
import com.example.securanet.ui.theme.CardBorder
import com.example.securanet.ui.theme.SosRed
import com.example.securanet.ui.theme.Spacing

/** M10 — Red de confianza (trusted network), synced with /api/v1/contacts. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContactsScreen(viewModel: ContactsViewModel) {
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
            if (state.allContacts.isNotEmpty()) {
                ExtendedFloatingActionButton(
                    onClick = viewModel::openAddSheet,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    icon = { Icon(painterResource(R.drawable.person_add_24px), contentDescription = null) },
                    text = { Text(stringResource(R.string.add_contact)) }
                )
            }
        }
    ) { innerPadding ->
        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = viewModel::refresh,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when {
                state.isLoading -> CenteredLoading()
                state.loadError != null -> StateMessage(
                    icon = R.drawable.cloud_off_24px,
                    title = stringResource(R.string.contacts_load_error_title),
                    message = stringResource(state.loadError!!),
                    actionLabel = stringResource(R.string.retry),
                    onAction = viewModel::refresh
                )
                state.allContacts.isEmpty() -> StateMessage(
                    icon = R.drawable.group_24px,
                    title = stringResource(R.string.no_contacts),
                    message = stringResource(R.string.contacts_empty_message),
                    actionLabel = stringResource(R.string.add_contact),
                    onAction = viewModel::openAddSheet
                )
                else -> ContactsList(state, viewModel)
            }
        }
    }

    state.form?.let { form ->
        ContactFormSheet(
            form = form,
            onNameChange = viewModel::onNameChange,
            onPhoneChange = viewModel::onPhoneChange,
            onRelationshipChange = viewModel::onRelationshipChange,
            onEmailChange = viewModel::onEmailChange,
            onPriorityChange = viewModel::onPriorityChange,
            onSave = viewModel::saveContact,
            onDelete = {
                state.allContacts.firstOrNull { it.id == form.editingId }?.let(viewModel::requestDelete)
            },
            onDismiss = viewModel::closeSheet
        )
    }

    state.contactToDelete?.let { contact ->
        AlertDialog(
            onDismissRequest = viewModel::dismissDelete,
            title = { Text(stringResource(R.string.delete_contact)) },
            text = { Text(stringResource(R.string.delete_contact_message, contact.name)) },
            confirmButton = {
                TextButton(onClick = viewModel::confirmDelete) {
                    Text(stringResource(R.string.delete), color = SosRed, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = { TextButton(onClick = viewModel::dismissDelete) { Text(stringResource(R.string.cancel)) } }
        )
    }
}

@Composable
private fun ContactsList(state: ContactsState, viewModel: ContactsViewModel) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = Spacing.md, end = Spacing.md, top = Spacing.md, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm)
    ) {
        item { ScreenHeader(total = state.allContacts.size, priority = state.allContacts.count { it.isPriority }) }
        item {
            SearchField(
                query = state.searchQuery,
                onQueryChange = viewModel::onSearchQueryChange,
                onClear = viewModel::onClearSearch
            )
        }
        if (state.allContacts.none { it.isPriority }) {
            item { NoPriorityBanner() }
        }

        val noResults = state.priorityContacts.isEmpty() && state.otherContacts.isEmpty()
        if (noResults) {
            item {
                Text(
                    text = stringResource(R.string.no_results),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = Spacing.xl)
                )
            }
        }

        if (state.priorityContacts.isNotEmpty()) {
            item { SectionLabel(stringResource(R.string.priority_contacts, state.priorityContacts.size)) }
            items(state.priorityContacts, key = { it.id }) { contact ->
                ContactItem(
                    contact = contact,
                    onClick = { viewModel.openEditSheet(contact) },
                    onTogglePriority = { viewModel.togglePriority(contact) },
                    modifier = Modifier.animateItem()
                )
            }
        }
        if (state.otherContacts.isNotEmpty()) {
            item { SectionLabel(stringResource(R.string.other_contacts, state.otherContacts.size)) }
            items(state.otherContacts, key = { it.id }) { contact ->
                ContactItem(
                    contact = contact,
                    onClick = { viewModel.openEditSheet(contact) },
                    onTogglePriority = { viewModel.togglePriority(contact) },
                    modifier = Modifier.animateItem()
                )
            }
        }
    }
}

@Composable
private fun ScreenHeader(total: Int, priority: Int) {
    Column(modifier = Modifier.padding(bottom = Spacing.xs)) {
        Text(
            text = stringResource(R.string.nav_trusted_network),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = stringResource(R.string.contacts_summary, total, priority),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SearchField(query: String, onQueryChange: (String) -> Unit, onClear: () -> Unit) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = { Text(stringResource(R.string.search_contacts)) },
        leadingIcon = { Icon(painterResource(R.drawable.search_24px), contentDescription = null) },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = onClear) {
                    Icon(painterResource(R.drawable.close_24px), contentDescription = stringResource(R.string.clear_search))
                }
            }
        },
        singleLine = true,
        shape = MaterialTheme.shapes.medium,
        colors = OutlinedTextFieldDefaults.colors(
            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
            focusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedBorderColor = CardBorder,
            focusedBorderColor = MaterialTheme.colorScheme.secondary
        ),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun NoPriorityBanner() {
    Surface(color = BannerAttentionBackground, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(painterResource(R.drawable.info_24px), contentDescription = null, tint = BannerAttentionText, modifier = Modifier.size(20.dp))
            Text(
                text = stringResource(R.string.contacts_no_priority_banner),
                style = MaterialTheme.typography.bodyMedium,
                color = BannerAttentionText
            )
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = Spacing.sm, bottom = 2.dp)
    )
}

@Composable
fun CenteredLoading() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = MaterialTheme.colorScheme.secondary)
    }
}

/** Empty / error state with an icon, message and one action. */
@Composable
fun StateMessage(
    @DrawableRes icon: Int,
    title: String,
    message: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    // Lazy (scrollable) container so pull-to-refresh also works on empty/error states
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        contentPadding = PaddingValues(Spacing.xl)
    ) {
        item {
          Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(72.dp)
                    .background(MaterialTheme.colorScheme.secondaryContainer, CircleShape)
            ) {
                Icon(painterResource(icon), contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(34.dp))
            }
            Spacer(Modifier.height(Spacing.md))
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center)
            Spacer(Modifier.height(Spacing.xs))
            Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            Spacer(Modifier.height(Spacing.lg))
            SecondaryButton(text = actionLabel, onClick = onAction, modifier = Modifier.fillMaxWidth(0.8f))
          }
        }
    }
}
