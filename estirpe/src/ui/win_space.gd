class_name WinSpace
extends Box
## Mapa del espacio: planetas, estrellas y galaxias por conquistar.
var game: Game
var layer := 0
var sel := ""
var area: Control
func _ready() -> void:
	setup(T.s("Más allá de la Tierra|Beyond the Earth"), Vector2(1640, 930), "galaxy", false); var c := G.sim.cosmos
	for n in Cosmos.NODES: if c.own.has(n[0]) or c.mission.get("id", "") == n[0]: layer = maxi(layer, n[2])
	fill()
func fill() -> void:
	var s := G.sim; var c := s.cosmos; Ui.clear(body); var th := Ui.h(10); body.add_child(th)
	for i in 3: th.add_child(Ui.btn(T.s(Cosmos.LAYERS[i]), func(): layer = i; sel = ""; fill(), ["ringed-planet","sun","galaxy"][i], "Primary" if layer == i else ""))
	th.add_child(Ui.spring()); th.add_child(Ui.chip("rocket", T.f("Centros de lanzamiento: %d|Launch centres: %d", [c.pads()]), T.s("Cada centro mejora un 3 % las opciones de éxito.|Each centre improves the odds by 3%."))); th.add_child(Ui.chip("flag-objective", T.f("Colonias: %d de %d|Colonies: %d of %d", [c.own.size(), Cosmos.NODES.size()]), "", Ui.GOLD)); var h := Ui.h(16); Ui.fill(h); body.add_child(h)
	area = ColorRect.new(); Ui.fill(area); area.clip_contents = true; var m := ShaderMaterial.new(); m.shader = load("res://shaders/space.gdshader"); m.set_shader_parameter("layer", float(layer)); area.material = m; h.add_child(area); area.resized.connect(_place); _place.call_deferred(); var iv := Ui.v(10); var ip := Ui.card(iv); ip.custom_minimum_size.x = 390; h.add_child(ip); _info(iv)
func _place() -> void:
	Ui.clear(area); var c := G.sim.cosmos; var sz := area.size; area.material.set_shader_parameter("px", sz); var ov := Control.new(); Ui.full(ov); ov.mouse_filter = Control.MOUSE_FILTER_IGNORE; area.add_child(ov); ov.draw.connect(_lines.bind(ov, sz))
	for n in Cosmos.NODES:
		if n[2] != layer: continue
		var R: float = n[5] * sz.x * (1.7 if layer == 0 else 2.3); var p := Vector2(n[3], n[4]) * sz; var own: bool = c.own.has(n[0]); var q := ColorRect.new(); q.size = Vector2.ONE * R * 4; q.position = p - q.size / 2; q.mouse_filter = Control.MOUSE_FILTER_IGNORE; var m := ShaderMaterial.new(); m.shader = load("res://shaders/planet.gdshader"); m.set_shader_parameter("col", Color(n[6])); m.set_shader_parameter("kind", layer if n[0] != "nucleo" else 2); m.set_shader_parameter("seed", float(hash(n[0]) % 97)); m.set_shader_parameter("ring", 1.0 if n[0] == "titan" or n[0] == "ganimedes" and false else 0.0); m.set_shader_parameter("lit", 1.0 if own or c.blocked(n[0]) == "" or c.mission.get("id", "") == n[0] else .55); q.material = m; area.add_child(q)
		var b := Button.new(); b.theme_type_variation = "Ghost"; b.flat = true; b.size = Vector2.ONE * maxf(R * 2.4, 90); b.position = p - b.size / 2; b.mouse_default_cursor_shape = Control.CURSOR_POINTING_HAND; b.tooltip_text = T.s(n[1]); b.pressed.connect(func(): sel = n[0]; Audio.play("click"); fill()); area.add_child(b); var l := Ui.center(Ui.lab(T.s(n[1]), 17, Ui.GOLD if own else (Color.WHITE if sel == n[0] else Color("b9c3dd")), "bold")); l.size = Vector2(240, 24); l.position = p + Vector2(-120, R * 1.25 + 6); area.add_child(l); if own: var f := FlagView.make(G.sim.R().flag, Vector2(42, 28)); f.position = p + Vector2(-21, R * 1.25 + 32); area.add_child(f)
