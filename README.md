# CF 优选

[XIU2/CloudflareSpeedTest](https://github.com/XIU2/CloudflareSpeedTest) 的手机端移植。

装好 APK 后点「开始测速」：从官方 `ip.txt` 每个 /24 抽一个 IP → TCP/HTTP 延迟 → 对延迟最低的若干个做下载测速 → 按速度排出最优。

```
CloudflareSpeedTestApp/app/build/outputs/apk/debug/app-debug.apk
```

测速必须在手机本机网络跑（延迟/下载都走当前出口）。桌面 Gradle：

```
cd CloudflareSpeedTestApp
ANDROID_HOME=/opt/android-sdk /opt/gradle/gradle-8.11.1/bin/gradle test assembleDebug
```
