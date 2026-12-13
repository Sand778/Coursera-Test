"""Minería por GPU (tarjeta gráfica) mediante OpenCL.

Honestidad primero: una GPU **sí** calcula SHA-256 mucho más rápido que el
procesador (de 10 a 60 veces en una tarjeta como una GTX 1050 Ti). Es el modo
real de "calcular más rápido", porque es hardware dedicado, no una IA. Pero para
**Bitcoin** sigue sin servir para ganar: incluso una GPU es cientos de miles de
veces más lenta que un solo ASIC, así que la probabilidad de encontrar un bloque
sigue siendo diminuta, y la tarjeta consume bastante electricidad. Este módulo
existe para aprovechar la tarjeta que ya tienes, no porque sea rentable.

Cómo funciona:

* OpenCL es el estándar que funciona en tarjetas NVIDIA, AMD e Intel. El núcleo
  (kernel) calcula el doble SHA-256 de Bitcoin para miles de nonces a la vez.
* Para no repetir trabajo, el anfitrión (Python) calcula el "midstate" de los
  primeros 64 bytes del encabezado una sola vez por cada extranonce2, igual que
  en el minero de CPU. El kernel solo procesa el segundo bloque (12 bytes de cola
  + 4 del nonce) y luego el segundo SHA-256.
* El kernel reporta los nonces cuyo hash está por debajo del objetivo (candidatos
  a "acción"); el motor los **verifica de nuevo** con hashlib antes de enviarlos,
  así que un error del kernel nunca enviaría algo incorrecto al pool.

Es una dependencia **opcional**: si no hay `pyopencl` ni una GPU compatible, el
programa sigue funcionando solo con el procesador. Instálala con:

    pip install pyopencl
"""

from __future__ import annotations

import hashlib
import logging
import queue
import struct
import time

log = logging.getLogger("minero.gpu")

# El doble SHA-256 de Bitcoin trabaja sobre el "midstate": el estado interno tras
# comprimir los primeros 64 bytes del encabezado. hashlib no lo expone, así que
# aquí va una implementación mínima de la compresión de un bloque SHA-256. Solo se
# usa una vez por extranonce2 (no en el bucle caliente), por eso no importa que sea
# Python puro. El kernel de la GPU continúa desde este midstate.
NONCE_SPACE = 1 << 32
# 64 bits altos del objetivo de dificultad 1, para estimar la dificultad a partir de
# los 64 bits altos del hash (lo que reduce el kernel).
DIFF1_TOP64 = 0x00000000FFFF0000

_K = (
    0x428a2f98, 0x71374491, 0xb5c0fbcf, 0xe9b5dba5, 0x3956c25b, 0x59f111f1, 0x923f82a4, 0xab1c5ed5,
    0xd807aa98, 0x12835b01, 0x243185be, 0x550c7dc3, 0x72be5d74, 0x80deb1fe, 0x9bdc06a7, 0xc19bf174,
    0xe49b69c1, 0xefbe4786, 0x0fc19dc6, 0x240ca1cc, 0x2de92c6f, 0x4a7484aa, 0x5cb0a9dc, 0x76f988da,
    0x983e5152, 0xa831c66d, 0xb00327c8, 0xbf597fc7, 0xc6e00bf3, 0xd5a79147, 0x06ca6351, 0x14292967,
    0x27b70a85, 0x2e1b2138, 0x4d2c6dfc, 0x53380d13, 0x650a7354, 0x766a0abb, 0x81c2c92e, 0x92722c85,
    0xa2bfe8a1, 0xa81a664b, 0xc24b8b70, 0xc76c51a3, 0xd192e819, 0xd6990624, 0xf40e3585, 0x106aa070,
    0x19a4c116, 0x1e376c08, 0x2748774c, 0x34b0bcb5, 0x391c0cb3, 0x4ed8aa4a, 0x5b9cca4f, 0x682e6ff3,
    0x748f82ee, 0x78a5636f, 0x84c87814, 0x8cc70208, 0x90befffa, 0xa4506ceb, 0xbef9a3f7, 0xc67178f2,
)
_H0 = (0x6a09e667, 0xbb67ae85, 0x3c6ef372, 0xa54ff53a, 0x510e527f, 0x9b05688c, 0x1f83d9ab, 0x5be0cd19)
_MASK = 0xffffffff


