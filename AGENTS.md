# 项目协作规则

本文件为 AI 助手在本仓库工作时的强制约定，优先级高于默认行为。

## 〇、交流语言

- **一律使用中文回答用户**，包括进度更新、总结与提问。

## 一、查看与测试一律使用用户外部浏览器

- **任何需要查看或测试的场景，一律打开用户自己的外部浏览器**（独立安装的 Chrome 或 Edge）进行，不要用其他方式代替，也不要只凭读代码推断就交付。
- 已验证可行的打开方式：用 Node `spawn` 本机 `C:\Program Files\Google\Chrome\Application\chrome.exe`，带 `--remote-debugging-port=<端口>` 和独立 `--user-data-dir`，再通过 Node 内置 WebSocket 走 CDP——`Runtime.evaluate` 读 DOM 数值、`Emulation.setDeviceMetricsOverride` 模拟浏览器缩放、`Runtime.exceptionThrown` / `Log.entryAdded` 收集报错。用完关闭进程并删除临时 profile 目录。
- **禁止**使用 IDE 内置浏览器，包括 Qoder/Electron 内置预览，以及 Browser 子代理默认使用的 IDE 内置浏览器（UA 形如 `QoderCNIDE/... Electron/...`，实测视口仅 959×470）。内置浏览器视口受限、与用户实际浏览器不一致，据此得出的结论不可信。`browser-use` MCP 属于此类，不要用。
- 优先用 JS 读取 DOM 数值（getBoundingClientRect、getComputedStyle）和控制台输出做判断，而不是靠看图。

## 二、截图

- **禁止生成任何截图**，包括保存到系统临时目录的截图。需要视觉判断时改用 DOM 数值，或直接请用户确认。
- 常规验证只做轻量功能确认：语法/构建检查、接口请求测试、命令行输出核对，确认无误即可交付。
- 若仓库或临时目录中残留本会话产生的验证截图，直接删除。
- 例外情况：用户明确要求查看截图。

## 三、执行授权

- 用户已授予最高权限（2026-12-15）：改动**无需事先询问，直接执行**，包括修改代码/配置、重启服务、操作本机虚拟机（qemu monitor、端口转发）等。
- 仍需注意风险与可回滚性：执行破坏性操作（删数据、force push 等）前自行确认有更安全的替代方案，操作后如实汇报。

## 四、区块链环境（本机实测拓扑）

- 两条 FISCO BCOS 链跑在 QEMU 虚拟机里：`qkl` = 联盟链，`qkl2` = 私有链；启动脚本 `/vm/bin/qemu-run.sh`（第 9 个参数为宿主机→guest 20200 的链端口转发）。
- 宿主机端口：`5000`/`5003` 是两台虚拟机里 **WeBASE 管理台的 HTTP 页面，不是节点 channel**；私有链 channel = `127.0.0.1:20200`，联盟链 channel = `127.0.0.1:20201`。两台虚拟机由 systemd 服务 `qemu-qkl.service` / `qemu-qkl2.service` 管理（已 enable 开机自启），链端口转发已写入各自 unit 的 ExecStart 第 9 个参数，重启不丢失。
- 后端证书在 `defectDetection/src/main/resources/chain/{private-chain,consortium-chain}/conf`，与两台虚拟机内节点 CA 匹配，TLS 验证已通过。
- 连接状态自查接口：`GET http://127.0.0.1:8081/api/chain/status`。

## 五、构建与运行

- Maven 后端工程位于 `defectDetection/`，这是仓库中唯一包含 `pom.xml` 的目录。
- `mvn spring-boot:run` **必须在 `defectDetection/` 目录下执行**，或使用 `mvn -f defectDetection/pom.xml spring-boot:run`。在工作区根目录执行会因缺少 `pom.xml` 报 `No plugin found for prefix 'spring-boot'`。
- 本地仓库可能缺少 `spring-boot-starter-parent` 等依赖，首次构建需联网下载，**不要加 `-o` 离线参数**。
- `qkl/` 是 Gradle 工程，不要在其中执行 Maven 命令。
- 后端端口 8081；前端 `web/detection` 开发端口 8082，`/api` 代理到 8081。
