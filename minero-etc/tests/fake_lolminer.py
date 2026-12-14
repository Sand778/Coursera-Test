#!/usr/bin/env python3
"""lolMiner falso para las pruebas: imita su API HTTP sin minar de verdad.

Lee --apiport y --pool de los argumentos, levanta el mismo API JSON en 127.0.0.1
y responde con estadísticas plausibles (hashrate en MH/s, acciones que suben,
pool, temperatura). lolMiner no tiene API de pausa: el motor pausa deteniendo el
proceso, así que aquí no hace falta nada de eso.
"""

import json
import sys
import threading
import time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer


def main() -> int:
    args = sys.argv[1:]
    port = 0
    pool = "etc.2miners.com:1010"
    for i, a in enumerate(args):
        if a == "--apiport" and i + 1 < len(args):
            port = int(args[i + 1])
        elif a == "--pool" and i + 1 < len(args):
            pool = args[i + 1].split(",")[0]
    start = time.time()

    def stats():
        up = time.time() - start
        return {
            "Software": "lolMiner 1.95-fake",
            "Session": {
                "Startup": int(start),
                "Uptime": int(up),
                "Active_GPUs": 1,
                "Performance_Summary": 25.4,
                "Performance_Unit": "mh/s",
                "Accepted": int(up),      # ~1 acción/seg
                "Submitted": int(up),
                "TotalPower": 118.0,
            },
            "Num_Workers": 1,
            "Workers": [{
                "Index": 0, "Name": "GPU de prueba 6GB", "Performance": 25.4,
                "Power": 118.0, "Temp": 61, "Fan_Speed": 55, "Accepted": int(up),
            }],
            "Stratum": {"Current_Pool": pool, "Current_User": "0x…", "Average_Ping": 22},
        }

    class Handler(BaseHTTPRequestHandler):
        def log_message(self, *a):
            pass

        def do_GET(self):  # noqa: N802
            body = json.dumps(stats()).encode()
            self.send_response(200)
            self.send_header("Content-Type", "application/json")
            self.send_header("Content-Length", str(len(body)))
            self.end_headers()
            self.wfile.write(body)

    server = ThreadingHTTPServer(("127.0.0.1", port), Handler)
    server.daemon_threads = True
    threading.Thread(target=server.serve_forever, daemon=True).start()
    try:
        while True:
            time.sleep(1)
    except KeyboardInterrupt:
        pass
    return 0


if __name__ == "__main__":
    sys.exit(main())
