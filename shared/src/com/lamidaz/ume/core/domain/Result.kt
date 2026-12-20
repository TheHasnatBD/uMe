package com.lamidaz.ume.core.domain

/**
 * Domain-level error hierarchy for uMe.
 */
sealed interface AppError {
    sealed interface Network : AppError {
        data object NoConnection : Network
        data object RequestTimeout : Network
        data object ServerError : Network
        data class Unknown(val message: String?) : Network
    }

    sealed interface Database : AppError {
        data object NotFound : Database
        data object ConstraintFailed : Database
        data class StorageError(val message: String?) : Database
    }

    sealed interface Auth : AppError {
        data object InvalidCredentials : Auth
        data object UserNotFound : Auth
        data object SessionExpired : Auth
        data object Unauthorized : Auth
        data class GenericAuth(val message: String, val throwable: Throwable? = null) : Auth
    }

    data class Generic(val message: String, val throwable: Throwable? = null) : AppError
}

/**
 * Type-safe Result wrapper for clean architecture data flow.
 */
sealed interface AppResult<out T, out E : AppError> {
    data class Success<out T>(val data: T) : AppResult<T, Nothing>
    data class Error<out E : AppError>(val error: E) : AppResult<Nothing, E>

    fun isSuccess(): Boolean = this is Success
    fun isError(): Boolean = this is Error

    fun getOrNull(): T? = when (this) {
        is Success -> data
        is Error -> null
    }
}

inline fun <T, E : AppError, R> AppResult<T, E>.map(transform: (T) -> R): AppResult<R, E> {
    return when (this) {
        is AppResult.Success -> AppResult.Success(transform(data))
        is AppResult.Error -> this
    }
}

inline fun <T, E : AppError> AppResult<T, E>.onSuccess(action: (T) -> Unit): AppResult<T, E> {
    if (this is AppResult.Success) action(data)
    return this
}

inline fun <T, E : AppError> AppResult<T, E>.onError(action: (E) -> Unit): AppResult<T, E> {
    if (this is AppResult.Error) action(error)
    return this
}

