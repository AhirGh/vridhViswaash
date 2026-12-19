package app.saathi.elder.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.saathi.elder.data.Lang

/**
 * The first page: a doctor's photo, one line, Continue, and the language choice.
 * The photo is res/drawable-nodpi/welcome_doctor.jpg (or .png). Without it a plain placeholder shows.
 */
@Composable
fun WelcomeScreen(vm: AppViewModel) {
    val context = LocalContext.current
    val lang = vm.lang
    val photo = remember { context.resources.getIdentifier("welcome_doctor", "drawable", context.packageName) }

    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxWidth().background(SaathiColors.Surface)) {
            if (photo != 0) {
                Image(painterResource(photo), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Outlined.Person, contentDescription = null, tint = SaathiColors.Border2, modifier = Modifier.size(96.dp))
                }
            }
            // The photo fades into the page so the words below sit on the page colour.
            Box(
                Modifier.fillMaxWidth().height(96.dp).align(Alignment.BottomCenter)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, SaathiColors.Bg))),
            )
        }

        Column(Modifier.padding(horizontal = 24.dp).padding(top = 8.dp, bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Wordmark()
            Text(S.WELCOME_TITLE.text(lang), color = SaathiColors.Text, fontSize = 32.sp, lineHeight = 38.sp, fontWeight = FontWeight.Bold)
            Text(S.WELCOME_BODY.text(lang), color = SaathiColors.Muted, fontSize = 18.sp, lineHeight = 26.sp)
            Spacer(Modifier.height(4.dp))
            BigButton(S.CONTINUE.text(lang), Modifier.fillMaxWidth()) { vm.continueToLogin() }
            LanguageChoice(lang) { vm.chooseLang(it) }
        }
    }
}

/** Three languages as plain words; the current one is underlined in green. Each is at least 48 dp tall. */
@Composable
fun LanguageChoice(current: Lang, arrangement: Arrangement.Horizontal = Arrangement.Center, onPick: (Lang) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = arrangement) {
        listOf(Lang.BN, Lang.HI, Lang.EN).forEach { l ->
            val selected = l == current
            Box(
                Modifier.heightIn(min = 48.dp).clickable { onPick(l) }.padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(l.label, color = if (selected) SaathiColors.Text else SaathiColors.Muted, fontSize = 17.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
                    Box(Modifier.padding(top = 3.dp).height(2.dp).fillMaxWidth().background(if (selected) SaathiColors.Green else Color.Transparent))
                }
            }
        }
    }
}
