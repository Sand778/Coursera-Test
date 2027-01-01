-- Prueba el esquema en un Postgres vacío que imita a Supabase:  servidor/probar.sh
\set ON_ERROR_STOP on
create or replace function pg_temp.soy(u text) returns void language sql as $$ select set_config('request.jwt.claim.sub', u, false) $$;
create or replace function pg_temp.igual(q text, a anyelement, b anyelement) returns void language plpgsql as $$ begin if a is distinct from b then raise exception 'FALLA %: % en vez de %', q, a, b; end if; raise notice 'bien · %', q; end $$;
create or replace function pg_temp.falla(q text, sql text, parte text) returns void language plpgsql as $$ begin begin execute sql; exception when others then if sqlerrm not ilike '%' || parte || '%' then raise exception 'FALLA %: otro error: %', q, sqlerrm; end if; raise notice 'bien · %', q; return; end; raise exception 'FALLA %: se permitió', q; end $$;
insert into auth.users (id, email, raw_user_meta_data) values ('00000000-0000-0000-0000-00000000000a', 'ana@x.com', '{"usuario":"Ana"}'), ('00000000-0000-0000-0000-00000000000b', 'beto@x.com', '{"name":"Ana"}'), ('00000000-0000-0000-0000-00000000000c', 'tienda@x.com', '{}'), ('00000000-0000-0000-0000-00000000000d', 'd@x.com', '{}');
select pg_temp.igual('nombres únicos', (select count(distinct lower(usuario))::int from perfil), 4);
grant usage on schema public, auth, extensions, storage to authenticated, anon;
\set A '\'00000000-0000-0000-0000-00000000000a\''
\set B '\'00000000-0000-0000-0000-00000000000b\''
\set C '\'00000000-0000-0000-0000-00000000000c\''

-- valores iniciales
select pg_temp.igual('E7 · las facturas no se aprueban solas al empezar', ajuste('auto_aprobar'), 'false');
select pg_temp.igual('la regla inicial devuelve 1 %', ajuste('puntos_por_dolar'), '10');
select pg_temp.igual('el programa de puntos nace apagado', config_actual('publico') -> 'funciones' ->> 'puntos', 'false');
select pg_temp.igual('en pruebas todo nace encendido', (select bool_and(v::boolean) from jsonb_each_text(config_actual('pruebas') -> 'funciones') x (k, v)), true);
set role authenticated; select pg_temp.soy(:A);
select pg_temp.falla('con los puntos apagados no se registran facturas', $$select registrar_factura(gen_random_uuid(), 'l1', 'metromall', 'Tacos', 1000, (now() at time zone 'America/Panama')::date, true, 'N1')$$, 'no está disponible');
reset role; select pg_temp.soy('');
-- el resto usa la regla con la que nació la app: 1 centavo = 1 punto y aprobación automática
insert into config_version (canal, datos) select 'publico', config_actual('publico') || jsonb_build_object('puntos', config_actual('publico') -> 'puntos' || '{"puntos_por_dolar": 100, "auto_aprobar": true}', 'funciones', config_actual('publico') -> 'funciones' || '{"puntos": true, "promos": true}');
insert into comercio values (gen_random_uuid(), '00000000-0000-0000-0000-00000000000d', 'l1', 'metromall', 'Tacos', '6000-0000', 'APROBADO', 1);

