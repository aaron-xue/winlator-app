# Add project specific ProGuard rules here.
# By default, the flags in this file are appended to flags specified
# in C:\tools\adt-bundle-windows-x86_64-20131030\sdk/tools/proguard/proguard-android.txt
# You can edit the include path and order by changing the proguardFiles
# directive in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# Add any project specific keep options here:

# If your project uses WebView with JS, uncomment the following
# and specify the fully qualified class name to the JavaScript interface
# class:
#-keepclassmembers class fqcn.of.javascript.interface.for.webview {
#   public *;
#}

-dontobfuscate

# JNI bridge for native tar/xz/zstd extraction (native_content_io.cpp).
# The native side looks these up by name via FindClass / GetMethodID, so
# R8 must not strip them even though the callback is only invoked from C++.
-keep class com.winlator.core.NativeContentIO {
    *;
}

-keep class com.winlator.core.TarCompressorUtils$OnExtractFileListener {
    *;
}

# xz/zstd tar handling is done natively (native_content_io.cpp). The
# org.apache.commons:commons-compress jar still carries optional XZ/Zstd
# compressor stream classes, but they are no longer reachable from app code.
# The zstd-jni and org.tukaani:xz dependencies have been removed, so silence
# R8's missing-class errors for these now-dead code paths.
-dontwarn com.github.luben.zstd.**
-dontwarn org.tukaani.xz.**