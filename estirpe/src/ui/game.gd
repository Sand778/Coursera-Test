class_name Game
extends Control
## Pantalla de juego: tiempo, barra superior, navegacion, avisos, panel lateral y ventanas.
const SPD := [0.0, .7, 2.5, 6.0, 14.0, 24.0]
const NAV := [["family","family-tree","Familia|Family",KEY_F,1], ["realm","throne-king","Reino|Realm",KEY_R,1], ["court","crown","Corte|Court",KEY_K,1], ["tech","book-cover","Saberes|Knowledge",KEY_T,1], ["teams","three-friends","Equipos|Teams",KEY_G,1],
	["army","crossed-swords","Ejércitos|Armies",KEY_E,1], ["houses","shaking-hands","Casas|Houses",KEY_C,1], ["market","trade","Comercio|Trade",KEY_M,1], ["faith","holy-symbol","Creencias|Beliefs",KEY_J,2], ["stock","chart","Bolsa|Exchange",KEY_B,6], ["book","open-book","Libro|Book",KEY_L,1], ["deeds","laurels-trophy","Hazañas|Deeds",KEY_H,1], ["space","galaxy","Espacio|Space",KEY_X,8]]
const MODES := [["politico","flying-flag","Mapa político|Political map"],["opinion","shaking-hands","Relaciones|Relations"],["nacion","three-friends","Identidad de los pueblos|Peoples' identity"],["fe","holy-symbol","Creencias|Beliefs"],["poblacion","village","Población y desarrollo|Population and development"],["terreno","mountains","Terreno|Terrain"]]
var map: WorldMap
var win: Box
var s: Sim
var acc := 0.0
var city: City
var cityui: Control
var top := {}
var alerts: HBoxContainer
var goals: PanelContainer
var side: Control
var log_box: VBoxContainer
var speed_btns: Array = []
var pid := 0
var aid := 0
var ui_t := 0.0
var held := 0              ## velocidad guardada mientras hay una ventana
var pending: Array = []    ## ventanas que esperan turno
var hud: Control
var year_l: Label
var year_bar: ProgressBar
var nav_box: VBoxContainer
var last_auto := 0

func _ready() -> void:
	s = G.sim; mouse_filter = Control.MOUSE_FILTER_IGNORE; s.war.interactive = G.settings.battles; G.speed = 0; last_auto = s.year
	hud = Ui.full(Control.new()); hud.mouse_filter = Control.MOUSE_FILTER_IGNORE; add_child(hud); _top(); _nav(); _modes()
	alerts = Ui.h(8); alerts.set_anchors_preset(Control.PRESET_CENTER_TOP); alerts.grow_horizontal = Control.GROW_DIRECTION_BOTH; alerts.offset_top = 104; hud.add_child(alerts)
	log_box = Ui.v(5); log_box.set_anchors_preset(Control.PRESET_BOTTOM_LEFT); log_box.grow_vertical = Control.GROW_DIRECTION_BEGIN; log_box.offset_left = 112; log_box.offset_bottom = -18; log_box.custom_minimum_size.x = 430; log_box.mouse_filter = Control.MOUSE_FILTER_IGNORE; hud.add_child(log_box)
	goals = Ui.panel(); goals.position = Vector2(112, 104); goals.custom_minimum_size.x = 370; hud.add_child(goals)
	for c in [[s.toast, _toast], [s.chapter_done, func(n): pending.push_front(["chapter", n])], [s.ruler_changed, func(o, n): pending.append(["succession", [o, n]])], [s.victory, func(): pending.append(["victory", null])], [s.finished, func(k): pending.append(["over", k])], [s.map_changed, func(): map.dirty = true], [s.struck, _struck], [s.war.battle_started, func(b): pending.push_front(["battle", b])]]: c[0].connect(c[1])
	map.province_clicked.connect(_on_prov); map.army_clicked.connect(_on_army); tree_exiting.connect(func(): map.province_clicked.disconnect(_on_prov); map.army_clicked.disconnect(_on_army); _drop_city(); map.active = true; map.visible = true)
	Audio.music("era%d" % s.era); Audio.ambient("mar"); refresh()
	if s.year == 1: open.call_deferred("intro")

