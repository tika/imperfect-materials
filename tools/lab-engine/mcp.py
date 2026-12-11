#!/usr/bin/env python3
"""Stdio MCP wrapper for the Lab engine; start the engine separately."""

import json
import sys

sys.dont_write_bytecode = True
from lab import LabError, call
import pool
from render_frame import FRAME_PROPERTIES, FRAME_REQUIRED, FrameError, frame as capture_frame


def tool(name, description, properties=None, required=()):
    return {"name": f"lab_{name}", "description": description, "inputSchema": {
        "type": "object", "properties": properties or {}, "required": list(required),
        "additionalProperties": False,
    }}


STRING = {"type": "string", "minLength": 1}
INTEGER = {"type": "integer"}
BOOL = {"type": "boolean"}
TICKS = {"type": "integer", "minimum": 1, "maximum": 100000}
BLOCK = {"x": INTEGER, "y": INTEGER, "z": INTEGER, "dimension": STRING}
TOOLS = {entry["name"]: entry for entry in [
    tool("status", "Show engine tick state and the most recent scenario."),
    tool("run", "Start a registered Lab scenario. Optional wait requires a thawed world.",
         {"scenario": STRING, "wait": BOOL}, ("scenario",)),
    tool("freeze", "Freeze simulation ticks (enabled defaults to true), or thaw with enabled=false.",
         {"enabled": BOOL}),
    tool("step", "Advance exactly the requested simulation ticks in a frozen world.", {"ticks": TICKS}, ("ticks",)),
    tool("sprint", "Run the requested simulation ticks as fast as possible.", {"ticks": TICKS}, ("ticks",)),
    tool("block", "Inspect block state and saved block entity data at an absolute position.", BLOCK, ("x", "y", "z")),
    tool("block_entity", "Inspect saved block entity data at an absolute position.", BLOCK, ("x", "y", "z")),
    tool("entity", "Inspect saved data for a loaded entity by UUID or numeric runtime id.",
         {"entity": STRING, "dimension": STRING}, ("entity",)),
    tool("timeline", "Return a page of timeline events for the engine's latest run.",
         {"offset": {"type": "integer", "minimum": 0}, "limit": {"type": "integer", "minimum": 1, "maximum": 1000}}),
    tool("reload", "Apply server data-pack changes like /reload. Process resources before calling."),
    tool("hotswap", "Redefine loaded mod classes with freshly compiled build output. Select JBR for enhanced changes.",
         {"classes": {"type": "array", "minItems": 1, "maxItems": 64, "items": STRING}}, ("classes",)),
    tool("frame", "Capture a deterministic 854x480 PNG frame at a frozen tick and optionally compare against a reference PNG.",
         FRAME_PROPERTIES, FRAME_REQUIRED),
]}
for entry in TOOLS.values():
    entry["inputSchema"]["properties"] = {**entry["inputSchema"]["properties"], "socket": STRING}
TOOLS.update({entry["name"]: entry for entry in pool.tool_entries(tool, STRING, BOOL)})
VERSIONS = ("2025-11-25", "2025-06-18")


class RpcError(RuntimeError):
    def __init__(self, code, message):
        super().__init__(message)
        self.code = code


def handle(method, params):
    if method == "initialize":
        version = params.get("protocolVersion")
        return {"protocolVersion": version if version in VERSIONS else VERSIONS[0],
                "capabilities": {"tools": {}}, "serverInfo": {"name": "impmat-lab", "version": "1.0.0"}}
    if method == "ping":
        return {}
    if method == "tools/list":
        return {"tools": list(TOOLS.values())}
    if method == "tools/call":
        name = params.get("name")
        if not isinstance(name, str) or name not in TOOLS:
            raise RpcError(-32602, "Unknown Lab tool")
        arguments = params.get("arguments", {})
        schema = TOOLS[name]["inputSchema"]
        if not isinstance(arguments, dict) or set(arguments) - schema["properties"].keys() \
                or set(schema["required"]) - arguments.keys():
            raise RpcError(-32602, "Arguments do not match the tool's input schema")
        try:
            command = name.removeprefix("lab_")
            arguments = dict(arguments)
            result = pool.route(command, arguments, 120)
            if result is None:
                endpoint = arguments.pop("socket", None)
                if endpoint is not None and (not isinstance(endpoint, str) or not endpoint):
                    raise ValueError("Expected a nonempty Unix socket path")
                if command == "frame":
                    result = capture_frame(
                        arguments,
                        engine_call=lambda cmd, req=None: call(cmd, req, endpoint=endpoint, timeout=30),
                    )
                else:
                    result = call(command, arguments, endpoint=endpoint)
        except (LabError, FrameError, ValueError) as exc:
            return {"isError": True, "content": [{"type": "text", "text": str(exc)}]}
        return {"isError": name == "lab_run" and result.get("state") == "failed", "structuredContent": result,
                "content": [{"type": "text", "text": json.dumps(result)}]}
    raise RpcError(-32601, f"Method not found: {method}")


def answer(line):
    reply = {"jsonrpc": "2.0", "id": None}
    try:
        try:
            request = json.loads(line)
        except (ValueError, UnicodeError) as exc:
            raise RpcError(-32700, "Invalid JSON") from exc
        if not isinstance(request, dict) or request.get("jsonrpc") != "2.0" \
                or not isinstance(request.get("method"), str):
            raise RpcError(-32600, "Invalid JSON-RPC request")
        if "id" not in request:
            return None
        reply["id"] = request["id"]
        params = request.get("params", {})
        if not isinstance(params, dict):
            raise RpcError(-32602, "Expected an object for params")
        reply["result"] = handle(request["method"], params)
    except RpcError as exc:
        reply["error"] = {"code": exc.code, "message": str(exc)}
    return reply


if __name__ == "__main__":
    for line in sys.stdin.buffer:
        response = answer(line)
        if response is not None:
            sys.stdout.buffer.write((json.dumps(response) + "\n").encode("utf-8"))
            sys.stdout.buffer.flush()
