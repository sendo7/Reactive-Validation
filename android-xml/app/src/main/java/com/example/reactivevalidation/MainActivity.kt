package com.example.reactivevalidation

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import com.example.reactivevalidation.lib.FormViewModel
import com.example.reactivevalidation.lib.ValidateResult
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach

/**
 * ตัวอย่างฝั่ง XML Views + Kotlin Coroutines/Flow
 * map กับสไลด์: validate() return Flow, combine รวมหลาย field, collect คุม button
 *
 * โครงสร้างเหมือน android-compose แต่ binding ต่างกัน:
 * - compose ใช้ collectAsState() ใน Composable
 * - xml ใช้ .onEach{}.launchIn(lifecycleScope) ใน Activity
 * logic ทั้งหมดอยู่ใน FormViewModel (mirror compose)
 */
class MainActivity : AppCompatActivity() {

    private lateinit var emailLayout: TextInputLayout
    private lateinit var passwordLayout: TextInputLayout
    private lateinit var confirmLayout: TextInputLayout
    private lateinit var email: TextInputEditText
    private lateinit var password: TextInputEditText
    private lateinit var confirm: TextInputEditText
    private lateinit var submit: android.widget.Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        emailLayout = findViewById(R.id.emailLayout)
        passwordLayout = findViewById(R.id.passwordLayout)
        confirmLayout = findViewById(R.id.confirmLayout)
        email = findViewById(R.id.email)
        password = findViewById(R.id.password)
        confirm = findViewById(R.id.confirm)
        submit = findViewById(R.id.submit)

        val vm = ViewModelProvider(this).get(FormViewModel::class.java)

        // --- wire EditText → ViewModel (text changes feed ViewModel) ---
        email.textChanges().onEach { vm.onEmailChange(it) }.launchIn(lifecycleScope)
        password.textChanges().onEach { vm.onPasswordChange(it) }.launchIn(lifecycleScope)
        confirm.textChanges().onEach { vm.onConfirmChange(it) }.launchIn(lifecycleScope)

        // --- collect StateFlow → bind ผลแต่ละ field ไปที่ error ใต้ช่อง (เทียบ slide 6) ---
        vm.emailResult.onEach { showField(emailLayout, it) }.launchIn(lifecycleScope)
        vm.passwordResult.onEach { showField(passwordLayout, it) }.launchIn(lifecycleScope)
        vm.confirmResult.onEach { showField(confirmLayout, it) }.launchIn(lifecycleScope)

        // --- collect formValidate → คุมปุ่ม (slide 10) ---
        // lifecycleScope ยกเลิกอัตโนมัติเมื่อ onDestroy (กัน leak)
        vm.formValidate.onEach { result ->
            submit.isEnabled = result.isValidate
        }.launchIn(lifecycleScope)
    }

    private fun showField(layout: TextInputLayout, result: ValidateResult) {
        if (result.isValidate) {
            layout.error = null
        } else if (layout.editText?.text?.isNotEmpty() == true) {
            layout.error = result.message
        } else {
            layout.error = null
        }
    }
}
