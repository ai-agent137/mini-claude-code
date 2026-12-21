# mini-claude-code

一个用 Java 17、Spring AI 和 JLine 构建的命令行编程助手。项目实现了“模型决策 → 工具执行 → 结果回填 → 继续推理”的 Agent 循环，可以读取、检索和修改本地文件。

## 启动交互会话

在项目根目录填写 `.env`。首次克隆后，如果文件不存在，可复制 [`.env.example`](.env.example) 并重命名为 `.env`。Git 已忽略 `.env`。

以项目根目录为工作目录运行：

```bash
 .\gradlew.bat run --console=plain -q
```

Windows PowerShell 下使用 `.\gradlew.bat run`，也可以直接运行主类 `xyz.power.MccApplication`。程序启动时读取配置，当前实现是 `.env` 中的键优先于同名系统环境变量（`.env` 里写了空值也会覆盖环境变量）；修改配置后需重启程序。缺少 `OPENAI_API_KEY` 或 `OPENAI_MODEL` 时程序直接退出。进入 `>` 提示符后即可输入需求，按 Ctrl-C 或 Ctrl-D 退出会话。

| 环境变量 | 值 |
| --- | --- |
| `OPENAI_API_KEY` | 必填，你的 OpenAI API 密钥，请勿提交到仓库 |
| `OPENAI_MODEL` | 必填，你的账号可用的模型 ID |
| `OPENAI_BASE_URL` | 可选，留空使用默认地址。填写受信任的服务商提供的 API 基础地址，例如 `https://api.openai.com/v1`，无需追加 `/chat/completions` |

`ConfigLoader` 目前只解析以上三个键；`MccConfig` 中的 `sandbox`、`bashTimeoutMs` 取内置默认值（沙箱开启、超时 120000 毫秒），暂不支持从 `.env` 配置。

设置 `NO_COLOR` 环境变量可关闭终端彩色输出。

## 内置工具

| 工具 | 功能 |
| --- | --- |
| `Read` | 按行读取文本文件，支持 `offset` 和 `limit`，默认最多读取 2000 行；拒绝读取目录、常见二进制文件和超过 10 MiB 的文件 |
| `Grep` | 使用正则表达式检索内容，支持 glob 过滤、忽略大小写及三种输出模式；优先调用 `rg`，不可用时使用 Java 实现 |
| `Glob` | 按 glob 模式查找文件，跳过常见构建和依赖目录，按修改时间倒序返回，最多显示 200 个结果 |
| `Edit` | 对已有文件进行精确字符串替换，支持唯一匹配校验和 `replace_all` |
| `Write` | 新建文件或整体覆盖已有文件，父目录不存在时自动创建 |
| `Base` | 在 shell 中执行一条命令并返回合并后的输出（stderr 并入 stdout）；工作目录在命令间保持，shell 变量等状态不保持；`timeout` 默认 2 分钟、上限 10 分钟；输出超过 30,000 字符截断；退出码非 0 作为错误结果回填 |

`Read`、`Edit` 和 `Write` 要求使用绝对路径。修改或覆盖已有文件前，必须在当前会话中先用 `Read` 读取该文件；读取状态由 `WorkspaceState` 记录。

`Base` 涉及两道防护，都在 [tool/base](src/main/java/xyz/power/tool/base) 下：

- **沙箱**（`Sandbox`）：默认开启。macOS 检测到 `sandbox-exec` 时用 seatbelt（默认放行、禁止一切写入，只放开项目目录和 `/tmp`）；Linux 检测到 `bwrap` 时用 bubblewrap（根只读、项目目录可写）；其余情况（含 Windows）降级为直接执行，并在首次使用时打印一次警告。命令解释器 Windows 为 `cmd.exe /c`，其他平台为 `/bin/sh -c`。
- **危险命令护栏**（`CommandGuard`）：正则拦截 `rm -rf /`、`rm -rf ~`、`sudo`、fork 炸弹、`mkfs`、`dd of=/dev/`、关机重启、`curl|sh` 等。它只是防呆，不是安全边界。

长输出会被截断（`CommandRunner` 保留前 30,000 字符）；执行时以 100ms 间隔轮询，同时响应超时和取消信号，命中后强制终止子进程。

**注意：** 工具会直接操作本机文件系统。当前入口 `MccApplication` 注册的是空 `HookChain`，没有人工确认环节；沙箱在 Windows 上不生效，护栏也仅按正则拦截少量命令。请确认工作目录并备份重要文件。

## 构建项目

