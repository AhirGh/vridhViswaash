package app.saathi.elder.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import app.saathi.elder.data.ApiException
import app.saathi.elder.data.ScanReply
import app.saathi.elder.data.UnauthorizedException
import app.saathi.elder.ocr.ImageUtil
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class ScanPhase { PICK, WORKING, RESULT, DONE }

/**
 * Saathi Glass Prescription Scan screen:
 * Matches the scan-blur & scan-review glass cards in index.html, with handoff to PrescriptionFormScreen.
 */
@Composable
fun ScanScreen(vm: AppViewModel) {
    val context = LocalContext.current
    val lang = vm.lang
    val scope = rememberCoroutineScope()
    var phase by remember { mutableStateOf(ScanPhase.PICK) }
    var message by remember { mutableStateOf<String?>(null) }
    var reply by remember { mutableStateOf<ScanReply?>(null) }
    var busy by remember { mutableStateOf(false) }
    var photo by remember { mutableStateOf<Uri?>(null) }

    fun friendly(e: Throwable): String = when {
        e is UnauthorizedException -> S.SIGN_FIRST.text(lang)
        e is ApiException && e.message.orEmpty().contains("422") -> S.SCAN_ERR_NONE.text(lang)
        e is ApiException && e.message.orEmpty().contains("503") -> S.SCAN_ERR_OFF.text(lang)
        else -> S.SCAN_ERR_READ.text(lang)
    }

    fun scan(uri: Uri) {
        phase = ScanPhase.WORKING
        message = null
        scope.launch {
            val b64 = withContext(Dispatchers.IO) { ImageUtil.jpegBase64(context, uri) }
            if (b64 == null) {
                message = S.SCAN_ERR_OPEN.text(lang)
                phase = ScanPhase.PICK
                return@launch
            }
            runCatching { vm.api.scanPrescription(b64) }
                .onSuccess { reply = it; phase = ScanPhase.RESULT }
                .onFailure { message = friendly(it); phase = ScanPhase.PICK }
        }
    }

    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok -> if (ok) photo?.let { scan(it) } }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> uri?.let { scan(it) } }

    Column(Modifier.fillMaxSize()) {
        SaathiTopBar(title = S.SCAN_TITLE.text(lang)) {
            RoundIconButton(Icons.Outlined.Close, S.CLOSE.text(lang)) { vm.screen = AppViewModel.Screen.MEDICINES }
        }

        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            message?.let { err ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .saathiCautionCard(SaathiShapes.Small, elevation = 4.dp)
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = SaathiColors.Amber, modifier = Modifier.size(22.dp))
                    Text(err, color = SaathiColors.Amber, fontSize = 15.sp, lineHeight = 22.sp)
                }
            }

            when (phase) {
                ScanPhase.PICK -> {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .saathiGlassCard(SaathiShapes.Card)
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Text(S.SCAN_TIP.text(lang), color = SaathiColors.Muted, fontSize = 16.sp, lineHeight = 24.sp)
                        BigButton(S.TAKE_PHOTO.text(lang), Modifier.fillMaxWidth(), icon = Icons.Outlined.PhotoCamera) {
                            runCatching {
                                val file = File(context.cacheDir, "scan/rx.jpg").also { it.parentFile?.mkdirs() }
                                val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
                                photo = uri
                                camera.launch(uri)
                            }.onFailure { message = S.SCAN_ERR_CAMERA.text(lang) }
                        }
                        OutlineBigButton(S.PICK_GALLERY.text(lang), Modifier.fillMaxWidth(), icon = Icons.Outlined.Image) {
                            gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }
                        OutlineBigButton(S.OPEN_RX_FORM.text(lang), Modifier.fillMaxWidth(), icon = Icons.Outlined.EditNote) {
                            vm.screen = AppViewModel.Screen.PRESCRIPTION_FORM
                        }
                    }
                }

                ScanPhase.WORKING -> Column(
                    Modifier
                        .fillMaxWidth()
                        .saathiGlassCard(SaathiShapes.Card)
                        .padding(vertical = 40.dp, horizontal = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    CircularProgressIndicator(color = SaathiColors.Green, trackColor = SaathiColors.GreenDeep)
                    Text(S.READING.text(lang), color = SaathiColors.Text, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                }

                ScanPhase.RESULT -> reply?.let { r ->
                    val meds = r.prescription.medicines
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .saathiGlassCard(SaathiShapes.Card)
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            S.SCAN_FOUND.text(lang, mapOf("n" to SaathiTime.digits(lang, meds.size.toString()))),
                            color = SaathiColors.Text,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            (if (r.prescription.doctor.isNotBlank()) r.prescription.doctor + " · " else "") + S.SCAN_CHECK.text(lang),
                            color = SaathiColors.Muted,
                            fontSize = 15.sp,
                            lineHeight = 22.sp,
                        )
                    }

                    meds.forEach { m ->
                        val doubtful = m.confidence != "high"
                        val cardMod = if (doubtful) {
                            Modifier.fillMaxWidth().saathiCautionCard(SaathiShapes.Card, elevation = 6.dp)
                        } else {
                            Modifier.fillMaxWidth().saathiGlassCard(SaathiShapes.Card, elevation = 6.dp)
                        }
                        Column(cardMod.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (doubtful) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = SaathiColors.Amber, modifier = Modifier.size(18.dp))
                                    Text(S.SCAN_DOUBT.text(lang), color = SaathiColors.Amber, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            Text(
                                SaathiTime.nonBreakingDose("${m.name} ${m.dose}".trim()),
                                color = SaathiColors.Text,
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                (if (m.times.isEmpty()) "–" else m.times.joinToString(", ") { SaathiTime.formatSlot(lang, it) }) +
                                    (if (m.instructions.isNotBlank()) " · ${m.instructions}" else ""),
                                color = SaathiColors.Muted,
                                fontSize = 15.sp,
                            )
                        }
                    }

                    BigButton(
                        text = S.ADD_N.text(lang, mapOf("n" to SaathiTime.digits(lang, meds.size.toString()))),
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !busy,
                    ) {
                        busy = true
                        scope.launch {
                            runCatching { vm.api.confirm(r.pending.id) }
                                .onSuccess { vm.refresh(); phase = ScanPhase.DONE }
                                .onFailure { message = S.COULD_NOT.text(lang) }
                            busy = false
                        }
                    }
                    OutlineBigButton(
                        text = S.OPEN_RX_FORM.text(lang),
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !busy,
                        icon = Icons.Outlined.EditNote,
                    ) {
                        vm.pendingScanForForm = r
                        vm.screen = AppViewModel.Screen.PRESCRIPTION_FORM
                    }
                    OutlineBigButton(
                        text = S.SCAN_AGAIN.text(lang),
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !busy,
                    ) {
                        busy = true
                        scope.launch {
                            runCatching { vm.api.cancel(r.pending.id) }
                            reply = null
                            phase = ScanPhase.PICK
                            busy = false
                        }
                    }
                }

                ScanPhase.DONE -> {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .saathiMintCard(SaathiShapes.Card)
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = SaathiColors.Green, modifier = Modifier.size(28.dp))
                            Text(S.SCAN_DONE.text(lang), color = SaathiColors.GreenDark, fontSize = 18.sp, lineHeight = 25.sp, fontWeight = FontWeight.Bold)
                        }
                        BigButton(S.MEDS_TITLE.text(lang), Modifier.fillMaxWidth()) { vm.screen = AppViewModel.Screen.MEDICINES }
                        OutlineBigButton(S.SCAN_AGAIN.text(lang), Modifier.fillMaxWidth()) { reply = null; phase = ScanPhase.PICK }
                    }
                }
            }
        }
    }
}
