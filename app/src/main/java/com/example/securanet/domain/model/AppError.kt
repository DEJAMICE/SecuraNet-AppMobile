package com.example.securanet.domain.model

/**
 * Normalised failure coming from the data layer. [detail] carries the server
 * message (ProblemDetails.detail / title / first validation error) when present.
 */
sealed class AppError(open val detail: String? = null) {
    /** No internet or the host could not be reached. */
    data object Network : AppError()
    /** The server took too long (Render free tier may need ~1 min to wake up). */
    data object Timeout : AppError()
    data class Unauthorized(override val detail: String? = null) : AppError(detail)
    data class Validation(override val detail: String? = null) : AppError(detail)
    data class Conflict(override val detail: String? = null) : AppError(detail)
    data class NotFound(override val detail: String? = null) : AppError(detail)
    data class Server(val code: Int, override val detail: String? = null) : AppError(detail)
    data class Unknown(override val detail: String? = null) : AppError(detail)
}

/** Exception wrapper so [AppError] can travel inside [Result]. */
class AppException(val error: AppError) : Exception(error.detail ?: error::class.simpleName)

/** Extracts the [AppError] from any throwable returned in a failed [Result]. */
fun Throwable.toAppError(): AppError = (this as? AppException)?.error ?: AppError.Unknown(message)