set role authenticated; select pg_temp.soy(:A);
-- reseñas: la firma la pone el servidor
insert into resena values (gen_random_uuid(), 'l1', 'metromall', :A, 'Presidente', 5, 'Bien', 1);
select pg_temp.igual('no se puede firmar con otro nombre', (select nombre from resena), 'Ana');
insert into resena values (gen_random_uuid(), 'l1', 'metromall', :A, 'x', 2, 'Cambié de idea', 1);
select pg_temp.igual('una reseña por persona y local', (select array_agg(estrellas) from resena), array[2]);
select pg_temp.falla('estrellas de 1 a 5', $$insert into resena values (gen_random_uuid(), 'l2', 'm', auth.uid(), 'x', 9, '', 1)$$, 'check');
insert into precio values (gen_random_uuid(), 'l1', 'm', 'Taco', 300, :A, 'x', 1, true);
select pg_temp.igual('nadie se hace pasar por la tienda', (select oficial from precio), false);
select pg_temp.falla('puntos solo por función', $$insert into movimiento (usuario_id, puntos, fecha, tipo) values (auth.uid(), 99999, now(), 'COMPRA')$$, 'permission denied');
select pg_temp.falla('no leer puntos ajenos directo', $$select * from movimiento$$, 'permission denied');
select pg_temp.falla('no ejecutar funciones internas', $$select public.saldo(auth.uid())$$, 'permission denied');
select pg_temp.falla('promo sin comercio', $$insert into promo (id, local_id, mall_id, titulo, tipo, valor, desde, hasta) values (gen_random_uuid(), 'l1', 'm', 'x', 'PORCENTAJE', 10, 1, 9999999999999)$$, 'row-level security');
-- facturas
select pg_temp.falla('E5 · una tienda no aliada no suma', $$select registrar_factura(gen_random_uuid(), 'otra', 'metromall', 'Zapatos', 1000, (now() at time zone 'America/Panama')::date, true, 'Z1')$$, 'todavía no participa');
select pg_temp.igual('factura leída suma', registrar_factura('11111111-1111-1111-1111-111111111111', 'l1', 'metromall', 'Tacos', 12345, (now() at time zone 'America/Panama')::date, true, 'F1') ->> 'estado', 'APROBADA');
select pg_temp.falla('factura repetida', $$select registrar_factura(gen_random_uuid(), 'l1', 'metromall', 'Tacos', 12345, (now() at time zone 'America/Panama')::date, true, 'f1', '', 'otra-huella')$$, 'ya fue registrada');
select pg_temp.igual('la misma factura con el número mal leído se revisa', registrar_factura(gen_random_uuid(), 'l1', 'metromall', 'Tacos', 12345, (now() at time zone 'America/Panama')::date, true, 'F7') ->> 'estado', 'REVISION');
select pg_temp.falla('fecha futura', $$select registrar_factura(gen_random_uuid(), 'l1', 'm', 'T', 1, (now() at time zone 'America/Panama')::date + 1, true)$$, 'todavía no llega');
select pg_temp.igual('factura grande se revisa', registrar_factura('22222222-2222-2222-2222-222222222222', 'l1', 'metromall', 'Tacos', 50000, (now() at time zone 'America/Panama')::date, true, 'F2') ->> 'estado', 'REVISION');
select pg_temp.igual('un punto por centavo', (select sum((m ->> 'puntos')::int)::int from jsonb_array_elements(mi_estado() -> 'movimientos') m), 12345);
-- canje
select crear_canje('PUNTOS', 10000) as cod \gset
select pg_temp.falla('sin saldo', $$select crear_canje('PUNTOS', 5000)$$, 'suficientes');
select pg_temp.falla('múltiplos de mil', $$select crear_canje('PUNTOS', 1500)$$, '1,000');
select pg_temp.falla('un cliente no valida', format($$select validar_codigo(%L, 'l1')$$, :'cod'), 'no está aprobado');
-- comercio
select pg_temp.soy(:C); insert into comercio values ('cccccccc-cccc-cccc-cccc-cccccccccccc', :C, 'l1', 'metromall', 'Tacos', '6000-0000', 'APROBADO', 1);
select pg_temp.igual('la solicitud entra pendiente', (select estado from comercio), 'PENDIENTE');
update comercio set estado = 'APROBADO'; select pg_temp.igual('nadie se aprueba solo', (select estado from comercio), 'PENDIENTE');
select pg_temp.falla('revisar sin permiso', $$select revisar_factura('22222222-2222-2222-2222-222222222222', true)$$, 'Solo el local');
reset role; select pg_temp.soy(''); update comercio set estado = 'APROBADO'; set role authenticated; select pg_temp.soy(:C);
select pg_temp.igual('el local ve las dudosas', (select count(*)::int from factura), 2);
select revisar_factura('22222222-2222-2222-2222-222222222222', true); select revisar_factura('22222222-2222-2222-2222-222222222222', true);
select pg_temp.igual('valida el código', validar_codigo(lower(:'cod'), 'l1') ->> 'valor', '1000');
select pg_temp.falla('un código se usa una vez', format($$select validar_codigo(%L, 'l1')$$, :'cod'), 'ya se usó');
insert into promo (id, local_id, mall_id, titulo, tipo, valor, minimo, desde, hasta) values ('dddddddd-dddd-dddd-dddd-dddddddddddd', 'l1', 'metromall', '2x1', 'DOS_POR_UNO', 0, 1000, 1, 9999999999999);
insert into precio values (gen_random_uuid(), 'l1', 'm', 'Taco', 350, :C, 'x', 1, true); select pg_temp.igual('precio oficial', (select nombre from precio where oficial), 'Tacos');
select pg_temp.igual('no suma en su propio local sin revisión', registrar_factura(gen_random_uuid(), 'l1', 'metromall', 'Tacos', 100, (now() at time zone 'America/Panama')::date, true, 'F9') ->> 'estado', 'REVISION');
select pg_temp.falla('no se aprueba a sí mismo', format($$select revisar_factura(%L, true)$$, (select id from factura where centavos = 100)), 'propias');
select pg_temp.soy(:A); select pg_temp.igual('aprobar dos veces no duplica', (select sum((m ->> 'puntos')::int)::int from jsonb_array_elements(mi_estado() -> 'movimientos') m), 52345);
select crear_canje('PROMO', 0, 'dddddddd-dddd-dddd-dddd-dddddddddddd') as promo \gset
select pg_temp.igual('la promo da un solo código', crear_canje('PROMO', 0, 'dddddddd-dddd-dddd-dddd-dddddddddddd'), :'promo');
select pg_temp.soy(:C); select pg_temp.falla('compra mínima', format($$select validar_codigo(%L, 'l1', 500)$$, :'promo'), '$10.00');
select pg_temp.igual('promo válida', validar_codigo(:'promo', 'l1', 1500) ->> 'titulo', '2x1');
-- libro del fondo
reset role; select pg_temp.igual('el fondo anota aporte, comisión y descuento dado', (select array_agg(tipo || ' ' || centavos order by tipo, centavos) from fondo_movimiento), array['APORTE 123', 'APORTE 500', 'COMISION 62', 'COMISION 250', 'RECONOCIDO -1000']);
set role authenticated; select pg_temp.falla('el fondo no se lee directo', $$select * from fondo_movimiento$$, 'permission denied'); select pg_temp.falla('la configuración no se escribe directo', $$insert into config_version (canal, datos) values ('publico', '{}')$$, 'permission denied');
-- un cambio de regla no toca lo que espera revisión
reset role; select pg_temp.soy(''); insert into config_version (canal, datos) select 'publico', jsonb_set(config_actual('publico'), '{puntos,puntos_por_dolar}', '10');
select pg_temp.igual('la factura en revisión conserva sus puntos', (select puntos from factura where centavos = 100), 100::bigint);
-- cierre de año y vencimientos (se envejecen los datos desde el panel)
reset role; select pg_temp.soy('');
insert into movimiento (usuario_id, puntos, fecha, tipo) values (:B, 90500, make_timestamp(extract(year from ahora_pa())::int - 1, 6, 1, 10, 0, 0), 'COMPRA');
insert into canje (codigo, usuario_id, tipo, valor, puntos, titulo, creado, vence) values ('RM-AAAA-AAAA', :B, 'PUNTOS', 1000, 10000, 'x', (extract(epoch from make_timestamp(extract(year from ahora_pa())::int - 1, 12, 31, 20, 0, 0)) * 1000)::bigint, 1);
insert into movimiento (usuario_id, puntos, fecha, tipo) values (:B, -10000, make_timestamp(extract(year from ahora_pa())::int - 1, 12, 31, 15, 0, 0), 'CANJE');
set role authenticated; select pg_temp.soy(:B); select mi_estado() as e \gset
reset role; select pg_temp.igual('90,500 puntos = 50 % + 40 %', (select array_agg(porcentaje order by porcentaje desc) from cupon), array[50, 40]);
select pg_temp.igual('vencen el 30 de abril', (select min(vence) from cupon), make_date(extract(year from ahora_pa())::int, 4, 30)); set role authenticated;
select pg_temp.igual('el cierre deja el año en cero', (select sum((m ->> 'puntos')::int)::int from jsonb_array_elements((:'e')::jsonb -> 'movimientos') m), 0);
select mi_estado() is not null; reset role; select pg_temp.igual('cerrar dos veces no duplica', (select count(*)::int from cupon), 2); select id as cup from cupon limit 1 \gset
set role authenticated;
select pg_temp.falla('el cupón ajeno no sirve', format($$select set_config('request.jwt.claim.sub', '00000000-0000-0000-0000-00000000000a', false), crear_canje('CUPON', 0, %L)$$, :'cup'), 'no existe');
-- E4 · tope del cupón
select pg_temp.soy(:B); reset role; update cupon set vence = ahora_pa()::date + 5; select id as cup40 from cupon where porcentaje = 40 \gset
set role authenticated; select crear_canje('CUPON', 0, :'cup40') as k40 \gset
select pg_temp.igual('el cupón dice su tope', (select x ->> 'titulo' from jsonb_array_elements(mi_estado() -> 'canjes') x where x ->> 'codigo' = :'k40'), '40 % de descuento, hasta $40');
select pg_temp.soy(:C); select pg_temp.falla('el cupón pide el total', format($$select validar_codigo(%L, 'l1')$$, :'k40'), 'total de la compra');
select pg_temp.igual('E4 · 40 % de $500 descuenta $40', validar_codigo(:'k40', 'l1', 50000) ->> 'descuento', '4000');
-- posiciones compartidas
select pg_temp.soy(:A); select proponer_posicion('l7', 'soho', 1, 10, 10); select pg_temp.soy(:B); select proponer_posicion('l7', 'soho', 1, 12, 10);
select pg_temp.igual('dos personas no bastan', jsonb_array_length(posiciones_confirmadas('soho')), 0);
select pg_temp.soy(:C); select proponer_posicion('l7', 'soho', 1, 11, 13); select pg_temp.igual('tres sí', (posiciones_confirmadas('soho') -> 0 ->> 'x')::numeric, 11::numeric);
-- cuenta
select pg_temp.soy(:A); select pg_temp.falla('nombre tomado', $$select cambiar_usuario((select usuario from (select 'tienda' usuario) x))$$, 'tomado'); select cambiar_usuario('Anita'); select pg_temp.igual('cambia en sus reseñas', (select nombre from resena), 'Anita');
select borrar_mi_cuenta(); reset role; select pg_temp.igual('borrar la cuenta se lleva todo', (select count(*)::int from (select usuario_id from factura union all select usuario_id from resena union all select usuario_id from movimiento union all select usuario_id from canje) t where usuario_id = :A), 0);
set role anon; select pg_temp.soy(''); select pg_temp.igual('sin cuenta se leen precios y promos', (select count(*)::int from promo), 1); select pg_temp.falla('sin cuenta no se escribe', $$insert into comentario values (gen_random_uuid(), 'l', 'm', null, null, 'x', 'hola', 1)$$, 'permission denied');

