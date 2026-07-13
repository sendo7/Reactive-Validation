# android-compose — Code Walkthrough

> อธิบายโค้ดใน `android-compose/` แบบละเอียด สำหรับ developer ที่กำลังเรียนรู้ reactive/Flow
> อ่านคู่กับ: [`validation-lib/EXPLAINED.md`](../validation-lib/EXPLAINED.md) (logic layer), [`android-xml/EXPLAINED.md`](../android-xml/EXPLAINED.md) (imperative binding)

## 1. Purpose — compose app คืออะไร

`android-compose` คือ demo ฝั่ง **Jetpack Compose + Material3** ที่ bind validation logic แบบ **declarative** ผ่าน `collectAsState()` — Compose อัปเดต UI อัตโนมัติเมื่อ State เปลี่ยน (recomposition)

จุดสำคัญ: **logic ทั้งหมดอยู่ใน `validation-lib`** (ดู [`validation-lib/EXPLAINED.md`](../validation-lib/EXPLAINED.md)) app นี้มีแค่ **binding layer** — collect StateFlow ออกมาเป็น Compose State แล้วใช้ใน Composable

## 2. Composite build wiring — ใช้ lib ยังไง

### `settings.gradle.kts`
```kotlin
rootProject.name = "ReactiveValidationCompose"
include(":app")

// Composite build — shared validation library (auto-substituted by root project name "validation-lib")
includeBuild("../validation-lib")
```
เหมือน xml app — `includeBuild("../validation-lib")` ดึง lib เข้ามาเป็น composite build (ดูรายละเอียดที่ [`android-xml/EXPLAINED.md` §2](../android-xml/EXPLAINED.md))

### `app/build.gradle.kts`
```kotlin
dependencies {
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.2")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.2")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")

    // Shared validation library (composite build — provides lifecycle-viewmodel-ktx + coroutines via api)
    implementation("com.example.reactivevalidation:validation-lib")
    ...
}
```

- `implementation("com.example.reactivevalidation:validation-lib")` — auto-substitution เหมือน xml
- **เก็บ `lifecycle-viewmodel-compose:2.8.2` ไว้** — ให้ `viewModel()` composable ที่ใช้ใน `FormScreen` (ดู §4.2); lib ให้แค่ `lifecycle-viewmodel-ktx` (ผ่าน `api`) ส่วน compose-specific delegate ต้อง declare เอง
- ไม่ต้อง publish — composite build ใช้ source ตรงๆ

## 3. โครงสร้างไฟล์

```
android-compose/app/src/main/java/com/example/reactivevalidation/
└── MainActivity.kt   # FormScreen + ValidatedField Composable
```

package `com.example.reactivevalidation` (ไม่มี `.lib`) — ต่างจาก lib เพื่อกัน duplicate-class

---

## 4. `MainActivity.kt` — Composable binding layer

```kotlin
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

    Column(...) {
        Text("Reactive Form Validation (Compose)", ...)

        ValidatedField(value = email, onValueChange = vm::onEmailChange, label = "Email", result = emailResult)
        ValidatedField(value = password, onValueChange = vm::onPasswordChange, label = "Password (min 6)", result = passwordResult)
        ValidatedField(value = confirm, onValueChange = vm::onConfirmChange, label = "Confirm password", result = confirmResult)

        // ปุ่ม enable/disable ตามผล validate ของทั้ง form (slide 10)
        Button(onClick = { /* submit */ }, enabled = formResult.isValidate, ...) {
            Text(if (formResult.isValidate) "Submit" else "Fill all fields")
        }

        if (!formResult.isValidate && formResult.message.isNotEmpty()) {
            Text(formResult.message, color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
fun ValidatedField(value: String, onValueChange: (String) -> Unit, label: String, result: ValidateResult) {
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
```

### 4.1 `ComponentActivity` + `setContent`
```kotlin
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme { FormScreen() } }
    }
}
```
- `ComponentActivity` — base Activity สำหรับ Compose (ไม่ใช้ `AppCompatActivity` แบบ xml)
- `setContent { ... }` — เข้า Compose world; แทน `setContentView(R.layout.activity_main)` แบบ xml
- `MaterialTheme { FormScreen() }` — ครอบ Material3 theme แล้วเรนเดอร์ `FormScreen`

### 4.2 `FormScreen(vm: FormViewModel = viewModel())`
```kotlin
@Composable
fun FormScreen(vm: FormViewModel = viewModel()) {
```
- `viewModel()` — composable จาก `androidx.lifecycle.viewmodel.compose.viewModel` สร้าง/เรียก `FormViewModel` ที่ scope ตาม Activity ที่ host Composable นี้ (รอดีข้าม config change เหมือน `ViewModelProvider` แบบ xml)
- `vm: FormViewModel = viewModel()` — default argument ทำให้ `FormScreen()` เรียกได้ไม่ต้องส่ง vm แต่ test ส่ง mock ได้
- `FormViewModel` import จาก `com.example.reactivevalidation.lib`

