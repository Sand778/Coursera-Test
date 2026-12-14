#!/usr/bin/env python3
"""XMRig falso para las pruebas: imita su API HTTP sin minar de verdad.

Lee la misma `config.json` que generaría MineroXMR (toma el puerto y el token de
la sección `http`), levanta el mismo API en 127.0.0.1 y responde a:

* GET  /2/summary  → estadísticas plausibles (hashrate, acciones que suben, pool).
* POST /json_rpc   → {"method":"pause"|"resume"} para pausar/reanudar.

Así se puede probar de punta a punta el motor (lanzar el proceso, leer el API,
pausar/reanudar, reiniciar al caer) sin necesitar el XMRig real ni un pool.
"""

import json
import sys
import threading
import time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer


def main() -> int:
    config_path = None
    args = sys.argv[1:]
    for i, arg in enumerate(args):
        if arg in ("--config", "-c") and i + 1 < len(args):
            config_path = args[i + 1]
    if not config_path:
        print("falta --config", file=sys.stderr)
        return 2
    with open(config_path, encoding="utf-8") as handle:
        config = json.load(handle)

    http = config.get("http", {})
    port = int(http.get("port") or 0)
    token = http.get("access-token") or ""
    pools = config.get("pools") or [{}]
    pool_url = pools[0].get("url", "pool.ejemplo.com:3333")
    gpu_enabled = bool((config.get("opencl") or {}).get("enabled", False))

    state = {"start": time.time(), "paused": False, "shares": 0, "hashes": 0}

    def backends():
        rate = 0.0 if state["paused"] else 512.3
        grate = 0.0 if state["paused"] else 180.0
        result = [{"type": "cpu", "enabled": True, "hashrate": {"total": [rate, rate, rate]}}]
        result.append({
            "type": "opencl", "enabled": gpu_enabled,
            "hashrate": {"total": [grate, grate, grate] if gpu_enabled else [None, None, None]},
            "threads": [{"name": "GPU de prueba OpenCL"}] if gpu_enabled else [],
        })
        return result

    def summary() -> dict:
        up = time.time() - state["start"]
        # Acumula ~1 acción/seg y hashes mientras no esté pausado.
        if not state["paused"]:
            state["shares"] = int(up)
            state["hashes"] = int(up * 500)
        rate = 0.0 if state["paused"] else 512.3
        return {
            "id": "fakexmrig",
            "worker_id": "prueba",
            "version": "6.22.2-fake",
            "kind": "cpu",
            "paused": state["paused"],
            "uptime": int(up),
            "cpu": {"brand": "CPU de prueba", "aes": True, "x64": True},
            "hashrate": {"total": [rate, rate, rate], "highest": 512.3},
            "results": {
                "diff_current": 120001,
                "shares_good": state["shares"],
                "shares_total": state["shares"],
                "hashes_total": state["hashes"],
                "best": [],
                "error_log": [],
            },
            "connection": {
                "pool": pool_url,
                "uptime": int(up),
                "ping": 24,
                "failures": 0,
                "error_log": [],
            },
        }

    class Handler(BaseHTTPRequestHandler):
        def log_message(self, *a):
            pass

        def _auth_ok(self) -> bool:
            if not token:
                return True
            return self.headers.get("Authorization") == f"Bearer {token}"

        def _send(self, code: int, payload: dict) -> None:
            body = json.dumps(payload).encode()
            self.send_response(code)
            self.send_header("Content-Type", "application/json")
            self.send_header("Content-Length", str(len(body)))
            self.end_headers()
            self.wfile.write(body)

        def do_GET(self):  # noqa: N802
            if not self._auth_ok():
                return self._send(401, {"error": "unauthorized"})
            if self.path in ("/2/summary", "/1/summary", "/api.json"):
                return self._send(200, summary())
            if self.path == "/2/backends":
                return self._send(200, backends())
            return self._send(404, {"error": "not found"})

        def do_POST(self):  # noqa: N802
            if not self._auth_ok():
                return self._send(401, {"error": "unauthorized"})
            if self.path != "/json_rpc":
                return self._send(404, {"error": "not found"})
            length = int(self.headers.get("Content-Length") or 0)
            raw = self.rfile.read(length) if length else b"{}"
            try:
                method = json.loads(raw).get("method")
            except ValueError:
                method = None
            if method == "pause":
                state["paused"] = True
            elif method == "resume":
                state["paused"] = False
            return self._send(200, {"result": {"status": "OK"}, "jsonrpc": "2.0", "id": 1})

    server = ThreadingHTTPServer(("127.0.0.1", port), Handler)
    server.daemon_threads = True
    thread = threading.Thread(target=server.serve_forever, daemon=True)
    thread.start()
    try:
        while True:
            time.sleep(1)
    except KeyboardInterrupt:
        pass
    return 0


if __name__ == "__main__":
    sys.exit(main())
