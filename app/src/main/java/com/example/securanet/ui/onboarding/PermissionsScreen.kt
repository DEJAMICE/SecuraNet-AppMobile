package com.example.securanet.ui.onboarding

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.securanet.R
import com.example.securanet.ui.components.PrimaryButton
import com.example.securanet.ui.theme.CardBorder
import com.example.securanet.ui.theme.Spacing

/** One runtime-permission group explained before Android's own dialog. */
private data class PermissionItem(
    val key: String,
    @DrawableRes val icon: Int,
    @StringRes val title: Int,
    @StringRes val reason: Int,
    /** Empty = nothing to request on this Android version (granted at install). */
    val permissions: List<String>
)

private fun permissionItems(): List<PermissionItem> = listOf(
    PermissionItem(
        "location", R.drawable.place_24px, R.string.perm_location_title, R.string.perm_location_reason,
        listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
    ),
    PermissionItem(
        "bluetooth", R.drawable.bluetooth_24px, R.string.perm_bluetooth_title, R.string.perm_bluetooth_reason,
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
            listOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
        else emptyList()
    ),
    PermissionItem(
        "notifications", R.drawable.notifications_active_24px, R.string.perm_notifications_title, R.string.perm_notifications_reason,
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) listOf(Manifest.permission.POST_NOTIFICATIONS)
        else emptyList()
    )
)

private fun Context.isGranted(item: PermissionItem): Boolean =
    item.permissions.isEmpty() ||
        item.permissions.any { ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED }

/**
 * M03 — "Necesitamos tu permiso". Each permission is justified first (style
 * guide 4.1.3.2); the switches open Android's dialog, and once a permission is
 * permanently denied they open the app settings instead.
 */
@Composable
fun PermissionsScreen(onDone: () -> Unit) {
    val context = LocalContext.current
    val items = remember { permissionItems() }
    // Bumped to re-read the grant state (after dialogs or returning from Settings)
    var refreshTick by remember { mutableIntStateOf(0) }
    var asked by rememberSaveable { mutableStateOf(setOf<String>()) }
    var finishAfterRequest by remember { mutableStateOf(false) }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        refreshTick++
        if (finishAfterRequest) onDone()
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) refreshTick++ }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val granted = remember(refreshTick) { items.associate { it.key to context.isGranted(it) } }

    fun request(item: PermissionItem) {
        if (granted[item.key] == true || item.permissions.isEmpty()) return
        val activity = context as? Activity
        val permanentlyDenied = item.key in asked && activity != null &&
            item.permissions.none { ActivityCompat.shouldShowRequestPermissionRationale(activity, it) }
        if (permanentlyDenied) {
            context.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
            )
        } else {
            asked = asked + item.key
            finishAfterRequest = false
            launcher.launch(item.permissions.toTypedArray())
        }
    }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = Spacing.lg, vertical = Spacing.md),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(Spacing.md),
                modifier = Modifier
                    .weight(1f)
                    .widthIn(max = 520.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Spacer(Modifier.height(Spacing.md))
                Text(stringResource(R.string.perm_title), style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
                Text(stringResource(R.string.perm_subtitle), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                items.forEach { item ->
                    PermissionRow(item, isGranted = granted[item.key] == true, onRequest = { request(item) })
                }
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(painterResource(R.drawable.shield_check_24px), contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(20.dp))
                        Text(stringResource(R.string.perm_privacy_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
                    }
                }
            }

            Column(Modifier.widthIn(max = 520.dp), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                PrimaryButton(
                    text = stringResource(R.string.perm_allow_continue),
                    onClick = {
                        val missing = items.filter { granted[it.key] != true && it.permissions.isNotEmpty() && it.key !in asked }
                        if (missing.isEmpty()) onDone()
                        else {
                            asked = asked + missing.map { it.key }
                            finishAfterRequest = true
                            launcher.launch(missing.flatMap { it.permissions }.toTypedArray())
                        }
                    }
                )
                TextButton(onClick = onDone, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.perm_not_now), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun PermissionRow(item: PermissionItem, isGranted: Boolean, onRequest: () -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, if (isGranted) MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f) else CardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = isGranted, enabled = !isGranted, role = Role.Switch, onValueChange = { onRequest() })
    ) {
        Row(Modifier.padding(Spacing.md), verticalAlignment = Alignment.CenterVertically) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.secondaryContainer)
            ) {
                Icon(painterResource(item.icon), contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(22.dp))
            }
            Column(Modifier.weight(1f).padding(horizontal = Spacing.md)) {
                Text(stringResource(item.title), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                Text(stringResource(item.reason), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(
                checked = isGranted,
                onCheckedChange = null,
                colors = SwitchDefaults.colors(checkedTrackColor = MaterialTheme.colorScheme.secondary)
            )
        }
    }
}
