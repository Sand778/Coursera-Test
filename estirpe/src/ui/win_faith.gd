class_name WinFaith
extends Box
## Las creencias del mundo y la tuya: fundar, adoptar, reformar y enviar misiones.
var game: Game
var nm := ""
var ic := "sun"
var col := "d9b25f"
var ten: Array = ["ancestros","tierra","hogar"]
var make_ := false
func _ready() -> void: setup(T.s("Creencias|Beliefs"), Vector2(1480, 890), "holy-symbol", false); fill()
static func seal(ic_: String, c: String, px: float) -> Control:
	var p := PanelContainer.new(); var b := StyleBoxFlat.new(); b.bg_color = Color(c).darkened(.62); b.border_color = Color(c); b.set_border_width_all(maxi(2, int(px / 26))); b.set_corner_radius_all(int(px)); b.set_content_margin_all(px * .17); p.add_theme_stylebox_override("panel", b); p.custom_minimum_size = Vector2(px, px); p.size_flags_vertical = Control.SIZE_SHRINK_CENTER; p.size_flags_horizontal = Control.SIZE_SHRINK_CENTER; p.add_child(Ui.ico(ic_, int(px * .62), Color(c).lightened(.25))); return p
func fill() -> void:
	Ui.clear(body); Ui.clear(foot); var s := G.sim; var F := s.faith; var r := s.R(); var h := Ui.h(24); Ui.fill(h); body.add_child(h)
	if make_: _creator(h); return
	var l := Ui.v(9); l.custom_minimum_size.x = 560; h.add_child(l)
	if r.faith and F.all.has(r.faith):
		var f: Dictionary = F.all[r.faith]; var t := Ui.h(16); l.add_child(t); t.add_child(seal(f.ic, f.col, 104)); var q := Ui.v(3); Ui.grow(q); t.add_child(q); q.add_child(Ui.para(T.s(f.n), 27, Ui.GOLD, 0, "title")); q.add_child(Ui.para(T.f("Nació en %d en %s · %d provincias la siguen|Born in %d in %s · followed by %d provinces", [f.y, s.provs[f.pid].name(), F.followers(f.id)]), 17, Ui.DIM))
		var u := F.unity(r); l.add_child(Ui.lab(T.f("Unidad de fe en tu reino: %s|Unity of faith in your realm: %s", ["%d %%" % int(roundf(u * 100))]), 18)); l.add_child(Ui.bar(u, 1.0, Color(f.col), 12, T.s("Las doctrinas solo dan su efecto completo si todo el reino las comparte|Doctrines only give their full effect if the whole realm shares them")))
		for x in f.ten: var tn: Dictionary = CourtDB.TENETS[x]; var c := Ui.h(12); l.add_child(Ui.card(c)); c.add_child(Ui.ico(tn.icon, 34, Color(f.col).lightened(.2))); var w := Ui.v(0); Ui.grow(w); c.add_child(w); w.add_child(Ui.lab(T.s(tn.n), 19)); w.add_child(Ui.para(DB.eff_text(tn.e) + (" " + T.s(tn.d) if tn.has("d") else ""), 16, Ui.DIM)); if f.h == s.ph: c.add_child(Ui.btn(T.s("Reformar|Reform"), _reform.bind(x), "", "", T.f("Cambia esta doctrina por %d de prestigio|Replace this doctrine for %d prestige", [F.cost() * 2])))
		l.add_child(Ui.head(T.s("Enviar misioneros|Send missionaries"))); var tg := F.targets(); var wt := F.miss_y - s.year
		if wt > 0: l.add_child(Ui.para(T.f("Tus misioneros descansan %d años más.|Your missionaries rest for %d more years.", [wt]), 17, Ui.DIM))
		elif tg.is_empty(): l.add_child(Ui.para(T.s("No hay tierras vecinas por convertir.|There are no neighbouring lands to convert."), 17, Ui.DIM))
		else:
			var ch := Ui.h(8); ch.add_child(Ui.lab(T.s("Coste|Cost"), 16, Ui.DIM)); ch.add_child(Ui.cost(F.mission_cost(), s)); l.add_child(ch); var fl := Ui.v(4); l.add_child(Ui.scroll(fl))
			for pid in tg.slice(0, 14): var p := s.provs[pid]; var b := Ui.btn("%s  ·  %s  ·  %s" % [p.name(), "%d %%" % int(roundf(F.mission_p(pid) * 100)), F.title(p.faith)], _send.bind(pid), "footprint"); b.alignment = HORIZONTAL_ALIGNMENT_LEFT; fl.add_child(b)
	else:
		var t := Ui.h(16); l.add_child(t); t.add_child(seal("campfire", "8a7a66", 104)); var q := Ui.v(3); Ui.grow(q); t.add_child(q); q.add_child(Ui.para(T.s("Viejas costumbres|Old ways"), 27, Ui.GOLD, 0, "title")); q.add_child(Ui.para(T.s("Tu pueblo honra al fuego, a los muertos y a la lluvia, sin templo ni palabra escrita.|Your people honour the fire, the dead and the rain, with no temple and no written word."), 18, Ui.DIM))
		l.add_child(Ui.para(T.s("Una fe propia une a las provincias, da tres doctrinas a tu elección y hace amigos entre quienes la comparten. También hace enemigos.|A faith of your own unites your provinces, grants three doctrines of your choosing and makes friends among those who share it. It also makes enemies."), 18))
	var why := F.can_found(); var bt := Ui.btn(T.f("Fundar una fe (%d de prestigio)|Found a faith (%d prestige)", [F.cost()]), func(): make_ = true; if nm == "": nm = T.s(F.random_name()); fill(), "holy-symbol", "Primary", why); bt.disabled = why != ""; foot.add_child(Ui.grow(Ui.para(why, 17, Ui.DIM))); foot.add_child(bt)
	# mundo
	var v := Ui.v(8); Ui.fill(v); h.add_child(v); v.add_child(Ui.head(T.s("Las creencias del mundo|The beliefs of the world"))); var c := Ui.v(8); v.add_child(Ui.scroll(c)); var ls: Array = F.all.values().filter(func(f): return F.followers(f.id) > 0); ls.sort_custom(func(a, b): return F.followers(a.id) > F.followers(b.id)); var tot := 0
	for p in s.provs: if p and p.owner: tot += 1
	for f in ls:
		var q := Ui.h(12); v.set_meta("n", 1); c.add_child(Ui.card(q)); q.add_child(seal(f.ic, f.col, 54)); var w := Ui.v(2); Ui.grow(w); q.add_child(w); w.add_child(Ui.lab(T.s(f.n), 19, Ui.GOLD if f.id == r.faith else Ui.TEXT)); w.add_child(Ui.para(", ".join(f.ten.map(func(x): return T.s(CourtDB.TENETS[x].n))), 15, Ui.DIM)); w.add_child(Ui.bar(F.followers(f.id), tot, Color(f.col), 8)); var hs: String = s.houses[f.h].name if s.houses.has(f.h) else "—"
		w.add_child(Ui.lab(T.f("%d provincias · fundada en %d por la casa %s|%d provinces · founded in %d by house %s", [F.followers(f.id), f.y, hs]), 15, Ui.DIM))
		if f.id != r.faith: var ok: bool = s.provs.any(func(p): return p and p.faith == f.id and p.known); var b := Ui.btn(T.s("Adoptar|Adopt"), _adopt.bind(f.id), "", "", T.s("Tu reino cambia de fe; pierdes 8 de estabilidad|Your realm changes faith; you lose 8 stability")); b.disabled = not ok; b.size_flags_vertical = Control.SIZE_SHRINK_CENTER; q.add_child(b)
	if ls.is_empty(): c.add_child(Ui.para(T.s("Todavía no ha nacido ninguna gran fe.|No great faith has been born yet."), 19, Ui.DIM))
	c.add_child(Ui.para(T.f("%d provincias mantienen las viejas costumbres.|%d provinces keep the old ways.", [F.followers(0)]), 16, Ui.DIM))
