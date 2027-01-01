# Guía de RutaMall+ Creador

Para los dueños de la app. No hace falta saber programar.

RutaMall+ Creador es la app privada con la que se corrigen los mapas, se atiende a los locales y se decide qué ve el público. Se instala aparte de RutaMall+ y las dos pueden estar en el mismo teléfono.

## Antes de empezar

- **Ponle PIN o huella al teléfono.** El Creador se bloquea al abrirlo y después de 5 minutos sin tocarlo.
- **Hoy trabaja en modo local.** Arriba de las pestañas dice «Modo local: nada de esto llega al público». Lo que hagas queda en ese teléfono hasta que lo exportes y lo subas. Cuando exista el servidor ([guía](SERVIDOR.md)), entrarás con tu correo y el equipo verá lo mismo.
- **No borres la app con trabajo sin exportar.** Se perdería.

## Verificar un mall caminando

Funciona sin internet. Puedes parar y seguir otro día: el recorrido sigue donde quedó.

1. Abre **Malls**, elige el mall y toca **Recorrer el mall**.
2. La app pregunta por un local a la vez, ordenados por pasillo. Responde:
   - **Está bien:** el local está donde dice el mapa.
   - **Moverlo:** arrastra el pin hasta el lugar correcto y toca **Es aquí**.
   - **Ya no existe:** sale del mapa. Si te equivocas, tócalo en la lista y responde **Está bien**.
   - **Saltar:** lo dejas para después.
3. Si abrió un local nuevo, entra a **Locales → Abrió uno**, toca el lugar en el plano y escribe su nombre.
4. Los baños, cajeros, elevadores, escaleras y entradas se corrigen en **Editor de mapa**.

Cada local que confirmes queda como «verificado en sitio», y ninguna actualización automática lo mueve.

## Publicar lo que corregiste

Mientras no haya servidor:

1. En el Creador abre **Ajustes → Exportar cambios**, revisa el resumen y toca **Compartir el archivo**. Mándatelo a tu computadora.
2. Descomprime el archivo. Adentro vienen uno o dos archivos, en la misma carpeta donde van en el proyecto:
   - `tools/fuentes/correcciones.json`: los mapas.
   - `data/v1/config.json`: la configuración.
3. En GitHub, entra a esa misma carpeta del proyecto, en la rama `master`. Toca **Add file → Upload files**, sube el archivo y confirma con **Commit changes**.
4. En unos minutos GitHub rehace los mapas solo. Puedes verlo en la pestaña **Actions**, con el nombre «Actualizar datos».

Las apps buscan la configuración cada vez que se abren y los mapas una vez por semana. En **Mi cuenta → Ajustes** cualquier persona puede buscarlos en el momento.

Si dos personas corrigen mapas en teléfonos distintos, exporten **con internet y de a uno**: el archivo incluye lo que ya está publicado, para no borrar lo del otro.

## Poner letreros «Usted está aquí»

Un letrero con código QR en cada entrada, elevador y escalera le dice a la app dónde está la persona. Dentro de un mall es más exacto que el GPS.

1. Entra a **Malls**, escoge el mall y toca **Letreros «Usted está aquí»**.
2. Toca **Imprimir** para hacer un PDF con todos, o un punto de la lista para hacer solo ese. Cada hoja es tamaño carta.
3. Al pie de cada hoja dice junto a qué local va. Pégala a la altura de los ojos.
4. Escanéala con la app antes de irte: debe decir «Estás en…» con el nombre de ese punto.

Los puntos marcados **por confirmar** tienen posición aproximada. Corrígelos primero en el editor: el código no cambia si después mueves el punto.

Mientras no haya dirección web, los códigos se leen con el botón de escanear del inicio de la app. Cuando la haya, imprímelos otra vez: entonces abren la web en cualquier teléfono, aunque no tenga la app.

Un punto que agregaste en este teléfono aparece en la lista cuando se publica el mapa.

## Aprobar un local

Sirve cuando haya servidor. En modo local puedes practicarlo desde **Pruebas → Ver como → Comercio pendiente**.

1. La solicitud aparece en **Hoy** con el nombre del local y el contacto.
2. **Llama al local** y confirma que quien pide es el dueño o el encargado. La app no puede comprobarlo.
3. Toca **Aprobar** o **Rechazar**.
4. Para darle un plan, ve a **Comercial → Locales aliados** y toca **Poner un plan**.

Después, lo que el local cambie en su ficha y cada foto que suba también pasan por **Hoy**. Hasta que lo apruebes, el público sigue viendo lo anterior.

La app no mueve dinero. En **Comercial → Cobros** anotas lo que cobras por fuera, y en **Estado de cuenta por mall** sacas el PDF o la hoja de cálculo con la parte que le toca a cada mall.

