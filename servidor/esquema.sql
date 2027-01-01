-- RutaMall · servidor en Supabase (plan gratuito).
-- Pégalo completo en el editor SQL del proyecto. Se puede volver a ejecutar sin perder datos.
-- Regla de oro: la app nunca escribe puntos, cupones, códigos ni facturas; solo pide y estas funciones deciden.

create extension if not exists pgcrypto with schema extensions;

-- ─────────────────────────── tablas ───────────────────────────
-- Configuración que publican los dueños: funciones encendidas, reglas de puntos, planes y textos.
-- Cada publicación es una fila nueva; manda la última de cada canal. Así hay historial y se puede volver atrás.
create table if not exists public.config_version (
  id bigint generated always as identity primary key,
  canal text not null check (canal in ('borrador', 'pruebas', 'publico')),
  datos jsonb not null,
  nota text not null default '',
  autor uuid references auth.users on delete set null,
  creado timestamptz not null default now());
create index if not exists config_version_canal on public.config_version (canal, id desc);
-- Los mismos valores iniciales de data/v1/config.json. En «pruebas» todas las funciones nacen encendidas.
insert into public.config_version (canal, datos, nota)
select canal, case when canal = 'publico' then d else
    jsonb_set(d, '{funciones}', (select jsonb_object_agg(k, true) from jsonb_object_keys(d -> 'funciones') k)) end, 'Valores iniciales'
from unnest(array['publico', 'pruebas']) canal, (select $json${
  "esquema": 1,
  "version": 1,
  "version_minima_app": 1,
  "funciones": {
    "resenas": true, "precios": true, "qr_ubicacion": true,
    "promos": false, "puntos": false, "medicion": false, "fichas_fotos": false,
    "destacados": false, "anuncios": false, "parada_sugerida": false,
    "avisos_favoritos": false, "avisos_mall": false, "campanas": false,
    "empleos": false, "locales_disponibles": false, "beneficios_banco": false
  },
  "puntos": {
    "puntos_por_dolar": 10, "puntos_por_dolar_descuento": 1000, "solo_aliados": true,
    "cupon_tope_porcentaje": 50, "cupon_tope_por_valor": true,
    "auto_aprobar": false, "revisar_desde_centavos": 20000,
    "facturas_por_dia": 15, "aporte_fondo_pct": 1.0, "comision_pct": 0.5
  },
  "planes": [
    { "id": "basico", "nombre": "Básico", "centavos_mes": 0, "promos_mes": 1 },
    { "id": "impulso", "nombre": "Impulso", "centavos_mes": 2500 },
    { "id": "destacado", "nombre": "Destacado", "centavos_mes": 7500 }
  ],
  "codigo_usado_centavos": 50,
  "parte_mall_pct": 20,
  "limites": {
    "avisos_local_mes": 1, "avisos_persona_semana": 2, "avisos_hora_desde": 9, "avisos_hora_hasta": 20,
    "parada_desvio_metros": 30, "apertura_dias": 14, "empleo_dias": 30, "minimo_reporte": 10, "fotos_por_local": 5
  },
  "url_base": "",
  "inicio": ["buscador", "atajos", "avisos", "anuncio", "ofertas", "categorias", "favoritos", "recientes", "mall"],
  "textos": {}
}$json$::jsonb d) inicial
where not exists (select 1 from public.config_version);

-- Dueños y revisores de la app del Creador. Ninguna app escribe aquí directo; el primer dueño se agrega a mano.
create table if not exists public.administrador (
  usuario_id uuid primary key references auth.users on delete cascade,
  rol text not null check (rol in ('DUENO', 'REVISOR')),
  creado timestamptz not null default now());
-- Quién hizo qué y cuándo
create table if not exists public.bitacora (
  id bigint generated always as identity primary key,
  usuario_id uuid references auth.users on delete set null,
  quien text not null default '', accion text not null, detalle jsonb not null default '{}', creado timestamptz not null default now());

-- Posición que fijó alguien del equipo en el mall: manda sobre lo que proponga cualquier persona.
create table if not exists public.posicion_oficial (
  local_id text primary key, mall_id text not null, piso int not null, x double precision not null, y double precision not null,
  autor uuid references auth.users on delete set null, fecha timestamptz not null default now());
create index if not exists posicion_oficial_mall on public.posicion_oficial (mall_id);
-- Plan contratado por cada local aliado. Los planes y sus precios salen de la configuración.
create table if not exists public.suscripcion (
  local_id text primary key, mall_id text not null, plan text not null, desde date not null, hasta date not null check (hasta >= desde),
  nota text not null default '' check (char_length(nota) <= 300), creado timestamptz not null default now());
-- Registro manual de lo cobrado y lo pendiente. La app no mueve dinero.
create table if not exists public.cobro (
  id uuid primary key, mall_id text not null, local_id text, cliente text not null check (char_length(cliente) between 1 and 80), concepto text not null check (char_length(concepto) between 1 and 120),
  centavos bigint not null check (centavos between 1 and 100000000), vence date not null, cobrado date, nota text not null default '' check (char_length(nota) <= 300), creado timestamptz not null default now());
create index if not exists cobro_mall on public.cobro (mall_id, vence);

-- Límites internos del servidor, que la app no necesita conocer.
create table if not exists public.config (clave text primary key, valor text not null);
insert into public.config values ('puntos_por_dia', '100000') on conflict do nothing;  -- en centavos: lo que pase de $1,000 al día queda en revisión
delete from public.config where clave in ('auto_aprobar', 'revisar_desde', 'facturas_por_dia');  -- ahora salen de config_version

create table if not exists public.perfil (id uuid primary key references auth.users on delete cascade, usuario text not null check (char_length(usuario) between 3 and 20), creado timestamptz not null default now());
create unique index if not exists perfil_usuario on public.perfil (lower(usuario));

create table if not exists public.comercio (
  id uuid primary key, usuario_id uuid not null default auth.uid() references auth.users on delete cascade, local_id text not null, mall_id text not null,
  nombre text not null check (char_length(nombre) <= 80), contacto text not null check (char_length(contacto) between 5 and 80),
  estado text not null default 'PENDIENTE' check (estado in ('PENDIENTE', 'APROBADO', 'RECHAZADO')), creado bigint not null, unique (usuario_id, local_id));

create table if not exists public.resena (
  id uuid primary key, local_id text not null, mall_id text not null, usuario_id uuid not null default auth.uid() references auth.users on delete cascade,
  nombre text not null, estrellas int not null check (estrellas between 1 and 5), texto text not null default '' check (char_length(texto) <= 600), fecha bigint not null, unique (local_id, usuario_id));
create index if not exists resena_mall on public.resena (mall_id, fecha desc);

create table if not exists public.comentario (
  id uuid primary key, local_id text not null, mall_id text not null, respuesta_a uuid references public.comentario on delete cascade,
  usuario_id uuid not null default auth.uid() references auth.users on delete cascade, nombre text not null, texto text not null check (char_length(texto) between 1 and 400), fecha bigint not null);
create index if not exists comentario_mall on public.comentario (mall_id, fecha desc);

create table if not exists public.precio (
  id uuid primary key, local_id text not null, mall_id text not null, producto text not null check (char_length(producto) between 1 and 60), centavos bigint not null check (centavos between 1 and 10000000),
  usuario_id uuid not null default auth.uid() references auth.users on delete cascade, nombre text not null, fecha bigint not null, oficial boolean not null default false);
create index if not exists precio_mall on public.precio (mall_id, fecha desc);

create table if not exists public.promo (
  id uuid primary key, local_id text not null, mall_id text not null, titulo text not null check (char_length(titulo) between 1 and 60), detalle text not null default '' check (char_length(detalle) <= 240),
  tipo text not null check (tipo in ('PORCENTAJE', 'MONTO', 'DOS_POR_UNO', 'REGALO')), valor bigint not null default 0 check (valor >= 0 and (tipo <> 'PORCENTAJE' or valor between 1 and 90)), minimo bigint not null default 0 check (minimo >= 0),
  desde bigint not null, hasta bigint not null check (hasta > desde), solo_app boolean not null default true, comercio_id uuid not null default auth.uid() references auth.users on delete cascade, activa boolean not null default true);
create index if not exists promo_mall on public.promo (mall_id, hasta);

create table if not exists public.correccion (
  usuario_id uuid not null default auth.uid() references auth.users on delete cascade, local_id text not null, mall_id text not null, piso int not null, x double precision not null, y double precision not null, fecha timestamptz not null default now(), primary key (usuario_id, local_id));

create table if not exists public.factura (
  id uuid primary key, usuario_id uuid not null references auth.users on delete cascade, local_id text not null, mall_id text not null, comercio text not null, centavos bigint not null check (centavos between 1 and 9999999),
  fecha date not null, numero text, huella text not null unique, estado text not null check (estado in ('APROBADA', 'REVISION', 'RECHAZADA')), motivo text not null default '', creado bigint not null);
create index if not exists factura_usuario on public.factura (usuario_id, creado desc);
create index if not exists factura_local on public.factura (local_id) where estado = 'REVISION';

create table if not exists public.movimiento (id uuid primary key default gen_random_uuid(), usuario_id uuid not null references auth.users on delete cascade, puntos bigint not null, fecha timestamp not null, tipo text not null, detalle text not null default '', ref uuid);
create index if not exists movimiento_usuario on public.movimiento (usuario_id, fecha);
create unique index if not exists movimiento_unico on public.movimiento (ref, tipo) where ref is not null;   -- ni una factura ni un código cuentan dos veces

create table if not exists public.cupon (id uuid primary key default gen_random_uuid(), usuario_id uuid not null references auth.users on delete cascade, porcentaje int not null check (porcentaje between 1 and 50), anio int not null, vence date not null, usado bigint, donde text not null default '');
create table if not exists public.cierre (usuario_id uuid references auth.users on delete cascade, anio int, sobrante bigint not null, primary key (usuario_id, anio));
create table if not exists public.canje (
  id uuid primary key default gen_random_uuid(), codigo text not null unique, usuario_id uuid not null references auth.users on delete cascade, tipo text not null check (tipo in ('PUNTOS', 'CUPON', 'PROMO')), valor bigint not null, puntos bigint not null default 0,
  ref uuid, titulo text not null, local_id text, creado bigint not null, vence bigint not null, estado text not null default 'ACTIVO' check (estado in ('ACTIVO', 'USADO', 'VENCIDO')), usado_en text not null default '');
create index if not exists canje_usuario on public.canje (usuario_id, creado desc);
create unique index if not exists canje_vivo on public.canje (usuario_id, ref) where estado = 'ACTIVO' and ref is not null;

-- columnas agregadas después de la primera versión
alter table public.factura add column if not exists puntos bigint not null default 0;  -- se fijan al registrar: un cambio de regla no los toca
alter table public.cupon add column if not exists tope_centavos bigint;                -- lo máximo que descuenta
alter table public.canje add column if not exists tope_centavos bigint;

-- Libro del fondo de puntos. Positivo: lo que debe la tienda (APORTE, COMISION). Negativo: lo que se le reconoce por
-- el descuento que dio (RECONOCIDO). Es solo un registro: nada de esto mueve dinero.
create table if not exists public.fondo_movimiento (
  id uuid primary key default gen_random_uuid(),
  local_id text not null, mall_id text not null,
  tipo text not null check (tipo in ('APORTE', 'COMISION', 'RECONOCIDO')),
  centavos bigint not null, fecha bigint not null, detalle text not null default '', ref uuid not null, unique (ref, tipo));
