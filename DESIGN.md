---
name: CF 优选
colors:
  brand-cream: "#FFF1DE"
  brand-orange-bright: "#F6821F"
  brand-orange-light: "#FBAD41"
  light:
    bg: "#FFF7EA"
    card: "#FFFCF7"
    ink: "#1C1915"
    muted: "#655D52"
    accent: "#A84A16"
    accent-bright: "#F6821F"
    on-accent: "#FFFFFF"
    stroke: "#E7DCCB"
    rank-fill: "#F8E6D8"
  dark:
    bg: "#171310"
    card: "#221C17"
    ink: "#FFF4E6"
    muted: "#C9BBA9"
    accent: "#FF9A4D"
    accent-container: "#B34E18"
    on-accent: "#FFFFFF"
    stroke: "#3D332A"
    rank-fill: "#3A2A1E"
typography:
  display-ip: {family: monospace, size: 28sp, weight: 700}
  title: {family: sans-serif, size: 16sp, weight: 700}
  body: {family: sans-serif, size: 14sp, weight: 400}
  caption: {family: sans-serif, size: 12sp, weight: 400}
  metric-speed: {family: monospace, size: 16sp, weight: 700}
radius: {card: 24dp, row: 16dp, button: 16dp, input: 14dp}
spacing: {page: 16dp, section: 20dp, item: 8dp, inner: 14dp}
---

# CF 优选设计规范

## Overview
奶油纸面承接桌面图标（奶油底 + 橙渐变云），工具页直达结果：最优 IP、操作、排名在首屏，参数折叠为高级区。亮橙只作图形与进度，文字与按钮用深一档橙保证对比度。

## Colors
- 品牌奶油 `#FFF1DE`：logo 底色，浅色页面背景向其靠拢（`#FFF7EA`）。
- 品牌亮橙 `#F6821F/#FBAD41`：云形、进度、前三名图形；禁止作小字文字色（奶油底上约 2.4:1）。
- 强调橙 `#A84A16`（浅）/ `#FF9A4D`（深）：文字、按钮、排名数字，卡片上 ≥4.5:1（实测 5.61 / 8.01）。
- 深色模式：深墨底 + 奶油字 + 亮橙点缀，与 logo 同色系。

## Typography
两族字体：系统无衬线（界面）+ 等宽（IP 与数字指标）。三档正文：16/14/12sp，层级靠字重与颜色。

## Layout
单列优先：最优卡 → 状态/进度 → 开始/停止 → 结果 → 高级参数（默认折叠）。窄屏与大字体下顺序不变，指标分列固定宽度对齐。

## Shapes
卡片 24dp、结果行 16dp、按钮 16dp、输入框 14dp，描边 1dp。

## Components
- 结果行：排名圆标（前三实心深橙白字）+ IP + 速度突出列 + 延迟/丢包/地区次列，整行可点复制并带无障碍标签。
- 状态 Chip 为纯展示，不可点；复制按钮无结果时禁用。
- 触控目标 ≥48dp；阶段文字为 live region 播报。

## Do and Do Not
- Do：新颜色先加 token 再用；亮/暗双模式同时验收。
- Do not：硬编码色值/字号；把亮橙用作文字色；参数平铺压过结果。
