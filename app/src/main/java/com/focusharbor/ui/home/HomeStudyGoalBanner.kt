package com.focusharbor.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.focusharbor.R
import com.focusharbor.ui.study.formatMinutes
import com.focusharbor.ui.theme.FocusHarborIcon
import com.focusharbor.ui.theme.FocusHarborIcons
import com.focusharbor.ui.theme.FocusHarborTheme

@Composable
fun HomeStudyGoalBanner(
    todayMinutes: Int,
    goalMinutes: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FocusHarborTheme.colors
    val safeGoal = goalMinutes.coerceAtLeast(1)
    val safeToday = todayMinutes.coerceAtLeast(0)
    val progress = (safeToday.toFloat() / safeGoal).coerceIn(0f, 1f)
    val remaining = (safeGoal - safeToday).coerceAtLeast(0)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = colors.glass,
        border = BorderStroke(1.dp, colors.glassBorder),
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(colors.primarySage.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    FocusHarborIcon(FocusHarborIcons.NAV_STUDY, null, size = 19.dp, tint = colors.forestText)
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        stringResource(R.string.study_home_goal_title),
                        style = FocusHarborTheme.typography.sm.copy(fontWeight = FontWeight.Bold),
                        color = colors.primaryText,
                    )
                    Text(
                        stringResource(
                            R.string.study_goal_of,
                            formatMinutes(safeToday),
                            formatMinutes(safeGoal),
                        ),
                        style = FocusHarborTheme.typography.xs,
                        color = colors.secondaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    "${(progress * 100).toInt()}%",
                    style = FocusHarborTheme.typography.sm.copy(fontWeight = FontWeight.ExtraBold),
                    color = colors.forestText,
                )
            }
            Spacer(Modifier.height(9.dp))
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                color = colors.primarySage,
                trackColor = colors.outline.copy(alpha = 0.35f),
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = if (remaining > 0) {
                    stringResource(R.string.study_home_goal_remaining, formatMinutes(remaining))
                } else {
                    stringResource(R.string.study_home_goal_reached)
                },
                style = FocusHarborTheme.typography.xs,
                color = colors.secondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
