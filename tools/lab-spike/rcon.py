#!/usr/bin/env python3
"""Tiny Source-RCON client for timing Minecraft server commands.

Usage: rcon.py [--port N] [--password P] [--repeat N] [--log FILE --wait-for TEXT] COMMAND...

Prints the round-trip time of each command. With --log/--wait-for it also tails the
server log and reports when a line containing TEXT appears after the command was sent
(useful because /reload replies before or after the reload depending on version).
"""
import argparse
import os
import socket
import statistics
import struct
import time


def packet(req_id, kind, body):
    payload = struct.pack("<ii", req_id, kind) + body.encode("utf-8") + b"\x00\x00"
    return struct.pack("<i", len(payload)) + payload


def read_packet(sock):
    def read_exact(n):
        buf = b""
        while len(buf) < n:
            chunk = sock.recv(n - len(buf))
            if not chunk:
                raise ConnectionError("rcon socket closed")
            buf += chunk
        return buf

    (length,) = struct.unpack("<i", read_exact(4))
    data = read_exact(length)
    req_id, kind = struct.unpack("<ii", data[:8])
    return req_id, kind, data[8:-2].decode("utf-8", "replace")


def connect(host, port, password):
    sock = socket.create_connection((host, port), timeout=600)
    sock.sendall(packet(1, 3, password))
    req_id, _, _ = read_packet(sock)
    if req_id == -1:
        raise SystemExit("rcon auth failed")
    return sock


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--host", default="127.0.0.1")
    ap.add_argument("--port", type=int, default=25612)
    ap.add_argument("--password", default="labspike")
    ap.add_argument("--repeat", type=int, default=1)
    ap.add_argument("--pause", type=float, default=2.0)
    ap.add_argument("--log")
    ap.add_argument("--wait-for")
    ap.add_argument("command", nargs="+")
    args = ap.parse_args()
    cmd = " ".join(args.command)
    sock = connect(args.host, args.port, args.password)
    rtts, logs = [], []
    for i in range(args.repeat):
        pos = os.path.getsize(args.log) if args.log else 0
        t0 = time.monotonic()
        sock.sendall(packet(100 + i, 2, cmd))
        _, _, body = read_packet(sock)
        rtt = time.monotonic() - t0
        rtts.append(rtt)
        extra = ""
        if args.log and args.wait_for:
            deadline = t0 + 300
            found = None
            while time.monotonic() < deadline and found is None:
                with open(args.log, "r", errors="replace") as f:
                    f.seek(pos)
                    for line in f:
                        if args.wait_for in line:
                            found = time.monotonic() - t0
                            break
                if found is None:
                    time.sleep(0.01)
            logs.append(found)
            extra = f" log_line_at={found:.3f}s" if found is not None else " log_line=NOT_FOUND"
        print(f"[{i + 1}] rtt={rtt:.3f}s{extra} reply={body[:120]!r}", flush=True)
        if i + 1 < args.repeat:
            time.sleep(args.pause)
    if args.repeat > 1:
        print(f"rtt median={statistics.median(rtts):.3f}s min={min(rtts):.3f}s max={max(rtts):.3f}s")
        if logs and all(x is not None for x in logs):
            print(f"log median={statistics.median(logs):.3f}s min={min(logs):.3f}s max={max(logs):.3f}s")


if __name__ == "__main__":
    main()
