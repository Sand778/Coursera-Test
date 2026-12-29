extends Node
## Capa de tienda: Steam, Epic o sin conexion. El juego nunca depende de que exista ninguna.
## Steam: usa el complemento GodotSteam si esta instalado (Engine.has_singleton("Steam")).
## Epic: usa res://addons/estirpe_epic/epic_adapter.gd si esta instalado (ver docs/PUBLICAR.md).
signal bought(pack: Dictionary, ok: bool, msg: String)
signal catalog_ready

## [id, icono, nombre, descripcion]
const ACH := [
	["TRIBU","totem","El primer fuego|The first fire","Funda tu tribu.|Found your tribe."], ["BODA","diamond-ring","Dos casas, una sangre|Two houses, one blood","Casa a tu gobernante.|Marry off your ruler."], ["GLIFOS","cave-entrance","Lo que dicen las paredes|What the walls say","Descifra una cueva sin fallar.|Decipher a cave without a mistake."],
	["HEREDEROS","crown","La sangre continúa|The blood goes on","Sobrevive a tu primera sucesión.|Survive your first succession."], ["DINASTIA25","family-tree","Veinticinco nombres|Twenty-five names","Alcanza 25 gobernantes.|Reach 25 rulers."], ["DINASTIA100","family-tree","Cien nombres|A hundred names","Alcanza 100 gobernantes.|Reach 100 rulers."],
	["CAP1","stone-axe","Mil años|A thousand years","Termina el capítulo I.|Finish chapter I."], ["CAP2","broadsword","Bronce|Bronze","Termina el capítulo II.|Finish chapter II."], ["CAP3","ionic-column","Hierro|Iron","Termina el capítulo III.|Finish chapter III."], ["CAP4","castle","Medio camino|Halfway there","Termina el capítulo IV.|Finish chapter IV."], ["CAP5","caravel","Velas en el horizonte|Sails on the horizon","Termina el capítulo V.|Finish chapter V."], ["CAP6","gears","Razones y máquinas|Reasons and machines","Termina el capítulo VI.|Finish chapter VI."], ["CAP7","factory","Humo y acero|Smoke and steel","Termina el capítulo VII.|Finish chapter VII."], ["CAP8","radar-dish","El siglo de todos|Everyone's century","Termina el capítulo VIII.|Finish chapter VIII."], ["CAP9","rocket","Con los pies en Marte|Feet on Mars","Termina el capítulo IX.|Finish chapter IX."], ["CAP10","galaxy","Diez milenios|Ten millennia","Termina el capítulo X.|Finish chapter X."],
	["GUERRA1","crossed-swords","Bautismo de guerra|Baptism of war","Gana tu primera guerra.|Win your first war."], ["GUERRA25","conqueror","El peso de la corona|The weight of the crown","Gana 25 guerras.|Win 25 wars."], ["DIEZ","world","Diez tierras|Ten lands","Gobierna 10 provincias.|Rule 10 provinces."], ["CINCUENTA","planet-conquest","Imperio|Empire","Gobierna 50 provincias.|Rule 50 provinces."], ["TERCIO","world","Un tercio del mundo|A third of the world","Domina el 33 % del mundo.|Rule 33% of the world."], ["TODO","planet-conquest","No queda nadie fuera|No one left outside","Domina el 90 % del mundo.|Rule 90% of the world."],
	["MONEDA","two-coins","Cara y cruz|Heads and tails","Acuña tu propia moneda.|Mint your own currency."], ["ALIADOS","shaking-hands","Amigos en todas partes|Friends everywhere","Ten 3 aliados a la vez.|Have 3 allies at once."], ["RUTAS","trade","La gran ruta|The great route","Mantén 8 rutas comerciales.|Keep 8 trade routes."], ["RENCOR","broken-heart","Memoria de elefante|Memory of an elephant","Una casa te guarda rencor desde hace más de 1000 años.|A house has held a grudge for over 1000 years."], ["RAMA","family-tree","Otra rama del árbol|Another branch of the tree","Funda una casa derivada de la tuya.|Found a house derived from yours."],
	["BOLSA","chart","Lobo del parqué|Trading floor wolf","Posee más de 500 acciones de una compañía.|Own over 500 shares of one company."], ["MARAVILLA","great-pyramid","Para siempre|Forever","Levanta 3 maravillas.|Raise 3 wonders."], ["COLONIA","ringed-planet","Un paso más allá|One step beyond","Funda tu primera colonia espacial.|Found your first space colony."], ["ESTRELLAS","sun","Entre estrellas|Among stars","Coloniza otro sistema estelar.|Colonise another star system."], ["GALAXIA","galaxy","La casa de las galaxias|The house of galaxies","Coloniza otra galaxia.|Colonise another galaxy."]]
