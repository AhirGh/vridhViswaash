package app.saathi.elder.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.saathi.elder.data.Lang
import app.saathi.elder.data.PendingAction

/**
 * The yes card for a booking or order Saathi has prepared. Nothing happens without her yes.
 * The summary text comes from the server (English for now): localise it later.
 */
@Composable
fun ConfirmCard(pending: PendingAction, lang: Lang, busy: Boolean, onYes: () -> Unit, onNo: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(SaathiShapes.Card).background(SaathiColors.GreenDeep)
            .border(1.5.dp, SaathiColors.GreenLine, SaathiShapes.Card).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(S.CONFIRM_TITLE.text(lang), color = SaathiColors.Muted, fontSize = 15.sp)
        Text(pending.summary, color = SaathiColors.Text, fontSize = 19.sp, lineHeight = 27.sp, modifier = Modifier.padding(bottom = 2.dp))
        ButtonRow {
            BigButton(S.YES_DO_IT.text(lang), Modifier.weight(1f), enabled = !busy, onClick = onYes)
            OutlineBigButton(S.NO.text(lang), Modifier.weight(1f), enabled = !busy, onClick = onNo)
        }
    }
}
