# validation-lib — Code Walkthrough

> อธิบายโค้ดใน `validation-lib/` แบบละเอียด สำหรับ developer ที่กำลังเรียนรู้ reactive/Flow
> อ่านคู่กับ: [`android-xml/EXPLAINED.md`](../android-xml/EXPLAINED.md), [`android-compose/EXPLAINED.md`](../android-compose/EXPLAINED.md)

## 1. Purpose — lib คืออะไร

`validation-lib` คือ **Android library module** ที่เป็น **single source of truth** สำหรับ validation logic ของทั้งสอง demo app:

- `ValidateResult` — ผลลัพธ์ของการ validate
- `Validator` (typealias) + `Validators` (object) — กฎ validation แบบ pure function
- `List<Validator>.run` — รวมหลาย validator ตามลำดับ
- `FormViewModel` — form state ที่ expose `StateFlow<ValidateResult>`

lib **UI-agnostic** — ไม่ผูกกับ Compose หรือ XML Views แต่อย่าง  consume ได้ทั้งสองแบบ:
- `android-compose` ใช้ `collectAsState()` ใน Composable
- `android-xml` ใช้ `.onEach{}.launchIn(lifecycleScope)` ใน Activity

ทั้งสอง app wire เข้า lib ผ่าน **Gradle composite build** (`includeBuild("../validation-lib")`) — ไม่ต้อง publish ไป maven ดูได้ที่ `settings.gradle(.kts)` ของแต่ละ app

## 2. โครงสร้างไฟล์

```
validation-lib/
└── src/
    ├── main/java/com/example/reactivevalidation/lib/
    │   ├── ValidateResult.kt     # ผลลัพธ์ validation
    │   ├── Validators.kt         # pure validators + List<Validator>.run
    │   └── FormViewModel.kt      # form state + StateFlow
    └── test/java/com/example/reactivevalidation/lib/
        ├── ValidateResultTest.kt
        ├── ValidatorsTest.kt
        ├── ValidatorsRunTest.kt
        └── FormViewModelTest.kt
```

package `com.example.reactivevalidation.lib` — distinct namespace กัน duplicate-class ตอน app ยังมี pure layer อยู่ (ก่อน migration)

---

## 3. `ValidateResult.kt` — ผลลัพธ์ของ validation

```kotlin
data class ValidateResult(
    val isValidate: Boolean,
    val message: String = ""
) {
    companion object {
        fun valid() = ValidateResult(true)
        fun invalid(message: String) = ValidateResult(false, message)
    }
}
```

**อ่านยังไง:**
- `isValidate: Boolean` — ผ่านหรือไม่ผ่าน
- `message: String` — ข้อความ error (ว่างถ้า valid)
- `valid()` / `invalid(msg)` — factory ใน companion object สำหรับสร้างค่าสองแบบ

เทียบ `ValidateResult` ในสไลด์ — คือค่าเดียวกันที่ใช้ทั้ง pure layer และ UI layer

ทำไมใช้ `data class`? → Kotlin สร้าง `equals`/`hashCode`/`copy` ให้อัตโนมัติ → test เทียบค่าได้ง่าย (`assertThat(result).isEqualTo(ValidateResult.invalid("required"))`)

---

## 4. `Validators.kt` — pure validation layer

```kotlin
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

fun List<Validator>.run(value: String): ValidateResult =
    firstNotNullOfOrNull { it(value).takeUnless { r -> r.isValidate } }
        ?: ValidateResult.valid()
```

### `typealias Validator = (String) -> ValidateResult`
Validator คือ **function ที่รับ String คืน ValidateResult** — ไม่ใช่ interface/class แค่ alias ทำให้ส่งฟังก์ชันไปไหนก็ได้เหมือนส่งค่า

### `object Validators`
- `notBlank` — ว่าง → "required"
- `minLength(n)` — สั้นกว่า n → "min n chars" (เป็น fun รับ n เพื่อสร้าง validator)
- `email` — มี @ และ . → valid (เช็คง่ายๆ สำหรับ demo; จริงๆ ใช้ regex)

ทั้งหมดเป็น **pure function** — รับเข้า คืนออก ไม่มี side effect ไม่ผูก UI → **test ได้ตรง ไม่ต้อง mock Android**