# ------------------------------------------------------------------ barra superior
func _top() -> void:
	var bg := Ui.panel(); bg.set_anchors_and_offsets_preset(Control.PRESET_TOP_WIDE); bg.custom_minimum_size.y = 92; hud.add_child(bg); var h := Ui.h(14); bg.add_child(h)
	top.flag = FlagView.make(s.R().flag, Vector2(87, 58)); h.add_child(top.flag); top.pb = Button.new(); top.pb.custom_minimum_size = Vector2(62, 74); top.pb.tooltip_text = T.s("Tu personaje (F)|Your character (F)"); top.pb.pressed.connect(func(): open("person", s.me)); h.add_child(top.pb)
	var nv := Ui.v(0); nv.custom_minimum_size.x = 196; nv.alignment = BoxContainer.ALIGNMENT_CENTER; h.add_child(nv); top.name = Ui.lab("", 21, Ui.TEXT, "bold"); top.title = Ui.lab("", 17, Ui.DIM); top.realm = Ui.lab("", 17, Ui.GOLD)
	for l in [top.name, top.title, top.realm]: l.clip_text = true; l.text_overrun_behavior = TextServer.OVERRUN_TRIM_ELLIPSIS; nv.add_child(l)
	top.res = Ui.h(2); Ui.grow(top.res); h.add_child(top.res); top.chips = {}
	for k in ["food","wood","stone","metal","goods","money","energy","rp","prestige","men","stab"]:
		var c := Ui.v(0); c.custom_minimum_size.x = 76; c.alignment = BoxContainer.ALIGNMENT_CENTER; c.mouse_filter = Control.MOUSE_FILTER_STOP; var r := Ui.h(4); c.add_child(r); var info: Array = {men=["Regimientos disponibles|Available regiments","spear-feather"], stab=["Estabilidad|Stability","scales"]}.get(k, [])
		var ic: String = info[1] if info else DB.RES[k].icon; r.add_child(Ui.ico(ic, 21, Color("e9d9b4"))); var v := Ui.lab("0", 18, Ui.TEXT, "bold"); r.add_child(v); var d := Ui.lab("", 15, Ui.DIM); c.add_child(d); top.res.add_child(c); top.chips[k] = {c=c, v=v, d=d}
	var yv := Ui.v(3); yv.custom_minimum_size.x = 196; yv.alignment = BoxContainer.ALIGNMENT_CENTER; h.add_child(yv); year_l = Ui.lab("", 25, Ui.GOLD, "title"); yv.add_child(Ui.right(year_l)); top.era = Ui.lab("", 16, Ui.DIM); yv.add_child(Ui.right(top.era)); year_bar = Ui.bar(0, 1000, Ui.GOLD, 7); yv.add_child(year_bar)
	var sp := Ui.h(3); sp.size_flags_vertical = Control.SIZE_SHRINK_CENTER; h.add_child(sp)
	for i in 6: var b := Ui.ibtn(["pause-button","play-button","fast-forward-button","fast-arrow","sprint","lightning-trio"][i], func(): set_speed(i), T.s(["Pausa (Espacio)|Pause (Space)","Velocidad 1|Speed 1","Velocidad 2|Speed 2","Velocidad 3|Speed 3","Velocidad 4|Speed 4","Velocidad 5|Speed 5"][i]), 42); sp.add_child(b); speed_btns.append(b)
	h.add_child(Ui.ibtn("hamburger-menu", func(): open("menu"), T.s("Menú (Esc)|Menu (Esc)"), 46))
func _nav() -> void:
	nav_box = Ui.v(4); nav_box.position = Vector2(10, 104); hud.add_child(nav_box)
