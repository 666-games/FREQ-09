package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.model.ContractCatalog
import com.example.data.model.ContractTier
import com.example.data.model.PmcTier
import com.example.data.model.ScreenTab
import com.example.ui.TerminalUiState
import com.example.ui.TerminalViewModel
import com.example.ui.components.CrtOverlay
import com.example.ui.screens.AwayRecapDialog
import com.example.ui.screens.ContractsScreen
import com.example.ui.screens.IntroSplashOverlay
import com.example.ui.screens.OperativeDossierDialog
import com.example.ui.screens.RadioScreen
import com.example.ui.screens.RosterScreen
import com.example.ui.screens.SettingsDialog
import com.example.ui.screens.SquadScreen
import com.example.ui.screens.SupplyScreen
import com.example.ui.theme.AmberBright
import com.example.ui.theme.FreqNineTheme
import com.example.ui.theme.SignalOk
import com.example.update.GitHubUpdateManager
import com.example.update.UpdateStatus
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()

        setContent {
            val vm: TerminalViewModel = viewModel()
            val state by vm.uiState.collectAsStateWithLifecycle()

            RequestNotificationsOnce()

            FreqNineTheme(fontScaleFactor = state.settings.fontScaleMode.factor) {
                var showIntro by rememberSaveable { mutableStateOf(true) }
                Box(modifier = Modifier.fillMaxSize()) {
                    TerminalAppShell(state = state, vm = vm)
                    if (showIntro) {
                        IntroSplashOverlay(onFinished = { showIntro = false })
                    }
                }
            }
        }
    }
}

@Composable
private fun RequestNotificationsOnce() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val ctx = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}