### 4.3 `collectAsState()` — StateFlow → Compose State
```kotlin
val email by vm.email.collectAsState()
val emailResult by vm.emailResult.collectAsState()
val formResult by vm.formValidate.collectAsState()
```
- `vm.email` คือ `StateFlow<String>` (จาก lib — ดู [`validation-lib/EXPLAINED.md` §5.1](../validation-lib/EXPLAINED.md))
- `.collectAsState()` — แปลง `StateFlow` → **Compose `State<T>`** ทุกครั้งที่ flow emit ค่าใหม่ → State เปลี่ยน → **Composable ที่อ่าน State นี้ recompose อัตโนมัติ**
- `val email by ...` — `by` delegate ทำให้ `email` ใช้ได้เหมือน `String` ธรรมดา (ไม่ต้อง `.value`)

**นี่คือความต่างหลักจาก xml:** ไม่ต้อง `.onEach{}.launchIn()` manual — Compose คุม subscription + recompose ให้อัตโนมัติ

### 4.4 `ValidatedField` — reusable Composable
```kotlin
@Composable
fun ValidatedField(value: String, onValueChange: (String) -> Unit, label: String, result: ValidateResult) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        isError = !result.isValidate && value.isNotEmpty(),
        supportingText = {
            if (!result.isValidate && value.isNotEmpty()) Text(result.message)
        },
        ...
    )
}
```
- รับ `value`/`onValueChange`/`label`/`result` — stateless + reusable สำหรับทุก field
- `onValueChange = vm::onEmailChange` — ผูกกลับเข้า ViewModel (method reference)
- `isError = !result.isValidate && value.isNotEmpty()` — แสดง error state ถ้า invalid และ field ไม่ว่าง (เหมือน `showField` แบบ xml แต่ declarative)
- `supportingText = { ... }` — ข้อความ error ใต้ช่อง (Material3 `OutlinedTextField`)

### 4.5 `Button(enabled = formResult.isValidate)` — คุมปุ่ม (slide 10)
```kotlin
Button(onClick = { /* submit */ }, enabled = formResult.isValidate, ...) {
    Text(if (formResult.isValidate) "Submit" else "Fill all fields")
}
```
- `enabled = formResult.isValidate` — อ่านจาก `formResult` ที่ `collectAsState` มา — เมื่อ form valid → button enable อัตโนมัติ (recomposition)
- ข้อความปุ่มเปลี่ยนตามสถานะ: valid → "Submit", invalid → "Fill all fields"

---

## 5. เปรียบเทียบกับ android-xml (declarative vs imperative)

| | android-compose (declarative) | android-xml (imperative) |
|---|---|---|
| State → UI | `collectAsState()` → Compose recompose อัตโนมัติ | `.onEach { ui.field = ... }.launchIn()` manual |
| ViewModel | `viewModel()` composable | `ViewModelProvider(this).get(...)` |
| อัปเดต error | `isError`/`supportingText` อ่านจาก State | `layout.error = result.message` ใน `onEach` |
| อัปเดตปุ่ม | `enabled = formResult.isValidate` ใน Composable | `submit.isEnabled = result.isValidate` ใน `onEach` |
| Subscription lifecycle | Compose คุมอัตโนมัติ (ตาม composition) | `lifecycleScope` คุม manual |
| Logic | **เหมือนกัน** — `validation-lib` ตัวเดียวกัน | **เหมือนกัน** |

**Trade-off:**
- **Compose (declarative)** — โค้ดสั้น อัปเดตอัตโนมัติ แต่ต้องเข้าใจ recomposition; เหมาะกับ UI ที่ state-driven
- **XML (imperative)** — คุมทุกขั้นชัดเจน แต่ต้องเขียน binding มือ; เหมาะกับ view ที่อัปเดตเฉพาะจุด หรือ codebase เดิมที่ใช้ XML

**ข้อสรุป:** ต่างแค่ binding layer; logic ทั้งหมดอยู่ใน lib → สอนได้ว่า Compose กับ XML ต่างกันแค่วิธี bind ไม่ใช่ logic

---

## 6. Slide map

| Section | Slide | แนวคิด |
|---|---|---|
| (validate return Flow อยู่ใน lib) | slide 3 | ดู `validation-lib/EXPLAINED.md` |
| `emailResult`/`passwordResult`/`confirmResult` → `ValidatedField` | slide 6 | bind ผลแต่ละ field ไป error |
| (cross-field combine อยู่ใน lib) | slide 7 | ดู `validation-lib/EXPLAINED.md` |
| (form combine อยู่ใน lib) | slide 9 | ดู `validation-lib/EXPLAINED.md` |
| `Button(enabled = formResult.isValidate)` | slide 10 | คุมปุ่มจาก form result |

---

## 7. สรุป compose app

- **`MainActivity.kt`** — `FormScreen` Composable: `viewModel()` สร้าง ViewModel, `collectAsState()` แปลง StateFlow → Compose State (recompose อัตโนมัติ), `ValidatedField` reusable, `Button(enabled = formResult.isValidate)` คุมปุ่ม
- **binding แบบ declarative** — Compose คุม subscription + recompose ไม่ต้อง `onEach/launchIn` manual แบบ xml
- **logic ทั้งหมดอยู่ใน lib** — app มีแค่ binding layer (เหมือน xml app ต่างแค่วิธี bind)
