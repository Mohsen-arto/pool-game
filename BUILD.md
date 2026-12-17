# بیلیارد آفلاین — راهنمای بیلد (Build Guide)

بازی بیلیارد اندروید — **کاملاً آفلاین، بدون هیچ کتابخانه خارجی، بدون مجوز اینترنت**.

- زبان: Kotlin (فقط API فریم‌ورک اندروید)
- minSdk: 24 (اندروید ۷.۰) · targetSdk: 34
- جهت: Portrait (عمودی) · کنترل فقط لمسی · تمام متن‌ها فارسی و RTL
- موتور فیزیک سفارشی (زیرگام‌زنی ضد Tunneling) + حلقه بازی fixed-timestep روی `SurfaceView`

---

## روش ۱ — Android Studio (ساده‌ترین)

1. Android Studio (Hedgehog یا جدیدتر) را باز کنید.
2. `File → Open` و پوشه `PoolGame` را انتخاب کنید.
3. صبر کنید Gradle Sync تمام شود (بار اول چند دقیقه طول می‌کشد).
4. دکمه ▶ Run را بزنید (روی گوشی یا شبیه‌ساز) — یا منوی `Build → Build APK(s)`.

مسیر خروجی APK:
```
app/build/outputs/apk/debug/app-debug.apk
```

## روش ۲ — خط فرمان (بدون Android Studio)

پیش‌نیازها: **JDK 17+** و **Android SDK** (platform 34 + build-tools 34.0.0).

```bash
cd PoolGame
./gradlew assembleDebug          # یا: gradle assembleDebug
```

نصب روی گوشی (USB debugging فعال باشد):
```bash
adb install app/build/outputs/apk/debug/app-debug.apk
```

## ساخت نسخه Release (امضادار)

```bash
# ۱. ساخت keystore (یک بار):
keytool -genkeypair -v -keystore pool-release.keystore \
    -alias pool -keyalg RSA -keysize 2048 -validity 10000

# ۲. فایل pool-release.gradle در ریشه پروژه بسازید:
#    storeFile=file('pool-release.keystore')
#    storePassword=****
#    keyAlias=pool
#    keyPassword=****
# و در app/build.gradle داخل android { } اضافه کنید:
#    apply from: rootProject.file('pool-release.gradle')
#    signingConfigs { release { storeFile file(...); storePassword ...; keyAlias ...; keyPassword ... } }
#    buildTypes { release { signingConfig signingConfigs.release } }

# ۳. بیلد:
./gradlew assembleRelease
# خروجی: app/build/outputs/apk/release/app-release.apk
```

یا ساده‌تر: در Android Studio منوی `Build → Generate Signed App Bundle / APK`.

---

## ساختار کد (ماژولار)

```
app/src/main/java/com/offlinepool/game/
├── MenuActivity.kt          منوی اصلی (RTL فارسی): یک‌نفره / دونفره / شوت نمایشی
├── GameActivity.kt          میزبان صفحه بازی (fullscreen, portrait)
├── GameView.kt              SurfaceView + حلقه fixed-timestep (120Hz فیزیک، ~60fps رندر)
├── FaNum.kt                 تبدیل ارقام فارسی
├── HighScoreStore.kt        ذخیره رکورد (SharedPreferences)
├── physics/
│   ├── Vec2.kt              وکتور دوبعدی
│   ├── Ball.kt              توپ‌ها (رنگ، نوع، اسپین، انیمیشن افتادن)
│   └── PhysicsEngine.kt     برخورد کشسان، کوسن با دهانه پاکت و jaw، اصطکاک،
│                            زیرگام‌زنی ضد Tunneling، تشخیص پاکت، ray-cast نشانه‌گیری
├── render/
│   ├── Layout.kt            هندسه صفحه (میز، اسلایدر، دکمه‌ها) — مشترک بین رندر و ورودی
│   └── Renderer.kt          رسم کامل: میز چوبی، ماهوت سبز، ۶ پاکت، توپ‌های
│                            پروسیجرال (خط‌دار + شماره فارسی)، چوب بیلیارد، HUD
├── input/
│   └── InputController.kt   مسیریابی لمس: اسلایدر قدرت، دکمه‌های تنظیم دقیق،
│                            پد اسپین، نشانه‌گیری کشیدنی، جابه‌جایی توپ سفید
└── game/
    ├── GameMode.kt          رابط حالت‌های بازی (برای افزودن حالت‌های بعدی)
    ├── TimedMode.kt         حالت زمان‌دار: ۱۸۰ ثانیه، +۲۰/توپ، −۴۰/توپ‌سفید، ×۲/×۳
    ├── GameWorld.kt         ماشین حالت + چینش ۱۵ توپ + امتیاز/پاپ‌آپ‌ها
    └── Popup.kt             متن‌های شناور (امتیاز، ضریب، زمان)
```

## کنترل‌ها (مثل اسکرین‌شات مرجع)

- **کشیدن روی میز**: چرخش زاویه نشانه‌گیری (خط + دایره ghost-ball + خط جهت توپ هدف)
- **اسلایدر عمودی سمت چپ**: پایین بکشید و رها کنید تا ضربه بزنید — چوب به‌اندازه قدرت عقب می‌رود
- **دکمه‌های ▲▼ سمت راست**: تنظیم بسیار دقیق زاویه (نگه‌دارید = پیوسته)
- **پد اسپین سمت راست**: نقطه قرمز را بکشید → اسپین بالا/پایین/چپ/راست روی توپ سفید
- **توپ سفید داخل پاکت**: −۴۰ ثانیه + جابه‌جایی آزاد توپ سفید (ball-in-hand)

## قوانین حالت زمان‌دار

- شروع: ۱۸۰ ثانیه · هر توپ داخل‌شده: **+۲۰ ثانیه**
- امتیاز: توپ معمولی **۱۰۰**، توپ ۸ **۲۰۰**
- دو توپ در یک ضربه: **×۲** · سه توپ یا بیشتر: **×۳**
- اتمام ۱۵ توپ: چینش جدید خودکار و ادامه بازی
- زمان صفر: صفحه پایان + رکورد (ذخیره در SharedPreferences) + دکمه‌های «دوباره بازی» و «منو»
