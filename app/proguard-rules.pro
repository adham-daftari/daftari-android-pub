# ٢٣ ديسمبر ٢٠٢٦ — **قواعد الحفظ لمحرك الصوت.**
#
# `sherpa-onnx` بيشتغل بـJNI: كلاس `com.k2fsa.sherpa.onnx.*` بينده كود C++ بالاسم،
# والـJNI بيدوّر على الأسماء دي وقت التشغيل. R8 بيشيل أي كلاس "مش مستخدم" من نظر الـKotlin
# وبيغيّر أسماء الباقي — فالمحرك يتحوّل ويشتغل في debug ويقع أو يرجّع فراغ في release،
# بنفس صمت onnxruntime 1.28.
#
# الحالة دلوقتي: `minifyEnabled false` في الـrelease (app/build.gradle:65)، يعني R8 مش شغال.
# القواعد دي **وقاية** مش إصلاح عطل حاصل: أول ما minify يتفتح، لازم يكونوا موجودين.
-keep class com.k2fsa.sherpa.onnx.** { *; }
-keepclasseswithmembernames class * {
    native <methods>;
}

# ٢٨ ديسمبر ٢٠٢٦ — **onnxruntime كمان، مش sherpa بس.** `minifyEnabled true` اتفتح،
# والمكتبة بتوصل لصفحات Java بالاسم من الـnative (JNI). نفس عيب sherpa بالظبط.
-keep class ai.onnxruntime.** { *; }
-dontwarn ai.onnxruntime.**

# ٢٨ ديسمبر ٢٠٢٦ — **Room + ZXing** قبل ما الـminify يتشغّل على نسخة التسليم.
# Room بيولّد `_Impl` بالاسم وبيوصل لـ`@Entity` بالانعكاس؛ ZXing بيستخدم كلاسات
# جوّا مكتبته. الحفظ هنا وقاية مكتوبة قبل الرن، زي sherpa.
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }
-keep class * implements androidx.room.RoomDatabase$Callback { *; }
-dontwarn androidx.room.**
-keep class com.google.zxing.** { *; }