## paquetes de monedas: cantidad = anios * escala de la era (se muestra exacta antes de pagar)
const PACKS := [{id=1001, sku="arca", n="Arca|Coffer", icon="chest", k=120.0}, {id=1002, sku="cofre", n="Cofre grande|Large chest", icon="locked-chest", k=340.0}, {id=1003, sku="tesoro", n="Tesoro real|Royal treasure", icon="open-treasure-chest", k=900.0}, {id=1004, sku="camara", n="Cámara del tesoro|Treasure vault", icon="gold-stack", k=2400.0}]
const ACH_FILE := "user://logros.json"
var kind := "offline"          ## steam, epic, sandbox, offline
var got := {}
var steam: Object
var epic: Node
var backend := ""             ## URL del servidor de compras (project setting estirpe/store/backend)
var prices := {}              ## sku -> texto de precio
var ticket := ""
var busy := false
var _pack := {}

func _ready() -> void:
	process_mode = Node.PROCESS_MODE_ALWAYS; backend = String(ProjectSettings.get_setting("estirpe/store/backend", "")).trim_suffix("/"); _load()
	if OS.get_cmdline_args().has("--tienda-prueba") or OS.get_cmdline_user_args().has("--tienda-prueba"): kind = "sandbox"; prices = {arca="1,99 €", cofre="4,99 €", tesoro="9,99 €", camara="19,99 €"}
	elif Engine.has_singleton("Steam"): _steam()
	elif ResourceLoader.exists("res://addons/estirpe_epic/epic_adapter.gd"): epic = load("res://addons/estirpe_epic/epic_adapter.gd").new(); add_child(epic); epic.ready_ok.connect(func(): kind = "epic"; _sync()); epic.prices.connect(func(d): prices = d; catalog_ready.emit()); epic.purchase.connect(_epic_done)
func _process(_d: float) -> void:
	if kind == "steam": steam.run_callbacks()
func label() -> String: return {steam="Steam", epic="Epic Games", sandbox=T.s("Tienda de prueba|Test store"), offline=T.s("Sin conexión|Offline")}[kind]
func shutdown() -> void:
	if kind == "steam" and steam.has_method("steamShutdown"): steam.steamShutdown()

# ------------------------------------------------------------------ Steam
func _steam() -> void:
	steam = Engine.get_singleton("Steam"); var app := int(ProjectSettings.get_setting("steam/initialization/app_id", 0)); var r: Dictionary = steam.steamInitEx(app, false)
	if int(r.get("status", 1)) != 0: push_warning("Steam: %s" % r.get("verbal", "")); return
	kind = "steam"; steam.connect("microtransaction_auth_response", _steam_auth); steam.connect("get_ticket_for_web_api", _steam_ticket); steam.connect("overlay_toggled", func(on, _u = false, _a = 0): if on and G.sim: G.speed = 0)
	if backend: steam.getAuthTicketForWebApi("estirpe")
	_sync()
func _steam_ticket(_h: int, result: int, sz: int, buf) -> void:
	if result != 1: return
	ticket = PackedByteArray(buf).slice(0, sz).hex_encode(); var r := await _post("/catalog", {})
	if r.get("ok", false): prices = r.prices; catalog_ready.emit()
	await recover()
func _steam_auth(_app: int, order: int, auth) -> void:
	if not auth: _finish(false, T.s("Compra cancelada. No se te ha cobrado nada.|Purchase cancelled. You have not been charged.")); return
	var r := await _post("/finalize", {order=str(order)})
	if r.get("ok", false): await _claim(str(order), String(r.sku)); _finish(true, "")
	else: _finish(false, T.s("El pago se está comprobando. Si se completa, recibirás las monedas al abrir la tienda.|The payment is being verified. If it completes, you will receive the coins when you open the store."))

# ------------------------------------------------------------------ logros
func all() -> Array: return ACH
func has(id: String) -> bool: return got.has(id)
func unlock(id: String) -> void:
	if got.has(id): return
	var a: Array = []
	for x in ACH: if x[0] == id: a = x
	if a.is_empty(): return
	got[id] = int(Time.get_unix_time_from_system()); _save()
	if kind == "steam": steam.setAchievement(id); steam.storeStats()
	elif kind == "epic": epic.unlock(id)
	if G.sim: G.sim.toast.emit(T.s("Logro: |Achievement: ") + T.s(a[2]), a[1], 0)
