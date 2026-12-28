# 生活簿 · LifeBook

一个纯离线的 Android 个人生活管理 App：记账、待办、日程、日记、习惯、专注、摘录、纪念日、体重与统计，一个 App 全包。

不联网、不注册、无广告，所有数据只保存在你自己的手机上，并支持完整导出与恢复。

<p align="center">
  <strong>Android 8.0+ · 纯离线 · 无 INTERNET 权限 · 当前版本 v0.7.2</strong>
</p>

## 界面预览

| 今日 | 记账 | 习惯 | 摘录 |
| :---: | :---: | :---: | :---: |
| ![今日](docs/screenshots/today.jpg) | ![记账](docs/screenshots/ledger.jpg) | ![习惯](docs/screenshots/habit.jpg) | ![摘录](docs/screenshots/excerpts.jpg) |

| 专注 | 快速记录 | 按书籍浏览摘录 |
| :---: | :---: | :---: |
| ![专注](docs/screenshots/focus.jpg) | ![快速记录](docs/screenshots/quick-capture.jpg) | ![按书籍浏览摘录](docs/screenshots/excerpts-by-book.jpg) |

> 截图基于「墨白」主题的实际运行画面整理，不同版本或系统字体下细节可能略有差异。

## 为什么值得一试

- **完全离线**：应用刻意不声明 `INTERNET` 权限，从系统层面杜绝联网；没有账号体系，也没有云端同步。
- **日常工具集中在一个 App**：今日总览、记账、习惯、摘录、专注、待办、日程、日记、纪念日、体重与跨模块统计。
- **提醒尽量可靠**：本地精确闹钟、通知渠道、开机恢复、漏提醒提示、1 分钟提醒自检，并如实引导用户检查系统设置。
- **数据自主**：一键导出全量 JSON 备份（含本地图片与设置），随时换机或恢复。
- **轻量克制**：安装包约 15MB，无广告、无推送；只有专注计时运行期间才会启动前台服务。
- **好看也好用**：墨白等 7 套主题色、深色模式、可配置启动页、按键音与触感反馈。

## 功能一览

| 模块 | 能做什么 |
| --- | --- |
| 今日 | 今日进度、待办、习惯打卡、本月结余、最近摘录与统一快速记录入口 |
| 记账 | 多账本与账户、自定义分类、预算、周期账单、月度统计与图表 |
| 待办 | 清单、优先级、标签、截止提醒、逾期标记 |
| 日程 | 月/日视图、重复规则、农历、本地提醒 |
| 日记 | 图文日记、按日期归档 |
| 习惯 | 每日打卡、多次目标、补卡、连续天数、热力图 |
| 专注 | 番茄钟、长短休息、本地合成白噪音、关联习惯、前台服务计时、迷你计时条 |
| 摘录 | 按时间/按书籍浏览、重温一句、收藏、笔记、标签、来源管理、全文检索与分享 |
| 纪念日 | 公历与农历、倒数与正数、提醒、桌面小组件 |
| 体重 | kg/斤切换、时间轴趋势图、BMI、目标进度、历史补录 |
| 统计 | 跨模块数据总览 |
| 搜索 | 跨待办、日程、日记、纪念日与摘录检索 |
| 备份与恢复 | 全量 JSON 导出与恢复（含图片与设置） |
| 其他 | 7 套主题色、深色模式、启动页设置、按键音与触感反馈 |

## 提醒可靠性设计

生活簿不宣传“百分之百送达”，而是尽量做到**平时不操心、有风险会提示、漏了能发现**：

- 待办、日程、纪念日使用本地精确闹钟，并在重启、改时间、改时区后自动恢复未到期提醒。
- 通知渠道显式使用高重要度、系统默认通知铃声与振动；Android 13+ 在获得通知权限后再创建渠道。
- **提醒自检**：1 分钟后发一条测试提醒，验证能否准时送达通知栏，并提示确认是否弹出横幅、是否响铃。
- **漏提醒提示**：如果进程被强行停止导致提醒未送达，重新打开应用时会提示错过的提醒。
- **诚实的系统设置引导**：小米 / HyperOS 等机型的部分通知类别开关无法通过公开 API 可靠读取，应用不会把不可读状态伪装成“已开启”，而是提供直达系统设置页的入口与检查清单。
- 支持设置电池无限制、自启动与最近任务锁定；具体入口与操作步骤在「我的 → 设置 → 提醒守护 → 系统设置检查」中。

