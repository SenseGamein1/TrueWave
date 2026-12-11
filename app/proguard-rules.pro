# Kotlinx Serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.SerializationKt
-keep,includedescriptorclasses class com.truewave.callerid.**$$serializer { *; }
-keepclassmembers class com.truewave.callerid.** {
    *** Companion;
}
-keepclasseswithmembers class com.truewave.callerid.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-if @kotlinx.serialization.Serializable class **
-keepclassmembers class <1> {
    static <1>$Companion Companion;
}

# Room
-keep class * extends androidx.room.RoomDatabase
-dontwarn androidx.room.paging.**
-keepclassmembers class com.truewave.callerid.data.local.** { *; }

# Hilt & Dagger
-dontwarn dagger.hilt.**
-keep class dagger.hilt.** { *; }
-keep class javax.inject.** { *; }

# OkHttp & Kotlin Coroutines
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.openjsse.**
-dontwarn org.bouncycastle.**
-keepnames class okhttp3.internal.publicsuffix.PublicSuffixDatabase

# Glance & AppWidget
-keep class * extends androidx.glance.appwidget.GlanceAppWidgetReceiver
-keep class * extends androidx.glance.appwidget.GlanceAppWidget

# Keep Overlay & Services
-keep class com.truewave.callerid.service.** { *; }
-keep class com.truewave.callerid.receiver.** { *; }
-keep class com.truewave.callerid.overlay.** { *; }