func _lines(ov: Control, sz: Vector2) -> void:
	var c := G.sim.cosmos
	for n in Cosmos.NODES:
		if n[2] != layer or n[12] == "": continue
		var a := Cosmos.node(n[12]); var p := Vector2(n[3], n[4]) * sz; var q := Vector2(a[3], a[4]) * sz if a[2] == layer else Vector2(-20, p.y); ov.draw_dashed_line(q, p, Color(1, .85, .5, .6) if c.own.has(n[0]) else Color(.6, .7, 1, .25), 2.0 if c.own.has(n[0]) else 1.2, 9.0)
		if c.mission.get("id", "") == n[0]: var t := float(G.sim.year - c.mission.start) / maxf(1, c.mission.eta - c.mission.start); var r := q.lerp(p, t); ov.draw_line(q, r, Color("ffd27a"), 3.0, true); ov.draw_circle(r, 7, Color("fff2cf")); ov.draw_circle(r, 13, Color(1, .8, .4, .3))
	if sel: var n := Cosmos.node(sel); if n[2] == layer: ov.draw_arc(Vector2(n[3], n[4]) * sz, n[5] * sz.x * (2.0 if layer == 0 else 2.3), 0, TAU, 64, Ui.GOLD, 2.0, true)
func _info(v: Control) -> void:
	var s := G.sim; var c := s.cosmos
	if c.mission.size(): var n := Cosmos.node(c.mission.id); v.add_child(Ui.head(T.s("Misión en curso|Mission under way"), 20)); v.add_child(Ui.lab(T.f("Hacia %s: llega en el año %d|To %s: arrives in year %d", [T.s(n[1]), c.mission.eta]), 18)); v.add_child(Ui.bar(s.year - c.mission.start, c.mission.eta - c.mission.start, Ui.GOLD, 12)); v.add_child(HSeparator.new())
	if sel == "":
		v.add_child(Ui.para(T.s("Elige un destino. Cada colonia da recursos y prestigio, y abre el camino a la siguiente.|Choose a destination. Each colony yields resources and prestige, and opens the way to the next."), 19, Ui.DIM))
		var inc := c.income(); if inc.size(): v.add_child(Ui.head(T.s("Lo que envían tus colonias cada año|What your colonies send each year"), 18))
		for k in inc: v.add_child(Ui.chip(DB.RES[k].icon, T.signed(inc[k]), T.s(DB.RES[k].n), Ui.GOOD))
		return
	var n := Cosmos.node(sel); v.add_child(Ui.title(T.s(n[1]), 28)); var f := Ui.flow(12); v.add_child(Ui.lab(T.s("Aporta:|Provides:"), 17, Ui.DIM)); v.add_child(f)
	for k in n[10]: f.add_child(Ui.chip(DB.RES[k].icon, T.s(DB.RES[k].n), "", Ui.TEXT))
	if c.own.has(sel):
		var o: Dictionary = c.own[sel]; v.add_child(Ui.lab(T.f("Colonia desde el año %d|Colony since year %d", [o.y]), 18, Ui.GOLD)); v.add_child(Ui.lab(T.f("Nivel %d de 5|Level %d of 5", [o.dev]), 19)); v.add_child(Ui.bar(o.dev, 5, Ui.GOLD, 10))
		if o.dev < 5: v.add_child(Ui.cost(c.dev_cost(sel), s)); var b := Ui.btn(T.s("Ampliar la colonia|Expand the colony"), func(): Audio.play("build" if c.develop(sel) else "no"); s.recalc(); fill(), "upgrade", "Primary"); b.disabled = not s.can_pay(c.dev_cost(sel)); v.add_child(b)
	else:
		v.add_child(Ui.lab(T.f("Duración del viaje: %d años|Journey time: %d years", [int(n[8])]), 18)); v.add_child(Ui.lab(T.f("Opciones de éxito: %d %%|Chance of success: %d%%", [int(c.odds(sel) * 100)]), 18, Ui.INFO)); v.add_child(Ui.bar(c.odds(sel), 1, Ui.INFO, 10)); v.add_child(Ui.lab(T.s("Coste de la misión|Mission cost"), 17, Ui.DIM)); v.add_child(Ui.cost(c.cost(sel), s)); var why := c.blocked(sel); var b := Ui.btn(T.s("Lanzar la misión|Launch the mission"), _launch, "rocket", "Primary", why); b.disabled = why != ""; v.add_child(b); if why: v.add_child(Ui.para(why, 18, Ui.BAD))
func _launch() -> void:
	if G.sim.cosmos.launch(sel): Audio.play("rocket"); fill()
