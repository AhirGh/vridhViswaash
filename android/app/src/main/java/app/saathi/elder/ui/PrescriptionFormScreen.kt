package app.saathi.elder.ui

import android.app.TimePickerDialog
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import app.saathi.elder.data.MedicineHistoryEntry
import app.saathi.elder.data.SavePrescriptionMed
import app.saathi.elder.data.SavePrescriptionRequest
import app.saathi.elder.data.SavePrescriptionResponse
import app.saathi.elder.data.ScanRecord
import app.saathi.elder.data.ScanReply
import app.saathi.elder.data.UnauthorizedException
import app.saathi.elder.ocr.ImageUtil
import java.io.File
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Editable UI draft of a single medication and its multi-time daily schedule. */
data class MedicationDraft(
    val id: Int,
    val name: String = "",
    val dose: String = "",
    val timesPerDayText: String = "1",
    val times: List<String> = listOf("08:00"),
    val instructions: String = "",
    val durationDaysText: String = "30",
    val confidence: String = "manual",
    val confidenceScore: Int? = null,
    val confidenceReason: String = "",
)

/**
 * Pure form helpers for multi-time scheduling, cautious confidence gating, and validation.
 * Kept Android-free so JVM unit tests verify every scheduling and safety invariant.
 */
object PrescriptionFormLogic {
    private val TIME_REGEX = Regex("^(\\d{1,2}):(\\d{2})$")
    val DEFAULT_SLOTS = listOf("08:00", "21:00", "14:00", "18:00", "12:00", "16:00", "20:00", "23:00")
    const val MAX_DAILY_TIMES = 8

    fun normalizeClockTime(raw: String): String? {
        val m = TIME_REGEX.matchEntire(raw.trim()) ?: return null
        val h = m.groupValues[1].toIntOrNull() ?: return null
        val min = m.groupValues[2].toIntOrNull() ?: return null
        if (h !in 0..23 || min !in 0..59) return null
        return String.format(Locale.US, "%02d:%02d", h, min)
    }

    fun formatTime12h(hhmm: String): String {
        val norm = normalizeClockTime(hhmm) ?: return hhmm
        val parts = norm.split(':')
        val h24 = parts[0].toInt()
        val m = parts[1].toInt()
        val amPm = if (h24 < 12) "AM" else "PM"
        val h12 = when {
            h24 == 0 -> 12
            h24 > 12 -> h24 - 12
            else -> h24
        }
        return String.format(Locale.US, "%d:%02d %s", h12, m, amPm)
    }

    /**
     * Keeps existing customized dose slots intact while expanding or trimming to [targetCount] (0..8).
     */
    fun syncTimeSlotCount(currentTimes: List<String>, targetCount: Int): List<String> {
        val clamped = targetCount.coerceIn(0, MAX_DAILY_TIMES)
        if (clamped == 0) return emptyList()
        if (clamped <= currentTimes.size) return currentTimes.take(clamped)
        val out = currentTimes.toMutableList()
        for (candidate in DEFAULT_SLOTS) {
            if (out.size >= clamped) break
            if (candidate !in out) out += candidate
        }
        var hour = 9
        while (out.size < clamped && hour <= 22) {
            val fallback = String.format(Locale.US, "%02d:00", hour)
            if (fallback !in out) out += fallback
            hour++
        }
        return out
    }

    /** Forced user double-check is required whenever Gemini visual parsing returns medium or low confidence. */
    fun requiresForcedDoubleCheck(confidence: String): Boolean {
        val c = confidence.trim().lowercase()
        return c == "medium" || c == "low"
    }

    fun validateDrafts(
        meds: List<MedicationDraft>,
        scanConfidence: String,
        userDoubleChecked: Boolean,
    ): String? {
        if (meds.isEmpty()) return "Add at least one medication."
        if (requiresForcedDoubleCheck(scanConfidence) && !userDoubleChecked) {
            return "Parsing confidence is ${scanConfidence.uppercase()}. Double-check the fields and check the confirmation box below before saving."
        }
        meds.forEachIndexed { idx, m ->
            val label = m.name.trim().ifEmpty { "Medicine #${idx + 1}" }
            if (m.name.trim().isEmpty()) return "Medicine #${idx + 1} needs a medication name."
            if (m.dose.trim().isEmpty()) return "Please enter the dosage for $label (e.g. 500 mg tablet)."
            val count = m.timesPerDayText.trim().toIntOrNull()
            if (count == null || count !in 0..MAX_DAILY_TIMES) {
                return "Times per day for $label must be between 0 and $MAX_DAILY_TIMES."
            }
            m.times.forEachIndexed { tIdx, t ->
                if (normalizeClockTime(t) == null) {
                    return "Dose #${tIdx + 1} time '$t' for $label is invalid. Use HH:MM (e.g. 08:00 or 21:00)."
                }
            }
            val durText = m.durationDaysText.trim()
            if (durText.isNotEmpty()) {
                val dur = durText.toIntOrNull()
                if (dur == null || dur !in 1..365) {
                    return "Course days for $label must be between 1 and 365."
                }
            }
        }
        return null
    }

