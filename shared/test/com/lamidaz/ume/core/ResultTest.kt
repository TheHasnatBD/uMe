package com.lamidaz.ume.core

import com.lamidaz.ume.core.domain.AppError
import com.lamidaz.ume.core.domain.AppResult
import com.lamidaz.ume.core.domain.map
import com.lamidaz.ume.core.domain.onError
import com.lamidaz.ume.core.domain.onSuccess
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ResultTest {

    @Test
    fun testAppResultSuccessMapping() {
        val result: AppResult<String, AppError> = AppResult.Success("uMe Social")
        var successCalled = false

        val mapped = result.map { it.uppercase() }
        mapped.onSuccess {
            successCalled = true
            assertEquals("UME SOCIAL", it)
        }

        assertTrue(successCalled)
        assertTrue(mapped.isSuccess())
    }

    @Test
    fun testAppResultErrorHandling() {
        val errorResult: AppResult<String, AppError> = AppResult.Error(AppError.Auth.InvalidCredentials)
        var errorCalled = false

        errorResult.onError { err ->
            errorCalled = true
            assertEquals(AppError.Auth.InvalidCredentials, err)
        }

        assertTrue(errorCalled)
        assertTrue(errorResult.isError())
    }
}
