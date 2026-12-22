package com.example.ui.screens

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.border
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.font.FontWeight
import com.example.data.model.TerminalSettings
import com.example.ui.TerminalUiState
import com.example.ui.components.TerminalBadge
import com.example.ui.components.TuiFrame
import com.example.ui.theme.AmberBright
import com.example.ui.theme.AmberMuted
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.JetBrainsLatinMono
import com.example.ui.theme.SignalOk
import com.example.ui.theme.SignalStress
import com.example.update.AppReleaseInfo
import com.example.update.UpdateStatus

@Composable
fun SettingsDialog(
    state: TerminalUiState,
    updateStatus: UpdateStatus,
    onSaveGithubRepo: (String) -> Unit,
    onCheckUpdates: (String) -> Unit,
    onCheckAi: () -> Unit,
    onDownloadUpdate: (String) -> Unit,
    onOpenReleasesPage: (String) -> Unit,
    onUpdateSettings: ((TerminalSettings) -> TerminalSettings) -> Unit,
    onToggleHoldOrder: () -> Unit,
    onToggleAutoContracts: () -> Unit,
    onCycleFontScale: () -> Unit,
    onDismiss: () -> Unit
) {
    val s = state.settings
    val holdOn = state.baseState?.holdOrderEnabled ?: false
    val autoContracts = state.baseState?.autoContractsEnabled ?: true

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background.copy(alpha = 0.96f),
            contentColor = AmberPrimary
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                TuiFrame(title = "НАСТРОЙКИ ТЕРМИНАЛА // ГЕЛИОС-09") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("settings_back_button")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Назад",
                                tint = AmberBright
                            )
                            Text(" НАЗАД В ТЕРМИНАЛ", color = AmberBright, style = MaterialTheme.typography.labelLarge)
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                        Text("АВТОНОМНОСТЬ ОТРЯДА", style = MaterialTheme.typography.labelMedium, color = AmberBright)
                        ToggleRow(
                            label = "Стоп-приказ: ждать меня",
                            checked = holdOn,
                            onCheckedChange = { onToggleHoldOrder() }
                        )
                        ToggleRow(
                            label = "Сами берут заказы (нужны CR)",
                            checked = autoContracts,
                            onCheckedChange = { onToggleAutoContracts() }
                        )

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                        Text("ВИЗУАЛ И ОТКЛИК", style = MaterialTheme.typography.labelMedium, color = AmberBright)
                        ToggleRow("CRT-сканлайны", s.crtScanlines) { v ->
                            onUpdateSettings { it.copy(crtScanlines = v) }
                        }
                        ToggleRow("Мерцание фосфора", s.crtFlicker) { v ->
                            onUpdateSettings { it.copy(crtFlicker = v) }
                        }
                        ToggleRow("Звуки рации и помех", s.soundEnabled) { v ->
                            onUpdateSettings { it.copy(soundEnabled = v) }
                        }
                        ToggleRow("Тактильный виброотклик", s.hapticsEnabled) { v ->
                            onUpdateSettings { it.copy(hapticsEnabled = v) }
                        }
                        ToggleRow("Уведомления вызовов", s.notificationsEnabled) { v ->
                            onUpdateSettings { it.copy(notificationsEnabled = v) }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Плотность шрифта", style = MaterialTheme.typography.bodyMedium, color = AmberPrimary)
                            OutlinedButton(
                                onClick = onCycleFontScale,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("font_scale_button")
                            ) {
                                Text(s.fontScaleMode.label, style = MaterialTheme.typography.labelLarge, color = AmberBright)
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                        Text("КАНАЛ GEMINI AI", style = MaterialTheme.typography.labelMedium, color = AmberBright)
                        Text(
                            text = "${state.aiStatus.label}\n" + (state.aiErrorDetail
                                ?: "Канал работает автоматически через Firebase AI Logic. Нажмите кнопку ниже, чтобы проверить соединение."),
                            style = MaterialTheme.typography.bodySmall,
                            color = AmberMuted
                        )
                        OutlinedButton(
                            onClick = onCheckAi,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("check_ai_button")
                        ) {
                            Text("ПРОВЕРИТЬ СВЯЗЬ С AI", style = MaterialTheme.typography.labelSmall, color = SignalOk)
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                        VersionAndUpdatesSection(
                            savedRepo = s.githubRepo,
                            status = updateStatus,
                            onSaveRepo = onSaveGithubRepo,
                            onCheckUpdates = onCheckUpdates,
                            onDownloadUpdate = onDownloadUpdate,
                            onOpenReleasesPage = onOpenReleasesPage
                        )
                        Spacer(Modifier.height(4.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun ToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .background(MaterialTheme.colorScheme.surface),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = AmberPrimary,
            modifier = Modifier.weight(1f).padding(end = 8.dp)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = MaterialTheme.colorScheme.primary,
                uncheckedThumbColor = AmberMuted,
                uncheckedTrackColor = MaterialTheme.colorScheme.surfaceVariant
            )
        )
    }
}

@Composable
private fun VersionAndUpdatesSection(
    savedRepo: String,
    status: UpdateStatus,
    onSaveRepo: (String) -> Unit,
    onCheckUpdates: (String) -> Unit,
    onDownloadUpdate: (String) -> Unit,
    onOpenReleasesPage: (String) -> Unit
) {
    var repoInput by remember(savedRepo) { mutableStateOf(savedRepo) }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("ВЕРСИЯ И ПАТЧИ", style = MaterialTheme.typography.labelMedium, color = AmberBright)
            TerminalBadge(text = AppReleaseInfo.CHANNEL_LABEL, color = SignalOk)
        }
        Text(
            text = "v${AppReleaseInfo.versionName} (сборка ${AppReleaseInfo.versionCode})",
            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsLatinMono, fontWeight = FontWeight.Bold),
            color = AmberPrimary
        )
        Text(
            text = "Пакет: ${AppReleaseInfo.applicationId}",
            style = MaterialTheme.typography.labelSmall,
            color = AmberMuted
        )

        Text(
            text = "Откройте ваш проект на GitHub в браузере и скопируйте ссылку целиком или часть вида логин/FREQ-09. Репозиторий должен быть публичным (Public).",
            style = MaterialTheme.typography.bodySmall,
            color = AmberMuted
        )

        OutlinedTextField(
            value = repoInput,
            onValueChange = { if (it.length <= 120) repoInput = it },
            singleLine = true,
            label = { Text("Ссылка или логин/FREQ-09", color = AmberMuted) },
            placeholder = { Text("например: ваш_логин/FREQ-09", color = AmberMuted) },
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = AmberBright,
                unfocusedTextColor = AmberPrimary,
                focusedBorderColor = AmberBright,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline
            ),
            modifier = Modifier.fillMaxWidth().testTag("github_repo_input")
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = { onSaveRepo(repoInput) },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("save_github_repo_button")
            ) {
                Text("СОХРАНИТЬ РЕПО", style = MaterialTheme.typography.labelSmall, color = AmberBright)
            }
            OutlinedButton(
                onClick = { onCheckUpdates(repoInput) },
                enabled = status !is UpdateStatus.Checking,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("check_updates_button")
            ) {
                Text("ПРОВЕРИТЬ", style = MaterialTheme.typography.labelSmall, color = SignalOk)
            }
        }

        val (statusText, statusColor) = when (status) {
            UpdateStatus.Idle -> "Нажмите «ПРОВЕРИТЬ», чтобы узнать о новом патче." to AmberMuted
            UpdateStatus.NeedsRepoSetup -> "Укажите публичный GitHub репозиторий (логин/репо) выше и нажмите «ПРОВЕРИТЬ»." to SignalStress
            UpdateStatus.Checking -> "Проверка релизов на GitHub..." to AmberBright
            is UpdateStatus.UpToDate -> "У вас v${AppReleaseInfo.versionName} (на GitHub сейчас: v${status.remoteVersion}, проверено в ${status.checkedAt}). Если вы недавно обновили игру здесь, отправьте код в GitHub и дождитесь зелёной галочки в Actions (2–4 мин), затем нажмите «ПРОВЕРИТЬ»." to SignalOk
            is UpdateStatus.UpdateAvailable -> "Доступен патч v${status.version}!\n${status.notes}" to SignalOk
            is UpdateStatus.Error -> status.message to SignalStress
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, statusColor.copy(alpha = 0.65f))
                .background(MaterialTheme.colorScheme.surface)
                .padding(8.dp)
        ) {
            Text(statusText, style = MaterialTheme.typography.labelSmall, color = statusColor)
        }

        if (status is UpdateStatus.UpdateAvailable) {
            Button(
                onClick = { onDownloadUpdate(status.downloadUrl) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("download_patch_button")
            ) {
                Text(
                    if (status.isDirectApk) "СКАЧАТЬ ПАТЧ v${status.version} (.APK)" else "ОТКРЫТЬ РЕЛИЗ v${status.version}",
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }

        OutlinedButton(
            onClick = { onOpenReleasesPage(repoInput) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("open_releases_button")
        ) {
            Text("ОТКРЫТЬ РЕЛИЗЫ НА GITHUB", style = MaterialTheme.typography.labelSmall, color = AmberMuted)
        }

        Spacer(Modifier.height(4.dp))
        Text("ИСТОРИЯ ПАТЧЕЙ", style = MaterialTheme.typography.labelMedium, color = AmberBright)
        AppReleaseInfo.PATCH_NOTES.forEach { entry ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outline)
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(7.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "v${entry.version} (build ${entry.buildCode}) — ${entry.date}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsLatinMono),
                    color = AmberBright
                )
                Text(entry.summary, style = MaterialTheme.typography.bodySmall, color = AmberMuted)
            }
        }
    }
}

