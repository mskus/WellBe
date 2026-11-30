package com.wellbe.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.automirrored.outlined.DirectionsWalk
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Mood
import androidx.compose.material.icons.outlined.MoodBad
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SentimentDissatisfied
import androidx.compose.material.icons.outlined.SentimentNeutral
import androidx.compose.material.icons.outlined.SentimentSatisfied
import androidx.compose.material.icons.outlined.SentimentVerySatisfied
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.wellbe.app.data.model.DataVerificationStatus
import com.wellbe.app.data.model.HabitStatus
import com.wellbe.app.data.model.WellBeScoreCalculator
import com.wellbe.app.ui.WellBeUiState
import com.wellbe.app.ui.WellBeViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TodayScreen(
    uiState: WellBeUiState,
    viewModel: WellBeViewModel,
    onOpenSources: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showBreakdown by remember { mutableStateOf(false) }
    var showManualHealth by remember { mutableStateOf(false) }
    var sleepHoursInput by remember { mutableStateOf("") }
    var stepsInput by remember { mutableStateOf("") }
    var exerciseInput by remember { mutableStateOf("") }
    var noteInput by remember(uiState.today.checkIn.note) { mutableStateOf(uiState.today.checkIn.note) }

    val breakdown = uiState.scoreBreakdown
    val today = uiState.today
    val activeHabits = uiState.persisted.habits.filterNot { it.isArchived }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("WellBe", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                    Text(today.date, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Row {
                    IconButton(onClick = { viewModel.refreshPlatformSources() }) {
                        Icon(Icons.Outlined.Refresh, contentDescription = "Verileri yenile")
                    }
                    IconButton(onClick = { showBreakdown = !showBreakdown }) {
                        Icon(Icons.Outlined.Info, contentDescription = "Puan açıklaması")
                    }
                }
            }
        }

        // Daily quality score ring
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    val score = breakdown.totalScore
                    val progress = (score ?: 0) / 100f
                    val primaryColor = MaterialTheme.colorScheme.primary
                    val trackColor = MaterialTheme.colorScheme.surfaceVariant

                    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(136.dp)) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            drawArc(
                                color = trackColor,
                                startAngle = -90f,
                                sweepAngle = 360f,
                                useCenter = false,
                                style = Stroke(width = 12.dp.toPx(), cap = StrokeCap.Round)
                            )
                            if (score != null) {
                                drawArc(
                                    color = primaryColor,
                                    startAngle = -90f,
                                    sweepAngle = 360f * progress,
                                    useCenter = false,
                                    style = Stroke(width = 12.dp.toPx(), cap = StrokeCap.Round)
                                )
                            }
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = score?.toString() ?: "—",
                                style = MaterialTheme.typography.headlineLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (score != null) "/ 100" else "Veri bekleniyor",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    if (breakdown.missingDomains.isNotEmpty()) {
                        Text(
                            text = "Eksik kaynak (${breakdown.missingDomains.joinToString(", ") { it.labelTr }}) sıfır sayılmadı.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Text(
                            text = "Tüm alanlar puan hesabına dahil edildi.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    TextButton(onClick = { showBreakdown = !showBreakdown }) {
                        Text(if (showBreakdown) "Hesap ayrıntısını gizle" else "Puan nasıl hesaplandı?")
                    }

                    if (showBreakdown) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            breakdown.details.forEach { detail ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${detail.domain.labelTr} (%${detail.weightPercent}) • ${detail.status.labelTr}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Medium
                                        )
                                        Text(
                                            text = detail.explanation,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = detail.score?.toString() ?: "Eksik",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Core 4 daily metrics (Sleep, Movement, Tasks, Digital Balance)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricMiniCard(
                    icon = Icons.Outlined.Bedtime,
                    title = "Uyku",
                    value = today.health.sleepMinutes?.let { "${it / 60}s ${it % 60}dk" } ?: "Eksik",
                    sourceTag = if (today.health.sleepMinutes != null) today.health.verificationStatus.labelTr else "İzin / manuel",
                    onClick = { showManualHealth = !showManualHealth },
                    modifier = Modifier.weight(1f)
                )
                MetricMiniCard(
                    icon = Icons.AutoMirrored.Outlined.DirectionsWalk,
                    title = "Hareket",
                    value = today.health.steps?.let { "$it adım" }
                        ?: today.health.exerciseMinutes?.let { "$it dk" }
                        ?: "Eksik",
                    sourceTag = if (today.health.steps != null || today.health.exerciseMinutes != null) {
                        today.health.verificationStatus.labelTr
                    } else "İzin / manuel",
                    onClick = { showManualHealth = !showManualHealth },
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val completedCount = activeHabits.count { today.taskStatuses[it.id] == HabitStatus.COMPLETED }
                MetricMiniCard(
                    icon = Icons.Outlined.CheckCircle,
                    title = "Görevler",
                    value = "$completedCount / ${activeHabits.size}",
                    sourceTag = "Günlük rutin",
                    onClick = {},
                    modifier = Modifier.weight(1f)
                )
                val androidMin = today.digitalBalance.androidActiveMinutes
                val macMin = today.digitalBalance.macActiveMinutes
                val digitalValue = when {
                    androidMin != null && macMin != null -> "${androidMin + macMin} dk"
                    androidMin != null -> "$androidMin dk"
                    macMin != null -> "Mac $macMin dk"
                    else -> "İzin gerekli"
                }
                val digitalTag = when {
                    androidMin != null && macMin != null -> "Tel ${androidMin}dk • Mac ${macMin}dk"
                    macMin != null -> "Mac eşitlendi"
                    else -> today.digitalBalance.androidStatus.labelTr
                }
                MetricMiniCard(
                    icon = Icons.Outlined.PhoneAndroid,
                    title = "Dijital Denge",
                    value = digitalValue,
                    sourceTag = digitalTag,
                    onClick = onOpenSources,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Gentle social media threshold alert (non-judgmental)
        val socialMin = today.digitalBalance.androidSocialMinutes
        val socialLimit = uiState.persisted.routineGoals.socialMediaDailyLimitMinutes
        if (socialMin != null && socialMin >= (socialLimit * 0.8).toInt()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                ) {
                    Text(
                        text = "Sosyal medya süresi günlük hedefe yaklaştı ($socialMin / $socialLimit dk). Kısa bir mola iyi gelebilir.",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }

        // Optional manual health entry when Health Connect has no records
        if (showManualHealth) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Manuel sağlık girişi", style = MaterialTheme.typography.titleSmall)
                        }
                        Text(
                            "Health Connect verisi yoksa manuel girebilirsin; kaynak 'Manuel' olarak işaretlenir.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = sleepHoursInput,
                                onValueChange = { sleepHoursInput = it },
                                label = { Text("Uyku (saat)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f),
                                singleLine = true
                            )
                            OutlinedTextField(
                                value = stepsInput,
                                onValueChange = { stepsInput = it },
                                label = { Text("Adım") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f),
                                singleLine = true
                            )
                            OutlinedTextField(
                                value = exerciseInput,
                                onValueChange = { exerciseInput = it },
                                label = { Text("Spor (dk)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f),
                                singleLine = true
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = {
                                val sleepMin = sleepHoursInput.replace(',', '.').toDoubleOrNull()?.let { (it * 60).toInt() }
                                val steps = stepsInput.toLongOrNull()
                                val ex = exerciseInput.toIntOrNull()
                                viewModel.saveManualHealthEntry(sleepMin, steps, ex)
                                showManualHealth = false
                            }) {
                                Text("Kaydet")
                            }
                            OutlinedButton(onClick = { showManualHealth = false }) {
                                Text("Kapat")
                            }
                        }
                    }
                }
            }
        }

        // One-tap supportive mood check-in
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Mood, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Ruh hâli check-in", style = MaterialTheme.typography.titleSmall)
                    }

                    val moodOptions = listOf(
                        Triple(1, "Zorlu", Icons.Outlined.MoodBad),
                        Triple(2, "Düşük", Icons.Outlined.SentimentDissatisfied),
                        Triple(3, "Dengeli", Icons.Outlined.SentimentNeutral),
                        Triple(4, "İyi", Icons.Outlined.SentimentSatisfied),
                        Triple(5, "Canlı", Icons.Outlined.SentimentVerySatisfied)
                    )

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        moodOptions.forEach { (level, label, icon) ->
                            FilterChip(
                                selected = today.checkIn.moodLevel == level,
                                onClick = { viewModel.updateCheckIn(moodLevel = level) },
                                leadingIcon = { Icon(icon, contentDescription = label, modifier = Modifier.size(18.dp)) },
                                label = { Text(label) }
                            )
                        }
                    }

                    if (today.checkIn.moodLevel != null && today.checkIn.moodLevel <= 2) {
                        Text(
                            text = "Zor bir gün normaldir; kayıt tutmak bile kendin için iyi bir adım.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    // Energy & Sleep quality quick selectors
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Enerji:", style = MaterialTheme.typography.labelMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            (1..5).forEach { lvl ->
                                FilterChip(
                                    selected = today.checkIn.energyLevel == lvl,
                                    onClick = { viewModel.updateCheckIn(energyLevel = lvl) },
                                    label = { Text("$lvl") }
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Uyku hissi:", style = MaterialTheme.typography.labelMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            (1..5).forEach { lvl ->
                                FilterChip(
                                    selected = today.checkIn.sleepQualityLevel == lvl,
                                    onClick = { viewModel.updateCheckIn(sleepQualityLevel = lvl) },
                                    label = { Text("$lvl") }
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = noteInput,
                        onValueChange = {
                            noteInput = it
                            viewModel.updateCheckIn(note = it)
                        },
                        label = { Text("Kısa not (isteğe bağlı)") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                }
            }
        }

        // Daily habits/tasks quick list
        item {
            Text(
                text = "Bugünün görevleri",
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        items(activeHabits, key = { it.id }) { habit ->
            val status = today.taskStatuses[habit.id] ?: HabitStatus.NOT_DONE
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { viewModel.cycleHabitStatus(habit.id) }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(habit.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        Text(
                            text = listOfNotNull(habit.frequency.labelTr, habit.reminderTime).joinToString(" • "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    AssistChip(
                        onClick = { viewModel.cycleHabitStatus(habit.id) },
                        label = { Text(status.labelTr) }
                    )
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun MetricMiniCard(
    icon: ImageVector,
    title: String,
    value: String,
    sourceTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = title, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(6.dp))
                Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(sourceTag, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
