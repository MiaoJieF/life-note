# 生活簿 · LifeBook

一个纯离线的 Android 个人生活管理 App：记账、待办、日程、日记、习惯打卡、专注、阅读、纪念日、体重、统计，一个 App 全包。

不联网、不注册、无广告，所有数据只存在你自己的手机上。

![预览：首页 / 快捷记账 / 专注](docs/preview.jpg)

> 上图为「首页 · 快捷记账 · 专注」，左起。

## 为什么值得一试

- **完全离线**：应用未声明 `INTERNET` 权限，从系统层面杜绝联网；没有账号体系，也没有云端同步。
- **十合一**：一个 App 覆盖记账、待办、日程、日记、习惯、专注、阅读、纪念日、体重与跨模块统计，少装十几个工具。
- **数据自主**：一键导出全量 JSON 备份（含本地图片与设置），随时把数据换到另一台设备。
- **轻量**：安装包 15MB 以内，无广告、无推送、无后台常驻。

## 功能一览

| 模块 | 能做什么 |
| --- | --- |
| 记账 | 多账本与账户、自定义分类、预算、周期账单、月度统计与图表 |
| 待办 | 清单、优先级、标签、截止提醒、逾期标记 |
| 日程 | 月/日视图、重复规则、农历、本地提醒 |
| 日记 | 图文日记、按日期归档、Markdown 导出 |
| 习惯 | 每日打卡、多次目标、补卡、连续天数、热力图 |
| 专注 | 番茄钟、长短休息、白噪音（本地合成）、前台服务计时 |
| 阅读 | 书架、阅读进度、摘录全文检索、自定义封面 |
| 纪念日 | 公历与农历、倒数与正数、提醒、桌面小组件 |
| 体重 | kg/斤切换、时间轴趋势图、BMI、目标进度、历史补录 |
| 统计 | 跨模块数据总览 |
| 备份 | 全量 JSON 导出与恢复（含图片与设置） |
| 其他 | 全局搜索、6 套主题色、深色模式、按键音与触感反馈 |

## 下载与安装

- 在 [Releases](../../releases) 页面下载最新 APK。
- 支持 Android 8.0（API 26）及以上，覆盖安装会保留原有数据。
- 升级老版本时数据库会自动迁移，不会清空已有记录。

## 技术栈

- Kotlin 2.2.21 + Jetpack Compose（Material 3）
- Hilt 依赖注入，Room 数据库（schema 导出 + 手写 Migration），DataStore 偏好设置
- Navigation Compose 类型安全路由，Kotlinx Serialization（备份编解码）
- Glance 桌面小组件，Haze 毛玻璃底部导航
- JUnit4 + Robolectric 单元测试
- AGP 8.13.2 / Gradle 8.14.3 / compileSdk 35 / minSdk 26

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

## 数据与隐私

- 数据保存在应用私有目录的 Room 数据库 `lifebook.db`，卸载即清除。
- 未申请网络权限，任何内容都不会离开设备。
- 备份是本地 JSON 文件，图片以 Base64 内嵌；恢复使用单事务，失败不会留下半套数据。
- 数据库升级全部使用显式 Migration，不使用破坏性迁移。

## 项目结构

```text
app/src/main/java/com/local/lifebook/
├── core/                 # 基础设施
│   ├── database/         # Room 数据库、实体、DAO、Migration
│   ├── designsystem/     # 主题、毛玻璃卡片、动效、触感反馈
│   ├── model/            # 跨模块模型
│   ├── reminder/         # 提醒调度与开机恢复
│   ├── settings/         # DataStore 设置
│   ├── time/             # 日期、农历等工具
│   └── util/             # 金额等通用工具
├── feature/              # 业务模块，按功能分包
│   ├── ledger/           # 记账
│   ├── todo/             # 待办
│   ├── schedule/         # 日程
│   ├── diary/            # 日记
│   ├── habit/            # 习惯
│   ├── focus/            # 专注
│   ├── reading/          # 阅读
│   ├── anniversary/      # 纪念日
│   ├── weight/           # 体重
│   ├── stats/            # 全局统计
│   ├── search/           # 全局搜索
│   ├── backup/           # 备份与恢复
│   ├── settings/         # 设置页
│   └── home/             # 首页与桌面小组件
└── navigation/           # 类型安全路由与底部导航
```

## 赞赏

如果这个项目对你有帮助，欢迎请我喝杯咖啡，金额随意，感谢支持。

![扫码赞赏](docs/donate-qr.jpg)

## 致谢

感谢 Jetpack Compose、Hilt、Room、Glance、Haze 等开源项目。
