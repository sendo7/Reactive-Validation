# android-xml — Code Walkthrough

> อธิบายโค้ดใน `android-xml/` แบบละเอียด สำหรับ developer ที่กำลังเรียนรู้ reactive/Flow
> อ่านคู่กับ: [`validation-lib/EXPLAINED.md`](../validation-lib/EXPLAINED.md) (logic layer), [`android-compose/EXPLAINED.md`](../android-compose/EXPLAINED.md) (declarative binding)

## 1. Purpose — xml app คืออะไร

`android-xml` คือ demo ฝั่ง **XML Views + AppCompat + Material Components** ที่ bind validation logic แบบ **imperative** ผ่าน `.onEach{}.launchIn(lifecycleScope)`

จุดสำคัญ: **logic ทั้งหมดอยู่ใน `validation-lib`** (ดู [`validation-lib/EXPLAINED.md`](../validation-lib/EXPLAINED.md)) app นี้มีแค่ **binding layer** — เชื่อม EditText เข้า ViewModel แล้ว collect StateFlow ออกมา bind UI

## 2. Composite build wiring — ใช้ lib ยังไง

### `settings.gradle`
```groovy
rootProject.name = "ReactiveValidationXml"
include ':app'

// Composite build — shared validation library (auto-substituted by root project name "validation-lib")
includeBuild("../validation-lib")
```

`includeBuild("../validation-lib")` — ดึง `validation-lib` เข้ามาเป็น composite build ไม่ใช่ module ของ project นี้  Gradle จะ build lib แยก แล้ว substitue dependency ให้

### `app/build.gradle`
```groovy
dependencies {
    implementation 'androidx.lifecycle:lifecycle-runtime-ktx:2.8.2'
    implementation 'org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1'

    // Shared validation library (composite build — provides lifecycle-viewmodel-ktx + coroutines via api)
    implementation 'com.example.reactivevalidation:validation-lib'
    ...
}
```

- `implementation 'com.example.reactivevalidation:validation-lib'` — อ้าง lib ตาม coordinates (group:artifact)
- **Auto-substitution**: ชื่อ root project ของ lib คือ `validation-lib` ตรงกับ artifact name → Gradle แทน dependency นี้ด้วย included build อัตโนมัติ (ไม่ต้อง `dependencySubstitution` block)
- ไม่ต้อง declare `lifecycle-viewmodel-ktx` เอง — lib expose ผ่าน `api` แล้ว (transitive)
- **ไม่ต้อง publish** ไป maven — composite build ใช้ source ตรงๆ

## 3. โครงสร้างไฟล์

```
android-xml/app/src/main/java/com/example/reactivevalidation/
├── FlowExt.kt        # UI binding: textChanges() + EditText.validate()
└── MainActivity.kt   # wire EditText → ViewModel, collect StateFlow → bind UI
```

package `com.example.reactivevalidation` (ไม่มี `.lib`) — ต่างจาก lib เพื่อกัน duplicate-class

---

## 4. `FlowExt.kt` — แปลง EditText เป็น Flow

```kotlin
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

fun EditText.validate(vararg rules: Validator): Flow<ValidateResult> =
    textChanges().map { value -> rules.toList().run(value) }
```

### `EditText.textChanges()` — แปลงการพิมพ์เป็น Flow<String>
เทียบ `textField.rx.text` ใน RxSwift — เปลี่ยน callback-based `TextWatcher` ให้เป็น `Flow<String>`

**ทำงานยังไง:**
- `callbackFlow { ... }` — สร้าง Flow ที่ใช้ channel ส่งค่า; รัน block ตอนมี collector
- สร้าง `TextWatcher` และ `addTextChangedListener` — ทุกครั้งที่ text เปลี่ยน → `afterTextChanged` → `trySend(...)` ส่งค่าใหม่เข้า channel
- `trySend(text.toString())` — emit ค่าปัจจุบันทันทีตอนเริ่ม (ก่อนมีการพิมพ์) ให้ subscriber ได้ค่าเริ่มต้นไม่ใช่รอจนกว่าจะพิมพ์
- `awaitClose { removeTextChangedListener(watcher) }` — รอจนกว่า Flow ถูก cancel แล้วค่อ remove watcher → **cleanup กัน leak**

