# Thành phần khai báo trong manifest được AGP tự giữ. apksig đọc chú thích ASN.1 bằng phản chiếu nên phải giữ nguyên.
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
-keep class com.android.apksig.internal.asn1.** { *; }
-keep class com.android.apksig.internal.pkcs7.** { *; }
-keep class com.android.apksig.internal.x509.** { *; }
-keepclassmembers class * { @com.android.apksig.internal.asn1.Asn1Field *; }
-dontwarn com.android.apksig.**
-keepclassmembers enum * { public static **[] values(); public static ** valueOf(java.lang.String); }
# LiquidShape được gọi theo tên từ XML trong res/drawable nên R8 không tự thấy.
-keep class com.example.coloros17icon.ui.widget.LiquidShape { <init>(); }
