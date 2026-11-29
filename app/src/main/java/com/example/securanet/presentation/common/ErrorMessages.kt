package com.example.securanet.presentation.common

import androidx.annotation.StringRes
import com.example.securanet.R
import com.example.securanet.domain.model.AppError

/** Generic, user-facing message for an [AppError] (screen-specific cases are mapped by each ViewModel). */
@StringRes
fun AppError.errorMessageRes(): Int = when (this) {
    AppError.Network -> R.string.error_network
    AppError.Timeout -> R.string.error_timeout
    is AppError.Validation -> R.string.error_validation
    is AppError.Conflict -> R.string.error_conflict
    is AppError.NotFound -> R.string.error_not_found
    is AppError.Unauthorized -> R.string.session_expired
    is AppError.Server -> R.string.error_server
    is AppError.Unknown -> R.string.error_generic
}