def _rotr(x: int, n: int) -> int:
    return ((x >> n) | (x << (32 - n))) & _MASK


def sha256_midstate(block64: bytes) -> list[int]:
    """Estado interno de SHA-256 tras los primeros 64 bytes (las 8 palabras a…h)."""
    if len(block64) != 64:
        raise ValueError("el midstate se calcula sobre exactamente 64 bytes")
    w = list(struct.unpack(">16I", block64))
    for i in range(16, 64):
        s0 = _rotr(w[i - 15], 7) ^ _rotr(w[i - 15], 18) ^ (w[i - 15] >> 3)
        s1 = _rotr(w[i - 2], 17) ^ _rotr(w[i - 2], 19) ^ (w[i - 2] >> 10)
        w.append((w[i - 16] + s0 + w[i - 7] + s1) & _MASK)
    a, b, c, d, e, f, g, h = _H0
    for i in range(64):
        S1 = _rotr(e, 6) ^ _rotr(e, 11) ^ _rotr(e, 25)
        t1 = (h + S1 + ((e & f) ^ (~e & g)) + _K[i] + w[i]) & _MASK
        S0 = _rotr(a, 2) ^ _rotr(a, 13) ^ _rotr(a, 22)
        t2 = (S0 + ((a & b) ^ (a & c) ^ (b & c))) & _MASK
        h, g, f, e, d, c, b, a = g, f, e, (d + t1) & _MASK, c, b, a, (t1 + t2) & _MASK
    return [(x + y) & _MASK for x, y in zip(_H0, (a, b, c, d, e, f, g, h))]

# --------------------------------------------------------------------------------------
# Kernel OpenCL: doble SHA-256 de un encabezado de 80 bytes, continuando desde el
# midstate. Comprueba cada nonce contra el objetivo y guarda los candidatos.
# --------------------------------------------------------------------------------------

