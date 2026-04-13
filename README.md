# Action-Oriented Agent — AI Dev Automation

An AI-powered agent that takes natural language instructions and executes real developer actions — Git operations, project scaffolding, and shell commands — on your local machine.

Built with **Spring Boot**, **GPT-o4-mini**, and **Java 21**.

---

## How it works

```
Your instruction (plain English)
        │
        ▼
POST /api/agent/run ──► GPT-o4-mini (tool selection) ──► ToolDispatcher
                              ▲                                  │
                              │                                  ▼
                     "here are the results"         git_init / git_commit
                                                    create_project
                                                    run_shell_command
                                                          │
                                                          ▼
                                                    ProcessRunner (OS)
                                                          │
                                                          ▼
                                               Final plain-English summary
```

---

## Prerequisites

| Tool | Version | Notes |
|------|---------|-------|
| Java | 21+ | `brew install openjdk@21` |
| Git | any | `brew install git` |
| OpenAI API key | — | [platform.openai.com](https://platform.openai.com) |

**Optional** — only required if you use those tools:

| Tool | Install |
|------|---------|
| Rust / Cargo | `curl https://sh.rustup.rs -sSf \| sh` |
| Flutter | [flutter.dev/docs/get-started/install](https://flutter.dev/docs/get-started/install) |

---

## Setup

**1. Set your API key**

```bash
export OPENAI_API_KEY=sk-proj-...
```

**2. Activate Java 21 (macOS)**

```bash
export JAVA_HOME=$(brew --prefix openjdk@21)
export PATH="$JAVA_HOME/bin:$PATH"
```

**3. Build**

```bash
./gradlew build -x test
```

**4. Run**

```bash
./gradlew bootRun
```

Server starts on `http://localhost:8080`.

---

## API

### `POST /api/agent/run`

Sends a natural language instruction to the agent. The agent selects and executes the appropriate tools, then returns a plain-English summary.

```bash
curl -s -X POST http://localhost:8080/api/agent/run \
  -H "Content-Type: application/json" \
  -d '{"input": "Initialize a git repo at /tmp/my-project and make the first commit"}' \
  | jq .
```

**Request body**

| Field | Type | Required | Description |
|-------|------|----------|-------------|
| `input` | string | yes | Natural language instruction |
| `workingDir` | string | no | Working directory for tools (default: `/tmp/agent-workspace`) |

**Response**

```json
{
  "finalResponse": "Done! I initialized a git repo at /tmp/my-project and created the first commit.",
  "toolExecutions": [
    {
      "toolName": "git_init",
      "arguments": "{\"path\":\"/tmp/my-project\"}",
      "success": true,
      "output": "Git repository initialised at /tmp/my-project\nInitialized empty Git repository..."
    },
    {
      "toolName": "git_commit",
      "arguments": "{\"path\":\"/tmp/my-project\",\"message\":\"Initial commit\"}",
      "success": true,
      "output": "Commit created at /tmp/my-project\n[main (root-commit) a1b2c3d] Initial commit"
    }
  ],
  "totalTokensUsed": 512
}
```

| Field | Description |
|-------|-------------|
| `finalResponse` | AI summary of what was done |
| `toolExecutions` | Ordered log of every tool call and its output |
| `totalTokensUsed` | OpenAI tokens consumed (affects billing) |

---

### `GET /api/agent/health`

```bash
curl http://localhost:8080/api/agent/health
```

**Response** — `OK`

---

## Example session

```bash
# 1. Init a repo and commit
curl -s -X POST http://localhost:8080/api/agent/run \
  -H "Content-Type: application/json" \
  -d '{"input": "Initialize a git repository at /tmp/my-project and make an initial commit"}'
# → { "finalResponse": "Done! Initialized git at /tmp/my-project and created first commit.", ... }

# 2. Create a Rust project
curl -s -X POST http://localhost:8080/api/agent/run \
  -H "Content-Type: application/json" \
  -d '{"input": "Create a new Rust project called hello-world in /tmp"}'
# → { "finalResponse": "Project 'hello-world' created at /tmp/hello-world using cargo.", ... }

# 3. Use a custom working directory
curl -s -X POST http://localhost:8080/api/agent/run \
  -H "Content-Type: application/json" \
  -d '{"input": "List all files then create a README", "workingDir": "/tmp/my-project"}'
# → { "finalResponse": "Listed files and created README.md in /tmp/my-project.", ... }
```

---

## Configuration

Key settings in `src/main/resources/application.yml`:

| Property | Default | Notes |
|----------|---------|-------|
| `openai.model` | `o4-mini` | Chat model |
| `openai.timeout-seconds` | `60` | Max wait for AI response |
| `agent.default-working-dir` | `/tmp/agent-workspace` | Fallback directory for all tools |
| `agent.max-tool-iterations` | `5` | Max tool-call rounds per request |
| `agent.process-timeout-seconds` | `30` | Max time for each OS command |

---

## Available tools

The AI selects tools automatically based on your instruction. You never call them directly.

| Tool | What it does |
|------|-------------|
| `git_init` | Creates a new Git repository; makes the directory if it doesn't exist |
| `git_commit` | Runs `git add -A` then commits with the given message |
| `create_project` | Scaffolds a project via `cargo new` / `gradle init` / `flutter create` |
| `run_shell_command` | Executes any shell command via `/bin/sh -c` |

---

## Adding a new tool

1. Create a class in `src/main/java/com/agent/tools/` that implements `AgentTool`
2. Annotate it with `@Component`

The dispatcher auto-discovers it — no other files need to change.

```java
@Component
@RequiredArgsConstructor
public class MyNewTool implements AgentTool {

    @Override
    public String name() { return "my_tool"; }

    @Override
    public ToolDefinition definition() {
        return ToolDefinition.ofFunction(FunctionDefinition.builder()
                .name(name())
                .description("What this tool does")
                .parameters(Map.of(
                        "type", "object",
                        "properties", Map.of("param1", Map.of("type", "string")),
                        "required", List.of("param1")
                ))
                .build());
    }

    @Override
    public String execute(String jsonArguments, String workingDir) {
        // parse jsonArguments, do your work, return a result string
        return "Done!";
    }
}
```

---

## Troubleshooting

**`401 Unauthorized` from OpenAI**
Check your key: `echo $OPENAI_API_KEY`. If blank, re-run `export OPENAI_API_KEY=sk-...`.

**`java: command not found`**
Java is not on your PATH. Re-run the `export JAVA_HOME` and `export PATH` commands from Setup, or add them to `~/.zshrc`.

**`git: command not found` in tool output**
Run `brew install git`, then restart the server.

**`cargo: command not found`**
Install Rust: `curl https://sh.rustup.rs -sSf | sh`, then open a new terminal.

**`nothing to commit` on git_commit**
The directory has no files to stage. Ask the agent to create a file first, then commit.

**Port 8080 already in use**
Change the port in `application.yml`:
```yaml
server:
  port: 9090
```

**Build fails: `Could not set unknown property 'sourceCompatibility'`**
Gradle is too new for the old syntax. The current `build.gradle` already uses the Java Toolchain API — pull the latest code.