create index if not exists fondo_local on public.fondo_movimiento (local_id, fecha desc);

-- Cobro por cada código de promoción usado: también va al libro, para poder sumarlo a fin de mes
alter table public.fondo_movimiento drop constraint if exists fondo_movimiento_tipo_check;
alter table public.fondo_movimiento add constraint fondo_movimiento_tipo_check check (tipo in ('APORTE', 'COMISION', 'RECONOCIDO', 'CODIGO'));
alter table public.precio add column if not exists seccion text not null default '' check (char_length(seccion) <= 40);
alter table public.precio add column if not exists orden int not null default 0;
alter table public.comentario add column if not exists oficial boolean not null default false;  -- respuesta del propio local
alter table public.promo add column if not exists creado timestamptz not null default now();     -- para contar las del mes

-- ─────────────────────────── piezas que venden o publican los dueños ───────────────────────────
-- Lo que el local cuenta de sí mismo. Mientras una versión nueva espera revisión, el público sigue viendo la aprobada.
create table if not exists public.ficha_local (
  local_id text not null, estado text not null check (estado in ('REVISION', 'APROBADA', 'RECHAZADA')), mall_id text not null,
  descripcion text not null default '' check (char_length(descripcion) <= 400),
  whatsapp text not null default '' check (whatsapp ~ '^([0-9]{7,15})?$'), instagram text not null default '' check (instagram ~ '^([A-Za-z0-9_.]{1,30})?$'),
  autor uuid references auth.users on delete set null, fecha bigint not null, primary key (local_id, estado));
create table if not exists public.foto_local (
  id uuid primary key, local_id text not null, mall_id text not null, logo boolean not null default false, orden int not null default 0,
  estado text not null check (estado in ('REVISION', 'APROBADA', 'RECHAZADA')), autor uuid references auth.users on delete set null, fecha bigint not null);
create index if not exists foto_local_mall on public.foto_local (mall_id);

-- Un espacio vendido por fechas. `clave` es lo que se ocupa: la categoría, el local o el servicio.
create extension if not exists btree_gist with schema extensions;
create table if not exists public.espacio (
  id uuid primary key, mall_id text not null, tipo text not null check (tipo in ('CATEGORIA', 'PIN', 'PARADA', 'NUEVO', 'INICIO', 'PATROCINIO', 'SERVICIO')),
  clave text not null default '', local_id text, titulo text not null check (char_length(titulo) between 1 and 60), texto text not null default '' check (char_length(texto) <= 140),
  destino text not null default '' check (destino = '' or destino ~ '^https://' ), imagen boolean not null default false,
  desde date not null, hasta date not null check (hasta >= desde), estado text not null default 'BORRADOR' check (estado in ('BORRADOR', 'PUBLICADO', 'TERMINADO')),
  creado timestamptz not null default now(),
  -- un borrador también aparta su lugar: no se puede vender dos veces
  constraint espacio_sin_cruces exclude using gist (mall_id with =, tipo with =, clave with =, daterange(desde, hasta, '[]') with &&) where (estado <> 'TERMINADO'));

create table if not exists public.publicacion (
  id uuid primary key, mall_id text not null, tipo text not null check (tipo in ('AVISO', 'EMPLEO', 'DISPONIBLE', 'BENEFICIO', 'FAVORITOS')),
  local_id text, titulo text not null check (char_length(titulo) between 1 and 80), detalle text not null default '' check (char_length(detalle) <= 600),
  contacto text not null default '' check (char_length(contacto) <= 80), desde date not null, hasta date not null check (hasta >= desde),
  piso int, x double precision, y double precision, metros int check (metros between 1 and 100000), locales text not null default '', pagado boolean not null default false,
  estado text not null default 'BORRADOR' check (estado in ('BORRADOR', 'PUBLICADO', 'TERMINADO')), creado timestamptz not null default now(),
  check (tipo <> 'FAVORITOS' or local_id is not null));
create index if not exists publicacion_mall on public.publicacion (mall_id, hasta);

-- Campañas: la app cuenta boletos, no sortea. Nadie puede publicarla sin el número de la autorización.
create table if not exists public.campana (
  id uuid primary key, mall_id text not null, nombre text not null check (char_length(nombre) between 1 and 80), detalle text not null default '' check (char_length(detalle) <= 600),
  desde date not null, hasta date not null check (hasta >= desde), centavos_boleto bigint not null check (centavos_boleto between 100 and 10000000), locales text not null default '',
  permiso text not null default '' check (char_length(permiso) <= 60), autorizada boolean not null default false,
  estado text not null default 'BORRADOR' check (estado in ('BORRADOR', 'PUBLICADO', 'TERMINADO')), creado timestamptz not null default now(),
  constraint campana_con_permiso check (estado = 'BORRADOR' or (autorizada and char_length(trim(permiso)) >= 3)));
create table if not exists public.boleto (
  id uuid primary key default gen_random_uuid(), campana_id uuid not null references public.campana, usuario_id uuid not null references auth.users on delete cascade,
  factura_id uuid not null references public.factura on delete cascade, cuantos int not null check (cuantos > 0), fecha bigint not null, unique (campana_id, factura_id));

-- Solo de quien aceptó recibir avisos
create table if not exists public.favorito (
  usuario_id uuid not null default auth.uid() references auth.users on delete cascade, local_id text not null, mall_id text not null, fecha bigint not null, primary key (usuario_id, local_id));
-- Totales por día, sumados en cada teléfono. Aquí no hay usuario, correo, recorrido, coordenadas ni nada que identifique.
create table if not exists public.evento_dia (
  dia date not null, mall_id text not null, tipo text not null, local_id text not null default '', clave text not null default '', cuantos int not null, primary key (dia, mall_id, tipo, local_id, clave));
create table if not exists public.reporte_contenido (
  id uuid primary key default gen_random_uuid(), tipo text not null check (tipo in ('RESENA', 'COMENTARIO', 'PRECIO', 'FOTO')), ref uuid not null, local_id text not null, mall_id text not null,
  motivo text not null default '' check (char_length(motivo) <= 200), usuario_id uuid not null references auth.users on delete cascade, creado bigint not null, unique (tipo, ref, usuario_id));

-- las configuraciones guardadas antes de que existieran los límites los reciben una vez
update public.config_version set datos = datos || '{"limites": {"avisos_local_mes": 1, "avisos_persona_semana": 2, "avisos_hora_desde": 9, "avisos_hora_hasta": 20,
  "parada_desvio_metros": 30, "apertura_dias": 14, "empleo_dias": 30, "minimo_reporte": 10, "fotos_por_local": 5}}' where not datos ? 'limites';

-- ─────────────────────────── ayudas ───────────────────────────
create or replace function public.ahora_ms() returns bigint language sql stable as $$ select (extract(epoch from now()) * 1000)::bigint $$;
create or replace function public.ahora_pa() returns timestamp language sql stable as $$ select now() at time zone 'America/Panama' $$;
-- la configuración publicada; y una regla de puntos suelta, o un límite interno
create or replace function public.config_actual(p_canal text) returns jsonb language sql stable security definer set search_path = '' as $$
  select datos from public.config_version where canal = p_canal order by id desc limit 1 $$;
create or replace function public.ajuste(k text) returns text language sql stable security definer set search_path = '' as $$
  select coalesce(public.config_actual('publico') -> 'puntos' ->> k, (select valor from public.config where clave = k)) $$;
create or replace function public.limite(k text) returns int language sql stable security definer set search_path = '' as $$
  select (public.config_actual('publico') -> 'limites' ->> k)::int $$;
create or replace function public.es_aliado(p_local text) returns boolean language sql stable security definer set search_path = '' as $$
  select exists (select 1 from public.comercio where local_id = p_local and estado = 'APROBADO') $$;
create or replace function public.dolares(c bigint) returns text language sql immutable as $$ select '$' || trim(to_char(c / 100.0, 'FM999,999,990.00')) $$;
create or replace function public.yo() returns uuid language plpgsql stable as $$ begin if auth.uid() is null then raise exception 'Entra a tu cuenta para continuar.'; end if; return auth.uid(); end $$;
create or replace function public.administra(p_local text) returns boolean language sql stable security definer set search_path = '' as $$ select exists (select 1 from public.comercio where usuario_id = auth.uid() and local_id = p_local and estado = 'APROBADO') $$;

-- ─────────────────────────── dueños y revisores ───────────────────────────
-- Cada función de administración empieza con exige_dueno() o exige_equipo(). La seguridad está aquí, no en la app.
create or replace function public.mi_rol() returns text language sql stable security definer set search_path = '' as $$
  select rol from public.administrador where usuario_id = auth.uid() $$;
create or replace function public.exige_dueno() returns void language plpgsql stable security definer set search_path = '' as $$
begin if public.mi_rol() is distinct from 'DUENO' then raise exception 'Esta cuenta no tiene acceso.'; end if; end $$;
create or replace function public.exige_equipo() returns void language plpgsql stable security definer set search_path = '' as $$
begin if public.mi_rol() is null then raise exception 'Esta cuenta no tiene acceso.'; end if; end $$;
create or replace function public.anotar(p_accion text, p_detalle jsonb default '{}') returns void language sql security definer set search_path = '' as $$
  insert into public.bitacora (usuario_id, quien, accion, detalle)
  values (auth.uid(), coalesce((select usuario from public.perfil where id = auth.uid()), ''), p_accion, p_detalle) $$;

-- La configuración que lee la app. El canal de pruebas es solo para el equipo.
create or replace function public.config_publica(p_canal text default 'publico') returns jsonb language plpgsql stable security definer set search_path = '' as $$
begin
  if p_canal <> 'publico' then perform public.exige_equipo(); end if;
  return public.config_actual(p_canal);
end $$;
-- Publica una configuración completa en un canal. Siempre pide una nota y sube el número de versión.
create or replace function public.config_publicar(p_canal text, p_datos jsonb, p_nota text) returns int language plpgsql security definer set search_path = '' as $$
declare v int;
begin
  perform public.exige_dueno();
  if char_length(trim(coalesce(p_nota, ''))) < 3 then raise exception 'Escribe una nota que explique el cambio.'; end if;
  perform public.config_valida(p_datos);
  select coalesce(max((datos ->> 'version')::int), 0) + 1 into v from public.config_version;
  insert into public.config_version (canal, datos, nota, autor) values (p_canal, jsonb_set(p_datos, '{version}', to_jsonb(v)), trim(p_nota), auth.uid());
  perform public.anotar('CONFIG_' || upper(p_canal), jsonb_build_object('version', v, 'nota', trim(p_nota)));
  return v;
