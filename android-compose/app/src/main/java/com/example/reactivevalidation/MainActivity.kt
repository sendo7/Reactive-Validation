package com.example.reactivevalidation

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.reactivevalidation.lib.FormViewModel
import com.example.reactivevalidation.lib.ValidateResult

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme { FormScreen() } }
    }
}

@Composable
fun FormScreen(vm: FormViewModel = viewModel()) {
    val email by vm.email.collectAsState()
    val password by vm.password.collectAsState()
    val confirm by vm.confirm.collectAsState()

    val emailResult by vm.emailResult.collectAsState()
    val passwordResult by vm.passwordResult.collectAsState()
    val confirmResult by vm.confirmResult.collectAsState()
    val formResult by vm.formValidate.collectAsState()      // bind ผลทั้ง form

    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Reactive Form Validation (Compose)", style = MaterialTheme.typography.headlineSmall)

        ValidatedField(
            value = email,
            onValueChange = vm::onEmailChange,
            label = "Email",
            result = emailResult
        )
        ValidatedField(
            value = password,
            onValueChange = vm::onPasswordChange,
            label = "Password (min 6)",
            result = passwordResult
        )
        ValidatedField(
            value = confirm,
            onValueChange = vm::onConfirmChange,
            label = "Confirm password",
            result = confirmResult
        )

        // ปุ่ม enable/disable ตามผล validate ของทั้ง form (เทียบ slide 10)
        Button(
            onClick = { /* submit */ },
            enabled = formResult.isValidate,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (formResult.isValidate) "Submit" else "Fill all fields")
        }

        if (!formResult.isValidate && formResult.message.isNotEmpty()) {
            Text(formResult.message, color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
fun ValidatedField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    result: ValidateResult
) {
    Column {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(label) },
            isError = !result.isValidate && value.isNotEmpty(),
            supportingText = {
                if (!result.isValidate && value.isNotEmpty()) Text(result.message)
            },
            modifier = Modifier.fillMaxWidth()
        )
    }
}
