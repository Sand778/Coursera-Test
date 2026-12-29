class_name NewGame
extends Control
## Creacion de la estirpe: personaje, casa y bandera, tierra natal.
var cfg := {seed=0, difficulty=1, first="", female=false, dna={}, house="", flag={}, pid=60, cul="latin"}
var rng := RandomNumberGenerator.new()
var tab := 0
var body: Control
var tabs: HBoxContainer
var full := true
const TABS := [["Personaje|Character", "ages"], ["Casa y bandera|House and flag", "flying-flag"], ["Tierra natal|Homeland", "world"]]
const SECT := [
	["Rostro|Face", [["skin","Tono de piel|Skin tone"],["face_w","Ancho del rostro|Face width"],["face_l","Largo del rostro|Face length"],["jaw","Mandíbula|Jaw"],["chin","Mentón|Chin"],["cheek","Pómulos|Cheekbones"],["ear","Orejas|Ears"],["freck","Pecas|Freckles"]]],
	["Ojos y cejas|Eyes and brows", [["eye_c","Color de ojos|Eye colour"],["eye_s","Tamaño de ojos|Eye size"],["eye_d","Separación|Spacing"],["eye_t","Inclinación|Tilt"],["brow_t","Grosor de cejas|Brow thickness"],["brow_h","Altura de cejas|Brow height"],["brow_a","Gesto de cejas|Brow angle"]]],
	["Nariz y boca|Nose and mouth", [["nose_l","Largo de nariz|Nose length"],["nose_w","Ancho de nariz|Nose width"],["nose_b","Puente|Bridge"],["lip","Labios|Lips"],["mouth_w","Ancho de boca|Mouth width"]]],
	["Pelo y barba|Hair and beard", [["hair_c","Color de pelo|Hair colour"]]],
	["Cuerpo|Body", [["build","Complexión|Build"],["height","Estatura|Height"]]]]
var sect := 0
var big: Portrait

func _ready() -> void:
	rng.randomize(); cfg.seed = rng.randi(); cfg.dna = DNA.preset(0); cfg.female = _pf(0); cfg.house = Names.house(rng, {}); cfg.flag = Heraldry.random_flag(rng); cfg.first = Names.first(rng, "latin", cfg.female)
	mouse_filter = Control.MOUSE_FILTER_STOP
	var dim := Ui.full(ColorRect.new()); dim.color = Color(.05, .04, .03, .62); add_child(dim)
	var fr := Frame.new(); Ui.full(fr); fr.offset_left = 90; fr.offset_right = -90; fr.offset_top = 46; fr.offset_bottom = -46; add_child(fr)
	var v := Ui.v(12); fr.add_child(Ui.margin(v, 16, 8, 16, 10)); var h := Ui.h(16); v.add_child(h); h.add_child(Ui.title(T.s("Nueva estirpe|New lineage"), 34)); h.add_child(Ui.spring()); tabs = Ui.h(8); h.add_child(tabs); v.add_child(HSeparator.new())
	body = Ui.fill(MarginContainer.new()); v.add_child(body); v.add_child(HSeparator.new()); var f := Ui.h(12); v.add_child(f)
	f.add_child(Ui.btn(T.s("Volver|Back"), func(): Main.me.go("menu"))); f.add_child(Ui.spring()); f.add_child(Ui.btn(T.s("Empezar en el año 1|Begin in year 1"), _start, "campfire", "Primary")); _show()
func _pf(i: int) -> bool: return bool(DNA.PRESETS[i].f)
func _show() -> void:
	Ui.clear(tabs); Ui.clear(body)
	for i in TABS.size(): tabs.add_child(Ui.btn(T.s(TABS[i][0]), func(): tab = i; _show(), TABS[i][1], "Primary" if i == tab else ""))
	match tab:
		0: _char()
		1: _house()
		2: _land()
func _params() -> Dictionary:
	var d := Portrait.params(cfg.dna, cfg.female, 20, 1, cfg.flag.a, cfg.flag.b); d["zoom"] = 1.0 if full else 0.0; d["_size"] = Vector2i(500, 700); d["_live"] = true; d["yaw"] = .32 if full else .38; return d
