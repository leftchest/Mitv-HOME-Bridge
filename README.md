# Mitv HOME Bridge

一个面向小米 / 红米电视的轻量 HOME 中间件。它被系统识别为桌面，但不显示自己的界面，而是把 HOME 请求立即转交给用户选择的第三方桌面。

适用于“第三方桌面已经设为默认桌面，但系统仍把 HOME 交给原厂兜底桌面，导致黑屏或跳回原厂桌面”的情况。

## 功能

- 从已安装应用中选择 HOME、电视应用或普通应用入口。
- 设置页首层只列桌面，电视应用和普通应用收在“更多应用”二级页。
- 首次没有配置时，自动尝试 Quiet TV 的 `home.quiet.tv.HomeActivity`。
- 配置保存在设备保护存储中，重启后继续使用。
- 已选入口不可用时尝试同包内的可启动入口；仍不可用时打开选择页，避免直接黑屏。
- 只有一个 HOME 入口，不显示空白的中间界面。
- 无网络权限、无第三方 SDK、不收集数据。
- 支持遥控器操作，并提供电视端应用入口用于更换目标。

## 为什么包名是 com.ts.launcher

部分小米电视固件不严格按标准 HOME 角色选择桌面，而是按包名决定哪些桌面可以进入开机和待机唤醒流程。`com.ts.launcher` 是已在实机验证可用的兼容标识。

因此：

- 应用名称是 **Mitv HOME Bridge**。
- Android 包名必须保持 `com.ts.launcher`，不要为了“改名”修改它。
- Activity 名保持 `com.gathin.tvhome.MainActivity`。
- 本项目与小米、红米及其关联公司无隶属关系，也不包含其专有代码。

兼容标识和 HOME 替身思路参考了 [homekey-standin](https://github.com/fandejin/homekey-standin)（MIT License）。本项目为独立实现，并增加了可配置目标、入口解析和故障恢复界面。

## 环境要求

- Android 5.0（API 21）或以上。
- 电视固件允许第三方 HOME 应用接管桌面。
- 构建需要 JDK 8 或以上、Android SDK Build-Tools 和任意较新的 Android Platform。

## 构建

项目不依赖 Gradle。设置 `ANDROID_HOME` 后执行：

```sh
ANDROID_HOME=/path/to/android-sdk ./build.sh
```

默认参数：

| 参数 | 默认值 |
| --- | --- |
| `VERSION_CODE` | `4` |
| `VERSION_NAME` | `1.2.0` |
| `BUILD_TOOLS` | `$ANDROID_HOME/build-tools` 中最新的版本 |
| `PLATFORM` | `$ANDROID_HOME/platforms` 中最新的版本 |

未提供签名参数时，脚本输出未签名 APK。生成发布签名并签名构建：

```sh
keytool -genkeypair \
  -keystore release.p12 \
  -storetype PKCS12 \
  -alias mitv-home-bridge \
  -keyalg RSA \
  -keysize 4096 \
  -validity 10000

ANDROID_HOME=/path/to/android-sdk \
KEYSTORE="$PWD/release.p12" \
KEY_ALIAS=mitv-home-bridge \
KEYSTORE_PASS='your-store-password' \
KEY_PASS='your-key-password' \
./build.sh
```

产物位于 `out/`。签名密钥和密码文件不要提交到仓库。

## 安装

```sh
adb connect 192.168.10.22:5555
adb install -r out/Mitv_HOME_Bridge_1.2.0-4_release.apk
```

设置为系统 HOME：

```sh
adb shell cmd package set-home-activity --user 0 \
  com.ts.launcher/com.gathin.tvhome.MainActivity
```

确认系统解析结果：

```sh
adb shell cmd package resolve-activity --brief \
  -a android.intent.action.MAIN \
  -c android.intent.category.HOME \
  --user 0
```

在电视应用列表打开 **Mitv HOME Bridge**，选择实际要进入的桌面或应用。

## 恢复

不要在中间件仍持有 HOME 时直接卸载。先准备一个可用桌面，并查询它的 HOME 组件：

```sh
adb shell cmd package query-activities --brief \
  -a android.intent.action.MAIN \
  -c android.intent.category.HOME \
  --user 0
```

把系统 HOME 切回目标桌面，再卸载中间件：

```sh
adb shell cmd package set-home-activity --user 0 <包名>/<Activity>
adb uninstall com.ts.launcher

例如：切换到 Quiet TV

adb shell cmd package set-home-activity --user 0 \
  home.quiet.tv/home.quiet.tv.HomeActivity

确认系统实际解析到 Quiet TV：

adb shell cmd package resolve-activity --brief \
  -a android.intent.action.MAIN \
  -c android.intent.category.HOME \
  --user 0

```

如果准备恢复原厂桌面，先确认它已启用，并在查询结果中找到正确组件。不同固件的组件名可能不同，不要猜测。不要通过禁用 `com.xiaomi.mitv.settings` 来强行进入第三方桌面。

## 测试记录

已在小米电视、Android 14、固件 `UD2A.240505.001.W1.OS3.0.116.0.USSAATV` 上验证：

- 设置第三方桌面后，系统 HOME 由本中间件接管。
- 遥控器待机再开机时，中间件可在静默状态下转交 Quiet TV，避免进入 `FallbackHome` 黑屏。
- 配置其他已安装入口后可切换目标。
- 强制停止中间件和目标应用后，HOME 仍可恢复。

不同品牌和固件的行为可能不同。修改包名、Activity 名或 HOME intent-filter 可能破坏小米兼容性。
