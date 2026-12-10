# Native bridge methods are resolved by name from JNI.
-keepclasseswithmembernames class * {
    native <methods>;
}
# libc2tun's JNI_OnLoad looks up this exact class and these four methods.
-keep class com.multicore.vpn.tunnel.Tun2Socks { *; }

-dontwarn org.jetbrains.annotations.**