"""Read-only local Ollama discovery."""

import argparse
import json
import sys
import asyncio
from pathlib import Path

from .providers import OllamaProvider, ProviderError
from .async_inference import OllamaAsyncInference
from .router import Model


def main() -> int:
    parser = argparse.ArgumentParser(description="Local engineering platform utilities")
    parser.add_argument("--ollama-url", default="http://127.0.0.1:11434")
    parser.add_argument("--timeout", type=float, default=5.0)
    parser.add_argument("--dashboard", action="store_true", help="Run the read-only local dashboard")
    parser.add_argument("--port", type=int, default=8765)
    parser.add_argument("--generate", metavar="PROMPT", help="Generate with one explicitly selected local Ollama model")
    parser.add_argument("--model", help="Ollama model name for --generate")
    parser.add_argument("--approval-state", default=str(Path.cwd() / ".engineering-approval.json"))
    subparsers = parser.add_subparsers(dest="command")
    approve_parser = subparsers.add_parser("approve")
    approve_parser.add_argument("--task-id", required=True)
    approve_parser.add_argument("--note", default="")
    reject_parser = subparsers.add_parser("reject")
    reject_parser.add_argument("--task-id", required=True)
    reject_parser.add_argument("--reason", default="")
    status_parser = subparsers.add_parser("status")
    status_parser.add_argument("--task-id", required=True)
    args = parser.parse_args()
    if args.command in {"approve", "reject", "status"}:
        from .approval import ApprovalWorkflow, ApprovalError

        workflow = ApprovalWorkflow(args.approval_state)
        try:
            if args.command == "status":
                record = workflow.status(args.task_id)
            elif args.command == "approve":
                record = workflow.approve(args.task_id, args.note)
            else:
                record = workflow.reject(args.task_id, args.reason)
        except ApprovalError as error:
            print(str(error), file=sys.stderr)
            return 1
        print(json.dumps({
            "task_id": record.task_id,
            "state": record.state.value,
            "identity": record.identity,
            "note": record.note,
            "reason": record.reason,
        }, ensure_ascii=False))
        return 0
    if args.generate is not None:
        if not args.model:
            print("Model is required with --generate", file=sys.stderr)
            return 1
        model = Model(
            "ollama",
            args.model,
            True,
            True,
            4096,
            frozenset({"text"}),
            frozenset({"coding"}),
        )
        adapter = OllamaAsyncInference(args.ollama_url, timeout_seconds=args.timeout)

        async def run_generation() -> str:
            return await adapter.infer(
                prompt=args.generate,
                system_prompt="You are a local engineering assistant. Do not claim review or tests without evidence.",
                model=model,
                allowed_tools=frozenset(),
                allow_cloud=False,
            )

        try:
            output = asyncio.run(run_generation())
        except Exception as error:
            print(f"Local generation failed: {type(error).__name__}", file=sys.stderr)
            return 1
        sys.stdout.write(output)
        sys.stdout.flush()
        return 0
    if args.dashboard:
        from .dashboard import DashboardState, create_dashboard

        try:
            server = create_dashboard(DashboardState(), port=args.port)
        except (ValueError, OSError):
            print("Dashboard could not bind to loopback", file=sys.stderr)
            return 1
        try:
            print(f"Dashboard: http://127.0.0.1:{server.server_address[1]}", flush=True)
            server.serve_forever()
        except KeyboardInterrupt:
            pass
        finally:
            server.server_close()
        return 0
    try:
        provider = OllamaProvider(args.ollama_url, timeout=args.timeout)
        provider.health()
        models = provider.list_models()
    except ProviderError as error:
        print(f"Ollama discovery failed: {error}", file=sys.stderr)
        return 1
    print(json.dumps({"available": True, "models": models}, ensure_ascii=False))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
