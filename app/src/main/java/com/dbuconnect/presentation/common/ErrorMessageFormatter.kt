package com.dbuconnect.presentation.common

import retrofit2.HttpException
import java.io.IOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

fun Throwable.toUserFriendlyMessage(fallback: String = "Something went wrong. Please try again."): String {
    return when (this) {
        is UnknownHostException,
        is ConnectException,
        is NoRouteToHostException ->
            "No internet connection. Check your Wi-Fi or mobile data and try again."
        is SocketTimeoutException ->
            "The request timed out. Please check your connection and try again."
        is SSLException ->
            "Secure connection failed. Check your network or device date and time."
        is HttpException -> when (code()) {
            400, 422 -> message?.takeIf { it.isNotBlank() && !it.startsWith("HTTP ") }
                ?: "The request could not be processed. Please check your input and try again."
            401 -> "Your session expired. Please sign in again."
            403 -> "You don't have permission to perform this action."
            404 -> "The requested item was not found. It may have been removed."
            409 -> "This action conflicts with the current state. Refresh and try again."
            429 -> "Too many requests. Please wait a moment and try again."
            in 500..599 -> "Server is temporarily unavailable. Please try again shortly."
            else -> fallback
        }
        is IOException -> "Network error occurred. Please check your connection and try again."
        else -> {
            val raw = message?.trim().orEmpty()
            if (raw.isNotBlank() &&
                !raw.startsWith("java.", ignoreCase = true) &&
                !raw.startsWith("kotlin.", ignoreCase = true) &&
                !raw.contains("Unable to resolve host", ignoreCase = true) &&
                !raw.contains("Chain validation failed", ignoreCase = true)
            ) {
                raw
            } else {
                fallback
            }
        }
    }
}