end $$;
-- Las mismas comprobaciones que hace la app: un error aquí dejaría al público con la configuración anterior.
create or replace function public.config_valida(d jsonb) returns void language plpgsql immutable set search_path = '' as $$
declare p jsonb := d -> 'puntos'; k text;
begin
  if (d ->> 'esquema')::int is distinct from 1 then raise exception 'Esta configuración es para otra versión de la app.'; end if;
  foreach k in array array['funciones', 'puntos', 'planes', 'limites', 'inicio', 'textos', 'version_minima_app', 'codigo_usado_centavos', 'parte_mall_pct', 'url_base'] loop
    if d -> k is null then raise exception 'Falta «%» en la configuración.', k; end if;
  end loop;
  foreach k in array array['puntos_por_dolar', 'puntos_por_dolar_descuento', 'solo_aliados', 'cupon_tope_porcentaje', 'cupon_tope_por_valor', 'auto_aprobar', 'revisar_desde_centavos', 'facturas_por_dia', 'aporte_fondo_pct', 'comision_pct'] loop
    if p -> k is null then raise exception 'Falta «%» en las reglas de puntos.', k; end if;
  end loop;
  if (p ->> 'puntos_por_dolar')::int not between 1 and 1000 or (p ->> 'puntos_por_dolar_descuento')::int not between 100 and 1000000
     or (p ->> 'puntos_por_dolar')::int * 2 > (p ->> 'puntos_por_dolar_descuento')::int then raise exception 'La regla de puntos no es válida.'; end if;
  if (p ->> 'cupon_tope_porcentaje')::int not between 1 and 100 or (p ->> 'facturas_por_dia')::int not between 1 and 100
     or (p ->> 'aporte_fondo_pct')::numeric not between 0 and 100 or (p ->> 'comision_pct')::numeric not between 0 and 100
     or (d ->> 'parte_mall_pct')::numeric not between 0 and 100 then raise exception 'Hay un porcentaje o un límite fuera de rango.'; end if;
  if (p ->> 'solo_aliados')::boolean is null or (p ->> 'auto_aprobar')::boolean is null or (p ->> 'cupon_tope_por_valor')::boolean is null
     or (d -> 'limites' ->> 'minimo_reporte')::int is null or (d -> 'limites' ->> 'minimo_reporte')::int < 10
     or (p ->> 'revisar_desde_centavos')::bigint < 0 or (d ->> 'codigo_usado_centavos')::bigint < 0 then raise exception 'La regla de puntos no es válida.'; end if;
exception when invalid_text_representation or numeric_value_out_of_range then raise exception 'La configuración tiene un valor que no es del tipo correcto.';
end $$;
create or replace function public.config_historial() returns jsonb language plpgsql stable security definer set search_path = '' as $$
begin
  perform public.exige_dueno();
  return (select coalesce(jsonb_agg(jsonb_build_object('id', v.id, 'canal', v.canal, 'datos', v.datos, 'nota', v.nota, 'autor', coalesce(p.usuario, ''), 'creado', (extract(epoch from v.creado) * 1000)::bigint) order by v.id desc), '[]')
    from (select * from public.config_version order by id desc limit 100) v left join public.perfil p on p.id = v.autor);
end $$;
-- Una función está abierta si está encendida para el público; el equipo puede probarla antes.
create or replace function public.encendida(k text) returns boolean language sql stable security definer set search_path = '' as $$
  select coalesce((public.config_actual('publico') -> 'funciones' ->> k)::boolean, false)
    or (public.mi_rol() is not null and coalesce((public.config_actual('pruebas') -> 'funciones' ->> k)::boolean, false)) $$;
create or replace function public.exige_funcion(k text) returns void language plpgsql stable security definer set search_path = '' as $$
begin if not public.encendida(k) then raise exception 'Esta función todavía no está disponible.'; end if; end $$;
-- a qué interruptor responde cada espacio o publicación
create or replace function public.funcion_de(p_tipo text) returns text language sql immutable set search_path = '' as $$
  select case p_tipo when 'CATEGORIA' then 'destacados' when 'PIN' then 'destacados' when 'NUEVO' then 'destacados' when 'PARADA' then 'parada_sugerida'
    when 'INICIO' then 'anuncios' when 'PATROCINIO' then 'anuncios' when 'SERVICIO' then 'anuncios' when 'AVISO' then 'avisos_mall' when 'EMPLEO' then 'empleos'
    when 'DISPONIBLE' then 'locales_disponibles' when 'BENEFICIO' then 'beneficios_banco' when 'FAVORITOS' then 'avisos_favoritos' end $$;
-- ¿el local está en la lista? Una lista vacía quiere decir todos.
create or replace function public.participa(p_locales text, p_local text) returns boolean language sql immutable set search_path = '' as $$
  select p_locales = '' or p_local = any (string_to_array(p_locales, ',')) $$;

-- cuenta nueva (correo, Google o Facebook): crea el perfil con un nombre libre
create or replace function public.al_registrar() returns trigger language plpgsql security definer set search_path = '' as $$
declare base text; n text; i int := 0;
begin
  base := left(regexp_replace(coalesce(new.raw_user_meta_data ->> 'usuario', new.raw_user_meta_data ->> 'name', split_part(coalesce(new.email, ''), '@', 1), ''), '[^[:alnum:]_.]+', '_', 'g'), 20);
  if char_length(base) < 3 then base := 'usuario'; end if; n := base;
  while exists (select 1 from public.perfil where lower(usuario) = lower(n)) loop i := i + 1; n := left(base, 15) || '_' || substr(md5(new.id::text || i), 1, 4); end loop;
  insert into public.perfil (id, usuario) values (new.id, n) on conflict do nothing; return new;
end $$;
drop trigger if exists rutamall_perfil on auth.users; create trigger rutamall_perfil after insert on auth.users for each row execute function public.al_registrar();

-- lo que escribe la gente: el servidor pone la firma, la hora y un límite diario
create or replace function public.sella() returns trigger language plpgsql security definer set search_path = '' as $$
declare n int; c text;
begin
  if auth.uid() is null then return new; end if;            -- cambios hechos desde el panel de Supabase
  new.usuario_id := auth.uid(); new.fecha := public.ahora_ms();
  select usuario into new.nombre from public.perfil where id = auth.uid();
  if tg_op = 'INSERT' then
    execute format('select count(*) from public.%I where usuario_id = $1 and fecha > $2 and id <> $3', tg_table_name) into n using auth.uid(), new.fecha - 86400000, new.id;
    if n >= 60 then raise exception 'Escribiste mucho hoy. Sigue mañana.'; end if;
  end if;
  if tg_table_name = 'resena' and tg_op = 'INSERT' then delete from public.resena where local_id = new.local_id and usuario_id = new.usuario_id and id <> new.id; end if;
  if tg_table_name in ('precio', 'comentario') then
    select nombre into c from public.comercio where usuario_id = auth.uid() and local_id = new.local_id and estado = 'APROBADO';
    if new.oficial and c is not null then new.nombre := c; else new.oficial := false; end if;
  end if;
  return new;
end $$;
do $$ declare t text; begin foreach t in array array['resena', 'comentario', 'precio'] loop
  execute format('drop trigger if exists sella on public.%I; create trigger sella before insert or update on public.%I for each row execute function public.sella()', t, t); end loop; end $$;

-- cuántas promociones publica un local al mes depende de su plan; editar o terminar una no cuenta
create or replace function public.promos_mes(p_local text) returns int language sql stable security definer set search_path = '' as $$
  select (p ->> 'promos_mes')::int from jsonb_array_elements(public.config_actual('publico') -> 'planes') with ordinality x (p, n)
    where p ->> 'id' = (select plan from public.suscripcion where local_id = p_local and public.ahora_pa()::date between desde and hasta)
       or (n = 1 and not exists (select 1 from public.suscripcion where local_id = p_local and public.ahora_pa()::date between desde and hasta)) limit 1 $$;
create or replace function public.cuida_promo() returns trigger language plpgsql security definer set search_path = '' as $$
declare tope int := public.promos_mes(new.local_id);
begin
  if auth.uid() is null then return new; end if;
  if tg_op = 'UPDATE' then new.creado := old.creado; new.local_id := old.local_id; new.mall_id := old.mall_id; return new; end if;
  new.creado := now();
  if tope is not null and not exists (select 1 from public.promo where id = new.id) and tope <= (select count(*) from public.promo
      where local_id = new.local_id and date_trunc('month', creado at time zone 'America/Panama') = date_trunc('month', public.ahora_pa())) then
    raise exception 'Tu plan permite % al mes. Cambia de plan para publicar más.', case when tope = 1 then '1 oferta' else tope || ' ofertas' end;
  end if;
  return new;
end $$;
drop trigger if exists cuida on public.promo; create trigger cuida before insert or update on public.promo for each row execute function public.cuida_promo();

-- una solicitud de comercio siempre entra pendiente; solo la aprueba el equipo, con admin_comercio()
create or replace function public.cuida_comercio() returns trigger language plpgsql security definer set search_path = '' as $$
begin
  if auth.uid() is null or current_setting('rutamall.equipo', true) = 'si' then return new; end if;
  new.usuario_id := auth.uid();
  if tg_op = 'INSERT' then new.estado := 'PENDIENTE'; new.creado := public.ahora_ms(); else new.estado := old.estado; new.local_id := old.local_id; new.mall_id := old.mall_id; new.creado := old.creado; end if;
  return new;
end $$;
drop trigger if exists cuida on public.comercio; create trigger cuida before insert or update on public.comercio for each row execute function public.cuida_comercio();

-- ─────────────────────────── permisos ───────────────────────────
do $$ declare t text; begin foreach t in array array['config', 'config_version', 'administrador', 'bitacora', 'posicion_oficial', 'suscripcion', 'cobro', 'fondo_movimiento', 'perfil', 'comercio', 'resena', 'comentario', 'precio', 'promo', 'correccion', 'factura', 'movimiento', 'cupon', 'cierre', 'canje',
    'ficha_local', 'foto_local', 'espacio', 'publicacion', 'campana', 'boleto', 'favorito', 'evento_dia', 'reporte_contenido'] loop
  execute format('alter table public.%I enable row level security; revoke all on public.%I from anon, authenticated', t, t); end loop;
  foreach t in array array['resena', 'comentario', 'precio'] loop
    execute format('grant select on public.%I to anon, authenticated; grant insert, update, delete on public.%I to authenticated', t, t);
    execute format('drop policy if exists ver on public.%I; create policy ver on public.%I for select using (true)', t, t);
    execute format('drop policy if exists crear on public.%I; create policy crear on public.%I for insert to authenticated with check (usuario_id = (select auth.uid()))', t, t);
    execute format('drop policy if exists editar on public.%I; create policy editar on public.%I for update to authenticated using (usuario_id = (select auth.uid())) with check (usuario_id = (select auth.uid()))', t, t);
    execute format('drop policy if exists quitar on public.%I; create policy quitar on public.%I for delete to authenticated using (usuario_id = (select auth.uid()))', t, t);
  end loop;
end $$;
grant select, insert, update, delete on public.comercio to authenticated;
drop policy if exists propio on public.comercio; create policy propio on public.comercio for all to authenticated using (usuario_id = (select auth.uid())) with check (usuario_id = (select auth.uid()));
grant select on public.promo to anon, authenticated; grant insert, update on public.promo to authenticated; -- no se borra: se termina
drop policy if exists ver on public.promo; create policy ver on public.promo for select using (activa or comercio_id = (select auth.uid()));
drop policy if exists crear on public.promo; create policy crear on public.promo for insert to authenticated with check (comercio_id = (select auth.uid()) and public.administra(local_id));
drop policy if exists editar on public.promo; create policy editar on public.promo for update to authenticated using (comercio_id = (select auth.uid())) with check (comercio_id = (select auth.uid()) and public.administra(local_id));
drop policy if exists quitar on public.promo;
grant select on public.factura to authenticated;             -- solo lectura: la suya o la de un local que administra
drop policy if exists ver on public.factura; create policy ver on public.factura for select to authenticated using (usuario_id = (select auth.uid()) or (estado = 'REVISION' and public.administra(local_id)));