func _nav_fill() -> void:
	if nav_box.has_meta("e") and nav_box.get_meta("e") == s.era * 10 + int(s.nomad()): return
	nav_box.set_meta("e", s.era * 10 + int(s.nomad())); Ui.clear(nav_box)
	for n in NAV:
		if s.era < n[4]: continue
		var b := Ui.btn("", func(): open(n[0]), "", "", "%s (%s)" % [T.s(n[2]), OS.get_keycode_string(n[3])]); b.custom_minimum_size = Vector2(90, 58); var v := Ui.v(-2); v.alignment = BoxContainer.ALIGNMENT_CENTER; v.mouse_filter = Control.MOUSE_FILTER_IGNORE; Ui.full(v); b.add_child(v); var i := Ui.ico(n[1], 28, Color("ecd9a8")); i.size_flags_horizontal = Control.SIZE_SHRINK_CENTER; i.mouse_filter = Control.MOUSE_FILTER_IGNORE; v.add_child(i); v.add_child(Ui.center(Ui.lab(T.s(n[2]), 15))); nav_box.add_child(b)
	var st := Ui.btn("", func(): open("store"), "", "Ghost", T.s("Tienda|Store")); st.custom_minimum_size = Vector2(90, 44); st.icon = Ico.tex("shop"); st.expand_icon = true; st.icon_alignment = HORIZONTAL_ALIGNMENT_CENTER; st.visible = Platform.store_ready(); nav_box.add_child(st)
func _modes() -> void:
	var h := Ui.h(4); h.set_anchors_preset(Control.PRESET_BOTTOM_RIGHT); h.grow_horizontal = Control.GROW_DIRECTION_BEGIN; h.grow_vertical = Control.GROW_DIRECTION_BEGIN; h.offset_right = -16; h.offset_bottom = -16; hud.add_child(h); top.modes = h
	for m in MODES: h.add_child(Ui.ibtn(m[1], func(): map.mode = m[0]; map.dirty = true; _mode_sel(), T.s(m[2]), 48))
	h.add_child(Ui.gap(6)); h.add_child(Ui.ibtn("position-marker", func(): _drop_city(); map.look(s.band.pid if s.nomad() else s.R().capital, 30.0), T.s("Ir a la capital (Inicio)|Go to the capital (Home)"), 48)); _mode_sel()
func _mode_sel() -> void:
	for i in MODES.size(): top.modes.get_child(i).modulate = Color(1.25, 1.1, .75) if map.mode == MODES[i][0] else Color(.8, .78, .74)

func _struck(p: int, k: String, _f: Array) -> void:
	## se oye y se ve: temblor si la ciudad esta abierta, marca en el mapa si no
	map.dirty = true
	if s.provs[p].owner != s.pr: return
	Audio.play("thunder" if k in ["huracan","inundacion","solar"] else "fall")
	if city and city.pid == p: city.shake = 1.4; city.refresh()
func set_speed(i: int) -> void:
	if win: held = i; return
	if i > 0: G.last_speed = i
	G.speed = i; _speed_sel()
func _speed_sel() -> void: for i in 6: speed_btns[i].modulate = Color(1.35, 1.12, .6) if i == G.speed else Color(.78, .76, .72)

