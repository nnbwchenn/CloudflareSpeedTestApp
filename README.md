# CF 优选

[XIU2/CloudflareSpeedTest](https://github.com/XIU2/CloudflareSpeedTest) 的安卓端移植。

## 安装

到 [Releases](https://github.com/nnbwchenn/CloudflareSpeedTestApp/releases) 下载 `CFST-Mobile-v1.0.0-universal.apk` 安装。

> 本应用是纯 Java/Kotlin 实现，**没有任何 native (`.so`) 库**，所有 Android CPU 架构（armeabi-v7a / arm64-v8a / x86 / x86_64）跑同一份字节码，所以 1 个 universal APK 就覆盖所有架构——不需要也不可能"按架构出不同包"。

## 功能

- 从官方 `ip.txt` 每个 /24 抽 1 个 IP（可调 50–1000，默认 200）
- TCPing / HTTPing 延迟测速，首次连接失败即跳过
- 对延迟最低的前 N 个做 EWMA 下载测速
- 按速度排出最优 IP，点击复制，地区码转中文地名（香港·HKG 等）

测速必须在手机本机网络跑（延迟/下载都走当前出口）。

## 源码构建

```
cd CloudflareSpeedTestApp
ANDROID_HOME=/opt/android-sdk /opt/gradle/gradle-8.11.1/bin/gradle test assembleDebug
```

产物在 `app/build/outputs/apk/debug/app-universal-debug.apk`。

## 致谢

算法与逻辑移植自 [XIU2/CloudflareSpeedTest](https://github.com/XIU2/CloudflareSpeedTest)（MIT）。
