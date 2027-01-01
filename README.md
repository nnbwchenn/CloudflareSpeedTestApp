# CF 优选 · CloudflareSpeedTestApp

**不用开电脑，在手机上直接测出对你当前网络最快的 Cloudflare IP。**

[![Version](https://img.shields.io/badge/version-1.0.2-F6821F)](https://github.com/nnbwchenn/CloudflareSpeedTestApp/releases)
[![License: MIT](https://img.shields.io/badge/license-MIT-blue.svg)](LICENSE)
[![Platform](https://img.shields.io/badge/platform-Android%208.0%2B-3DDC84?logo=android&logoColor=white)](#下载安装)
[![Language](https://img.shields.io/badge/language-Java%2017-orange)](#自己编译)

> **English:** A native Android port of [XIU2/CloudflareSpeedTest](https://github.com/XIU2/CloudflareSpeedTest). It samples Cloudflare IP ranges, measures TCP/HTTP latency, runs real download tests on the fastest candidates, and ranks the best IPs for your current mobile or Wi-Fi network — no PC required. IP ranges are refreshed dynamically from Cloudflare's official API, with local cache and an offline fallback.

本项目是 [XIU2/CloudflareSpeedTest](https://github.com/XIU2/CloudflareSpeedTest) 的安卓端移植：扫描 Cloudflare 公开 IP 段 → 测 TCP/HTTP 延迟 → 对延迟最低的一批做实际下载测速 → 按下载速度排出最优 IP。

如果它帮你省了开电脑测速的麻烦，欢迎点一个 ⭐ Star，也欢迎提 Issue 反馈机型与网络环境下的问题。

## 功能

- **手机直测**：原生 Android App（Material 3），不用 PC、不用命令行，测出的结果对应手机当前网络。
- **两段式测速**：先并发测延迟，再对前 N 个做真实下载测速，避免只看延迟选到下载很慢的 IP。
- **动态 IP 列表**：启动时后台从 Cloudflare 官方 API 拉取最新 IPv4/IPv6 网段，本地缓存；失败时回退缓存，再回退内置列表。界面显示来源、更新时间和网段数，也可手动刷新。
- **结果优先界面**：最优 IP 卡片和排名靠前展示，参数折叠在「高级参数」中；结果行突出下载速度，前三名有明确标识。
- **一键复制**：复制最优 IP 或任意一行结果，直接填入路由器、Hosts 工具或代理软件。
- **地区识别**：通过 `cf-ray` 识别 Cloudflare 节点地区码，并映射为中文城市名，如「香港 · HKG」。
- **深色模式**：跟随系统，浅色奶油纸面与深色界面均已做对比度检查。
- **参数可调**：抽样数、并发、测速次数、下载前 N 个、延迟上限、TCP/HTTP 模式、地区过滤、自定义 IP/CIDR 等。
- **Universal APK**：纯 Java 实现、无 native `.so`，一个 APK 覆盖 arm64-v8a、armeabi-v7a、x86、x86_64。

## 截图

![浅色与深色界面预览](https://raw.githubusercontent.com/nnbwchenn/CloudflareSpeedTestApp/optimize-20270101/docs/screenshots/ui-light-dark-mockup.svg)

![应用图标预览](https://raw.githubusercontent.com/nnbwchenn/CloudflareSpeedTestApp/optimize-20270101/docs/screenshots/app-icon-preview.svg)

> 注：以上为界面与图标模拟预览图，待真机截图替换；实际效果以安装后的 App 为准。

## 与 XIU2 原版的区别

| 对比项 | XIU2/CloudflareSpeedTest（原版） | CloudflareSpeedTestApp（本项目） |
| --- | --- | --- |
| 运行平台 | Windows / macOS / Linux 命令行 | Android 8.0+ 手机 |
| 操作方式 | 命令行参数、CSV 结果 | 可视化界面、点按复制 |
| 测速网络 | 电脑所在网络 | 手机当前 Wi-Fi / 移动网络 |
| 核心算法 | Go 实现 | Java 移植原版抽样、延迟、下载与排序逻辑 |
| IP 段来源 | 内置/文件列表 | 官方 API 动态更新 + 本地缓存 + 内置回退 |
| 结果展示 | 终端表格 / CSV | 最优卡片、速度排名、地区中文名 |
| 适用场景 | 路由器、服务器、桌面精细调参 | 临时换网、手机热点、出门在外快速优选 |

原版功能更全、参数更细；本项目的定位是把最常用流程搬到手机上。需要批量、全量或脚本化测速时，仍推荐使用原版。

## 下载安装

到 [Releases](https://github.com/nnbwchenn/CloudflareSpeedTestApp/releases) 下载最新 APK，传到手机后点击安装。

- 系统要求：Android 8.0（API 26）或更高版本。
- 当前版本：`v1.0.2`（versionCode 3）。
- APK 为 Universal 包，不需要按 CPU 架构选择。
- 如果提示「未知来源」，请在系统设置中允许当前文件管理器或浏览器安装未知应用。
- **从早期测试包升级时请先卸载旧版再安装**：v1.0.2 改为正式 Gradle/AGP 构建，签名证书与此前手动测试包不同，覆盖安装可能失败。

## 使用方法

1. 打开 App，并让手机连接要测速的真实网络。建议关闭代理/VPN，否则延迟和下载结果会被代理链路扭曲。
2. 首次启动会后台刷新 IP 列表；也可以点「刷新 IP 列表」手动更新。无网络或接口失败时会自动使用缓存/内置列表。
3. 使用默认参数点「开始测速」：抽样 200 个 IP、并发 32、每个 IP 测 4 次、前 10 个做下载测速。
4. 测速完成后查看最优 IP 卡片和排名，点「复制最优 IP」或任意结果行复制。
5. 把 IP 填入路由器、Hosts 工具或代理软件中。换了 Wi-Fi、运营商或城市后，建议重新测一轮。

快速测速可把抽样调到 50–100、下载前 3–5 个；更全面可把抽样调到 1000、并发 64、下载前 20 个，但耗时和流量都会明显增加。下载测速会真实消耗流量，移动网络下请留意套餐余量。

## 参数说明

| 参数 | 范围 | 默认 | 说明 |
| --- | ---: | ---: | --- |
| 抽样 IP 数 | 50–1000 | 200 | 从 Cloudflare 网段划分的 `/24` 中随机抽取；越多代表性越强，但越慢 |
| 并发 | 8–128 | 32 | 同时测速的连接数；手机建议 32–64 |
| 测速次数 | 1–10 | 4 | 每个 IP 的延迟测试次数，取平均；首次失败会提前跳过 |
| 下载前 N 个 | 3–20 | 10 | 延迟排序后进入真实下载测速的 IP 数 |
| 延迟上限 | 50–10000 ms | 10000 | 平均延迟超过上限的 IP 不进入后续排序 |
| HTTP 延迟 | 开关 | 关 | 关为 TCPing；开为 HTTPing，可获得地区码 |
| 下载测速 | 开关 | 开 | 关闭后只按延迟排序，可节省流量 |
| 测速地址 | URL | `https://speed.cloudflare.com/__down?bytes=50000000` | 默认下载 50 MB；`bytes` 超过 50,000,000 会被服务端拒绝 |
| 地区码 | 文本 | 空 | HTTP 模式下只保留指定地区，如 `HKG,NRT,SJC` |
| 额外 IP/CIDR | 文本 | 空 | 逗号或换行分隔，如 `1.1.1.1,2.2.2.0/24` |

## 动态 IP 列表

App 使用 Cloudflare 官方公开接口：

```text
https://api.cloudflare.com/client/v4/ips
```

该接口无需鉴权，返回最新 IPv4 与 IPv6 CIDR 网段。App 会：

1. 启动时在后台自动刷新，不阻塞界面和测速；
2. 对返回的 CIDR 做合法性校验与去重；
3. 将结果和更新时间缓存到本地；
4. 接口失败时依次回退到本地缓存、内置 `ip.txt`；
5. 在界面显示当前列表来源、更新时间和 IPv4/IPv6 网段数；
6. 测速开始时固定本次使用的列表快照，避免刷新中途改变测速范围。

当前抽样与测速以 IPv4 为主；IPv6 网段会随列表更新和展示，但尚未开放大规模 IPv6 扫描。

## 算法概览

核心流程移植自 XIU2 原版：

1. **抽样**：将 CIDR 网段按 `/24` 划分并随机抽取 IP，重叠网段会去重，避免同一 IP 重复测速。
2. **延迟测速**：固定线程池并发执行 TCPing 或 HTTPing；延迟保留亚毫秒精度，减少近距离节点并列。
3. **过滤**：按丢包与延迟排序后应用延迟上限，不会误截断排在高延迟行之后的低延迟结果。
4. **下载测速**：对前 N 个 IP 真实下载测速文件，使用 EWMA 滑动平均并结合总字节/实际耗时计算速度。
5. **排序**：下载成功时按速度降序；若下载全部失败，则保留延迟排序并在界面如实提示，不会把 0 速度 IP 宣称为最优。
6. **地区映射**：解析 `cf-ray` 中的 IATA 三字码，并映射为中文城市名；未知地区直接显示原码。

## 自己编译

环境要求：JDK 17、Android SDK（compileSdk 35、build-tools 35）、Gradle Wrapper（项目已包含配置）。

```bash
git clone https://github.com/nnbwchenn/CloudflareSpeedTestApp.git
cd CloudflareSpeedTestApp
echo "sdk.dir=$ANDROID_HOME" > local.properties
./gradlew testDebugUnitTest assembleDebug
```

- 单元与启动冒烟测试：`./gradlew testDebugUnitTest`（当前 20 个测试）。
- Debug APK：`app/build/outputs/apk/debug/` 下的 Universal APK。
- Release 构建需要自行配置正式签名；仓库内调试包仅供个人安装测试。

## 常见问题

**测速结果和电脑上不一样？**
这是正常的。最优 IP 与运营商、地区、接入方式和当时网络拥塞强相关；手机测的是手机当前网络，电脑测的是电脑所在网络。

**所有 IP 下载速度都是 0？**
先确认已关闭代理/VPN、测速地址可达、`bytes` 不超过 50,000,000；也可以关闭下载测速，先验证纯延迟模式是否正常。

**为什么没有 iOS 版？**
当前实现依赖 Android/Java 网络能力，暂无 iOS 计划。

**能不能自动写入 Hosts 或代理配置？**
本 App 只负责测速和复制 IP，不修改系统或第三方软件配置。

## 商标与非官方声明

应用图标使用 Cloudflare 官方云形 logomark，来源为 [Cloudflare 品牌页](https://www.cloudflare.com/brand/logo/) 与 [官方 logo 下载](https://www.cloudflare.com/logo/)。Cloudflare 名称与 logo 是 Cloudflare, Inc. 的商标；按其[商标指南](https://www.cloudflare.com/trademark/)，除客户 Web Badges 外，使用 Cloudflare logo 需要事先取得书面许可，且不得暗示官方关联、背书或赞助。

> **非官方声明：** 本应用是第三方开源工具，与 Cloudflare, Inc. 无关联，未获其背书或赞助；「Cloudflare」仅用于说明本工具的测速对象。正式分发或上架前，建议取得 Cloudflare 书面许可，或换回原创图标。

## 致谢与协议

- 算法与核心逻辑移植自 [XIU2/CloudflareSpeedTest](https://github.com/XIU2/CloudflareSpeedTest)，感谢原作者的细致工作。
- IP 网段来自 [Cloudflare 官方 API](https://api.cloudflare.com/client/v4/ips)，默认测速文件来自 [speed.cloudflare.com](https://speed.cloudflare.com/)。
- 地区三字码采用 [IATA 机场代码](https://en.wikipedia.org/wiki/IATA_airport_code)。
- 本项目采用 [MIT License](LICENSE)。
- Bug 与建议欢迎提交 [Issue](https://github.com/nnbwchenn/CloudflareSpeedTestApp/issues)。
