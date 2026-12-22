# 引擎与服务均为直接引用，无特殊反射；保留 IME 服务与设置页
-keep class com.ldx.wubimix.ime.WubiImeService { *; }
-keep class com.ldx.wubimix.SettingsActivity { *; }
-dontwarn kotlin.**