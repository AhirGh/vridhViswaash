package app.saathi.elder.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import app.saathi.elder.data.ApiException
import app.saathi.elder.data.ReportScanResponse
import app.saathi.elder.data.SaveMetricItem
import app.saathi.elder.data.SaveMetricsRequest
import app.saathi.elder.data.UnauthorizedException
import app.saathi.elder.data.WeeklyMetricStats
import app.saathi.elder.ocr.ImageUtil
import java.io.File
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class MetricPreset(val kind: String, val label: String, val unit: String, val dual: Boolean = false)

data class HealthMetricDraft(
    val id: Int,
    val kind: String = "bp",
    val label: String = "Blood Pressure",
    val valueText: String = "",
    val secondaryValueText: String = "",
    val unit: String = "mmHg",
    val context: String = "",
    val notes: String = "",
    val confidence: String = "manual",
    val confidenceScore: Int? = null,
    val confidenceReason: String = "",
)

/**
 * Pure health checkup metric helpers for validation, formatting, and report hydration.
 */
object HealthMetricsLogic {
    val PRESETS = listOf(
        MetricPreset("bp", "Blood Pressure", "mmHg", dual = true),
        MetricPreset("blood_sugar", "Blood Sugar", "mg/dL"),
        MetricPreset("heart_rate", "Heart Rate", "bpm"),
        MetricPreset("spo2", "Oxygen (SpO2)", "%"),
        MetricPreset("weight", "Weight", "kg"),
        MetricPreset("temperature", "Temperature", "°F"),
        MetricPreset("other", "Other metric", ""),
    )

    fun defaultUnitFor(kind: String): String =
        PRESETS.firstOrNull { it.kind == kind }?.unit ?: ""

    fun formatValue(value: Double, secondary: Double?, unit: String): String {
        val mainStr = if (value % 1.0 == 0.0) value.toInt().toString() else String.format(Locale.US, "%.1f", value)
        val combined = if (secondary != null) {
            val secStr = if (secondary % 1.0 == 0.0) secondary.toInt().toString() else String.format(Locale.US, "%.1f", secondary)
            "$mainStr/$secStr"
        } else {
            mainStr
        }
        return if (unit.isNotBlank()) "$combined $unit" else combined
    }

    fun draftsFromReportScan(scan: ReportScanResponse, nextId: () -> Int): List<HealthMetricDraft> {
        if (scan.metrics.isEmpty()) return listOf(HealthMetricDraft(id = nextId()))
        return scan.metrics.map { m ->
            HealthMetricDraft(
                id = nextId(),
                kind = m.kind,
                label = m.label,
                valueText = if (m.value % 1.0 == 0.0) m.value.toInt().toString() else m.value.toString(),
                secondaryValueText = m.secondaryValue?.let { s ->
                    if (s % 1.0 == 0.0) s.toInt().toString() else s.toString()
                }.orEmpty(),
                unit = m.unit.ifBlank { defaultUnitFor(m.kind) },
                context = m.context,
                confidence = m.confidence,
                confidenceScore = m.confidenceScore,
                confidenceReason = m.confidenceReason,
            )
        }
    }

    fun validateDrafts(
        drafts: List<HealthMetricDraft>,
        source: String,
        scanConfidence: String,
        userDoubleChecked: Boolean,
    ): String? {
        if (drafts.isEmpty()) return "Add at least one health measurement."
        if (source == "report_scan" && PrescriptionFormLogic.requiresForcedDoubleCheck(scanConfidence) && !userDoubleChecked) {
            return "Report reading confidence is ${scanConfidence.uppercase()}. Double-check the values and check the confirmation box before saving."
        }
        drafts.forEachIndexed { idx, d ->
            val label = d.label.trim().ifEmpty { "Reading #${idx + 1}" }
            if (d.label.trim().isEmpty()) return "Reading #${idx + 1} needs a metric name."
            val v = d.valueText.trim().toDoubleOrNull()
            if (v == null || !v.isFinite() || v <= 0.0 || v > 5000.0) {
                return if (d.kind == "bp") "Enter a valid systolic number (e.g. 120) for $label."
                else "Enter a valid positive reading for $label."
            }
            if (d.kind == "bp") {
                val s = d.secondaryValueText.trim().toDoubleOrNull()
                if (s == null || !s.isFinite() || s <= 0.0 || s > 5000.0) {
                    return "Enter a valid diastolic number (e.g. 80) for Blood Pressure."
                }
            }
        }
        return null
    }

