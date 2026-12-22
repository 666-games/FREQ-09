package com.example.ui

import android.Manifest
import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.audio.RadioAudioHaptics
import com.example.data.GameRepository
import com.example.data.ai.AiResult
import com.example.data.ai.RadioAiRepository
import com.example.data.db.AppDatabase
import com.example.data.db.BarracksEventEntity
import com.example.data.db.BaseStateEntity
import com.example.data.db.BeaconEntity
import com.example.data.db.BondEntity
import com.example.data.db.ChronicleEntryEntity
import com.example.data.db.EquipmentInstanceEntity
import com.example.data.db.FactionRelationEntity
import com.example.data.db.GearItemEntity
import com.example.data.db.MemorialEntity
import com.example.data.db.MissionEntity
import com.example.data.db.MissionNodeEntity
import com.example.data.db.OperativeEntity
import com.example.data.db.OwnedEquipmentEntity
import com.example.data.db.RadioLogEntity
import com.example.data.db.RelicWeaponEntity
import com.example.data.db.SquadEntity
import com.example.data.db.TraumaEntity
import com.example.data.model.AiChannelStatus
import com.example.data.model.CheckTier
import com.example.data.model.EquipSlot
import com.example.data.model.FontScaleMode
import com.example.data.model.GearType
import com.example.data.model.LogSource
import com.example.data.model.LogType
import com.example.data.model.MissionStatus
import com.example.data.model.RecruitTier
import com.example.data.model.ScreenTab
import com.example.data.model.SimSpeed
import com.example.data.model.TacticalChoice
import com.example.data.model.TerminalSettings
import com.example.data.prefs.TerminalPreferences
import com.example.domain.AwayRecapReport
import com.example.domain.LocalRadioEngine
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val NOTIF_CHANNEL_ID = "freq_nine_radio_alerts"

