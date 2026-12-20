package app.saathi.elder.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.saathi.elder.alarms.Alarms
import app.saathi.elder.data.MedicineToday
import app.saathi.elder.data.OrderDto
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

private const val LOW_STOCK_DAYS = 7
private val IST_ZONE = ZoneId.of("Asia/Kolkata")

private sealed interface MedSheet {
    data class EditAlarm(val time: String, val meds: List<MedicineToday>) : MedSheet
    data class OrderConfirm(val med: MedicineToday, val qty30: Int) : MedSheet
    data class StockEdit(val med: MedicineToday, val initialTablets: Int) : MedSheet
}

private fun medDisplayName(m: MedicineToday): String {
    val raw = if (m.dose.isNotBlank() && !m.name.contains(m.dose, ignoreCase = true)) {
        "${m.name} · ${m.dose}"
    } else m.name
    return SaathiTime.nonBreakingDose(raw)
}

private fun medDoseSubline(m: MedicineToday): String? =
    m.dose.takeIf { it.isNotBlank() && !m.name.contains(it, ignoreCase = true) }
        ?.let { SaathiTime.nonBreakingDose(it) }

private fun tabletsEstimate(m: MedicineToday): Int {
    val perDay = m.times.size.coerceAtLeast(1)
    return m.pills ?: (m.stockDays * perDay)
}

private fun activeOrderFor(med: MedicineToday, orders: List<OrderDto>): OrderDto? =
    orders.firstOrNull { ord ->
        ord.status == "placed" && ord.items.any { item ->
            (med.productId.isNotBlank() && item.productId == med.productId) ||
                item.name.contains(med.name.substringBefore(' '), ignoreCase = true)
        }
    }

/**
 * Saathi Glass Medicines tab (matches #meds in index.html):
 * 1. Low-stock refill / waiting-for-delivery cards
 * 2. Upcoming alarms with Taken & Edit alarm sheet
 * 3. Taken-today emerald timeline
 * 4. 30-day stock bars with tablet stepper sheet
 * 5. Prescription form & scan note footer
 */