    fun buildSaveRequest(
        drafts: List<HealthMetricDraft>,
        source: String,
        scanConfidence: String,
        scanConfidenceScore: Int?,
        userDoubleChecked: Boolean,
    ): SaveMetricsRequest {
        val items = drafts.map { d ->
            SaveMetricItem(
                kind = d.kind,
                label = d.label.trim(),
                value = d.valueText.trim().toDouble(),
                secondaryValue = d.secondaryValueText.trim().toDoubleOrNull(),
                unit = d.unit.trim().ifEmpty { defaultUnitFor(d.kind) },
                context = d.context.trim(),
                notes = d.notes.trim(),
                confidence = d.confidence,
                confidenceScore = d.confidenceScore,
            )
        }
        return SaveMetricsRequest(
            source = source,
            scanConfidence = scanConfidence,
            scanConfidenceScore = scanConfidenceScore,
            userVerified = userDoubleChecked || source == "manual" || !PrescriptionFormLogic.requiresForcedDoubleCheck(scanConfidence),
            metrics = items,
        )
    }
}

/**
 * Combines longitudinal progress tracking (Medicine Discipline + Weekly Statistical Health Metrics +
 * Ever-Taken Medicines count) with optional manual or Gemini-scanned health checkup logging.
 */
@Composable
fun HealthMetricsScreen(vm: AppViewModel) {
    val context = LocalContext.current
    val lang = vm.lang
    val scope = rememberCoroutineScope()
    val state = vm.state

    var nextDraftId by remember { mutableIntStateOf(2) }
    fun allocId(): Int = nextDraftId.also { nextDraftId += 1 }

    var drafts by remember { mutableStateOf(listOf(HealthMetricDraft(id = 1))) }
    var source by remember { mutableStateOf("manual") }
    var scanConfidence by remember { mutableStateOf("manual") }
    var scanConfidenceScore by remember { mutableStateOf<Int?>(null) }
    var scanCautionNote by remember { mutableStateOf("") }
    var userDoubleChecked by remember { mutableStateOf(false) }

    var scanning by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf<String?>(null) }
    var isFeedbackError by remember { mutableStateOf(false) }
    var captureUri by remember { mutableStateOf<Uri?>(null) }
    var showAllHistoryMeds by remember { mutableStateOf(false) }

    fun runReportScan(uri: Uri) {
        scanning = true
        feedback = null
        scope.launch {
            val b64 = withContext(Dispatchers.IO) { ImageUtil.jpegBase64(context, uri) }
            if (b64 == null) {
                isFeedbackError = true
                feedback = "Could not open that photo. You can still enter checkup numbers manually."
                scanning = false
                return@launch
            }
            runCatching { vm.api.scanHealthReport(b64) }
                .onSuccess { res ->
                    drafts = HealthMetricsLogic.draftsFromReportScan(res, ::allocId)
                    source = "report_scan"
                    scanConfidence = res.overallConfidence.lowercase()
                    scanConfidenceScore = res.overallConfidenceScore
                    scanCautionNote = res.cautionNote
                    userDoubleChecked = false
                    isFeedbackError = false
                    feedback = "Extracted ${res.metrics.size} reading(s) from photo. Review below before saving."
                }
                .onFailure { e ->
                    isFeedbackError = true
                    feedback = when {
                        e is UnauthorizedException -> "Please sign in first."
                        e is ApiException && e.message.orEmpty().contains("422") ->
                            "Could not find BP or blood sugar readings in that photo. Enter them manually below."
                        e is ApiException && e.message.orEmpty().contains("503") ->
                            "Report scan is turned off on the server (no Gemini key). Manual entry works offline or anytime."
                        else -> "Could not scan the report right now. You can log numbers manually below."
                    }
                }
            scanning = false
        }
    }

    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        if (ok) captureUri?.let { runReportScan(it) }
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let { runReportScan(it) }
    }

    fun updateDraft(id: Int, fn: (HealthMetricDraft) -> HealthMetricDraft) {
        drafts = drafts.map { if (it.id == id) fn(it) else it }
    }

    fun resetManual() {
        drafts = listOf(HealthMetricDraft(id = allocId()))
        source = "manual"
        scanConfidence = "manual"
        scanConfidenceScore = null
        scanCautionNote = ""
        userDoubleChecked = false
    }

    val needsForcedConfirm = source == "report_scan" && PrescriptionFormLogic.requiresForcedDoubleCheck(scanConfidence)
    val canSave = !saving && !scanning && (!needsForcedConfirm || userDoubleChecked)

    Column(Modifier.fillMaxSize()) {
        SaathiTopBar(
            title = S.METRICS_TITLE.text(lang),
            subtitle = S.METRICS_SUBTITLE.text(lang),
        ) {
            RoundIconButton(Icons.Outlined.Close, S.CLOSE.text(lang)) {
                vm.screen = AppViewModel.Screen.HOME
            }
        }

        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // 1. Medicine Discipline Dashboard Card
            val disc = state?.medicineDiscipline
            if (disc != null) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .saathiGlassCard(
                            SaathiShapes.Card,
                            elevation = 16.dp,
                            borderColor = SaathiColors.GreenLine,
                            topAlpha = 0.92f,
                            bottomAlpha = 0.80f,
                        )
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SectionLabel(S.METRICS_DISCIPLINE_7D.text(lang))
                        Text(
                            S.METRICS_STREAK.text(lang, mapOf("d" to SaathiTime.digits(lang, disc.streakDays.toString()))),
                            color = SaathiColors.GreenDark,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(SaathiShapes.Chip)
                                .background(SaathiColors.GreenDeep)
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }

                    Text(
                        S.METRICS_ADHERENCE.text(lang, mapOf("p" to SaathiTime.digits(lang, disc.adherencePercent.toString()))),
                        color = if (disc.adherencePercent >= 80) SaathiColors.Green else SaathiColors.Amber,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        S.METRICS_COUNTS.text(
                            lang,
                            mapOf(
                                "taken" to SaathiTime.digits(lang, disc.takenDoses.toString()),
                                "sched" to SaathiTime.digits(lang, disc.scheduledDoses.toString()),
                                "snoozed" to SaathiTime.digits(lang, disc.snoozedDoses.toString()),
                                "missed" to SaathiTime.digits(lang, disc.missedDoses.toString()),
                            ),
                        ),
                        color = SaathiColors.Muted,
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                    )

                    // 7-day bar graph (clean 0 dp fill on 0% days)
                    if (disc.dailyBreakdown.isNotEmpty()) {
                        Row(
                            Modifier.fillMaxWidth().padding(top = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.Bottom,
                        ) {
                            disc.dailyBreakdown.forEach { day ->
                                Column(
                                    Modifier.weight(1f),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Box(
                                        Modifier
                                            .width(26.dp)
                                            .height(66.dp)
                                            .clip(SaathiShapes.Chip)
                                            .background(SaathiColors.MintTrack)
                                            .border(1.dp, Color.White.copy(alpha = 0.85f), SaathiShapes.Chip),
                                        contentAlignment = Alignment.BottomCenter,
                                    ) {
                                        val fillDp = if (day.percent <= 0) 0.dp else ((day.percent.coerceIn(10, 100) / 100f) * 62f).dp
                                        if (fillDp > 0.dp) {
                                            Box(
                                                Modifier
                                                    .fillMaxWidth()
                                                    .height(fillDp)
                                                    .clip(SaathiShapes.Chip)
                                                    .background(
                                                        if (day.scheduled == 0 || day.percent >= 80) {
                                                            Brush.verticalGradient(listOf(SaathiColors.GreenBright, SaathiColors.GreenMid))
                                                        } else {
                                                            Brush.verticalGradient(listOf(Color(0xFFE09D30), SaathiColors.AmberAccent))
                                                        },
                                                    ),
                                            )
                                        }
                                    }
                                    Text(day.dayLabel, color = SaathiColors.Muted, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                }
                            }
                        }
                    }

                    if (disc.slotBreakdown.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            disc.slotBreakdown.forEach { slot ->
                                Text(
                                    "• ${slot.slot}: ${slot.taken}/${slot.scheduled} (${slot.percent}%)",
                                    color = SaathiColors.Text,
                                    fontSize = 14.sp,
                                )
                            }
                        }
                    }

                    Hairline()

                    val allHistory = state.medicineHistory
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 44.dp)
                            .clickable { showAllHistoryMeds = !showAllHistoryMeds },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "${allHistory.size} unique medicines ever tracked · ${disc.savedPrescriptionsCount} Rx forms",
                            color = SaathiColors.Text,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            if (showAllHistoryMeds) "Hide" else "View",
                            color = SaathiColors.Green,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    AnimatedVisibility(visible = showAllHistoryMeds) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            allHistory.forEach { h ->
                                Text(
                                    "• ${h.name} ${h.dose}".trim() +
                                        " (${h.totalDosesTaken}x taken · ${h.prescriptionCount}x saved)",
                                    color = SaathiColors.Muted,
                                    fontSize = 14.sp,
                                    lineHeight = 20.sp,
                                )
                            }
                        }
                    }
                }
            }

            // 2. Weekly Statistical Health Metrics Section
            Column(
                Modifier
                    .fillMaxWidth()
                    .saathiGlassCard(SaathiShapes.Card)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SectionLabel(S.METRICS_WEEKLY_STATS.text(lang))
                val weekly = state?.weeklyMetrics.orEmpty()
                if (weekly.isEmpty()) {
                    Text(
                        "No readings logged this week. Tracking BP, blood sugar, or weight is optional — add one below or scan a checkup report anytime.",
                        color = SaathiColors.Muted,
                        fontSize = 15.sp,
                        lineHeight = 21.sp,
                    )
                } else {
                    weekly.forEach { w ->
                        WeeklyStatRowCard(w)
                    }
                }
            }

            // Feedback banner
            AnimatedVisibility(visible = feedback != null) {
                feedback?.let { msg ->
                    val mod = if (isFeedbackError) {
                        Modifier.fillMaxWidth().saathiCautionCard(SaathiShapes.Small, elevation = 4.dp)
                    } else {
                        Modifier.fillMaxWidth().saathiMintCard(SaathiShapes.Small, elevation = 4.dp)
                    }
                    Text(
                        msg,
                        color = if (isFeedbackError) SaathiColors.Amber else SaathiColors.GreenDark,
                        fontSize = 15.sp,
                        lineHeight = 21.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = mod.padding(14.dp),
                    )
                }
            }

            // 3. Optional Checkup Logger (Gemini Report Scan + Manual Inputs)
            Column(
                Modifier
                    .fillMaxWidth()
                    .saathiGlassCard(SaathiShapes.Card)
                    .animateContentSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SectionLabel(S.METRICS_LOG_TITLE.text(lang))
                Text(
                    "Enter BP, blood sugar, or other readings manually, or snap/upload a lab report or meter photo for Gemini to read.",
                    color = SaathiColors.Muted,
                    fontSize = 15.sp,
                    lineHeight = 21.sp,
                )

                if (scanning) {
                    Column(
                        Modifier.fillMaxWidth().padding(vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CircularProgressIndicator(color = SaathiColors.Green, trackColor = SaathiColors.GreenDeep)
                        Text("Gemini is reading checkup metrics…", color = SaathiColors.Text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    }
                } else {
                    OutlineBigButton("Take report / meter photo", Modifier.fillMaxWidth(), icon = Icons.Outlined.PhotoCamera) {
                        runCatching {
                            val file = File(context.cacheDir, "scan/report.jpg").also { it.parentFile?.mkdirs() }
                            val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
                            captureUri = uri
                            camera.launch(uri)
                        }.onFailure {
                            isFeedbackError = true
                            feedback = "Camera unavailable. Choose a report photo from gallery instead."
                        }
                    }
                    OutlineBigButton("Upload report from gallery", Modifier.fillMaxWidth(), icon = Icons.Outlined.Image) {
                        gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }
                }

                if (source == "report_scan") {
                    val isHigh = scanConfidence == "high"
                    val confColor = if (isHigh) SaathiColors.Green else SaathiColors.Amber
                    val boxMod = if (isHigh) {
                        Modifier.fillMaxWidth().saathiMintCard(SaathiShapes.Small, elevation = 2.dp)
                    } else {
                        Modifier.fillMaxWidth().saathiCautionCard(SaathiShapes.Small, elevation = 2.dp)
                    }
                    Column(
                        boxMod.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            "Report OCR confidence: ${scanConfidence.uppercase()} (${scanConfidenceScore ?: 60}%)",
                            color = confColor,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        LinearProgressIndicator(
                            progress = { ((scanConfidenceScore ?: 60).coerceIn(0, 100) / 100f) },
                            modifier = Modifier.fillMaxWidth().height(7.dp).clip(SaathiShapes.Pill),
                            color = confColor,
                            trackColor = if (isHigh) SaathiColors.MintTrack else SaathiColors.AmberBadgeBg,
                        )
                        if (scanCautionNote.isNotBlank()) {
                            Text(scanCautionNote, color = SaathiColors.Text, fontSize = 14.sp, lineHeight = 20.sp)
                        }
                        Text(
                            "Switch back to manual entry",
                            color = SaathiColors.Green,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.clickable { resetManual() }.padding(top = 4.dp),
                        )
                    }
                }

                drafts.forEachIndexed { idx, draft ->
                    MetricDraftEditorCard(
                        index = idx,
                        draft = draft,
                        canRemove = drafts.size > 1,
                        fromScan = source == "report_scan",
                        onChange = { updated ->
                            feedback = null
                            updateDraft(draft.id) { updated }
                        },
                        onRemove = { drafts = drafts.filterNot { it.id == draft.id } },
                    )
                }

                OutlineBigButton("Add another reading", Modifier.fillMaxWidth(), icon = Icons.Outlined.Add) {
                    drafts = drafts + HealthMetricDraft(id = allocId(), kind = "blood_sugar", label = "Blood Sugar", unit = "mg/dL")
                }

                AnimatedVisibility(visible = needsForcedConfirm) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .saathiCautionCard(SaathiShapes.Small, elevation = 2.dp)
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = SaathiColors.Amber, modifier = Modifier.size(22.dp))
                            Text(
                                "Double-check required before saving",
                                color = SaathiColors.Amber,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(SaathiShapes.Small)
                                .background(if (userDoubleChecked) SaathiColors.GreenDeep else Color.White.copy(alpha = 0.72f))
                                .border(1.dp, if (userDoubleChecked) SaathiColors.GreenLine else SaathiColors.AmberLine, SaathiShapes.Small)
                                .clickable { userDoubleChecked = !userDoubleChecked }
                                .padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = userDoubleChecked,
                                onCheckedChange = { userDoubleChecked = it },
                                colors = CheckboxDefaults.colors(checkedColor = SaathiColors.Green, uncheckedColor = SaathiColors.Amber, checkmarkColor = Color.White),
                            )
                            Text(
                                "I verified every reading and unit against my report.",
                                color = SaathiColors.Text,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }

                BigButton(
                    text = when {
                        saving -> "Saving checkup…"
                        needsForcedConfirm && !userDoubleChecked -> "Confirm check box above to save"
                        else -> S.METRICS_SAVE_BTN.text(lang)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = canSave,
                    icon = if (canSave && !saving) Icons.Outlined.CheckCircle else null,
                ) {
                    val err = HealthMetricsLogic.validateDrafts(drafts, source, scanConfidence, userDoubleChecked)
                    if (err != null) {
                        isFeedbackError = true
                        feedback = err
                        return@BigButton
                    }
                    saving = true
                    feedback = null
                    val req = HealthMetricsLogic.buildSaveRequest(drafts, source, scanConfidence, scanConfidenceScore, userDoubleChecked)
                    scope.launch {
                        runCatching { vm.api.saveHealthMetrics(req) }
                            .onSuccess {
                                vm.refresh()
                                resetManual()
                                isFeedbackError = false
                                feedback = "Checkup logged and synced to your weekly statistics dashboard."
                            }
                            .onFailure { e ->
                                isFeedbackError = true
                                feedback = (e as? ApiException)?.message?.substringAfter(": ")
                                    ?: "Could not reach server to save checkup reading."
                            }
                        saving = false
                    }
                }
            }

            // 4. Recent logged checkup items
            val recent = state?.healthMetrics.orEmpty()
            if (recent.isNotEmpty()) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .saathiGlassCard(SaathiShapes.Card)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SectionLabel(S.METRICS_RECENT_TITLE.text(lang, mapOf("n" to SaathiTime.digits(lang, recent.size.toString()))))
                    recent.take(8).forEach { m ->
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .clip(SaathiShapes.Small)
                                .background(Color(0xFFF9FBFA))
                                .border(1.dp, SaathiColors.Border, SaathiShapes.Small)
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Text(
                                "${m.label}: ${HealthMetricsLogic.formatValue(m.value, m.secondaryValue, m.unit)}",
                                color = SaathiColors.Text,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                listOfNotNull(
                                    m.date,
                                    m.context.takeIf { it.isNotBlank() },
                                    if (m.source == "report_scan") "AI report" else "Manual",
                                ).joinToString(" · "),
                                color = SaathiColors.Muted,
                                fontSize = 14.sp,
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun WeeklyStatRowCard(w: WeeklyMetricStats) {
    val avgDisplay = HealthMetricsLogic.formatValue(w.avgValue, w.avgSecondary, w.unit)
    val latestDisplay = HealthMetricsLogic.formatValue(w.latestValue, w.latestSecondary, w.unit)
    val rangeDisplay = if (w.minSecondary != null && w.maxSecondary != null) {
        "${w.minValue.roundToInt()}–${w.maxValue.roundToInt()} / ${w.minSecondary.roundToInt()}–${w.maxSecondary.roundToInt()} ${w.unit}"
    } else {
        "${w.minValue} – ${w.maxValue} ${w.unit}".trim()
    }
    val deltaLabel = w.deltaFromLastWeek?.let { d ->
        val sign = if (d > 0) "+" else ""
        "$sign$d vs prior 7d"
    } ?: "First tracked week"

    Column(
        Modifier
            .fillMaxWidth()
            .clip(SaathiShapes.Small)
            .background(Color(0xFFF9FBFA))
            .border(1.dp, SaathiColors.Border, SaathiShapes.Small)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(w.label, color = SaathiColors.Text, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Text(
                "${w.readingCount} in 7d",
                color = SaathiColors.GreenDark,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(SaathiShapes.Chip)
                    .background(SaathiColors.GreenDeep)
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            )
        }
        Text("Weekly avg: $avgDisplay", color = SaathiColors.Green, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Text("Latest (${w.latestDate}): $latestDisplay", color = SaathiColors.Text, fontSize = 14.sp)
        Text("Range: $rangeDisplay · $deltaLabel", color = SaathiColors.Muted, fontSize = 14.sp)
    }
}

@Composable
private fun MetricDraftEditorCard(
    index: Int,
    draft: HealthMetricDraft,
    canRemove: Boolean,
    fromScan: Boolean,
    onChange: (HealthMetricDraft) -> Unit,
    onRemove: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(SaathiShapes.Small)
            .background(Color(0xFFF9FBFA))
            .border(1.dp, SaathiColors.Border, SaathiShapes.Small)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (fromScan) "Reading #${index + 1} (${draft.confidence.uppercase()})" else "Reading #${index + 1}",
                color = SaathiColors.Text,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
            )
            if (canRemove) {
                OutlinedButton(
                    onClick = onRemove,
                    shape = SaathiShapes.Pill,
                    border = BorderStroke(1.dp, SaathiColors.RedLine),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    modifier = Modifier.heightIn(min = 42.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = SaathiColors.RedBg,
                        contentColor = SaathiColors.Red,
                    ),
                ) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Remove", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // 2-per-row metric preset picker
        HealthMetricsLogic.PRESETS.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { preset ->
                    val selected = draft.kind == preset.kind
                    Box(
                        Modifier
                            .weight(1f)
                            .heightIn(min = 44.dp)
                            .clip(SaathiShapes.Small)
                            .background(if (selected) SaathiColors.GreenDeep else Color.White)
                            .border(1.dp, if (selected) SaathiColors.Green else SaathiColors.Border, SaathiShapes.Small)
                            .clickable {
                                onChange(
                                    draft.copy(
                                        kind = preset.kind,
                                        label = if (preset.kind == "other") "" else preset.label,
                                        unit = preset.unit,
                                        secondaryValueText = if (preset.dual) draft.secondaryValueText else "",
                                    ),
                                )
                            }
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            preset.label,
                            color = if (selected) SaathiColors.GreenDark else SaathiColors.Text,
                            fontSize = 14.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        )
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }

        if (draft.kind == "other") {
            MetricField(draft.label, { onChange(draft.copy(label = it)) }, "Checkup name", "e.g. HbA1c, Creatinine")
        }

        if (draft.kind == "bp") {
            MetricField(
                value = draft.valueText,
                onValueChange = { onChange(draft.copy(valueText = filterDecimal(it))) },
                label = "Systolic (upper number, mmHg)",
                placeholder = "e.g. 124",
                keyboardType = KeyboardType.Number,
            )
            MetricField(
                value = draft.secondaryValueText,
                onValueChange = { onChange(draft.copy(secondaryValueText = filterDecimal(it))) },
                label = "Diastolic (lower number, mmHg)",
                placeholder = "e.g. 80",
                keyboardType = KeyboardType.Number,
            )
        } else {
            MetricField(
                value = draft.valueText,
                onValueChange = { onChange(draft.copy(valueText = filterDecimal(it))) },
                label = "Reading value",
                placeholder = when (draft.kind) {
                    "blood_sugar" -> "e.g. 112"
                    "heart_rate" -> "e.g. 74"
                    "spo2" -> "e.g. 98"
                    "weight" -> "e.g. 62.5"
                    else -> "Enter number"
                },
                keyboardType = KeyboardType.Decimal,
            )
            MetricField(
                value = draft.unit,
                onValueChange = { onChange(draft.copy(unit = it)) },
                label = "Unit",
                placeholder = "e.g. mg/dL, bpm, %, kg",
            )
        }

        if (draft.kind == "blood_sugar") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Fasting", "After meal", "Random").forEach { ctxOption ->
                    val chosen = draft.context.equals(ctxOption, ignoreCase = true)
                    Box(
                        Modifier
                            .weight(1f)
                            .heightIn(min = 44.dp)
                            .clip(SaathiShapes.Small)
                            .background(if (chosen) SaathiColors.GreenDeep else Color.White)
                            .border(1.dp, if (chosen) SaathiColors.Green else SaathiColors.Border, SaathiShapes.Small)
                            .clickable { onChange(draft.copy(context = ctxOption)) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            ctxOption,
                            color = if (chosen) SaathiColors.GreenDark else SaathiColors.Text,
                            fontSize = 14.sp,
                            fontWeight = if (chosen) FontWeight.Bold else FontWeight.Medium,
                        )
                    }
                }
            }
        }

        MetricField(
            value = draft.notes,
            onValueChange = { onChange(draft.copy(notes = it)) },
            label = "Notes (optional)",
            placeholder = "e.g. Clinic checkup or morning resting",
        )
    }
}

private fun filterDecimal(raw: String): String {
    var dotSeen = false
    return buildString {
        for (c in raw) {
            if (c.isDigit()) append(c)
            else if (c == '.' && !dotSeen) {
                dotSeen = true
                append(c)
            }
        }
    }.take(8)
}

@Composable
private fun MetricField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    keyboardType: KeyboardType = KeyboardType.Text,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        placeholder = { Text(placeholder) },
        singleLine = true,
        shape = SaathiShapes.Small,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        modifier = Modifier.fillMaxWidth(),
        colors = saathiFieldColors(),
    )
}
