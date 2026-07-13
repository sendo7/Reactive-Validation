package com.example.reactivevalidation

import android.text.Editable
import android.text.TextWatcher
import android.widget.EditText
import com.example.reactivevalidation.lib.ValidateResult
import com.example.reactivevalidation.lib.Validator
import com.example.reactivevalidation.lib.run
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.map

/**
 * แปลงการพิมพ์ของ EditText ให้เป็น Flow<String>
 * (เทียบ textField.rx.text ใน RxSwift)
 */
fun EditText.textChanges(): Flow<String> = callbackFlow {
    val watcher = object : TextWatcher {
        override fun afterTextChanged(s: Editable?) {
            trySend(s?.toString().orEmpty())
        }
        override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
    }
    addTextChangedListener(watcher)
    trySend(text.toString())           // emit ค่าปัจจุบันทันที
    awaitClose { removeTextChangedListener(watcher) }
}

/** ทุก validation return Flow (แนวคิดใหม่จากสไลด์ slide 3)
 *  pure layer (Validator/ValidateResult/run) มาจาก validation-lib */
fun EditText.validate(vararg rules: Validator): Flow<ValidateResult> =
    textChanges().map { value -> rules.toList().run(value) }
