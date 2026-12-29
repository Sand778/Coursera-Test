class_name ProvPanel
extends PanelContainer
## Panel derecho con los datos y acciones de la provincia o ejercito elegido.
var game: Game
var body: VBoxContainer
func _ready() -> void:
	custom_minimum_size = Vector2(430, 0); set_anchors_preset(Control.PRESET_TOP_RIGHT); grow_horizontal = Control.GROW_DIRECTION_BEGIN; offset_left = -444; offset_right = -14; offset_top = 104; offset_bottom = 104; body = Ui.v(9); add_child(body); body.minimum_size_changed.connect(func(): reset_size.call_deferred()); fill()
func fill() -> void:
	var s := G.sim; var p := s.provs[game.pid]; Ui.clear(body); reset_size.call_deferred()
	var h := Ui.h(10); body.add_child(h); var tv := Ui.v(0); Ui.grow(tv); h.add_child(tv); tv.add_child(Ui.title(p.name() if p.city == "" else p.city, 27)); tv.add_child(Ui.lab(T.s(DB.TERRAIN[p._ter].n) + (" · " + T.s("costa|coast") if p.coastal() else ""), 17, Ui.DIM)); h.add_child(Ui.ibtn("cancel", game.deselect, T.s("Cerrar|Close"), 38, "Ghost"))
	if not p.known: body.add_child(Ui.para(T.s("Nadie de los tuyos ha pisado esta tierra. Envía exploradores o acércate.|None of your people have set foot here. Send scouts or come closer."), 18, Ui.DIM)); _army(); return
	if p.owner:
		var r: Realm = s.realms[p.owner]; var oh := Ui.h(10); body.add_child(oh); oh.add_child(FlagView.make(r.flag, Vector2(60, 40))); var ov := Ui.v(0); Ui.grow(ov); oh.add_child(ov); ov.add_child(Ui.lab(r.title(), 19)); ov.add_child(Ui.lab(T.s("Casa |House ") + s.houses[r.house].name, 16, Ui.DIM))
		if not r.player: var op := s.dip.opinion(r, s.R()); var ol := Ui.lab("%+d" % int(op), 22, Ui.tint_op(op), "bold"); ol.tooltip_text = T.s("Opinión de ti|Opinion of you") + "\n" + Ui.parts_tip(s.dip.opinion_parts(r, s.R())); ol.mouse_filter = Control.MOUSE_FILTER_STOP; oh.add_child(ol)
	else: body.add_child(Ui.lab(T.s("Tierra sin dueño|Unclaimed land"), 18, Ui.DIM))
	var g := Ui.grid(2, 8); body.add_child(g)
	for x in [["village", T.num(p.pop), T.s("Población|Population")], ["checked-shield", "%.1f" % s.fort(p), T.s("Fortificación|Fortification")], [DB.GOODS[p.good].icon, T.s(DB.GOODS[p.good].n), T.s("Producto comercial|Trade good")], [DB.GOODS[p.good2].icon, T.s(DB.GOODS[p.good2].n), T.s("Yacimiento estratégico|Strategic deposit")] if p.good2 else []]: if x.size(): var c := Ui.chip(x[0], x[1], x[2]); Ui.grow(c); g.add_child(c)
	_bar(T.s("Desarrollo|Development"), p.dev, 100, Ui.GOLD)
	if p.owner == s.pr: _bar(T.s("Descontento|Unrest"), p.unrest, 100, Ui.BAD if p.unrest > 40 else Ui.INFO)
	if p.nat and p.nat != p.owner and s.realms.has(p.nat): body.add_child(Ui.para(T.f("Sus gentes aún se sienten %s.|Its people still see themselves as %s.", [T.s(s.realms[p.nat].name)]), 17, Ui.INFO))
	if p.occ: body.add_child(Ui.chip("castle", T.f("Ocupada por %s|Occupied by %s", [s.realms[p.occ].title()]), "", Ui.BAD))
	elif p.siege > 0: _bar(T.s("Asedio|Siege"), p.siege, 1, Ui.BAD)
	if p.cave == 2: body.add_child(Ui.btn(T.s("Descifrar la cueva pintada|Decipher the painted cave"), func(): game.open("cave", p.id), "cave-entrance", "Primary"))
	_actions(p); _army(); _hist(p)
func _bar(t: String, v: float, mx: float, c: Color) -> void:
	var h := Ui.h(10); var l := Ui.lab(t, 17, Ui.DIM); l.custom_minimum_size.x = 120; h.add_child(l); h.add_child(Ui.bar(v, mx, c, 9)); if mx > 1: h.add_child(Ui.lab("%d" % int(v), 17))
	body.add_child(h)
