package com.example.reactivevalidation.lib

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/** Unit test สำหรับ ValidateResult factory — ตรวจสอบการสร้างค่า valid/invalid */
class ValidateResultTest {

    @Test
    fun `valid สร้าง isValidate true และ message ว่าง`() {
        val result = ValidateResult.valid()

        assertThat(result.isValidate).isTrue()
        assertThat(result.message).isEmpty()
    }

    @Test
    fun `invalid สร้าง isValidate false พร้อม message`() {
        val result = ValidateResult.invalid("required")

        assertThat(result.isValidate).isFalse()
        assertThat(result.message).isEqualTo("required")
    }
}
