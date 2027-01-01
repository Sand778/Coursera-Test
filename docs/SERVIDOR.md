# Encender el servidor

Sin servidor, el público usa la app como invitado: mapas, buscador, rutas, favoritos y «Mi auto». Con servidor se agregan las cuentas, las reseñas, los precios, las ofertas y los puntos, que se comparten entre teléfonos, y el equipo del Creador trabaja junto. Se usa [Supabase](https://supabase.com), que tiene plan gratuito.

## 1. Crear el proyecto

1. Crea una cuenta y un proyecto en Supabase. Elige la región más cercana a Panamá.
2. Abre **SQL Editor**, pega todo [`servidor/esquema.sql`](../servidor/esquema.sql) y ejecútalo. Se puede repetir sin perder datos.
3. En **Authentication > URL Configuration** agrega `rutamall://entrar` a las direcciones de retorno (Redirect URLs).
4. En los ajustes de API copia la dirección del proyecto y la clave pública (`anon` o `publishable`). Nunca uses la clave `service_role` en la app.

## 2. Conectar la app

Crea `servidor.properties` en la raíz del proyecto (no se sube a GitHub):

```properties
url=https://TU-PROYECTO.supabase.co
anonKey=TU_CLAVE_PUBLICA
```

Compila otra vez las dos apps con `./gradlew assembleRelease`. Para que GitHub también lo haga, guarda `SUPABASE_URL` y `SUPABASE_ANON_KEY` en **Settings > Secrets and variables > Actions > Variables**.

## 3. Google y Facebook

En **Authentication > Providers** activa cada uno y pega sus credenciales:

| Proveedor | Dónde se sacan | Qué dirección pide |
|---|---|---|
| Google | Google Cloud Console, cliente OAuth de tipo «Aplicación web» | `https://TU-PROYECTO.supabase.co/auth/v1/callback` |
| Facebook | Meta for Developers, producto «Inicio de sesión con Facebook» | la misma |

La app no necesita más cambios: los dos botones empiezan a funcionar.

## 4. El primer dueño

La app del Creador usa la misma dirección y la misma clave pública, y muestra «Esta cuenta no tiene acceso» a quien no esté en la tabla `administrador`. Ninguna app puede escribir en esa tabla, así que el primer dueño se agrega a mano:

1. Crea tu cuenta en RutaMall+ con tu correo y confírmala.
2. En el editor SQL de Supabase, cambia `TU-CORREO` y ejecuta:

```sql
insert into administrador (usuario_id, rol)
select id, 'DUENO' from auth.users where email = 'TU-CORREO';
```

3. Entra al Creador con ese correo y contraseña. Desde ahí, en **Ajustes → Dueños y revisores**, agregas a los demás.

Si el editor responde `INSERT 0 0`, ese correo todavía no tiene cuenta.

| Acción | Revisor | Dueño |
|---|---|---|
| Aprobar locales y facturas, fijar posiciones | Sí | Sí |
| Publicar la configuración, ver cobros y planes, leer la bitácora | No | Sí |
| Agregar o quitar personas | No | Sí, menos al último dueño |

El permiso se comprueba dentro de cada función del servidor: esconder un botón no es la protección.

Cuando una tienda se registra desde **Mi cuenta → Tengo un local**, entra como pendiente y aparece en **Hoy**. Confirma por teléfono que es el dueño antes de aprobarla.

## 5. Ajustes del programa de puntos

Salen de la última configuración publicada (tabla `config_version`, canal `publico`), igual que en la app. Los valores iniciales son los de [`data/v1/config.json`](../data/v1/config.json):

| Clave | Inicial | Qué hace |
|---|---|---|
| `puntos_por_dolar` | `10` | Puntos que da cada dólar. Con 1,000 puntos por $1 de descuento, devuelve 1 % |
| `puntos_por_dolar_descuento` | `1000` | Puntos que valen $1 |
| `solo_aliados` | `true` | Solo suman facturas de tiendas aprobadas |
| `cupon_tope_porcentaje` | `50` | Máximo de un cupón de fin de año |
| `cupon_tope_por_valor` | `true` | El cupón nunca descuenta más de lo que valían los puntos que sobraron |
| `auto_aprobar` | `false` | Con `false`, ninguna factura suma hasta que el comercio la confirme |
| `revisar_desde_centavos` | `20000` | Compras de más de este monto siempre se revisan |
| `facturas_por_dia` | `15` | Máximo por persona |
| `aporte_fondo_pct`, `comision_pct` | `1.0`, `0.5` | Lo que debe la tienda por cada compra. Se anota en `fondo_movimiento`; la app no mueve dinero |

Además, la tabla interna `config` guarda `puntos_por_dia` (`100000`, en centavos): las compras que pasen de $1,000 en un día quedan en revisión.

**Deja `auto_aprobar` en `false` al abrir al público.** Una foto se puede alterar y hoy la app no consulta a la DGI si la factura es real. La lectura en el teléfono agiliza el registro, pero no es una prueba.

Cambiar una regla no modifica puntos ya ganados, ni los de una factura que espera revisión.

## 6. Qué está protegido

- Puntos, cupones, códigos y facturas solo cambian dentro de funciones de la base de datos. La app no puede escribirlos.
- Cada factura entra una sola vez, aunque la registren dos personas.
- Un código se usa una sola vez y solo lo valida un comercio aprobado. Nadie aprueba sus propias facturas.
- Las fotos son privadas: las ve su dueño y, mientras esté en revisión, el comercio de esa compra.
- Borrar la cuenta elimina sus datos y sus fotos.
- La base de datos impide vender dos veces el mismo espacio y publicar una campaña sin su autorización.
- Una ficha o una foto de un local no se ve hasta que el equipo la aprueba.
- Las estadísticas llegan como totales por día: el servidor no recibe quién las hizo.

Prueba todo en tu computadora con `servidor/probar.sh` (necesita PostgreSQL instalado).