func _actions(p: Prov) -> void:
	var s := G.sim; var v := Ui.v(6); body.add_child(v)
	if s.nomad():
		if p.id == s.band.pid: v.add_child(Ui.chip("campfire", T.f("Aquí acampa tu banda: %d personas|Your band camps here: %d people", [int(s.band.n)]))); v.add_child(Ui.chip("deer", T.f("Caza agotada: %d %%|Game depleted: %d%%", [int(s.band.dep.get(p.id, 0.0) * 100)]), T.s("Cuanto más tiempo te quedas, menos queda por cazar.|The longer you stay, the less there is to hunt.")))
		elif s.band_reach().has(p.id): var b := Ui.btn(T.s("Llevar la banda aquí|Move the band here"), _move.bind(p.id), "footprint", "Primary", T.s("Cuesta 5 de alimento, o nada si hay hambre|Costs 5 food, or nothing if starving")); b.disabled = s.R().res.food < 5; v.add_child(b)
		else: v.add_child(Ui.lab(T.s("Demasiado lejos para ir a pie.|Too far to walk."), 17, Ui.DIM))
		return
	if p.owner == s.pr:
		v.add_child(Ui.btn(T.s("Entrar y construir (V)|Enter and build (V)"), func(): game.enter_city(p.id), "village", "Primary"))
		var y := s.prov_yield(p); var f := Ui.flow(12); v.add_child(f)
		for k in y: if y[k] > .05: f.add_child(Ui.chip(DB.RES[k].icon, T.signed(y[k]), T.s(DB.RES[k].n), Ui.TEXT, 20))
		v.add_child(Ui.lab(T.f("Edificios: %d · Manos libres: %d|Buildings: %d · Free hands: %d", [p.blds.size(), s.slots(p) - s.used_slots(p)]), 17, Ui.DIM))
	elif p.owner == 0:
		var why := s.can_settle(p.id); var b := Ui.btn(T.s("Asentarse aquí|Settle here"), _settle.bind(p.id), "footprint", "Primary", why); b.disabled = why != ""; v.add_child(b); v.add_child(Ui.cost(s.settle_cost(), s))
		if why: v.add_child(Ui.lab(why, 17, Ui.BAD))
	else:
		var h := Ui.h(8); v.add_child(h); h.add_child(Ui.grow(Ui.btn(T.s("Diplomacia|Diplomacy"), func(): game.open("houses", p.owner), "shaking-hands")))
		var w := s.dip.at_war(s.pr, p.owner)
		if w: h.add_child(Ui.grow(Ui.btn(T.s("Ver la guerra|View war"), func(): game.open("peace", w.id), "crossed-swords", "Danger")))
		else: var why := s.dip.blocked("war", s.realms[p.owner]); var b := Ui.btn(T.s("Declarar la guerra|Declare war"), func(): game.open("declare", p.owner), "crossed-swords", "Danger", why); b.disabled = why != ""; h.add_child(Ui.grow(b))
func _army() -> void:
	var s := G.sim; var l := s.armies.values().filter(func(a): return a.pid == game.pid)
	if l.is_empty(): return
	body.add_child(HSeparator.new())
	for a in l:
		var r: Realm = s.realms[a.realm]; var on: bool = a.id == game.aid; var c := Ui.v(6); body.add_child(Ui.card(c, "Sel" if on else "Card")); var h := Ui.h(8); c.add_child(h); h.add_child(FlagView.make(r.flag, Vector2(42, 28))); h.add_child(Ui.grow(Ui.lab(T.f("Ejército %s · %s hombres|Army %s · %s men", [a.name, T.num(s.war.men_of(a))]), 18)))
		var f := Ui.flow(10); c.add_child(f)
		for k in a.units: if a.units[k] >= .5: f.add_child(Ui.chip(DB.UNITS[k].icon, "%.0f" % a.units[k], T.s(DB.UNITS[k].n[s.era])))
		var mh := Ui.h(10); c.add_child(mh); mh.add_child(Ui.lab(T.s("Moral|Morale"), 16, Ui.DIM)); mh.add_child(Ui.bar(a.morale, 1, Ui.GOOD, 7))
		if a.realm == s.pr:
			var bh := Ui.h(6); c.add_child(bh)
			if not on: bh.add_child(Ui.btn(T.s("Elegir|Select"), func(): game._on_army(a.id)))
			else: c.add_child(Ui.para(T.s("Clic derecho en el mapa para darle un destino.|Right-click on the map to give it a destination."), 16, Ui.GOLD))
			bh.add_child(Ui.btn(T.s("Detalles|Details"), func(): game.open("army", a.id)))
			if a.path.size(): c.add_child(Ui.chip("boots", T.f("Marcha hacia %s|Marching to %s", [s.provs[a.path[-1]].name()])))
func _hist(p: Prov) -> void:
	var s := G.sim; var l := p.hist.filter(func(x): return x[1] and s.realms.has(x[1]))
	if l.size() < 2: return
	body.add_child(HSeparator.new()); body.add_child(Ui.lab(T.s("Dueños de esta tierra|Owners of this land"), 17, Ui.GOLD))
	for x in l.slice(maxi(0, l.size() - 4)): body.add_child(Ui.lab("%d · %s" % [x[0], s.realms[x[1]].title()], 16, Ui.DIM))
func _move(p: int) -> void:
	if G.sim.band_move(p): Audio.play("march"); fill(); game.refresh()
func _settle(p: int) -> void:
	if G.sim.settle(p): Audio.play("build"); fill(); game.refresh()
