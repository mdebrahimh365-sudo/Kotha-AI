# কথা AI (Kotha AI)

বাংলা ভয়েস-কন্ট্রোল ও ইমোশনাল কথোপকথনের Android অ্যাপ। Kotlin + Jetpack Compose।
Package: `com.example.kothaai` · minSdk 26 (Android 8.0) · compile/target SDK 34 (Android 10 থেকে আধুনিক ভার্সন সাপোর্টেড)

## কী কী করে
- বাংলা (`bn-BD`) শোনে ও বলে। কথার আবেগ (রাগ/অভিমান, দুঃখ, ভালোবাসা, খুশি, সাধারণ) বুঝে সেই অনুযায়ী উত্তর দেয় এবং TTS-এর pitch ও speechRate বদলায়।
- চালু করলে স্ক্রিনের উপরে ভাসমান আইকন (বাবল) থাকে। টেনে সরানো যায়, অবস্থান সেভ হয়। আইকনে ট্যাপ করলে শোনা থামে বা আবার চালু হয়।
- ভয়েস কমান্ড:
  - "হোমস্ক্রিনে যাও" / "হোমস্ক্রিনে চলে যাও" → হোমস্ক্রিন
  - "ব্যাক করো" → ব্যাক
  - "নিচে স্ক্রল করো" / "উপরে স্ক্রল করো"
  - "ইউটিউব ওপেন করো" বা অন্য যেকোনো অ্যাপের নাম (বাংলা ও ইংরেজি)
  - "কথা তুমি এখন চলে যাও", "তুমি যাও", "এখন যাও", "বিদায়", "বন্ধ হও", "চলে যাও" → ইমোশনাল বিদায় বলে ভয়েস সার্ভিস ও আইকন বন্ধ
  - সময়, তারিখ, "কেমন আছো", "তোমার নাম কী"
- অন্য অ্যাপে ঢুকলে বলে: "আমি … অ্যাপে এসে পড়েছি, এখন কী করবো?" (সেটআপ পাতা থেকে বন্ধ করা যায়)।
- ইতিহাস ও আবেগের হিসাব দেখা এবং মুছে ফেলা যায়।

## প্রজেক্ট চালানোর নিয়ম
1. Android Studio (Koala বা নতুন) ও JDK 17 লাগবে। Gradle 8.7 (`gradle-wrapper.properties`-এ দেওয়া আছে)।
2. `KothaAI` ফোল্ডারটি Android Studio-তে Open করো এবং Gradle Sync শেষ হতে দাও।
3. ফোন USB দিয়ে লাগিয়ে (Developer options > USB debugging) Run চাপো। অথবা Build > Build APK(s)।
4. ফাইলগুলো হাতে কপি করলে ফোল্ডার কাঠামো ঠিক এরকম রাখো:
```
KothaAI/
  build.gradle.kts, settings.gradle.kts, gradle.properties
  gradle/wrapper/gradle-wrapper.properties
  app/build.gradle.kts
  app/src/main/AndroidManifest.xml
  app/src/main/res/values/strings.xml
  app/src/main/res/xml/accessibility_service_config.xml
  app/src/main/java/com/example/kothaai/
    MainActivity.kt  VoiceService.kt  VoiceEngine.kt  Commands.kt
    AppLauncher.kt  KothaAccessibilityService.kt  Prefs.kt
```
(`Prefs.kt` বাড়তি ফাইল: ইতিহাস, আইকনের অবস্থান ও সেটিংস লোকালি রাখে।)

## প্রথমবার চালু করার সেটিংস
অ্যাপের "সেটআপ" ট্যাবে প্রতিটির জন্য বাটন আছে, চালু হলে "চালু আছে ✓" দেখায়।
1. **মাইক্রোফোন:** Allow।
2. **নোটিফিকেশন (Android 13+):** Allow।
3. **ভাসমান আইকন:** Settings > Apps > Special access > Display over other apps > কথা AI > Allow।
4. **Accessibility:** Android 13+ হলে আগে Settings > Apps > কথা AI > ⋮ > **Allow restricted settings**। তারপর Settings > Accessibility > Installed apps > কথা AI > চালু।
5. **ব্যাটারি:** Unrestricted।
6. **Autostart** (Xiaomi, Oppo, Vivo, Realme, Huawei): চালু করো এবং Recent apps-এ অ্যাপটি লক করো।
7. **বাংলা কণ্ঠ:** Settings > Text-to-speech > Google > Install voice data > Bengali (Bangladesh)।
8. **বাংলা শোনা:** Google অ্যাপ > Settings > Voice > Languages-এ বাংলা (বাংলাদেশ) যোগ করো, সম্ভব হলে অফলাইন ভাষা ডাউনলোড করো।

## প্রাইভেসি
- চ্যাট ইতিহাস, আবেগের লগ, আইকনের অবস্থান ও সেটিংস শুধু ফোনের `SharedPreferences`-এ থাকে। অ্যাপে কোনো সার্ভারে ডেটা পাঠানোর কোড নেই, `INTERNET` পারমিশনও নেই। `allowBackup` বন্ধ।
- বাংলা শোনার কাজ করে ফোনের নিজস্ব Google স্পিচ সার্ভিস। অফলাইন বাংলা ভাষা ডাউনলোড না থাকলে সেই সার্ভিস অডিও Google-এর সার্ভারে পাঠাতে পারে। এটা অ্যাপের হাতে নেই।

## জেনে রাখো
- Android প্রতিবার শোনার সময় মাইকের সবুজ ডট দেখায় এবং কিছু ফোনে শোনার শুরুতে বিপ শব্দ হয়। এটা সিস্টেমের নিয়ম।
- ব্যাংকিং ও পেমেন্ট অ্যাপ নিরাপত্তার জন্য Accessibility স্ক্রল ও জেসচার আটকাতে পারে।
- Samsung, Xiaomi, Oppo ও Vivo ফোনে ব্যাটারি ও Autostart না খুললে কিছুক্ষণ পর ফোন অ্যাপ বন্ধ করে দেবে।
- অ্যাপের নাম না চিনলে ইনস্টল করা অ্যাপের নামের সাথে মিলিয়ে খোঁজে। বাংলা নামে অ্যাপ থাকলে ইংরেজি নামেও বলে দেখো।