准备 JDK 17，进入项目根目录执行以下命令。仓库自带 Gradle 8.10 Wrapper，首次构建需要联网下载 Gradle 和依赖。

```bash
./gradlew build
```

Windows PowerShell 下使用 `.\gradlew.bat build`。构建成功后可在 `build/libs/` 查看 JAR。当前构建无需配置模型 API Key。

| 命令 | 用途 |
| --- | --- |
| `./gradlew compileJava` | 只编译主代码 |
| `./gradlew dependencies --configuration compileClasspath` | 查看编译依赖及实际解析的版本 |
| `./gradlew test` | 运行单元测试，目前尚无测试用例 |

[build.gradle](build.gradle) 中的 `springAiVersion` 统一指定 Spring AI BOM 版本（当前为 `2.0.2`）。项目已声明 `spring-ai-openai` 依赖，版本由 BOM 管理；终端交互使用 JLine 3.26.3。

## 一轮对话如何处理

从 [AgentLoop.run](src/main/java/xyz/power/agent/AgentLoop.java) 开始阅读。每轮任务最多执行 40 步，上限由 [MccConfig](src/main/java/xyz/power/config/MccConfig.java) 定义。

1. **组装上下文**。[ContextAssembler](src/main/java/xyz/power/context/ContextAssembler.java) 依次执行装配阶段；当前由 `SystemPromptStage` 添加系统提示词，再由 `HistoryStage` 添加完整会话历史。工具上下文（工作目录、读取状态、待办清单、取消令牌等）另由 [ToolContext](src/main/java/xyz/power/tool/ToolContext.java) 传入工具。
2. **请求模型**。循环将消息和已注册的工具传给 [ModelClient](src/main/java/xyz/power/model/ModelClient.java)，再把助手回复写入 [Session](src/main/java/xyz/power/session/Session.java)。
3. **渲染思维链**。若助手消息的 metadata 里带有 `SessionStore.REASONING_CONTENT`（`reasoningContent`），先渲染模型的思考内容。
4. **处理最终回复**。如果模型没有请求工具，循环渲染最终文本并结束本轮任务。
5. **执行工具调用**。本批调用交给 [ToolScheduler](src/main/java/xyz/power/agent/ToolScheduler.java) 调度：连续的可并行工具（`isConcurrencySafe()`，当前为 `Read`、`Grep`、`Glob`）成批提交线程池并发执行，其余（`Edit`、`Write`、`Base`）串行执行。每个调用依次查注册表、跑前置钩子、执行并捕获异常；未知工具、钩子拒绝及执行异常都转成错误结果反馈给模型。
6. **回填与渲染**。逐个渲染调用和结果（`⏺` / `⎿`，结果只显示前 6 行），并转换为 `ToolResponseMessage` 写回会话；`TodoWrite` 成功时会额外把清单渲染给人看。取消令牌（`CancelToken`）在派发前有检查点，已取消则剩余调用填成"未执行"结果，保证历史合法。
7. **继续推理**。处理完本批工具调用后重新组装上下文并请求模型，直到模型不再调用工具或达到最大步数上限（提示"已达到最大步数"）。

## 源码导航

主代码位于 [src/main/java/xyz/power](src/main/java/xyz/power)，测试目录为 `src/test/java/xyz/power`。

| 包 | 职责 | 主要类或接口 |
| --- | --- | --- |
| `cli` | JLine 交互循环、斜杠命令分发和终端输出 | `Repl`、`SlashCommand`、`Renderer` |
| `agent` | 控制模型请求、工具执行和循环退出 | `AgentLoop` |
| `context` | 按阶段组装系统提示词和历史消息 | `ContextAssembler`、`SystemPromptStage`、`HistoryStage` |
| `model` | 调用模型并转换工具定义 | `ModelClient`、`ToolsConverter` |
| `tool` | 定义、注册和查找工具，解析调用参数 | `Tool`、`ToolRegistry`、`ToolResult`、`ToolCallHelper` |
| `tool.builtin` | 读取、检索、查找、编辑和写入文件 | `ReadTool`、`GrepTool`、`GlobTool`、`EditTool`、`WriteTool` |
| `tool.hook` | 工具执行前的放行或拒绝检查 | `PreExecuteHook`、`HookChain` |
| `session` | 管理会话历史、工作目录和文件读取状态 | `Session`、`WorkspaceState` |
| `persistence` | 定义模型思考内容的消息元数据键 | `SessionStore` |
| `config` | 加载 `.env` 与系统环境变量，定义执行步数上限 | `MccConfig`、`ConfigLoader` |
