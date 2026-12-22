# 五笔混输 WubiMix

Android 原生 **英文 + 五笔拼音混输（五笔为主）** 26 键输入法，纯 Kotlin 实现，无任何第三方运行时依赖，词库完全离线，**不申请网络权限**。键盘布局仿电脑键盘，默认皮肤按真机截图逐像素复刻。

- 当前版本：**v1.2.5**（versionCode 15）
- 系统要求：**Android 13+**（minSdk 33，targetSdk 34，compileSdk 36）
- 安装包：仓库根目录 `五笔混输-v1.2.5.apk`（约 3 MB），也可在 [Releases](../../releases) 页下载

![键盘预览](键盘布局预览-v1.2.5.png)

## 功能特性

- **五笔为主混输**：五笔 86 版词库约 13.7 万条 + 拼音词库约 20.3 万条，同一编码串同时匹配五笔与拼音，候选按词频排序；拼音候选附小字五笔编码提示，方便过渡学习
- **仿电脑键盘 4 行布局**：数字嵌入第一行、符号嵌入二三行，**长按或上划**输入副字符；Shift / 退格 / 回车 / 空格齐全，回车位于底行最右
- **123 数字面板**：计算器式排列 `789÷ / 456× / 123- / 0(双宽)．+`；输入算式时候选栏同时给出**原式**与**等式结果**（如 `1+1` 与 `1+1=2`，内置求值器，支持小数与乘除优先）
- **符号面板**：常用 / 数学 / 特殊 / 序号 / 单位 / **emoji** 六类纵向标签，emoji 整串上屏不截断
- **中文联想**：上屏字/词后自动联想后续词，支持连续联想，**按一次退格退出联想**
- **英文模式**：键帽字母小写，按 Shift 转大写（双击锁定大写）；中文模式键帽大写
- **候选栏**：常驻显示，首选黑色微加粗（无蓝色方块），编码蓝色小字加粗、与候选垂直居中对齐；右侧设置 / 收起小图标
- **键盘高度 70%–150% 可调**：只缩放行间距与上下留白，键帽大小、字号、圆角不变，任何高度下保持协调
- **四码唯一自动上屏**、中英标点映射、按键预览弹窗、长按退格连删

## 安装与启用

1. 下载并安装 `五笔混输-v1.2.5.apk`（覆盖安装需同一签名；签名不同请先卸载旧版）
2. 系统设置 → 语言与输入法 → 启用「五笔混输」
3. 任意输入框切换输入法到「五笔混输」
4. 桌面打开「五笔混输设置」可调整：混输开关、四码唯一上屏、键盘高度（默认 100%，即截图同款几何）

## 从源码编译

### 环境要求

| 组件 | 版本 | 说明 |
| --- | --- | --- |
| JDK | 17 | AGP 8.9.2 要求 |
| Android SDK Platform | 36 | compileSdk = 36 |
| Android Build-Tools | 35.0.0+ | 随 SDK 安装 |
| Gradle | 8.11.1 | wrapper 自动下载，已配置腾讯云镜像 |
| AGP / Kotlin | 8.9.2 / 2.0.21 | 首次构建自动从阿里云 Maven 镜像拉取 |

国内镜像已在 `settings.gradle.kts`（阿里云 Maven）与 `gradle/wrapper/gradle-wrapper.properties`（腾讯云 Gradle 发行版）中预置，无需额外配置。

### 编译步骤

```bash
git clone https://github.com/LaiDaxin/WubiMix-IME.git
cd WubiMix-IME

# 指向本机 Android SDK（也可用 Android Studio 打开工程自动配置）
echo "sdk.dir=/path/to/Android/Sdk" > local.properties

# Release（需签名配置，见下节）
./gradlew :app:assembleRelease
# Windows 用 gradlew.bat

# 产物
ls app/build/outputs/apk/release/app-release.apk
```

只想本地试用、不需要正式签名时，可直接编译 Debug 包（自动使用调试签名）：

```bash
./gradlew :app:assembleDebug
```

### 签名配置

Release 签名通过根目录 `gradle.properties` 的四个属性配置：

```properties
WUBIMIX_STORE_FILE=keystore/wubimix-release.jks
WUBIMIX_STORE_PASSWORD=<密钥库密码>
WUBIMIX_KEY_ALIAS=wubimix
WUBIMIX_KEY_PASSWORD=<密钥密码>
```

**公开仓库不包含签名密钥与密码**。如需自行签名，生成自己的密钥库：

```bash
mkdir -p keystore
keytool -genkeypair -v -keystore keystore/wubimix-release.jks \
  -alias wubimix -keyalg RSA -keysize 2048 -validity 10000
```

然后把上面两个密码填入 `gradle.properties` 即可。注意：自签名密钥与官方 APK 签名不同，**覆盖安装官方包需先卸载**；后续自己迭代则用同一密钥即可覆盖安装。

### 单元测试

```bash
./gradlew :app:testReleaseUnitTest
```

覆盖混输查询、四码唯一、拼音五笔提示、算式求值、中文联想等 15 项断言。

## 词库数据与再生成

词库位于 `app/src/main/assets/dict/`（紧凑 TSV：`词\t编码\t词频`）：

- `wubi86.txt`：五笔 86 版，约 13.7 万条
- `pinyin.txt`：简体拼音，约 20.3 万条

原始素材与转换脚本在 `.dict-src/`（来源：Rime 开源词库 `wubi86`、`luna_pinyin`、`essay`）：

```bash
cd .dict-src
pip install pypinyin opencc-python-reimplemented -i https://pypi.tuna.tsinghua.edu.cn/simple
python3 convert.py        # Rime YAML -> wubi86.txt / pinyin.txt（luna 部分）
python3 build_pinyin.py   # luna + essay 繁转简(OpenCC t2s) + pypinyin 注音，聚合词频
python3 merge_pinyin.py   # 合并 essay 高频词进 pinyin.txt
```

## 预览图

`.preview/draw_preview.py` 用 PIL 按与代码相同的像素基准渲染键盘预览（需 Noto Sans CJK 与 Noto Color Emoji 字体）：

```bash
pip install pillow -i https://pypi.tuna.tsinghua.edu.cn/simple
python3 .preview/draw_preview.py
```

## 项目结构

```
├── app/src/main/java/com/ldx/wubimix/
│   ├── engine/          # MixEngine 混输引擎（前缀匹配/词频排序/联想）、Calc 算式求值
│   ├── ime/             # WubiImeService 输入法服务（状态机/候选/联想/算式路由）
│   ├── ui/              # PcKeyboardView 键盘、KeyButton 自绘键帽、CandidateBar 候选栏、
│   │                    # SymbolPanel 符号面板、NumberPanel 数字面板、Skin 皮肤色值
│   └── SettingsActivity.kt
├── app/src/main/assets/dict/   # 离线词库
├── app/src/test/               # 引擎单元测试（15 项）
├── .dict-src/                  # Rime 原始词库与转换脚本
├── .preview/                   # 像素级预览图渲染脚本
├── keystore/                   # 签名密钥（仅私有仓库包含）
└── gradle/                     # wrapper（腾讯镜像）
```

## 致谢

- 词库数据：[Rime](https://github.com/rime) 开源词库（wubi86 / luna_pinyin / essay）
- 繁转简：OpenCC；拼音注音：pypinyin

## 版本说明

v1.2.5：数字面板算式候选（原式 + 等式结果）、中文连续联想（退格一次退出）、候选黑字微加粗去蓝块；此前版本完成像素级皮肤复刻、高度只缩间距、英文小写 / Shift 大写、emoji 页与计算器数字面板等。