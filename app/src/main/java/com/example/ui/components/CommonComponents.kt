package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.FeedbackMessage
import com.example.theme.AmberBorder
import com.example.theme.AmberContainer
import com.example.theme.AmberWarning
import com.example.theme.EmeraldBorder
import com.example.theme.EmeraldContainer
import com.example.theme.EmeraldSuccess
import com.example.theme.MarineTealDark
import com.example.theme.MarineTealLight
import com.example.theme.MarineTealPrimary
import com.example.theme.MarineTealSoft
import com.example.theme.RedBorder
import com.example.theme.RedContainer
import com.example.theme.RedDanger
import com.example.theme.SkyBorder
import com.example.theme.SkyContainer
import com.example.theme.SkyInfo
import com.example.theme.SlateBorder
import com.example.theme.SlateSurface
import com.example.theme.SlateSurfaceAlt
import com.example.theme.SlateTextMuted
import com.example.theme.SlateTextPrimary
import com.example.theme.SlateTextSecondary
import com.example.util.TimeAndGeo

@Composable
fun StatusBadge(
    status: String?,
    modifier: Modifier = Modifier
) {
    val (bg, border, fg, text) = when (status?.lowercase()) {
        "present" -> listOf(EmeraldContainer, EmeraldBorder, EmeraldSuccess, "Present")
        "half_day" -> listOf(AmberContainer, AmberBorder, AmberWarning, "Half Day")
        "leave" -> listOf(SkyContainer, SkyBorder, SkyInfo, "Leave")
        "absent", "rejected" -> listOf(
            RedContainer,
            RedBorder,
            RedDanger,
            if (status.equals("rejected", ignoreCase = true)) "Rejected" else "Absent"
        )
        else -> listOf(SlateSurfaceAlt, SlateBorder, SlateTextSecondary, "Not Marked")
    }
    Surface(
        modifier = modifier,
        color = bg as Color,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, border as Color)
    ) {
        Text(
            text = text as String,
            color = fg as Color,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun AdminAttributionBadge(
    info: TimeAndGeo.AdminAttributionInfo,
    modifier: Modifier = Modifier
) {
    val bg = when {
        info.isRejection -> RedContainer
        info.isApproval -> EmeraldContainer
        else -> SkyContainer
    }
    val border = when {
        info.isRejection -> RedBorder
        info.isApproval -> EmeraldBorder
        else -> SkyBorder
    }
    val tint = when {
        info.isRejection -> RedDanger
        info.isApproval -> EmeraldSuccess
        else -> SkyInfo
    }
    val icon = when {
        info.isRejection -> Icons.Filled.Gavel
        info.isApproval -> Icons.Filled.VerifiedUser
        else -> Icons.Filled.Info
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = bg,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, border)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = "Admin attribution",
                tint = tint,
                modifier = Modifier.size(16.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = info.headline,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = tint
                )
                if (!info.metaDetail.isNullOrBlank()) {
                    Text(
                        text = info.metaDetail,
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = SlateTextSecondary
                    )
                }
            }
        }
    }
}

@Composable
fun KpiMetricCard(
    title: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = SlateTextPrimary,
    subtitle: String? = null
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = SlateSurface),
        border = BorderStroke(1.dp, SlateBorder),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = SlateTextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = FontFamily.Monospace,
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = SlateTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun FeedbackBanner(
    feedback: FeedbackMessage?,
    modifier: Modifier = Modifier,
    onDismiss: (() -> Unit)? = null
) {
    if (feedback == null) return
    val bg = if (feedback.isError) RedContainer else EmeraldContainer
    val border = if (feedback.isError) RedBorder else EmeraldBorder
    val tint = if (feedback.isError) RedDanger else EmeraldSuccess
    val icon = if (feedback.isError) Icons.Filled.ErrorOutline else Icons.Filled.CheckCircle

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = bg,
        border = BorderStroke(1.dp, border),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = if (feedback.isError) "Error" else "Success",
                tint = tint,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = feedback.text,
                style = MaterialTheme.typography.bodySmall,
                color = tint,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f)
            )
            if (onDismiss != null) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Dismiss message",
                        tint = tint,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun EmptyStateCard(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = SlateSurface),
        border = BorderStroke(1.dp, SlateBorder),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (icon != null) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MarineTealSoft),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MarineTealPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(Modifier.height(10.dp))
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = SlateTextPrimary,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = SlateTextSecondary,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun MonthYearPickerDialog(
    initialMonthKey: String,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit
) {
    val parts = initialMonthKey.split("-")
    val initialYear = parts.getOrNull(0)?.toIntOrNull() ?: 2026
    var selectedYear by remember(initialMonthKey) { mutableIntStateOf(initialYear) }
    val months = remember {
        listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { selectedYear -= 1 },
                    modifier = Modifier.testTag("month_picker_prev_year")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = "Previous Year"
                    )
                }
                Text(
                    text = selectedYear.toString(),
                    style = MaterialTheme.typography.titleMedium,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
                IconButton(
                    onClick = { selectedYear += 1 },
                    modifier = Modifier.testTag("month_picker_next_year")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Next Year"
                    )
                }
            }
        },
        text = {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 4.dp),
                modifier = Modifier.height(216.dp)
            ) {
                items(12) { idx ->
                    val monthKey = "$selectedYear-${(idx + 1).toString().padStart(2, '0')}"
                    val isCurrent = monthKey == initialMonthKey
                    Surface(
                        color = if (isCurrent) MarineTealPrimary else SlateSurfaceAlt,
                        border = BorderStroke(1.dp, if (isCurrent) MarineTealPrimary else SlateBorder),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                onSelect(monthKey)
                                onDismiss()
                            }
                            .testTag("month_picker_cell_${idx + 1}")
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(8.dp)) {
                            Text(
                                text = months[idx],
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isCurrent) SlateSurface else SlateTextPrimary
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}
