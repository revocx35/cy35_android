# Add project specific ProGuard rules here when R8 is enabled (see app/build.gradle.kts).
# kotlinx.serialization keeps its serializers through the generated companion objects; if R8 is turned on,
# add -keepattributes rules for the @Serializable models in core (Models.kt).
# OkHttp's platform TLS providers are reached by reflection.
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

