package com.example.securanet.ui.contacts

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.securanet.R
import com.example.securanet.domain.model.Contact
import com.example.securanet.ui.theme.CardBorder
import com.example.securanet.ui.theme.Spacing
import com.example.securanet.ui.theme.WarningColor

/**
 * Trusted-network row: avatar, name, relationship · phone and a star that
 * toggles "Prioritario". Tapping the row opens the edit sheet.
 */
@Composable
fun ContactItem(
    contact: Contact,
    onClick: () -> Unit,
    onTogglePriority: () -> Unit,
    modifier: Modifier = Modifier
) {
    val starDesc = stringResource(
        if (contact.isPriority) R.string.contact_unmark_priority else R.string.contact_mark_priority,
        contact.name
    )
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, if (contact.isPriority) MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f) else CardBorder),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .heightIn(min = 72.dp)
                .padding(start = Spacing.md, end = Spacing.xs, top = 12.dp, bottom = 12.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(44.dp)
                    .background(
                        if (contact.isPriority) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                        CircleShape
                    )
            ) {
                Text(
                    text = contact.initials,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (contact.isPriority) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = Spacing.md),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = contact.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = listOf(contact.relationship, contact.phone.takeIf { it.isNotBlank() }?.let { "+51 $it" })
                        .filterNot { it.isNullOrBlank() }
                        .joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onTogglePriority) {
                Icon(
                    painter = painterResource(if (contact.isPriority) R.drawable.star_filled_24px else R.drawable.star_outline_24px),
                    contentDescription = starDesc,
                    tint = if (contact.isPriority) WarningColor else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
