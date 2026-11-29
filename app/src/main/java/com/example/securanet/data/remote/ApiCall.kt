package com.example.securanet.data.remote

import com.example.securanet.domain.model.AppError
import com.example.securanet.domain.model.AppException
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import retrofit2.HttpException
import java.io.IOException
import java.io.InterruptedIOException

/**
 * Runs a Retrofit call and converts every failure into an [AppException]
 * carrying a normalised [AppError], so ViewModels only deal with [Result].
 */
suspend fun <T> apiCall(block: suspend () -> T): Result<T> =
    try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: HttpException) {
        Result.failure(AppException(e.toAppError()))
    } catch (e: InterruptedIOException) {
        // SocketTimeoutException is a subclass
        Result.failure(AppException(AppError.Timeout))
    } catch (e: IOException) {
        Result.failure(AppException(AppError.Network))
    } catch (e: SerializationException) {
        Result.failure(AppException(AppError.Unknown(e.message)))
    }

private fun HttpException.toAppError(): AppError {
    val detail = response()?.errorBody()?.string()?.let(::extractServerMessage)
    return when (code()) {
        400, 422 -> AppError.Validation(detail)
        401, 403 -> AppError.Unauthorized(detail)
        404 -> AppError.NotFound(detail)
        409 -> AppError.Conflict(detail)
        else -> AppError.Server(code(), detail)
    }
}

/**
 * Reads ASP.NET ProblemDetails / ValidationProblemDetails (`detail`, `title`,
 * `errors`) or a plain `{ "message": "..." }` body.
 */
internal fun extractServerMessage(body: String): String? {
    if (body.isBlank()) return null
    val root = runCatching { AppJson.parseToJsonElement(body).jsonObject }.getOrNull()
        ?: return body.take(200)

    fun JsonObject.text(key: String): String? =
        (this[key] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }

    val firstValidationError = (root["errors"] as? JsonObject)
        ?.values
        ?.firstNotNullOfOrNull { value ->
            when (value) {
                is JsonArray -> (value.firstOrNull() as? JsonPrimitive)?.contentOrNull
                is JsonPrimitive -> value.contentOrNull
                else -> null
            }
        }

    return root.text("detail")
        ?: root.text("message")
        ?: firstValidationError
        ?: root.text("title")
}
