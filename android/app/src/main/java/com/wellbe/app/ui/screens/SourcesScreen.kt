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
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.wellbe.app.data.health.HealthConnectAvailability
import com.wellbe.app.ui.WellBeUiState
import com.wellbe.app.ui.WellBeViewModel
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun SourcesScreen(
    uiState: WellBeUiState,
    viewModel: WellBeViewModel,
    onRequestHealthPermissions: (Boolean) -> Unit,
    onOpenUsageAccessSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val inspection = uiState.healthInspection
    val usage = uiState.phoneUsage
    val digitalSettings = uiState.persisted.digitalSettings
    val cloud = uiState.cloudStatus

    var socialInput by remember(digitalSettings.socialPackages) {
        mutableStateOf(digitalSettings.socialPackages.joinToString(", "))
    }
    var excludedInput by remember(digitalSettings.excludedPackages) {
        mutableStateOf(digitalSettings.excludedPackages.joinToString(", "))
    }
    var emailInput by remember { mutableStateOf("") }
    var passwordInput by remember { mutableStateOf("") }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(Modifier.height(8.dp))
            Text("Kaynaklar & İzinler", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
            Text(
                text = "Sağlık ve kullanım verileri yalnızca izin verildiğinde ve kaynak doğrulandığında gösterilir. Tıbbi tanı veya öneri sunulmaz.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // 1. Health Connect (Redmi Watch 5 -> Mi Fitness -> Health Connect -> WellBe)
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Health Connect (Redmi Watch 5 / Mi Fitness)", style = MaterialTheme.typography.titleSmall)
                    val availText = inspection?.availability?.labelTr ?: "Denetleniyor..."
                    Text("Durum: $availText", style = MaterialTheme.typography.bodySmall)
                    Text(
                        text = "Kaynak önceliği: Mi Fitness (com.xiaomi.wearable) • Çift sayım önlenir.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    uiState.today.health.lastSyncedEpochMs?.let { ts ->
                        Text(
                            text = "Son denetim: ${formatTime(ts)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onRequestHealthPermissions(false) },
                            enabled = inspection?.availability == HealthConnectAvailability.AVAILABLE
                        ) {
                            Text("Health Connect İzinleri")
                        }
                        OutlinedButton(onClick = { viewModel.refreshPlatformSources() }) {
                            Text("Yenile")
                        }
                    }

                    if (inspection?.backgroundReadSupported == true) {
                        OutlinedButton(onClick = { onRequestHealthPermissions(true) }) {
                            Text(
                                if (inspection.backgroundReadGranted) "Arka plan okuma: Açık"
                                else "Arka plan okuma izni iste"
                            )
                        }
                    } else {
                        Text(
                            text = "Arka plan okuma: Bu cihaz/Health Connect sürümünde desteklenmiyor veya doğrulanmadı.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    HorizontalDivider()

                    val probes = inspection?.summary?.probes.orEmpty()
                    if (probes.isEmpty()) {
                        Text("Henüz kayıt türü denetlenmedi.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        probes.forEach { probe ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${probe.titleTr} • ${if (probe.permissionGranted) "İzin var" else "İzin yok"}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        text = probe.summaryText,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = "${probe.recordCount} kayıt",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. Android UsageStatsManager
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Telefon Kullanım Takibi (UsageStatsManager)", style = MaterialTheme.typography.titleSmall)
                    val permText = when {
                        digitalSettings.paused -> "Duraklatıldı"
                        usage?.permissionGranted == true -> "Kullanım Erişimi: Açık (${usage.totalActiveMinutes ?: 0} dk)"
                        else -> "Kullanım Erişimi: İzin verilmedi"
                    }
                    Text(permText, style = MaterialTheme.typography.bodySmall)

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Button(onClick = onOpenUsageAccessSettings) {
                            Text("Kullanım Erişimi Ayarı")
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Duraklat", style = MaterialTheme.typography.labelMedium)
                            Switch(
                                checked = digitalSettings.paused,
                                onCheckedChange = { viewModel.toggleDigitalTrackingPaused(it) }
                            )
                        }
                    }

                    if (!usage?.topApps.isNullOrEmpty()) {
                        Text("Bugün öne çıkan uygulamalar:", style = MaterialTheme.typography.labelMedium)
                        usage!!.topApps.take(5).forEach { app ->
                            Text(
                                text = "• ${app.label}: ${app.minutes} dk${if (app.isSocial) " (Sosyal)" else ""}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }

                    OutlinedTextField(
                        value = socialInput,
                        onValueChange = { socialInput = it },
                        label = { Text("Sosyal medya paketleri (virgülle)") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = excludedInput,
                        onValueChange = { excludedInput = it },
                        label = { Text("Hariç tutulan paketler (virgülle)") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    OutlinedButton(onClick = {
                        viewModel.updateSocialPackages(socialInput)
                        viewModel.updateExcludedPackages(excludedInput)
                    }) {
                        Text("Listeleri kaydet")
                    }
                }
            }
        }

        // 3. Firebase Auth & UID-locked Firestore sync transparency
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Bulut Eşitleme (Firebase • UID Kilitli)", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = if (cloud.firebaseConfigured) {
                            cloud.signedInEmail?.let { "Oturum açık: $it" } ?: "Oturum kapalı (yerel mod)"
                        } else {
                            "Yerel mod: android/app/google-services.json dosyası repoda tutulmaz; eklendiğinde aktif olur."
                        },
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = "Son durum: ${cloud.lastSyncMessage}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Text(
                        text = "Buluta yazılan alanlar: günlük puan özeti, check-in (ruh/enerji/not), günlük sağlık özet sayıları, görev durumları, toplam ekran & sosyal dakika.\n" +
                            "Buluta ASLA yazılmayanlar: tam URL, sayfa/pencere başlığı, ham sensör örnekleri, dakikalık olay akışı.\n" +
                            "Hassas azaltma kayıtları: ${if (uiState.persisted.reductionSettings.syncSensitiveToCloud) "Kullanıcı izniyle açık" else "Kapalı (yalnızca bu cihazda)"}.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (cloud.firebaseConfigured) {
                        if (cloud.signedInUid == null) {
                            OutlinedTextField(
                                value = emailInput,
                                onValueChange = { emailInput = it },
                                label = { Text("E-posta") },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true
                            )
                            OutlinedTextField(
                                value = passwordInput,
                                onValueChange = { passwordInput = it },
                                label = { Text("Parola") },
                                visualTransformation = PasswordVisualTransformation(),
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true
                            )
                            Button(onClick = { viewModel.signInFirebase(emailInput, passwordInput) }) {
                                Text("Giriş yap")
                            }
                        } else {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { viewModel.syncToCloudNow() }) {
                                    Text("Şimdi eşitle")
                                }
                                OutlinedButton(onClick = { viewModel.signOutFirebase() }) {
                                    Text("Çıkış yap")
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

private fun formatTime(epochMs: Long): String {
    return DateTimeFormatter.ofPattern("HH:mm:ss")
        .withZone(ZoneId.systemDefault())
        .format(Instant.ofEpochMilli(epochMs))
}