@Composable
private fun TerminalAppShell(state: TerminalUiState, vm: TerminalViewModel) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val updateManager = remember { GitHubUpdateManager() }
    val updateStatus by updateManager.status.collectAsStateWithLifecycle()

    LaunchedEffect(state.settings.githubRepo) {
        if (state.settings.githubRepo.isNotBlank()) {
            updateManager.checkForUpdates(state.settings.githubRepo, userInitiated = false)
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        vm.markSeenNow()
    }

    LaunchedEffect(state.toastMessage) {
        val msg = state.toastMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        vm.clearToast()
    }

    BackHandler(enabled = state.showSettings || state.selectedDossierId != null || state.selectedTab != ScreenTab.RADIO) {
        vm.goBack()
    }

    val base = state.baseState
    val pmcTier = PmcTier.forRep(base?.reputation ?: 0)
    val seenIds = base?.seenContracts() ?: emptySet()
    val unseenContractsCount = remember(base?.reputation, base?.rareContractUnlockedId, base?.seenContractIdsCsv) {
        ContractCatalog.ALL.count { c ->
            val visible = c.tier == ContractTier.STREET ||
                c.tier == ContractTier.SECTOR ||
                c.id == base?.rareContractUnlockedId ||
                pmcTier.rank >= 4
            visible && c.id !in seenIds
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isExpanded = maxWidth >= 700.dp

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = {
                    SnackbarHost(snackbarHostState) { data ->
                        Snackbar(
                            snackbarData = data,
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = AmberBright,
                            shape = MaterialTheme.shapes.small
                        )
                    }
                },
                bottomBar = {
                    if (!isExpanded) {
                        TerminalBottomBar(
                            selected = state.selectedTab,
                            unseenContractsCount = unseenContractsCount,
                            onSelect = vm::selectTab
                        )
                    }
                }
            ) { innerPadding ->
                Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                    if (isExpanded) {
                        TerminalSideRail(
                            selected = state.selectedTab,
                            unseenContractsCount = unseenContractsCount,
                            onSelect = vm::selectTab
                        )
                    }
                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        when (state.selectedTab) {
                            ScreenTab.RADIO -> RadioScreen(
                                state = state,
                                onAdvanceStep = vm::advanceStepNow,
                                onToggleHoldOrder = vm::toggleHoldOrder,
                                onCycleSpeed = vm::setSimSpeed,
                                onSelectChoice = vm::resolveChoice,
                                onRequestReport = vm::requestStatusReport,
                                onSendOrder = vm::sendCustomOrder,
                                onOpenDossier = vm::openDossier,
                                onOpenSettings = { vm.setShowSettings(true) },
                                onGoToSquad = { vm.selectTab(ScreenTab.SQUAD) }
                            )
                            ScreenTab.SQUAD -> SquadScreen(
                                state = state,
                                onBack = vm::goBack,
                                onCreateSquad = vm::createSquad,
                                onRenameSquad = vm::renameSquad,
                                onAssignToSlot = vm::assignOperativeToSquadSlot,
                                onRemoveFromSquad = vm::removeOperativeFromSquad,
                                onLaunchMission = vm::launchMission,
                                onOpenDossier = vm::openDossier,
                                onGoToContracts = { vm.selectTab(ScreenTab.CONTRACTS) },
                                onOpenSettings = { vm.setShowSettings(true) }
                            )
                            ScreenTab.CONTRACTS -> ContractsScreen(
                                state = state,
                                onBack = vm::goBack,
                                onSelectContract = vm::selectContract,
                                onLaunchMission = vm::launchMission,
                                onMarkContractsSeen = vm::markContractsSeen,
                                onGoToSquads = { vm.selectTab(ScreenTab.SQUAD) },
                                onOpenSettings = { vm.setShowSettings(true) }
                            )
                            ScreenTab.ROSTER -> RosterScreen(
                                state = state,
                                onBack = vm::goBack,
                                onRecruitTier = vm::recruitFromTier,
                                onOpenDossier = vm::openDossier,
                                onWakeOperative = vm::wakeOperative,
                                onOpenSettings = { vm.setShowSettings(true) }
                            )
                            ScreenTab.SUPPLY -> SupplyScreen(
                                state = state,
                                onBack = vm::goBack,
                                onBuyEquipment = vm::buyEquipment,
                                onBuyEnchantScroll = vm::buyEnchantScroll,
                                onEquipInstance = vm::equipInstance,
                                onUnequipSlot = vm::unequipSlot,
                                onEnchantInstance = vm::enchantInstance,
                                onRepairInstance = vm::repairInstance,
                                onSalvageInstance = vm::salvageInstance,
                                onBuyGear = vm::buyGear,
                                onAssignRelic = vm::assignRelic,
                                onUpgradeWorkshop = vm::upgradeWorkshop,
                                onUpgradeLab = vm::upgradeLab,
                                onCraftEquipment = vm::craftEquipment,
                                onRunEspionage = vm::runEspionage,
                                onOpenSettings = { vm.setShowSettings(true) }
                            )
                        }
                    }
                }
            }
        }

        CrtOverlay(
            scanlinesEnabled = state.settings.crtScanlines,
            flickerEnabled = state.settings.crtFlicker
        )

        state.selectedDossierId?.let { opId ->
            val op = state.operatives.firstOrNull { it.id == opId }
            if (op != null) {
                OperativeDossierDialog(
                    operative = op,
                    allOperatives = state.operatives,
                    squads = state.squads,
                    ownedEquipment = state.ownedEquipment,
                    equipmentInstances = state.equipmentInstances,
                    bonds = state.bonds,
                    traumas = state.traumas,
                    relics = state.relics,
                    chronicle = state.selectedChronicle,
                    onDismiss = { vm.openDossier(null) },
                    onTreatBody = { vm.treatBody(op.id) },
                    onTreatStress = { vm.treatStress(op.id) },
                    onHealTrauma = vm::healTrauma,
                    onWakeOperative = { vm.wakeOperative(op.id) },
                    onRemoveFromSquad = { vm.removeOperativeFromSquad(op.id) },
                    onEquipInstance = { instId -> vm.equipInstance(instId, op.id) },
                    onUnequipSlot = { slot -> vm.unequipSlot(op.id, slot) },
                    onAssignRelic = { relicId -> vm.assignRelic(relicId, op.id) }
                )
            }
        }

        state.awayRecap?.let { recap ->
            AwayRecapDialog(
                report = recap,
                onDismiss = vm::dismissAwayRecap
            )
        }

        val availablePatch = updateStatus as? UpdateStatus.UpdateAvailable
        if (availablePatch != null && !state.showSettings) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .border(1.dp, SignalOk)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Вышел патч v${availablePatch.version}!",
                    style = MaterialTheme.typography.labelMedium,
                    color = SignalOk,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = { updateManager.openUrl(ctx, availablePatch.downloadUrl) },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("СКАЧАТЬ", style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        if (state.showSettings) {
            SettingsDialog(
                state = state,
                updateStatus = updateStatus,
                onSaveGithubRepo = { raw ->
                    val cleaned = updateManager.sanitizeRepo(raw)
                    vm.updateSettings { it.copy(githubRepo = cleaned) }
                    scope.launch { updateManager.checkForUpdates(cleaned, userInitiated = true) }
                },
                onCheckUpdates = { raw ->
                    val cleaned = updateManager.sanitizeRepo(raw)
                    if (cleaned.isNotBlank() && cleaned != state.settings.githubRepo) {
                        vm.updateSettings { it.copy(githubRepo = cleaned) }
                    }
                    scope.launch { updateManager.checkForUpdates(cleaned, userInitiated = true) }
                },
                onCheckAi = vm::checkAiConnection,
                onDownloadUpdate = { url -> updateManager.openUrl(ctx, url) },
                onOpenReleasesPage = { raw -> updateManager.openReleasesPage(ctx, raw) },
                onUpdateSettings = vm::updateSettings,
                onToggleHoldOrder = vm::toggleHoldOrder,
                onToggleAutoContracts = vm::toggleAutoContracts,
                onCycleFontScale = vm::cycleFontScale,
                onDismiss = { vm.setShowSettings(false) }
            )
        }
    }
}

