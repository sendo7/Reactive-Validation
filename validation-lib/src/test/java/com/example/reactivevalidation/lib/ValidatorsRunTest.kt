package com.example.reactivevalidation.lib

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/** Unit test สำหรับ List<Validator>.run extension */
class ValidatorsRunTest {

    @Test
    fun `empty list คืน valid`() {
        assertThat(emptyList<Validator>().run("")).isEqualTo(ValidateResult.valid())
    }

    @Test
    fun `rule แรกที่ fail คืน invalid ของ rule นั้น`() {
        val rules = listOf(Validators.notBlank, Validators.email)

        assertThat(rules.run("")).isEqualTo(ValidateResult.invalid("required"))
    }

    @Test
    fun `rule ถัดไป fail เมื่อ rule ก่อนหน้าผ่าน`() {
        val rules = listOf(Validators.notBlank, Validators.email)

        assertThat(rules.run("abc")).isEqualTo(ValidateResult.invalid("invalid email"))
    }

    @Test
    fun `ทุก rule ผ่าน คืน valid`() {
        val rules = listOf(Validators.notBlank, Validators.email)

        assertThat(rules.run("a@b.com")).isEqualTo(ValidateResult.valid())
    }
}