-- lo aprobado y vigente lo lee cualquiera; lo demás, solo por funciones
grant select on public.ficha_local, public.foto_local, public.espacio, public.publicacion, public.campana to anon, authenticated;
drop policy if exists ver on public.ficha_local; create policy ver on public.ficha_local for select to anon, authenticated using (estado = 'APROBADA' and public.encendida('fichas_fotos'));
drop policy if exists mia on public.ficha_local; create policy mia on public.ficha_local for select to authenticated using (public.administra(local_id) or public.mi_rol() is not null);
drop policy if exists ver on public.foto_local; create policy ver on public.foto_local for select to anon, authenticated using (estado = 'APROBADA' and public.encendida('fichas_fotos'));
drop policy if exists mia on public.foto_local; create policy mia on public.foto_local for select to authenticated using (public.administra(local_id) or public.mi_rol() is not null);
drop policy if exists ver on public.espacio; create policy ver on public.espacio for select to anon, authenticated
  using (estado = 'PUBLICADO' and public.ahora_pa()::date between desde and hasta and public.encendida(public.funcion_de(tipo)));
drop policy if exists ver on public.publicacion; create policy ver on public.publicacion for select to anon, authenticated
  using (estado = 'PUBLICADO' and public.ahora_pa()::date between desde and hasta and public.encendida(public.funcion_de(tipo)));
-- una campaña terminada se sigue viendo un mes, para que cada quien revise sus boletos
drop policy if exists ver on public.campana; create policy ver on public.campana for select to anon, authenticated
  using (estado <> 'BORRADOR' and public.ahora_pa()::date between desde and hasta + 30 and public.encendida('campanas'));
grant select on public.boleto to authenticated;
drop policy if exists mio on public.boleto; create policy mio on public.boleto for select to authenticated using (usuario_id = (select auth.uid()));
grant select, insert, update, delete on public.favorito to authenticated;
drop policy if exists mio on public.favorito; create policy mio on public.favorito for all to authenticated using (usuario_id = (select auth.uid())) with check (usuario_id = (select auth.uid()));

-- ─────────────────────────── puntos ───────────────────────────
-- Vence códigos sin usar (devuelve sus puntos) y cierra los años terminados.
create or replace function public.poner_al_dia(u uuid) returns void language plpgsql security definer set search_path = '' as $$
declare c record; a int; s bigint; p int; n int; hoy date := public.ahora_pa()::date;
  tope int := public.ajuste('cupon_tope_porcentaje')::int; por_valor boolean := public.ajuste('cupon_tope_por_valor')::boolean;
begin
  perform pg_advisory_xact_lock(hashtextextended(u::text, 7));
  for c in update public.canje set estado = 'VENCIDO' where usuario_id = u and estado = 'ACTIVO' and vence < public.ahora_ms() returning * loop
    if c.tipo = 'PUNTOS' and c.puntos > 0 then
      insert into public.movimiento (usuario_id, puntos, fecha, tipo, detalle, ref) values (u, c.puntos, to_timestamp(c.creado / 1000.0) at time zone 'America/Panama', 'DEVOLUCION', 'Código ' || c.codigo || ' sin usar', c.id) on conflict do nothing;
    end if;
  end loop;
  for a in select distinct extract(year from fecha)::int from public.movimiento m where usuario_id = u and extract(year from fecha) < extract(year from hoy)
           and not exists (select 1 from public.cierre x where x.usuario_id = u and x.anio = extract(year from m.fecha)::int) order by 1 loop
    select greatest(coalesce(sum(puntos), 0), 0) into s from public.movimiento where usuario_id = u and extract(year from fecha) = a;
    -- los puntos que valen $1 dan 1 %, y cada cupón descuenta como máximo lo que valían esos puntos
    p := least(s / public.ajuste('puntos_por_dolar_descuento')::int, 100000)::int;
    while p > 0 loop
      n := least(p, tope);
      insert into public.cupon (usuario_id, porcentaje, anio, vence, tope_centavos)
        values (u, n, a, make_date(a + 1, 4, 30), case when por_valor then n * 100 end);
      p := p - n;
    end loop;
    if s > 0 then insert into public.movimiento (usuario_id, puntos, fecha, tipo, detalle) values (u, -s, make_timestamp(a, 12, 31, 23, 59, 59), 'CIERRE', 'Cierre ' || a || ': puntos convertidos en cupones'); end if;
    insert into public.cierre values (u, a, s);
  end loop;
end $$;

create or replace function public.saldo(u uuid) returns bigint language sql stable security definer set search_path = '' as $$
  select coalesce(sum(puntos), 0)::bigint from public.movimiento where usuario_id = u and extract(year from fecha) = extract(year from public.ahora_pa()) $$;

-- una factura aprobada suma sus puntos y anota en el fondo lo que debe la tienda
create or replace function public.sumar_factura(f public.factura) returns void language plpgsql security definer set search_path = '' as $$
declare detalle text := 'Compra de ' || public.dolares(f.centavos);
begin
  insert into public.boleto (campana_id, usuario_id, factura_id, cuantos, fecha)
    select c.id, f.usuario_id, f.id, least(f.centavos / c.centavos_boleto, 100000), public.ahora_ms() from public.campana c
    where c.mall_id = f.mall_id and c.estado = 'PUBLICADO' and f.fecha between c.desde and c.hasta and f.centavos >= c.centavos_boleto
      and public.participa(c.locales, f.local_id) and public.encendida('campanas') on conflict do nothing;
  if f.puntos = 0 then return; end if;   -- solo contaba para una campaña
  insert into public.movimiento (usuario_id, puntos, fecha, tipo, detalle, ref)
    values (f.usuario_id, f.puntos, public.ahora_pa(), 'COMPRA', f.comercio, f.id) on conflict do nothing;
  insert into public.fondo_movimiento (local_id, mall_id, tipo, centavos, fecha, detalle, ref)
    select f.local_id, f.mall_id, t, c, public.ahora_ms(), detalle, f.id
    from (values ('APORTE', round(f.centavos * public.ajuste('aporte_fondo_pct')::numeric / 100)),
                 ('COMISION', round(f.centavos * public.ajuste('comision_pct')::numeric / 100))) v (t, c)
    where c > 0 on conflict do nothing;
end $$;

create or replace function public.registrar_factura(p_id uuid, p_local text, p_mall text, p_comercio text, p_centavos bigint, p_fecha date, p_leido boolean, p_numero text default null, p_motivo text default '', p_huella text default null) returns jsonb language plpgsql security definer set search_path = '' as $$
declare u uuid := public.yo(); hoy date := public.ahora_pa()::date; h text; est text; mot text := coalesce(p_motivo, ''); hechas int; pts bigint; inicio bigint; f public.factura;
  suma boolean := public.encendida('puntos') and (public.es_aliado(p_local) or not public.ajuste('solo_aliados')::boolean);
  campana boolean := public.encendida('campanas') and exists (select 1 from public.campana c where c.mall_id = p_mall and c.estado = 'PUBLICADO' and p_fecha between c.desde and c.hasta and public.participa(c.locales, p_local));
begin
  if not campana then perform public.exige_funcion('puntos'); end if;
  perform public.poner_al_dia(u);
  if not suma and not campana then
    raise exception '% todavía no participa en el programa de puntos. Busca una tienda aliada.', coalesce(nullif(left(p_comercio, 80), ''), 'Esa tienda');
  end if;
  if coalesce(p_centavos, 0) <= 0 or p_centavos > 9999999 then raise exception 'Escribe el total de la compra.'; end if;
  if p_fecha > hoy then raise exception 'La fecha de la factura todavía no llega.'; end if;
  if p_fecha < hoy - 30 then raise exception 'Solo aceptamos facturas de los últimos 30 días.'; end if;
  if extract(year from p_fecha) < extract(year from hoy) then raise exception 'Esta compra es del año pasado y esos puntos ya cerraron.'; end if;
  inicio := (extract(epoch from hoy::timestamp at time zone 'America/Panama') * 1000)::bigint;
  select count(*), coalesce(sum(centavos) filter (where estado = 'APROBADA'), 0) into hechas, pts from public.factura where usuario_id = u and creado >= inicio;
  if hechas >= public.ajuste('facturas_por_dia')::int then raise exception 'Ya registraste % facturas hoy. Vuelve mañana.', hechas; end if;
  -- la huella se calcula aquí: la del teléfono no se cree
  h := encode(extensions.digest(case when char_length(coalesce(p_numero, '')) >= 20 then p_numero else concat_ws('|', p_local, p_centavos, p_fecha, upper(coalesce(p_numero, ''))) end, 'sha256'), 'hex');
  if exists (select 1 from public.factura where huella = h) then raise exception 'Esta factura ya fue registrada.'; end if;
  est := case when p_leido then 'APROBADA' else 'REVISION' end;
  -- mismo local, día y monto: puede ser la misma factura con el número mal leído (la factura electrónica, de 20 o más caracteres, no se confunde)
  if est = 'APROBADA' and char_length(coalesce(p_numero, '')) < 20 and exists (select 1 from public.factura where local_id = p_local and centavos = p_centavos and fecha = p_fecha and estado <> 'RECHAZADA') then est := 'REVISION'; mot := 'Ya hay otra factura del mismo local, día y monto.'; end if;
  if est = 'APROBADA' and not public.ajuste('auto_aprobar')::boolean then est := 'REVISION'; mot := 'El local la confirma antes de sumar.'; end if;
  if est = 'APROBADA' and p_centavos > public.ajuste('revisar_desde_centavos')::bigint then est := 'REVISION'; mot := 'Las compras grandes se revisan a mano.'; end if;
  if est = 'APROBADA' and pts + p_centavos > public.ajuste('puntos_por_dia')::bigint then est := 'REVISION'; mot := 'Pasaste el límite de puntos de hoy.'; end if;
  if est = 'APROBADA' and public.administra(p_local) then est := 'REVISION'; mot := 'Compraste en un local que administras.'; end if;
  insert into public.factura (id, usuario_id, local_id, mall_id, comercio, centavos, fecha, numero, huella, estado, motivo, creado, puntos)
    values (p_id, u, p_local, p_mall, left(p_comercio, 80), p_centavos, p_fecha, p_numero, h, est, mot, public.ahora_ms(),
            case when suma then p_centavos * public.ajuste('puntos_por_dolar')::int / 100 else 0 end) returning * into f;
  if est = 'APROBADA' then perform public.sumar_factura(f); end if;
  return jsonb_build_object('estado', est, 'motivo', mot, 'puntos', f.puntos, 'boletos', (select coalesce(sum(cuantos), 0) from public.boleto where factura_id = f.id));
end $$;