**สำคัญ:** `beforeTextChanged`/`onTextChanged` ว่างไว้ — ใช้แค่ `afterTextChanged` เพราะต้องการค่าหลังเปลี่ยน

### `EditText.validate(vararg rules)` — validate return Flow (slide 3)
```kotlin
fun EditText.validate(vararg rules: Validator): Flow<ValidateResult> =
    textChanges().map { value -> rules.toList().run(value) }
```
- `textChanges()` — ได้ Flow<String> ของการพิมพ์
- `.map { rules.toList().run(value) }` — แปลงทุกค่าที่พิมพ์เป็น `ValidateResult` โดยรัน validators (`.run` มาจาก lib)
- คืน `Flow<ValidateResult>` — stream ของ result ตามเวลา

`Validator`/`ValidateResult`/`run` import จาก `com.example.reactivevalidation.lib` (pure layer ของ lib)

> หมายเหตุ: ใน `MainActivity` ปัจจุบัน **ไม่ได้ใช้ `EditText.validate()` ตรงๆ** แล้ว — ย้ายไปผ่าน ViewModel หมด แต่เก็บฟังก์ชันนี้ไว้ใน `FlowExt.kt` เป็น utility (กัน break ผู้ที่ copy ไปใช้)

---

## 5. `MainActivity.kt` — binding layer

```kotlin
class MainActivity : AppCompatActivity() {
    private lateinit var emailLayout: TextInputLayout
    // ... password, confirm, submit

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        emailLayout = findViewById(R.id.emailLayout)
        // ... findViewById ทั้งหมด

        val vm = ViewModelProvider(this).get(FormViewModel::class.java)

        // --- wire EditText → ViewModel (text changes feed ViewModel) ---
        email.textChanges().onEach { vm.onEmailChange(it) }.launchIn(lifecycleScope)
        password.textChanges().onEach { vm.onPasswordChange(it) }.launchIn(lifecycleScope)
        confirm.textChanges().onEach { vm.onConfirmChange(it) }.launchIn(lifecycleScope)

        // --- collect StateFlow → bind ผลแต่ละ field ไปที่ error ใต้ช่อง (slide 6) ---
        vm.emailResult.onEach { showField(emailLayout, it) }.launchIn(lifecycleScope)
        vm.passwordResult.onEach { showField(passwordLayout, it) }.launchIn(lifecycleScope)
        vm.confirmResult.onEach { showField(confirmLayout, it) }.launchIn(lifecycleScope)

        // --- collect formValidate → คุมปุ่ม (slide 10) ---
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
```

### 5.1 `ViewModelProvider(this).get(FormViewModel::class.java)`
สร้าง/เรียก `FormViewModel` ที่ผูกกับ Activity นี้ — ViewModel รอดีข้าม config change (เช่นหมุนจอ) ใช้ตัวเดียวกัน `FormViewModel` import จาก `com.example.reactivevalidation.lib`

### 5.2 Wire EditText → ViewModel
```kotlin
email.textChanges().onEach { vm.onEmailChange(it) }.launchIn(lifecycleScope)
```
- `email.textChanges()` — Flow<String> ของการพิมพ์ (จาก `FlowExt.kt`)
- `.onEach { vm.onEmailChange(it) }` — ทุกค่าที่พิมพ์ → ส่งเข้า ViewModel
- `.launchIn(lifecycleScope)` — เริ่ม collect ใน `lifecycleScope`

**flow ของข้อมูล:** user พิมพ์ → `textChanges` emit → `onEmailChange` → `_email.value` เปลี่ยน → `emailValidate` รัน → `emailResult` emit ค่าใหม่ → (collect ในขั้นถัดไป) → `showField` อัปเดต error

