package io.github.cbeley.dosebell.notification

import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import io.github.cbeley.dosebell.DoseBellApp
import io.github.cbeley.dosebell.alarm.ReminderReceiver
import io.github.cbeley.dosebell.data.Prescription
import io.github.cbeley.dosebell.domain.ScheduleCalculator
import io.github.cbeley.dosebell.ui.theme.DoseBellTheme
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date
import kotlin.math.roundToInt

/**
 * Lock-screen-friendly Slide-to-Confirm activity used when Slide-to-Confirm mode is active.
 */
class ConfirmDoseActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }

        val prescriptionId = intent.getLongExtra(ReminderReceiver.EXTRA_PRESCRIPTION_ID, -1L)
        val app = applicationContext as DoseBellApp

        setContent {
            DoseBellTheme {
                var prescription by remember { mutableStateOf<Prescription?>(null) }
                var snoozeMinutes by remember { mutableStateOf(15) }

                LaunchedEffect(prescriptionId) {
                    prescription = app.repository.getById(prescriptionId)
                    snoozeMinutes = app.settingsRepository.getCurrent().snoozeMinutes
                    if (prescription == null) finish()
                }

                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    prescription?.let { rx ->
                        ConfirmDoseScreen(
                            prescription = rx,
                            snoozeMinutes = snoozeMinutes,
                            onConfirmTaken = {
                                lifecycleScope.launch {
                                    app.repository.confirmTaken(
                                        prescriptionId = rx.id,
                                        showUndoNotification = true
                                    )
                                    finish()
                                }
                            },
                            onSnooze = { mins ->
                                lifecycleScope.launch {
                                    app.repository.snooze(rx.id, customMinutes = mins)
                                    finish()
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ConfirmDoseScreen(
    prescription: Prescription,
    snoozeMinutes: Int,
    onConfirmTaken: () -> Unit,
    onSnooze: (Int) -> Unit
) {
    val dueTimeLabel = remember(prescription.dueSinceEpochMs) {
        val ms = prescription.dueSinceEpochMs ?: System.currentTimeMillis()
        DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(ms))
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Rounded.NotificationsActive,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(36.dp)
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "MEDICATION DUE",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = dueTimeLabel,
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold
            )
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = prescription.name,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                prescription.formattedAmount?.let { amt ->
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = amt,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = ScheduleCalculator.formatFrequencySummary(prescription),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            SlideToConfirmBar(onConfirmed = onConfirmTaken)

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedButton(
                    onClick = { onSnooze(snoozeMinutes) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Snooze ${snoozeMinutes}m")
                }
                OutlinedButton(
                    onClick = { onSnooze(30) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Snooze 30m")
                }
            }
        }
    }
}

@Composable
private fun SlideToConfirmBar(onConfirmed: () -> Unit) {
    val thumbSize = 52.dp
    val trackPadding = 4.dp
    val density = LocalDensity.current

    var rawOffsetPx by remember { mutableFloatStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }
    var triggered by remember { mutableStateOf(false) }

    val animatedOffset by animateFloatAsState(
        targetValue = rawOffsetPx,
        label = "slideOffset"
    )

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(60.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f))
            .border(2.dp, MaterialTheme.colorScheme.primary, CircleShape)
            .padding(trackPadding)
    ) {
        val maxDragPx = with(density) { (maxWidth - thumbSize).toPx().coerceAtLeast(1f) }
        val displayOffset = if (isDragging) rawOffsetPx else animatedOffset

        Text(
            text = "Slide right to confirm Taken",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.align(Alignment.Center)
        )

        Box(
            modifier = Modifier
                .offset { IntOffset(displayOffset.roundToInt(), 0) }
                .size(thumbSize)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary)
                .pointerInput(maxDragPx) {
                    detectHorizontalDragGestures(
                        onDragStart = { isDragging = true },
                        onHorizontalDrag = { _, dragAmount ->
                            if (!triggered) {
                                rawOffsetPx = (rawOffsetPx + dragAmount).coerceIn(0f, maxDragPx)
                                if (rawOffsetPx >= maxDragPx * 0.88f) {
                                    triggered = true
                                    isDragging = false
                                    onConfirmed()
                                }
                            }
                        },
                        onDragEnd = {
                            isDragging = false
                            if (!triggered) rawOffsetPx = 0f
                        },
                        onDragCancel = {
                            isDragging = false
                            if (!triggered) rawOffsetPx = 0f
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = "Slide to confirm",
                tint = MaterialTheme.colorScheme.onPrimary
            )
        }
    }
}