create or replace function public.revisar_factura(p_id uuid, p_aprobar boolean) returns void language plpgsql security definer set search_path = '' as $$
declare u uuid := public.yo(); f public.factura;
begin
  select * into f from public.factura where id = p_id for update;
  if f.id is null or not (public.administra(f.local_id) or public.mi_rol() is not null) then raise exception 'Solo el local puede revisar esta factura.'; end if;
  if f.usuario_id = u then raise exception 'No puedes aprobar tus propias facturas.'; end if;
  if f.estado <> 'REVISION' then return; end if;
  update public.factura set estado = case when p_aprobar then 'APROBADA' else 'RECHAZADA' end, motivo = case when p_aprobar then '' else 'El comercio no la reconoció.' end where id = p_id;
  if not public.administra(f.local_id) then perform public.anotar(case when p_aprobar then 'FACTURA_APROBADA' else 'FACTURA_RECHAZADA' end, jsonb_build_object('comercio', f.comercio, 'centavos', f.centavos, 'factura', f.id)); end if;
  if p_aprobar then perform public.poner_al_dia(f.usuario_id); perform public.sumar_factura(f); end if;
end $$;

create or replace function public.codigo_nuevo() returns text language plpgsql volatile set search_path = '' as $$
declare letras constant text := 'ABCDEFGHJKMNPQRSTUVWXYZ23456789'; b bytea := extensions.gen_random_bytes(16); r text := ''; i int := 0;
begin while char_length(r) < 8 loop if i > 15 then b := extensions.gen_random_bytes(16); i := 0; end if; if get_byte(b, i) < 248 then r := r || substr(letras, get_byte(b, i) % 31 + 1, 1); end if; i := i + 1; end loop;
  return 'RM-' || left(r, 4) || '-' || right(r, 4); end $$;

create or replace function public.crear_canje(p_tipo text, p_puntos bigint default 0, p_ref uuid default null) returns text language plpgsql security definer set search_path = '' as $$
declare u uuid := public.yo(); ms bigint := public.ahora_ms(); fin bigint; c public.cupon; p public.promo; v text; cid uuid := gen_random_uuid(); cod text := public.codigo_nuevo();
  bloque int := public.ajuste('puntos_por_dolar_descuento')::int; vale bigint := coalesce(p_puntos, 0) / public.ajuste('puntos_por_dolar_descuento')::int * 100;
begin
  perform public.exige_funcion(case when p_tipo = 'PROMO' then 'promos' else 'puntos' end);
  perform public.poner_al_dia(u);
  if p_tipo = 'PUNTOS' then
    if coalesce(p_puntos, 0) < bloque or p_puntos % bloque <> 0 then raise exception 'Los puntos se canjean de % en %.', to_char(bloque, 'FM999,999'), to_char(bloque, 'FM999,999'); end if;
    if public.saldo(u) < p_puntos then raise exception 'No tienes suficientes puntos.'; end if;
    fin := (extract(epoch from make_timestamp(extract(year from public.ahora_pa())::int, 12, 31, 23, 59, 0) at time zone 'America/Panama') * 1000)::bigint;
    insert into public.canje (id, codigo, usuario_id, tipo, valor, puntos, titulo, creado, vence) values (cid, cod, u, 'PUNTOS', vale, p_puntos, public.dolares(vale) || ' de descuento', ms, greatest(least(ms + 86400000, fin), ms + 60000));
    insert into public.movimiento (usuario_id, puntos, fecha, tipo, detalle, ref) values (u, -p_puntos, public.ahora_pa(), 'CANJE', 'Código ' || cod, cid);
    return cod;
  end if;
  select codigo into v from public.canje where usuario_id = u and ref = p_ref and estado = 'ACTIVO'; if v is not null then return v; end if;
  if p_tipo = 'CUPON' then
    select * into c from public.cupon where id = p_ref and usuario_id = u; if c.id is null then raise exception 'Ese cupón ya no existe.'; end if;
    if c.usado is not null then raise exception 'Ese cupón ya se usó.'; end if; if c.vence < public.ahora_pa()::date then raise exception 'Ese cupón venció el 30 de abril.'; end if;
    -- el tope va en el título para que lo vean el cliente y el cajero
    insert into public.canje (codigo, usuario_id, tipo, valor, ref, titulo, creado, vence, tope_centavos)
      values (cod, u, 'CUPON', c.porcentaje, c.id, c.porcentaje || ' % de descuento' || coalesce(', hasta ' || regexp_replace(public.dolares(c.tope_centavos), '\.00$', ''), ''), ms, ms + 86400000, c.tope_centavos);
  elsif p_tipo = 'PROMO' then
    select * into p from public.promo where id = p_ref; if p.id is null or not p.activa or p.hasta < ms or p.desde > ms then raise exception 'Esta promoción ya terminó.'; end if;
    insert into public.canje (codigo, usuario_id, tipo, valor, ref, titulo, local_id, creado, vence) values (cod, u, 'PROMO', p.valor, p.id, p.titulo, p.local_id, ms, least(ms + 7200000, p.hasta));
  else raise exception 'Tipo de canje desconocido.'; end if;
  return cod;
end $$;

create or replace function public.validar_codigo(p_codigo text, p_local text, p_compra bigint default 0) returns jsonb language plpgsql security definer set search_path = '' as $$
declare u uuid := public.yo(); c public.canje; n public.comercio; m bigint; compra bigint := greatest(coalesce(p_compra, 0), 0); d bigint := 0;
begin
  select * into n from public.comercio where usuario_id = u and local_id = p_local and estado = 'APROBADO';
  if n.id is null then raise exception 'Tu local todavía no está aprobado.'; end if;
  select * into c from public.canje where codigo = upper(p_codigo) for update;
  if c.id is null then raise exception 'Ese código no existe.'; end if;
  if c.estado = 'USADO' then raise exception 'Ese código ya se usó.'; end if;
  if c.estado = 'VENCIDO' or c.vence < public.ahora_ms() then raise exception 'Ese código venció.'; end if;
  if c.local_id is not null and c.local_id <> p_local then raise exception 'Ese código es de otra tienda.'; end if;
  if c.tipo = 'PROMO' then
    select minimo into m from public.promo where id = c.ref;
    if compra < coalesce(m, 0) then raise exception 'Esta promoción pide una compra mínima de %.', public.dolares(m); end if;
  elsif c.tipo = 'PUNTOS' then
    d := case when compra > 0 then least(c.valor, compra) else c.valor end;
  else
    if compra = 0 then raise exception 'Escribe el total de la compra para calcular el descuento del cupón.'; end if;
    d := least(compra * c.valor / 100, coalesce(c.tope_centavos, compra));
    update public.cupon set usado = public.ahora_ms(), donde = n.nombre where id = c.ref;
  end if;
  update public.canje set estado = 'USADO', usado_en = n.nombre where id = c.id;
  if d > 0 then
    insert into public.fondo_movimiento (local_id, mall_id, tipo, centavos, fecha, detalle, ref)
      values (p_local, n.mall_id, 'RECONOCIDO', -d, public.ahora_ms(), 'Código ' || c.codigo, c.id) on conflict do nothing;
  end if;
  -- cada código de promoción usado anota su cobro
  if c.tipo = 'PROMO' and (public.config_actual('publico') ->> 'codigo_usado_centavos')::bigint > 0 then
    insert into public.fondo_movimiento (local_id, mall_id, tipo, centavos, fecha, detalle, ref)
      values (p_local, n.mall_id, 'CODIGO', (public.config_actual('publico') ->> 'codigo_usado_centavos')::bigint, public.ahora_ms(), 'Código ' || c.codigo, c.id) on conflict do nothing;
  end if;
  if public.encendida('medicion') then perform public.contar(n.mall_id, 'USO_CODIGO', p_local, '', 1, public.ahora_pa()::date); end if;
  return jsonb_build_object('tipo', c.tipo, 'valor', c.valor, 'titulo', c.titulo, 'tope_centavos', c.tope_centavos, 'descuento', d);
end $$;

create or replace function public.mi_estado() returns jsonb language plpgsql security definer set search_path = '' as $$
declare u uuid := public.yo();
begin
  perform public.poner_al_dia(u);
  return jsonb_build_object(
    'movimientos', (select coalesce(jsonb_agg(jsonb_build_object('id', id, 'puntos', puntos, 'fecha', to_char(fecha, 'YYYY-MM-DD"T"HH24:MI:SS'), 'tipo', tipo, 'detalle', detalle, 'ref', ref)), '[]') from public.movimiento where usuario_id = u and extract(year from fecha) >= extract(year from public.ahora_pa()) - 1),
    'cupones', (select coalesce(jsonb_agg(to_jsonb(x) - 'usuario_id'), '[]') from public.cupon x where usuario_id = u and vence >= public.ahora_pa()::date - 60),
    'canjes', (select coalesce(jsonb_agg(to_jsonb(x) - 'usuario_id'), '[]') from (select * from public.canje where usuario_id = u order by creado desc limit 60) x),
    'cierres', (select coalesce(jsonb_agg(jsonb_build_object('anio', anio, 'sobrante', sobrante)), '[]') from public.cierre where usuario_id = u),
    'facturas', (select coalesce(jsonb_agg(to_jsonb(x) - 'usuario_id'), '[]') from (select * from public.factura where usuario_id = u order by creado desc limit 200) x));
end $$;

-- ─────────────────────────── cuenta y mapa ───────────────────────────
create or replace function public.cambiar_usuario(p_usuario text) returns void language plpgsql security definer set search_path = '' as $$
declare u uuid := public.yo(); n text := trim(p_usuario);
begin
  if n !~ '^[[:alnum:]_.]{3,20}$' then raise exception 'Usa de 3 a 20 letras, números, punto o guion bajo.'; end if;
  if exists (select 1 from public.perfil where lower(usuario) = lower(n) and id <> u) then raise exception 'Ese nombre de usuario ya está tomado.'; end if;
  update public.perfil set usuario = n where id = u;
  update public.resena set nombre = n where usuario_id = u; update public.comentario set nombre = n where usuario_id = u; update public.precio set nombre = n where usuario_id = u and not oficial;
end $$;
create or replace function public.mi_usuario() returns text language sql stable security definer set search_path = '' as $$ select usuario from public.perfil where id = auth.uid() $$;
create or replace function public.borrar_mi_cuenta() returns void language plpgsql security definer set search_path = '' as $$ begin delete from auth.users where id = public.yo(); end $$;

create or replace function public.proponer_posicion(p_local text, p_mall text, p_piso int, p_x double precision, p_y double precision) returns void language sql security definer set search_path = '' as $$
  insert into public.correccion values (public.yo(), p_local, p_mall, p_piso, p_x, p_y, now()) on conflict (usuario_id, local_id) do update set piso = excluded.piso, x = excluded.x, y = excluded.y, fecha = now() $$;
-- una posición se comparte cuando 3 personas distintas coinciden (mismo piso, a menos de 10 m); vale también la del propio local
create or replace function public.posiciones_confirmadas(p_mall text) returns jsonb language sql stable security definer set search_path = '' as $$
  with grupo as (select a.local_id, a.piso, a.usuario_id, count(*) n, avg(b.x) x, avg(b.y) y, exists (select 1 from public.comercio c where c.usuario_id = a.usuario_id and c.local_id = a.local_id and c.estado = 'APROBADO') dueno
      from public.correccion a join public.correccion b on b.local_id = a.local_id and b.piso = a.piso and (b.x - a.x) ^ 2 + (b.y - a.y) ^ 2 <= 100 where a.mall_id = p_mall group by a.local_id, a.piso, a.usuario_id),
  mejor as (select distinct on (local_id) * from grupo where n >= 3 or dueno order by local_id, dueno desc, n desc),
  -- lo que fijó alguien del equipo en el mall manda sobre todo lo demás
  todas as (select local_id, piso, x, y from public.posicion_oficial where mall_id = p_mall union all
    select local_id, piso, x, y from mejor m where not exists (select 1 from public.posicion_oficial o where o.local_id = m.local_id))
  select coalesce(jsonb_agg(jsonb_build_object('local_id', local_id, 'piso', piso, 'x', x, 'y', y)), '[]') from todas $$;

