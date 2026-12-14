# 图片倒计时标注工具

一个用 Java Swing 编写的桌面工具，用于手工标注 PNG 图片里的 `mm:ss` 倒计时。每次确认都会把结果写入图片目录，关闭程序后可从上次的进度继续。项目也提供一个命令行工具，用于导出目录里的文件名。

## 编译和运行

需要 JDK 17 或更高版本。标注工具需要桌面图形环境。项目使用 Java 标准库，无需安装额外依赖。

在仓库根目录运行以下命令。

```sh
javac -encoding UTF-8 --release 17 -d out src/ImageLabelTool.java src/FileNameExtractor.java
java -cp out ImageLabelTool
```

也可以用 IntelliJ IDEA 打开仓库根目录，将项目 SDK 设为 JDK 17，然后运行 [ImageLabelTool.java](src/ImageLabelTool.java) 的 `main` 方法。

## 标注图片

1. 启动后选择图片目录。工具会按文件名排序，依次显示该目录首层的 PNG 图片，扩展名支持任意大小写。
2. 选择一种输入模式。

   | 模式 | 操作 |
   | --- | --- |
   | 正常模式 | 输入 `0158`，按回车保存为 `01:58` 并显示下一张。 |
   | 便捷模式 | 分别输入分钟 `01` 和秒数 `58`，在秒数框按回车保存。下一张会保留分钟并聚焦清空后的秒数框，直接输入 `57` 再回车即可。分钟变化时，修改分钟框。 |

3. 重新打开同一目录时，工具会读取已有的 `labels.csv`，按文件名跳过已标注的图片。图片目录需要有写入权限。保留 `labels.csv` 和原文件名即可续标。

`labels.csv` 使用 UTF-8 编码，包含 `filename` 和 `label` 两列。

```csv
filename,label
timer_001.png,01:58
timer_002.png,01:57
```

## 导出文件名

编译后运行以下命令，按提示输入目标目录的绝对路径。

```sh
java -cp out FileNameExtractor
```

工具会按名称排序导出该目录首层的文件，生成 UTF-8 编码的 `file_list.csv`。CSV 只有 `filename` 一列。每次运行都会重新生成这个文件，并在扫描时跳过旧的 `file_list.csv`。
