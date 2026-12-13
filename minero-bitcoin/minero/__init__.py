"""MineroBTC: minero de Bitcoin (SHA-256d) para CPU (y GPU opcional) con panel web en español.

El núcleo no necesita librerías externas: todo usa la biblioteca estándar de
Python 3.9 o superior. La minería por GPU es opcional y solo requiere `pyopencl`.
"""

__version__ = "1.1.0"
APP_NAME = "MineroBTC"
USER_AGENT = f"{APP_NAME}/{__version__}"