func refresh() -> void:
	if not alive(): return
	## valores de la barra; barato, se llama varias veces por segundo
	var r := s.R(); var me := s.ME(); var inc: Dictionary = s.income(); top.flag.set_flag(r.flag)
	var sig := "%d_%d_%d" % [s.me, int(me.age(s.year) / 6), s.era]
	if not top.has("psig") or top.psig != sig:
		top.psig = sig; Ui.clear(top.pb); var p := Portrait.of(s, me, Vector2(54, 66)); p.mouse_filter = Control.MOUSE_FILTER_IGNORE; top.pb.add_child(p); p.position = Vector2(4, 4); p.size = Vector2(54, 66)
	top.name.text = "%s %s" % [me.full(), s.H().name]; var g: Dictionary = DB.GOVS[r.gov]; var rl := T.s(g.r[1 if me.female else 0]) if r.in_office else T.s("En la oposición|In opposition"); top.title.text = T.f("%s · %d años|%s · aged %d", [rl, me.age(s.year)]); top.realm.text = r.title(); top.realm.tooltip_text = r.title()
	for k in top.chips:
		var c: Dictionary = top.chips[k]
		match k:
			"men": c.v.text = "%d" % int(r.men); c.d.text = "/ %d" % int(s.men_cap(r)); c.c.visible = not s.nomad(); c.c.tooltip_text = T.s("Regimientos que puedes reclutar ahora / máximo.|Regiments you can recruit now / maximum.")
			"stab":
				c.v.text = "%d" % int(r.stab); c.v.add_theme_color_override("font_color", Ui.BAD if r.stab < 35 else (Ui.GOOD if r.stab > 65 else Ui.TEXT)); var t := s.stab_target(); var sm := 0.0
				for x in t: sm += x[1]
				c.d.text = "→ %d" % int(clampf(sm, 0, 100)); c.c.tooltip_text = T.s("Estabilidad|Stability") + "\n" + Ui.parts_tip(t); c.c.visible = not s.nomad()
			_:
				var v: float = r.res.get(k, 0.0); var d: float = inc.t.get(k, 0.0); c.v.text = T.num(v); c.d.text = T.signed(d); c.d.add_theme_color_override("font_color", Ui.GOOD if d > .05 else (Ui.BAD if d < -.05 else Ui.DIM))
				c.c.visible = {money=not s.barter(), energy=s.era >= 7, metal=s.era >= 2 or v > 0}.get(k, true); c.c.tooltip_text = _res_tip(k, inc)
	var n10 := s.cy() if s.year <= 10000 else (s.year - 1) % 1000 + 1
	year_l.text = T.f("Año %s|Year %s", [str(s.year)]); top.era.text = "%s · %s" % [T.roman(s.era), T.s(DB.ERAS[s.era].n)]; year_bar.value = n10; year_bar.tooltip_text = T.f("Año %d de 1000 de este capítulo|Year %d of 1000 in this chapter", [n10])
	_nav_fill(); _speed_sel(); _alerts(); _goals()
func _res_tip(k: String, inc: Dictionary) -> String:
	var l := [T.s(DB.RES[k].n) if k != "money" else T.s(s.R().coin.get("n", DB.CURRENCY[s.era].n))]
	for x in inc.br.get(k, []): l.append("  %s  %s" % [T.signed(x[1]), T.s(x[0])])
	l.append(T.f("Total al año: %s|Yearly total: %s", [T.signed(inc.t.get(k, 0.0))])); return "\n".join(l)

# ------------------------------------------------------------------ avisos y objetivos
func alert_list() -> Array:
	## [icono, texto, accion, grave]
	var l := []; var r := s.R(); var y := s.year; var inc: Dictionary = r.inc
	if s.flags.has("open_peace"): l.append(["peace-dove", "Dicta tus condiciones de paz|Dictate your peace terms", func(): open("peace", s.flags.open_peace), true])
	if s.can_found(): l.append(["totem", "Todo listo para fundar tu tribu|Ready to found your tribe", func(): open("found"), true])
	for w in s.wars.values(): if w.ended == 0 and w.side(s.pr) != 0: var foe: Realm = s.realms[w.d if w.side(s.pr) == 1 else w.a]; l.append(["crossed-swords", T.f("Guerra contra %s (%d)|War against %s (%d)", [foe.title(), int(s.war.my_score(w))]), func(): open("peace", w.id), true])
	if inc.get("food", 0.0) < 0 and r.res.food + inc.food * 6 < 0: l.append(["death-skull", "El hambre se acerca|Famine approaches", func(): open("teams"), true])
	if s.heir_id() == 0: l.append(["broken-heart", "No tienes heredero|You have no heir", func(): open("family"), true])
	if s.ME().spouse == 0 and s.ME().age(y) >= 16 and s.ME().age(y) < 55: l.append(["diamond-ring", "Aún no tienes pareja|You have no partner yet", func(): open("wed", s.me), false])
	var cv := s.provs.filter(func(p): return p and p.cave == 2)
	if cv.size(): l.append(["cave-entrance", T.f("Cueva pintada sin explorar: %s|Unexplored painted cave: %s", [cv[0].name()]), func(): open("cave", cv[0].id), false])
	for t in DB.techs_of(s.era): if s.can_research(t[0]) == "": l.append(["book-cover", "Puedes investigar un nuevo saber|You can research new knowledge", func(): open("tech"), false]); break
	var un := r.provs.filter(func(x): return s.provs[x].unrest > 50)
	if un.size(): l.append(["torch", T.f("Descontento en %d provincias: %s|Unrest in %d provinces: %s", [un.size(), s.provs[un[0]].name()]), func(): focus(un[0]), false])
	if not s.nomad() and not s.court.auto and s.court.seats.size() < 5 and CourtDB.SEATS.keys().any(func(k): return not s.court.seats.has(k) and s.court.candidates(k).any(func(p): return s.court.seat_of(p.id) == "")): l.append(["throne-king", "Hay puestos vacantes en tu consejo|There are vacant seats on your council", func(): open("court"), false])
	if s.era >= 2 and r.faith == 0 and s.faith.can_found() == "": l.append(["holy-symbol", "Puedes fundar una fe|You can found a faith", func(): open("faith"), false])
	if s.calam.plague.size() and r.provs.any(func(x): return s.calam.sick(x)): l.append(["virus", T.f("%s recorre tus tierras|%s is crossing your lands", [T.s(s.calam.plague.n)]), func(): focus(r.provs.filter(func(x): return s.calam.sick(x))[0]), true])
	if r.debt > 0: l.append(["cash", T.f("Deuda: %s|Debt: %s", [T.num(r.debt)]), func(): open("market"), false])
	return l
