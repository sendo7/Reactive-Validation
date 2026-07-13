# Reactive Form Validation — Android Demo

โปรเจกตัวอย่าง Reactive Form Validation บน Android ด้วย **Kotlin Coroutines + Flow**
(แปลงจากต้นฉบับ iOS/Swift + RxSwift ใน `Reactive Form Validation.pptx`)

## โครงสร้าง

```
.
├── Reactive Form Validation.pptx   # สไลด์นำเสนอ (เพิ่มสไลด์ Android ต่อจาก iOS แล้ว)
├── android-compose/                # Demo #1: Jetpack Compose + Gradle Kotlin DSL
└── android-xml/                    # Demo #2: XML Views (EditText) + Gradle Groovy DSL
```

## การ Map แนวคิดจาก iOS → Android

| สไลด์ (iOS/RxSwift) | Android (Coroutines + Flow) |
|---|---|
| `Observable` | `Flow` |
| `Combine { }` / `combineLatest` | `combine(...)` |
| `.bind { }` + `disposeBag` | `.collect { }` / `.onEach { }.launchIn(scope)` + `lifecycleScope` |
| `BehaviorRelay` / `share()` | `StateFlow` / `stateIn(...)` |
| `validate() → Observable<Validate>` | `validate() → Flow<ValidateResult>` |

## Demo #1 — `android-compose/`

- **UI**: Jetpack Compose + Material3
- **Build**: Gradle Kotlin DSL (`build.gradle.kts`)
- **แนวทาง**: state-driven — ใช้ `MutableStateFlow` เก็บค่าแต่ละ field, `combine()` รวมผล validate, `stateIn` แชร์ flow กัน duplicate subscription
- **ไฟล์สำคัญ**:
  - `ValidateResult.kt` — model ผล validation
  - `Validators.kt` — กฎ validation แบบ pure function + ฟังก์ชันรวมหลาย rule
  - `FormViewModel.kt` — ViewModel ที่ expose `StateFlow<ValidateResult>` ของทั้ง form
  - `MainActivity.kt` — Compose UI ที่ `collectAsState` แล้ว bind ผลไปยังปุ่ม

## Demo #2 — `android-xml/`

- **UI**: XML Views + Material TextInputLayout (ตรงกับสไลด์ที่ใช้ TextField)
- **Build**: Gradle Groovy DSL (`build.gradle`)
- **แนวทาง**: ใช้ `callbackFlow` ล้อม `TextWatcher` ของ `EditText` ให้เป็น `Flow<String>`, แล้ว `.validate()` return `Flow<ValidateResult>`, รวมด้วย `combine()`, bind ด้วย `launchIn(lifecycleScope)`
- **ไฟล์สำคัญ**:
  - `ValidateResult.kt` — model
  - `FlowExt.kt` — `EditText.textChanges()` และ `EditText.validate()`
  - `MainActivity.kt` — bind ผล validate ไปยัง error ช่องและ enable/disable ปุ่ม

## ข้อควรระวัง (ตามสไลด์)

- **Leak / deadlock** → ผูก scope กับ lifecycle: ใช้ `lifecycleScope` (Activity) หรือ `viewModelScope` (ViewModel) ยกเลิก subscription อัตโนมัติ
- **Duplicate subscription** → ใช้ `StateFlow` หรือ `.stateIn(scope, SharingStarted.WhileSubscribed(), initial)` แทนการเรียก `validate()` ซ้ำ

## วิธีรัน

เปิดด้วย Android Studio (Hedgehog ขึ้นไป) หรือสั่งจาก CLI:

```bash
cd android-compose && ./gradlew :app:assembleDebug     # หรือ android-xml
```

> ต้องมี Gradle wrapper script (`gradlew`) — ถ้าโปรเจกยังไม่มี ให้รัน `gradle wrapper` ครั้งเดียว หรือเปิดด้วย Android Studio จะสร้างให้อัตโนมัติ

## สรุป

แนวคิด Reactive Form Validation ใช้ได้เหมือนกันทั้ง iOS และ Android — ส่วนต่างเพียงชื่อ API ของ reactive framework: RxSwift → Kotlin Flow, `Combine` → `combine`, `disposeBag` → `lifecycleScope`/`viewModelScope`.
