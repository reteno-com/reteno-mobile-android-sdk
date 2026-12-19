package com.reteno.core.data.remote.api

internal enum class HttpMethod(
    val httpMethodName: String,
    val sendsBody: Boolean,
    val answersWithBody: Boolean
) {
    PUT("PUT", sendsBody = true, answersWithBody = true),
    POST("POST", sendsBody = true, answersWithBody = true),
    GET("GET", sendsBody = false, answersWithBody = true),
    HEAD("HEAD", sendsBody = false, answersWithBody = false)
}
