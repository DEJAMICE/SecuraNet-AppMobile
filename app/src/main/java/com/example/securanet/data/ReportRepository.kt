package com.example.securanet.data

import com.example.securanet.data.remote.api.ReportsApi
import com.example.securanet.data.remote.apiCall
import com.example.securanet.data.remote.dto.CreateReportRequestDto
import com.example.securanet.data.remote.dto.ReportDto
import com.example.securanet.domain.model.LatLng
import com.example.securanet.domain.model.Report
import com.example.securanet.domain.model.ReportCategory
import com.example.securanet.domain.model.ReportInput
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import retrofit2.HttpException

/** Community reports (M11 + list with Validar / Refutar), cached in memory. */
class ReportRepository(private val api: ReportsApi) {

    private val _community = MutableStateFlow<List<Report>>(emptyList())
    val community: StateFlow<List<Report>> = _community.asStateFlow()

    private val _mine = MutableStateFlow<List<Report>>(emptyList())
    val mine: StateFlow<List<Report>> = _mine.asStateFlow()

    suspend fun refreshCommunity(): Result<Unit> =
        apiCall { api.getReports() }.map { list -> _community.value = list.map { it.toDomain() }.newestFirst() }

    suspend fun refreshMine(): Result<Unit> =
        apiCall { api.getMyReports() }.map { list -> _mine.value = list.map { it.toDomain() }.newestFirst() }

    suspend fun create(input: ReportInput): Result<Report> =
        apiCall {
            api.create(
                CreateReportRequestDto(
                    category = input.categories.first().apiValue,
                    secondaryCategory = input.categories.getOrNull(1)?.apiValue,
                    address = input.address.trim(),
                    description = input.description.trim(),
                    latitude = input.location?.lat,
                    longitude = input.location?.lng
                )
            )
        }.map { it.toDomain() }.onSuccess { created ->
            _community.update { listOf(created) + it }
            _mine.update { listOf(created) + it }
        }

    suspend fun validate(id: String): Result<Report> =
        apiCall { api.validate(id) }.map { it.toDomain() }.onSuccess(::replace)

    suspend fun refute(id: String): Result<Report> =
        apiCall { api.refute(id) }.map { it.toDomain() }.onSuccess(::replace)

    suspend fun delete(id: String): Result<Unit> =
        apiCall { api.delete(id).let { if (!it.isSuccessful) throw HttpException(it) } }.onSuccess {
            _community.update { list -> list.filterNot { it.id == id } }
            _mine.update { list -> list.filterNot { it.id == id } }
        }

    fun clear() {
        _community.value = emptyList()
        _mine.value = emptyList()
    }

    private fun replace(report: Report) {
        _community.update { list -> list.map { if (it.id == report.id) report else it } }
        _mine.update { list -> list.map { if (it.id == report.id) report else it } }
    }

    private fun List<Report>.newestFirst() = sortedByDescending { it.createdAt }

    private fun ReportDto.toDomain() = Report(
        id = id,
        authorId = userId.orEmpty(),
        authorName = userName.orEmpty(),
        category = ReportCategory.fromApi(category) ?: ReportCategory.OTHER,
        secondaryCategory = ReportCategory.fromApi(secondaryCategory),
        address = address.orEmpty(),
        description = description.orEmpty(),
        location = if (latitude != null && longitude != null) LatLng(latitude, longitude) else null,
        confirmedCount = confirmedCount,
        refutedCount = refutedCount,
        createdAt = createdAt.orEmpty(),
        validatedByMe = validatedByMe
    )
}
