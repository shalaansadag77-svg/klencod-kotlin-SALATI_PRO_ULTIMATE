-keepattributes *Annotation*, InnerClasses, Signature
-keep class com.salatipro.domain.model.** { *; }
-keep class com.salatipro.data.local.db.** { *; }
-keepclassmembers class * {
    @kotlinx.serialization.Serializable <fields>;
}