func _adopt(id: int) -> void: Main.me.dialog(T.s("Cambiar de fe|Change faith"), T.f("¿Adoptar %s? Quienes la comparten te verán mejor; los demás, peor.|Adopt %s? Those who share it will think better of you; others, worse.", [G.sim.faith.title(id)]), [[T.s("Adoptar|Adopt"), func(): G.sim.faith.adopt(id); Audio.play("chant"); fill()], [T.s("Cancelar|Cancel"), Callable()]])
func _send(pid: int) -> void:
	var s := G.sim; var n := s.provs[pid].name(); match s.faith.mission(pid):
		1: Audio.play("chant"); s.say(T.f("%s escucha y cree.|%s listens and believes.", [n]), "holy-symbol", pid)
		0: Audio.play("bad"); s.say(T.f("En %s nadie quiso escuchar.|In %s no one wanted to listen.", [n]), "footprint", pid)
		_: Audio.play("bad"); s.say(T.s("No tienes con qué enviarlos|You lack the means to send them"), "info")
	fill()
func _reform(old: String) -> void:
	var s := G.sim; var b := Box.new().under(self); game.add_child(b); b.setup(T.s("Elige la nueva doctrina|Choose the new doctrine"), Vector2(900, 640), "holy-symbol"); var f: Dictionary = s.faith.all[s.R().faith]
	for x in CourtDB.TENETS: if not f.ten.has(x): b.body.add_child(_tenet(x, false, func(): Audio.play("good" if s.faith.reform(old, x) else "bad"); b.close(); fill()))