private fun tabIcon(tab: ScreenTab): ImageVector = when (tab) {
    ScreenTab.RADIO -> Icons.Default.Radio
    ScreenTab.SQUAD -> Icons.Default.Groups
    ScreenTab.CONTRACTS -> Icons.Default.Assignment
    ScreenTab.ROSTER -> Icons.Default.Badge
    ScreenTab.SUPPLY -> Icons.Default.Inventory2
}

@Composable
private fun TerminalBottomBar(
    selected: ScreenTab,
    unseenContractsCount: Int,
    onSelect: (ScreenTab) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outline)
            .navigationBarsPadding(),
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        ScreenTab.entries.forEach { tab ->
            val isSelected = tab == selected
            val hasNew = tab == ScreenTab.CONTRACTS && unseenContractsCount > 0
            val tint = if (isSelected) AmberBright else if (hasNew) SignalOk else MaterialTheme.colorScheme.onSurfaceVariant
            Column(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 56.dp)
                    .background(if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface)
                    .clickable { onSelect(tab) }
                    .padding(vertical = 6.dp, horizontal = 2.dp)
                    .testTag("tab_${tab.name.lowercase()}"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(tabIcon(tab), contentDescription = tab.title, tint = tint)
                Text(
                    text = if (hasNew) "${tab.title}•$unseenContractsCount" else tab.title,
                    style = MaterialTheme.typography.labelSmall,
                    color = tint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun TerminalSideRail(
    selected: ScreenTab,
    unseenContractsCount: Int,
    onSelect: (ScreenTab) -> Unit
) {
    Column(
        modifier = Modifier
            .width(92.dp)
            .fillMaxHeight()
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outline)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Top
    ) {
        ScreenTab.entries.forEach { tab ->
            val isSelected = tab == selected
            val hasNew = tab == ScreenTab.CONTRACTS && unseenContractsCount > 0
            val tint = if (isSelected) AmberBright else if (hasNew) SignalOk else MaterialTheme.colorScheme.onSurfaceVariant
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 64.dp)
                    .background(if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface)
                    .clickable { onSelect(tab) }
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(tabIcon(tab), contentDescription = tab.title, tint = tint)
                Text(
                    text = if (hasNew) "${tab.title}•$unseenContractsCount" else tab.title,
                    style = MaterialTheme.typography.labelSmall,
                    color = tint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