### `fun List<Validator>.run(value)`
รวมหลาย validator ตามลำดับ เทียบการเขียน `if` ซ้อนกันแบบเดิม:

```kotlin
listOf(Validators.notBlank, Validators.email).run("abc")
// → notBlank("abc") = valid → ข้ามไป email("abc") = invalid("invalid email") → คืน invalid("invalid email")
```

**ทำงานยังไง:**
1. `firstNotNullOfOrNull { ... }` — วนตามลำดับ validator ตัวแรกที่คืน non-null จะใช้ค่านั้น
2. `it(value)` — เรียก validator กับ value
3. `.takeUnless { r -> r.isValidate }` — ถ้า result **valid** → คืน null (ข้ามไปตัวถัดไป); ถ้า **invalid** → คืน result (หยุดที่นี่)
4. `?: ValidateResult.valid()` — ถ้าทุก validator ผ่าน (ทุกตัวคืน null) → คืน valid

= **short-circuit** ตามลำดับ: ตัวแรกที่ fail ชนะ ตัวถัดไปไม่รัน

---

## 5. `FormViewModel.kt` — form state แบบ reactive (ใจกลางของ lib)

```kotlin
class FormViewModel : ViewModel() {
    private val _email = MutableStateFlow("")
    val email: StateFlow<String> = _email.asStateFlow()
    // ... password, confirm เหมือนกัน

    fun onEmailChange(v: String) { _email.value = v }
    // ...

    private fun emailValidate(): Flow<ValidateResult> =
        _email.map { listOf(Validators.notBlank, Validators.email).run(it) }

    private fun confirmValidate(): Flow<ValidateResult> =
        combine(_password, _confirm) { p, c ->
            when {
                c.isBlank() -> ValidateResult.invalid("required")
                c != p -> ValidateResult.invalid("not match")
                else -> ValidateResult.valid()
            }
        }

    val formValidate: StateFlow<ValidateResult> = combine(
        emailValidate(), passwordValidate(), confirmValidate()
    ) { r1, r2, r3 ->
        val bad = listOf(r1, r2, r3).firstOrNull { !it.isValidate }
        ValidateResult(bad == null, bad?.message.orEmpty())
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ValidateResult(false, "init")
    )

    val emailResult: StateFlow<ValidateResult> =
        emailValidate().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ValidateResult(true))
    // ... passwordResult, confirmResult เหมือนกัน
}
```

### 5.1 `MutableStateFlow` + `asStateFlow()` — state ของแต่ละ field

```kotlin
private val _email = MutableStateFlow("")
val email: StateFlow<String> = _email.asStateFlow()
```

- `MutableStateFlow("")` — holder ของค่า String ที่เปลี่ยนได้ ค่าเริ่มต้น `""` ทุกครั้งที่ `.value` เปลี่ยน → emit ค่าใหม่ให้ subscriber
- `_email` private (underscore convention) — แก้ค่าได้แค่ใน ViewModel
- `email = _email.asStateFlow()` — expose เป็น **read-only** `StateFlow<String>` ให้ภายนอก (app) อ่านได้ แต่แก้ไม่ได้

เทียบ **BehaviorRelay** ใน RxSwift/iOS — holder ที่ emit ค่าล่าสุดให้ subscriber ใหม่

### 5.2 `onXChange()` — ช่องทางเข้า state

```kotlin
fun onEmailChange(v: String) { _email.value = v }
```

UI เรียกฟังก์ชันนี้เวลา user พิมพ์ → อัปเดต `_email.value` → StateFlow emit → validate รันใหม่ → result flow อัปเดต → UI ที่ subscribe ได้ค่าใหม่

### 5.3 `emailValidate()` / `passwordValidate()` — validate return Flow (slide 3)

```kotlin
private fun emailValidate(): Flow<ValidateResult> =
    _email.map { listOf(Validators.notBlank, Validators.email).run(it) }
```

