# Project-specific R8 rules. Hilt, Compose and Navigation ship their own consumer rules.
# kotlinx.serialization: keep @Serializable route classes' generated serializers.
-keepattributes *Annotation*, InnerClasses
-keepclassmembers @kotlinx.serialization.Serializable class ** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