@Composable
fun MedicinesScreen(vm: AppViewModel) {
    val state = vm.state
    val lang = vm.lang
    val context = LocalContext.current
    var sheet by remember { mutableStateOf<MedSheet?>(null) }
    var busy by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf<String?>(null) }
    var alarmVersion by remember { mutableIntStateOf(0) }

    Column(Modifier.fillMaxSize()) {
        SaathiTopBar(title = S.MEDS_TITLE.text(lang)) {
            HeaderPillButton(
                text = S.SCAN_SHORT.text(lang),
                icon = Icons.Outlined.DocumentScanner,
            ) { vm.navigateTo(AppViewModel.Screen.SCAN) }
        }

        if (state == null) {
            Box(Modifier.weight(1f).fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(
                    if (vm.serverError) S.SERVER_DOWN.text(lang) else S.CONNECTING.text(lang),
                    color = SaathiColors.Muted,
                    fontSize = 16.sp,
                )
            }
            return@Column
        }

        val meds = state.medicinesToday
        val orders = state.orders
        val nowIst = ZonedDateTime.now(IST_ZONE).toLocalTime()

        // Group open doses by time slot
        val openSlots = remember(meds) {
            meds.flatMap { m -> m.doses.filter { it.status != "taken" }.map { d -> d.time to (m to d) } }
                .groupBy({ it.first }, { it.second })
                .toSortedMap()
        }

        // Group taken doses today by time slot
        val takenSlots = remember(meds) {
            meds.flatMap { m -> m.doses.filter { it.status == "taken" }.map { d -> d.time to m } }
                .groupBy({ it.first }, { it.second })
                .toSortedMap(reverseOrder())
        }

        val lowStock = meds.filter { it.stockDays <= LOW_STOCK_DAYS || activeOrderFor(it, orders) != null }

        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            feedback?.let { msg ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .saathiMintCard(SaathiShapes.Small, elevation = 4.dp)
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(msg, color = SaathiColors.GreenDark, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                }
            }

            // 1. Urgent low-stock / ordered cards first
            lowStock.forEach { med ->
                val activeOrd = activeOrderFor(med, orders)
                val tablets = tabletsEstimate(med)
                val perDay = med.times.size.coerceAtLeast(1)
                if (activeOrd != null) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .saathiMintCard(SaathiShapes.Card)
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                            Icon(Icons.Outlined.Check, contentDescription = null, tint = SaathiColors.Green, modifier = Modifier.size(24.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    S.ORDERED_TITLE.text(lang, mapOf("name" to medDisplayName(med))),
                                    color = SaathiColors.Text,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(S.ORDERED_SUB.text(lang), color = SaathiColors.Muted, fontSize = 14.sp, lineHeight = 20.sp)
                            }
                        }
                        BigButton(
                            text = S.ORDER_ARRIVED.text(lang),
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !busy,
                            icon = Icons.Outlined.LocalShipping,
                        ) {
                            busy = true
                            vm.markOrderReceived(activeOrd.id, med.id) {
                                busy = false
                                feedback = if (it.isSuccess) S.SCAN_DONE.text(lang) else S.COULD_NOT.text(lang)
                            }
                        }
                    }
                } else {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .saathiUrgentCard(SaathiShapes.Card)
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                            Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = SaathiColors.Red, modifier = Modifier.size(24.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    S.RUNNING_LOW.text(lang, mapOf("name" to medDisplayName(med))),
                                    color = SaathiColors.Text,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    "${S.DAYS_LEFT.text(lang, mapOf("d" to SaathiTime.digits(lang, med.stockDays.toString())))} (${S.TABLETS_LEFT.text(lang, mapOf("n" to SaathiTime.digits(lang, tablets.toString())))})",
                                    color = SaathiColors.Red,
                                    fontSize = 14.sp,
                                    lineHeight = 20.sp,
                                )
                            }
                        }
                        ButtonRow {
                            BigButton(
                                text = S.ORDER_BTN.text(lang),
                                modifier = Modifier.weight(1f),
                                icon = Icons.Outlined.ShoppingCart,
                            ) { sheet = MedSheet.OrderConfirm(med, perDay * 30) }
                            OutlineBigButton(
                                text = S.UPDATE_STOCK_BTN.text(lang),
                                modifier = Modifier.weight(1f),
                            ) { sheet = MedSheet.StockEdit(med, tablets) }
                        }
                    }
                }
            }

            // 2. Upcoming alarms
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(S.UPCOMING_ALARMS.text(lang), color = SaathiColors.Text, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Text(
                    if (openSlots.isEmpty()) S.ALARMS_ALL_DONE.text(lang)
                    else S.ALARMS_LEFT.text(lang, mapOf("n" to SaathiTime.digits(lang, openSlots.size.toString()))),
                    color = SaathiColors.Muted,
                    fontSize = 14.sp,
                )
            }

            if (openSlots.isEmpty()) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .saathiGlassCard(RoundedCornerShape(22.dp))
                        .padding(16.dp),
                ) {
                    Text(S.ALL_DONE.text(lang), color = SaathiColors.Green, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
            } else {
                openSlots.forEach { (time, pairList) ->
                    val slotMeds = pairList.map { it.first }.distinctBy { it.id }
                    val lateMin = runCatching { ChronoUnit.MINUTES.between(LocalTime.parse(time), nowIst).toInt() }.getOrDefault(0)
                    val isDueOrSnoozed = pairList.any { it.second.status == "due" || it.second.status == "snoozed" } || lateMin >= 0
                    val isOver = isDueOrSnoozed && lateMin > 60
                    val alarmEnabled = remember(time, alarmVersion) { Alarms.isSlotEnabled(context, time) }

                    val cardMod = when {
                        isOver -> Modifier.fillMaxWidth().saathiUrgentCard(RoundedCornerShape(22.dp))
                        isDueOrSnoozed -> Modifier.fillMaxWidth().saathiCautionCard(RoundedCornerShape(22.dp))
                        else -> Modifier.fillMaxWidth().saathiGlassCard(RoundedCornerShape(22.dp))
                    }

                    Column(cardMod.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                Modifier
                                    .width(92.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color.White)
                                    .border(1.dp, SaathiColors.Border, RoundedCornerShape(14.dp))
                                    .padding(horizontal = 6.dp, vertical = 10.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    SaathiTime.formatSlot(lang, time),
                                    color = SaathiColors.Amber,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                if (slotMeds.size == 1) {
                                    val m = slotMeds.first()
                                    Text(
                                        SaathiTime.nonBreakingDose(m.name),
                                        color = SaathiColors.Text,
                                        fontSize = 15.sp,
                                        lineHeight = 20.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    medDoseSubline(m)?.let { doseText ->
                                        Text(
                                            doseText,
                                            color = SaathiColors.Muted,
                                            fontSize = 13.sp,
                                            lineHeight = 17.sp,
                                        )
                                    }
                                } else {
                                    Text(
                                        slotMeds.joinToString(", ") { SaathiTime.nonBreakingDose(it.name) },
                                        color = SaathiColors.Text,
                                        fontSize = 15.sp,
                                        lineHeight = 21.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    val (stIcon, stText, stColor) = when {
                                        isOver -> Triple(Icons.Outlined.WarningAmber, S.OVERDUE.text(lang), SaathiColors.Red)
                                        isDueOrSnoozed -> Triple(Icons.Outlined.Schedule, S.DUE_NOW.text(lang), SaathiColors.Amber)
                                        alarmEnabled -> Triple(Icons.Outlined.NotificationsActive, S.ALARM_ON.text(lang), SaathiColors.Green)
                                        else -> Triple(Icons.Outlined.NotificationsOff, S.ALARM_OFF.text(lang), SaathiColors.Amber)
                                    }
                                    Icon(stIcon, contentDescription = null, tint = stColor, modifier = Modifier.size(15.dp))
                                    Text(stText, color = stColor, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            if (!isDueOrSnoozed) {
                                Column(
                                    Modifier
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Color.White)
                                        .border(1.dp, SaathiColors.Border, RoundedCornerShape(14.dp))
                                        .clickable { sheet = MedSheet.EditAlarm(time, slotMeds) }
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    Icon(Icons.Outlined.Settings, contentDescription = null, tint = SaathiColors.GreenDark, modifier = Modifier.size(18.dp))
                                    Text(S.EDIT.text(lang), color = SaathiColors.GreenDark, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        if (isDueOrSnoozed) {
                            BigButton(
                                text = S.TAKEN.text(lang),
                                modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                                icon = Icons.Outlined.Check,
                            ) { vm.markSlotTaken(time) }
                        }
                    }
                }
            }

            // 3. Taken today timeline (.log.glass)
            Text(S.TAKEN_TODAY.text(lang), color = SaathiColors.Text, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp))
            Column(
                Modifier
                    .fillMaxWidth()
                    .saathiGlassCard(SaathiShapes.Card)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (takenSlots.isEmpty()) {
                    Text(S.NO_TAKEN_YET.text(lang), color = SaathiColors.Muted, fontSize = 15.sp)
                } else {
                    val entries = takenSlots.entries.toList()
                    entries.forEachIndexed { idx, (time, takenMeds) ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(
                                    Modifier.size(32.dp).clip(CircleShape).background(SaathiColors.Green),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(Icons.Outlined.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                }
                                if (idx < entries.lastIndex) {
                                    Box(Modifier.width(2.dp).height(22.dp).background(Color(0xFFCFE3D8)))
                                }
                            }
                            Column(Modifier.padding(top = 2.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                takenMeds.forEach { m ->
                                    Text(medDisplayName(m), color = SaathiColors.Text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                }
                                Text(
                                    "${S.TODAY.text(lang)} · ${SaathiTime.formatSlot(lang, time)}",
                                    color = SaathiColors.Muted,
                                    fontSize = 14.sp,
                                )
                            }
                        }
                    }
                }
            }

            // 4. Stock cards (30-day normalized bars)
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(S.STOCK_TITLE.text(lang), color = SaathiColors.Text, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Text(S.STOCK_30D.text(lang), color = SaathiColors.Muted, fontSize = 14.sp)
            }

            meds.forEach { med ->
                val d = med.stockDays.coerceAtLeast(0)
                val perDay = med.times.size.coerceAtLeast(1)
                val tablets = tabletsEstimate(med)
                val pct = (d / 30f).coerceIn(0.03f, 1f)
                val barCol = when {
                    d <= 3 -> SaathiColors.SosFill
                    d <= LOW_STOCK_DAYS -> SaathiColors.AmberAccent
                    else -> SaathiColors.OrbEmerald
                }
                Column(
                    Modifier
                        .fillMaxWidth()
                        .saathiGlassCard(SaathiShapes.Card)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(medDisplayName(med), color = SaathiColors.Text, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Text(
                            S.TABLETS_LEFT.text(lang, mapOf("n" to SaathiTime.digits(lang, tablets.toString()))),
                            color = SaathiColors.Muted,
                            fontSize = 14.sp,
                        )
                    }
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(SaathiColors.MintTrack),
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth(pct)
                                .height(10.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .background(barCol),
                        )
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            S.DAYS_OF_30.text(lang, mapOf("d" to SaathiTime.digits(lang, d.coerceAtMost(30).toString()))),
                            color = SaathiColors.Muted,
                            fontSize = 14.sp,
                        )
                        Text(
                            S.PER_DAY.text(lang, mapOf("n" to SaathiTime.digits(lang, perDay.toString()))),
                            color = SaathiColors.Muted,
                            fontSize = 14.sp,
                        )
                    }
                    if (d > LOW_STOCK_DAYS) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Outlined.Check, contentDescription = null, tint = SaathiColors.GreenDark, modifier = Modifier.size(16.dp))
                            Text(S.NO_ORDER_NEEDED.text(lang), color = SaathiColors.GreenDark, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    OutlineBigButton(
                        text = S.UPDATE_STOCK_BTN.text(lang),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) { sheet = MedSheet.StockEdit(med, tablets) }
                }
            }

            // 5. Link to PR #3 full Prescription & Schedule Form
            OutlineBigButton(
                text = S.OPEN_RX_FORM.text(lang),
                modifier = Modifier.fillMaxWidth(),
                icon = Icons.Outlined.EditNote,
            ) { vm.navigateTo(AppViewModel.Screen.PRESCRIPTION_FORM) }

            Spacer(Modifier.height(6.dp))
        }
    }

    sheet?.let { activeSheet ->
        Dialog(
            onDismissRequest = { if (!busy) sheet = null },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            SaathiBottomSheet(onDismiss = { if (!busy) sheet = null }) {
                when (activeSheet) {
                    is MedSheet.EditAlarm -> {
                        val isOn = Alarms.isSlotEnabled(context, activeSheet.time)
                        Text(
                            "${SaathiTime.formatSlot(lang, activeSheet.time)} — ${S.UPCOMING_ALARMS.text(lang)}",
                            color = SaathiColors.Text,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            activeSheet.meds.joinToString(", ") { medDisplayName(it) },
                            color = SaathiColors.Muted,
                            fontSize = 15.sp,
                        )
                        Row(
                            Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isOn) SaathiColors.GreenDeep else SaathiColors.AmberBadgeBg)
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                if (isOn) Icons.Outlined.NotificationsActive else Icons.Outlined.NotificationsOff,
                                contentDescription = null,
                                tint = if (isOn) SaathiColors.GreenDark else SaathiColors.Amber,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                if (isOn) S.ALARM_ON.text(lang) else S.ALARM_OFF.text(lang),
                                color = if (isOn) SaathiColors.GreenDark else SaathiColors.Amber,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        if (isOn) {
                            Text(S.ALARM_OFF_WARN.text(lang), color = SaathiColors.Muted, fontSize = 15.sp, lineHeight = 22.sp)
                            ButtonRow {
                                OutlineBigButton(S.KEEP_ON.text(lang), Modifier.weight(1f)) { sheet = null }
                                DangerBigButton(S.TURN_OFF.text(lang), Modifier.weight(1f)) {
                                    Alarms.setSlotEnabled(context, activeSheet.time, false, vm.state?.medicinesToday.orEmpty())
                                    alarmVersion++
                                    sheet = null
                                }
                            }
                        } else {
                            ButtonRow {
                                OutlineBigButton(S.CANCEL.text(lang), Modifier.weight(1f)) { sheet = null }
                                BigButton(S.TURN_ON.text(lang), Modifier.weight(1f)) {
                                    Alarms.setSlotEnabled(context, activeSheet.time, true, vm.state?.medicinesToday.orEmpty())
                                    alarmVersion++
                                    sheet = null
                                }
                            }
                        }
                    }

                    is MedSheet.OrderConfirm -> {
                        Text(S.CONFIRM_ORDER_TITLE.text(lang), color = SaathiColors.Text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Text(
                            S.CONFIRM_ORDER_DESC.text(
                                lang,
                                mapOf(
                                    "name" to medDisplayName(activeSheet.med),
                                    "q" to SaathiTime.digits(lang, activeSheet.qty30.toString()),
                                ),
                            ),
                            color = SaathiColors.Muted,
                            fontSize = 15.sp,
                            lineHeight = 22.sp,
                        )
                        ButtonRow {
                            OutlineBigButton(S.CANCEL.text(lang), Modifier.weight(1f), enabled = !busy) { sheet = null }
                            BigButton(
                                text = S.ORDER_BTN.text(lang),
                                modifier = Modifier.weight(1f),
                                enabled = !busy,
                                icon = Icons.Outlined.ShoppingCart,
                            ) {
                                busy = true
                                vm.orderMedicineRefill(activeSheet.med.id) { res ->
                                    busy = false
                                    sheet = null
                                    feedback = if (res.isSuccess) S.DONE_ORDERED.text(lang) else S.COULD_NOT.text(lang)
                                }
                            }
                        }
                    }

                    is MedSheet.StockEdit -> {
                        var count by remember(activeSheet.med.id) { mutableIntStateOf(activeSheet.initialTablets) }
                        Text(S.UPDATE_STOCK_BTN.text(lang), color = SaathiColors.Text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Text(
                            S.STOCK_SHEET_DESC.text(lang, mapOf("name" to medDisplayName(activeSheet.med))),
                            color = SaathiColors.Muted,
                            fontSize = 15.sp,
                            lineHeight = 22.sp,
                        )
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OutlinedButton(
                                onClick = { count = (count - 1).coerceAtLeast(0) },
                                shape = RoundedCornerShape(20.dp),
                                border = BorderStroke(1.5.dp, SaathiColors.Green),
                                modifier = Modifier.size(60.dp),
                                contentPadding = PaddingValues(0.dp),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = SaathiColors.Green),
                            ) { Text("−", fontSize = 28.sp, fontWeight = FontWeight.Bold) }

                            Text(
                                SaathiTime.digits(lang, count.toString()),
                                color = SaathiColors.Text,
                                fontSize = 38.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 24.dp),
                            )

                            OutlinedButton(
                                onClick = { count = (count + 1).coerceAtMost(1000) },
                                shape = RoundedCornerShape(20.dp),
                                border = BorderStroke(1.5.dp, SaathiColors.Green),
                                modifier = Modifier.size(60.dp),
                                contentPadding = PaddingValues(0.dp),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = SaathiColors.Green),
                            ) { Text("+", fontSize = 28.sp, fontWeight = FontWeight.Bold) }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(10, 30, 60).forEach { delta ->
                                OutlinedButton(
                                    onClick = { count = (count + delta).coerceAtMost(1000) },
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, SaathiColors.Border),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = SaathiColors.GreenDark),
                                ) {
                                    Text("+${SaathiTime.digits(lang, delta.toString())}", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        ButtonRow {
                            OutlineBigButton(S.CANCEL.text(lang), Modifier.weight(1f), enabled = !busy) { sheet = null }
                            BigButton(S.SAVE.text(lang), Modifier.weight(1f), enabled = !busy) {
                                busy = true
                                vm.updateMedicineStock(activeSheet.med.id, count) { res ->
                                    busy = false
                                    sheet = null
                                    if (res.isFailure) feedback = S.COULD_NOT.text(lang)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