    fun buildSaveRequest(
        prescriptionName: String,
        doctorNotes: String,
        pendingActionId: String?,
        scanConfidence: String,
        scanConfidenceScore: Int?,
        userDoubleChecked: Boolean,
        meds: List<MedicationDraft>,
    ): SavePrescriptionRequest {
        val cleanedMeds = meds.map { m ->
            val normalizedTimes = m.times.mapNotNull { normalizeClockTime(it) }.distinct().sorted()
            val timesPerDay = m.timesPerDayText.trim().toIntOrNull()?.coerceIn(0, MAX_DAILY_TIMES)
                ?: normalizedTimes.size
            val duration = m.durationDaysText.trim().toIntOrNull()?.coerceIn(1, 365) ?: 30
            SavePrescriptionMed(
                name = m.name.trim(),
                dose = m.dose.trim(),
                timesPerDay = maxOf(normalizedTimes.size, timesPerDay),
                times = normalizedTimes,
                instructions = m.instructions.trim(),
                durationDays = duration,
                confidence = m.confidence,
                confidenceScore = m.confidenceScore,
            )
        }
        return SavePrescriptionRequest(
            prescriptionName = prescriptionName.trim(),
            doctor = "",
            notes = doctorNotes.trim(),
            pendingActionId = pendingActionId,
            scanConfidence = scanConfidence,
            scanConfidenceScore = scanConfidenceScore,
            userVerified = userDoubleChecked || !requiresForcedDoubleCheck(scanConfidence),
            medicines = cleanedMeds,
        )
    }

    fun draftsFromScan(reply: ScanReply, nextId: () -> Int): List<MedicationDraft> {
        val meds = reply.prescription.medicines
        if (meds.isEmpty()) return listOf(MedicationDraft(id = nextId()))
        return meds.map { m ->
            val times = m.times.ifEmpty { listOf("08:00") }
            val count = maxOf(m.timesPerDay, times.size).coerceIn(0, MAX_DAILY_TIMES)
            val synced = syncTimeSlotCount(times, count)
            MedicationDraft(
                id = nextId(),
                name = m.name,
                dose = m.dose,
                timesPerDayText = synced.size.toString(),
                times = synced,
                instructions = m.instructions,
                durationDaysText = (m.durationDays ?: 30).toString(),
                confidence = m.confidence,
                confidenceScore = m.confidenceScore,
                confidenceReason = m.confidenceReason,
            )
        }
    }

    fun draftFromHistoryEntry(entry: MedicineHistoryEntry, nextId: () -> Int): MedicationDraft {
        val times = entry.lastTimes.ifEmpty { listOf("08:00") }
        val synced = syncTimeSlotCount(times, times.size.coerceIn(0, MAX_DAILY_TIMES))
        return MedicationDraft(
            id = nextId(),
            name = entry.name,
            dose = entry.dose,
            timesPerDayText = synced.size.toString(),
            times = synced,
            instructions = entry.lastInstructions,
            durationDaysText = entry.lastDurationDays.coerceIn(1, 365).toString(),
            confidence = "manual",
        )
    }

    fun draftsFromSavedPrescription(rx: ScanRecord, nextId: () -> Int): List<MedicationDraft> {
        if (rx.medicines.isEmpty()) return listOf(MedicationDraft(id = nextId()))
        return rx.medicines.map { m ->
            val times = m.times.ifEmpty { listOf("08:00") }
            val count = maxOf(m.timesPerDay, times.size).coerceIn(0, MAX_DAILY_TIMES)
            val synced = syncTimeSlotCount(times, count)
            MedicationDraft(
                id = nextId(),
                name = m.name,
                dose = m.dose,
                timesPerDayText = synced.size.toString(),
                times = synced,
                instructions = m.instructions,
                durationDaysText = (m.durationDays ?: 30).toString(),
                confidence = "manual",
            )
        }
    }
}

/**
 * Extra form-based page for prescription entry & medication routine building:
 * - Full manual entry and schedule editing (name of prescription, medication, dosage, times/day, multiple dose times).
 * - Optional Gemini visual extraction from photo upload/camera, paired with cautious confidence scoring.
 * - Mandatory user double-check gate when confidence is Medium or Low.
 */
