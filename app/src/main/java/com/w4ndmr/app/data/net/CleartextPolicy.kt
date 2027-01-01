package com.w4ndmr.app.data.net

import okhttp3.HttpUrl
import okhttp3.Interceptor
import okhttp3.Response

object CleartextPolicy {
    fun check(url: HttpUrl) {
        if (!url.isHttps) {
            throw PolicyViolationException("Cleartext HTTP is not allowed for downloads and media probes")
        }
    }
}

class HttpsOnlyInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        DestinationPolicy.check(chain.request().url)
        return chain.proceed(chain.request())
    }
}