data class TerminalUiState(
    val selectedTab: ScreenTab = ScreenTab.RADIO,
    val baseState: BaseStateEntity? = null,
    val squads: List<SquadEntity> = emptyList(),
    val operatives: List<OperativeEntity> = emptyList(),
    val ownedEquipment: List<OwnedEquipmentEntity> = emptyList(),
    val equipmentInstances: List<EquipmentInstanceEntity> = emptyList(),
    val bonds: List<BondEntity> = emptyList(),
    val traumas: List<TraumaEntity> = emptyList(),
    val gear: List<GearItemEntity> = emptyList(),
    val relics: List<RelicWeaponEntity> = emptyList(),
    val beacons: List<BeaconEntity> = emptyList(),
    val memorials: List<MemorialEntity> = emptyList(),
    val factions: List<FactionRelationEntity> = emptyList(),
    val barracksEvents: List<BarracksEventEntity> = emptyList(),
    val selectedChronicle: List<ChronicleEntryEntity> = emptyList(),
    val awayRecap: AwayRecapReport? = null,
    val mission: MissionEntity? = null,
    val nodes: List<MissionNodeEntity> = emptyList(),
    val logs: List<RadioLogEntity> = emptyList(),
    val pendingChoices: List<TacticalChoice> = emptyList(),
    val settings: TerminalSettings = TerminalSettings(),
    val aiStatus: AiChannelStatus = AiChannelStatus.READY,
    val aiErrorDetail: String? = null,
    val toastMessage: String? = null,
    val isBusyOrder: Boolean = false,
    val showSettings: Boolean = false,
    val selectedDossierId: Long? = null,
    val lastCheckBanner: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class TerminalViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = GameRepository(AppDatabase.getInstance(app).dao())
    private val aiRepo = RadioAiRepository()
    private val prefs = TerminalPreferences(app)
    private val audio = RadioAudioHaptics(app)

    private val _selectedTab = MutableStateFlow(ScreenTab.RADIO)
    private val _aiStatus = MutableStateFlow(AiChannelStatus.READY)
    private val _aiErrorDetail = MutableStateFlow<String?>(null)
    private val _toastMessage = MutableStateFlow<String?>(null)
    private val _isBusyOrder = MutableStateFlow(false)
    private val _showSettings = MutableStateFlow(false)
    private val _selectedDossierId = MutableStateFlow<Long?>(null)
    private val _lastCheckBanner = MutableStateFlow<String?>(null)
    private val _awayRecap = MutableStateFlow<AwayRecapReport?>(null)

    private val _settings = prefs.settingsFlow.stateIn(viewModelScope, SharingStarted.Eagerly, TerminalSettings())
    private val _baseState = repo.baseState.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    private val _latestMission = repo.latestMission.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _selectedChronicle = _selectedDossierId.flatMapLatest { id ->
        if (id == null) flowOf(emptyList()) else repo.observeChronicle(id)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _nodes = _latestMission.flatMapLatest { m ->
        if (m == null) flowOf(emptyList()) else repo.observeNodes(m.id)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _logs = _latestMission.flatMapLatest { m ->
        if (m == null) flowOf(emptyList()) else repo.observeLogs(m.id)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private data class CoreBundle(
        val base: BaseStateEntity?,
        val squads: List<SquadEntity>,
        val ops: List<OperativeEntity>,
        val ownedEq: List<OwnedEquipmentEntity>,
        val instances: List<EquipmentInstanceEntity>,
        val bonds: List<BondEntity>,
        val traumas: List<TraumaEntity>
    )

    private data class MetaBundle(
        val gear: List<GearItemEntity>,
        val relics: List<RelicWeaponEntity>,
        val beacons: List<BeaconEntity>,
        val memorials: List<MemorialEntity>,
        val mission: MissionEntity?,
        val nodes: List<MissionNodeEntity>,
        val logs: List<RadioLogEntity>
    )

    private data class WorldBundle(
        val factions: List<FactionRelationEntity>,
        val barracks: List<BarracksEventEntity>,
        val chronicle: List<ChronicleEntryEntity>,
        val recap: AwayRecapReport?
    )

    private data class UiOverlay(
        val tab: ScreenTab,
        val settings: TerminalSettings,
        val aiStatus: AiChannelStatus,
        val aiErr: String?,
        val toast: String?,
        val busy: Boolean,
        val showSettings: Boolean,
        val dossierId: Long?,
        val checkBanner: String?
    )

    private val coreFlow = combine(
        combine(repo.baseState, repo.squads, repo.operatives, repo.ownedEquipment, ::Quad),
        combine(repo.equipmentInstances, repo.bonds, repo.traumas, ::Triple)
    ) { (base, squads, ops, eq), (instances, bonds, traumas) ->
        CoreBundle(base, squads, ops, eq, instances, bonds, traumas)
    }

    private val metaFlow = combine(
        combine(repo.gear, repo.relics, repo.activeBeacons, repo.memorials, ::Quad),
        combine(_latestMission, _nodes, _logs, ::Triple)
    ) { (gear, relics, beacons, memorials), (mission, nodes, logs) ->
        MetaBundle(gear, relics, beacons, memorials, mission, nodes, logs)
    }

    private val worldFlow = combine(
        repo.factions,
        repo.barracksEvents,
        _selectedChronicle,
        _awayRecap
    ) { factions, barracks, chronicle, recap ->
        WorldBundle(factions, barracks, chronicle, recap)
    }

    private val overlayFlow = combine(
        combine(_selectedTab, _settings, _aiStatus, _aiErrorDetail, ::Quad),
        combine(_toastMessage, _isBusyOrder, _showSettings, _selectedDossierId, _lastCheckBanner, ::Quint)
    ) { (tab, settings, aiSt, aiErr), (toast, busy, showSet, dosId, banner) ->
        UiOverlay(tab, settings, aiSt, aiErr, toast, busy, showSet, dosId, banner)
    }

    val uiState: StateFlow<TerminalUiState> = combine(coreFlow, metaFlow, worldFlow, overlayFlow) { core, meta, world, ov ->
        TerminalUiState(
            selectedTab = ov.tab,
            baseState = core.base,
            squads = core.squads,
            operatives = core.ops,
            ownedEquipment = core.ownedEq,
            equipmentInstances = core.instances,
            bonds = core.bonds,
            traumas = core.traumas,
            gear = meta.gear,
            relics = meta.relics,
            beacons = meta.beacons,
            memorials = meta.memorials,
            factions = world.factions,
            barracksEvents = world.barracks,
            selectedChronicle = world.chronicle,
            awayRecap = world.recap,
            mission = meta.mission,
            nodes = meta.nodes,
            logs = meta.logs,
            pendingChoices = LocalRadioEngine.deserializeChoices(meta.mission?.pendingChoicesJson),
            settings = ov.settings,
            aiStatus = ov.aiStatus,
            aiErrorDetail = ov.aiErr,
            toastMessage = ov.toast,
            isBusyOrder = ov.busy,
            showSettings = ov.showSettings,
            selectedDossierId = ov.dossierId,
            lastCheckBanner = ov.checkBanner
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TerminalUiState())

    private var idleTicks = 0
    private var tickCount = 0
    private var restTickCount = 0
    private var barracksTickCount = 0

    init {
        createNotificationChannel()
        viewModelScope.launch {
            repo.ensureSeeded()
            val recap = repo.processOfflineElapsedAndGetRecap()
            if (recap != null) {
                _awayRecap.value = recap
            }
            startAsyncTicker()
        }
    }

    fun dismissAwayRecap() { _awayRecap.value = null }

    fun markSeenNow() {
        viewModelScope.launch { repo.markPlayerSeenNow() }
    }

    private fun startAsyncTicker() {
        viewModelScope.launch {
            while (true) {
                delay(4_500L)
                val base = _baseState.value ?: continue
                restTickCount++
                barracksTickCount++
                // Сон, расходы базы и жизнь в казарме идут ВСЕГДА, даже если стоит команда ЖДАТЬ!
                if (restTickCount % 2 == 0) {
                    repo.tickRestAndFatigue()
                    val upkeep = repo.processUpkeepIfDue()
                    if (upkeep != null && upkeep.second > 0) {
                        postRadioNotification("Долги по содержанию базы!", "Не оплачены койки, свет и зарплаты (цикл #${upkeep.second}).")
                    }
                }
                if (barracksTickCount % 32 == 0) {
                    repo.triggerRandomBarracksEvent()?.let { ev ->
                        if (ev.severity == "ALERT" || ev.severity == "ROMANCE") {
                            postRadioNotification("Казарма: ${ev.title}", ev.description)
                        }
                    }
                }

                val mission = _latestMission.value
                val speed = _settings.value.simSpeed
                if (speed == SimSpeed.MANUAL) continue

                // Если стоит команда ЖДАТЬ ПРИКАЗА — отряд не действует самостоятельно!
                if (base.holdOrderEnabled) continue

                val now = System.currentTimeMillis()
                val threshold = speed.tickIntervalMs

                if (mission == null || mission.statusName == MissionStatus.COMPLETED.name || mission.statusName == MissionStatus.FAILED.name) {
                    idleTicks++
                    // Реальная пауза на отдых (~2.5 мин), и только если созданный игроком отряд полностью выспался!
                    if (base.autoContractsEnabled && idleTicks >= 34) {
                        idleTicks = 0
                        val started = repo.maybeLaunchAutonomousMission()
                        if (started) {
                            audio.playIncomingRadio(_settings.value.soundEnabled, _settings.value.hapticsEnabled)
                            postRadioNotification("Отряд отдохнул и вышел!", "Бойцы сами взяли уличный контракт.")
                        }
                    }
                    continue
                }

                idleTicks = 0

                // Если отряд на развилке и НЕ включён стоп — спустя паузу сам принимает решение!
                if (mission.statusName == MissionStatus.AWAITING_ORDER.name) {
                    val waitElapsed = now - mission.lastTickEpochMs
                    if (waitElapsed >= threshold + 8_000L) {
                        val choices = LocalRadioEngine.deserializeChoices(mission.pendingChoicesJson)
                        val best = choices.maxByOrNull { it.chancePercent }
                        if (best != null) {
                            repo.resolveTacticalChoice(mission, best, threshold, autonomous = true)
                            audio.playIncomingRadio(_settings.value.soundEnabled, _settings.value.hapticsEnabled)
                        }
                    }
                    continue
                }

                if (mission.statusName == MissionStatus.EN_ROUTE.name && (now >= mission.nextEventEpochMs || now - mission.lastTickEpochMs >= threshold)) {
                    tickCount++
                    if (tickCount % 3 == 0) {
                        triggerAmbientBanter(mission.id)
                    }
                    repo.advanceMissionNode(mission, threshold)
                    val updated = _latestMission.value
                    if (updated?.statusName == MissionStatus.AWAITING_ORDER.name) {
                        audio.playHazardAlert(_settings.value.soundEnabled, _settings.value.hapticsEnabled)
                        postRadioNotification("Срочный вызов по рации!", updated.pendingEventTitle ?: "Отряд вышел на опасную точку.")
                    } else {
                        audio.playIncomingRadio(_settings.value.soundEnabled, _settings.value.hapticsEnabled)
                    }
                }
            }
        }
    }

    private suspend fun triggerAmbientBanter(missionId: Long) {
        val snap = repo.getSnapshotForAi(missionId) ?: return
        val res = aiRepo.generateSquadBanter(
            snap.mission.sectorTitle, snap.mission.objectiveText, snap.nodeLabel,
            snap.aliveSquad, snap.bonds, snap.traumas, snap.recentLogs
        )
        when (res) {
            is AiResult.Success -> {
                _aiStatus.value = AiChannelStatus.READY
                _aiErrorDetail.value = null
                repo.logReplies(missionId, res.value, LogType.BANTER, LogSource.GEMINI)
            }
            is AiResult.Failure -> {
                _aiStatus.value = AiChannelStatus.OFFLINE
                _aiErrorDetail.value = res.message
            }
        }
    }

    fun selectTab(tab: ScreenTab) {
        _selectedTab.value = tab
        audio.playSquelch(_settings.value.soundEnabled, _settings.value.hapticsEnabled)
    }

    fun goBack() {
        when {
            _showSettings.value -> _showSettings.value = false
            _selectedDossierId.value != null -> _selectedDossierId.value = null
            _selectedTab.value != ScreenTab.RADIO -> _selectedTab.value = ScreenTab.RADIO
        }
    }

    fun setShowSettings(show: Boolean) { _showSettings.value = show }
    fun openDossier(id: Long?) { _selectedDossierId.value = id }
    fun clearToast() { _toastMessage.value = null }

    fun toggleHoldOrder() {
        viewModelScope.launch {
            val nowHold = repo.toggleHoldOrder() ?: return@launch
            showToast(if (nowHold) "ПРИКАЗ: ЖДАТЬ. Отряд не действует без вас." else "АВТО-РЕЖИМ: отряд действует сам.")
        }
    }

    fun toggleAutoContracts() {
        viewModelScope.launch { repo.toggleAutoContracts() }
    }

    fun setSimSpeed(speed: SimSpeed) {
        viewModelScope.launch {
            prefs.update { it.copy(simSpeed = speed) }
            showToast("Темп эфира: ${speed.label}")
        }
    }

    fun updateSettings(transform: (TerminalSettings) -> TerminalSettings) {
        viewModelScope.launch { prefs.update(transform) }
    }

    fun cycleFontScale() {
        viewModelScope.launch {
            prefs.update { cur ->
                val all = FontScaleMode.entries
                cur.copy(fontScaleMode = all[(all.indexOf(cur.fontScaleMode) + 1) % all.size])
            }
        }
    }

    fun advanceStepNow() {
        val mission = _latestMission.value ?: return
        if (mission.statusName == MissionStatus.COMPLETED.name || mission.statusName == MissionStatus.FAILED.name) {
            showToast("Вылазка завершена — выберите новый контракт в ОТРЯД")
            return
        }
        if (mission.statusName == MissionStatus.AWAITING_ORDER.name) {
            showToast("Отряд ждёт вашего приказа на развилке!")
            return
        }
        viewModelScope.launch {
            audio.playSquelch(_settings.value.soundEnabled, _settings.value.hapticsEnabled)
            val interval = _settings.value.simSpeed.tickIntervalMs.let { if (it == Long.MAX_VALUE) SimSpeed.REALTIME.tickIntervalMs else it }
            repo.advanceMissionNode(mission, interval)
        }
    }

    fun resolveChoice(choice: TacticalChoice) {
        val mission = _latestMission.value ?: return
        viewModelScope.launch {
            audio.playOrderSent(_settings.value.soundEnabled, _settings.value.hapticsEnabled)
            repo.appendLog(mission.id, "ДИСП", "ПРИКАЗ: ${choice.label} (${choice.operativeCallsign})", LogType.DISPATCH, LogSource.PLAYER)
            val interval = _settings.value.simSpeed.tickIntervalMs.let { if (it == Long.MAX_VALUE) SimSpeed.REALTIME.tickIntervalMs else it }
            val tier = repo.resolveTacticalChoice(mission, choice, interval)
            if (tier != null) {
                _lastCheckBanner.value = "${tier.label} (${choice.operativeCallsign})"
                when (tier) {
                    CheckTier.CRIT_FAIL -> audio.playDeathFlatline(_settings.value.soundEnabled, _settings.value.hapticsEnabled)
                    CheckTier.PARTIAL_FAIL -> audio.playHazardAlert(_settings.value.soundEnabled, _settings.value.hapticsEnabled)
                    else -> audio.playIncomingRadio(_settings.value.soundEnabled, _settings.value.hapticsEnabled)
                }
            }
        }
    }

    fun requestStatusReport() {
        val mission = _latestMission.value ?: return
        if (_isBusyOrder.value) return
        viewModelScope.launch {
            _isBusyOrder.value = true
            _aiStatus.value = AiChannelStatus.TRANSMITTING
            audio.playOrderSent(_settings.value.soundEnabled, _settings.value.hapticsEnabled)
            repo.appendLog(mission.id, "ДИСП", "ЗАПРОС ОТЧЁТА. ПРИЁМ.", LogType.DISPATCH, LogSource.PLAYER)
            val snap = repo.getSnapshotForAi(mission.id)
            if (snap != null) {
                val res = aiRepo.generateStatusReport(
                    snap.mission.sectorTitle, snap.mission.objectiveText, snap.nodeLabel,
                    snap.mission.pendingEventTitle, snap.mission.pendingEventDesc,
                    snap.aliveSquad, snap.bonds, snap.traumas, snap.recentLogs
                )
                when (res) {
                    is AiResult.Success -> {
                        _aiStatus.value = AiChannelStatus.READY
                        _aiErrorDetail.value = null
                        repo.logReplies(mission.id, res.value, LogType.REPORT, LogSource.GEMINI)
                    }
                    is AiResult.Failure -> {
                        _aiStatus.value = AiChannelStatus.OFFLINE
                        _aiErrorDetail.value = res.message
                        val fallback = LocalRadioEngine.generateLocalReport(
                            snap.aliveSquad, snap.nodeLabel, snap.mission.objectiveText, snap.mission.pendingEventTitle
                        )
                        repo.logReplies(mission.id, fallback, LogType.REPORT, LogSource.LOCAL)
                        showToast("AI недоступен — ответ по локальному шаблону")
                    }
                }
                audio.playIncomingRadio(_settings.value.soundEnabled, _settings.value.hapticsEnabled)
            }
            _isBusyOrder.value = false
        }
    }

    fun checkAiConnection() {
        viewModelScope.launch {
            _aiStatus.value = AiChannelStatus.TRANSMITTING
            _aiErrorDetail.value = "Проверка канала Gemini AI..."
            when (val res = aiRepo.pingConnection()) {
                is AiResult.Success -> {
                    _aiStatus.value = AiChannelStatus.READY
                    _aiErrorDetail.value = null
                    showToast(res.value)
                }
                is AiResult.Failure -> {
                    _aiStatus.value = AiChannelStatus.OFFLINE
                    _aiErrorDetail.value = res.message
                    showToast("AI недоступен — см. причину в настройках")
                }
            }
        }
    }

    fun sendCustomOrder(rawText: String) {
        val text = rawText.trim()
        val mission = _latestMission.value ?: return
        if (text.isEmpty() || _isBusyOrder.value) return
        viewModelScope.launch {
            _isBusyOrder.value = true
            _aiStatus.value = AiChannelStatus.TRANSMITTING
            audio.playOrderSent(_settings.value.soundEnabled, _settings.value.hapticsEnabled)
            repo.appendLog(mission.id, "ДИСП", "» $text", LogType.DISPATCH, LogSource.PLAYER)
            val snap = repo.getSnapshotForAi(mission.id)
            val interval = _settings.value.simSpeed.tickIntervalMs.let { if (it == Long.MAX_VALUE) SimSpeed.REALTIME.tickIntervalMs else it }
            if (snap != null) {
                val res = aiRepo.processCustomOrder(
                    text, snap.mission.sectorTitle, snap.mission.objectiveText, snap.nodeLabel,
                    snap.mission.pendingEventTitle, snap.mission.pendingEventDesc,
                    snap.aliveSquad, snap.bonds, snap.traumas, snap.recentLogs
                )
                val outcome = when (res) {
                    is AiResult.Success -> {
                        _aiStatus.value = AiChannelStatus.READY
                        _aiErrorDetail.value = null
                        res.value
                    }
                    is AiResult.Failure -> {
                        _aiStatus.value = AiChannelStatus.ERROR
                        _aiErrorDetail.value = res.message
                        showToast("AI: ${res.message.take(40)} — локальный разбор")
                        LocalRadioEngine.processLocalCustomOrder(text, snap.aliveSquad, snap.mission.pendingEventTitle != null)
                    }
                }
                repo.applyAiOrderOutcome(snap.mission, outcome, interval)
                audio.playIncomingRadio(_settings.value.soundEnabled, _settings.value.hapticsEnabled)
            }
            _isBusyOrder.value = false
        }
    }

    fun selectContract(contractId: String) { viewModelScope.launch { repo.selectContract(contractId) } }

    fun launchMission(contractId: String, squadIds: List<Long>) {
        viewModelScope.launch {
            val interval = _settings.value.simSpeed.tickIntervalMs.let { if (it == Long.MAX_VALUE) SimSpeed.REALTIME.tickIntervalMs else it }
            val id = repo.launchMission(contractId, squadIds, isAutonomous = false, stepIntervalMs = interval)
            if (id != null) {
                audio.playOrderSent(_settings.value.soundEnabled, _settings.value.hapticsEnabled)
                _selectedTab.value = ScreenTab.RADIO
                showToast("Частота открыта. Отряд вышел на маршрут!")
            } else {
                showToast("Выберите минимум 1 готового бойца")
            }
        }
    }

    fun createSquad(name: String) {
        viewModelScope.launch {
            audio.playSquelch(_settings.value.soundEnabled, _settings.value.hapticsEnabled)
            showToast(repo.createSquad(name))
        }
    }

    fun renameSquad(squadId: Long, newName: String) {
        viewModelScope.launch { showToast(repo.renameSquad(squadId, newName)) }
    }

    fun assignOperativeToSquadSlot(opId: Long, squadId: Long, slotIndex: Int) {
        viewModelScope.launch {
            audio.playSquelch(_settings.value.soundEnabled, _settings.value.hapticsEnabled)
            showToast(repo.assignOperativeToSquadSlot(opId, squadId, slotIndex))
        }
    }

    fun removeOperativeFromSquad(opId: Long) {
        viewModelScope.launch { showToast(repo.removeOperativeFromSquad(opId)) }
    }

    fun wakeOperative(opId: Long) {
        viewModelScope.launch {
            audio.playHazardAlert(_settings.value.soundEnabled, _settings.value.hapticsEnabled)
            showToast(repo.wakeOperativeFromRest(opId))
        }
    }

    fun markContractsSeen(ids: List<String>) {
        viewModelScope.launch { repo.markContractsSeen(ids) }
    }

    fun recruitFromTier(tier: RecruitTier) {
        viewModelScope.launch {
            val msg = repo.recruitFromTier(tier)
            audio.playSquelch(_settings.value.soundEnabled, _settings.value.hapticsEnabled)
            showToast(msg)
        }
    }

    fun buyEquipment(equipId: String) {
        viewModelScope.launch {
            val msg = repo.buyEquipment(equipId)
            audio.playSquelch(_settings.value.soundEnabled, _settings.value.hapticsEnabled)
            showToast(msg)
        }
    }

    fun buyEnchantScroll(kind: String) {
        viewModelScope.launch {
            val msg = repo.buyEnchantScroll(kind)
            audio.playSquelch(_settings.value.soundEnabled, _settings.value.hapticsEnabled)
            showToast(msg)
        }
    }

    fun equipItem(equipId: String, opId: Long) {
        viewModelScope.launch { showToast(repo.equipItemOnOperative(equipId, opId)) }
    }

    fun equipInstance(instanceId: Long, opId: Long) {
        viewModelScope.launch {
            val msg = repo.equipInstanceOnOperative(instanceId, opId)
            audio.playSquelch(_settings.value.soundEnabled, _settings.value.hapticsEnabled)
            showToast(msg)
        }
    }

    fun unequipSlot(opId: Long, slot: EquipSlot) {
        viewModelScope.launch { showToast(repo.unequipSlot(opId, slot)) }
    }

    fun enchantInstance(instanceId: Long, useBlessed: Boolean) {
        viewModelScope.launch {
            val (ok, msg) = repo.enchantInstance(instanceId, useBlessed)
            if (ok) {
                audio.playIncomingRadio(_settings.value.soundEnabled, _settings.value.hapticsEnabled)
            } else {
                audio.playDeathFlatline(_settings.value.soundEnabled, _settings.value.hapticsEnabled)
            }
            showToast(msg)
        }
    }

    fun repairInstance(instanceId: Long) {
        viewModelScope.launch { showToast(repo.repairInstance(instanceId)) }
    }

    fun salvageInstance(instanceId: Long) {
        viewModelScope.launch { showToast(repo.salvageInstance(instanceId)) }
    }

    fun upgradeWorkshop() {
        viewModelScope.launch {
            audio.playOrderSent(_settings.value.soundEnabled, _settings.value.hapticsEnabled)
            showToast(repo.upgradeWorkshop())
        }
    }

    fun upgradeLab() {
        viewModelScope.launch {
            audio.playOrderSent(_settings.value.soundEnabled, _settings.value.hapticsEnabled)
            showToast(repo.upgradeLab())
        }
    }

    fun craftEquipment(defId: String) {
        viewModelScope.launch {
            audio.playOrderSent(_settings.value.soundEnabled, _settings.value.hapticsEnabled)
            showToast(repo.craftEquipment(defId))
        }
    }

    fun runEspionage(targetId: String, operativeId: Long) {
        viewModelScope.launch {
            val msg = repo.runEspionage(targetId, operativeId)
            if (msg.contains("КАТАСТРОФА") || msg.contains("ПРОВАЛ")) {
                audio.playHazardAlert(_settings.value.soundEnabled, _settings.value.hapticsEnabled)
            } else {
                audio.playIncomingRadio(_settings.value.soundEnabled, _settings.value.hapticsEnabled)
            }
            showToast(msg)
        }
    }

    fun buyGear(type: GearType) {
        viewModelScope.launch {
            val msg = repo.buyGear(type)
            audio.playSquelch(_settings.value.soundEnabled, _settings.value.hapticsEnabled)
            showToast(msg)
        }
    }

    fun treatBody(opId: Long) { viewModelScope.launch { showToast(repo.treatOperativeBody(opId)) } }
    fun treatStress(opId: Long) { viewModelScope.launch { showToast(repo.treatOperativeStress(opId)) } }
    fun healTrauma(trauma: TraumaEntity) { viewModelScope.launch { showToast(repo.healTrauma(trauma)) } }
    fun assignRelic(relicId: Long, opId: Long) { viewModelScope.launch { showToast(repo.assignRelic(relicId, opId)) } }

    private fun showToast(msg: String) { _toastMessage.value = msg }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                NOTIF_CHANNEL_ID, "Радиовызовы Частота-9", NotificationManager.IMPORTANCE_DEFAULT
            ).apply { description = "Срочные запросы связи от отряда" }
            (getApplication<Application>().getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager)
                ?.createNotificationChannel(channel)
        }
    }

    private fun postRadioNotification(title: String, body: String) {
        if (!_settings.value.notificationsEnabled) return
        val ctx = getApplication<Application>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        }
        runCatching {
            val notif = NotificationCompat.Builder(ctx, NOTIF_CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(title)
                .setContentText(body)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true)
                .build()
            NotificationManagerCompat.from(ctx).notify(9001, notif)
        }
    }
}

private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)
private data class Quint<A, B, C, D, E>(val a: A, val b: B, val c: C, val d: D, val e: E)