@Composable
fun PrescriptionFormScreen(vm: AppViewModel) {
    val context = LocalContext.current
    val lang = vm.lang
    val scope = rememberCoroutineScope()

    var nextMedId by remember { mutableIntStateOf(2) }
    fun allocId(): Int = nextMedId.also { nextMedId += 1 }

    var prescriptionName by remember { mutableStateOf("") }
    var doctorNotes by remember { mutableStateOf("") }
    var meds by remember { mutableStateOf(listOf(MedicationDraft(id = 1))) }

    var scanConfidence by remember { mutableStateOf("manual") }
    var scanConfidenceScore by remember { mutableStateOf<Int?>(null) }
    var scanCautionNote by remember { mutableStateOf("") }
    var pendingActionId by remember { mutableStateOf<String?>(null) }
    var userDoubleChecked by remember { mutableStateOf(false) }

    var scanning by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var savedResult by remember { mutableStateOf<SavePrescriptionResponse?>(null) }
    var captureUri by remember { mutableStateOf<Uri?>(null) }

    fun friendlyScanError(e: Throwable): String = when {
        e is UnauthorizedException -> "Please sign in first."
        e is ApiException && e.message.orEmpty().contains("422") ->
            "Could not extract medicines clearly from this image. Try brighter flat lighting or enter the routine manually below."
        e is ApiException && e.message.orEmpty().contains("503") ->
            "Gemini scan is switched off on the server (no Gemini key). You can still enter the prescription manually below."
        else -> "Could not read the image right now. Check the server connection or enter fields manually."
    }

    fun applyScanReply(reply: ScanReply) {
        val rx = reply.prescription
        val autoTitle = rx.title.ifBlank {
            listOfNotNull(rx.doctor.takeIf { it.isNotBlank() }, rx.issuedOn.takeIf { it.isNotBlank() })
                .joinToString(" · ")
        }
        if (autoTitle.isNotBlank()) prescriptionName = autoTitle
        if (rx.notes.isNotBlank()) doctorNotes = rx.notes
        meds = PrescriptionFormLogic.draftsFromScan(reply, ::allocId)
        scanConfidence = reply.overallConfidence.lowercase().ifBlank { rx.overallConfidence }
        scanConfidenceScore = reply.overallConfidenceScore
        scanCautionNote = reply.cautionNote.ifBlank { rx.cautionNote }
        pendingActionId = reply.pending.id
        // Force fresh explicit double-check after every medium/low scan.
        userDoubleChecked = false
    }

    fun runScan(uri: Uri) {
        scanning = true
        errorMsg = null
        savedResult = null
        scope.launch {
            val b64 = withContext(Dispatchers.IO) { ImageUtil.jpegBase64(context, uri) }
            if (b64 == null) {
                errorMsg = "Could not open that image. Try another photo or enter details manually."
                scanning = false
                return@launch
            }
            runCatching { vm.api.scanPrescription(b64) }
                .onSuccess { applyScanReply(it) }
                .onFailure { errorMsg = friendlyScanError(it) }
            scanning = false
        }
    }

    fun resetToManual() {
        prescriptionName = ""
        doctorNotes = ""
        meds = listOf(MedicationDraft(id = allocId()))
        scanConfidence = "manual"
        scanConfidenceScore = null
        scanCautionNote = ""
        pendingActionId = null
        userDoubleChecked = false
        errorMsg = null
        savedResult = null
    }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        if (ok) captureUri?.let { runScan(it) }
    }
    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let { runScan(it) }
    }

    fun updateMed(id: Int, transform: (MedicationDraft) -> MedicationDraft) {
        meds = meds.map { if (it.id == id) transform(it) else it }
    }

    val needsForcedConfirm = PrescriptionFormLogic.requiresForcedDoubleCheck(scanConfidence)
    val canSave = !saving && !scanning && (!needsForcedConfirm || userDoubleChecked)

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Top header bar
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f).padding(end = 10.dp)) {
                Text(
                    S.RX_FORM_TITLE.text(lang),
                    color = SaathiColors.Text,
                    fontSize = 24.sp,
                    lineHeight = 30.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    "Upload a prescription or build a custom daily routine",
                    color = SaathiColors.Muted,
                    fontSize = 14.sp,
                    lineHeight = 19.sp,
                )
            }
            RoundIconButton(Icons.Outlined.Close, S.CLOSE.text(lang)) {
                vm.screen = AppViewModel.Screen.HOME
            }
        }

        AnimatedVisibility(visible = errorMsg != null) {
            errorMsg?.let { msg ->
                Text(
                    msg,
                    color = SaathiColors.Amber,
                    fontSize = 15.sp,
                    lineHeight = 21.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(SaathiShapes.Small)
                        .background(SaathiColors.AmberBg)
                        .border(1.dp, SaathiColors.AmberLine, SaathiShapes.Small)
                        .padding(14.dp),
                )
            }
        }

        // Saved confirmation view
        savedResult?.let { done ->
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(SaathiShapes.Card)
                    .background(SaathiColors.GreenDeep)
                    .border(1.5.dp, SaathiColors.GreenLine, SaathiShapes.Card)
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = SaathiColors.Green, modifier = Modifier.size(28.dp))
                    Text(
                        done.prescription.title.ifBlank { "Prescription saved" },
                        color = SaathiColors.Text,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Text(
                    S.RX_FORM_SAVED.text(lang),
                    color = SaathiColors.Text,
                    fontSize = 16.sp,
                    lineHeight = 23.sp,
                )
                if (done.added.isNotEmpty() || done.updated.isNotEmpty()) {
                    Text(
                        buildString {
                            if (done.added.isNotEmpty()) append("Added: ${done.added.joinToString(", ")}. ")
                            if (done.updated.isNotEmpty()) append("Updated: ${done.updated.joinToString(", ")}.")
                        }.trim(),
                        color = SaathiColors.Muted,
                        fontSize = 15.sp,
                        lineHeight = 21.sp,
                    )
                }
                BigButton(S.BACK_HOME.text(lang), Modifier.fillMaxWidth()) {
                    vm.screen = AppViewModel.Screen.HOME
                }
                OutlineBigButton("Add another prescription", Modifier.fillMaxWidth()) {
                    resetToManual()
                }
            }
            return@Column
        }

        // 1. Optional Gemini Vision Prescription Upload Section
        Column(
            Modifier
                .fillMaxWidth()
                .clip(SaathiShapes.Card)
                .background(SaathiColors.Surface)
                .border(1.dp, SaathiColors.Border2, SaathiShapes.Card)
                .animateContentSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SectionLabel("Gemini prescription reader (optional)")
            Text(
                "Upload a prescription photo to fill the form automatically, or skip this and type your routine manually below.",
                color = SaathiColors.Text,
                fontSize = 15.sp,
                lineHeight = 21.sp,
            )

            if (scanning) {
                Column(
                    Modifier.fillMaxWidth().padding(vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CircularProgressIndicator(color = SaathiColors.Green, trackColor = SaathiColors.GreenDeep)
                    Text("Gemini is carefully reading the prescription…", color = SaathiColors.Text, fontSize = 16.sp)
                }
            } else {
                // Vertically stacked so labels never wrap awkwardly on narrow mobile screens
                BigButton(
                    text = S.TAKE_PHOTO.text(lang),
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !saving,
                    icon = Icons.Outlined.PhotoCamera,
                ) {
                    runCatching {
                        val file = File(context.cacheDir, "scan/rx.jpg").also { it.parentFile?.mkdirs() }
                        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
                        captureUri = uri
                        cameraLauncher.launch(uri)
                    }.onFailure {
                        errorMsg = "Camera unavailable on this device. Choose an image from gallery instead."
                    }
                }
                OutlineBigButton(
                    text = "Upload from gallery",
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !saving,
                    icon = Icons.Outlined.Image,
                ) {
                    galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }
                if (scanConfidence != "manual") {
                    Text(
                        "Clear scan & switch to manual entry",
                        color = SaathiColors.Green,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .heightIn(min = 44.dp)
                            .clickable { resetToManual() }
                            .padding(vertical = 10.dp),
                    )
                }
            }
        }

        // 2. Cautious Confidence Metric Card (visible when Gemini scanned an image)
        AnimatedVisibility(visible = scanConfidence != "manual") {
            ConfidenceMetricCard(
                confidence = scanConfidence,
                score = scanConfidenceScore ?: 60,
                cautionNote = scanCautionNote,
                requiresConfirmation = needsForcedConfirm,
            )
        }

        // 3. Prescription Identity Form Fields
        Column(
            Modifier
                .fillMaxWidth()
                .clip(SaathiShapes.Card)
                .background(SaathiColors.Surface)
                .border(1.dp, SaathiColors.Border2, SaathiShapes.Card)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SectionLabel("Prescription details")
            FormInputField(
                value = prescriptionName,
                onValueChange = { prescriptionName = it; errorMsg = null },
                label = "Prescription name",
                placeholder = "e.g. Morning Heart Rx or Dr. Sen Dec 19",
            )
            FormInputField(
                value = doctorNotes,
                onValueChange = { doctorNotes = it },
                label = "Doctor or notes (optional)",
                placeholder = "e.g. Dr. Sen · review in 2 weeks",
            )
        }

        // 4. Medication & Multi-Time Routine Schedule Maker
        val pastMeds = vm.state?.medicineHistory.orEmpty()
        val savedForms = vm.state?.prescriptions.orEmpty()
        if (pastMeds.isNotEmpty() || savedForms.isNotEmpty()) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(SaathiShapes.Card)
                    .background(SaathiColors.Surface)
                    .border(1.dp, SaathiColors.Border2, SaathiShapes.Card)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SectionLabel("Quick-add from history & saved forms")
                if (pastMeds.isNotEmpty()) {
                    Text(
                        "Tap any past medicine & dosage to add it to this form:",
                        color = SaathiColors.Muted,
                        fontSize = 14.sp,
                    )
                    pastMeds.take(6).forEach { entry ->
                        val timesLabel = if (entry.lastTimes.isEmpty()) "as needed"
                        else entry.lastTimes.joinToString(", ") { PrescriptionFormLogic.formatTime12h(it) }
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(SaathiShapes.Small)
                                .background(SaathiColors.Surface2)
                                .border(1.dp, SaathiColors.Border2, SaathiShapes.Small)
                                .clickable {
                                    val incoming = PrescriptionFormLogic.draftFromHistoryEntry(entry, ::allocId)
                                    val blankFirst = meds.size == 1 && meds[0].name.isBlank() && meds[0].dose.isBlank()
                                    meds = if (blankFirst) listOf(incoming) else meds + incoming
                                    errorMsg = null
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    "${entry.name} ${entry.dose}".trim(),
                                    color = SaathiColors.Text,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    "$timesLabel · taken ${entry.totalDosesTaken}x · saved ${entry.prescriptionCount}x",
                                    color = SaathiColors.Muted,
                                    fontSize = 13.sp,
                                )
                            }
                            Text(
                                "+ Add",
                                color = SaathiColors.Green,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
                if (savedForms.isNotEmpty()) {
                    Text(
                        "Or reuse a complete saved prescription form:",
                        color = SaathiColors.Muted,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                    savedForms.take(4).forEach { rx ->
                        val title = rx.title.ifBlank { rx.doctor.ifBlank { "Saved prescription" } }
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(SaathiShapes.Small)
                                .background(SaathiColors.GreenDeep)
                                .border(1.dp, SaathiColors.GreenLine, SaathiShapes.Small)
                                .clickable {
                                    prescriptionName = title
                                    if (rx.notes.isNotBlank()) doctorNotes = rx.notes
                                    meds = PrescriptionFormLogic.draftsFromSavedPrescription(rx, ::allocId)
                                    scanConfidence = "manual"
                                    scanConfidenceScore = null
                                    pendingActionId = null
                                    userDoubleChecked = false
                                    errorMsg = null
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(title, color = SaathiColors.Text, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                Text(
                                    "${rx.medicines.size} meds: ${rx.medicines.joinToString(", ") { it.name }}",
                                    color = SaathiColors.Muted,
                                    fontSize = 13.sp,
                                )
                            }
                            Text("Load", color = SaathiColors.Green, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "Medications & schedule",
                color = SaathiColors.Text,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                "${meds.size} ${if (meds.size == 1) "item" else "items"}",
                color = SaathiColors.Muted,
                fontSize = 15.sp,
            )
        }

        meds.forEachIndexed { idx, med ->
            MedicationScheduleCard(
                index = idx,
                med = med,
                canRemove = meds.size > 1,
                fromScan = scanConfidence != "manual",
                onChange = { updated ->
                    errorMsg = null
                    updateMed(med.id) { updated }
                },
                onRemove = {
                    meds = meds.filterNot { it.id == med.id }
                },
            )
        }

        OutlineBigButton(
            text = "Add another medication",
            modifier = Modifier.fillMaxWidth(),
            enabled = meds.size < 12 && !saving,
            icon = Icons.Outlined.Add,
        ) {
            meds = meds + MedicationDraft(id = allocId())
        }

        Hairline()

        // 5. Mandatory Confirmation Gate for Medium or Low Confidence
        AnimatedVisibility(visible = needsForcedConfirm) {
            val isLow = scanConfidence == "low"
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(SaathiShapes.Card)
                    .background(SaathiColors.AmberBg)
                    .border(1.5.dp, SaathiColors.Amber, SaathiShapes.Card)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = SaathiColors.Amber, modifier = Modifier.size(26.dp))
                    Text(
                        if (isLow) "Low confidence — double-check required"
                        else "Medium confidence — double-check required",
                        color = SaathiColors.Amber,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Text(
                    "Saathi grades prescriptions on the cautious side so dosages and intake times are never guessed. Compare every medicine name, strength, and time above with your physical paper before saving.",
                    color = SaathiColors.Text,
                    fontSize = 15.sp,
                    lineHeight = 21.sp,
                )
                Row(
                    Modifier
                        .fillMaxWidth()
                        .minTouchConfirmRow(checked = userDoubleChecked) {
                            userDoubleChecked = !userDoubleChecked
                            errorMsg = null
                        },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Checkbox(
                        checked = userDoubleChecked,
                        onCheckedChange = {
                            userDoubleChecked = it
                            errorMsg = null
                        },
                        colors = CheckboxDefaults.colors(
                            checkedColor = SaathiColors.Green,
                            uncheckedColor = SaathiColors.Amber,
                            checkmarkColor = SaathiColors.InkOnGreen,
                        ),
                    )
                    Text(
                        "I have double-checked all medication names, dosages, and schedule times.",
                        color = SaathiColors.Text,
                        fontSize = 15.sp,
                        lineHeight = 21.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        // 6. Save & Schedule Reminders
        BigButton(
            text = when {
                saving -> "Saving routine…"
                needsForcedConfirm && !userDoubleChecked -> "Confirm check box above to save"
                else -> S.RX_FORM_SAVE.text(lang)
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = canSave,
            icon = if (canSave && !saving) Icons.Outlined.CheckCircle else null,
        ) {
            val validationError = PrescriptionFormLogic.validateDrafts(meds, scanConfidence, userDoubleChecked)
            if (validationError != null) {
                errorMsg = validationError
                return@BigButton
            }
            saving = true
            errorMsg = null
            val request = PrescriptionFormLogic.buildSaveRequest(
                prescriptionName = prescriptionName,
                doctorNotes = doctorNotes,
                pendingActionId = pendingActionId,
                scanConfidence = scanConfidence,
                scanConfidenceScore = scanConfidenceScore,
                userDoubleChecked = userDoubleChecked,
                meds = meds,
            )
            scope.launch {
                runCatching { vm.api.savePrescription(request) }
                    .onSuccess { res ->
                        vm.refresh()
                        savedResult = res
                    }
                    .onFailure { e ->
                        errorMsg = when (e) {
                            is UnauthorizedException -> "Please sign in first."
                            is ApiException -> e.message?.substringAfter(": ") ?: "Could not save prescription."
                            else -> "Could not reach the server to save reminders."
                        }
                    }
                saving = false
            }
        }

        Spacer(Modifier.height(12.dp))
    }
}

private fun Modifier.minTouchConfirmRow(checked: Boolean, onToggle: () -> Unit): Modifier =
    this
        .clip(SaathiShapes.Small)
        .background(if (checked) SaathiColors.GreenDeep else Color.Transparent)
        .border(
            width = 1.dp,
            color = if (checked) SaathiColors.GreenLine else SaathiColors.AmberLine,
            shape = SaathiShapes.Small,
        )
        .heightIn(min = 56.dp)
        .clickable(onClick = onToggle)
        .padding(horizontal = 10.dp, vertical = 8.dp)
        .semantics { role = Role.Checkbox; contentDescription = "Confirm prescription fields checked" }

@Composable
private fun ConfidenceMetricCard(
    confidence: String,
    score: Int,
    cautionNote: String,
    requiresConfirmation: Boolean,
) {
    val norm = confidence.lowercase()
    val isHigh = norm == "high"
    val isLow = norm == "low"
    val bgColor = if (isHigh) SaathiColors.GreenDeep else SaathiColors.AmberBg
    val borderColor = when {
        isHigh -> SaathiColors.GreenLine
        isLow -> SaathiColors.Amber
        else -> SaathiColors.AmberLine
    }
    val accentColor = if (isHigh) SaathiColors.Green else SaathiColors.Amber
    val badgeTitle = when {
        isHigh -> "HIGH CONFIDENCE · $score%"
        isMedium(norm) -> "MEDIUM CONFIDENCE · $score%"
        else -> "LOW CONFIDENCE · $score%"
    }

    Column(
        Modifier
            .fillMaxWidth()
            .clip(SaathiShapes.Card)
            .background(bgColor)
            .border(1.5.dp, borderColor, SaathiShapes.Card)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            "Parsing confidence metric (cautious mode)",
            color = SaathiColors.Muted,
            fontSize = 14.sp,
        )
        // Vertically stacked badge + progress so small phones never clip
        Text(
            badgeTitle,
            color = accentColor,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
        )
        LinearProgressIndicator(
            progress = { (score.coerceIn(0, 100) / 100f) },
            modifier = Modifier.fillMaxWidth().height(8.dp).clip(SaathiShapes.Pill),
            color = accentColor,
            trackColor = SaathiColors.Surface2,
        )
        Text(
            cautionNote.ifBlank {
                if (requiresConfirmation) "Double-check all parsed dosages, decimal points, and intake times below."
                else "Printed details matched cleanly. Review below before saving."
            },
            color = SaathiColors.Text,
            fontSize = 15.sp,
            lineHeight = 21.sp,
        )
    }
}

private fun isMedium(norm: String): Boolean = norm == "medium"

@Composable
private fun MedicationScheduleCard(
    index: Int,
    med: MedicationDraft,
    canRemove: Boolean,
    fromScan: Boolean,
    onChange: (MedicationDraft) -> Unit,
    onRemove: () -> Unit,
) {
    val context = LocalContext.current
    val cautious = fromScan && med.confidence != "high" && med.confidence != "manual"
    val borderColor = if (cautious) SaathiColors.AmberLine else SaathiColors.Border2

    Column(
        Modifier
            .fillMaxWidth()
            .clip(SaathiShapes.Card)
            .background(SaathiColors.Surface)
            .border(1.5.dp, borderColor, SaathiShapes.Card)
            .animateContentSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Vertically stacked card header + badge + remove button for zero text-wrap artifacts
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Medication #${index + 1}",
                    color = SaathiColors.Text,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                )
                if (canRemove) {
                    OutlinedButton(
                        onClick = onRemove,
                        shape = SaathiShapes.Pill,
                        border = BorderStroke(1.dp, SaathiColors.Border2),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        modifier = Modifier.heightIn(min = 44.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = SaathiColors.Amber),
                    ) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Remove", fontSize = 14.sp)
                    }
                }
            }
            if (fromScan) {
                val cText = med.confidence.uppercase()
                val cScore = med.confidenceScore ?: 60
                val cColor = if (med.confidence == "high") SaathiColors.Green else SaathiColors.Amber
                Text(
                    "Parsed accuracy: $cText ($cScore%)",
                    color = cColor,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                )
                if (med.confidenceReason.isNotBlank()) {
                    Text(
                        med.confidenceReason,
                        color = SaathiColors.Amber,
                        fontSize = 14.sp,
                        lineHeight = 19.sp,
                    )
                }
            }
        }

        FormInputField(
            value = med.name,
            onValueChange = { onChange(med.copy(name = it)) },
            label = "Medication name",
            placeholder = "e.g. Metformin or Amlodipine",
        )

        FormInputField(
            value = med.dose,
            onValueChange = { onChange(med.copy(dose = it)) },
            label = "Dosage",
            placeholder = "e.g. 500 mg tablet, 5 ml syrup",
        )

        // Number of times per day (numeric input + accessible steppers synced with dose slots)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                "Number of times per day",
                color = SaathiColors.Muted,
                fontSize = 14.sp,
            )
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StepperButton(
                    icon = Icons.Outlined.Remove,
                    description = "Decrease times per day",
                    enabled = (med.timesPerDayText.toIntOrNull() ?: med.times.size) > 0,
                ) {
                    val cur = (med.timesPerDayText.toIntOrNull() ?: med.times.size)
                    val next = (cur - 1).coerceIn(0, PrescriptionFormLogic.MAX_DAILY_TIMES)
                    val synced = PrescriptionFormLogic.syncTimeSlotCount(med.times, next)
                    onChange(med.copy(timesPerDayText = synced.size.toString(), times = synced))
                }
                OutlinedTextField(
                    value = med.timesPerDayText,
                    onValueChange = { raw ->
                        val digits = raw.filter { it.isDigit() }.take(1)
                        val count = digits.toIntOrNull()
                        if (count != null) {
                            val clamped = count.coerceIn(0, PrescriptionFormLogic.MAX_DAILY_TIMES)
                            val synced = PrescriptionFormLogic.syncTimeSlotCount(med.times, clamped)
                            onChange(med.copy(timesPerDayText = clamped.toString(), times = synced))
                        } else {
                            onChange(med.copy(timesPerDayText = ""))
                        }
                    },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    placeholder = { Text("1 to 8") },
                    colors = saathiFieldColors(),
                )
                StepperButton(
                    icon = Icons.Outlined.Add,
                    description = "Increase times per day",
                    enabled = (med.timesPerDayText.toIntOrNull() ?: med.times.size) < PrescriptionFormLogic.MAX_DAILY_TIMES,
                ) {
                    val cur = (med.timesPerDayText.toIntOrNull() ?: med.times.size)
                    val next = (cur + 1).coerceIn(1, PrescriptionFormLogic.MAX_DAILY_TIMES)
                    val synced = PrescriptionFormLogic.syncTimeSlotCount(med.times, next)
                    onChange(med.copy(timesPerDayText = synced.size.toString(), times = synced))
                }
            }
        }

        // Multiple dose schedule times
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                if (med.times.isEmpty()) "Schedule: As needed (no fixed daily alarm)"
                else "When to take (${med.times.size} ${if (med.times.size == 1) "time" else "times"} daily)",
                color = SaathiColors.Muted,
                fontSize = 14.sp,
            )

            med.times.forEachIndexed { slotIdx, slotTime ->
                val valid = PrescriptionFormLogic.normalizeClockTime(slotTime) != null
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(SaathiShapes.Small)
                        .background(SaathiColors.Surface2)
                        .border(1.dp, if (valid) SaathiColors.Border else SaathiColors.Amber, SaathiShapes.Small)
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "Dose #${slotIdx + 1} · ${PrescriptionFormLogic.formatTime12h(slotTime)}",
                            color = SaathiColors.Text,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Box(
                            Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .border(1.dp, SaathiColors.Border2, RoundedCornerShape(10.dp))
                                .clickable {
                                    val updated = med.times.toMutableList().also { it.removeAt(slotIdx) }
                                    onChange(med.copy(times = updated, timesPerDayText = updated.size.toString()))
                                }
                                .semantics { contentDescription = "Remove dose #${slotIdx + 1}"; role = Role.Button },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Outlined.Close, contentDescription = null, tint = SaathiColors.Muted, modifier = Modifier.size(20.dp))
                        }
                    }

                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = slotTime,
                            onValueChange = { typed ->
                                val clean = typed.filter { it.isDigit() || it == ':' }.take(5)
                                val updated = med.times.toMutableList().also { it[slotIdx] = clean }
                                onChange(med.copy(times = updated))
                            },
                            label = { Text("Time (HH:MM)") },
                            placeholder = { Text("08:00") },
                            singleLine = true,
                            isError = !valid,
                            modifier = Modifier.weight(1f),
                            colors = saathiFieldColors(),
                        )
                        OutlinedButton(
                            onClick = {
                                val norm = PrescriptionFormLogic.normalizeClockTime(slotTime) ?: "08:00"
                                val parts = norm.split(':')
                                TimePickerDialog(
                                    context,
                                    { _, hour, minute ->
                                        val formatted = String.format(Locale.US, "%02d:%02d", hour, minute)
                                        val updated = med.times.toMutableList().also { it[slotIdx] = formatted }
                                        onChange(med.copy(times = updated))
                                    },
                                    parts[0].toInt(),
                                    parts[1].toInt(),
                                    false,
                                ).show()
                            },
                            modifier = Modifier.heightIn(min = 56.dp),
                            shape = SaathiShapes.Small,
                            border = BorderStroke(1.dp, SaathiColors.GreenLine),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = SaathiColors.GreenDeep,
                                contentColor = SaathiColors.Green,
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        ) {
                            Icon(Icons.Outlined.Schedule, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Pick", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    // 2x2 quick-pick slots keep button widths comfortable on small phones
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TimePresetChip("Morning 08:00", slotTime == "08:00", Modifier.weight(1f)) {
                            val updated = med.times.toMutableList().also { it[slotIdx] = "08:00" }
                            onChange(med.copy(times = updated))
                        }
                        TimePresetChip("Afternoon 14:00", slotTime == "14:00", Modifier.weight(1f)) {
                            val updated = med.times.toMutableList().also { it[slotIdx] = "14:00" }
                            onChange(med.copy(times = updated))
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TimePresetChip("Evening 18:00", slotTime == "18:00", Modifier.weight(1f)) {
                            val updated = med.times.toMutableList().also { it[slotIdx] = "18:00" }
                            onChange(med.copy(times = updated))
                        }
                        TimePresetChip("Night 21:00", slotTime == "21:00", Modifier.weight(1f)) {
                            val updated = med.times.toMutableList().also { it[slotIdx] = "21:00" }
                            onChange(med.copy(times = updated))
                        }
                    }
                }
            }

            if (med.times.size < PrescriptionFormLogic.MAX_DAILY_TIMES) {
                OutlinedButton(
                    onClick = {
                        val next = PrescriptionFormLogic.syncTimeSlotCount(med.times, med.times.size + 1)
                        onChange(med.copy(times = next, timesPerDayText = next.size.toString()))
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                    shape = SaathiShapes.Pill,
                    border = BorderStroke(1.dp, SaathiColors.GreenLine),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = SaathiColors.GreenDeep,
                        contentColor = SaathiColors.Green,
                    ),
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Add another dose time", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Instructions & supply duration
        FormInputField(
            value = med.instructions,
            onValueChange = { onChange(med.copy(instructions = it)) },
            label = "Instructions (optional)",
            placeholder = "e.g. after food, with warm water",
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TimePresetChip("After food", med.instructions.equals("after food", ignoreCase = true), Modifier.weight(1f)) {
                onChange(med.copy(instructions = "after food"))
            }
            TimePresetChip("Before food", med.instructions.equals("before food", ignoreCase = true), Modifier.weight(1f)) {
                onChange(med.copy(instructions = "before food"))
            }
        }
        FormInputField(
            value = med.durationDaysText,
            onValueChange = { raw ->
                onChange(med.copy(durationDaysText = raw.filter { it.isDigit() }.take(3)))
            },
            label = "Course / supply days",
            placeholder = "30",
            keyboardType = KeyboardType.Number,
        )

        // Routine preview footer inside each medication card
        val summarySchedule = if (med.times.isEmpty()) "as needed"
        else med.times.joinToString(", ") { PrescriptionFormLogic.formatTime12h(it) }
        Text(
            "Routine preview: ${med.name.ifBlank { "Medication" }} ${med.dose}".trim() +
                " · ${med.times.size}x/day ($summarySchedule)",
            color = SaathiColors.Muted,
            fontSize = 14.sp,
            lineHeight = 20.sp,
        )
    }
}