-- ─────────────────────────── ficha del local ───────────────────────────
-- Lo que manda un comercio espera la revisión del equipo; hasta entonces se sigue viendo lo anterior.
create or replace function public.exige_local(p_local text) returns void language plpgsql stable security definer set search_path = '' as $$
begin perform public.yo(); if not public.administra(p_local) then raise exception 'Solo el local puede hacer esto.'; end if; end $$;
create or replace function public.ficha_enviar(p_local text, p_mall text, p_descripcion text, p_whatsapp text, p_instagram text) returns void language plpgsql security definer set search_path = '' as $$
begin
  perform public.exige_funcion('fichas_fotos'); perform public.exige_local(p_local);
  delete from public.ficha_local where local_id = p_local and estado <> 'APROBADA';
  insert into public.ficha_local values (p_local, 'REVISION', p_mall, trim(p_descripcion), p_whatsapp, p_instagram, auth.uid(), public.ahora_ms());
end $$;
create or replace function public.foto_enviar(p_id uuid, p_local text, p_mall text, p_logo boolean) returns void language plpgsql security definer set search_path = '' as $$
declare tope int := public.limite('fotos_por_local'); n int;
begin
  perform public.exige_funcion('fichas_fotos'); perform public.exige_local(p_local);
  perform pg_advisory_xact_lock(hashtextextended(p_local, 8));
  delete from public.foto_local where local_id = p_local and (estado = 'RECHAZADA' or (p_logo and logo and estado = 'REVISION'));
  select count(*) into n from public.foto_local where local_id = p_local and not logo;
  if not p_logo and n >= tope then raise exception 'Ya tienes % fotos. Borra una para subir otra.', tope; end if;
  insert into public.foto_local values (p_id, p_local, p_mall, p_logo, n, 'REVISION', auth.uid(), public.ahora_ms());
end $$;
create or replace function public.foto_borrar(p_id uuid) returns void language plpgsql security definer set search_path = '' as $$
begin
  perform public.exige_local((select local_id from public.foto_local where id = p_id));
  delete from public.foto_local where id = p_id;
end $$;
-- Lo que un local ve de su relación con la app: plan, cobros y códigos usados
create or replace function public.mi_local(p_local text) returns jsonb language plpgsql stable security definer set search_path = '' as $$
begin
  perform public.exige_local(p_local);
  return jsonb_build_object(
    'plan', (select to_jsonb(s) - 'creado' - 'nota' from public.suscripcion s where local_id = p_local),
    'cobros', (select coalesce(jsonb_agg(jsonb_build_object('concepto', concepto, 'centavos', centavos, 'vence', vence, 'cobrado', cobrado) order by vence desc), '[]') from public.cobro where local_id = p_local),
    'fondo', (select coalesce(jsonb_agg(to_jsonb(f)), '[]') from (select * from public.fondo_movimiento where local_id = p_local order by fecha desc limit 500) f));
end $$;
-- Cualquiera con cuenta puede reportar; el equipo decide. El local no puede borrar una reseña.
create or replace function public.reportar(p_tipo text, p_ref uuid, p_local text, p_mall text, p_motivo text default '') returns void language plpgsql security definer set search_path = '' as $$
declare u uuid := public.yo();
begin
  if (select count(*) from public.reporte_contenido where usuario_id = u and creado > public.ahora_ms() - 86400000) >= 20 then raise exception 'Reportaste mucho hoy. Sigue mañana.'; end if;
  insert into public.reporte_contenido (tipo, ref, local_id, mall_id, motivo, usuario_id, creado) values (p_tipo, p_ref, p_local, p_mall, left(coalesce(p_motivo, ''), 200), u, public.ahora_ms()) on conflict do nothing;
end $$;
-- Todo lo que el servidor guarda de una persona, para que se lo lleve
create or replace function public.mis_datos() returns jsonb language plpgsql stable security definer set search_path = '' as $$
declare u uuid := public.yo(); t text; filas jsonb; todo jsonb;
begin
  select jsonb_build_object('usuario', p.usuario, 'correo', a.email, 'creado', p.creado) into todo from public.perfil p join auth.users a on a.id = p.id where p.id = u;
  foreach t in array array['resena', 'comentario', 'precio', 'factura', 'movimiento', 'cupon', 'cierre', 'canje', 'boleto', 'favorito', 'comercio', 'correccion', 'reporte_contenido'] loop
    execute format('select coalesce(jsonb_agg(to_jsonb(x) - ''usuario_id''), ''[]'') from public.%I x where usuario_id = $1', t) into filas using u;
    todo := todo || jsonb_build_object(t, filas);
  end loop;
  return todo || jsonb_build_object('promo', (select coalesce(jsonb_agg(to_jsonb(x) - 'comercio_id'), '[]') from public.promo x where comercio_id = u));
end $$;

-- ─────────────────────────── medición anónima ───────────────────────────
create or replace function public.contar(p_mall text, p_tipo text, p_local text, p_clave text, p_cuantos int, p_dia date) returns void language sql security definer set search_path = '' as $$
  insert into public.evento_dia values (p_dia, p_mall, p_tipo, p_local, p_clave, p_cuantos)
    on conflict (dia, mall_id, tipo, local_id, clave) do update set cuantos = least(evento_dia.cuantos::bigint + excluded.cuantos, 1000000000)::int $$;
-- Recibe totales de días terminados. No pide cuenta y no guarda quién los mandó.
create or replace function public.sumar_eventos(p_eventos jsonb) returns void language plpgsql security definer set search_path = '' as $$
declare e record; hoy date := public.ahora_pa()::date;
begin
  perform public.exige_funcion('medicion');
  if jsonb_array_length(p_eventos) > 500 then raise exception 'Demasiados totales en un envío.'; end if;
  for e in select * from jsonb_to_recordset(p_eventos) x (dia date, mall_id text, tipo text, local_id text, clave text, cuantos int) loop
    continue when e.dia not between hoy - 14 and hoy or coalesce(e.cuantos, 0) < 1 or char_length(e.mall_id) > 40 or char_length(coalesce(e.local_id, '')) > 80 or char_length(coalesce(e.clave, '')) > 40
      or e.tipo not in ('VIO_LOCAL', 'PIDIO_RUTA', 'LLEGO', 'VIO_OFERTA', 'BUSCO', 'BUSCO_CATEGORIA', 'BUSCO_SIN', 'VIO_ANUNCIO', 'TOCO_ANUNCIO', 'ESCANEO_QR', 'HORA')
      -- una búsqueda puede traer un teléfono o un correo: no se guarda
      or (e.tipo = 'BUSCO_SIN' and e.clave ~ '[0-9]{5}|@');
    perform public.contar(e.mall_id, e.tipo, coalesce(e.local_id, ''), lower(coalesce(e.clave, '')), least(e.cuantos, 500), e.dia);
  end loop;
end $$;
-- Resumen para el local: 7 y 30 días contra el periodo anterior. Con menos del mínimo no dice la cifra.
create or replace function public.reporte_local(p_local text) returns jsonb language plpgsql stable security definer set search_path = '' as $$
declare hoy date := public.ahora_pa()::date; minimo int := public.limite('minimo_reporte');
begin
  perform public.exige_funcion('medicion');
  if public.mi_rol() is null then perform public.exige_local(p_local); end if;
  return (select jsonb_agg(jsonb_build_object('tipo', t, 'dias', d, 'ahora', case when a >= minimo then a end, 'antes', case when b >= minimo then b end) order by d, t)
    from (select t, d, coalesce(sum(cuantos) filter (where dia > hoy - d), 0) a, coalesce(sum(cuantos) filter (where dia <= hoy - d), 0) b
      from unnest(array['VIO_LOCAL', 'PIDIO_RUTA', 'LLEGO', 'USO_CODIGO']) t cross join unnest(array[7, 30]) d
      left join public.evento_dia e on e.local_id = p_local and e.tipo = t and e.dia > hoy - 2 * d and e.dia <= hoy group by t, d) x);
end $$;

-- ─────────────────────────── app del Creador ───────────────────────────
-- Lo que espera una decisión: lo ve todo el equipo. Los cobros van aparte, solo para dueños.
create or replace function public.admin_hoy() returns jsonb language plpgsql stable security definer set search_path = '' as $$
begin
  perform public.exige_equipo();
  return jsonb_build_object(
    'comercios', (select coalesce(jsonb_agg(to_jsonb(c) order by c.creado), '[]') from public.comercio c where estado = 'PENDIENTE'),
    'facturas', (select coalesce(jsonb_agg(jsonb_build_object('id', f.id, 'usuario_id', f.usuario_id, 'quien', coalesce(p.usuario, ''), 'local_id', f.local_id, 'mall_id', f.mall_id, 'comercio', f.comercio,
        'centavos', f.centavos, 'fecha', f.fecha, 'numero', f.numero, 'motivo', f.motivo) order by f.creado), '[]')
      from (select * from public.factura where estado = 'REVISION' order by creado limit 200) f left join public.perfil p on p.id = f.usuario_id),
    'fichas', (select coalesce(jsonb_agg(to_jsonb(x) - 'autor' order by fecha), '[]') from public.ficha_local x where estado = 'REVISION'),
    'fotos', (select coalesce(jsonb_agg(to_jsonb(x) - 'autor' order by fecha), '[]') from public.foto_local x where estado = 'REVISION'),
    'reportes', (select coalesce(jsonb_agg(to_jsonb(r) order by r.creado), '[]') from (
      select r.tipo, r.ref, r.local_id, r.mall_id, count(*) personas, max(r.motivo) motivo, min(r.creado) creado,
        coalesce(max(a.texto), max(b.texto), max(c.producto || ' · ' || public.dolares(c.centavos)), '') texto, coalesce(max(a.nombre), max(b.nombre), max(c.nombre), '') autor
      from public.reporte_contenido r left join public.resena a on r.tipo = 'RESENA' and a.id = r.ref left join public.comentario b on r.tipo = 'COMENTARIO' and b.id = r.ref
        left join public.precio c on r.tipo = 'PRECIO' and c.id = r.ref group by r.tipo, r.ref, r.local_id, r.mall_id) r),
    'posiciones', (select coalesce(jsonb_agg(jsonb_build_object('local_id', local_id, 'mall_id', mall_id, 'piso', piso, 'x', x, 'y', y, 'personas', n)), '[]') from (
      select distinct on (a.local_id) a.local_id, a.mall_id, a.piso, count(*) n, avg(b.x) x, avg(b.y) y
      from public.correccion a join public.correccion b on b.local_id = a.local_id and b.piso = a.piso and (b.x - a.x) ^ 2 + (b.y - a.y) ^ 2 <= 100
      group by a.local_id, a.mall_id, a.piso, a.usuario_id order by a.local_id, n desc) g));
end $$;

