# CheatCodeApp

双击反引号（`` ` ``）进入作弊模式，输入触发码后执行对应动作（贴文本 / 打开网址 / 打开文件 / 执行命令 / 调用已注册的 Java 函数）。规则在 `%APPDATA%\CheatCodeApp\config.properties` 中配置，保存后自动热加载。

## 构建

```powershell
mvn package
```

产物为 `target\CheatCodeApp.jar`（已包含 JNA、jnativehook 等依赖的 fat jar）。

## 启动命令

```powershell
javaw -Dfile.encoding=UTF-8 -Xms64m -Xmx256m -jar target\CheatCodeApp.jar
```

- 用 `javaw.exe` 启动不会带控制台窗口；需要看控制台输出时改用 `java.exe`。
- 工作目录建议设为项目根目录，日志与配置统一落在 `%APPDATA%\CheatCodeApp`。

## 启动参数说明

| 参数 | 作用 |
| --- | --- |
| `-Dfile.encoding=UTF-8` | 固定 JVM 默认编码，保证日志和中文输出不乱码 |
| `-Xms64m` | 初始堆大小。默认初始堆是物理内存的 1/64（本机 32 GB 内存时约 512 MB），显式指定可避免启动即提交大块内存 |
| `-Xmx256m` | 最大堆。程序实际堆占用约 13 MB，256 MB 上限足够，同时避免堆无限增长 |

内存对比（空闲状态实测）：

| 指标 | 默认参数 | 上述参数 |
| --- | --- | --- |
| JVM 堆已提交 | 504 MB | 64 MB |
| 提交私有内存 | 631 MB | 182 MB |
| 工作集 | 121 MB | 107 MB |
| 空闲 CPU | 0% | 0% |

## 注意事项

- 程序为单实例：重复启动只会唤起已运行实例的主窗口。
- 在 IDE 中直接运行时不会读取上面的启动参数，需要在运行配置的 VM options 里手动加上 `-Xms64m -Xmx256m`。
- 托盘菜单“退出”为唯一退出方式；关闭主窗口只是隐藏到托盘。
