package app.saathi.elder.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.saathi.elder.data.Lang
import app.saathi.elder.data.PendingAction

/**
 * The yes/no glass card for a booking or order Saathi has prepared. Nothing happens without her yes.
 */
@Composable
fun ConfirmCard(pending: PendingAction, lang: Lang, busy: Boolean, onYes: () -> Unit, onNo: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .saathiMintCard(SaathiShapes.Card)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(S.CONFIRM_TITLE.text(lang), color = SaathiColors.Green, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        Text(pending.summary, color = SaathiColors.Text, fontSize = 18.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold)
        ButtonRow {
            BigButton(S.YES_DO_IT.text(lang), Modifier.weight(1f), enabled = !busy, onClick = onYes)
            OutlineBigButton(S.NO.text(lang), Modifier.weight(1f), enabled = !busy, onClick = onNo)
        }
    }
}
