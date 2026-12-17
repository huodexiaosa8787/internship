# e家 · 企业智慧办公 | Windows 真机运行指南

想在自己的 Android 手机上看效果？准备一台 Windows 10/11 电脑、一部 **Android 8.0 或更高版本**的手机和一根能传数据的 USB 线。完成一次环境配置后，就能让本地 AI 助手编译、安装并打开应用。**没有数据线也能用**，见第 5 节。

## 1. 下载并打开工程

- **第一次接触 Git** 可以直接[下载源码 ZIP](https://github.com/huodexiaosa8787/internship/archive/refs/heads/main.zip)，右键选择“全部解压”。进入能看到 `gradlew.bat`、`settings.gradle.kts` 和 `app` 的那层目录，这就是工程根目录。源码 ZIP 不能直接装到手机。
- **想继续开发** 可以安装 [Git for Windows](https://git-scm.com/download/win)，打开 PowerShell，在准备存放工程的目录执行以下命令。

```powershell
git clone https://github.com/huodexiaosa8787/internship.git
cd internship
```

建议使用简短的英文路径，例如 `D:\code\internship`。以后要执行命令，在资源管理器打开工程根目录，在地址栏输入 `powershell` 并回车即可。

## 2. 安装 Android 工具

1. 从[官网](https://developer.android.com/studio)下载 Windows 版 Android Studio。启动后选择 **Standard**，按向导完成 SDK 下载，阅读并接受所需许可。
2. 在欢迎页点 **More Actions → SDK Manager**。已打开工程时用 **Tools → SDK Manager**。记下顶部的 **Android SDK Location**，下一节要用。
3. 在 **SDK Platforms** 勾选 **Android 16（API 36）** 下的 **Android SDK Platform 36**。这是电脑编译用的版本，手机达到 Android 8.0 即可。
4. 在 **SDK Tools** 勾选 **Show Package Details**，选中 **Android SDK Build-Tools 36.0.0** 和 **Android SDK Platform-Tools**（包含连接手机的 adb）。点 **Apply → OK**，等待安装完成。真机运行无需模拟器、系统镜像或 NDK。

本工程使用 Java 17、Android Gradle Plugin 9.0.1 和 Gradle 9.1.0。优先用 Android Studio 自带的 JDK（jbr），也可用独立的 JDK 17 或 21。工程自带 Gradle Wrapper，无需另装 Gradle。[构建工具版本要求](https://developer.android.com/build/releases/agp-9-0-0-release-notes)

## 3. 配置 Windows 环境变量

在开始菜单搜索 **编辑账户的环境变量**。在上半部分“用户变量”中新建或编辑下列变量。示例按默认安装位置填写，**以本机实际目录为准**，值两端不用加引号。

| 变量 | 示例值 | 怎么确认 |
| --- | --- | --- |
| `JAVA_HOME` | `C:\Program Files\Android\Android Studio\jbr` | 目录里能找到 `bin\java.exe`，变量值不要带 `\bin` |
| `ANDROID_HOME` | `C:\Users\你的用户名\AppData\Local\Android\Sdk` | 直接粘贴上一步的 Android SDK Location，里面有 `platform-tools` 和 `platforms` |

双击用户变量 **Path → 新建**，分别添加两行，保留原有内容。

```text
%JAVA_HOME%\bin
%ANDROID_HOME%\platform-tools
```

逐层点“确定”，**退出并重开 PowerShell 和 AI 助手**。如果已有 `ANDROID_SDK_ROOT`，确保它与 `ANDROID_HOME` 指向同一目录。无需新建这个旧变量。[Android 环境变量说明](https://developer.android.com/tools/variables)

在工程根目录的 PowerShell 里检查环境。

```powershell
Test-Path .\gradlew.bat
Test-Path "$env:ANDROID_HOME\platforms\android-36\android.jar"
Test-Path "$env:ANDROID_HOME\build-tools\36.0.0\aapt2.exe"
& "$env:JAVA_HOME\bin\java.exe" -version
adb version
.\gradlew.bat --version
```

前三项应显示 `True`，随后能看到 Java、ADB 和 Gradle 9.1.0 的版本。首次运行会联网下载 Gradle。如果使用 Android Studio，点 **Open** 选择工程根目录，等待同步完成。无需复制别人的 `local.properties`。

## 4. 把任务交给 AI

在能访问本机文件并执行 PowerShell 的 AI 编程助手（如 Codex）中打开工程根目录，粘贴下面整段。只用网页聊天时，按第 5 节自己执行命令即可。

> 请在当前 Windows 电脑上构建这个 Android 工程的 Debug APK，并安装到我的 Android 真机上。先确认当前目录有 gradlew.bat，再检查 JAVA_HOME、ANDROID_HOME、SDK Platform 36、Build-Tools 36.0.0 和 adb。缺组件时告诉我具体要安装什么。使用工程自带的 Gradle Wrapper 执行 .\gradlew.bat :app:assembleDebug，确认 BUILD SUCCESSFUL 和 APK 实际路径。先完成打包，即使没接手机也请给我 APK 路径。运行 adb devices -l，只选择已授权的 USB 真机，忽略模拟器。多台真机时让我选，无设备或未授权时提示我操作。用 adb -s 指定序列号，install -r 安装后启动 com.ejia.office/.MainActivity，检查是否进入前台。遇到签名冲突请停下说明，不要自动卸载或清除数据。不要改业务代码、升级依赖或上传文件。最后报告构建、安装和启动各自的结果。

**手机上需要你操作的步骤**（[官方真机指南](https://developer.android.com/studio/run/device)）

1. 在“设置 → 关于手机”中找到“版本号”（部分机型在“软件信息”里），连续点 7 次，按提示验证锁屏密码。
2. 回到设置，搜索“开发者选项”，开启 **USB 调试**。用数据线连接电脑，解锁手机，必要时选择“文件传输”。
3. 手机弹出“允许 USB 调试”时，确认连接的是自己的电脑再允许。部分机型还需要打开“USB 安装”或在安装时点确认。体验后可以关闭 USB 调试。

## 5. 自己打包和安装

在工程根目录执行。首次构建需要联网下载依赖，看到 **BUILD SUCCESSFUL** 后再安装。

```powershell
.\gradlew.bat :app:assembleDebug
Get-Item .\app\build\outputs\apk\debug\app-debug.apk
```

**没有数据线**时，将上面的 `app-debug.apk` 通过自己信任的文件传输工具发送到手机，在文件管理器中点开安装。如果系统要求授权，仅为本次使用的文件管理器允许安装未知应用，安装后关闭该权限。这个调试包用于体验，无需自行申请签名证书。

**通过 USB 安装**时，先列出设备。

```powershell
adb devices -l
```

找到状态为 `device`、型号与手机一致的那行，复制第一列序列号。跳过 `emulator-` 开头的模拟器。替换下方第一行引号内的文字，再执行。

```powershell
$serial = "换成你的手机序列号"
adb -s $serial install -r .\app\build\outputs\apk\debug\app-debug.apk
if ($LASTEXITCODE -eq 0) {
    adb -s $serial shell am start -W -n com.ejia.office/.MainActivity
}
```

看到安装返回 `Success`、启动返回 `Status: ok`，再确认手机显示应用首页。修改代码后重新打包并安装即可。

## 6. 常见问题

| 现象 | 处理方法 |
| --- | --- |
| 找不到 gradlew.bat | 检查是否已解压并进入工程根目录，PowerShell 命令要带 `.\` 前缀。 |
| JAVA_HOME 无效或找不到 adb | 重启终端和 AI 助手，检查第 3 节。用 `where.exe java` 和 `where.exe adb` 查看实际使用的路径。 |
| SDK location not found | 核对 ANDROID_HOME。也可在工程根目录的 local.properties 中设置一行 `sdk.dir=D:/Android/Sdk`，换成真实 SDK 路径，用正斜杠，不要提交此文件。 |
| 缺少 android-36、Build Tools 或许可 | 回到 SDK Manager，核对第 2 节列出的版本并完成许可确认。 |
| 下载超时 | 检查网络和代理能否访问 services.gradle.org、dl.google.com、plugins.gradle.org 和 Maven Central。首次构建不要用离线模式。 |
| 设备列表为空或 offline | 换数据线或 USB 口，重新连接并解锁手机，必要时安装[手机厂商的 Windows USB 驱动](https://developer.android.com/studio/run/oem-usb)。 |
| unauthorized | 解锁手机并允许调试。没有弹窗时，在开发者选项撤销 USB 调试授权，重新插线授权。 |
| INSTALL_FAILED_UPDATE_INCOMPATIBLE | 不同电脑生成的调试签名可能不同。优先用原签名重新打包。卸载旧版会清除本地数据，只有确认能接受数据丢失后才手动卸载重装。 |
| INSTALL_FAILED_USER_RESTRICTED | 查看手机是否有待确认的安装提示或 USB 安装限制。受管理设备请联系管理员。 |
