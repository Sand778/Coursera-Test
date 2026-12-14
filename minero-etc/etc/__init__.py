"""MineroETC: minero de Ethereum Classic (ETC) para GPU con panel web en español.

El panel y el motor están en Python (solo biblioteca estándar). La minería real la
hace **lolMiner**, un minero de Etchash muy eficiente y mantenido; esta aplicación
lo descarga (verificando su firma SHA-256), lo configura con tu dirección y lo
supervisa, con un panel sencillo y protecciones.

Importante: Ethereum Classic usa el algoritmo **Etchash**, pensado para **tarjetas
gráficas (GPU)**. El minado por CPU no es viable. Además, el archivo DAG de ETC ya
supera los 4 GB, así que hace falta una GPU con **más de 5 GB de memoria** (una
tarjeta de 4 GB, como una GTX 1050 Ti, ya no puede minar ETC).
"""

__version__ = "1.0.0"
APP_NAME = "MineroETC"
USER_AGENT = f"{APP_NAME}/{__version__}"
