package com.example.securanet.ui.home

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.securanet.R
import com.example.securanet.ui.theme.SosRed
import com.example.securanet.ui.theme.SosRedDark

/**
 * EXP-01 · variant B (US18): the sensor detected a fall. The whole lower half of
 * the screen is one giant "ESTOY BIEN" button so it can be hit without looking,
 * and the phone vibrates intermittently until the user answers or time runs out.
 */
@Composable
fun ImOkFullScreen(
    seconds: Int,
    total: Int,
    onImOk: () -> Unit,
    onSendNow: () -> Unit
) {
    BackHandler(enabled = true) { /* emergency screen: back does nothing */ }

    val context = LocalContext.current
    DisposableEffect(Unit) {
        val vibrator = context.vibrator()
        // Intermittent: 600 ms on / 400 ms off, repeating
        vibrator.vibrate(VibrationEffect.createWaveform(longArrayOf(0L, 600L, 400L), 0))
        onDispose { vibrator.cancel() }
    }

    val progress by animateFloatAsState(
        targetValue = seconds / total.coerceAtLeast(1).toFloat(),
        animationSpec = tween(900),
        label = "countdownProgress"
    )
    val pulse by rememberInfiniteTransition(label = "pulse").animateFloat(
        initialValue = 1f,
        targetValue = 1.03f,
        animationSpec = infiniteRepeatable(tween(600), RepeatMode.Reverse),
        label = "pulseScale"
    )
    val countdownDesc = stringResource(R.string.sos_countdown_seconds_desc, seconds)
    val okDesc = stringResource(R.string.im_ok_button_desc)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(SosRedDark, Color(0xFF2A0B0D))))
            .systemBarsPadding()
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(
                    painter = painterResource(R.drawable.warning_24px),
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(26.dp)
                )
                Text(
                    text = stringResource(R.string.auto_alert_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.auto_alert_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.85f),
                textAlign = TextAlign.Center
            )

            // Countdown ring
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .padding(vertical = 20.dp)
                    .size(150.dp)
                    .semantics {
                        liveRegion = LiveRegionMode.Assertive
                        contentDescription = countdownDesc
                    }
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    val stroke = 10.dp.toPx()
                    val arcSize = Size(size.width - stroke, size.height - stroke)
                    drawArc(Color.White.copy(alpha = 0.18f), -90f, 360f, false, Offset(stroke / 2, stroke / 2), arcSize, style = Stroke(stroke))
                    drawArc(Color.White, -90f, 360f * progress, false, Offset(stroke / 2, stroke / 2), arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
                }
                Text(text = seconds.toString(), fontSize = 64.sp, fontWeight = FontWeight.Bold, color = Color.White)
            }

            // Giant "ESTOY BIEN" button — fills the remaining space (thumb zone)
            Surface(
                onClick = onImOk,
                shape = RoundedCornerShape(36.dp),
                color = Color.White,
                shadowElevation = 12.dp,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .heightIn(min = 220.dp)
                    .scale(pulse)
                    .semantics { contentDescription = okDesc }
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.check_circle_24px),
                        contentDescription = null,
                        tint = SosRed,
                        modifier = Modifier.size(56.dp)
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.im_ok_button),
                        fontSize = 44.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = SosRedDark,
                        letterSpacing = 1.sp
                    )
                    Text(
                        text = stringResource(R.string.im_ok_button_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = SosRedDark.copy(alpha = 0.75f)
                    )
                }
            }

            TextButton(
                onClick = onSendNow,
                modifier = Modifier
                    .padding(top = 8.dp)
                    .heightIn(min = 48.dp)
            ) {
                Text(
                    text = stringResource(R.string.sos_send_now),
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

private fun Context.vibrator(): Vibrator =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        (getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
    }
