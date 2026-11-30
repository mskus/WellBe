package com.wellbe.app.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.wellbe.app.MainActivity
import com.wellbe.app.data.local.LocalWellBeStore
import com.wellbe.app.data.model.WellBeScoreCalculator
import java.time.LocalDate

private val MOOD_LEVEL_KEY = ActionParameters.Key<Int>("mood_level")

class QuickMoodWidgetAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val mood = parameters[MOOD_LEVEL_KEY] ?: return
        val store = LocalWellBeStore(context)
        val state = store.load()
        val todayKey = LocalDate.now().toString()
        val current = store.todaySummary(state)
        val updated = current.copy(
            checkIn = current.checkIn.copy(
                moodLevel = mood,
                recordedAtEpochMs = System.currentTimeMillis()
            ),
            updatedAtEpochMs = System.currentTimeMillis(),
            pendingCloudSync = true
        )
        store.save(state.copy(summaries = state.summaries + (todayKey to updated)))
        WellBeGlanceWidget().update(context, glanceId)
    }
}

class WellBeGlanceWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val store = LocalWellBeStore(context)
        val state = store.load()
        val today = store.todaySummary(state)
        val breakdown = WellBeScoreCalculator.calculate(
            summary = today,
            habits = state.habits,
            weights = state.scoreWeights,
            goals = state.routineGoals
        )

        provideContent {
            GlanceTheme {
                WidgetContent(
                    score = breakdown.totalScore,
                    missingCount = breakdown.missingDomains.size,
                    steps = today.health.steps,
                    sleepMin = today.health.sleepMinutes,
                    activePhoneMin = today.digitalBalance.androidActiveMinutes,
                    currentMood = today.checkIn.moodLevel,
                    showSensitive = state.reductionSettings.showSensitiveInWidget,
                    smokingCount = today.reduction.smokingCount,
                    smokingTarget = state.reductionSettings.smokingTargetDaily
                )
            }
        }
    }

    @Composable
    private fun WidgetContent(
        score: Int?,
        missingCount: Int,
        steps: Long?,
        sleepMin: Int?,
        activePhoneMin: Int?,
        currentMood: Int?,
        showSensitive: Boolean,
        smokingCount: Int?,
        smokingTarget: Int
    ) {
        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(GlanceTheme.colors.widgetBackground)
                .padding(12.dp)
                .clickable(actionStartActivity<MainActivity>()),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = GlanceModifier.defaultWeight()) {
                    Text(
                        text = "WellBe",
                        style = TextStyle(
                            color = GlanceTheme.colors.onSurfaceVariant,
                            fontSize = 11.sp
                        )
                    )
                    Text(
                        text = score?.let { "$it / 100" } ?: "Veri bekleniyor",
                        style = TextStyle(
                            color = GlanceTheme.colors.onSurface,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    if (missingCount > 0) {
                        Text(
                            text = "$missingCount kaynak eksik",
                            style = TextStyle(
                                color = GlanceTheme.colors.onSurfaceVariant,
                                fontSize = 10.sp
                            )
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "Uyku: ${sleepMin?.let { "${it / 60}s ${it % 60}dk" } ?: "—"}",
                        style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 11.sp)
                    )
                    Text(
                        text = "Adım: ${steps?.toString() ?: "—"}",
                        style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 11.sp)
                    )
                    Text(
                        text = "Ekran: ${activePhoneMin?.let { "${it}dk" } ?: "—"}",
                        style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 11.sp)
                    )
                }
            }

            Spacer(modifier = GlanceModifier.height(8.dp))

            // One-tap supportive mood check-in
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Ruh hâli:",
                    style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 11.sp)
                )
                Spacer(modifier = GlanceModifier.width(6.dp))
                val quickMoods = listOf(1 to "Zor", 3 to "Dengeli", 5 to "Canlı")
                quickMoods.forEach { (level, label) ->
                    val selected = currentMood == level
                    Text(
                        text = if (selected) "[$label]" else label,
                        modifier = GlanceModifier
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                            .cornerRadius(8.dp)
                            .background(
                                if (selected) GlanceTheme.colors.primaryContainer
                                else GlanceTheme.colors.secondaryContainer
                            )
                            .clickable(
                                actionRunCallback<QuickMoodWidgetAction>(
                                    actionParametersOf(MOOD_LEVEL_KEY to level)
                                )
                            ),
                        style = TextStyle(
                            color = GlanceTheme.colors.onSecondaryContainer,
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                        )
                    )
                    Spacer(modifier = GlanceModifier.width(4.dp))
                }
            }

            // Sensitive reduction info is hidden by default unless user explicitly opts in
            if (showSensitive) {
                Spacer(modifier = GlanceModifier.height(4.dp))
                Text(
                    text = "Azaltma hedefi: ${smokingCount ?: 0} / $smokingTarget",
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurfaceVariant,
                        fontSize = 10.sp
                    )
                )
            }
        }
    }
}
