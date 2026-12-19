package app.saathi.elder.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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

private enum class Phase { PICK, WORKING, RESULT, DONE }

/**
 * Prescription scan: take or pick a photo, the server reads it, and the medicines show on a yes/no card.
 * Nothing is added to her medicines until yes. English labels (set up by the family). A separate module:
 * if the scan fails she just sees a message and can go back.
 */
@Composable
fun ScanScreen(vm: AppViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var phase by remember { mutableStateOf(Phase.PICK) }
    var message by remember { mutableStateOf<String?>(null) }
    var reply by remember { mutableStateOf<ScanReply?>(null) }
    var busy by remember { mutableStateOf(false) }
    var photo by remember { mutableStateOf<Uri?>(null) }

    fun friendly(e: Throwable): String = when {
        e is UnauthorizedException -> "Please sign in first."
        e is ApiException && e.message.orEmpty().contains("422") -> "I could not find medicines in this picture. Lay the paper flat in good light and try again."
        e is ApiException && e.message.orEmpty().contains("503") -> "Prescription scan is not switched on at the server (it needs the Gemini key)."
        else -> "Could not read the picture right now. Check the server and try again."
    }

    fun scan(uri: Uri) {
        phase = Phase.WORKING
        message = null
        scope.launch {
            val b64 = withContext(Dispatchers.IO) { ImageUtil.jpegBase64(context, uri) }
            if (b64 == null) {
                message = "That picture could not be opened. Please try another."
                phase = Phase.PICK
                return@launch
            }
            runCatching { vm.api.scanPrescription(b64) }
                .onSuccess { reply = it; phase = Phase.RESULT }
                .onFailure { message = friendly(it); phase = Phase.PICK }
        }
    }

    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok -> if (ok) photo?.let { scan(it) } }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> uri?.let { scan(it) } }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Scan a prescription", color = SaathiColors.Text, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text(
                "✕", color = SaathiColors.Text, fontSize = 22.sp,
                modifier = Modifier.size(48.dp).clip(CircleShape).border(1.dp, SaathiColors.Border2, CircleShape)
                    .clickable { vm.screen = AppViewModel.Screen.HOME }.padding(top = 10.dp),
                textAlign = TextAlign.Center,
            )
        }
        message?.let {
            Text(
                it, color = SaathiColors.Amber, fontSize = 16.sp,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(SaathiColors.AmberBg).padding(12.dp),
            )
        }

        when (phase) {
            Phase.PICK -> {
                Text(
                    "Lay the paper flat in good light, fill the picture with it, and take one clear photo. Saathi will read the medicines and ask you before adding anything.",
                    color = SaathiColors.Muted, fontSize = 16.sp,
                )
                BigButton("📷 Take a photo", Modifier.fillMaxWidth()) {
                    runCatching {
                        val file = File(context.cacheDir, "scan/rx.jpg").also { it.parentFile?.mkdirs() }
                        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
                        photo = uri
                        camera.launch(uri)
                    }.onFailure { message = "The camera could not be opened. Choose a picture from the gallery instead." }
                }
                OutlineBigButton("🖼️ Choose from gallery", Modifier.fillMaxWidth()) {
                    gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }
            }

            Phase.WORKING -> Text("Reading the prescription… this takes a few seconds.", color = SaathiColors.Text, fontSize = 20.sp, modifier = Modifier.padding(vertical = 24.dp))

            Phase.RESULT -> reply?.let { r ->
                if (r.prescription.doctor.isNotBlank()) Text("Doctor: ${r.prescription.doctor}", color = SaathiColors.Muted, fontSize = 16.sp)
                r.prescription.medicines.forEach { m ->
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(SaathiColors.Surface)
                            .border(1.dp, if (m.confidence == "low") SaathiColors.Amber else SaathiColors.Border, RoundedCornerShape(16.dp)).padding(14.dp),
                    ) {
                        Text("${m.name} ${m.dose}".trim(), color = SaathiColors.Text, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            (if (m.times.isEmpty()) "No fixed time" else m.times.joinToString(", ")) +
                                (if (m.instructions.isNotBlank()) " · ${m.instructions}" else ""),
                            color = SaathiColors.Muted, fontSize = 15.sp,
                        )
                        if (m.confidence == "low") Text("Please check this one against the paper.", color = SaathiColors.Amber, fontSize = 14.sp)
                    }
                }
                Text("Check the list against the paper before saying yes. Saathi can misread handwriting.", color = SaathiColors.Muted, fontSize = 14.sp)
                ConfirmCard(
                    r.pending, vm.lang, busy,
                    onYes = {
                        busy = true
                        scope.launch {
                            runCatching { vm.api.confirm(r.pending.id) }
                                .onSuccess { vm.refresh(); phase = Phase.DONE }
                                .onFailure { message = "Could not add them. Please try again."; }
                            busy = false
                        }
                    },
                    onNo = {
                        busy = true
                        scope.launch {
                            runCatching { vm.api.cancel(r.pending.id) }
                            reply = null
                            phase = Phase.PICK
                            busy = false
                        }
                    },
                )
            }

            Phase.DONE -> {
                Text("Done. The medicines are added and their reminders are set.", color = SaathiColors.Green, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                BigButton("Back to home", Modifier.fillMaxWidth()) { vm.screen = AppViewModel.Screen.HOME }
                OutlineBigButton("Scan another", Modifier.fillMaxWidth()) { reply = null; phase = Phase.PICK }
            }
        }
    }
}