func check(s: Sim) -> void:
	## se llama en momentos clave y una vez cada pocos segundos; todas las condiciones son baratas
	if s == null: return
	var r := s.R(); var n := r.provs.size()
	if not s.nomad(): unlock("TRIBU")
	if s.ME().spouse: unlock("BODA")
	if s.great.size() >= 1: unlock("HEREDEROS")
	if s.great.size() >= 25: unlock("DINASTIA25")
	if s.great.size() >= 100: unlock("DINASTIA100")
	for c in s.chapters: if c.n <= 10: unlock("CAP%d" % c.n)
	if s.stats.wars_won >= 1: unlock("GUERRA1")
	if s.stats.wars_won >= 25: unlock("GUERRA25")
	if n >= 10: unlock("DIEZ")
	if n >= 50: unlock("CINCUENTA")
	if s.flags.has("v33"): unlock("TERCIO")
	if s.share() >= .9: unlock("TODO")
	if r.allies.size() >= 3: unlock("ALIADOS")
	if r.routes.size() >= 8: unlock("RUTAS")
	for c in s.stock.cos: if c.own > 500: unlock("BOLSA")
	for id in s.cosmos.own: unlock(["COLONIA","ESTRELLAS","GALAXIA"][Cosmos.node(id)[2]])
	if not has("RAMA"): for h in s.houses.values(): if h.parent == s.ph: unlock("RAMA"); break
	if not has("MARAVILLA"):
		var w := 0
		for p in r.provs: w += s.provs[p].count("wonder")
		if w >= 3: unlock("MARAVILLA")
	if not has("RENCOR"):
		for h in s.houses: for m in s.houses[h].mem.get(s.ph, []): if m[2] < 0 and s.year - m[0] > 1000: unlock("RENCOR"); return
func _sync() -> void:
	## logros conseguidos sin conexion
	for id in got:
		if kind == "steam": steam.setAchievement(id)
		elif kind == "epic": epic.unlock(id)
	if kind == "steam": steam.storeStats()
func _save() -> void:
	var f := FileAccess.open(ACH_FILE, FileAccess.WRITE)
	if f: f.store_string(JSON.stringify(got))
func _load() -> void:
	if not FileAccess.file_exists(ACH_FILE): return
	var j = JSON.parse_string(FileAccess.get_file_as_string(ACH_FILE)); got = j if j is Dictionary else {}

# ------------------------------------------------------------------ tienda
func store_ready() -> bool: return kind == "sandbox" or (kind == "steam" and backend != "") or (kind == "epic" and epic.has_store())
func pack_amount(p: Dictionary, s: Sim) -> int: return int(roundf(p.k * s.es() / 5.0)) * 5
func buy(p: Dictionary) -> void:
	if busy or not store_ready(): return
	busy = true; _pack = p
	match kind:
		"sandbox": await get_tree().create_timer(.6).timeout; _grant(p); _finish(true, "")
		"epic": epic.buy(p.sku)
		"steam":
			var r := await _post("/init", {sku=p.sku, lang="es" if T.lang == 0 else "en"})
			if not r.get("ok", false): _finish(false, T.s("No se pudo abrir la compra. Inténtalo más tarde.|Could not open the purchase. Try again later."))
			# si va bien, Steam abre su ventana y responde con microtransaction_auth_response
func _finish(ok: bool, msg: String) -> void: busy = false; bought.emit(_pack, ok, msg)
func _grant(p: Dictionary) -> void:
	var s := G.sim
	if s == null: return
	s.gain("money", pack_amount(p, s)); s.stats["bought"] = s.stats.get("bought", 0) + 1; G.save("auto")
func _claim(order: String, sku: String) -> void:
	## el servidor marca el pedido como entregado una sola vez: asi no se pierde ni se duplica
	if G.sim == null: return
	var r := await _post("/claim", {order=order})
	if not r.get("ok", false): return
	for p in PACKS: if p.sku == sku: _grant(p)
func recover() -> void:
	if kind == "epic": await epic.recover(); return
	if kind != "steam" or ticket == "" or G.sim == null: return
	var r := await _post("/pending", {})
	for o in r.get("orders", []): await _claim(o.order, o.sku)
func _epic_done(sku: String, ok: bool, msg: String) -> void:
	if ok:
		for p in PACKS: if p.sku == sku: _grant(p)
	_finish(ok, msg)
func _post(path: String, body: Dictionary) -> Dictionary:
	if backend == "": return {}
	body["ticket"] = ticket; var h := HTTPRequest.new(); h.timeout = 20; add_child(h); var e := h.request(backend + path, ["Content-Type: application/json"], HTTPClient.METHOD_POST, JSON.stringify(body))
	if e != OK: h.queue_free(); return {}
	var r: Array = await h.request_completed; h.queue_free(); var j = JSON.parse_string(PackedByteArray(r[3]).get_string_from_utf8()) if r[0] == HTTPRequest.RESULT_SUCCESS else null
	return j if j is Dictionary else {}
