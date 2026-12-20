# 空叶计算器

空叶计算器是一款离线科学计算器，支持 **Android 8.0 及以上版本**。你可以像在纸上那样输入分数、根式和积分，在同一张图上比较多条函数曲线，也可以代入坐标求解方程。

**[下载 1.0.10 APK](https://github.com/Mayleaves/KongyeCalculator/releases/download/v1.0.10/KongyeCalculator-1.0.10.apk)**　·　[全部版本](https://github.com/Mayleaves/KongyeCalculator/releases)　·　[更新日志](CHANGELOG.md)　·　[构建指南](docs/BUILD.md)

## 界面预览

<p align="center">
  <a href="docs/screenshots/calculator.png"><img src="docs/screenshots/calculator.png" width="245" alt="用大括号分组的三行算式，包含分数、根式、定积分和求和"></a>
  <a href="docs/screenshots/graph.png"><img src="docs/screenshots/graph.png" width="245" alt="深色模式下同一坐标系中的直线、抛物线和圆"></a>
  <a href="docs/screenshots/solver.png"><img src="docs/screenshots/solver.png" width="245" alt="代入 y = 0 求解二次方程，查看两个根的精确值和小数近似值"></a>
</p>

<p align="center">多行计算　·　函数绘图　·　方程求解</p>

<details>
<summary>查看更多截图（分数计算、单位换算与历史记录）</summary>

<p align="center">
  <a href="docs/screenshots/fraction.png"><img src="docs/screenshots/fraction.png" width="245" alt="分数与乘方混合计算，同时显示精确分数和小数"></a>
  <a href="docs/screenshots/units.png"><img src="docs/screenshots/units.png" width="245" alt="将半圈换算成 180 度，并查看对应的弧度值"></a>
  <a href="docs/screenshots/history.png"><img src="docs/screenshots/history.png" width="245" alt="历史记录保留多行算式的大括号和数学排版"></a>
</p>

</details>

## 主要功能

- **编辑算式**　点选分子、分母、指数或积分上下限直接修改。可以把多行算式放进同一组，分别查看结果。
- **连续计算**　输入下一个运算符时，屏幕保留当前小计。例如先算 `1 ÷ 3`，按等号后再乘 `3`，仍然得到 `1`。
- **绘图与求解**　从公式模板进入绘图或求解。可单独显示或隐藏每条曲线，拖动和双指缩放坐标系。求解时可选未知量，查看精确值和小数近似值。
- **复用结果**　暂存中间结果，或从历史记录中取回带排版的算式继续编辑。历史记录支持导出为文本。
- **自定义键盘和外观**　可调整键位与列数，切换浅色和深色主题。启动时点按任意位置即可跳过动画。
- **日常工具**　侧边栏提供分数计算、单位换算、日期计算、世界时间和亲戚称呼查询。

## 安装与更新

当前版本为 **1.0.10（build 44）**，包名为 `com.kongye.calculator`。从 [GitHub Releases](https://github.com/Mayleaves/KongyeCalculator/releases/latest) 下载 APK，按系统提示安装。已有用户可在「关于」中选择「检查更新」，使用同一签名的安装包覆盖升级。

计算可离线完成。历史记录、变量、自定义函数和设置保存在设备本地。重新启动时算式和暂存结果会清空。检查更新、查看更新历史及下载安装包时会连接 GitHub。

## 从源码构建

构建需要 JDK 17 或更新版本、Android SDK 37，并在本地 `local.properties` 中配置 SDK 路径（例如 `sdk.dir=D:/Program/Android/Sdk`）。

```bat
gradlew.bat :app:assembleDebug
gradlew.bat :app:assembleRelease
```

构建产物位于 `app/build/outputs/apk/`。详细的 Windows 构建环境配置、浏览器回归测试与 Android 真机测试说明请参阅 [docs/BUILD.md](docs/BUILD.md)。

## 项目结构

| 路径 | 说明 |
| --- | --- |
| `app/src/main/assets/calculator.html` | 离线计算界面、公式编辑器、绘图引擎与工具页主入口 |
| `app/src/main/java/com/kongye/calculator/` | Android WebView 容器、原生开屏动画、动态桌面图标、原生计算与更新下载模块 |
| `app/src/main/res/` | 明暗桌面图标、主题与原生资源 |
| `tests/` | 计算逻辑单元测试与 Chrome 浏览器自动化回归脚本 |
| `app/src/androidTest/` | Android 真机 / 模拟器 WebView 交互、绘图、启动与更新回归测试 |
| `docs/BUILD.md` | 构建、签名与自动化验证详细文档 |

## 第三方组件与致谢

- [Nerdamer](https://github.com/jiggzson/nerdamer) 2.1.0（Apache-2.0）：符号代数与方程求解引擎，许可随离线脚本保留。
- [relationship.js](https://github.com/mumuy/relationship) 1.2.9（MIT）：中文亲戚称呼计算库，许可随离线脚本保留。
- Latin Modern Math（GUST Font License）：数学公式字体，许可文件见 [app/src/main/assets/font-licenses/](app/src/main/assets/font-licenses/)。