func _tenet(x: String, on: bool, cb: Callable) -> Button:
	var tn: Dictionary = CourtDB.TENETS[x]; var b := Ui.btn("", cb, "", "Primary" if on else ""); b.custom_minimum_size = Vector2(0, 62); Ui.grow(b); var c := Ui.h(12); Ui.full(c); c.offset_left = 12; b.add_child(c); c.add_child(Ui.ico(tn.icon, 32, Color("241810") if on else Ui.GOLD)); var w := Ui.v(0); w.alignment = BoxContainer.ALIGNMENT_CENTER; c.add_child(w); w.add_child(Ui.lab(T.s(tn.n), 18, Color("241810") if on else Ui.TEXT)); w.add_child(Ui.lab(T.s(tn.d) if tn.has("d") else DB.eff_text(tn.e), 15, Color("4a3214") if on else Ui.DIM))
	c.mouse_filter = Control.MOUSE_FILTER_IGNORE; for q in c.find_children("*", "Control", true, false): q.mouse_filter = Control.MOUSE_FILTER_IGNORE
	return b
func _creator(h: HBoxContainer) -> void:
	var s := G.sim; var F := s.faith; var l := Ui.v(12); l.custom_minimum_size.x = 520; h.add_child(l); l.add_child(seal(ic, col, 210)); l.add_child(Ui.head(T.s("Nombre|Name"))); var e := LineEdit.new(); e.text = nm; e.max_length = 38; e.text_changed.connect(func(x): nm = x); var nh := Ui.h(6); Ui.grow(e); nh.add_child(e); nh.add_child(Ui.ibtn("perspective-dice-six-faces-random", func(): nm = T.s(F.random_name()); fill(), T.s("Otro nombre|Another name"))); l.add_child(nh)
	l.add_child(Ui.head(T.s("Símbolo|Symbol"))); var g := Ui.flow(6); l.add_child(g)
	for x in CourtDB.FAITH_IC: g.add_child(Ui.ibtn(x, func(): ic = x; fill(), "", 52, "Primary" if x == ic else ""))
	l.add_child(Ui.head(T.s("Color|Colour"))); l.add_child(Ui.swatches(CourtDB.FAITH_C, col, func(c): col = c; fill(), 36))
	var v := Ui.v(8); Ui.fill(v); h.add_child(v); v.add_child(Ui.head(T.f("Elige tres doctrinas (%d de 3)|Choose three doctrines (%d of 3)", [ten.size()]))); var tg := Ui.grid(2, 8); Ui.grow(tg); v.add_child(Ui.scroll(tg))
	for x in CourtDB.TENETS: tg.add_child(_tenet(x, ten.has(x), func(): _pick(x)))
	foot.add_child(Ui.btn(T.s("Volver|Back"), func(): make_ = false; fill())); var b := Ui.btn(T.s("Fundar|Found"), _found, "holy-symbol", "Primary"); b.disabled = ten.size() != 3; foot.add_child(b)
func _pick(x: String) -> void:
	if ten.has(x): ten.erase(x)
	elif ten.size() < 3: ten.append(x)
	fill()
func _found() -> void:
	var n := nm.strip_edges().replace("|", ""); if n == "": return
	if G.sim.faith.found(n, ic, col, ten): make_ = false; Audio.play("chant"); Main.me.dialog(T.s("Nace una fe|A faith is born"), T.f("Desde hoy, el fuego de %s tiene un nombre: %s.|From today, the fire of %s has a name: %s.", [G.sim.provs[G.sim.R().capital].name(), n]), [[T.s("Así sea|So be it"), Callable()]]); fill()