KERNEL_SOURCE = r"""
// Constantes de SHA-256.
__constant uint K[64] = {
    0x428a2f98u,0x71374491u,0xb5c0fbcfu,0xe9b5dba5u,0x3956c25bu,0x59f111f1u,0x923f82a4u,0xab1c5ed5u,
    0xd807aa98u,0x12835b01u,0x243185beu,0x550c7dc3u,0x72be5d74u,0x80deb1feu,0x9bdc06a7u,0xc19bf174u,
    0xe49b69c1u,0xefbe4786u,0x0fc19dc6u,0x240ca1ccu,0x2de92c6fu,0x4a7484aau,0x5cb0a9dcu,0x76f988dau,
    0x983e5152u,0xa831c66du,0xb00327c8u,0xbf597fc7u,0xc6e00bf3u,0xd5a79147u,0x06ca6351u,0x14292967u,
    0x27b70a85u,0x2e1b2138u,0x4d2c6dfcu,0x53380d13u,0x650a7354u,0x766a0abbu,0x81c2c92eu,0x92722c85u,
    0xa2bfe8a1u,0xa81a664bu,0xc24b8b70u,0xc76c51a3u,0xd192e819u,0xd6990624u,0xf40e3585u,0x106aa070u,
    0x19a4c116u,0x1e376c08u,0x2748774cu,0x34b0bcb5u,0x391c0cb3u,0x4ed8aa4au,0x5b9cca4fu,0x682e6ff3u,
    0x748f82eeu,0x78a5636fu,0x84c87814u,0x8cc70208u,0x90befffau,0xa4506cebu,0xbef9a3f7u,0xc67178f2u
};

#define ROTR(x,n) rotate((uint)(x), (uint)(32-(n)))
#define SHR(x,n)  ((x) >> (n))
#define BSIG0(x) (ROTR(x,2) ^ ROTR(x,13) ^ ROTR(x,22))
#define BSIG1(x) (ROTR(x,6) ^ ROTR(x,11) ^ ROTR(x,25))
#define SSIG0(x) (ROTR(x,7) ^ ROTR(x,18) ^ SHR(x,3))
#define SSIG1(x) (ROTR(x,17) ^ ROTR(x,19) ^ SHR(x,10))

// Comprime un bloque de 64 bytes (16 palabras big-endian en w[]) sobre el estado s[8].
static void sha256_block(const uint *restrict win, uint *restrict s)
{
    uint w[64];
    #pragma unroll
    for (int i = 0; i < 16; i++) w[i] = win[i];
    #pragma unroll
    for (int i = 16; i < 64; i++)
        w[i] = SSIG1(w[i-2]) + w[i-7] + SSIG0(w[i-15]) + w[i-16];

    uint a=s[0],b=s[1],c=s[2],d=s[3],e=s[4],f=s[5],g=s[6],h=s[7];
    #pragma unroll
    for (int i = 0; i < 64; i++) {
        uint t1 = h + BSIG1(e) + ((e & f) ^ (~e & g)) + K[i] + w[i];
        uint t2 = BSIG0(a) + ((a & b) ^ (a & c) ^ (b & c));
        h=g; g=f; f=e; e=d+t1; d=c; c=b; b=a; a=t1+t2;
    }
    s[0]+=a; s[1]+=b; s[2]+=c; s[3]+=d; s[4]+=e; s[5]+=f; s[6]+=g; s[7]+=h;
}

// Estado inicial de SHA-256 (para el segundo hash, que empieza de cero).
__constant uint H0[8] = {
    0x6a09e667u,0xbb67ae85u,0x3c6ef372u,0xa54ff53au,0x510e527fu,0x9b05688cu,0x1f83d9abu,0x5be0cd19u
};

#define LOCAL_SIZE 64

__kernel void mine(
    __global const uint *midstate,  // 8 palabras: estado tras los primeros 64 bytes
    uint tail0, uint tail1, uint tail2, // 12 bytes de cola del encabezado (big-endian)
    uint base_nonce,
    __global const uint *target,    // 8 palabras big-endian, el objetivo (MS primero)
    __global uint *out_nonces,      // nonces candidatos
    __global uint *out_count,       // contador atómico de candidatos
    uint out_max,
    __global uint2 *best_buf)       // mejor valor (64 bits altos) por grupo de trabajo
{
    uint nonce = base_nonce + (uint)get_global_id(0);

    // Primer SHA-256: segundo bloque = cola(12) + nonce(4) + relleno, long = 640 bits.
    // El nonce va en el encabezado en little-endian, así que la palabra big-endian
    // que procesa SHA-256 es el nonce con los bytes invertidos.
    uint be_nonce = as_uint(as_uchar4(nonce).wzyx);
    uint block[16];
    block[0]=tail0; block[1]=tail1; block[2]=tail2; block[3]=be_nonce;
    block[4]=0x80000000u;
    block[5]=0u; block[6]=0u; block[7]=0u; block[8]=0u; block[9]=0u;
    block[10]=0u; block[11]=0u; block[12]=0u; block[13]=0u; block[14]=0u;
    block[15]=640u;

    uint s[8];
    #pragma unroll
    for (int i=0;i<8;i++) s[i]=midstate[i];
    sha256_block(block, s);           // s = primer hash (8 palabras big-endian)

    // Segundo SHA-256: entrada = primer hash(32) + relleno, long = 256 bits.
    uint block2[16];
    #pragma unroll
    for (int i=0;i<8;i++) block2[i]=s[i];
    block2[8]=0x80000000u;
    block2[9]=0u; block2[10]=0u; block2[11]=0u; block2[12]=0u; block2[13]=0u; block2[14]=0u;
    block2[15]=256u;

    uint d[8];
    #pragma unroll
    for (int i=0;i<8;i++) d[i]=H0[i];
    sha256_block(block2, d);          // d = hash final (8 palabras big-endian)

    // El número de Bitcoin es little-endian del digest: su palabra más significativa
    // es bswap(d[7]) y la menos significativa bswap(d[0]). Se compara contra el
    // objetivo (que viene con la palabra más significativa primero).
    uint v[8];
    v[0]=as_uint(as_uchar4(d[7]).wzyx);
    v[1]=as_uint(as_uchar4(d[6]).wzyx);
    v[2]=as_uint(as_uchar4(d[5]).wzyx);
    v[3]=as_uint(as_uchar4(d[4]).wzyx);
    v[4]=as_uint(as_uchar4(d[3]).wzyx);
    v[5]=as_uint(as_uchar4(d[2]).wzyx);
    v[6]=as_uint(as_uchar4(d[1]).wzyx);
    v[7]=as_uint(as_uchar4(d[0]).wzyx);

    // ¿v <= target? Comparación de 256 bits, palabra por palabra.
    int le = 1;
    for (int i = 0; i < 8; i++) {
        if (v[i] < target[i]) { le = 1; break; }
        if (v[i] > target[i]) { le = 0; break; }
    }
    if (le) {
        uint slot = atomic_inc(out_count);
        if (slot < out_max) out_nonces[slot] = nonce;
    }

    // Mejor dificultad: se reduce el menor valor (64 bits altos) de cada grupo de
    // trabajo en memoria local y el primer hilo lo escribe. El anfitrión toma el
    // mínimo global. Así no hacen falta operaciones atómicas de 64 bits (no todas
    // las tarjetas las soportan) y se conserva buena resolución.
    __local ulong scratch[LOCAL_SIZE];
    int lid = get_local_id(0);
    scratch[lid] = ((ulong)v[0] << 32) | (ulong)v[1];
    barrier(CLK_LOCAL_MEM_FENCE);
    for (int s = LOCAL_SIZE / 2; s > 0; s >>= 1) {
        if (lid < s) scratch[lid] = min(scratch[lid], scratch[lid + s]);
        barrier(CLK_LOCAL_MEM_FENCE);
    }
    if (lid == 0) {
        ulong m = scratch[0];
        best_buf[get_group_id(0)] = (uint2)((uint)(m >> 32), (uint)(m & 0xffffffffu));
    }
}
"""


