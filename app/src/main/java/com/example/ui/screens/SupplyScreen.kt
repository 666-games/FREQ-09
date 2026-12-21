package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.BaseSubTab
import com.example.data.model.EquipSlot
import com.example.data.model.EquipmentCatalog
import com.example.data.model.GearType
import com.example.ui.TerminalUiState
import com.example.ui.theme.AmberBright
import com.example.ui.theme.AmberMuted
import com.example.ui.theme.JetBrainsLatinMono

@Composable
fun SupplyScreen(
    state: TerminalUiState,
    onBack: () -> Unit,
    onBuyEquipment: (String) -> Unit,
    onBuyEnchantScroll: (String) -> Unit,
    onEquipInstance: (Long, Long) -> Unit,
    onUnequipSlot: (Long, EquipSlot) -> Unit,
    onEnchantInstance: (Long, Boolean) -> Unit,
    onRepairInstance: (Long) -> Unit,
    onSalvageInstance: (Long) -> Unit,
    onBuyGear: (GearType) -> Unit,
    onAssignRelic: (Long, Long) -> Unit,
    onUpgradeWorkshop: () -> Unit,
    onUpgradeLab: () -> Unit,
    onCraftEquipment: (String) -> Unit,
    onRunEspionage: (String, Long) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    var activeSubTab by remember { mutableStateOf(BaseSubTab.STORAGE) }
    var selectedSpyId by remember { mutableStateOf<Long?>(null) }
    val base = state.baseState
    val credits = base?.credits ?: 0

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, MaterialTheme.colorScheme.outline)
                    .padding(horizontal = 2.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("supply_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад к эфиру", tint = AmberBright)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("БАЗА: ${activeSubTab.label}", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                    Text(
                        "${EquipmentCatalog.formatCredits(credits)} CR | ЛОМ:${base?.scrapCount ?: 0} | СПЛАВ:${base?.alloyCount ?: 0} | ЯД:${base?.bioCoreCount ?: 0}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsLatinMono),
                        color = AmberBright
                    )
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(Icons.Default.Settings, contentDescription = "Настройки")
                }
            }
        }

        // Переключатель: СКЛАД (только своё) | МАГАЗИН (допуски и цены) | ЦЕХ/ЛАБ (крафт и шпионаж)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                BaseSubTab.entries.forEach { tab ->
                    val selected = tab == activeSubTab
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .border(1.dp, if (selected) AmberBright else MaterialTheme.colorScheme.outline)
                            .background(if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface)
                            .clickable { activeSubTab = tab }
                            .testTag("base_subtab_${tab.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                            ),
                            color = if (selected) AmberBright else AmberMuted
                        )
                    }
                }
            }
        }

        when (activeSubTab) {
            BaseSubTab.STORAGE -> storageSection(
                state = state,
                onEquipInstance = onEquipInstance,
                onUnequipSlot = onUnequipSlot,
                onEnchantInstance = onEnchantInstance,
                onRepairInstance = onRepairInstance,
                onSalvageInstance = onSalvageInstance,
                onAssignRelic = onAssignRelic
            )
            BaseSubTab.SHOP -> shopSection(
                state = state,
                onBuyEquipment = onBuyEquipment,
                onBuyScroll = onBuyEnchantScroll,
                onBuyGear = onBuyGear
            )
            BaseSubTab.LAB -> labWorkshopSection(
                state = state,
                selectedSpyId = selectedSpyId,
                onSelectSpy = { selectedSpyId = it },
                onUpgradeWorkshop = onUpgradeWorkshop,
                onUpgradeLab = onUpgradeLab,
                onCraft = onCraftEquipment,
                onRunEspionage = onRunEspionage
            )
        }
    }
}
