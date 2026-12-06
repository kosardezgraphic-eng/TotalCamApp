# معماری پیاده‌شده

## ماژول‌ها و وابستگی

```text
:app
 ├── ui ───────────► :core:domain ──────► :core:surveying
 │                    ▲
 ├── data ────────────┘
 └── di ── اتصال قراردادها به پیاده‌سازی‌ها

:core:surveying ── Kotlin/JVM + کتابخانه استاندارد
```

موتور مستقل و قابل آزمون است. برای کوچک نگه‌داشتن MVP، featureها و لایه‌های UI/Data در یک ماژول Android با پکیج‌های جدا قرار دارند؛ domain نیز یک ماژول مستقل Kotlin/JVM است؛ دیاگرام چندماژولی مرحله طراحی، هدف توسعه آینده است و در نسخه فعلی به‌عنوان ساختار اجراشده معرفی نمی‌شود.

## جریان اجرا

```text
Compose → Action → SimulatorViewModel → Use case / Repository
                         │                    │
                         │                    ├─ Room
                         │                    └─ DataStore
                         ▼
                 StateFlow<UiState>
                         │
               collectAsStateWithLifecycle
                         ▼
                       Compose
```

`MeasureTarget` یک Use Case مستقل از Android است. مسئولیت آن بررسی نشانه‌روی، خط دید و تفکیک حقیقت محیط از استقرار واردشده است. موتور خطاهای قابل تکرار تولید می‌کند؛ کاهش مشاهده از روی اطلاعات کاربر انجام می‌شود، نه مختصات مخفی هدف.

محاسبات COGO، Face، ترابری و ایستگاه آزاد در موتورند. ViewModel مسئول هماهنگی کارها، لغو اندازه‌گیری، انتخاب Job و به‌روزرسانی وضعیت است. رندر Canvas صرفاً هندسه نمایش را محاسبه می‌کند.

## ساختار فایل‌ها

```text
app/src/main/java/com/totalstation/sim/
├── SimulatorApplication.kt
├── MainActivity.kt
├── data/
│   ├── Database.kt
│   ├── Repositories.kt
│   ├── SceneCodec.kt
│   └── ExportService.kt
├── di/AppModule.kt
└── ui/
    ├── SimulatorViewModel.kt
    ├── SimulatorApp.kt
    ├── FieldViews.kt
    ├── Forms.kt
    ├── ToolsScreen.kt
    └── ExportMenu.kt

core/domain/src/
├── main/kotlin/com/totalstation/sim/domain/Repository.kt
└── test/kotlin/com/totalstation/sim/domain/MeasureTargetTest.kt

core/surveying/src/
├── main/kotlin/com/totalstation/engine/
│   ├── Survey.kt
│   └── Atmosphere.kt
└── test/kotlin/com/totalstation/engine/SurveyTest.kt
```

## Entityها

### JobEntity

- شناسه عددی، نام، توضیح، تاریخ ایجاد UTC.
- snapshot نسخه‌دار JSON از محیط مجازی: ایستگاه حقیقی، HI، اهداف، HR، ثابت‌های فیزیکی منشورها، موانع و شرایط جوی.
- ویرایش نام Job، snapshot صحنه را بازنویسی نمی‌کند.

### PointEntity

- شناسه، Job FK، نام، E/N/H، کد، توضیح و زمان.
- ایندکس یکتای `(jobId,name)`.
- اعداد Double و متر؛ نمایش با سه رقم اعشار به معنی گردکردن داده ذخیره‌شده نیست.

### ObservationEntity

- قرائت خام Hz/V/SD و Face.
- HD و VD کاهش‌یافته.
- snapshot ایستگاه کاربر، HI، Orientation و HR.
- مدل دستگاه، حالت EDM، ثابت منشور، ppm، انحنا/انکسار، دقت، پارامترهای خطای ابزار و Seed.
- شناسه نقطه و نام هدف، زمان.
- ثبت مشاهده و نقطه در یک تراکنش Room انجام می‌شود.

### SetupEntity

- یک استقرار جاری به ازای هر Job.
- E/N/H، HI و Orientation.
- تغییر حقیقت محیط، استقرار جاری را پاک می‌کند؛ سوابق مشاهدات با snapshot خودشان حفظ می‌شوند.

### AttemptEntity

- Job، سناریو، امتیاز، خطای سه‌بعدی، زمان و بازخورد فارسی/انگلیسی.
- پیشرفت به‌صورت تاریخچه تمرین نگهداری می‌شود؛ حساب کاربری یا سرویس همگام‌سازی وجود ندارد.

### سیاست حذف

- حذف Job: نقاط، استقرار و تلاش‌های تمرین آن حذف می‌شوند.
- حذف نقطه: مشاهده‌های وابسته به آن نیز حذف می‌شوند.
- رابط قبل از حذف Job یا نقطه تأیید می‌گیرد.
- این نسخه آرشیو غیرقابل‌حذف سوابق حرفه‌ای یا Audit Log قانونی نیست.

## تنظیمات

DataStore ترجیحات زبان، تم، بوق، لرزش و مدل انتخابی را نگه می‌دارد. تنظیمات عددی ابزار برای هر مدل جدا و نسخه‌دار در JSON ذخیره می‌شوند. خرابی ورودی تنظیمات عددی به پیش‌فرض همان مدل برمی‌گردد؛ Room از `fallbackToDestructiveMigration` استفاده نمی‌کند.

دیتابیس نسخه اول است. پیش از انتشار نسخه‌ای با تغییر Schema باید Migration صریح و آزمون مهاجرت افزوده شود. KSP برای خروجی Schema به `app/schemas` پیکربندی شده است.

## همزمانی و چرخه عمر

- UI با StateFlow وضعیت را دریافت می‌کند.
- عملیات Room و DataStore suspend/Flow هستند.
- تاخیر EDM با coroutine است، نه مسدودکردن Thread.
- حرکت لمسی در DB نوشته نمی‌شود.
- تغییر Job/مدل/تنظیمات یا محیط، اندازه‌گیری در حال اجرا را لغو می‌کند.
- خروجی‌گیری فایل روی Dispatchers.IO انجام می‌شود؛ اشتراک روی Thread اصلی.
- ViewModel چرخش صفحه را تحمل می‌کند. دادهٔ موقت با مرگ فرایند تضمین بازیابی ندارد؛ داده ثبت‌شده پایدار است.

## حریم خصوصی و آفلاین

Manifest مجوز INTERNET، دوربین، مکان یا حافظه عمومی ندارد. صحنه مصنوعی است و مختصات GPS دریافت نمی‌کند. خروجی‌ها فقط در cache خصوصی ساخته و با URI موقت FileProvider به برنامه انتخابی کاربر ارسال می‌شوند. پشتیبان‌گیری خودکار Android غیرفعال است. سرویس تحلیل رفتار و ردیاب وجود ندارد.

## نمایش و زبان

تغییر زبان داخل برنامه با CompositionLocal مربوط به LayoutDirection هماهنگ است. اعداد محاسباتی با Locale.US نمایش داده می‌شوند تا اعشار مبهم نباشد؛ ورودی اعداد فارسی و عربی به ASCII نرمال می‌شود. زمان به UTC ذخیره و برای فارسی با تقویم Persian خود ICU دستگاه نمایش داده می‌شود.
