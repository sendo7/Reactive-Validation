package com.example.reactivevalidation.lib

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test

/**
 * Unit test สำหรับ FormViewModel — ตรวจ StateFlow<ValidateResult>
 * ใช้ runTest + Dispatchers.setMain(StandardTestDispatcher())
 * StateFlow ใช้ stateIn(WhileSubscribed) → ต้อง subscribe จริง via launch { collect {} }
 */
@OptIn(ExperimentalCoroutinesApi::class)
class FormViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `formValidate ค่าเริ่มต้นเป็น init`() = runTest(testDispatcher) {
        val vm = FormViewModel()

        assertThat(vm.formValidate.value).isEqualTo(ValidateResult(false, "init"))
    }

    // --- emailResult ---

    @Test
    fun `email ว่าง ทำให้ emailResult invalid required`() = runTest(testDispatcher) {
        val vm = FormViewModel()
        val job = launch { vm.emailResult.collect {} }

        vm.onEmailChange("")
        advanceUntilIdle()

        assertThat(vm.emailResult.value).isEqualTo(ValidateResult.invalid("required"))
        job.cancel()
    }

    @Test
    fun `email ไม่ถูกต้อง ทำให้ emailResult invalid email`() = runTest(testDispatcher) {
        val vm = FormViewModel()
        val job = launch { vm.emailResult.collect {} }

        vm.onEmailChange("abc")
        advanceUntilIdle()

        assertThat(vm.emailResult.value).isEqualTo(ValidateResult.invalid("invalid email"))
        job.cancel()
    }

    @Test
    fun `email ถูกต้อง ทำให้ emailResult valid`() = runTest(testDispatcher) {
        val vm = FormViewModel()
        val job = launch { vm.emailResult.collect {} }

        vm.onEmailChange("a@b.com")
        advanceUntilIdle()

        assertThat(vm.emailResult.value).isEqualTo(ValidateResult.valid())
        job.cancel()
    }

    // --- passwordResult และ confirmResult ---

    @Test
    fun `password สั้นกว่า 6 ทำให้ passwordResult invalid`() = runTest(testDispatcher) {
        val vm = FormViewModel()
        val job = launch { vm.passwordResult.collect {} }

        vm.onPasswordChange("abc")
        advanceUntilIdle()

        assertThat(vm.passwordResult.value).isEqualTo(ValidateResult.invalid("min 6 chars"))
        job.cancel()
    }

    @Test
    fun `password ยาวพอ ทำให้ passwordResult valid`() = runTest(testDispatcher) {
        val vm = FormViewModel()
        val job = launch { vm.passwordResult.collect {} }

        vm.onPasswordChange("abcdef")
        advanceUntilIdle()

        assertThat(vm.passwordResult.value).isEqualTo(ValidateResult.valid())
        job.cancel()
    }

    @Test
    fun `confirm ว่าง ทำให้ confirmResult invalid required`() = runTest(testDispatcher) {
        val vm = FormViewModel()
        val job = launch { vm.confirmResult.collect {} }

        vm.onConfirmChange("")
        advanceUntilIdle()

        assertThat(vm.confirmResult.value).isEqualTo(ValidateResult.invalid("required"))
        job.cancel()
    }

    @Test
    fun `confirm ไม่ตรง password ทำให้ confirmResult invalid not match`() = runTest(testDispatcher) {
        val vm = FormViewModel()
        val job = launch { vm.confirmResult.collect {} }

        vm.onPasswordChange("abcdef")
        vm.onConfirmChange("xyz123")
        advanceUntilIdle()

        assertThat(vm.confirmResult.value).isEqualTo(ValidateResult.invalid("not match"))
        job.cancel()
    }

    @Test
    fun `confirm ตรง password ทำให้ confirmResult valid`() = runTest(testDispatcher) {
        val vm = FormViewModel()
        val job = launch { vm.confirmResult.collect {} }

        vm.onPasswordChange("abcdef")
        vm.onConfirmChange("abcdef")
        advanceUntilIdle()

        assertThat(vm.confirmResult.value).isEqualTo(ValidateResult.valid())
        job.cancel()
    }

    // --- formValidate รวมทั้ง form ---

    @Test
    fun `ทุก field valid ทำให้ formValidate valid`() = runTest(testDispatcher) {
        val vm = FormViewModel()
        val job = launch { vm.formValidate.collect {} }

        vm.onEmailChange("a@b.com")
        vm.onPasswordChange("abcdef")
        vm.onConfirmChange("abcdef")
        advanceUntilIdle()

        assertThat(vm.formValidate.value).isEqualTo(ValidateResult.valid())
        job.cancel()
    }

    @Test
    fun `มี field invalid ทำให้ formValidate invalid พร้อม message ของ field แรกที่ invalid`() = runTest(testDispatcher) {
        val vm = FormViewModel()
        val job = launch { vm.formValidate.collect {} }

        vm.onEmailChange("abc")
        vm.onPasswordChange("abcdef")
        vm.onConfirmChange("abcdef")
        advanceUntilIdle()

        val result = vm.formValidate.value
        assertThat(result.isValidate).isFalse()
        assertThat(result.message).isEqualTo("invalid email")
        job.cancel()
    }

    @Test
    fun `แก้ field ให้ถูกต้องทั้งหมด formValidate กลับเป็น valid`() = runTest(testDispatcher) {
        val vm = FormViewModel()
        val job = launch { vm.formValidate.collect {} }

        vm.onEmailChange("abc")
        vm.onPasswordChange("abc")
        vm.onConfirmChange("xyz")
        advanceUntilIdle()

        vm.onEmailChange("a@b.com")
        vm.onPasswordChange("abcdef")
        vm.onConfirmChange("abcdef")
        advanceUntilIdle()

        assertThat(vm.formValidate.value).isEqualTo(ValidateResult.valid())
        job.cancel()
    }
}
