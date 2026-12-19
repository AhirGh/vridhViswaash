package app.saathi.elder.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.saathi.elder.data.Lang
import app.saathi.elder.sos.Sos
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val PEOPLE_IST = ZoneId.of("Asia/Kolkata")

private fun formatApptWhen(lang: Lang, iso: String): String =
    runCatching {
        Instant.parse(iso).atZone(PEOPLE_IST)
            .format(DateTimeFormatter.ofPattern("EEE, d MMM · h:mm a", Locale.forLanguageTag(lang.speechTag)))
    }.getOrDefault(iso)

/**
 * Saathi Glass People tab (matches #people in index.html):
 * - Care circle contacts with Emergency badge & 1-tap Call
 * - Add person modal sheet wired to POST /api/contacts
 * - Your Doctor card showing real booked appointments + Book a doctor AI flow
 */
@Composable
fun PeopleScreen(vm: AppViewModel) {
    val state = vm.state
    val lang = vm.lang
    val context = LocalContext.current
    var showAddSheet by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var formError by remember { mutableStateOf<String?>(null) }

    Column(Modifier.fillMaxSize()) {
        SaathiTopBar(title = S.PEOPLE_TITLE.text(lang))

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

        val contacts = state.contacts.sortedBy { it.notifyOrder }
        val appointments = state.appointments

        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                S.YOUR_PEOPLE.text(lang),
                color = SaathiColors.Text,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
            )

            contacts.forEach { contact ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .saathiGlassCard(SaathiShapes.Card)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier
                            .size(50.dp)
                            .clip(CircleShape)
                            .background(SaathiColors.GreenDeep),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            contact.name.take(1).uppercase(),
                            color = SaathiColors.GreenDark,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(contact.name, color = SaathiColors.Text, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                            if (contact.notifyOrder == 1) {
                                Text(
                                    S.EMERGENCY_TAG.text(lang),
                                    color = SaathiColors.SosBorder,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(SaathiColors.RedBadgeBg)
                                        .padding(horizontal = 7.dp, vertical = 2.dp),
                                )
                            }
                        }
                        Text(contact.relation, color = SaathiColors.Muted, fontSize = 14.sp)
                    }
                    BigButton(
                        text = S.CALL_SHORT.text(lang),
                        icon = Icons.Outlined.Phone,
                    ) { Sos.dial(context, contact.phone) }
                }
            }

            OutlineBigButton(
                text = S.ADD_PERSON.text(lang),
                modifier = Modifier.fillMaxWidth(),
                icon = Icons.Outlined.Add,
            ) {
                formError = null
                showAddSheet = true
            }

            Text(
                S.SEE_DOCTOR.text(lang),
                color = SaathiColors.Text,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 4.dp, top = 6.dp),
            )

            Column(
                Modifier
                    .fillMaxWidth()
                    .saathiGlassCard(SaathiShapes.Card)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Outlined.FavoriteBorder, contentDescription = null, tint = SaathiColors.GreenDark, modifier = Modifier.size(20.dp))
                    Text(S.YOUR_DOCTOR.text(lang), color = SaathiColors.GreenDark, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }

                if (appointments.isEmpty()) {
                    Text(S.YOUR_DOCTOR_DESC.text(lang), color = SaathiColors.Muted, fontSize = 15.sp, lineHeight = 22.sp)
                } else {
                    appointments.forEach { appt ->
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .clip(SaathiShapes.Small)
                                .background(SaathiColors.MintBg)
                                .border(1.dp, SaathiColors.GreenLine, SaathiShapes.Small)
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Text(appt.doctorName, color = SaathiColors.Text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            if (appt.specialty.isNotBlank() || appt.clinic.isNotBlank()) {
                                Text(
                                    listOfNotNull(appt.specialty.takeIf { it.isNotBlank() }, appt.clinic.takeIf { it.isNotBlank() })
                                        .joinToString(" · "),
                                    color = SaathiColors.Muted,
                                    fontSize = 14.sp,
                                )
                            }
                            Text(formatApptWhen(lang, appt.time), color = SaathiColors.GreenDark, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                ButtonRow {
                    BigButton(
                        text = S.BOOK_DOCTOR.text(lang),
                        modifier = Modifier.weight(1f),
                        icon = Icons.Outlined.CalendarToday,
                    ) {
                        vm.autoAsk = S.ASK_DOCTOR.text(lang)
                        vm.screen = AppViewModel.Screen.TALK
                    }
                    OutlineBigButton(
                        text = S.LIVE_TITLE.text(lang),
                        modifier = Modifier.weight(1f),
                        icon = Icons.Outlined.Mic,
                    ) { vm.screen = AppViewModel.Screen.LIVE }
                }
            }

            Spacer(Modifier.height(6.dp))
        }
    }

    if (showAddSheet) {
        var name by remember { mutableStateOf("") }
        var relation by remember { mutableStateOf("") }
        var phone by remember { mutableStateOf("") }

        Dialog(
            onDismissRequest = { if (!busy) showAddSheet = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            SaathiBottomSheet(onDismiss = { if (!busy) showAddSheet = false }) {
                Text(S.ADD_PERSON.text(lang), color = SaathiColors.Text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; formError = null },
                    label = { Text(S.PERSON_NAME.text(lang)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = SaathiShapes.Small,
                    colors = saathiFieldColors(),
                )
                OutlinedTextField(
                    value = relation,
                    onValueChange = { relation = it; formError = null },
                    label = { Text(S.PERSON_RELATION.text(lang)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = SaathiShapes.Small,
                    colors = saathiFieldColors(),
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it; formError = null },
                    label = { Text(S.PERSON_PHONE.text(lang)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth(),
                    shape = SaathiShapes.Small,
                    colors = saathiFieldColors(),
                )
                formError?.let {
                    Text(it, color = SaathiColors.Red, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
                ButtonRow {
                    OutlineBigButton(S.CANCEL.text(lang), Modifier.weight(1f), enabled = !busy) { showAddSheet = false }
                    BigButton(S.SAVE.text(lang), Modifier.weight(1f), enabled = !busy) {
                        if (name.isBlank() || phone.isBlank()) {
                            formError = "${S.PERSON_NAME.text(lang)} & ${S.PERSON_PHONE.text(lang)}"
                            return@BigButton
                        }
                        busy = true
                        vm.addPerson(name, relation.ifBlank { "family" }, phone) { res ->
                            busy = false
                            if (res.isSuccess) showAddSheet = false
                            else formError = S.COULD_NOT.text(lang)
                        }
                    }
                }
            }
        }
    }
}