### 5.3 Collect per-field result → bind error (slide 6)
```kotlin
vm.emailResult.onEach { showField(emailLayout, it) }.launchIn(lifecycleScope)
```
- `vm.emailResult` — `StateFlow<ValidateResult>` จาก lib (ดู [`validation-lib/EXPLAINED.md` §5.6](../validation-lib/EXPLAINED.md))
- `.onEach { showField(emailLayout, it) }` — ทุกครั้งที่ result เปลี่ยน → อัปเดต error ของช่อง
- `.launchIn(lifecycleScope)` — collect ใน scope ที่ cancel อัตโนมัติ

### 5.4 Collect formValidate → คุมปุ่ม (slide 10)
```kotlin
vm.formValidate.onEach { result ->
    submit.isEnabled = result.isValidate
}.launchIn(lifecycleScope)
```
- `vm.formValidate` — `StateFlow<ValidateResult>` รวมทั้ง form (ดู [`validation-lib/EXPLAINED.md` §5.5](../validation-lib/EXPLAINED.md))
- ทุกครั้งที่ form result เปลี่ยน → `submit.isEnabled = result.isValidate` (valid → enable, invalid → disable)

### 5.5 `lifecycleScope` — ทำไมใช้ scope นี้
`lifecycleScope` คือ `CoroutineScope` ที่ผูกกับ Lifecycle ของ Activity — cancel อัตโนมัติเมื่อ `onDestroy()` → ทุก collection ที่ `launchIn` ใน scope นี้จะถูก cancel ไปด้วย → **กัน leak** หลัง Activity destroy

### 5.6 `showField()` — โลจิกแสดง error
```kotlin
private fun showField(layout: TextInputLayout, result: ValidateResult) {
    if (result.isValidate) {
        layout.error = null
    } else if (layout.editText?.text?.isNotEmpty() == true) {
        layout.error = result.message
    } else {
        layout.error = null
    }
}
```
- valid → ล้าง error
- invalid **และ field ไม่ว่าง** → แสดง `result.message`
- invalid แต่ field ว่าง → ล้าง error (ไม่ show "required" ตอนยังไม่ได้พิมพ์อะไร — ปรับปรุง UX)

---

## 6. เปรียบเทียบกับ android-compose

| | android-xml | android-compose |
|---|---|---|
| Binding | `.onEach{}.launchIn(lifecycleScope)` (imperative) | `collectAsState()` (declarative) |
| อัปเดต UI | manual — เรียก `layout.error = ...`/`submit.isEnabled = ...` ใน `onEach` | อัตโนมัติ — Compose recompose เมื่อ State เปลี่ยน |
| ViewModel | `ViewModelProvider(this).get(...)` | `viewModel()` composable |
| Logic | **เหมือนกัน** — ใช้ `validation-lib` ตัวเดียวกัน | **เหมือนกัน** |

**ข้อสรุป:** ต่างแค่ binding layer (imperative vs declarative) logic ทั้งหมดอยู่ใน lib → ดู [`android-compose/EXPLAINED.md`](../android-compose/EXPLAINED.md) สำหรับฝั่ง declarative

---

## 7. Slide map

| Section | Slide | แนวคิด |
|---|---|---|
| `EditText.validate()` return `Flow` | slide 3 | validate return Flow |
| collect `emailResult`/`passwordResult`/`confirmResult` → `showField` | slide 6 | bind ผลแต่ละ field ไป error |
| (cross-field combine อยู่ใน lib) | slide 7 | ดู `validation-lib/EXPLAINED.md` |
| (form combine อยู่ใน lib) | slide 9 | ดู `validation-lib/EXPLAINED.md` |
| collect `formValidate` → `submit.isEnabled` | slide 10 | คุมปุ่มจาก form result |

---

## 8. สรุป xml app

- **`FlowExt.kt`** — `textChanges()` แปลง EditText เป็น Flow (callbackFlow + TextWatcher + awaitClose cleanup); `EditText.validate()` utility (เก็บไว้ ไม่ได้ใช้ใน MainActivity แล้ว)
- **`MainActivity`** — wire `textChanges → vm.onXChange`, collect `vm.*Result → showField`, collect `vm.formValidate → submit.isEnabled`; ทุกอย่างใน `lifecycleScope` (กัน leak)
- **logic ทั้งหมดอยู่ใน lib** — app มีแค่ binding layer
