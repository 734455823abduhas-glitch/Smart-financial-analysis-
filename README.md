# BM Financial Intelligence (Android)

تطبيق أندرويد أصلي بواجهة عربية **RTL** وتصميم **Material 3** (Kotlin + Jetpack Compose) يشغّل محرك الحسابات المالية الأصلي (`index.html`) كما هو **دون أي تعديل أو إعادة صياغة لمعادلاته**.

## البنية المعمارية والأمنية

```
.
├── .github/workflows/android-build.yml   # بناء CI وفحص بصمة index.html قبل البناء وداخل APK
├── .gitignore                            # يحجب *.jks و*.keystore و.env وsecrets.properties
├── app/
│   ├── build.gradle.kts
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml
│       │   ├── assets/www/
│       │   │   ├── index.html            # المحرك المالي الأصلي دون تعديل (بايت ببايت)
│       │   │   ├── index.html.sha256     # البصمة المعتمدة للتحقق في التشغيل وCI
│       │   │   └── bm_android_bridge.js  # جسر تكامل يُحقن فقط على النطاق المحلي المسموح
│       │   ├── java/com/example/
│       │   │   ├── MainActivity.kt
│       │   │   ├── io/DocumentIoHelper.kt
│       │   │   ├── security/
│       │   │   │   ├── AssetIntegrityChecker.kt
│       │   │   │   ├── SecureSnapshotStore.kt
│       │   │   │   └── WebViewOriginPolicy.kt
│       │   │   ├── ui/
│       │   │   │   ├── MainScreen.kt
│       │   │   │   ├── components/BmSheets.kt
│       │   │   │   ├── model/BmNavigation.kt
│       │   │   │   ├── theme/{Color,Theme,Type}.kt
│       │   │   │   └── viewmodel/MainUiState.kt
│       │   │   └── webview/
│       │   │       ├── BmEngineWebViewController.kt
│       │   │       └── BmJsBridge.kt
│       │   └── res/
│       │       ├── font/                 # IBM Plex Sans Arabic محلياً
│       │       ├── values/strings.xml    # النصوص العربية RTL
│       │       └── xml/{file_paths,backup_rules,data_extraction_rules}.xml
│       └── test/java/com/example/
│           └── BmSecurityAndStorageTest.kt
└── settings.gradle.kts
```

## المكتبات المحلية مقابل المعتمدة على CDN

للحفاظ على **تطابق بصمة `index.html.sha256` دون تعديل ملف المحرك الأصلي**:

| المكوّن | المصدر | ملاحظة |
| --- | --- | --- |
| محرك الحسابات المالية (`assets/www/index.html`) | **محلي بالكامل** | لا يتغير بايت واحد، ومفحوص بـ SHA-256 |
| جسر التكامل (`bm_android_bridge.js`) | **محلي بالكامل** | يُحقن فقط على `https://appassets.androidplatform.net/assets/www/` |
| خطوط الواجهة العربية (`IBM Plex Sans Arabic`) | **محلي بالكامل** | مدمجة داخل `res/font/` |
| التخزين المشفر (`SecureSnapshotStore`) | **محلي بالكامل** | Android Keystore + AES-256-GCM (حد 2,000,000 حرف) |
| الطباعة ومنتقي الملفات (`PrintManager` / `SAF`) | **محلي بالكامل** | يتحقق من `OutputStream != null` قبل إظهار النجاح |
| `Chart.js 4.4.1` | **CDN** (`cdnjs.cloudflare.com`) | للرسوم البيانية داخل WebView عند توفر الإنترنت |
| `SheetJS xlsx 0.18.5` | **CDN** (`cdnjs.cloudflare.com`) | لقراءة وتصدير ملفات Excel داخل المحرك |
| `jsPDF 2.5.1` | **CDN** (`cdnjs.cloudflare.com`) | لإنشاء ملفات PDF داخل استوديو التقارير |
| `html2canvas 1.4.1` | **CDN** (`cdnjs.cloudflare.com`) | لتحويل الجداول والرسوم إلى صور لملف PDF |
| `Google Fonts` داخل الصفحة | **CDN** (`fonts.googleapis.com` / `fonts.gstatic.com`) | اختياري لخطوط WebView عند الاتصال |

> عند العمل بدون إنترنت: تعمل الواجهة والمحرك المالي والحسابات والجداول والتخزين المشفر والطباعة محلياً. تظهر الرسوم البيانية وتصدير Excel/PDF من داخل `index.html` عند توفر اتصال بالإنترنت لجلب مكتبات CDN.

## رفع المشروع إلى GitHub من الهاتف وتشغيل البناء

1. **تصدير المشروع**: من داخل AI Studio اضغط القائمة **Export / Push to GitHub** أو نزّل المشروع كملف ZIP.
2. **إنشاء مستودع جديد**: افتح [github.com/new](https://github.com/new) من متصفح الهاتف، اختر اسماً مثل `bm-financial-intelligence`، واجعله **Private** ثم اضغط **Create repository**.
3. **رفع الملفات من الهاتف**:
   - إذا استخدمت **GitHub Push** من AI Studio مباشرةً، فاختر المستودع الجديد واضغط Push.
   - أو من متصفح الهاتف: افتح المستودع ← **Add file** ← **Upload files** (يفضّل تفعيل **Desktop site** لرفع المجلدات كاملة بما فيها `.github/workflows/android-build.yml`، أو استخدام تطبيق **Termux** أو **GitJournal / Working Copy** لعمل `git push`).
   - تأكد أن ملفات `.jks` و`.keystore` و`.env` غير مرفوعة (محجوبة تلقائياً عبر `.gitignore`).
4. **تشغيل البناء وتحميل APK**:
   - افتح تبويب **Actions** في المستودع.
   - سيعمل Workflow باسم **Android CI Build** تلقائياً بعد الرفع (أو شغّله يدوياً من **Run workflow**).
   - بعد نجاح التحقق من بصمة `index.html` والاختبارات وبناء التطبيق والتحقق من البصمة **داخل `app-debug.apk`**، انزل إلى قسم **Artifacts** في صفحة التشغيل واضغط **`app-debug`** لتحميل ملف APK وتثبيته.
