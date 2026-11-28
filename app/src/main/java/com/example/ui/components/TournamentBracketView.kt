package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.model.MatchStatus
import com.example.data.model.Tournament
import com.example.data.model.TournamentFormat
import com.example.data.model.TournamentMatch
import com.example.ui.theme.CyberCrimson
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.LiveEmerald
import com.example.ui.theme.TrophyGold
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.pow

/**
 * Flexible, scrollable round-by-round tournament bracket visualization powered by
 * real-time Firestore Tournament & TournamentMatch documents.
 */
@Composable
fun TournamentBracketView(
    tournament: Tournament,
    matches: List<TournamentMatch>,
    onMatchClick: (TournamentMatch) -> Unit,
    modifier: Modifier = Modifier
) {
    if (matches.isEmpty()) {
        Box(modifier = modifier.padding(16.dp)) {
            ArenaEmptyState(
                title = "Bracket not generated yet",
                subtitle = "Once fixtures are published in Firestore, round-by-round matchups and scores appear here in real time."
            )
        }
        return
    }

    val isKnockout = tournament.format == TournamentFormat.KNOCKOUT.name ||
        matches.any { it.id.startsWith("r") && it.id.contains("_m") }

    val stageNames = remember(matches, isKnockout) {
        if (isKnockout) emptyList()
        else matches.map { it.groupName.ifBlank { "Stage 1" } }.distinct().sorted()
    }
    var selectedStage by remember(tournament.id, stageNames) {
        mutableStateOf(stageNames.firstOrNull() ?: "ALL")
    }

    val scopedMatches = remember(matches, selectedStage, isKnockout) {
        if (isKnockout || stageNames.size <= 1 || selectedStage == "ALL") {
            matches
        } else {
            matches.filter { it.groupName.ifBlank { "Stage 1" } == selectedStage }
        }
    }

    val rounds = remember(scopedMatches) {
        scopedMatches
            .groupBy { it.roundNumber.coerceAtLeast(1L) }
            .toSortedMap()
            .entries
            .map { (roundNum, list) ->
                val sorted = list.sortedWith(
                    compareBy<TournamentMatch> {
                        val mPart = it.id.substringAfter("_m", "").toIntOrNull()
                        mPart ?: it.matchNumber.toInt()
                    }.thenBy { it.scheduledTimeMillis }
                )
                roundNum to sorted
            }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("tournament_bracket_view")
    ) {
        if (stageNames.size > 1) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(stageNames) { stage ->
                    FilterChip(
                        selected = selectedStage == stage,
                        onClick = { selectedStage = stage },
                        label = { Text(stage) }
                    )
                }
            }
        }

        val hScroll = rememberScrollState()
        val vScroll = rememberScrollState()

        val cardWidth = 224.dp
        val cardHeight = 114.dp
        val baseGap = 16.dp
        val connectorWidth = 34.dp
        val unitHeight = cardHeight + baseGap

        val championName = remember(rounds) {
            val lastRound = rounds.lastOrNull()?.second
            lastRound?.singleOrNull()?.takeIf { it.winnerName.isNotBlank() }?.winnerName
        }

        if (!championName.isNullOrBlank()) {
            Surface(
                color = TrophyGold.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, TrophyGold.copy(alpha = 0.6f)),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.EmojiEvents,
                        contentDescription = null,
                        tint = TrophyGold,
                        modifier = Modifier.size(22.dp)
                    )
                    Column {
                        Text(
                            text = "TOURNAMENT CHAMPION",
                            style = MaterialTheme.typography.labelSmall,
                            color = TrophyGold,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = championName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        val maxBaseSlots = rounds.firstOrNull()?.second?.size ?: 1
        val totalBracketHeight: Dp = if (isKnockout) {
            (unitHeight * maxBaseSlots).coerceAtLeast(cardHeight + 24.dp)
        } else {
            val maxColItems = rounds.maxOfOrNull { it.second.size } ?: 1
            (unitHeight * maxColItems).coerceAtLeast(cardHeight + 24.dp)
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(vScroll)
                .horizontalScroll(hScroll)
                .padding(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.Top
            ) {
                rounds.forEachIndexed { colIdx, (roundNum, roundMatches) ->
                    val roundTitle = roundMatches.firstOrNull()?.groupName?.takeIf {
                        isKnockout && it.isNotBlank()
                    } ?: "Round $roundNum"

                    val factor = if (isKnockout) 2.0.pow(colIdx).toFloat() else 1f
                    val slotHeight = unitHeight * factor
                    val topOffset = if (isKnockout && colIdx > 0) {
                        (slotHeight - cardHeight) / 2f
                    } else {
                        0.dp
                    }

                    Column(
                        modifier = Modifier.width(cardWidth),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Surface(
                            color = ElectricCyan.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "$roundTitle (${roundMatches.size})",
                                style = MaterialTheme.typography.labelLarge,
                                color = ElectricCyan,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                        Spacer(Modifier.height(12.dp))

                        Column(modifier = Modifier.height(totalBracketHeight)) {
                            if (topOffset > 0.dp) {
                                Spacer(Modifier.height(topOffset))
                            }
                            roundMatches.forEachIndexed { idx, match ->
                                BracketMatchCard(
                                    match = match,
                                    onClick = { onMatchClick(match) },
                                    modifier = Modifier
                                        .width(cardWidth)
                                        .height(cardHeight)
                                        .testTag("bracket_match_${match.id}")
                                )
                                if (idx < roundMatches.lastIndex) {
                                    val spacerHeight = (slotHeight - cardHeight).coerceAtLeast(12.dp)
                                    Spacer(Modifier.height(spacerHeight))
                                }
                            }
                        }
                    }

                    val hasNextRound = colIdx < rounds.lastIndex
                    if (isKnockout && hasNextRound) {
                        val nextMatchesCount = rounds[colIdx + 1].second.size
                        BracketConnectorsColumn(
                            currentMatchesCount = roundMatches.size,
                            nextMatchesCount = nextMatchesCount,
                            slotHeightDp = slotHeight,
                            cardHeightDp = cardHeight,
                            totalHeightDp = totalBracketHeight,
                            connectorWidthDp = connectorWidth
                        )
                    } else if (hasNextRound) {
                        Spacer(Modifier.width(16.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun BracketConnectorsColumn(
    currentMatchesCount: Int,
    nextMatchesCount: Int,
    slotHeightDp: Dp,
    cardHeightDp: Dp,
    totalHeightDp: Dp,
    connectorWidthDp: Dp
) {
    Column(modifier = Modifier.width(connectorWidthDp)) {
        // Match the round header height + spacer
        Spacer(Modifier.height(42.dp))
        Canvas(
            modifier = Modifier
                .width(connectorWidthDp)
                .height(totalHeightDp)
        ) {
            val w = size.width
            val midX = w * 0.5f
            val slotPx = slotHeightDp.toPx()
            val cardPx = cardHeightDp.toPx()
            val lineColor = ElectricCyan.copy(alpha = 0.45f)
            val stroke = 2.dp.toPx()

            for (nextIdx in 0 until nextMatchesCount) {
                val topIdx = nextIdx * 2
                val bottomIdx = nextIdx * 2 + 1
                if (topIdx >= currentMatchesCount) break

                val topCenterY = topIdx * slotPx + cardPx / 2f
                val targetCenterY = nextIdx * (slotPx * 2f) + (slotPx * 2f - cardPx) / 2f + cardPx / 2f

                if (bottomIdx < currentMatchesCount) {
                    val bottomCenterY = bottomIdx * slotPx + cardPx / 2f
                    val path = Path().apply {
                        moveTo(0f, topCenterY)
                        lineTo(midX, topCenterY)
                        lineTo(midX, bottomCenterY)
                        moveTo(0f, bottomCenterY)
                        lineTo(midX, bottomCenterY)
                        moveTo(midX, (topCenterY + bottomCenterY) / 2f)
                        lineTo(w, (topCenterY + bottomCenterY) / 2f)
                    }
                    drawPath(
                        path = path,
                        color = lineColor,
                        style = Stroke(width = stroke, cap = StrokeCap.Round)
                    )
                } else {
                    drawLine(
                        color = lineColor,
                        start = Offset(0f, topCenterY),
                        end = Offset(w, targetCenterY),
                        strokeWidth = stroke,
                        cap = StrokeCap.Round
                    )
                }
            }
        }
    }
}

@Composable
private fun BracketMatchCard(
    match: TournamentMatch,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dateFmt = remember { SimpleDateFormat("MMM d HH:mm", Locale.getDefault()) }
    val isLive = match.status == MatchStatus.LIVE.name
    val isCompleted = match.status == MatchStatus.COMPLETED.name
    val winnerA = isCompleted && (
        (match.winnerId.isNotBlank() && match.winnerId == match.participantAId) ||
            (match.winnerId.isBlank() && match.scoreA > match.scoreB)
        )
    val winnerB = isCompleted && (
        (match.winnerId.isNotBlank() && match.winnerId == match.participantBId) ||
            (match.winnerId.isBlank() && match.scoreB > match.scoreA)
        )

    val borderColor = when {
        isLive -> CyberCrimson.copy(alpha = 0.85f)
        isCompleted -> LiveEmerald.copy(alpha = 0.55f)
        match.status == MatchStatus.UNDER_DISPUTE.name -> TrophyGold.copy(alpha = 0.7f)
        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.2.dp, borderColor),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (match.matchNumber > 0) "Match #${match.matchNumber}" else "Round ${match.roundNumber}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (match.linkedBroadcastId.isNotBlank()) {
                        Icon(
                            imageVector = Icons.Default.Sensors,
                            contentDescription = "Live stream linked",
                            tint = CyberCrimson,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                    Text(
                        text = match.status,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = when {
                            isLive -> CyberCrimson
                            isCompleted -> LiveEmerald
                            match.status == MatchStatus.UNDER_DISPUTE.name -> TrophyGold
                            else -> ElectricCyan
                        },
                        maxLines = 1
                    )
                }
            }

            BracketCompetitorRow(
                name = match.participantAName.ifBlank { "TBD" },
                score = match.scoreA,
                isWinner = winnerA,
                isBye = match.participantAName == "BYE"
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))

            BracketCompetitorRow(
                name = match.participantBName.ifBlank { "TBD" },
                score = match.scoreB,
                isWinner = winnerB,
                isBye = match.participantBName == "BYE"
            )

            if (match.scheduledTimeMillis > 0L && !isCompleted) {
                Text(
                    text = dateFmt.format(Date(match.scheduledTimeMillis)),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun BracketCompetitorRow(
    name: String,
    score: Long,
    isWinner: Boolean,
    isBye: Boolean
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = name,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (isWinner) FontWeight.Bold else FontWeight.Medium,
            color = when {
                isWinner -> LiveEmerald
                isBye || name == "TBD" -> MaterialTheme.colorScheme.onSurfaceVariant
                else -> MaterialTheme.colorScheme.onSurface
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = if (isBye) "-" else score.toString(),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = if (isWinner) LiveEmerald else TrophyGold
        )
    }
}