_AVAILABLE_CACHE: bool | None = None
_DEVICES_CACHE: list[dict] | None = None


def is_available() -> bool:
    """¿Hay pyopencl y al menos una plataforma OpenCL instalada? (resultado en caché)"""
    global _AVAILABLE_CACHE
    if _AVAILABLE_CACHE is not None:
        return _AVAILABLE_CACHE
    _AVAILABLE_CACHE = bool(list_devices())
    return _AVAILABLE_CACHE


def unavailable_reason() -> str:
    """Explica en español por qué la GPU no está disponible, para la interfaz."""
    try:
        import pyopencl  # noqa: F401
    except Exception:  # noqa: BLE001
        return ("Falta la biblioteca pyopencl. Instálala con «pip install pyopencl» "
                "y asegúrate de tener los controladores de tu tarjeta gráfica.")
    try:
        import pyopencl as cl
        if not cl.get_platforms():
            return ("No se encontró ninguna plataforma OpenCL. Instala los controladores "
                    "de tu GPU (en NVIDIA, el controlador oficial ya incluye OpenCL).")
    except Exception as exc:  # noqa: BLE001
        return f"No se pudo iniciar OpenCL: {exc}"
    return ""


def list_devices() -> list[dict]:
    """Lista las GPU (y otros dispositivos) OpenCL disponibles (resultado en caché)."""
    global _DEVICES_CACHE
    if _DEVICES_CACHE is not None:
        return _DEVICES_CACHE
    try:
        import pyopencl as cl
    except Exception:  # noqa: BLE001
        _DEVICES_CACHE = []
        return _DEVICES_CACHE
    devices = []
    try:
        for pi, platform in enumerate(cl.get_platforms()):
            for di, dev in enumerate(platform.get_devices()):
                kind = cl.device_type.to_string(dev.type).split("|")[0].strip().lower()
                devices.append({
                    "indice": len(devices),
                    "plataforma": pi,
                    "dispositivo": di,
                    "nombre": dev.name.strip(),
                    "tipo": "gpu" if dev.type & cl.device_type.GPU else kind,
                    "memoria_mb": int(dev.global_mem_size // (1024 * 1024)),
                    "unidades": dev.max_compute_units,
                })
    except Exception as exc:  # noqa: BLE001
        log.debug("No se pudieron listar dispositivos OpenCL: %s", exc)
    _DEVICES_CACHE = devices
    return devices


def pick_device(devices: list[dict], preferred: int | None) -> dict | None:
    """Elige el dispositivo: el pedido por el usuario, o la primera GPU, o el primero."""
    if not devices:
        return None
    if preferred is not None:
        for dev in devices:
            if dev["indice"] == preferred:
                return dev
    for dev in devices:
        if dev["tipo"] == "gpu":
            return dev
    return devices[0]


# --------------------------------------------------------------------------------------
# Minero de GPU: compila el kernel y procesa lotes de nonces.
# --------------------------------------------------------------------------------------

_LOCAL_SIZE = 64          # debe coincidir con LOCAL_SIZE en el kernel
_OUT_MAX = 8192           # capacidad para nonces candidatos por lote (las acciones son raras)
_TARGET_SECONDS = 0.3     # duración deseada de un lote, para calibrar su tamaño
_MIN_BATCH_LOG2 = 18      # 262 144 nonces
_MAX_BATCH_LOG2 = 24      # 16 777 216 nonces


class GpuMiner:
    """Compila el kernel OpenCL en un dispositivo y procesa lotes de nonces.

    Toda la aritmética delicada (orden de bytes) se calcula igual que en la CPU y
    el motor **verifica cada acción de nuevo** con hashlib, así que un fallo del
    kernel nunca enviaría datos incorrectos al pool.
    """

    def __init__(self, device: dict):
        import numpy as np
        import pyopencl as cl

        self.cl = cl
        self.np = np
        platform = cl.get_platforms()[device["plataforma"]]
        dev = platform.get_devices()[device["dispositivo"]]
        self.device = dev
        self.nombre = dev.name.strip()
        self.ctx = cl.Context([dev])
        self.queue = cl.CommandQueue(self.ctx)
        self.program = cl.Program(self.ctx, KERNEL_SOURCE).build()
        self.kernel = cl.Kernel(self.program, "mine")

        mf = cl.mem_flags
        self._midstate_buf = cl.Buffer(self.ctx, mf.READ_ONLY, 8 * 4)
        self._target_buf = cl.Buffer(self.ctx, mf.READ_ONLY, 8 * 4)
        self._out_nonces = cl.Buffer(self.ctx, mf.WRITE_ONLY, _OUT_MAX * 4)
        self._out_count = cl.Buffer(self.ctx, mf.READ_WRITE, 4)
        self._best_buf = None
        self._best_groups = 0
        self._zero = np.zeros(1, dtype=np.uint32)
        self._out_host = np.empty(_OUT_MAX, dtype=np.uint32)
        self._count_host = np.empty(1, dtype=np.uint32)

    def set_midstate(self, midstate_words) -> None:
        arr = self.np.array(midstate_words, dtype=self.np.uint32)
        self.cl.enqueue_copy(self.queue, self._midstate_buf, arr)

    def set_target(self, share_target: int) -> None:
        arr = self.np.frombuffer(share_target.to_bytes(32, "big"), dtype=">u4").astype(self.np.uint32)
        self.cl.enqueue_copy(self.queue, self._target_buf, arr)

    def _ensure_best(self, batch: int) -> None:
        groups = batch // _LOCAL_SIZE
        if groups != self._best_groups:
            self._best_buf = self.cl.Buffer(self.ctx, self.cl.mem_flags.WRITE_ONLY, groups * 2 * 4)
            self._best_host = self.np.empty(groups * 2, dtype=self.np.uint32)
            self._best_groups = groups

    def run_batch(self, tail012, base_nonce: int, batch: int):
        """Procesa [base_nonce, base_nonce+batch) y devuelve (candidatos, mejor_top64).

        tail012: tupla de 3 enteros de 32 bits (los 12 bytes de cola del encabezado).
        """
        np, cl = self.np, self.cl
        self._ensure_best(batch)
        cl.enqueue_copy(self.queue, self._out_count, self._zero)
        self.kernel.set_args(
            self._midstate_buf,
            np.uint32(tail012[0]), np.uint32(tail012[1]), np.uint32(tail012[2]),
            np.uint32(base_nonce & 0xffffffff),
            self._target_buf, self._out_nonces, self._out_count,
            np.uint32(_OUT_MAX), self._best_buf,
        )
        cl.enqueue_nd_range_kernel(self.queue, self.kernel, (batch,), (_LOCAL_SIZE,))
        cl.enqueue_copy(self.queue, self._count_host, self._out_count)
        cl.enqueue_copy(self.queue, self._best_host, self._best_buf)
        self.queue.finish()

        count = int(self._count_host[0])
        candidates = []
        if count:
            cl.enqueue_copy(self.queue, self._out_host, self._out_nonces)
            self.queue.finish()
            candidates = [int(x) for x in self._out_host[:min(count, _OUT_MAX)]]
        pairs = self._best_host.reshape(-1, 2).astype(np.uint64)
        top64 = int((pairs[:, 0] << np.uint64(32) | pairs[:, 1]).min())
        return candidates, top64


def top64_to_difficulty(top64: int) -> float:
    """Dificultad aproximada a partir de los 64 bits altos del mejor hash de un lote."""
    if top64 <= 0:
        return float("inf")
    return DIFF1_TOP64 / top64


def gpu_worker_main(index, stride, job_queue, result_queue, counters, paused, intensity,
                    stop_event, device_pref=None, batch_log2=0):
    """Proceso trabajador de GPU: estructura idéntica al trabajador de CPU.

    Recorre el espacio de nonces de cada extranonce2 en lotes grandes sobre la GPU.
    Reporta los nonces candidatos (que el motor vuelve a verificar) y, lote a lote,
    la mejor dificultad alcanzada.
    """
    from .trabajo import build_header_prefix, extranonce2_bytes

    try:
        miner = GpuMiner(pick_device(list_devices(), device_pref) or _raise_no_device())
    except Exception as exc:  # noqa: BLE001 - se informa al proceso principal y termina
        try:
            result_queue.put(("gpu_error", index, f"{type(exc).__name__}: {exc}"))
        except Exception:  # noqa: BLE001
            pass
        return

    result_queue.put(("gpu_ready", index, miner.nombre))

    # Tamaño del lote: fijo durante toda la ejecución para que los lotes encajen
    # exactamente en el espacio de nonces (2^32) sin solaparse. Se puede forzar por
    # configuración; si no, se calibra con el primer lote.
    forced = int(batch_log2) if batch_log2 else 0
    batch = 1 << min(max(forced, _MIN_BATCH_LOG2), _MAX_BATCH_LOG2) if forced else (1 << 20)
    calibrated = bool(forced)

    seq = None
    share_target = None
    en2 = b""
    tail012 = (0, 0, 0)
    prefix = b""
    base = NONCE_SPACE          # fuerza preparar el primer extranonce2
    slots = 1
    k = 0
    best_be = b"\xff" * 32
    best_diff = 0.0
    import random

    def drain_jobs(block: bool):
        latest = None
        try:
            latest = job_queue.get(timeout=0.5) if block else job_queue.get_nowait()
            while True:
                latest = job_queue.get_nowait()
        except queue.Empty:
            pass
        except (EOFError, OSError):
            stop_event.set()
        return latest

    def prepare_extranonce():
        nonlocal en2, tail012, prefix, base, k
        counter = index + stride * (k % slots)
        k += 1
        en2 = extranonce2_bytes(counter, en2_size)
        prefix = build_header_prefix(job, en2)
        miner.set_midstate(sha256_midstate(prefix[:64]))
        tail012 = struct.unpack(">3I", prefix[64:76])
        base = 0

    job = None
    en2_size = 0
    try:
        while not stop_event.is_set():
            new_job = drain_jobs(block=job is None)
            if new_job is not None:
                if new_job.get("seq") is None:   # mensaje de "sin trabajo"
                    job = None
                    continue
                if job is not None and new_job["seq"] == seq:
                    share_target = new_job["share_target"]
                    miner.set_target(share_target)
                else:
                    job = new_job
                    seq = job["seq"]
                    share_target = job["share_target"]
                    en2_size = job["extranonce2_size"]
                    space = 1 << (8 * en2_size) if en2_size > 0 else 1
                    slots = max(1, space // max(1, stride))
                    k = random.randrange(slots)
                    miner.set_target(share_target)
                    base = NONCE_SPACE
            if job is None:
                continue
            if paused.value:
                time.sleep(0.25)
                continue

            if base >= NONCE_SPACE - _LOCAL_SIZE:
                prepare_extranonce()

            # El lote nunca cruza 2^32: así ningún nonce se desborda ni se repite.
            this_batch = min(batch, NONCE_SPACE - base)
            this_batch -= this_batch % _LOCAL_SIZE

            began = time.perf_counter()
            candidates, top64 = miner.run_batch(tail012, base, this_batch)
            elapsed = max(time.perf_counter() - began, 1e-6)
            counters[index] += this_batch
            base += this_batch

            # Mejor dificultad del lote (aproximada por los 64 bits altos).
            batch_diff = top64_to_difficulty(top64)
            if batch_diff > best_diff:
                best_diff = batch_diff
                result_queue.put(("best", index, batch_diff))

            # Candidatos: se recalcula el hash exacto y se verifica contra el objetivo.
            for nonce in candidates:
                header = prefix + struct.pack("<I", nonce)
                digest = hashlib.sha256(hashlib.sha256(header).digest()).digest()
                hash_be = digest[::-1]
                if hash_be < best_be:
                    best_be = hash_be
                if int.from_bytes(digest, "little") <= share_target:
                    result_queue.put((
                        "share", index, seq, en2.hex(), nonce, hash_be.hex(),
                    ))

            # Calibra el tamaño del lote una sola vez (en potencia de dos) para no
            # romper el encaje con el espacio de nonces.
            if not calibrated:
                target = batch * (_TARGET_SECONDS / elapsed)
                log2 = max(_MIN_BATCH_LOG2, min(_MAX_BATCH_LOG2, round(target).bit_length() - 1))
                batch = 1 << log2
                calibrated = True

            # Control de intensidad: descansa una fracción del tiempo.
            level = min(1.0, max(0.05, float(intensity.value)))
            if level < 0.999:
                stop_event.wait(elapsed * (1.0 - level) / level)
    except KeyboardInterrupt:
        pass
    except Exception as exc:  # noqa: BLE001 - se informa al proceso principal
        try:
            result_queue.put(("gpu_error", index, f"{type(exc).__name__}: {exc}"))
        except Exception:  # noqa: BLE001
            pass
        raise


def _raise_no_device():
    raise RuntimeError("no se encontró ningún dispositivo OpenCL compatible")
