package com.wellbe.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.wellbe.app.data.model.HabitStatus
import com.wellbe.app.data.model.ScoreWeights
import com.wellbe.app.data.model.WellBeScoreCalculator
import com.wellbe.app.ui.WellBeUiState
import com.wellbe.app.ui.WellBeViewModel
import java.time.LocalDate
import kotlin.math.roundToInt

@Composable
fun TrendsScreen(
    uiState: WellBeUiState,
    viewModel: WellBeViewModel,
    modifier: Modifier = Modifier
) {
    var rangeDays by remember { mutableIntStateOf(7) }
    val todayDate = LocalDate.now()
    val dates = (0 until rangeDays).map { todayDate.minusDays(it.toLong()).toString() }
    val summaries = dates.mapNotNull { uiState.persisted.summaries[it] }
    val weights = uiState.persisted.scoreWeights

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(Modifier.height(8.dp))
            Text("Trendler", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = rangeDays == 7,
                    onClick = { rangeDays = 7 },
                    label = { Text("7 Gün") }
                )
                FilterChip(
                    selected = rangeDays == 30,
                    onClick = { rangeDays = 30 },
                    label = { Text("30 Gün") }
                )
            }
        }

        item {
            Text(
                text = "Not: Metrikler birlikte incelenebilir; birlikte görünüm neden-sonuç ilişkisi kurmaz.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (summaries.isEmpty()) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Seçilen aralıkta henüz kayıtlı gün yok. Bugün ekranından ilk check-in'i ekleyebilir veya Kaynaklar'dan verileri okuyabilirsin.",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        } else {
            items(summaries, key = { it.date }) { day ->
                val bd = WellBeScoreCalculator.calculate(
                    summary = day,
                    habits = uiState.persisted.habits,
                    weights = weights,
                    goals = uiState.persisted.routineGoals
                )
                val doneTasks = day.taskStatuses.values.count { it == HabitStatus.COMPLETED }
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(day.date, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium)
                            Text(
                                text = bd.totalScore?.let { "Puan: $it / 100" } ?: "Puan: Eksik",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                        if (bd.totalScore != null) {
                            LinearProgressIndicator(
                                progress = { bd.totalScore / 100f },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        val sleepTxt = day.health.sleepMinutes?.let { "${it / 60}s ${it % 60}dk" } ?: "—"
                        val stepTxt = day.health.steps?.toString() ?: "—"
                        val moodTxt = day.checkIn.moodLevel?.let { WellBeScoreCalculator.moodLabelTr(it) } ?: "—"
                        val screenTxt = day.digitalBalance.androidActiveMinutes?.let { "${it}dk" } ?: "—"
                        Text(
                            text = "Uyku: $sleepTxt • Adım: $stepTxt • Görev: $doneTasks • Ruh: $moodTxt • Ekran: $screenTxt",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Customizable score weights
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Puan ağırlıkları", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "Alan ağırlıklarını kendine göre ayarlayabilirsin. Eksik alanlar her zaman dışarıda bırakılır.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    WeightSliderRow("Ruh hâli", weights.mood) {
                        viewModel.updateScoreWeights(weights.copy(mood = it))
                    }
                    WeightSliderRow("Uyku", weights.sleep) {
                        viewModel.updateScoreWeights(weights.copy(sleep = it))
                    }
                    WeightSliderRow("Hareket", weights.movement) {
                        viewModel.updateScoreWeights(weights.copy(movement = it))
                    }
                    WeightSliderRow("Görevler", weights.tasks) {
                        viewModel.updateScoreWeights(weights.copy(tasks = it))
                    }
                    WeightSliderRow("Dijital denge", weights.digitalBalance) {
                        viewModel.updateScoreWeights(weights.copy(digitalBalance = it))
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun WeightSliderRow(
    label: String,
    value: Int,
    onValueChange: (Int) -> Unit
) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelMedium)
            Text("%$value", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        }
        Slider(
            value = value.toFloat(),
            onValueChange = { onValueChange(it.roundToInt()) },
            valueRange = 0f..50f,
            steps = 9
        )
    }
}