## 下载与安装

- 在 GitHub 仓库的 **Releases** 页面下载最新 `LifeBook-vX.Y.Z.apk`。
- 支持 Android 8.0（API 26）及以上；覆盖安装会保留原有数据。
- 升级老版本时 Room 数据库会自动迁移，不会清空已有记录。
- 如果下载后的 APK 明显小于 15MB，说明文件下载不完整，请重新下载或改用仓库提供的 ZIP 压缩包。

## 本地构建

需要 JDK 17 与 Android SDK 35，并在根目录 `local.properties` 中通过 `sdk.dir` 指定 SDK 路径（该文件不入库）。

```bash
# 调试包
./gradlew assembleDebug

# 单元测试
./gradlew testDebugUnitTest

# 静态检查
./gradlew lintDebug

# 发布包（未配置签名时会产出未签名 APK）
./gradlew assembleRelease
```

Windows 下把 `./gradlew` 换成 `gradlew.bat`。

### 发布签名

签名信息放在根目录 `keystore.properties`（已在 `.gitignore` 中忽略）：

```properties
storeFile=keystore/lifebook.jks
storePassword=你的密码
keyAlias=你的别名
keyPassword=你的密码
```

## 技术栈

- Kotlin 2.2.21 + Jetpack Compose（Material 3，Compose BOM 2025.06.01）
- Hilt 2.56.2 依赖注入，Room 2.7.2 数据库（schema 导出 + 手写 Migration），DataStore 1.1.7 偏好设置
- Navigation Compose 2.9.0 类型安全路由，Kotlinx Serialization 1.8.1（备份编解码）
- Glance 1.1.1 桌面小组件，Haze 1.6.10 毛玻璃底部导航
- JUnit4 + Robolectric 单元测试（当前 193 项）
- AGP 8.13.2 / Gradle 8.14.3 / compileSdk 35 / targetSdk 35 / minSdk 26

## 项目结构

```text
app/src/main/java/com/local/lifebook/
├── core/                 # 基础设施
│   ├── data/             # 数据辅助与导出
│   ├── database/         # Room 数据库、实体、DAO、Migration
│   ├── designsystem/     # 主题、毛玻璃卡片、动效、触感反馈
│   ├── model/            # 跨模块模型
│   ├── reminder/         # 通知渠道、精确闹钟、提醒自检、漏提醒票据
│   ├── settings/         # DataStore 设置
│   ├── time/             # 日期、农历等工具
│   └── util/             # 金额等通用工具
├── feature/              # 业务模块，按功能分包
│   ├── home/             # 今日页、桌面小组件
│   ├── ledger/           # 记账
│   ├── habit/            # 习惯
│   ├── reading/          # 摘录与来源
│   ├── focus/            # 专注
│   ├── capture/          # 统一快速记录
│   ├── todo/             # 待办
│   ├── schedule/         # 日程
│   ├── diary/            # 日记
│   ├── anniversary/      # 纪念日
│   ├── weight/           # 体重
│   ├── stats/            # 全局统计
│   ├── search/           # 全局搜索
│   ├── backup/           # 备份与恢复
│   ├── me/               # 我的页
│   └── settings/         # 设置页
└── navigation/           # 类型安全路由与底部导航
```

其他目录：

- `app/schemas/`：Room 导出的数据库 schema，需要提交，用于校验迁移。
- `docs/screenshots/`：README 使用的界面截图。
- `docs/redesign/`：开发过程截图与验收材料，已在 `.gitignore` 中忽略，不进入版本库。
- `dist/`：本地构建的 APK 与压缩包，已在 `.gitignore` 中忽略。

## 数据与隐私

- 数据保存在应用私有目录的 Room 数据库 `lifebook.db`，卸载即清除。
- 未申请网络权限，任何内容都不会离开设备。
- 备份是本地 JSON 文件，图片以 Base64 内嵌；恢复使用单事务，失败不会留下半套数据。
- 数据库升级全部使用显式 Migration，不使用破坏性迁移。
- 应用关闭系统自动备份（`android:allowBackup="false"`），是否备份由你在应用内主动决定。

## 赞赏

如果这个项目对你有帮助，欢迎请我喝杯咖啡，金额随意，感谢支持。

<img src="docs/donate-qr.jpg" alt="扫码赞赏" width="220" />

## 致谢

感谢 Jetpack Compose、Hilt、Room、Glance、Haze 等开源项目。