# Engineering platform

Local-first, offline-by-default foundations for the separate engineering
platform. This is not yet a complete multi-agent system.

## Status

Phase A discovery was reported separately. Phase B remains in progress. A
provider interface, registry, Ollama native adapter, disabled-by-default
OpenAI-compatible adapter, and typed routing policy are implemented. Cloud
requests require an enabled provider and explicit per-request consent; routing
also requires hybrid mode and explicit per-task consent. Local models are
preferred. Model capabilities, context limits and availability must be supplied
from verified configuration or discovery, not inferred from a model name.
The `runtime.generate` function connects routing to the two built-in providers
and rejects mismatched locality; it is not an autonomous orchestration pipeline.

No automatic model downloads, paid calls, GitHub writes, repository edits or
cloud fallback are performed by the router. This project is separate from the
Iranian Plate Reader repository.

The Ollama adapter connects only to HTTP loopback and does not use HTTP proxy
environment variables. A loopback endpoint alone does **not** prove that an
Ollama server or configured model will not relay requests remotely; verify the
server and model configuration before supplying private data. API keys are
looked up from an environment variable only when an explicitly enabled cloud
request is made. Neither cloud provider nor actual model generation has been
tested against a real endpoint. No streaming, retries, cost tracking, workload
scheduling or full model capability discovery is implemented yet.

## Discover Ollama models

```powershell
$env:PYTHONPATH = 'src'
.\.venv\Scripts\python.exe -m engineering_platform
```

`--ollama-url` and `--timeout` configure the loopback endpoint and timeout.
The command calls the version and installed-model endpoints only; it does not
load models, run inference or pull weights.

The adapter exposes `health()`, `list_models()` and `generate()`. Its HTTP
transport is replaceable so failure and permission handling can be tested
without an external service. The router filters models by task type, declared
capabilities, context size, availability and cloud consent before selecting one.
This separation is the adapter pattern: provider-specific request formats stay
outside the routing policy.

On the development machine, the discovery command successfully contacted the
local service and listed `qwen3-embedding:0.6b` and `qwen2.5-coder:1.5b`.
This verifies discovery only: it is not evidence that inference succeeds or
that either model is suitable for a task.

## Agent foundation

`AgentFramework` applies per-role task, capability, timeout, input and output
policies before invoking an injected asynchronous inference interface.
`OllamaAsyncInference` implements that interface for loopback Ollama using the
pinned `httpx` dependency. Tests show that two independent calls can overlap
against a mock transport and that timeouts and provider failures are reported
without recording prompts. Outputs are explicitly marked `NOT_VERIFIED`: a
generated answer is not an independent review or a passed engineering task.
The async adapter rejects known cloud model suffixes, but an Ollama alias or
server can still forward requests remotely; verify its configuration before
using private inputs. Cancelling a request closes the client but does not prove
the server stopped inference. Tool permissions are declarations only; no tool
executor or enforcement boundary exists yet.

## Test

From this directory in PowerShell, with Python 3.13:

```powershell
python -m venv .venv
.\.venv\Scripts\python.exe -m pip install -r requirements.txt
$env:PYTHONPATH = 'src'
.\.venv\Scripts\python.exe -m unittest discover -s tests -v
```

Tests use mocks or loopback fixtures, not real provider credentials. The basic
diagnostic event helper accepts only predefined event types and UUIDs; it is
not yet a complete audit trail.

## Local generation

```powershell
$env:PYTHONPATH = 'src'
.\.venv\Scripts\python.exe -m engineering_platform --generate "Summarize the task" --model qwen2.5-coder:1.5b --timeout 60
```

This is a loopback Ollama call only. It does not grant cloud access, execute
tools, edit files or mark the generated text as reviewed.

## Safe execution and worktree foundations

`execution.py` provides allowlisted subprocess execution, explicit human approval
decisions and isolated Git worktree creation/removal. Subprocesses use
`shell=False`, bounded timeouts and a configured working root. Approval is
deny-by-default and is not inferred from a model response. These foundations do
not yet provide a complete autonomous worker, test gate or independent reviewer.

## Read-only dashboard

```powershell
$env:PYTHONPATH = 'src'
.\.venv\Scripts\python.exe -m engineering_platform --dashboard --port 8765
```

Open `http://127.0.0.1:8765/` and use Ctrl+C to stop the server. It binds only
to IPv4 loopback, rejects foreign Host/Origin headers, and exposes no write
controls. Its default snapshot is explicitly unknown/unavailable, not a claim
that a project has no work. Embedding applications can supply an aggregated
`DashboardState` snapshot; task IDs and prompts are not exposed. The CLI does
not yet connect to a task graph or refresh its initial snapshot automatically.
Anyone with local access can read the dashboard while it runs, and it is not an
authentication or security boundary.

## Task graph foundation

`TaskGraph` stores task IDs, dependencies, statuses and failure categories in
SQLite, and schedules explicitly registered async handlers with a concurrency
limit. Interrupted running tasks are marked interrupted on reopen rather than
retried automatically; dependent tasks remain blocked. An advisory sidecar
lock prevents competing instances of this implementation from owning the same
file-backed database. The Windows lock is tested; POSIX locking is unverified.
Do not delete or replace the lock file while the graph is open. Do not put
sensitive data in task or handler IDs: IDs are stored as supplied.
The lock is advisory and only coordinates cooperating `TaskGraph` instances;
it does not defend against unrelated programs modifying the SQLite database.

`AgentTask` binds an agent invocation to a task-graph handler. Agent failures
fail the task and block its dependents; successful but unverified output stays
in memory only. `SUCCEEDED` means the registered handler returned without an
exception; it does not mean an engineering task was independently reviewed or
accepted. There is no automatic acceptance gate, retry policy, task timeout,
worker heartbeat or durable handler result. Unavailable features
also include terminal execution, Git isolation, project memory and dashboard
controls or automatic monitoring.
Do not use this as a security boundary for untrusted workloads.

## Read-only repository inspection

`Repository(root)` can list immediate files and read bounded UTF-8 files within
an explicitly selected root. It rejects traversal, detected symlinks, common
credential names, and database/binary files. Errors omit requested paths.
Inspection of the Android repository's README was verified locally without
writing to that repository.

The filename restrictions are heuristics, **not secret detection**: sensitive
content can appear under any name. Path checks are not race-free against a
process concurrently modifying the tree, especially on Windows. Do not expose
this API to untrusted agents or use it to authorize cloud data sharing. No
repository data is automatically sent to a provider. The symlink test was
skipped on the current Windows environment because link creation was unavailable.
