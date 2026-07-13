# Reactive Form Validation — Android Demo

โปรเจกตัวอย่าง Reactive Form Validation บน Android ด้วย **Kotlin Coroutines + Flow**
(แปลงจากต้นฉบับ iOS/Swift + RxSwift)

## โครงสร้าง

```
.
├── validation-lib/    # Library แกนกลาง (pure Kotlin + Coroutines/Flow) แชร์ให้ทั้งสอง demo
├── android-compose/   # Demo #1: Jetpack Compose + Gradle Kotlin DSL
└── android-xml/       # Demo #2: XML Views (EditText) + Gradle Groovy DSL
```

`android-compose` และ `android-xml` ผูก `validation-lib` ผ่าน **Gradle composite build** (`includeBuild("../validation-lib")`) แล้ว `implementation("com.example.reactivevalidation:validation-lib")` — แก้ที่เดียวใช้ได้ทั้งสอง demo

## การ Map แนวคิดจาก iOS → Android

| สไลด์ (iOS/RxSwift) | Android (Coroutines + Flow) |
|---|---|
| `Observable` | `Flow` |
| `Combine { }` / `combineLatest` | `combine(...)` |
| `.bind { }` + `disposeBag` | `.collect { }` / `.onEach { }.launchIn(scope)` + `lifecycleScope` |
| `BehaviorRelay` / `share()` | `StateFlow` / `stateIn(...)` |
| `validate() → Observable<Validate>` | `validate() → Flow<ValidateResult>` |

## Library แกน — `validation-lib/`

Android library (Kotlin DSL, `com.android.library`) เป็น pure logic ไม่พึ่ง UI — expose ผ่าน `api` ให้ consumer ได้ `ViewModel`/`viewModelScope`/`StateFlow` ไปใช้ต่อ

- `ValidateResult.kt` — model ผล validation (`Valid` / `Invalid(reason)`)
- `Validators.kt` — กฎ validation แบบ pure function + ฟังก์ชันรวมหลาย rule
- `FormViewModel.kt` — ViewModel ที่ expose `StateFlow<ValidateResult>` ของทั้ง form
- `src/test/` — unit test ครอบ `ValidateResult`, `Validators`, `Validators.run`, `FormViewModel` (JUnit + Truth + coroutines-test)

## Demo #1 — `android-compose/`

- **UI**: Jetpack Compose + Material3
- **Build**: Gradle Kotlin DSL (`build.gradle.kts`), `compileSdk 34` / `minSdk 24`, JVM 17
- **แนวทาง**: state-driven — ใช้ `FormViewModel` จาก lib, `collectAsState` ใน Compose แล้ว bind ผลไปยังปุ่ม
- **ไฟล์สำคัญ**:
  - `MainActivity.kt` — Compose UI ที่เรียก `viewModel<FormViewModel>()` แล้ว `collectAsState()`

## Demo #2 — `android-xml/`

- **UI**: XML Views + Material TextInputLayout (ตรงกับสไลด์ที่ใช้ TextField)
- **Build**: Gradle Groovy DSL (`build.gradle`), `compileSdk 34` / `minSdk 24`, JVM 17
- **แนวทาง**: ใช้ `callbackFlow` ล้อม `TextWatcher` ของ `EditText` ให้เป็น `Flow<String>`, รวมด้วย `combine()`, bind ด้วย `launchIn(lifecycleScope)`
- **ไฟล์สำคัญ**:
  - `FlowExt.kt` — `EditText.textChanges()` และ `EditText.validate()`
  - `MainActivity.kt` — bind ผล validate ไปยัง error ช่องและ enable/disable ปุ่ม

## ข้อควรระวัง (ตามสไลด์)

- **Leak / deadlock** → ผูก scope กับ lifecycle: ใช้ `lifecycleScope` (Activity) หรือ `viewModelScope` (ViewModel) ยกเลิก subscription อัตโนมัติ
- **Duplicate subscription** → ใช้ `StateFlow` หรือ `.stateIn(scope, SharingStarted.WhileSubscribed(), initial)` แทนการเรียก `validate()` ซ้ำ

## วิธีรัน

เปิดด้วย Android Studio หรือสั่งจาก CLI (ต้องมี `validation-lib` อยู่ที่ `../validation-lib` ตาม composite build):

```bash
cd android-compose && ./gradlew :app:assembleDebug     # หรือ cd android-xml && ./gradlew :app:assembleDebug
```

รัน unit test ของ library:

```bash
cd validation-lib && ./gradlew test
```

## สรุป

แนวคิด Reactive Form Validation ใช้ได้เหมือนกันทั้ง iOS และ Android — ส่วนต่างเพียงชื่อ API ของ reactive framework: RxSwift → Kotlin Flow, `Combine` → `combine`, `disposeBag` → `lifecycleScope`/`viewModelScope`.
