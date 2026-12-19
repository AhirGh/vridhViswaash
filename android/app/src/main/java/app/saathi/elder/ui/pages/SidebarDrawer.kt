package app.saathi.elder.ui.pages

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class SidebarDestination(
    val id: String,
    val label: String,
    val subtitle: String,
    val icon: ImageVector,
    val warmAccent: Boolean = false,
)

/**
 * One-place sidebar drawer in Scheme 3 Warm Linen + Indigo Navy + Terracotta.
 * Lets the elder or family member switch directly between any screen in one tap.
 */
@Composable
fun SaathiSidebarSheet(
    elderName: String,
    elderLocation: String,
    activeId: String,
    items: List<SidebarDestination>,
    onSelect: (SidebarDestination) -> Unit,
) {
    ModalDrawerSheet(
        drawerContainerColor = LinenColors.Bg,
        drawerContentColor = LinenColors.TextPrimary,
        modifier = Modifier.widthIn(min = 272.dp, max = 316.dp),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxHeight(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = LinenColors.Surface,
                    border = BorderStroke(1.2.dp, LinenColors.Border),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            LinenAvatar(elderName, size = 48.dp, warmAccent = true)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = elderName,
                                    color = LinenColors.TextPrimary,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = elderLocation,
                                    color = LinenColors.TextMuted,
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        LinenTagPill(
                            text = "Saathi Menu",
                            backgroundColor = LinenColors.NavySoft,
                            textColor = LinenColors.Navy,
                            borderColor = LinenColors.NavyBorder,
                            icon = LinenIcons.HeartPulse,
                        )
                    }
                }
            }

            item { LinenDivider() }

            items(items, key = { it.id }) { item ->
                val selected = item.id == activeId
                val container = when {
                    selected -> LinenColors.NavySoft
                    else -> LinenColors.Surface
                }
                val border = when {
                    selected -> LinenColors.Navy
                    item.warmAccent -> LinenColors.TerracottaBorder
                    else -> LinenColors.Border
                }
                val iconBg = when {
                    selected -> LinenColors.Navy
                    item.warmAccent -> LinenColors.TerracottaSoft
                    else -> LinenColors.Bg
                }
                val iconTint = when {
                    selected -> Color.White
                    item.warmAccent -> LinenColors.Terracotta
                    else -> LinenColors.Navy
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 58.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(container)
                        .border(if (selected) 1.6.dp else 1.dp, border, RoundedCornerShape(16.dp))
                        .clickable(role = Role.Button) { onSelect(item) }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(iconBg),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(item.icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(20.dp))
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = item.label,
                            color = if (selected) LinenColors.Navy else LinenColors.TextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = item.subtitle,
                            color = LinenColors.TextMuted,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}
