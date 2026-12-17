# mini-claude-code

一个用 Java 和 Spring AI 构建的命令行编程助手。项目围绕一个问题展开：模型提出工具调用后，程序如何执行工具、把结果写回会话，并让模型继续回答？

## 启动交互会话

在项目根目录填写 `.env`。首次克隆后，如果文件不存在，可复制 [`.env.example`](.env.example) 并重命名为 `.env`。Git 已忽略 `.env`。

以项目根目录为工作目录运行主类 `xyz.power.MccApplication`。程序启动时读取配置，同名系统环境变量优先于文件中的值。修改后需重启程序。

| 环境变量 | 值 |
| --- | --- |
| `OPENAI_API_KEY` | 你的 OpenAI API 密钥，请勿提交到仓库 |
| `OPENAI_MODEL` | 你的账号可用的模型 ID |
| `OPENAI_BASE_URL` | 可选，留空使用默认地址。填写受信任的服务商提供的 API 基础地址，例如 `https://api.openai.com/v1`，无需追加 `/chat/completions` |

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

[build.gradle](build.gradle) 中的 `springAiVersion` 统一指定 Spring AI BOM 版本（当前为 `2.0.2`）。项目已声明 `spring-ai-openai` 依赖，版本由 BOM 管理。

## 一轮对话如何处理

从 [AgentLoop.run](src/main/java/xyz/power/agent/AgentLoop.java) 开始阅读。每轮任务最多执行 20 步，上限由 [MccConfig](src/main/java/xyz/power/config/MccConfig.java) 定义。

1. **组装上下文**。循环把会话交给 [ContextAssembler](src/main/java/xyz/power/context/ContextAssembler.java)。目前它返回空列表，后续将加入系统提示词和会话历史。
2. **请求模型**。循环将消息和已注册的工具传给 [ModelClient](src/main/java/xyz/power/model/ModelClient.java)，再把助手回复写入 [Session](src/main/java/xyz/power/session/Session.java)。
3. **处理回复**。如果模型没有请求工具，循环将最终文本交给渲染器并结束。工具分支尚待实现，计划依次检查执行前钩子、调用工具、将结果写回会话，再进入下一步。

## 源码导航

主代码位于 [src/main/java/xyz/power](src/main/java/xyz/power)，测试目录为 `src/test/java/xyz/power`。

| 包 | 职责 | 主要类或接口 |
| --- | --- | --- |
| `cli` | 交互循环、斜杠命令和终端输出 | `Repl`、`SlashCommand`、`Renderer` |
| `agent` | 控制每轮任务的执行和退出 | `AgentLoop` |
| `context` | 按阶段组装系统提示词和历史消息 | `ContextAssembler`、`AssemblyStage` |
| `model` | 调用模型并转换工具定义 | `ModelClient`、`ToolsConverter` |
| `tool` | 定义、注册和查找工具 | `Tool`、`ToolRegistry`、`ToolResult` |
| `tool.builtin` | 读取文件、搜索内容、匹配路径（待实现） | `ReadTool`、`GrepTool`、`GlobTool` |
| `tool.hook` | 工具执行前的检查 | `PreExecuteHook`、`HookChain` |
| `session`、`persistence` | 管理会话历史，预留持久化支持 | `Session`、`SessionStore` |
| `config` | 定义配置项，预留配置文件加载入口 | `MccConfig`、`ConfigLoader` |
