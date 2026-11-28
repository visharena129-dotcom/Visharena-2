package com.example.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.data.model.Tournament
import com.example.data.model.TournamentRegistration
import com.example.data.model.TournamentStanding
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object CsvExportUtils {

    private fun escapeCsv(value: Any?): String {
        val raw = value?.toString().orEmpty()
        val needsQuotes = raw.contains(',') || raw.contains('"') || raw.contains('\n') || raw.contains('\r')
        return if (needsQuotes) {
            "\"${raw.replace("\"", "\"\"")}\""
        } else {
            raw
        }
    }

    private fun csvRow(vararg cells: Any?): String = cells.joinToString(",") { escapeCsv(it) }

    fun sanitizeFilePart(raw: String): String =
        raw.trim()
            .lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .take(40)
            .ifBlank { "tournament" }

    fun buildStandingsCsv(
        tournament: Tournament?,
        standings: List<TournamentStanding>
    ): String {
        val sb = StringBuilder()
        sb.appendLine(
            csvRow(
                "Rank",
                "Tournament",
                "Group",
                "Participant ID",
                "Participant Name",
                "Played",
                "Wins",
                "Draws",
                "Losses",
                "Points"
            )
        )
        val sorted = standings.sortedWith(
            compareBy<TournamentStanding> { it.groupName }
                .thenByDescending { it.points }
                .thenByDescending { it.wins }
                .thenBy { it.losses }
        )
        val groupRanks = mutableMapOf<String, Int>()
        sorted.forEach { row ->
            val rank = (groupRanks[row.groupName] ?: 0) + 1
            groupRanks[row.groupName] = rank
            sb.appendLine(
                csvRow(
                    rank,
                    tournament?.title ?: row.tournamentId,
                    row.groupName,
                    row.participantId,
                    row.participantName,
                    row.played,
                    row.wins,
                    row.draws,
                    row.losses,
                    row.points
                )
            )
        }
        return sb.toString()
    }

    fun buildRegistrationsCsv(
        tournament: Tournament?,
        registrations: List<TournamentRegistration>
    ): String {
        val dateFmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
        val sb = StringBuilder()
        sb.appendLine(
            csvRow(
                "Registration ID",
                "Tournament",
                "Entry Name",
                "Type",
                "Captain / Applicant",
                "Applicant UID",
                "Team ID",
                "Status",
                "Seed / Number",
                "Group",
                "Eligibility Verified",
                "Checked In",
                "Check-In Time",
                "Roster",
                "Note"
            )
        )
        registrations.forEach { reg ->
            val entryName = reg.teamName?.takeIf { it.isNotBlank() } ?: reg.applicantName
            val type = if (!reg.teamId.isNullOrBlank()) "TEAM" else "INDIVIDUAL"
            val checkInTime = if (reg.checkedIn && reg.checkedInAtMillis > 0L) {
                dateFmt.format(Date(reg.checkedInAtMillis))
            } else ""
            sb.appendLine(
                csvRow(
                    reg.id,
                    tournament?.title ?: reg.tournamentId,
                    entryName,
                    type,
                    reg.applicantName,
                    reg.applicantUid,
                    reg.teamId.orEmpty(),
                    reg.status,
                    reg.assignedNumber.orEmpty(),
                    reg.groupName.orEmpty(),
                    reg.eligibilityVerified,
                    reg.checkedIn,
                    checkInTime,
                    reg.rosterNames.joinToString("; "),
                    reg.note.orEmpty()
                )
            )
        }
        return sb.toString()
    }

    fun buildCombinedTournamentCsv(
        tournament: Tournament?,
        standings: List<TournamentStanding>,
        registrations: List<TournamentRegistration>
    ): String {
        val sb = StringBuilder()
        sb.appendLine(csvRow("Section", "Tournament", "Format", "Game", "Status", "Generated At"))
        sb.appendLine(
            csvRow(
                "SUMMARY",
                tournament?.title ?: "Portfolio",
                tournament?.format ?: "MIXED",
                tournament?.gameName ?: "All Games",
                tournament?.status ?: "ACTIVE",
                SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
            )
        )
        sb.appendLine()
        sb.appendLine("STANDINGS")
        sb.append(buildStandingsCsv(tournament, standings))
        sb.appendLine()
        sb.appendLine("REGISTRATIONS")
        sb.append(buildRegistrationsCsv(tournament, registrations))
        return sb.toString()
    }

    fun writeCsvToUri(context: Context, uri: Uri, csvContent: String): Result<Unit> = runCatching {
        context.contentResolver.openOutputStream(uri)?.use { out ->
            out.write(csvContent.toByteArray(Charsets.UTF_8))
            out.flush()
        } ?: error("Unable to open destination file for CSV export")
    }

    fun shareCsvFile(context: Context, fileName: String, csvContent: String): Boolean {
        return runCatching {
            val dir = File(context.cacheDir, "exports").apply { mkdirs() }
            val safeName = if (fileName.endsWith(".csv", ignoreCase = true)) fileName else "$fileName.csv"
            val file = File(dir, safeName)
            file.writeText(csvContent, Charsets.UTF_8)
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/csv"
                putExtra(Intent.EXTRA_SUBJECT, safeName)
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Share CSV Export"))
            true
        }.getOrDefault(false)
    }
}