func _char() -> void:
	var h := Ui.h(24); body.add_child(h)
	# predeterminados
	var l := Ui.v(8); l.custom_minimum_size.x = 470; h.add_child(l); l.add_child(Ui.head(T.s("Elige un personaje hecho|Pick a ready-made character"))); var g := Ui.grid(4, 8); l.add_child(Ui.scroll(g))
	for i in DNA.PRESETS.size():
		var b := Button.new(); b.custom_minimum_size = Vector2(104, 134); b.tooltip_text = T.s(DNA.PRESETS[i].n); var p := Portrait.make(Portrait.params(DNA.preset(i), _pf(i), 24, 1, "6e4a2c", "c98f6b"), Vector2(92, 122)); p.position = Vector2(6, 6); p.size = Vector2(92, 122); p.mouse_filter = Control.MOUSE_FILTER_IGNORE; b.add_child(p)
		b.pressed.connect(_preset.bind(i)); g.add_child(b)
	# vista
	var c := Ui.v(8); c.custom_minimum_size.x = 440; h.add_child(c); big = Portrait.make(_params(), Vector2(440, 610)); big.size_flags_vertical = Control.SIZE_EXPAND_FILL; c.add_child(Ui.fill(Ui.card(big, "Inset")))
	var ch := Ui.h(8); ch.alignment = BoxContainer.ALIGNMENT_CENTER; c.add_child(ch); ch.add_child(Ui.btn(T.s("Rostro|Face"), func(): full = false; big.set_dna(_params()), "", "")); ch.add_child(Ui.btn(T.s("Cuerpo entero|Full body"), func(): full = true; big.set_dna(_params()))); ch.add_child(Ui.btn(T.s("Al azar|Random"), func(): cfg.dna = DNA.random(rng, cfg.cul, cfg.female); _show(), "rolling-dices"))
	# desde cero
	var r := Ui.v(10); Ui.fill(r); h.add_child(r); var nh := Ui.h(10); r.add_child(nh); nh.add_child(Ui.lab(T.s("Nombre|Name"), 20, Ui.DIM)); var e := LineEdit.new(); e.text = cfg.first; e.max_length = 18; e.name = "first"; Ui.grow(e); e.text_changed.connect(func(t): cfg.first = t); nh.add_child(e)
	nh.add_child(Ui.ibtn("rolling-dices", func(): cfg.first = Names.first(rng, cfg.cul, cfg.female); e.text = cfg.first, T.s("Otro nombre|Another name"), 42))
	var sx := Ui.h(8); r.add_child(sx)
	for i in 2: sx.add_child(Ui.btn(T.s(["Hombre|Man", "Mujer|Woman"][i]), _sex.bind(i == 1), ["male", "female"][i], "Primary" if cfg.female == (i == 1) else ""))
	r.add_child(HSeparator.new()); r.add_child(Ui.head(T.s("O créalo desde cero|Or build one from scratch"))); var st := Ui.flow(6); r.add_child(st)
	for i in SECT.size(): st.add_child(Ui.btn(T.s(SECT[i][0]), func(): sect = i; _show(), "", "Primary" if i == sect else "Tab"))
	var box := Ui.v(10); r.add_child(Ui.scroll(box))
	for q in SECT[sect][1]:
		var row := Ui.h(12); var t := Ui.lab(T.s(q[1]), 19); t.custom_minimum_size.x = 210; row.add_child(t); row.add_child(Ui.slider(cfg.dna[q[0]], func(x): cfg.dna[q[0]] = x; big.set_dna(_params()))); box.add_child(row)
	if sect == 3:
		_opts(box, "hair", "Peinado|Hairstyle", DNA.HAIRS)
		if not cfg.female: _opts(box, "beard", "Barba|Beard", DNA.BEARDS)
	if sect == 0: _opts(box, "mark", "Marcas|Marks", DNA.MARKS)
func _preset(i: int) -> void:
	Audio.play("click"); cfg.dna = DNA.preset(i)
	if cfg.female != _pf(i): cfg.female = _pf(i); cfg.first = Names.first(rng, cfg.cul, cfg.female)
	_show()
func _opts(box: Control, k: String, n: String, l: Array) -> void:
	box.add_child(Ui.head(T.s(n), 18)); var f := Ui.flow(6); box.add_child(f)
	for i in l.size(): f.add_child(Ui.btn(T.s(l[i]), func(): cfg.dna[k] = i; _show(), "", "Primary" if int(cfg.dna.get(k, 0)) == i else "Tab"))
