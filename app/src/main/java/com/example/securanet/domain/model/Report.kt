package com.example.securanet.domain.model

/** Community incident report (`/api/v1/reports`). */
data class Report(
    val id: String,
    val authorId: String,
    val authorName: String,
    val category: ReportCategory,
    val secondaryCategory: ReportCategory?,
    val address: String,
    val description: String,
    val location: LatLng?,
    val confirmedCount: Int,
    val refutedCount: Int,
    val createdAt: String,
    val validatedByMe: Boolean
)

/** Same values the web app sends (Reportes.vue). */
enum class ReportCategory(val apiValue: String) {
    ROBBERY("Robo"),
    DARK_ZONE("Zona Oscura"),
    HARASSMENT("Acoso"),
    SUSPICIOUS("Sospechoso"),
    OTHER("Otro");

    companion object {
        fun fromApi(value: String?): ReportCategory? =
            if (value.isNullOrBlank()) null
            else entries.firstOrNull { it.apiValue.equals(value.trim(), ignoreCase = true) } ?: OTHER
        val selectable = listOf(ROBBERY, HARASSMENT, DARK_ZONE, SUSPICIOUS)
    }
}

data class ReportInput(
    val categories: List<ReportCategory>,
    val address: String,
    val description: String,
    val location: LatLng?
)
