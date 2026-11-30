package com.wellbe.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.wellbe.app.data.model.HabitFrequency
import com.wellbe.app.data.model.HabitStatus
import com.wellbe.app.ui.WellBeUiState
import com.wellbe.app.ui.WellBeViewModel
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HabitsScreen(
    uiState: WellBeUiState,
    viewModel: WellBeViewModel,
    modifier: Modifier = Modifier
) {
    var newTitle by remember { mutableStateOf("") }
    var newFrequency by remember { mutableStateOf(HabitFrequency.DAILY) }
    var newReminder by remember { mutableStateOf("") }

    val today = uiState.today
    val reduction = today.reduction
    val settings = uiState.persisted.reductionSettings
    var smokeTrigger by remember(reduction.smokingTrigger) { mutableStateOf(reduction.smokingTrigger) }
    var mastTrigger by remember(reduction.masturbationTrigger) { mutableStateOf(reduction.masturbationTrigger) }

    val activeHabits = uiState.persisted.habits.filterNot { it.isArchived }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(Modifier.height(8.dp))
            Text("Hedefler & Alışkanlıklar", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        }

        // Add habit / task
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Yeni görev veya alışkanlık", style = MaterialTheme.typography.titleSmall)
                    OutlinedTextField(
                        value = newTitle,
                        onValueChange = { newTitle = it },
                        label = { Text("Başlık (ör. 20 dk esneme)") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        HabitFrequency.entries.forEach { freq ->
                            FilterChip(
                                selected = newFrequency == freq,
                                onClick = { newFrequency = freq },
                                label = { Text(freq.labelTr) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = newReminder,
                        onValueChange = { newReminder = it },
                        label = { Text("Nazik hatırlatma saati (ör. 22:30, isteğe bağlı)") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    Button(
                        onClick = {
                            viewModel.addHabit(newTitle, newFrequency, newReminder)
                            newTitle = ""
                            newReminder = ""
                        },
                        enabled = newTitle.isNotBlank()
                    ) {
                        Text("Ekle")
                    }
                }
            }
        }

        items(activeHabits, key = { it.id }) { habit ->
            val status = today.taskStatuses[habit.id] ?: HabitStatus.NOT_DONE
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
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

        // Non-judgmental reduction goals section
        item {
            Spacer(Modifier.height(4.dp))
            Text("Azaltma hedefleri (özel alan)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(
                text = "Yargılamayan takip: İstek veya hedef dışı kayıt yaşam kalitesi puanından düşülmez ve seri sıfırlama cezası yoktur.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Smoking reduction card
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Sigara azaltma", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "${reduction.smokingCount ?: 0} / hedef ${settings.smokingTargetDaily}",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }

                    val avoidedToday = (settings.smokingBaselineDaily - (reduction.smokingCount ?: 0)).coerceAtLeast(0)
                    val pricePerStick = settings.cigarettePackPriceTry / settings.cigarettesPerPack.coerceAtLeast(1)
                    val savedTodayTry = (avoidedToday * pricePerStick).roundToInt()
                    Text(
                        text = "Bugün yaklaşık tasarruf: $savedTodayTry TL (baz: ${settings.smokingBaselineDaily} adet/gün)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { viewModel.logSmoking(-1) }) { Text("-1") }
                        Button(onClick = { viewModel.logSmoking(1) }) { Text("+1 kayıt") }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("İstek düzeyi:", style = MaterialTheme.typography.labelMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            (1..5).forEach { lvl ->
                                FilterChip(
                                    selected = reduction.smokingCravingLevel == lvl,
                                    onClick = { viewModel.logSmoking(0, cravingLevel = lvl) },
                                    label = { Text("$lvl") }
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = smokeTrigger,
                        onValueChange = {
                            smokeTrigger = it
                            viewModel.logSmoking(0, trigger = it)
                        },
                        label = { Text("Kısa tetikleyici notu (ör. kahve, stres)") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                }
            }
        }

        // Masturbation reduction card
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Mastürbasyon azaltma", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "Bugün: ${reduction.masturbationCount ?: 0} • Haftalık hedef: ≤${settings.masturbationWeeklyTarget}",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { viewModel.logMasturbation(-1) }) { Text("-1") }
                        Button(onClick = { viewModel.logMasturbation(1) }) { Text("+1 kayıt") }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("İstek düzeyi:", style = MaterialTheme.typography.labelMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            (1..5).forEach { lvl ->
                                FilterChip(
                                    selected = reduction.masturbationCravingLevel == lvl,
                                    onClick = { viewModel.logMasturbation(0, cravingLevel = lvl) },
                                    label = { Text("$lvl") }
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = mastTrigger,
                        onValueChange = {
                            mastTrigger = it
                            viewModel.logMasturbation(0, trigger = it)
                        },
                        label = { Text("Kısa tetikleyici notu (ör. geç saat, yalnızlık)") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                }
            }
        }

        // Privacy controls for sensitive records
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Hassas kayıt gizliliği", style = MaterialTheme.typography.titleSmall)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Widget'ta azaltma özetini göster", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        Switch(
                            checked = settings.showSensitiveInWidget,
                            onCheckedChange = { checked ->
                                viewModel.updateReductionSettings { it.copy(showSensitiveInWidget = checked) }
                            }
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Azaltma özetini Firestore'a eşitle", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        Switch(
                            checked = settings.syncSensitiveToCloud,
                            onCheckedChange = { checked ->
                                viewModel.updateReductionSettings { it.copy(syncSensitiveToCloud = checked) }
                            }
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
