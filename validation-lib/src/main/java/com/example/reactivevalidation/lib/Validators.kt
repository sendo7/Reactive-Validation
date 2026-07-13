package com.example.reactivevalidation.lib

/** กฎการ validate แบบ pure function — test ง่าย, reuse ได้ */
typealias Validator = (String) -> ValidateResult

object Validators {
    val notBlank: Validator = { v ->
        if (v.isBlank()) ValidateResult.invalid("required") else ValidateResult.valid()
    }

    fun minLength(n: Int): Validator = { v ->
        if (v.length < n) ValidateResult.invalid("min $n chars") else ValidateResult.valid()
    }

    val email: Validator = { v ->
        if (v.contains("@") && v.contains(".")) ValidateResult.valid()
        else ValidateResult.invalid("invalid email")
    }
}

/** รวมหลาย validator ตามลำดับ — คืน invalid ของ rule แรกที่ fail; ถ้าทุก rule ผ่าน คืน valid */
fun List<Validator>.run(value: String): ValidateResult =
    firstNotNullOfOrNull { it(value).takeUnless { r -> r.isValidate } }
        ?: ValidateResult.valid()
