package com.w4ndmr.app.data.net

import java.io.IOException

/** A failure that retrying the same request cannot fix. */
open class NonRetryableException(message: String, cause: Throwable? = null) : IOException(message, cause)

class PolicyViolationException(message: String, cause: Throwable? = null) :
    NonRetryableException(message, cause)

class StorageException(message: String, cause: Throwable? = null) :
    NonRetryableException(message, cause)

class ResourceChangedException(message: String) : NonRetryableException(message)