-- ─────────── configuración, dueños y revisores ───────────
reset role; select pg_temp.soy('');
insert into administrador (usuario_id, rol) values (:B, 'DUENO'), (:C, 'REVISOR');
\set D '\'00000000-0000-0000-0000-00000000000d\''
create or replace function pg_temp.conf(extra jsonb) returns jsonb language sql as $$ select config_publica('publico') || extra $$;
set role anon; select pg_temp.soy('');
select pg_temp.igual('sin cuenta se lee la configuración pública', config_publica() ->> 'esquema', '1');
select pg_temp.falla('sin cuenta no se lee el canal de pruebas', $$select config_publica('pruebas')$$, 'no tiene acceso');
select pg_temp.falla('sin cuenta no se publica', $$select config_publicar('publico', '{}', 'hola')$$, 'permission denied');
set role authenticated; select pg_temp.soy(:D);
select pg_temp.falla('un cliente no lee el canal de pruebas', $$select config_publica('pruebas')$$, 'no tiene acceso');
select pg_temp.falla('un cliente no publica', $$select config_publicar('publico', config_publica(), 'hola')$$, 'no tiene acceso');
select pg_temp.falla('un cliente no ve el historial', $$select config_historial()$$, 'no tiene acceso');
select pg_temp.falla('nadie se hace dueño solo', $$insert into administrador values (auth.uid(), 'DUENO')$$, 'permission denied');
select pg_temp.igual('un cliente no tiene rol', mi_rol(), null::text);
select pg_temp.soy(:C);
select pg_temp.igual('el revisor lee el canal de pruebas', config_publica('pruebas') -> 'funciones' ->> 'anuncios', 'true');
select pg_temp.falla('el revisor no publica', $$select config_publicar('publico', config_publica(), 'hola')$$, 'no tiene acceso');
select pg_temp.soy(:B);
select pg_temp.falla('publicar exige una nota', $$select config_publicar('publico', config_publica(), ' ')$$, 'nota');
select pg_temp.falla('no se publica algo incompleto', $$select config_publicar('publico', config_publica() - 'planes', 'hola')$$, 'planes');
select pg_temp.falla('no se publica una regla absurda', $$select config_publicar('publico', jsonb_set(config_publica(), '{puntos,puntos_por_dolar}', '900'), 'hola')$$, 'no es válida');
select pg_temp.falla('no se publica un valor del tipo equivocado', $$select config_publicar('publico', jsonb_set(config_publica(), '{puntos,auto_aprobar}', '"tal vez"'), 'hola')$$, 'tipo correcto');
select config_publicar('publico', jsonb_set(config_publica(), '{funciones,empleos}', 'true'), 'Abrimos empleos') as v \gset
select pg_temp.igual('el dueño publica y todos lo ven', config_publica() -> 'funciones' ->> 'empleos', 'true');
select pg_temp.igual('la versión sube sola', (config_publica() ->> 'version')::int, :v);
select pg_temp.igual('queda en el historial con su nota', config_historial() -> 0 ->> 'nota', 'Abrimos empleos');
reset role; select pg_temp.igual('y en la bitácora', (select accion from bitacora order by id desc limit 1), 'CONFIG_PUBLICO');