create or replace function public.admin_comercio(p_id uuid, p_aprobar boolean) returns void language plpgsql security definer set search_path = '' as $$
declare c public.comercio;
begin
  perform public.exige_equipo();
  select * into c from public.comercio where id = p_id for update;
  if c.id is null then raise exception 'Esa solicitud ya no existe.'; end if;
  if c.usuario_id = auth.uid() and public.mi_rol() <> 'DUENO' then raise exception 'No puedes aprobar tu propio local.'; end if;
  perform set_config('rutamall.equipo', 'si', true);
  update public.comercio set estado = case when p_aprobar then 'APROBADO' else 'RECHAZADO' end where id = p_id;
  perform set_config('rutamall.equipo', '', true);
  perform public.anotar(case when p_aprobar then 'COMERCIO_APROBADO' else 'COMERCIO_RECHAZADO' end, jsonb_build_object('nombre', c.nombre, 'local', c.local_id));
end $$;

-- Fija la posición de un local, o descarta la que propuso la gente.
create or replace function public.admin_posicion(p_local text, p_mall text, p_piso int, p_x double precision, p_y double precision, p_aceptar boolean default true) returns void language plpgsql security definer set search_path = '' as $$
begin
  perform public.exige_equipo();
  if p_aceptar then
    insert into public.posicion_oficial values (p_local, p_mall, p_piso, p_x, p_y, auth.uid(), now())
      on conflict (local_id) do update set mall_id = excluded.mall_id, piso = excluded.piso, x = excluded.x, y = excluded.y, autor = excluded.autor, fecha = now();
    delete from public.correccion where local_id = p_local;
  else
    delete from public.correccion where local_id = p_local and piso = p_piso and (x - p_x) ^ 2 + (y - p_y) ^ 2 <= 225;
  end if;
  perform public.anotar(case when p_aceptar then 'POSICION_FIJADA' else 'POSICION_DESCARTADA' end, jsonb_build_object('local', p_local, 'mall', p_mall));
end $$;

create or replace function public.admin_ficha(p_local text, p_aprobar boolean) returns void language plpgsql security definer set search_path = '' as $$
declare f public.ficha_local;
begin
  perform public.exige_equipo();
  select * into f from public.ficha_local where local_id = p_local and estado = 'REVISION' for update;
  if f.local_id is null then return; end if;
  if f.autor = auth.uid() and public.mi_rol() <> 'DUENO' then raise exception 'No puedes aprobar lo de tu propio local.'; end if;
  delete from public.ficha_local where local_id = p_local and estado = case when p_aprobar then 'APROBADA' else 'RECHAZADA' end;
  update public.ficha_local set estado = case when p_aprobar then 'APROBADA' else 'RECHAZADA' end where local_id = p_local and estado = 'REVISION';
  perform public.anotar(case when p_aprobar then 'FICHA_APROBADA' else 'FICHA_RECHAZADA' end, jsonb_build_object('local', p_local));
end $$;
create or replace function public.admin_foto(p_id uuid, p_aprobar boolean) returns void language plpgsql security definer set search_path = '' as $$
declare f public.foto_local;
begin
  perform public.exige_equipo();
  select * into f from public.foto_local where id = p_id for update;
  if f.id is null or f.estado <> 'REVISION' then return; end if;
  if f.autor = auth.uid() and public.mi_rol() <> 'DUENO' then raise exception 'No puedes aprobar lo de tu propio local.'; end if;
  if p_aprobar and f.logo then delete from public.foto_local where local_id = f.local_id and logo and estado = 'APROBADA'; end if;
  update public.foto_local set estado = case when p_aprobar then 'APROBADA' else 'RECHAZADA' end where id = p_id;
  perform public.anotar(case when p_aprobar then 'FOTO_APROBADA' else 'FOTO_RECHAZADA' end, jsonb_build_object('local', f.local_id));
end $$;
-- Decide sobre algo reportado: quitarlo, o dejarlo y cerrar los reportes.
create or replace function public.admin_reporte(p_tipo text, p_ref uuid, p_quitar boolean) returns void language plpgsql security definer set search_path = '' as $$
declare r public.reporte_contenido;
begin
  perform public.exige_equipo();
  select * into r from public.reporte_contenido where tipo = p_tipo and ref = p_ref limit 1;
  if r.id is null then return; end if;
  if public.mi_rol() <> 'DUENO' and public.administra(r.local_id) then raise exception 'No puedes decidir sobre tu propio local.'; end if;
  if p_quitar then
    execute format('delete from public.%I where id = $1', case p_tipo when 'RESENA' then 'resena' when 'COMENTARIO' then 'comentario' when 'PRECIO' then 'precio' else 'foto_local' end) using p_ref;
  end if;
  delete from public.reporte_contenido where tipo = p_tipo and ref = p_ref;
  perform public.anotar(case when p_quitar then 'CONTENIDO_QUITADO' else 'CONTENIDO_SE_QUEDA' end, jsonb_build_object('tipo', p_tipo, 'local', r.local_id));
end $$;

-- Lo comercial: solo dueños. Un borrador se puede borrar; lo publicado se termina y queda en el historial.
create or replace function public.admin_comercial() returns jsonb language plpgsql stable security definer set search_path = '' as $$
begin
  perform public.exige_dueno();
  return jsonb_build_object(
    'espacios', (select coalesce(jsonb_agg(to_jsonb(e) - 'creado' order by e.desde), '[]') from public.espacio e),
    'publicaciones', (select coalesce(jsonb_agg(to_jsonb(p) - 'creado' order by p.desde), '[]') from public.publicacion p),
    'campanas', (select coalesce(jsonb_agg(to_jsonb(c) - 'creado' order by c.desde), '[]') from public.campana c));
end $$;
create or replace function public.admin_espacio(p_espacio jsonb) returns void language plpgsql security definer set search_path = '' as $$
declare e public.espacio;
begin
  perform public.exige_dueno();
  e := jsonb_populate_record(null::public.espacio, p_espacio); e.creado := now(); e.texto := coalesce(e.texto, ''); e.destino := coalesce(e.destino, ''); e.imagen := coalesce(e.imagen, false);
  insert into public.espacio select e.* on conflict (id) do update set clave = excluded.clave, local_id = excluded.local_id, titulo = excluded.titulo, texto = excluded.texto,
    destino = excluded.destino, imagen = excluded.imagen, desde = excluded.desde, hasta = excluded.hasta, estado = excluded.estado;
  perform public.anotar('ESPACIO_' || e.estado, jsonb_build_object('mall', e.mall_id, 'tipo', e.tipo, 'titulo', e.titulo, 'desde', e.desde, 'hasta', e.hasta));
exception when exclusion_violation then raise exception 'Ese espacio ya está ocupado en esas fechas.';
end $$;
create or replace function public.admin_publicacion(p_publicacion jsonb) returns void language plpgsql security definer set search_path = '' as $$
declare p public.publicacion; tope int := public.limite('avisos_local_mes');
begin
  perform public.exige_dueno();
  p := jsonb_populate_record(null::public.publicacion, p_publicacion); p.creado := now(); p.detalle := coalesce(p.detalle, ''); p.contacto := coalesce(p.contacto, '');
  p.locales := coalesce(p.locales, ''); p.pagado := coalesce(p.pagado, false);
  if p.tipo = 'FAVORITOS' and p.estado = 'PUBLICADO' and tope <= (select count(*) from public.publicacion x where x.tipo = 'FAVORITOS' and x.local_id = p.local_id and x.id <> p.id and x.estado <> 'BORRADOR'
      and date_trunc('month', x.desde) = date_trunc('month', p.desde)) then raise exception 'Ese local ya mandó su aviso de este mes.'; end if;
  insert into public.publicacion select p.* on conflict (id) do update set local_id = excluded.local_id, titulo = excluded.titulo, detalle = excluded.detalle, contacto = excluded.contacto, desde = excluded.desde,
    hasta = excluded.hasta, piso = excluded.piso, x = excluded.x, y = excluded.y, metros = excluded.metros, locales = excluded.locales, pagado = excluded.pagado, estado = excluded.estado;
  perform public.anotar('PUBLICACION_' || p.estado, jsonb_build_object('mall', p.mall_id, 'tipo', p.tipo, 'titulo', p.titulo));
end $$;
create or replace function public.admin_campana(p_campana jsonb) returns void language plpgsql security definer set search_path = '' as $$
declare c public.campana;
begin
  perform public.exige_dueno();
  c := jsonb_populate_record(null::public.campana, p_campana); c.creado := now(); c.detalle := coalesce(c.detalle, ''); c.locales := coalesce(c.locales, ''); c.permiso := coalesce(trim(c.permiso), ''); c.autorizada := coalesce(c.autorizada, false);
  if exists (select 1 from public.boleto where campana_id = c.id) and exists (select 1 from public.campana x where x.id = c.id and (x.centavos_boleto, x.locales, x.desde) is distinct from (c.centavos_boleto, c.locales, c.desde)) then
    raise exception 'Ya hay boletos de esta campaña: no se pueden cambiar las reglas.'; end if;
  insert into public.campana select c.* on conflict (id) do update set nombre = excluded.nombre, detalle = excluded.detalle, desde = excluded.desde, hasta = excluded.hasta, centavos_boleto = excluded.centavos_boleto,
    locales = excluded.locales, permiso = excluded.permiso, autorizada = excluded.autorizada, estado = excluded.estado;
  perform public.anotar('CAMPANA_' || c.estado, jsonb_build_object('mall', c.mall_id, 'nombre', c.nombre, 'permiso', c.permiso));
exception when check_violation then raise exception 'Para publicarla hace falta la autorización de la Junta de Control de Juegos y su número.';
end $$;
create or replace function public.admin_borrador_borrar(p_tipo text, p_id uuid) returns void language plpgsql security definer set search_path = '' as $$
begin
  perform public.exige_dueno();
  if p_tipo not in ('espacio', 'publicacion', 'campana') then raise exception 'No se puede borrar eso.'; end if;
  execute format($q$delete from public.%I where id = $1 and estado = 'BORRADOR'$q$, p_tipo) using p_id;
  perform public.anotar('BORRADOR_BORRADO', jsonb_build_object('tipo', p_tipo));
end $$;
-- Lista de boletos para quien haga el sorteo. Trae el correo porque es con lo que se avisa al ganador.
create or replace function public.admin_boletos(p_campana uuid) returns jsonb language plpgsql security definer set search_path = '' as $$
begin
  perform public.exige_dueno();
  perform public.anotar('BOLETOS_EXPORTADOS', jsonb_build_object('campana', p_campana));
  return (select coalesce(jsonb_agg(jsonb_build_object('usuario', coalesce(p.usuario, ''), 'correo', coalesce(a.email, ''), 'comercio', f.comercio, 'fecha', f.fecha, 'centavos', f.centavos, 'cuantos', b.cuantos) order by b.fecha), '[]')
    from public.boleto b join public.factura f on f.id = b.factura_id join auth.users a on a.id = b.usuario_id left join public.perfil p on p.id = b.usuario_id where b.campana_id = p_campana);
end $$;
-- Códigos usados por local y mes: lo que se puede pasar a cobros
create or replace function public.admin_codigos() returns jsonb language plpgsql stable security definer set search_path = '' as $$
begin
  perform public.exige_dueno();
  return (select coalesce(jsonb_agg(to_jsonb(x) order by x.mes desc, x.local_id), '[]') from (select local_id, mall_id, to_char(to_timestamp(fecha / 1000) at time zone 'America/Panama', 'YYYY-MM') mes, count(*) cuantos, sum(centavos) centavos
    from public.fondo_movimiento where tipo = 'CODIGO' group by 1, 2, 3) x);
