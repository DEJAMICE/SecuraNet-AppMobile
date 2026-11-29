package com.example.securanet.ui.onboarding

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.securanet.R
import com.example.securanet.ui.components.BrandMark
import com.example.securanet.ui.components.PrimaryButton
import com.example.securanet.ui.components.SecondaryButton
import com.example.securanet.ui.theme.Spacing

private data class WelcomePage(@DrawableRes val icon: Int, @StringRes val title: Int, @StringRes val body: Int)

private val pages = listOf(
    WelcomePage(R.drawable.shield_check_24px, R.string.welcome_title_1, R.string.welcome_body_1),
    WelcomePage(R.drawable.map_24px, R.string.welcome_title_2, R.string.welcome_body_2),
    WelcomePage(R.drawable.group_24px, R.string.welcome_title_3, R.string.welcome_body_3)
)

/** M01 — Bienvenida: value proposition carousel + "Crear cuenta" / "Iniciar sesión". */
@Composable
fun WelcomeScreen(onCreateAccount: () -> Unit, onLogin: () -> Unit) {
    val pagerState = rememberPagerState(pageCount = { pages.size })
    val accent = MaterialTheme.colorScheme.secondary

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Teal glow behind the illustration (like the mock-up)
        Box(
            Modifier
                .fillMaxWidth()
                .height(420.dp)
                .background(Brush.verticalGradient(listOf(accent.copy(alpha = 0.22f), MaterialTheme.colorScheme.background)))
        )

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = Spacing.lg, vertical = Spacing.md)
        ) {
            BrandMark(size = 36.dp)

            HorizontalPager(
                state = pagerState,
                modifier = Modifier.weight(1f)
            ) { index ->
                val page = pages[index]
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxSize()
                ) {
                    Illustration(page.icon)
                    Spacer(Modifier.height(Spacing.xl))
                    Text(
                        stringResource(page.title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(Spacing.sm))
                    Text(
                        stringResource(page.body),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.widthIn(max = 340.dp)
                    )
                }
            }

            PagerDots(count = pages.size, selected = pagerState.currentPage)
            Spacer(Modifier.height(Spacing.lg))

            Column(Modifier.widthIn(max = 480.dp), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                PrimaryButton(text = stringResource(R.string.auth_tab_register), onClick = onCreateAccount)
                SecondaryButton(text = stringResource(R.string.auth_tab_login), onClick = onLogin)
            }
        }
    }
}

/** Concentric pulsing rings around a brand icon (no bitmap assets needed). */
@Composable
private fun Illustration(@DrawableRes icon: Int) {
    val accent = MaterialTheme.colorScheme.secondary
    val pulse by rememberInfiniteTransition(label = "welcomePulse").animateFloat(
        initialValue = 0.94f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(tween(1400), RepeatMode.Reverse),
        label = "welcomeScale"
    )
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(230.dp)) {
        Canvas(Modifier.fillMaxSize().scale(pulse)) {
            val r = size.minDimension / 2
            drawCircle(accent.copy(alpha = 0.08f), r)
            drawCircle(accent.copy(alpha = 0.35f), r * 0.78f, style = Stroke(1.5.dp.toPx()))
            drawCircle(accent.copy(alpha = 0.14f), r * 0.58f)
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(96.dp)
                .clip(RoundedCornerShape(30.dp))
                .background(MaterialTheme.colorScheme.primary)
        ) {
            Icon(painterResource(icon), contentDescription = null, tint = accent, modifier = Modifier.size(52.dp))
        }
    }
}

@Composable
private fun PagerDots(count: Int, selected: Int) {
    val desc = stringResource(R.string.welcome_page_desc, selected + 1, count)
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.semantics { contentDescription = desc }) {
        repeat(count) { i ->
            val width by animateDpAsState(if (i == selected) 22.dp else 8.dp, label = "dot")
            Box(
                Modifier
                    .height(8.dp)
                    .width(width)
                    .clip(CircleShape)
                    .background(
                        if (i == selected) MaterialTheme.colorScheme.secondary
                        else MaterialTheme.colorScheme.outlineVariant
                    )
            )
        }
    }
}