-- ─────────── app del Creador: el dueño puede, el revisor solo lo suyo, y nadie más ───────────
select pg_temp.soy('');
insert into auth.users (id, email, raw_user_meta_data) values ('00000000-0000-0000-0000-0000000000e1', 'eva@x.com', '{"usuario":"Eva"}'), ('00000000-0000-0000-0000-0000000000e2', 'fede@x.com', '{"usuario":"Fede"}');
insert into auth.users (id, email, raw_user_meta_data, email_confirmed_at) values ('00000000-0000-0000-0000-0000000000e3', 'sin@x.com', '{"usuario":"Sin"}', null);
\set E '\'00000000-0000-0000-0000-0000000000e1\''
\set F '\'00000000-0000-0000-0000-0000000000e2\''
insert into comercio values ('eeeeeeee-0000-0000-0000-000000000001', :E, 'l9', 'metromall', 'Panadería', '6000-1111', 'PENDIENTE', 1), ('eeeeeeee-0000-0000-0000-000000000002', :C, 'l10', 'metromall', 'Del revisor', '6000-2222', 'PENDIENTE', 2);
insert into factura (id, usuario_id, local_id, mall_id, comercio, centavos, fecha, huella, estado, creado, puntos) values ('ffffffff-0000-0000-0000-000000000001', :E, 'l40', 'metromall', 'Tacos', 700, current_date, 'h-e1', 'REVISION', 5, 70), ('ffffffff-0000-0000-0000-000000000002', :C, 'l8', 'metromall', 'Otro', 800, current_date, 'h-c1', 'REVISION', 6, 80);
set role authenticated; select pg_temp.soy(:E); select proponer_posicion('l20', 'metromall', 2, 5, 5);
-- quien no es del equipo no logra ninguna, ni llamando directo
create or replace function pg_temp.todas(quien text, error text) returns void language plpgsql as $$ declare q text; begin
  foreach q in array array['admin_hoy()', 'admin_comercio(''eeeeeeee-0000-0000-0000-000000000001'', true)', 'admin_posicion(''l20'', ''metromall'', 2, 1, 1)', 'admin_aliados()', 'admin_suscripcion(''l1'', ''metromall'', ''impulso'', current_date, current_date + 30)',
    'admin_cobros()', 'admin_cobro(''{}'')', 'admin_cobro_borrar(gen_random_uuid())', 'admin_equipo()', 'admin_equipo_poner(''eva@x.com'', ''DUENO'')', 'admin_equipo_quitar(''00000000-0000-0000-0000-00000000000b'')', 'admin_bitacora()', 'config_historial()', 'config_publicar(''publico'', ''{}'', ''hola'')'] loop
    perform pg_temp.falla(quien || ' no puede ' || split_part(q, '(', 1), 'select ' || q, error); end loop; end $$;