func _alerts() -> void:
	var l := alert_list(); var sg := str(l.map(func(x): return x[1]))
	if alerts.has_meta("s") and alerts.get_meta("s") == sg: return
	alerts.set_meta("s", sg); Ui.clear(alerts)
	for a in l: var b := Ui.ibtn(a[0], a[2], T.s(a[1]), 50, "Primary" if a[3] else ""); alerts.add_child(b)
func goal_list() -> Array:
	if s.nomad(): return ["Funda tu tribu|Found your tribe", s.found_reqs()]
	var r := s.R(); var e := s.era; var done := DB.techs_of(e).filter(func(t): return r.techs.has(t[0])).size()
	var l := [[T.f("Saberes de la era: %d de %d|Knowledge of the age: %d of %d", [done, DB.techs_of(e).size()]), done == DB.techs_of(e).size()], [T.f("Dominio del mundo: %.1f %% de 33 %%|World dominion: %.1f%% of 33%%", [s.share() * 100]), s.share() >= .33]]
	if e == 1: l.append(["Gana tu primera guerra|Win your first war", s.stats.wars_won > 0]); l.append(["Explora una cueva|Explore a cave", s.stats.caves > 0])
	elif e < 10: l.append(["Levanta la maravilla de la era|Raise the wonder of the age", r.provs.any(func(x): return s.provs[x].blds.any(func(b): return b.l == "wonder" and b.e == e))])
	if e >= 3: l.append([T.f("Rutas comerciales: %d de %d|Trade routes: %d of %d", [r.routes.size(), s.dip.max_routes()]), r.routes.size() >= s.dip.max_routes()])
	for d in CourtDB.deeds_of(e): if l.size() < 6: var ok: bool = s.court.deeds.has(d[0]); var dt := s.court.deed_text(d).split("|"); l.append(["%s: %s|%s: %s" % [d[2].split("|")[0], dt[0], d[2].split("|")[1], dt[1]], ok])
	if e >= 8: l.append([T.f("Colonias espaciales: %d|Space colonies: %d", [s.cosmos.own.size()]), s.cosmos.own.size() >= (e - 7) * 5])
	return [DB.ERAS[e].n, l]
func _goals() -> void:
	goals.visible = G.settings.hints and city == null
	if not goals.visible: return
	var g := goal_list(); var sg := str(g)
	if goals.has_meta("s") and goals.get_meta("s") == sg: return
	goals.set_meta("s", sg); Ui.clear(goals); var v := Ui.v(4); goals.add_child(v); v.add_child(Ui.head(T.s(g[0]), 20))
	for x in g[1]: var h := Ui.h(8); h.add_child(Ui.ico("check-mark" if x[1] else "circle", 18, Ui.GOOD if x[1] else Ui.DIM)); h.add_child(Ui.para(T.s(x[0]), 18, Ui.DIM if x[1] else Ui.TEXT)); v.add_child(h)
	if s.nomad(): v.add_child(Ui.para(T.s("Haz clic en una tierra vecina para llevar allí a tu banda y cambia sus tareas en Equipos.|Click a neighbouring land to move your band there and change its tasks in Teams."), 17, Ui.DIM))
	if s.can_found(): v.add_child(Ui.btn(T.s("Fundar la tribu|Found the tribe"), func(): open("found"), "totem", "Primary"))

