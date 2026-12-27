<p align="center"><img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher.png" width="88" alt="那年应用图标"></p>

# 那年

一款记录中国近现代历史纪念日的 Android 应用。打开日历，查看一件事发生在哪一年、已经过去多少周年，以及距离下一次纪念日还有多少天。

**源码公开，仅限非商业使用。明确禁止商用。** 允许按 [非商业使用许可协议](LICENSE) 学习、修改和非商业分发。禁止收费分发、广告变现、商业产品集成和其他直接或间接商业用途。

## 功能

- 浏览历史事件，查看日期、简介、详情与周年倒计时。
- 设置每日提醒，在桌面小组件和待机时钟上查看纪念日。
- 阅读每日语录，生成图片卡片并保存或分享。

## 从源码构建

版本 3.8.0（142），包名为 `app.redmemory`，支持 Android 7.0 及以上。准备 JDK 17 或 21、Android SDK Platform 34 和 Build Tools 34.0.0。用 Android Studio 打开仓库根目录，或配置 `ANDROID_HOME` 后执行以下命令。

```sh
# macOS / Linux
./gradlew :app:assembleDebug

# Windows PowerShell
.\gradlew.bat :app:assembleDebug
```

调试安装包生成在 `app/build/outputs/apk/debug/app-debug.apk`。仓库未包含作者的签名密钥和签名密码。构建正式版需使用自己的密钥签名，签名不同的安装包无法直接覆盖原版。

## 项目结构

| 目录 | 内容 |
| --- | --- |
| `app/src/main/java/app/redmemory` | Kotlin 界面、提醒、待机模式与小组件 |
| `calc-core/src/lib.rs` | Rust 纪念日数据、日期计算、农历和 JNI 接口 |
| `app/src/main/jniLibs` | 随源码提供的 ARM64 和 ARMv7 原生库 |

常规 Android 构建使用预编译库。修改 Rust 源码后，安装 Rust、Android NDK 和 cargo-ndk，设置好 NDK 路径，在仓库根目录运行以下命令，再重新构建 Android 应用。

```sh
cargo test -p redmemory_core
rustup target add aarch64-linux-android armv7-linux-androideabi
cargo ndk -t arm64-v8a -t armeabi-v7a -p 24 -o app/src/main/jniLibs build --release -p redmemory_core
```

原生库不可用时，应用会使用 Kotlin 内置的精简事件数据，部分功能受限。

## 权限与隐私

应用清单未声明网络访问权限。通知、精确闹钟、开机广播和前台服务用于定时提醒与恢复提醒。可选的无障碍服务用于维持提醒进程，配置禁止读取窗口内容。请按需授权。

## 第三方组件

Gradle Wrapper 8.14.3 采用其[原有许可](GRADLE-LICENSE.txt)。第三方组件及引文的权利归各自权利人所有。