end $$;
-- Totales de la medición. Las búsquedas sin resultado que casi nadie hizo se juntan, sin decir qué escribieron.
create or replace function public.admin_eventos(p_desde date, p_hasta date) returns jsonb language plpgsql stable security definer set search_path = '' as $$
declare minimo int := public.limite('minimo_reporte');
begin
  perform public.exige_dueno();
  return (select coalesce(jsonb_agg(to_jsonb(x)), '[]') from (
    select mes, mall_id, tipo, local_id, case when tipo = 'BUSCO_SIN' and total < minimo then '' else clave end clave, sum(cuantos) cuantos
    from (select to_char(dia, 'YYYY-MM') mes, mall_id, tipo, local_id, clave, cuantos, sum(cuantos) over (partition by mall_id, tipo, clave) total from public.evento_dia where dia between p_desde and p_hasta) e
    group by 1, 2, 3, 4, 5) x);
end $$;

create or replace function public.admin_aliados() returns jsonb language plpgsql stable security definer set search_path = '' as $$
begin
  perform public.exige_equipo();
  return jsonb_build_object(
    'comercios', (select coalesce(jsonb_agg(to_jsonb(c) order by c.nombre), '[]') from public.comercio c),
    'planes', (select coalesce(jsonb_agg(to_jsonb(s) - 'creado'), '[]') from public.suscripcion s));
end $$;
create or replace function public.admin_suscripcion(p_local text, p_mall text, p_plan text, p_desde date, p_hasta date, p_nota text default '') returns void language plpgsql security definer set search_path = '' as $$
begin
  perform public.exige_dueno();
  if not exists (select 1 from jsonb_array_elements(public.config_actual('publico') -> 'planes') p where p ->> 'id' = p_plan) then raise exception 'Ese plan no existe en la configuración.'; end if;
  insert into public.suscripcion (local_id, mall_id, plan, desde, hasta, nota) values (p_local, p_mall, p_plan, p_desde, p_hasta, coalesce(p_nota, ''))
    on conflict (local_id) do update set mall_id = excluded.mall_id, plan = excluded.plan, desde = excluded.desde, hasta = excluded.hasta, nota = excluded.nota;
  perform public.anotar('PLAN', jsonb_build_object('local', p_local, 'plan', p_plan, 'hasta', p_hasta));
end $$;

-- Dinero, equipo y bitácora: solo dueños.
create or replace function public.admin_cobros() returns jsonb language plpgsql stable security definer set search_path = '' as $$
begin
  perform public.exige_dueno();
  return (select coalesce(jsonb_agg(to_jsonb(c) - 'creado' order by c.vence), '[]') from public.cobro c);
end $$;
create or replace function public.admin_cobro(p_cobro jsonb) returns void language plpgsql security definer set search_path = '' as $$
declare c public.cobro;
begin
  perform public.exige_dueno();
  c := jsonb_populate_record(null::public.cobro, p_cobro); c.nota := coalesce(c.nota, ''); c.creado := now();
  insert into public.cobro select c.* on conflict (id) do update set mall_id = excluded.mall_id, local_id = excluded.local_id, cliente = excluded.cliente, concepto = excluded.concepto,
    centavos = excluded.centavos, vence = excluded.vence, cobrado = excluded.cobrado, nota = excluded.nota;
  perform public.anotar('COBRO', jsonb_build_object('cliente', c.cliente, 'centavos', c.centavos, 'cobrado', c.cobrado));
end $$;
create or replace function public.admin_cobro_borrar(p_id uuid) returns void language plpgsql security definer set search_path = '' as $$
declare c public.cobro;
begin
  perform public.exige_dueno();
  delete from public.cobro where id = p_id returning * into c;
  if c.id is not null then perform public.anotar('COBRO_BORRADO', jsonb_build_object('cliente', c.cliente, 'centavos', c.centavos, 'concepto', c.concepto)); end if;
end $$;
create or replace function public.admin_equipo() returns jsonb language plpgsql stable security definer set search_path = '' as $$
begin
  perform public.exige_dueno();
  return (select coalesce(jsonb_agg(jsonb_build_object('id', a.usuario_id, 'usuario', coalesce(p.usuario, ''), 'correo', u.email, 'rol', a.rol) order by a.rol, a.creado), '[]')
    from public.administrador a join auth.users u on u.id = a.usuario_id left join public.perfil p on p.id = a.usuario_id);
end $$;
create or replace function public.admin_equipo_poner(p_correo text, p_rol text) returns void language plpgsql security definer set search_path = '' as $$
declare u uuid;
begin
  perform public.exige_dueno();
  if p_rol not in ('DUENO', 'REVISOR') then raise exception 'Ese rol no existe.'; end if;
  -- sin confirmar, el correo podría ser de otra persona
  select id into u from auth.users where lower(email) = lower(trim(p_correo)) and email_confirmed_at is not null;
  if u is null then raise exception 'No hay una cuenta confirmada con ese correo. Pídele que la cree primero en la app.'; end if;
  insert into public.administrador (usuario_id, rol) values (u, p_rol) on conflict (usuario_id) do update set rol = excluded.rol;
  perform public.anotar('EQUIPO', jsonb_build_object('correo', lower(trim(p_correo)), 'rol', p_rol));
end $$;
create or replace function public.admin_equipo_quitar(p_usuario uuid) returns void language plpgsql security definer set search_path = '' as $$
declare correo text;
begin
  perform public.exige_dueno();
  select email into correo from auth.users where id = p_usuario;
  delete from public.administrador where usuario_id = p_usuario;
  perform public.anotar('EQUIPO_QUITADO', jsonb_build_object('correo', correo));
end $$;
-- Ni una función, ni borrar la cuenta, ni el panel pueden dejar la app sin dueño.
create or replace function public.cuida_dueno() returns trigger language plpgsql security definer set search_path = '' as $$
begin
  perform pg_advisory_xact_lock(7262001);  -- dos dueños que se quitan a la vez
  if old.rol = 'DUENO' and (tg_op = 'DELETE' or new.rol <> 'DUENO') and not exists (select 1 from public.administrador where rol = 'DUENO' and usuario_id <> old.usuario_id) then
    raise exception 'No se puede quitar al último dueño. Agrega otro primero.'; end if;
  return case when tg_op = 'DELETE' then old else new end;
end $$;
drop trigger if exists cuida on public.administrador; create trigger cuida before update or delete on public.administrador for each row execute function public.cuida_dueno();
create or replace function public.admin_bitacora() returns jsonb language plpgsql stable security definer set search_path = '' as $$
begin
  perform public.exige_dueno();
  return (select coalesce(jsonb_agg(jsonb_build_object('id', id, 'creado', (extract(epoch from creado) * 1000)::bigint, 'quien', quien, 'accion', accion, 'detalle', detalle) order by id desc), '[]')
    from (select * from public.bitacora order by id desc limit 300) b);
end $$;

-- Nadie ejecuta nada salvo lo que las apps necesitan. Las funciones nuevas nacen cerradas: hay que agregarlas aquí.
do $$ declare f record;
  con_cuenta constant text[] := array['registrar_factura', 'revisar_factura', 'crear_canje', 'validar_codigo', 'mi_estado', 'cambiar_usuario', 'mi_usuario',
    'borrar_mi_cuenta', 'proponer_posicion', 'administra', 'mi_rol', 'config_publicar', 'config_historial',
    'admin_hoy', 'admin_comercio', 'admin_posicion', 'admin_aliados', 'admin_suscripcion', 'admin_cobros', 'admin_cobro', 'admin_cobro_borrar', 'admin_equipo', 'admin_equipo_poner',
    'admin_equipo_quitar', 'admin_bitacora', 'ficha_enviar', 'foto_enviar', 'foto_borrar', 'mi_local', 'reportar', 'mis_datos', 'reporte_local',
    'admin_ficha', 'admin_foto', 'admin_reporte', 'admin_comercial', 'admin_espacio', 'admin_publicacion', 'admin_campana', 'admin_borrador_borrar', 'admin_boletos', 'admin_codigos', 'admin_eventos'];
  -- encendida, funcion_de y ahora_pa las usan las reglas de lectura
  sin_cuenta constant text[] := array['posiciones_confirmadas', 'config_publica', 'sumar_eventos', 'encendida', 'funcion_de', 'ahora_pa'];
begin
  for f in select p.oid::regprocedure s, p.proname n from pg_proc p where p.pronamespace = 'public'::regnamespace and p.prokind = 'f'
      and pg_get_userbyid(p.proowner) = current_user and not exists (select 1 from pg_depend d where d.objid = p.oid and d.deptype = 'e') loop
    execute format('revoke all on function %s from public, anon, authenticated', f.s);
    if f.n = any (con_cuenta) then execute format('grant execute on function %s to authenticated', f.s); end if;
    if f.n = any (sin_cuenta) then execute format('grant execute on function %s to anon, authenticated', f.s); end if;
  end loop;
end $$;

-- ─────────────────────────── fotos de facturas (privadas) ───────────────────────────
insert into storage.buckets (id, name, public, file_size_limit, allowed_mime_types) values ('facturas', 'facturas', false, 6291456, array['image/jpeg']) on conflict (id) do nothing;
drop policy if exists rutamall_suya on storage.objects; create policy rutamall_suya on storage.objects for all to authenticated using (bucket_id = 'facturas' and (storage.foldername(name))[1] = (select auth.uid())::text) with check (bucket_id = 'facturas' and (storage.foldername(name))[1] = (select auth.uid())::text);
drop policy if exists rutamall_revisa on storage.objects; create policy rutamall_revisa on storage.objects for select to authenticated using (bucket_id = 'facturas' and exists (select 1 from public.factura f where f.usuario_id || '/' || f.id || '.jpg' = name and f.estado = 'REVISION' and (public.administra(f.local_id) or public.mi_rol() is not null)));

-- ─────────────────────────── fotos de los locales y anuncios ───────────────────────────
-- Carpeta = el local, o «anuncios». Quién puede ver cada una lo deciden las reglas de foto_local y espacio.
insert into storage.buckets (id, name, public, file_size_limit, allowed_mime_types) values ('locales', 'locales', false, 3145728, array['image/jpeg']) on conflict (id) do nothing;
drop policy if exists rutamall_foto on storage.objects; create policy rutamall_foto on storage.objects for select to anon, authenticated using (bucket_id = 'locales' and (
  exists (select 1 from public.foto_local f where f.local_id || '/' || f.id || '.jpg' = name) or exists (select 1 from public.espacio e where e.imagen and 'anuncios/' || e.id || '.jpg' = name)));
drop policy if exists rutamall_local on storage.objects; create policy rutamall_local on storage.objects for all to authenticated
  using (bucket_id = 'locales' and public.administra((storage.foldername(name))[1])) with check (bucket_id = 'locales' and public.administra((storage.foldername(name))[1]));
drop policy if exists rutamall_anuncio on storage.objects; create policy rutamall_anuncio on storage.objects for all to authenticated
  using (bucket_id = 'locales' and (storage.foldername(name))[1] = 'anuncios' and public.mi_rol() = 'DUENO') with check (bucket_id = 'locales' and (storage.foldername(name))[1] = 'anuncios' and public.mi_rol() = 'DUENO');
