class_name WinArmy
extends Box
var game: Game
var id := 0
func _init(a: int) -> void: id = a
func _ready() -> void: setup(T.s("Ejércitos|Armies"), Vector2(1400, 840), "crossed-swords", false); fill()
func mine() -> Array: return G.sim.armies.values().filter(func(a): return a.realm == G.sim.pr)
func fill() -> void:
	var s := G.sim; Ui.clear(body); var l := mine(); var h := Ui.h(20); Ui.fill(h); body.add_child(h); var a: Army = s.armies.get(id)
	if a == null or a.realm != s.pr: a = l[0] if l.size() else null; id = a.id if a else 0
	var lv := Ui.v(8); lv.custom_minimum_size.x = 400; h.add_child(lv); lv.add_child(Ui.chip("spear-feather", T.f("Regimientos por reclutar: %d de %d|Regiments to recruit: %d of %d", [int(s.R().men), int(s.men_cap(s.R()))]), T.s("Crecen con la población, los cuarteles, las leyes y la milicia.|They grow with population, barracks, laws and militia."), Ui.GOLD))
	lv.add_child(Ui.para(T.f("Cada regimiento son unos %d combatientes en esta era.|Each regiment is about %d fighters in this era.", [SimWar.REG_MEN[s.era]]), 16, Ui.DIM)); var ls := Ui.v(6); lv.add_child(Ui.scroll(ls))
	for x in l:
		var b := Ui.btn("", func(): id = x.id; fill(), "", "Primary" if x.id == id else ""); b.custom_minimum_size.y = 62; b.text = T.f("Ejército %s · %s hombres\n%s|Army %s · %s men\n%s", [x.name, T.num(s.war.men_of(x)), s.provs[x.pid].name()]); b.alignment = HORIZONTAL_ALIGNMENT_LEFT; ls.add_child(b)
	if l.is_empty(): ls.add_child(Ui.para(T.s("Todavía no hay nadie en armas. Recluta tu primer regimiento.|No one is under arms yet. Recruit your first regiment."), 18, Ui.DIM))
	var r := Ui.v(10); Ui.fill(r); h.add_child(r)
	if a:
		var th := Ui.h(12); r.add_child(th); th.add_child(Ui.title(T.s("Ejército |Army ") + a.name, 26)); th.add_child(Ui.spring()); th.add_child(Ui.btn(T.s("Ver en el mapa|Show on map"), func(): close(); game._drop_city(); map_go(a), "position-marker"))
		if a.size() >= 2: th.add_child(Ui.btn(T.s("Dividir|Split"), func(): s.war.split(a); fill()))
		var ot := l.filter(func(x): return x.id != a.id and x.pid == a.pid); if ot.size(): th.add_child(Ui.btn(T.s("Unir los de aquí|Merge those here"), _merge.bind(a, ot)))
		th.add_child(Ui.btn(T.s("Licenciar|Disband"), func(): s.war.disband(a); fill(), "", "Danger"))
		var c: Person = s.people.get(a.commander); var ch := Ui.h(14); r.add_child(Ui.card(ch))
		if c: ch.add_child(Portrait.of(s, c, Vector2(72, 90)))
		var cv := Ui.v(4); Ui.grow(cv); ch.add_child(cv); cv.add_child(Ui.lab(T.s("Al mando: |In command: ") + (c.full() if c else T.s("nadie|no one")), 20)); if c: cv.add_child(Ui.lab(T.f("Marcial %d: +%d %% de fuerza|Martial %d: +%d%% strength", [c.skill("mar"), int(c.skill("mar") * 2.8)]), 17, Ui.DIM))
		var mb := MenuButton.new(); mb.flat = false; mb.text = T.s("Cambiar comandante|Change commander"); mb.size_flags_vertical = Control.SIZE_SHRINK_CENTER; ch.add_child(mb); mb.about_to_popup.connect(_cmds.bind(mb, a)); var mv := Ui.v(4); mv.custom_minimum_size.x = 200; mv.add_child(Ui.lab(T.s("Moral|Morale"), 16, Ui.DIM)); mv.add_child(Ui.bar(a.morale, 1, Ui.GOOD, 9)); mv.add_child(Ui.lab(T.f("Fuerza: %.1f|Power: %.1f", [s.war.power(a)]), 18)); ch.add_child(mv)
	r.add_child(Ui.para(T.s("Reclutar. Los regimientos nuevos se suman al ejército elegido si está en la capital; si no, a uno nuevo.|Recruit. New regiments join the selected army if it is in the capital; otherwise a new one."), 17, Ui.DIM)); var g := Ui.grid(3, 10); r.add_child(Ui.scroll(g))
	for k in DB.UNIT_ORDER:
		var U: Dictionary = DB.UNITS[k]; if s.era < U.get("from", 1): continue
		var why := s.war.can_recruit(k); var v := Ui.v(6); var cd := Ui.card(v); Ui.grow(cd); g.add_child(cd); var uh := Ui.h(10); v.add_child(uh); uh.add_child(Ui.ico(U.icon, 40, Color("ecd9a8"))); var uv := Ui.v(0); Ui.grow(uv); uh.add_child(uv); uv.add_child(Ui.lab(T.s(U.n[s.era]), 19, Ui.TEXT, "bold")); uv.add_child(Ui.lab(T.f("Ataque %.1f · Defensa %.1f|Attack %.1f · Defence %.1f", [U.atk, U.def]), 16, Ui.DIM)); if U.has("siege"): uv.add_child(Ui.lab(T.s("Triple contra murallas|Triple against walls"), 15, Ui.INFO))
		v.add_child(Ui.cost(s.war.recruit_cost(k), s)); var bh := Ui.h(6); v.add_child(bh); bh.add_child(Ui.lab(T.f("En filas: %d|In ranks: %d", [int(a.units.get(k, 0)) if a else 0]), 17)); bh.add_child(Ui.spring())
		for n in [1, 5]: var b := Ui.btn("+%d" % n, _rec.bind(k, n), "", "Primary" if n == 1 else "", why); b.disabled = why != ""; bh.add_child(b)
func map_go(a: Army) -> void: game.map.look(a.pid, 28.0); game._on_army(a.id)
func _rec(k: String, n: int) -> void:
	var s := G.sim; var a: Army = s.armies.get(id); if a and (a.pid != s.R().capital or a.path.size()): a = null
	var ok := false
	for i in n: ok = s.war.recruit(k, a) or ok
	Audio.play("march" if ok else "no"); if a == null: var q := s.war.home_army(); if q: id = q.id
	s.map_changed.emit(); fill()
func _cmds(b: MenuButton, a: Army) -> void:
	var s := G.sim; var p := b.get_popup(); p.clear(); p.add_item(T.s("Nadie|No one"), 0); var l := s.family().filter(func(x): return x.age(s.year) >= 16 and x.age(s.year) < 65); l.sort_custom(func(x, y): return x.skill("mar") > y.skill("mar"))
	for x in l.slice(0, 16): p.add_item("%s · %s %d" % [x.first, T.s("Marcial|Martial"), x.skill("mar")], x.id)
	for q in p.id_pressed.get_connections(): p.id_pressed.disconnect(q.callable)
	p.id_pressed.connect(_cmd.bind(a))
func _cmd(i: int, a: Army) -> void:
	for x in mine(): if x.commander == i: x.commander = 0
	a.commander = i; fill()
func _merge(a: Army, l: Array) -> void:
	for x in l: G.sim.war.merge(a, x)
	fill()
