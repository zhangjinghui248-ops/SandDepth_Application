# Sand Depth

铺砂法路面构造深度计算工具（Android）。

## 功能

- 拍照或从相册选择砂面照片
- 手动拖动四角进行透视校正
- 自动识别白色/灰色标定框内部角点
- 支持三种砂面分割算法：
  - HSV 饱和度 + Otsu
  - Lab 黄度通道 + Otsu
  - 饱和度 + 黄度综合评分
- 输出砂面面积与 MTD 构造深度
- 查看并保存原图、特征通道、掩膜和轮廓结果图
- 支持中文 / English 界面切换

## 技术信息

- App ID：`com.sand_depth.application`
- minSdk：34（Android 14）
- targetSdk：37
- 开发语言：Kotlin + Jetpack Compose

## 构建

使用 Android Studio 打开项目，或在命令行执行：

```powershell
.\gradlew.bat assembleDebug
```

Debug APK 输出到：

```text
app/build/outputs/apk/debug/app-debug.apk
```

Release APK 输出到：

```text
app/build/outputs/apk/release/app-release.apk
```

