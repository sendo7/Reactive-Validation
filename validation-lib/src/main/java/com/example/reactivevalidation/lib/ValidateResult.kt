package com.example.reactivevalidation.lib

/** ผลลัพธ์ของการ validate (เทียบ ValidateResult ในสไลด์) */
data class ValidateResult(
    val isValidate: Boolean,
    val message: String = ""
) {
    companion object {
        fun valid() = ValidateResult(true)
        fun invalid(message: String) = ValidateResult(false, message)
    }
}