## Vender un espacio

Necesita la función encendida: **Destacados**, **Anuncios** o **Parada sugerida**.

1. En **Comercial → Destacados y anuncios**, escoge el mall. El calendario muestra cinco semanas: verde es publicado, amarillo es borrador y lo blanco está libre.
2. Toca una semana libre, escoge el local, mira **Así se verá** y toca **Publicar**. Con **Guardar borrador** apartas el lugar sin que nadie lo vea.
3. Si el espacio ya es de otro en esas fechas, el botón no se enciende y te dice de quién es.

Todo lo pagado sale con la palabra «Anuncio». No se puede quitar.

Para un local que abre, **Paquete de apertura** crea de una vez el primer lugar en su categoría, la insignia «Nuevo» y un aviso.

## Publicar avisos, empleos y campañas

Están en **Comercial → Publicar**. Cada uno pide lo mínimo y muestra cómo se verá antes de publicar.

- **Avisos a favoritos:** le llegan a quien guardó el local y aceptó avisos. Cada teléfono revisa varias veces al día, así que no son instantáneos.
- **Campañas:** el botón de publicar se enciende cuando confirmas la autorización de la Junta de Control de Juegos y escribes su número. La app cuenta boletos; el sorteo lo hace el mall.
- **Exportar boletos** saca una lista con correos de personas. Entrégala solo al mall que hace el sorteo.

## Cobrar los códigos usados

En **Comercial → Cobros** aparece cuánto debe cada local por los códigos validados en caja. Cuando termina el mes, toca **Pasarlo a un cobro**.

## Reportes

**Reporte del mall** y **Estudio de mercado** se llenan con visitas reales cuando la función **Medición anónima** está encendida y la gente acepta. Lo que pasó menos de 10 veces sale como «Menos de 10», para que una cifra no señale a una persona.

## Probar una función y publicarla

La app pública nace con casi todo apagado. Una función se enciende en tres pasos:

| Paso | Quién lo ve |
|---|---|
| **Borrador** | Solo tú, mientras editas |
| **Pruebas** | Solo el Creador, en «Ver como» |
| **Público** | Todas las personas |

1. En **Ajustes → Configuración**, enciende la función.
2. Toca **Pasar a Pruebas**, revisa la lista de cambios y escribe por qué lo haces.
3. En **Pruebas → Ver como**, usa la app como invitado, cliente o comercio. Nada de eso llega al público. En **Simular** cambias la fecha, el lugar o quitas el internet.
4. Si todo está bien, vuelve a **Configuración** y toca **Publicar lo que está en Pruebas**.
5. Sin servidor, falta exportar y subir el archivo, como se explica arriba.

¿Algo salió mal? En **Ajustes → Historial** toca **Volver a esta versión**.

Tres cosas que conviene saber:

- **Para ver una función sin escribir nada,** enciende **Pruebas → Una muestra de todo**. Los ejemplos dicen EJEMPLO y solo existen en tus pruebas.
- **Una función sin contenido no se ve**, aunque esté encendida. Si nadie ha publicado una oferta, la pestaña Ofertas no aparece.
- **Reseñas, precios, ofertas y puntos necesitan el servidor.** Sin él, el público no los ve aunque los enciendas, porque lo que alguien escriba se quedaría en su propio teléfono.

## La regla de puntos

Antes de cambiarla, abre **Ajustes → Calculadora de puntos**. Te dice cuánto recibirían los clientes y quién lo paga. Ejemplo con $10,000 en compras al mes y un aporte de las tiendas de 1 %:

| Regla | Reciben los clientes | Ponen las tiendas | Falta |
|---|---|---|---|
| Actual: 100 puntos por dólar | $1,000 | $100 | **$900, que pagarían ustedes** |
| Sostenible: 10 puntos por dólar | $100 | $100 | Nada |

La app viene con la sostenible. Cambiar la regla no toca los puntos que ya se ganaron.

## Cambiar un texto de la app

En **Ajustes → Configuración → Textos**, escribe parte de lo que el texto dice hoy, escógelo y escribe el nuevo.

Algunos textos traen marcas como `%1$s`. Ahí la app pone un nombre o un número, así que déjalas en la frase. Por ejemplo, `No encontramos “%1$s” en %2$s` se lee «No encontramos “zapatos” en Metromall».

## Dueños y revisores

Con servidor, en **Ajustes → Dueños y revisores**:

- Un **revisor** aprueba locales y facturas, y verifica mapas.
- Un **dueño** hace todo eso y además publica la configuración, ve los cobros y cambia el equipo.

La persona primero crea su cuenta en la app pública, y luego la agregas con su correo. Siempre tiene que quedar al menos un dueño. Todo lo que hace el equipo queda en **Bitácora**.