@Composable
private fun StepperButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Box(
        Modifier
            .size(54.dp)
            .clip(SaathiShapes.Small)
            .background(if (enabled) SaathiColors.Surface2 else SaathiColors.Surface)
            .border(1.dp, if (enabled) SaathiColors.Border2 else SaathiColors.Border, SaathiShapes.Small)
            .clickable(enabled = enabled, onClick = onClick)
            .semantics { contentDescription = description; role = Role.Button },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = if (enabled) SaathiColors.Green else SaathiColors.Muted,
            modifier = Modifier.size(24.dp),
        )
    }
}

@Composable
private fun TimePresetChip(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier
            .heightIn(min = 44.dp)
            .clip(SaathiShapes.Small)
            .background(if (selected) SaathiColors.GreenDeep else SaathiColors.Surface)
            .border(1.dp, if (selected) SaathiColors.GreenLine else SaathiColors.Border2, SaathiShapes.Small)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = if (selected) SaathiColors.Green else SaathiColors.Text,
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
        )
    }
}

@Composable
private fun FormInputField(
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
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        modifier = Modifier.fillMaxWidth(),
        colors = saathiFieldColors(),
    )
}

@Composable
private fun saathiFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = SaathiColors.Green,
    unfocusedBorderColor = SaathiColors.Border2,
    errorBorderColor = SaathiColors.Amber,
    focusedLabelColor = SaathiColors.Green,
    unfocusedLabelColor = SaathiColors.Muted,
    focusedTextColor = SaathiColors.Text,
    unfocusedTextColor = SaathiColors.Text,
    focusedPlaceholderColor = SaathiColors.Muted,
    unfocusedPlaceholderColor = SaathiColors.Muted,
    cursorColor = SaathiColors.Green,
)
