"""Pool Stratum simulado para pruebas: valida las acciones de forma independiente.

La validación replica el método de cgminer (concatenar campos en hex y luego
invertir cada palabra de 4 bytes), que es distinto del usado por el minero;
si ambos coinciden, el orden de bytes del minero es correcto.
"""

from __future__ import annotations

import json
import socket
import threading

from minero.bitcoin import DIFF1_TARGET, dsha256, nbits_to_target

# Transacción coinbase real del bloque génesis.
GENESIS_COINBASE = (
    "01000000010000000000000000000000000000000000000000000000000000000000000000ffffffff4d04ffff001d"
    "0104455468652054696d65732030332f4a616e2f32303039204368616e63656c6c6f72206f6e206272696e6b206f"
    "66207365636f6e64206261696c6f757420666f722062616e6b73ffffffff0100f2052a01000000434104678afdb0"
    "fe5548271967f1a67130b7105cd6a828e03909a67962e0ea1f61deb649f6bc3f4cef38c4f35504e51ec112de5c38"
    "4df7ba0b8d578a4c702b6bf11d5fac00000000"
)


def flip_words(data: bytes) -> bytes:
    return b"".join(data[i:i + 4][::-1] for i in range(0, len(data), 4))


def cgminer_style_hash(job: dict, extranonce1: str, en2_hex: str, ntime: str, nonce_hex: str) -> bytes:
    coinbase = bytes.fromhex(job["coinb1"] + extranonce1 + en2_hex + job["coinb2"])
    root = dsha256(coinbase)
    for node in job["branch"]:
        root = dsha256(root + bytes.fromhex(node))
    header_hex = job["version"] + job["prevhash"] + flip_words(root).hex() + ntime + job["nbits"] + nonce_hex
    return dsha256(flip_words(bytes.fromhex(header_hex)))


def make_job(job_id: str, nbits: str = "1d00ffff", branch=None) -> dict:
    return {
        "id": job_id,
        "prevhash": "00000000" * 7 + "0000abcd",
        "coinb1": GENESIS_COINBASE[:120],
        "coinb2": GENESIS_COINBASE[136:],
        "branch": branch if branch is not None else [
            "aa" * 32,
            "5b" * 32,
        ],
        "version": "20000000",
        "nbits": nbits,
        "ntime": "495fab29",
    }


class MockPool(threading.Thread):
    EXTRANONCE1 = "f000000d"

    def __init__(self, difficulty: float = 0.0005, authorize: bool = True, nbits: str = "1d00ffff"):
        super().__init__(daemon=True)
        self.difficulty = difficulty
        self.authorize = authorize
        self.nbits = nbits
        self.server = socket.socket(socket.AF_INET, socket.SOCK_STREAM)
        self.server.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
        self.server.bind(("127.0.0.1", 0))
        self.server.listen(5)
        self.port = self.server.getsockname()[1]
        self.jobs: dict[str, dict] = {}
        self.accepted = 0
        self.rejected = 0
        self.reject_reasons: list[str] = []
        self.blocks = 0
        self.connections = 0
        self.suggested = None
        self.authorized_users: list[str] = []
        self.submitted_jobs: list[str] = []
        self._seen: set = set()
        self._conn: socket.socket | None = None
        self._lock = threading.Lock()
        self._stop_event = threading.Event()

    @property
    def url(self) -> str:
        return f"stratum+tcp://127.0.0.1:{self.port}"

    def stop(self):
        self._stop_event.set()
        self.drop_connection()
        self.server.close()

    def drop_connection(self):
        with self._lock:
            conn, self._conn = self._conn, None
        if conn:
            try:
                conn.shutdown(socket.SHUT_RDWR)
            except OSError:
                pass
            conn.close()

    def send(self, payload: dict) -> None:
        with self._lock:
            conn = self._conn
        if conn:
            try:
                conn.sendall((json.dumps(payload) + "\n").encode())
            except OSError:
                pass

    def notify(self, job: dict, clean: bool = True) -> None:
        self.jobs[job["id"]] = job
        self.send({"id": None, "method": "mining.notify", "params": [
            job["id"], job["prevhash"], job["coinb1"], job["coinb2"], job["branch"],
            job["version"], job["nbits"], job["ntime"], clean]})

    def run(self):
        while not self._stop_event.is_set():
            try:
                conn, _ = self.server.accept()
            except OSError:
                return
            with self._lock:
                self._conn = conn
            self.connections += 1
            self._serve(conn)

    def _serve(self, conn: socket.socket) -> None:
        buffer = b""
        while not self._stop_event.is_set():
            try:
                data = conn.recv(4096)
            except OSError:
                return
            if not data:
                return
            buffer += data
            *lines, buffer = buffer.split(b"\n")
            for line in lines:
                if line.strip():
                    self._on_message(json.loads(line))

    def _on_message(self, msg: dict) -> None:
        method, params, msg_id = msg.get("method"), msg.get("params", []), msg.get("id")
        if method == "mining.subscribe":
            self.send({"id": msg_id, "error": None, "result": [
                [["mining.set_difficulty", "s1"], ["mining.notify", "s1"]], self.EXTRANONCE1, 4]})
        elif method == "mining.authorize":
            self.authorized_users.append(params[0])
            if not self.authorize:
                self.send({"id": msg_id, "result": False, "error": [24, "Unauthorized worker", None]})
                return
            self.send({"id": msg_id, "result": True, "error": None})
            self.send({"id": None, "method": "mining.set_difficulty", "params": [self.difficulty]})
            self.notify(make_job(f"job{self.connections}", self.nbits), clean=True)
        elif method == "mining.suggest_difficulty":
            self.suggested = params[0]
            self.send({"id": msg_id, "result": True, "error": None})
        elif method == "mining.submit":
            self._submit(msg_id, params)

    def _submit(self, msg_id, params) -> None:
        _user, job_id, en2_hex, ntime, nonce_hex = params
        job = self.jobs.get(job_id)
        reason = None
        if job is None:
            reason = "Job not found"
        elif len(en2_hex) != 8 or len(nonce_hex) != 8:
            reason = "Bad size"
        elif (job_id, en2_hex, nonce_hex) in self._seen:
            reason = "Duplicate share"
        else:
            digest = cgminer_style_hash(job, self.EXTRANONCE1, en2_hex, ntime, nonce_hex)
            value = int.from_bytes(digest, "little")
            if value > DIFF1_TARGET / self.difficulty:
                reason = "Low difficulty share"
            elif value <= nbits_to_target(int(job["nbits"], 16)):
                self.blocks += 1
        if reason:
            self.rejected += 1
            self.reject_reasons.append(reason)
            self.send({"id": msg_id, "result": None, "error": [23, reason, None]})
        else:
            self._seen.add((job_id, en2_hex, nonce_hex))
            self.accepted += 1
            self.submitted_jobs.append(job_id)
            self.send({"id": msg_id, "result": True, "error": None})
