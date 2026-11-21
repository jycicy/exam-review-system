# 安卓学生端

这是用 Capacitor 8 把现有 Vue 3 学生端包进安卓工程后打出的 **debug 签名 APK**。只给毕设演示安装，不是应用商店版本，也没有上架。

包名：`edu.examreview.student`  
最低系统：Android 7.0（minSdk 24）  
目标系统：Android 16（targetSdk 36）  
签名：Android 调试证书（`assembleDebug` 自动生成的 debug keystore）

## 安装构建工具

除了前端的 Node.js 22，还需要 JDK 21 和 Android SDK（platform 36、build-tools 36）。

```bash
sudo apt-get install -y openjdk-21-jdk
export ANDROID_HOME=/opt/android-sdk
export PATH="$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$PATH"
sdkmanager "platform-tools" "platforms;android-36" "build-tools;36.0.0"
```

## 重复打出 APK

在仓库根目录：

```bash
bash scripts/build-android-apk.sh
```

脚本会先跑前端生产构建，再 `cap sync android`，然后 `./gradlew assembleDebug`。  
产物：

- `frontend/android/app/build/outputs/apk/debug/app-debug.apk`
- 仓库根目录也会复制一份 `exam-review-student-debug.apk`（已被 git 忽略）

手机上允许“安装未知来源应用”后，把这个 APK 拷进去安装。

## 连接服务器

App 里的网页跑在 `https://localhost`，接口地址要另外填写，并会保存在本机。

- 模拟器访问电脑上的服务：`http://10.0.2.2:43121`
- 真机和电脑在同一局域网：`http://电脑的局域网IP:43121`
- 已经部署了 HTTPS：`https://你的域名`

手机上的 `localhost` 或 `127.0.0.1` 指手机自己，不是开发电脑。填错时登录页和“我的”里会提示连不上，不会假装已经登录。

模型密钥只放在服务器环境变量里，App 不保存、也不询问模型密钥。

## 明文 HTTP

App 里的页面地址是 `https://localhost`。要再请求 `http://10.0.2.2` 或局域网 HTTP，WebView 必须允许混合内容，所以 `capacitor.config.ts` 里 `allowMixedContent` 为 true。

`src/main` 的网络安全配置默认禁止明文。  
`src/debug` 才允许 HTTP，因为演示 APK 就是 debug 包，要连模拟器和局域网。Android 的网络安全配置不能按网段放行，所以这份调试配置对任意主机允许 HTTP。  
`assembleRelease` 不会带上这份调试配置。本仓库没有提供发布签名，也不要把 debug 包当作正式包。正式环境应使用 HTTPS。

## 权限

- 网络：访问你填写的服务器。
- 相机：拍照录题。拒绝或取消后，可以改用相册或手工填写，不会伪造识别结果。
- 相册：读取你选中的图片。Android 13 起由系统照片选择器处理，取消选择不会报成识别失败。

图片会按宽度约 1600 像素压缩，并纠正方向。超过 5MB 会提示换一张。没有配置视觉模型时，上传后的解析会失败并说明未配置，题干仍需手工填写。

## 登录

登录成功后，访问令牌和刷新令牌写入系统 Preferences。完全退出 App 再打开，会用刷新令牌恢复登录。点退出会同时清掉内存和 Preferences 里的令牌。
