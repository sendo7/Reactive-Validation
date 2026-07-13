package com.example.reactivevalidation.lib

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.*

/**
 * Form ฝั่ง shared library: ใช้ StateFlow (เทียบ BehaviorRelay ใน iOS)
 * ทุก field คือ MutableStateFlow → validate() return Flow<ValidateResult>
 * รวมด้วย combine() (เทียบ Combine ในสไลด์)
 *
 * UI-agnostic — consume ได้ทั้ง Compose (collectAsState) และ XML Views (onEach/launchIn)
 */
class FormViewModel : ViewModel() {

    // --- state ของแต่ละ field ---
    private val _email = MutableStateFlow("")
    val email: StateFlow<String> = _email.asStateFlow()

    private val _password = MutableStateFlow("")
    val password: StateFlow<String> = _password.asStateFlow()

    private val _confirm = MutableStateFlow("")
    val confirm: StateFlow<String> = _confirm.asStateFlow()

    fun onEmailChange(v: String) { _email.value = v }
    fun onPasswordChange(v: String) { _password.value = v }
    fun onConfirmChange(v: String) { _confirm.value = v }

    // --- validate แต่ละ field เป็น Flow ---
    private fun emailValidate(): Flow<ValidateResult> =
        _email.map { listOf(Validators.notBlank, Validators.email).run(it) }

    private fun passwordValidate(): Flow<ValidateResult> =
        _password.map { listOf(Validators.notBlank, Validators.minLength(6)).run(it) }

    private fun confirmValidate(): Flow<ValidateResult> =
        combine(_password, _confirm) { p, c ->
            when {
                c.isBlank() -> ValidateResult.invalid("required")
                c != p -> ValidateResult.invalid("not match")
                else -> ValidateResult.valid()
            }
        }

    // --- รวมทั้ง form ด้วย combine ---
    val formValidate: StateFlow<ValidateResult> = combine(
        emailValidate(),
        passwordValidate(),
        confirmValidate()
    ) { r1, r2, r3 ->
        val bad = listOf(r1, r2, r3).firstOrNull { !it.isValidate }
        ValidateResult(bad == null, bad?.message.orEmpty())
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ValidateResult(false, "init")
    )

    // ผล validate แยก field เพื่อ show error ใต้แต่ละช่อง
    val emailResult: StateFlow<ValidateResult> =
        emailValidate().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ValidateResult(true))
    val passwordResult: StateFlow<ValidateResult> =
        passwordValidate().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ValidateResult(true))
    val confirmResult: StateFlow<ValidateResult> =
        confirmValidate().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ValidateResult(true))
}