func _toast(txt: String, icon: String, p: int) -> void:
	Audio.play("tick"); var pn := Ui.panel(); pn.mouse_filter = Control.MOUSE_FILTER_PASS; var h := Ui.h(10); pn.add_child(h); h.add_child(Ui.ico(icon, 26, Ui.GOLD)); h.add_child(Ui.para(txt, 18)); pn.gui_input.connect(_toast_in.bind(p)); pn.custom_minimum_size.x = 430; if p: pn.mouse_default_cursor_shape = Control.CURSOR_POINTING_HAND
	log_box.add_child(pn)
	while log_box.get_child_count() > 6: var c := log_box.get_child(0); log_box.remove_child(c); c.queue_free()
	var tw := pn.create_tween(); tw.tween_interval(9.0); tw.tween_property(pn, "modulate:a", 0.0, 1.2); tw.tween_callback(pn.queue_free)

func _toast_in(e: InputEvent, p: int) -> void:
	if e is InputEventMouseButton and e.pressed and p and win == null: focus(p)

# ------------------------------------------------------------------ tiempo
## al cargar otra partida la pantalla vieja sigue viva durante el fundido: no debe tocar la simulacion liberada
func alive() -> bool: return G.sim == s and s != null
func _process(dt: float) -> void:
	if not alive(): return
	ui_t += dt
	if win == null and not s.over and G.speed > 0:
		acc = minf(acc + dt * SPD[G.speed], 2.0)
		if acc >= 1.0:
			acc -= 1.0; s.tick()
			if s.year % 2 == 0 or G.speed < 3: map.dirty = map.dirty or s.armies.size() > 0
			if G.settings.autosave and s.year - last_auto >= G.settings.autosave: last_auto = s.year; G.save("auto")
	if win == null: _next()
	if ui_t > (.3 if G.speed else .6): ui_t = 0.0; refresh(); if side and pid and city == null: _panel(true)
func _next() -> void:
	if pending.size(): var p: Array = pending.pop_front(); open(p[0], p[1])
	elif s.queue.size(): open("event", s.queue[0])
	elif s.flags.has("open_peace"): var w = s.flags.open_peace; s.flags.erase("open_peace"); if s.wars.has(w) and s.wars[w].ended == 0: open("peace", w)

func _unhandled_key_input(e: InputEvent) -> void:
	if not e is InputEventKey or not e.pressed or e.echo or win or not alive(): return
	var k: int = e.keycode
	if k == KEY_SPACE: set_speed(0 if G.speed else G.last_speed)
	elif k >= KEY_1 and k <= KEY_5: set_speed(k - KEY_0)
	elif k == KEY_HOME: map.look(s.band.pid if s.nomad() else s.R().capital, 30.0)
	elif k == KEY_ESCAPE:
		if city: _drop_city()
		elif pid or aid: deselect()
		else: open("menu")
	elif k == KEY_V and not s.nomad(): enter_city(pid if pid and s.provs[pid].owner == s.pr else s.R().capital)
	else:
		for n in NAV: if n[3] == k and s.era >= n[4]: open(n[0]); return

