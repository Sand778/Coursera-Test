"""MineroXMR: minero de Monero (XMR) para CPU con panel web en español.

El panel y el motor están escritos en Python (solo biblioteca estándar). La
minería real la hace **XMRig**, el minero de RandomX más eficiente que existe;
esta aplicación lo descarga (verificando su firma SHA-256), lo configura con tu
dirección y lo supervisa, con un panel sencillo y protecciones automáticas.

Monero usa el algoritmo RandomX, diseñado a propósito para procesadores normales
y para rendir mal en GPU y ASIC. Por eso este minero es para CPU: es lo correcto
para Monero.
"""

__version__ = "1.0.0"
APP_NAME = "MineroXMR"
USER_AGENT = f"{APP_NAME}/{__version__}"
