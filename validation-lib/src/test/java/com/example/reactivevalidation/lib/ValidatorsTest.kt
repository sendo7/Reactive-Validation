package com.example.reactivevalidation.lib

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/** Unit test สำหรับ Validators pure function */
class ValidatorsTest {

    // --- notBlank ---

    @Test
    fun `notBlank ค่าว่าง คืน invalid required`() {
        assertThat(Validators.notBlank("")).isEqualTo(ValidateResult.invalid("required"))
    }

    @Test
    fun `notBlank ค่าไม่ว่าง คืน valid`() {
        assertThat(Validators.notBlank("abc")).isEqualTo(ValidateResult.valid())
    }

    // --- minLength ---

    @Test
    fun `minLength สั้นกว่า n คืน invalid`() {
        assertThat(Validators.minLength(6)("abc")).isEqualTo(ValidateResult.invalid("min 6 chars"))
    }

    @Test
    fun `minLength เท่ากับ n คืน valid`() {
        assertThat(Validators.minLength(6)("abcdef")).isEqualTo(ValidateResult.valid())
    }

    // --- email ---

    @Test
    fun `email มี @ และ dot คืน valid`() {
        assertThat(Validators.email("a@b.com")).isEqualTo(ValidateResult.valid())
    }

    @Test
    fun `email ขาด @ คืน invalid`() {
        assertThat(Validators.email("abc.com")).isEqualTo(ValidateResult.invalid("invalid email"))
    }

    @Test
    fun `email ขาด dot คืน invalid`() {
        assertThat(Validators.email("a@b")).isEqualTo(ValidateResult.invalid("invalid email"))
    }
}