select pg_temp.todas('un cliente', 'no tiene acceso');
select pg_temp.falla('un cliente no revisa facturas ajenas', $$select revisar_factura('ffffffff-0000-0000-0000-000000000002', true)$$, 'Solo el local');
select pg_temp.falla('las posiciones oficiales no se escriben directo', $$insert into posicion_oficial values ('l1', 'm', 1, 1, 1)$$, 'permission denied');
select pg_temp.falla('los cobros no se leen directo', $$select * from cobro$$, 'permission denied');
select pg_temp.falla('los planes no se escriben directo', $$insert into suscripcion values ('l1', 'm', 'x', current_date, current_date)$$, 'permission denied');
reset role; select pg_temp.soy(''); insert into comercio values (gen_random_uuid(), :F, 'l30', 'metromall', 'De Fede', '6000-3333', 'APROBADO', 3);
set role authenticated; select pg_temp.soy(:F); select pg_temp.todas('un comercio aliado', 'no tiene acceso');
select pg_temp.falla('un comercio no revisa facturas de otro', $$select revisar_factura('ffffffff-0000-0000-0000-000000000001', true)$$, 'Solo el local');
set role anon; select pg_temp.soy(''); select pg_temp.todas('sin cuenta', 'permission denied');
-- el revisor aprueba y verifica
set role authenticated; select pg_temp.soy(:C);
select pg_temp.igual('el revisor ve lo pendiente', jsonb_array_length(admin_hoy() -> 'comercios') + jsonb_array_length(admin_hoy() -> 'posiciones'), 4);
select admin_comercio('eeeeeeee-0000-0000-0000-000000000001', true);
select pg_temp.falla('el revisor no aprueba su propio local', $$select admin_comercio('eeeeeeee-0000-0000-0000-000000000002', true)$$, 'tu propio local');
select revisar_factura('ffffffff-0000-0000-0000-000000000001', true);
select pg_temp.falla('ni sus propias facturas', $$select revisar_factura('ffffffff-0000-0000-0000-000000000002', true)$$, 'propias');
select admin_posicion('l20', 'metromall', 2, 5, 5);
select pg_temp.igual('la posición oficial llega a todos', posiciones_confirmadas('metromall') -> 0 ->> 'local_id', 'l20');
select pg_temp.igual('el revisor ve los aliados', jsonb_array_length(admin_aliados() -> 'comercios') > 0, true);
select pg_temp.falla('el revisor no cambia planes', $$select admin_suscripcion('l1', 'metromall', 'impulso', current_date, current_date + 30)$$, 'no tiene acceso');
select pg_temp.falla('el revisor no ve cobros', $$select admin_cobros()$$, 'no tiene acceso');
select pg_temp.falla('el revisor no cambia roles', $$select admin_equipo_poner('eva@x.com', 'REVISOR')$$, 'no tiene acceso');
select pg_temp.falla('el revisor no quita dueños', $$select admin_equipo_quitar('00000000-0000-0000-0000-00000000000b')$$, 'no tiene acceso');
select pg_temp.falla('el revisor no lee la bitácora', $$select admin_bitacora()$$, 'no tiene acceso');
reset role; select pg_temp.igual('aprobar cambia el estado', (select estado from comercio where id = 'eeeeeeee-0000-0000-0000-000000000001'), 'APROBADO');
select pg_temp.igual('la factura aprobada suma', (select puntos from movimiento where ref = 'ffffffff-0000-0000-0000-000000000001'), 70::bigint);
-- la posición oficial manda sobre tres personas de acuerdo
select pg_temp.soy(''); insert into correccion (usuario_id, local_id, mall_id, piso, x, y) values (:C, 'l20', 'metromall', 1, 90, 90), (:E, 'l20', 'metromall', 1, 91, 90), (:F, 'l20', 'metromall', 1, 90, 91);
set role anon; select pg_temp.igual('la oficial manda sobre la gente', (posiciones_confirmadas('metromall') -> 0 ->> 'x')::numeric, 5::numeric);
-- el dueño
set role authenticated; select pg_temp.soy(:B);
select admin_posicion('l20', 'metromall', 1, 90, 90, false); select pg_temp.igual('descartar borra la propuesta', jsonb_array_length(admin_hoy() -> 'posiciones'), 1); -- queda la de l7 en otro mall
select admin_suscripcion('l1', 'metromall', 'impulso', current_date, current_date + 30);
select pg_temp.igual('el dueño pone un plan', admin_aliados() -> 'planes' -> 0 ->> 'plan', 'impulso');
select pg_temp.falla('el plan tiene que existir', $$select admin_suscripcion('l1', 'metromall', 'oro', current_date, current_date + 30)$$, 'no existe');
select admin_cobro('{"id":"aaaaaaaa-0000-0000-0000-000000000001","mall_id":"metromall","cliente":"Tacos","concepto":"Plan Impulso","centavos":2500,"vence":"2026-01-31"}');
select admin_cobro('{"id":"aaaaaaaa-0000-0000-0000-000000000001","mall_id":"metromall","cliente":"Tacos","concepto":"Plan Impulso","centavos":2500,"vence":"2026-01-31","cobrado":"2026-02-01","nota":"Yappy"}');
select pg_temp.igual('el cobro se corrige sin repetirse', admin_cobros() -> 0 ->> 'cobrado', '2026-02-01');
select pg_temp.igual('hay un solo cobro', jsonb_array_length(admin_cobros()), 1);
select admin_cobro_borrar('aaaaaaaa-0000-0000-0000-000000000001'); select pg_temp.igual('y se puede borrar', jsonb_array_length(admin_cobros()), 0);
select pg_temp.falla('no se quita al último dueño', $$select admin_equipo_quitar(auth.uid())$$, 'último dueño');
select pg_temp.falla('ni se le baja el rol', $$select admin_equipo_poner('beto@x.com', 'REVISOR')$$, 'último dueño');
select pg_temp.falla('ni borrando su cuenta', $$select borrar_mi_cuenta()$$, 'último dueño');
select pg_temp.falla('un correo sin confirmar no entra al equipo', $$select admin_equipo_poner('sin@x.com', 'DUENO')$$, 'confirmada');
select admin_equipo_poner(' Eva@x.com', 'DUENO'); select pg_temp.igual('el equipo crece', jsonb_array_length(admin_equipo()), 3);
select admin_equipo_quitar(:C); select pg_temp.igual('y se quita un revisor', jsonb_array_length(admin_equipo()), 2);
select pg_temp.igual('todo queda en la bitácora', (select array_agg(distinct b ->> 'accion' order by b ->> 'accion') from jsonb_array_elements(admin_bitacora()) b),
  array['COBRO', 'COBRO_BORRADO', 'COMERCIO_APROBADO', 'CONFIG_PUBLICO', 'EQUIPO', 'EQUIPO_QUITADO', 'FACTURA_APROBADA', 'PLAN', 'POSICION_DESCARTADA', 'POSICION_FIJADA']);
select pg_temp.soy(:C); select pg_temp.falla('al quitarlo pierde el acceso', $$select admin_hoy()$$, 'no tiene acceso');
