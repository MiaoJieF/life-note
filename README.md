# 生活簿 · LifeBook

一个纯离线的 Android 个人生活记录应用：把账本、待办、日程、日记、习惯打卡、专注、阅读、纪念日、体重与全局统计收进一个 App。

应用刻意不声明 `INTERNET` 权限，所有数据只保存在本机，从系统层面保证完全离线。

## 功能一览

| 模块 | 能力 |
| --- | --- |
| 记账 | 多账本与账户、收支分类、预算、周期账单、月度统计与图表 |
| 待办 | 清单、优先级、标签、截止提醒、逾期标记 |
| 日程 | 月视图与日视图、重复规则、农历、本地提醒 |
| 日记 | 图文日记、按日期归档、Markdown 导出 |
| 习惯 | 每日打卡、多次目标、补卡、连续天数、热力图 |
| 专注 | 番茄钟、长短休息、白噪音、前台服务计时 |
| 阅读 | 书架、阅读进度、摘录全文检索、封面 |
| 纪念日 | 公历与农历、倒数与正数、提醒、桌面小组件 |
| 体重 | kg 与斤切换、趋势折线、BMI、目标进度、历史补录 |
| 统计 | 跨模块总览 |
| 备份 | 全量 JSON 导出与恢复（含本地图片与设置） |
| 其他 | 全局搜索、主题色与深色模式、按键音与震动反馈 |

## 技术栈

- Kotlin 2.2.21 + Jetpack Compose（Material 3）
- Hilt 依赖注入，Room 数据库（schema 导出 + 手写 Migration），DataStore 偏好设置
- Navigation Compose 类型安全路由
- Kotlinx Serialization（备份 JSON 编解码）
- Glance 桌面小组件，Haze 毛玻璃底部导航
- JUnit4 + Robolectric 单元测试
- AGP 8.13.2，Gradle 8.14.3，compileSdk 35，minSdk 26

## 环境要求

- JDK 17
- Android SDK 35（在根目录 `local.properties` 中用 `sdk.dir` 指定，该文件不入库）
- 建议使用最新版 Android Studio

## 构建与运行

```bash
# 调试包
./gradlew assembleDebug

# 单元测试
./gradlew testDebugUnitTest

# 静态检查
./gradlew lintDebug

# 发布包（需配置签名，见下文）
./gradlew assembleRelease
```

Windows 下把 `./gradlew` 换成 `gradlew.bat` 即可。

### 发布签名

发布签名配置放在根目录的 `keystore.properties`（已在 `.gitignore` 中忽略，不会上传）：

```properties
storeFile=keystore/lifebook.jks
storePassword=你的密码
keyAlias=你的别名
keyPassword=你的密码
```

没有该文件时，Release 构建会跳过签名，仍可正常编译出未签名 APK。

## 项目结构

```text
app/src/main/java/com/local/lifebook/
├── core/                 # 基础设施
│   ├── database/         # Room 数据库、实体、DAO、Migration
│   ├── designsystem/     # 主题、毛玻璃卡片、动效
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

## 数据与隐私

- 数据保存在应用私有目录的 Room 数据库 `lifebook.db` 中，卸载即清除。
- 应用未申请网络权限，不会上传任何内容。
- 备份是完全本地的 JSON 文件，图片以 Base64 内嵌；恢复使用单事务，失败不会留下半套数据。
- 数据库升级全部通过显式 Migration 完成，不使用破坏性迁移。

## 上传到 GitHub

首次上传可参考：

```bash
git init
git add .
git commit -m "Initial commit: LifeBook"
git branch -M main
git remote add origin https://github.com/<你的用户名>/<仓库名>.git
git push -u origin main
```

提交前可执行 `git status` 确认 `local.properties`、`keystore.properties` 与 `keystore/` 没有被纳入版本控制。

## 赞赏

如果这个项目对你有帮助，欢迎请我喝杯咖啡，金额随意，感谢支持。

<img src="docs/donate-qr.jpg" alt="扫码赞赏" width="280" />

## 致谢

感谢 Jetpack Compose、Hilt、Room、Glance、Haze 等开源项目。