- `_email` คือ `Flow<String>` (StateFlow เป็น Flow ชนิดหนึ่ง)
- `.map { ... }` — แปลงทุกค่าที่ emit ออกมาเป็น `ValidateResult` โดยรัน validators
- คืน **`Flow<ValidateResult>`** ไม่ใช่ค่าคงที่ — ทุกครั้งที่ email เปลี่ยน จะ emit result ใหม่

**แนวคิดใหม่จาก slide 3:** validate ไม่ใช่ฟังก์ชันที่รันครั้งเดียว แต่ return **Flow** = stream ของ result ตามเวลา

### 5.4 `confirmValidate()` — cross-field validation ด้วย `combine` (slide 7)

```kotlin
private fun confirmValidate(): Flow<ValidateResult> =
    combine(_password, _confirm) { p, c ->
        when {
            c.isBlank() -> ValidateResult.invalid("required")
            c != p -> ValidateResult.invalid("not match")
            else -> ValidateResult.valid()
        }
    }
```

confirm ต้องการรู้ **ทั้ง password และ confirm** (จะเช็ค "not match" ได้ต้องรู้ password)
- `combine(_password, _confirm) { p, c -> ... }` — รอให้ทั้งสอง flow มีค่า แล้วรัน block ทุกครั้งที่ค่าใดค่าหนึ่งเปลี่ยน
- `p` = password ปัจจุบัน, `c` = confirm ปัจจุบัน
- เช็คตามลำดับ: ว่าง → "required", ไม่ตรง → "not match", ผ่าน → valid

เทียบ **Combine** operator ในสไลด์ — รวม stream หลายตัวเป็น stream เดียว

### 5.5 `formValidate` — รวมทั้ง form ด้วย `combine` + `stateIn` (slide 9)

```kotlin
val formValidate: StateFlow<ValidateResult> = combine(
    emailValidate(), passwordValidate(), confirmValidate()
) { r1, r2, r3 ->
    val bad = listOf(r1, r2, r3).firstOrNull { !it.isValidate }
    ValidateResult(bad == null, bad?.message.orEmpty())
}.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5_000),
    initialValue = ValidateResult(false, "init")
)
```

- `combine(emailValidate, passwordValidate, confirmValidate)` — รวม result ของทุก field เป็น `Flow<ValidateResult>` ตัวเดียว (slide 9)
- block ข้างใน: หา field แรกที่ invalid → คืน result ของมัน; ถ้าทุก field valid → คืน valid
- `.stateIn(...)` — แปลง `Flow` → `StateFlow` (มีค่าล่าสุดเสมอ อ่าน `.value` ได้)

**ทำไมต้อง `stateIn`?**
`Flow` ธรรมดาไม่มี "ค่าปัจจุบัน" — ต้อง collect ถึงจะได้ค่า `StateFlow` มี `.value` ให้อ่านได้ทันที + emit ค่าล่าสุดให้ subscriber ใหม่ → เหมาะกับ UI state

**`SharingStarted.WhileSubscribed(5_000)` คืออะไร?**
- กำหนดว่า upstream จะเริ่มทำงานเมื่อไหร่
- `WhileSubscribed(5_000)` = เริ่มเมื่อมี subscriber, หยุดเมื่อไม่มี subscriber ครบ 5 วินาที (grace period กัน start/stop ถี่เวลา config change)
- ต่างจาก `Eagerly` (รันตลอด) หรือ `Lazily` (รันตั้งแต่ subscriber แรกแล้วไม่หยุด) — `WhileSubscribed` ประหยัดที่สุดสำหรับ UI state

**`initialValue = ValidateResult(false, "init")`** — ค่าก่อนที่ upstream จะ emit ค่าแรก (ตอนที่ยังไม่มี subscriber หรือ upstream ยังไม่ทัน emit) UI จะเห็นค่านี้ก่อน → ใช้เป็น "ยังไม่ได้ตรวจ" (isValidate=false, message="init")

**`scope = viewModelScope`** — coroutine scope ที่ผูกกับ ViewModel ตัวนี้; cancel อัตโนมัติเมื่อ ViewModel `onCleared()` (เช่น Activity ที่เป็นเจ้าของ ViewModel ถูก destroy ถาวร) → **กัน leak**

### 5.6 `emailResult` / `passwordResult` / `confirmResult` — per-field result (slide 6)

