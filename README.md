# CF 优选

[XIU2/CloudflareSpeedTest](https://github.com/XIU2/CloudflareSpeedTest) 的安卓端移植 —— 摆脱 PC，在手机上直接找出对你当前网络最优的 Cloudflare IP。

> 它做什么：扫描 Cloudflare 公开的 IP 段 → 测 TCP/HTTP 延迟 → 对延迟最低的一批再做实际下载测速 → 按速度排出最优 IP 给你。
> 原版是命令行 Go 工具，这一份把它做成原生 Android App（Material 3 风格、可视化、点一下复制）。

## 目录

- [界面](#界面)
- [下载安装](#下载安装)
- [使用说明](#使用说明)
- [参数详解](#参数详解)
- [它是怎么算的（算法）](#它是怎么算的算法)
- [项目结构](#项目结构)
- [自己编译](#自己编译)
- [常见问题](#常见问题)
- [致谢 & 协议](#致谢--协议)

## 界面

启动后一屏到底，主要四块：

1. **顶部「最优 IP」卡片** — 测完后显示排名第一的 IP、延迟、丢包率、下载速度、所在地区（带中文地名，如「香港·HKG」）。点「复制最优 IP」一键复制。
2. **状态条 + 进度** — 当前阶段（TCPing / 下载测速）、抽样 IP 数、可用 IP 数、模式（TCP / HTTP）。进度条同步走。
3. **参数面板** — 抽样数量、并发、测速次数、下载前 N 个、延迟上限、HTTP/TCP 切换、下载测速开关、测速地址、地区码、额外 IP/CIDR。
4. **结果列表** — 最多展示 30 行按速度排序的 IP；点任意一行即可复制。

## 下载安装

到 [Releases](https://github.com/nnbwchenn/CloudflareSpeedTestApp/releases) 下载 **`CFST-Mobile-v1.0.0-universal.apk`**，传到手机点击安装即可。

> 本应用是 **纯 Java/Kotlin 实现，没有任何 native 库（`.so`）**，所有 Android CPU 架构（armeabi-v7a / arm64-v8a / x86 / x86_64）跑同一份字节码，所以 1 个 universal APK 就覆盖所有架构。
>
> 如果手机提示「未知来源」，到 设置 → 安全 → 安装未知应用 给文件管理器（或你下 APK 用的浏览器/IM）授权即可。

## 使用说明

1. 打开 App，保持手机使用当前真实网络（**关掉代理/VPN**，否则测出来的延迟和下载都偏低，结果不真实）。
2. 默认参数开测：抽 200 个 IP，并发 32，TCP 测 4 次，前 10 个做下载测速（10 秒）。一两分钟出结果。
3. 想跑得更快更省：抽样拉到 50–100、并发 32、下载前 3–5 个、下载时间 5 秒。
4. 想更全：抽样拉到 1000、并发 64、下载前 20、下载时间 15 秒（耗时 5–10 分钟）。
5. 测速中可点「停止」中止。
6. 复制 IP 之后，去路由器 / Hosts 工具 / 代理软件（Passwall、OpenClash、Surge、Shadowrocket、Clash 规则集等）里填入即可。

> 默认测速地址 `https://speed.cloudflare.com/__down?bytes=50000000`（50MB，Cloudflare 官方节点）。
> 如果你想测自建 CDN 的 IP，把地址改掉、端口在参数里改即可（默认 443）。

## 参数详解

| 参数 | 范围 | 默认 | 含义 |
| --- | --- | --- | --- |
| 抽样 IP 数 | 50–1000 | 200 | 从 Cloudflare 全部 `/24` 段（默认 5955 个）中随机抽多少个测。抽多=代表性强但慢 |
| 并发 | 8–128 | 32 | 同时测多少个 IP 的连接。手机建议 32–64；路由器才需要高 |
| 测速次数 | 1–10 | 4 | 每个 IP 连几次取平均，掉线不计。首次失败就跳过，省时 |
| 下载前 N 个 | 3–20 | 10 | 延迟测速并排序后，对最低的前 N 个做实际下载测速 |
| 延迟上限 | 50–10000 ms | 10000 | 平均延迟超过这个 ms 就丢掉；拉低可加速但可能漏掉边缘但可用 IP |
| HTTP 延迟 | 开关 | 关 | 默认 TCPing 1s 超时；HTTPing 2s 超时，可顺带拿到地区码 |
| 下载测速 | 开关 | 开 | 关掉就只按延迟排序，节省下载流量 |
| 测速地址 | URL | speed.cloudflare.com/__down?bytes=50000000 | 默认 50MB 文件，**注意：bytes>50M 会被 Cloudflare 拒绝 403** |
| 地区码 | 文本 | 空 | HTTPing 模式下只保留指定地区，如 `HKG,NRT,SJC` |
| 额外 IP/CIDR | 文本 | 空 | 逗号或换行分隔；追加测速自定义段，如 `1.1.1.1,2.2.2.0/24` |

## 它是怎么算的（算法）

完全照搬 XIU2/CloudflareSpeedTest 的 Go 实现（`task/ip.go` + `task/tcping.go` + `task/httping.go` + `task/download.go`），用 Java 1:1 改写：

1. **抽样（`IpSampler`）** — 读 `ip.txt`（25 行官方 Cloudflare 段，如 `104.16.0.0/12`），每个 CIDR 按 `/24` 划分，对每段随机挑 1 个 IP（`-allip` 模式才全部枚举；默认抽样）。 IPv6 跳过。
2. **延迟测速（`CfstEngine.tcping / httping`）** — 固定线程池并发跑：
   - TCP 模式：每次用 `Socket.connect(IP, 443)`，1 秒超时。
   - HTTP 模式：发 `HEAD` 请求到测速地址（`speed.cloudflare.com`），2 秒超时；只读响应头，拿到 cf-ray 里的 IATA 机场码作 colo。
   - 4 次取平均延迟；**首次失败直接跳过剩余 3 次**（实测可砍掉 30–50% 死 IP 耗时）。
3. **过滤（`filterDelay` + `filterLoss`）** — 按延迟升序排好，丢延迟超上限的（因为已排好序，break 提前终止），丢丢包率超阈值的（同上）。
4. **下载测速（`download`）** — 对过滤后的前 N 个，逐个 `GET` 测速地址：
   - `getResponseCode() == 200` 才继续，否则视为失败（speed.cloudflare.com 会在 `bytes>50000000` 时返 403，已踩过）。
   - 读响应头拿 colo（Cloudflare / CloudFront / Fastly / Gcore / BunnyCDN / CDN77 都能识别）。
   - 按 100 个时间片采 EWMA 滑动平均（VividCortex 的 `SimpleEWMA`，衰减 2/31）；同时累计总字节。
   - 跑满 `downloadSeconds` 秒结束，或文件提前读完提前结束。
   - **提前下完**（50MB 在快网下几秒就完了）→ 用 `总字节 / 实际耗时` 当平均速度，避免 EWMA 按 10s 归一化后失真。
5. **排序** — 按 `downloadBps` 降序，前 30 条塞 RecyclerView 展示。
6. **地名映射（`ColoNames`）** — Cloudflare `cf-ray` 返回的是 IATA 机场三字码（[维基](https://en.wikipedia.org/wiki/IATA_airport_code)，全球机场通用编码，例如 `HKG`=香港、`NRT`=东京成田、`SJC`=圣何塞）。`ColoNames.java` 内置一份常见三字码 → 中文城市名的查表（云厂商节点 + 主要枢纽机场），遇未知码直接显示原码。

## 项目结构

```
CloudflareSpeedTestApp/
├── app/
│   ├── build.gradle              # AGP 配置：minSdk 26, targetSdk 35, Java 17, ABI splits
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml
│       │   ├── java/com/cfst/mobile/
│       │   │   ├── CfstConfig.java     # 全部参数（对应原版命令行 flag）
│       │   │   ├── CfstEngine.java     # 调度：抽样→测延迟→过滤→下载→排序
│       │   │   ├── IpSampler.java      # CIDR 解析 + /24 抽样（1:1 翻译 task/ip.go）
│       │   │   ├── SimpleEwma.java     # VividCortex SimpleEWMA，DECAY=2/31
│       │   │   ├── SpeedResult.java    # 一行结果：IP/sent/recv/delay/colo/downloadMBps
│       │   │   ├── ColoNames.java      # IATA → 中文地名映射
│       │   │   └── MainActivity.java   # Material 3 界面（XML 布局）
│       │   └── res/
│       │       ├── layout/{activity_main,item_result}.xml
│       │       ├── values/{colors,strings,themes}.xml
│       │       ├── drawable/{ic_launcher,rank_bg}.xml
│       │       ├── xml/network_security_config.xml
│       │       └── raw/ip.txt          # Cloudflare 官方 25 行 CIDR
│       └── test/java/com/cfst/mobile/
│           └── CfstLogicTest.java      # 11 个 JVM 自检（CIDR 抽样/EWMA/排序/过滤/地名等）
├── build.gradle                   # root：AGP 8.7.3
├── settings.gradle                # 仓库配置
├── gradle.properties
├── gradle/wrapper/                # gradle 8.11.1 wrapper
├── LICENSE                        # MIT，注明基于 XIU2/CloudflareSpeedTest
└── README.md                      # 本文件
```

代码总量约 **1200 行 Java**（含测试 + 资源）。

## 自己编译

环境：JDK 17、Android SDK（compileSdk 35、build-tools 35）、Gradle 8.11+。

```bash
git clone https://github.com/nnbwchenn/CloudflareSpeedTestApp.git
cd CloudflareSpeedTestApp
echo "sdk.dir=$ANDROID_HOME" > local.properties   # 指你的 SDK 路径
gradle test assembleDebug
```

- 单测：`gradle test` —— 11 个 JVM 用例（不依赖 Android 框架，可单独跑）
- Debug APK：`app/build/outputs/apk/debug/app-universal-debug.apk`（约 5.4 MB）
- Release APK：要上架或分发需要配签名。本仓库的 release 用 debug keystore 签的，仅供个人安装；要换正式 keystore 自行在 `app/build.gradle` 加 `signingConfigs.release`

> 不需要 Android Studio，纯命令行一行 gradle 就能搞定。

## 常见问题

**Q：测速时本机网络一点反应都没有？**
A：八成是测速地址（默认 `speed.cloudflare.com`）从你网络不可达 / 被墙。改测速地址为自建或换一个 CDN 地址即可。

**Q：所有 IP 下载速度都显示 0？**
A：依次排查：

1. 测速地址 `bytes` 不能 > 50M，否则 Cloudflare 返 403（已踩）。
2. 测速地址返回非 200（403/404/超时）→ 换个地址。
3. 手机走了代理/VPN → 关掉再测。
4. 在「参数」里关掉「下载测速」开关看是否纯延迟能跑通。

**Q：iOS 版呢？**
A：暂无。CloudflareSpeedTest 用了 `net.Dial` + 自定义 `DialContext`，iOS 上要做 URLSession 自定义代理。需求强再说。

**Q：扫 IPv6？**
A：开关未开。Cloudflare IPv6 段多达亿级全扫不现实，目前默认 IPv4 only。如果需要小范围 IPv6 测速，可改 `IpSampler` + `CfstConfig.ipv4Only`。

**Q：能不能加一个"自动写 Hosts / 自动写 Clash 配置"？**
A：那是另一个工具的事（[issue #312](https://github.com/XIU2/CloudflareSpeedTest/discussions/312) 有 Win/Linux 脚本）。本 App 只负责测出最优 IP，配置你拿 IP 自己填。

**Q：怎么验证它是真在测不是我编的？**
A：`gradle test` 跑 11 个 JVM 单测（包括 CIDR 抽样、EWMA 数学、排序、过滤逻辑）。测速部分我用 `javac + java Harness` 在本机服务器上跑过同一段引擎，吞吐数字和 colo（HKG 等）真实打印出来过。

## 致谢 & 协议

- **算法与逻辑移植自 [XIU2/CloudflareSpeedTest](https://github.com/XIU2/CloudflareSpeedTest)** —— 本项目能存在全靠原作者的细致工作。
- **默认测速文件来自 Cloudflare 官方 [speed.cloudflare.com](https://speed.cloudflare.com/)** —— 公开的下载测速端点，50MB 限制是它自己定的。
- **CIDR 段来自原仓库 [`ip.txt`](https://raw.githubusercontent.com/XIU2/CloudflareSpeedTest/master/ip.txt)** —— 25 行官方公开的 Cloudflare Anycast 段。
- **IATA 三字码见 [Wikipedia](https://en.wikipedia.org/wiki/IATA_airport_code)** —— 全球机场通用编码，Cloudflare `cf-ray` 直接用此体系。
- **协议：MIT**（见 [LICENSE](LICENSE) 文件）。
- **Bug 反馈 / 改进**：直接 [开 issue](https://github.com/nnbwchenn/CloudflareSpeedTestApp/issues)。
