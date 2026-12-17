package com.example.meteomap.domain.model

import java.io.IOException

/**
 * Typed domain/data errors surfaced to the UI layer.
 * Note: [UnauthorizedException] and [NoInternetException] extend [IOException]
 * so OkHttp interceptors can throw them directly without wrapping.
 */
class UnauthorizedException(
    message: String = "Authentication required to access weather data."
) : IOException(message)

class NoInternetException(
    message: String = "No internet connection. Please check your network and try again."
) : IOException(message)

class ApiException(
    val statusCode: Int? = null,
    message: String = "Failed to load weather data from api.meteo.lt."
) : Exception(message)