```kotlin
val emailResult: StateFlow<ValidateResult> =
    emailValidate().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ValidateResult(true))
```

แต่ละ field มี `StateFlow<ValidateResult>` ของตัวเองสำหรับ **show error ใต้ช่องนั้นๆ** (slide 6)
- `initialValue = ValidateResult(true)` — ต่างจาก `formValidate`! per-field เริ่มเป็น valid (ไม่ show error ตอน field ว่างเปล่า)
- `formValidate` เริ่มเป็น invalid "init" (ปุ่ม submit disabled ตั้งแต่แรก)

### 5.7 `viewModelScope` — ทำไมใช้ scope นี้

`viewModelScope` คือ `CoroutineScope` ที่ framework สร้างให้ ViewModel ใช้ `Dispatchers.Main.immediate` และ cancel อัตโนมัติเมื่อ `onCleared()` → ทุก coroutine/Flow ที่ scope นี้คุมจะถูก cancel ไปด้วย → **ไม่ leak** หลัง Activity destroy

---

## 6. Test pattern — `FormViewModelTest`

```kotlin
private val testDispatcher = StandardTestDispatcher()

@Before fun setUp() { Dispatchers.setMain(testDispatcher) }
@After  fun tearDown() { Dispatchers.resetMain() }

@Test
fun `email ว่าง ทำให้ emailResult invalid required`() = runTest(testDispatcher) {
    val vm = FormViewModel()
    val job = launch { vm.emailResult.collect {} }   // subscribe จริง

    vm.onEmailChange("")
    advanceUntilIdle()

    assertThat(vm.emailResult.value).isEqualTo(ValidateResult.invalid("required"))
    job.cancel()
}
```

### ทำไมต้อง `Dispatchers.setMain(testDispatcher)`?
`viewModelScope` รันบน `Dispatchers.Main` ใน production แต่ใน test ไม่มี Main dispatcher จริง → ใช้ `StandardTestDispatcher` แทน (เราคุมเวลาเอง) ถ้าไม่ set → test พังด้วย "Main dispatcher missing"

### ทำไมต้อง `launch { vm.emailResult.collect {} }`?
`emailResult` ใช้ `stateIn(WhileSubscribed)` → **upstream จะเริ่มทำงานก็ต่อเมื่อมี subscriber** ถ้าไม่ collect → ไม่มีค่าใหม่ → `.value` ยังเป็น initialValue ฉะนั้น `launch { collect {} }` คือการถือ subscription ไว้ (job คุม lifecycle ของ collector)

### ทำไมต้อง `advanceUntilIdle()`?
`StandardTestDispatcher` ไม่รัน coroutine ทันที — ต้องสั่ง `advanceUntilIdle()` ให้ทุก pending coroutine รันจนหมด แล้วค่อตรวจ `.value`

### ทำไม `job.cancel()`?
เก็บไม่ให้ collector รันต่อหลัง test → กัน leak ระหว่าง test

---

## 7. Slide map

| Section | Slide | แนวคิด |
|---|---|---|
| `emailValidate()` return `Flow` | slide 3 | validate return Flow (ไม่ใช่ค่าคงที่) |
| `emailResult`/`passwordResult`/`confirmResult` | slide 6 | bind ผลแต่ละ field ไป error ใต้ช่อง |
| `confirmValidate()` ใช้ `combine(password, confirm)` | slide 7 | cross-field validation ด้วย combine |
| `formValidate` = `combine(...)` | slide 9 | รวมทั้ง form ด้วย combine |
| `formValidate` คุมปุ่ม submit | slide 10 | (binding ใน app — ดู app walkthrough) |

---

## 8. สรุป lib

- **Pure layer** (`ValidateResult`, `Validators`, `run`) — ไม่ผูก UI, test ง่าย
- **`FormViewModel`** — state ใน `MutableStateFlow`, validate return `Flow`, รวมด้วย `combine`, expose เป็น `StateFlow` ผ่าน `stateIn(WhileSubscribed)` + `viewModelScope`
- **UI-agnostic** — Compose กับ XML ต่างแค่ binding layer (ดู walkthrough ของแต่ละ app)