# ------------------------------------------------------------------ ventanas
func open(n: String, arg = null) -> void:
	if not alive(): return
	if win: var w := win; win = null; w.queue_free()
	else: held = G.speed
	G.speed = 0; _speed_sel(); var b: Box
	match n:
		"family": b = WinFamily.new(0)
		"person": b = WinFamily.new(int(arg))
		"wed": b = WinWed.new(int(arg))
		"realm": b = WinRealm.new()
		"court": b = WinCourt.new(int(arg) if arg else 0)
		"faith": b = WinFaith.new()
		"deeds": b = WinDeeds.new()
		"tech": b = WinTech.new()
		"teams": b = WinTeams.new()
		"army": b = WinArmy.new(int(arg) if arg else 0)
		"houses": b = WinHouses.new(int(arg) if arg else 0)
		"declare": b = WinDeclare.new(int(arg))
		"peace": b = WinPeace.new(int(arg)); s.flags.erase("open_peace")
		"market": b = WinMarket.new()
		"stock": b = WinStock.new()
		"book": b = WinBook.new()
		"space": b = WinSpace.new()
		"store": b = WinStore.new()
		"event": b = WinEvent.new(arg)
		"cave": b = WinCave.new(int(arg))
		"battle":
			if s.war.can_fight(arg): b = WinBattle.new(arg)
			else: s.war.battle = {}
		"chapter": b = WinChapter.new(int(arg))
		"succession": b = WinSuccession.new(arg)
		"victory": b = WinVictory.new()
		"found": b = WinFound.new()
		"intro": b = WinIntro.new()
		"over": Main.me.go("end", arg); return
		"menu": b = WinMenu.new()
	if b == null: G.speed = held; return
	if "game" in b: b.game = self
	win = b; Audio.play("page"); b.closed.connect(_closed.bind(b)); add_child(b)
func _closed(b: Box) -> void:
	if win != b: return
	win = null
	if not alive(): return
	G.speed = held; _speed_sel(); refresh(); map.dirty = true
	if side and pid: _panel(true)
	if city and is_instance_valid(cityui): cityui.fill()

# ------------------------------------------------------------------ seleccion
func deselect() -> void:
	pid = 0; aid = 0; map.sel_army = 0; map.select(0)
	if side: side.queue_free(); side = null
func focus(p: int) -> void: _drop_city(); map.look(p, minf(map.tdist, 34.0)); _on_prov(p, false)
func _on_army(id: int) -> void:
	if not alive() or not s.armies.has(id): return
	aid = id; map.sel_army = id; map.dirty = true; pid = s.armies[id].pid; map.select(pid); Audio.play("click"); _panel()
func _on_prov(p: int, right: bool) -> void:
	if win or not alive(): return
	if right:
		if aid and s.armies.has(aid) and s.armies[aid].realm == s.pr and p: _order(p)
		else: deselect()
		return
	if p == 0: deselect(); return
	if aid and not (s.armies.has(aid) and s.armies[aid].pid == p): aid = 0; map.sel_army = 0; map.dirty = true
	pid = p; map.select(p); Audio.play("tick"); _panel()
func _order(p: int) -> void:
	var a: Army = s.armies[aid]
	if s.war.order(a, p): Audio.play("march"); map.dirty = true; _toast(T.f("El ejército %s marcha hacia %s.|Army %s marches to %s.", [a.name, s.provs[p].name()]), "boots", p)
	else: Audio.play("no"); _toast(T.s("No hay camino: te falta alcance naval.|No path: you lack naval range."), "cancel", p)
func _panel(soft := false) -> void:
	if soft and side and side.has_method("fill"): side.fill(); return
	if side: side.queue_free()
	side = ProvPanel.new(); side.game = self; hud.add_child(side)

# ------------------------------------------------------------------ ciudad
func enter_city(p: int) -> void:
	if s.provs[p] == null or s.provs[p].owner != s.pr: return
	deselect(); Audio.play("page"); Audio.ambient("tierra"); map.active = false; map.visible = false
	if city == null: city = City.new(); Main.me.add_child(city)
	city.open(p); alerts.visible = false; goals.visible = false; top.modes.visible = false; log_box.offset_left = 460
	if cityui: cityui.queue_free()
	cityui = CityUi.new(); cityui.game = self; hud.add_child(cityui)
func _drop_city() -> void:
	if city == null: return
	Audio.ambient("mar"); Audio.hush(); city.queue_free(); city = null; cityui.queue_free(); cityui = null; map.active = true; map.visible = true; map.cam.current = true; map.dirty = true; alerts.visible = true; top.modes.visible = true; log_box.offset_left = 112; goals.visible = G.settings.hints
