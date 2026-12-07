# kotlinx.serialization (DTO WorldTides du module :core)
-keepattributes *Annotation*, InnerClasses, Signature, Exceptions
-keep,includedescriptorclasses class com.tidalwatch.core.**$$serializer { *; }
-keepclassmembers class com.tidalwatch.core.** { *** Companion; }
-keepclasseswithmembers class com.tidalwatch.core.** { kotlinx.serialization.KSerializer serializer(...); }

# Retrofit : interfaces d'API et fonctions suspend
-keep interface com.tidalwatch.core.provider.worldtides.WorldTidesApi { *; }
-keep,allowobfuscation,allowshrinking class kotlin.coroutines.Continuation
-keep,allowobfuscation,allowshrinking interface retrofit2.Call
-keep,allowobfuscation,allowshrinking class retrofit2.Response
-dontwarn okhttp3.internal.platform.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
