# Details → All Metadata lists EXIF tags by reading ExifInterface's TAG_ constants by reflection
# (AllMetadata.ExifTags). Minified, R8 removed them and every photo said "Nothing readable".
-keepclassmembers class androidx.exifinterface.media.ExifInterface {
    public static final java.lang.String TAG_*;
}

# Local data/plumbing models are read and written through org.json (and, if ever added, Gson-style
# field access), so keep their names, fields and constructors stable under R8.
-keep class com.capiqlo.gallery.data.** { *; }
-keep class com.capiqlo.gallery.ai.** { *; }
-keepclassmembers class * implements android.os.Parcelable {
    public static final android.os.Parcelable$Creator *;
}
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Vault key derivation calls these Bouncy Castle classes directly.
-keep class org.bouncycastle.crypto.generators.Argon2BytesGenerator { *; }
-keep class org.bouncycastle.crypto.params.Argon2Parameters { *; }
-dontwarn org.bouncycastle.**
-dontwarn com.google.gson.**

# Generic signatures and annotations are needed by Kotlin/Compose/library reflection paths.
-keepattributes Signature,InnerClasses,EnclosingMethod,RuntimeVisibleAnnotations,RuntimeVisibleParameterAnnotations