func _sex(f: bool) -> void:
	if f == cfg.female: return
	cfg.female = f; cfg.first = Names.first(rng, cfg.cul, f)
	if f: cfg.dna.beard = 0
	_show()
func _house() -> void:
	var v := Ui.v(14); body.add_child(v); var h := Ui.h(12); v.add_child(h); h.add_child(Ui.lab(T.s("Nombre de la casa|House name"), 22, Ui.DIM)); var e := LineEdit.new(); e.text = cfg.house; e.max_length = 16; e.custom_minimum_size.x = 340; e.text_changed.connect(func(t): cfg.house = t); h.add_child(e)
	h.add_child(Ui.ibtn("rolling-dices", func(): cfg.house = Names.house(rng, {}); e.text = cfg.house, T.s("Otro nombre|Another name"), 42)); h.add_child(Ui.para(T.s("Este apellido y este emblema viajarán diez mil años contigo.|This surname and this emblem will travel ten thousand years with you."), 19, Ui.DIM))
	var fe := FlagEditor.new(cfg.flag); fe.changed.connect(func(f): cfg.flag = f); v.add_child(Ui.scroll(fe))
func _land() -> void:
	var h := Ui.h(24); body.add_child(h); var l := Ui.v(8); Ui.fill(l); h.add_child(l); l.add_child(Ui.head(T.s("Haz clic en el mapa: ahí acampa tu clan|Click the map: that is where your clan camps")))
	var pk := MapPicker.new(); pk.pid = cfg.pid; Ui.fill(pk); l.add_child(Ui.fill(Ui.card(pk, "Inset"))); var r := Ui.v(12); r.custom_minimum_size.x = 430; h.add_child(r); var info := Ui.v(6); r.add_child(info)
	var upd := func():
		Ui.clear(info); var p: Dictionary = Sim.load_world().provinces[cfg.pid - 1]; info.add_child(Ui.title(p.es if T.lang == 0 else p.en, 28)); var ter: Dictionary = DB.TERRAIN[p.ter]; info.add_child(Ui.lab(T.s(ter.n), 21)); info.add_child(Ui.para(T.s("Tiene costa: podrás echarte al mar.|It has a coast: you will be able to take to the sea.") if p.port != null else T.s("Tierra adentro, lejos del mar.|Inland, far from the sea."), 18, Ui.DIM))
	pk.picked.connect(func(id): cfg.pid = id; cfg.cul = Sim.load_world().provinces[id - 1].cul; upd.call()); upd.call()
	r.add_child(HSeparator.new()); r.add_child(Ui.head(T.s("Dificultad|Difficulty"))); var dl := Ui.v(8); r.add_child(dl)
	for i in 3: dl.add_child(_diff(i))
	r.add_child(Ui.btn(T.s("Tierra al azar|Random land"), func(): var w: Array = Sim.load_world().provinces; var p: Dictionary = w[rng.randi() % w.size()]; cfg.pid = int(p.id); cfg.cul = p.cul; _show(), "rolling-dices"))
func _diff(i: int) -> Button:
	var b := Ui.btn(T.s(["Leyenda amable|Gentle legend","Crónica|Chronicle","Hierro y hambre|Iron and hunger"][i]), func(): cfg.difficulty = i; _show(), ["sprout","open-book","crossed-swords"][i], "Primary" if cfg.difficulty == i else "", T.s(["Más recursos y vecinos tranquilos.|More resources and calmer neighbours.","La experiencia pensada.|The intended experience.","Vecinos agresivos y menos margen de error.|Aggressive neighbours and less room for error."][i])); b.alignment = HORIZONTAL_ALIGNMENT_LEFT; return b
func _start() -> void:
	cfg.first = String(cfg.first).strip_edges(); cfg.house = String(cfg.house).strip_edges()
	if cfg.first == "": cfg.first = Names.first(rng, cfg.cul, cfg.female)
	if cfg.house == "": cfg.house = Names.house(rng, {})
	var s := Sim.new(); G.drop(); G.sim = s; s.new_game(cfg); G.speed = 0; Main.me.go("game")
