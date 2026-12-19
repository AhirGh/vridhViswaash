package app.saathi.elder.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material3.CircularProgressIndicator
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

private enum class Phase { PICK, WORKING, RESULT, DONE }

/**
 * Prescription scan: take or pick a photo, the server reads it, and the medicines are listed as plain rows.
 * Nothing is added to her medicines until yes. A separate module: if the scan fails she sees a message and can go back.
 */
@Composable
fun ScanScreen(vm: AppViewModel) {
    val context = LocalContext.current
    val lang = vm.lang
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

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(S.SCAN_TITLE.text(lang), color = SaathiColors.Text, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            RoundIconButton(Icons.Outlined.Close, S.CLOSE.text(lang)) { vm.screen = AppViewModel.Screen.HOME }
        }
        message?.let {
            Text(
                it, color = SaathiColors.Amber, fontSize = 16.sp, lineHeight = 22.sp,
                modifier = Modifier.fillMaxWidth().background(SaathiColors.AmberBg, SaathiShapes.Small).padding(12.dp),
            )
        }

        when (phase) {
            Phase.PICK -> {
                Text(S.SCAN_TIP.text(lang), color = SaathiColors.Muted, fontSize = 18.sp, lineHeight = 26.sp)
                BigButton(S.TAKE_PHOTO.text(lang), Modifier.fillMaxWidth(), icon = Icons.Outlined.PhotoCamera) {
                    runCatching {
                        val file = File(context.cacheDir, "scan/rx.jpg").also { it.parentFile?.mkdirs() }
                        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
                        photo = uri
                        camera.launch(uri)
                    }.onFailure { message = "The camera could not be opened. Choose a picture from the gallery instead." }
                }
                OutlineBigButton(S.PICK_GALLERY.text(lang), Modifier.fillMaxWidth(), icon = Icons.Outlined.Image) {
                    gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }
            }

            Phase.WORKING -> Column(Modifier.fillMaxWidth().padding(vertical = 40.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                CircularProgressIndicator(color = SaathiColors.Green, trackColor = SaathiColors.GreenDeep)
                Text(S.READING.text(lang), color = SaathiColors.Text, fontSize = 20.sp)
            }

            Phase.RESULT -> reply?.let { r ->
                val meds = r.prescription.medicines
                Text(S.SCAN_FOUND.text(lang, mapOf("n" to meds.size.toString())), color = SaathiColors.Text, fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold)
                Text(
                    (if (r.prescription.doctor.isNotBlank()) r.prescription.doctor + ". " else "") + S.SCAN_CHECK.text(lang),
                    color = SaathiColors.Muted, fontSize = 17.sp, lineHeight = 24.sp,
                )
                Column {
                    meds.forEach { m ->
                        Hairline()
                        val doubtful = m.confidence == "low"
                        Row(Modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Min).padding(vertical = 12.dp), verticalAlignment = Alignment.Top) {
                            if (doubtful) Box(Modifier.width(4.dp).fillMaxHeight().background(SaathiColors.Amber))
                            Column(Modifier.padding(start = if (doubtful) 10.dp else 0.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("${m.name} ${m.dose}".trim(), color = SaathiColors.Text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                                Text(
                                    (if (m.times.isEmpty()) "–" else m.times.joinToString(", ")) +
                                        (if (m.instructions.isNotBlank()) ", ${m.instructions}" else ""),
                                    color = SaathiColors.Muted, fontSize = 16.sp,
                                )
                                if (doubtful) Text(S.SCAN_DOUBT.text(lang), color = SaathiColors.Amber, fontSize = 16.sp)
                            }
                        }
                    }
                    Hairline()
                }
                BigButton(S.ADD_N.text(lang, mapOf("n" to meds.size.toString())), Modifier.fillMaxWidth(), enabled = !busy) {
                    busy = true
                    scope.launch {
                        runCatching { vm.api.confirm(r.pending.id) }
                            .onSuccess { vm.refresh(); phase = Phase.DONE }
                            .onFailure { message = S.COULD_NOT.text(lang) }
                        busy = false
                    }
                }
                OutlineBigButton(S.SCAN_AGAIN.text(lang), Modifier.fillMaxWidth(), enabled = !busy) {
                    busy = true
                    scope.launch {
                        runCatching { vm.api.cancel(r.pending.id) }
                        reply = null
                        phase = Phase.PICK
                        busy = false
                    }
                }
            }

            Phase.DONE -> {
                Text(S.SCAN_DONE.text(lang), color = SaathiColors.Green, fontSize = 22.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold)
                BigButton(S.BACK_HOME.text(lang), Modifier.fillMaxWidth()) { vm.screen = AppViewModel.Screen.HOME }
                OutlineBigButton(S.SCAN_AGAIN.text(lang), Modifier.fillMaxWidth()) { reply = null; phase = Phase.PICK }
            }
        }
    }
}
