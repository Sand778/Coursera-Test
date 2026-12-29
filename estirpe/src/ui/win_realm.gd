class_name WinRealm
extends Box
## Gobierno, leyes, moneda, uniformes, bandera y nombre del pais.
var game: Game
var tab := 0
var tabs: HBoxContainer
var draft := {}
var pv: CoinView
var v3: View3D
const TB := [["Gobierno|Government","throne-king"],["Leyes|Laws","scales"],["Moneda|Currency","two-coins"],["Uniformes|Uniforms","shirt"],["Bandera y nombre|Flag and name","flying-flag"]]
func _ready() -> void: setup(G.sim.R().title(), Vector2(1500, 890), "throne-king"); tabs = Ui.h(8); body.get_parent().get_parent().get_parent().add_child(tabs); body.get_parent().get_parent().get_parent().move_child(tabs, 2); fill()
func fill() -> void:
	Ui.clear(tabs); Ui.clear(body); v3 = null; pv = null
	for i in TB.size(): tabs.add_child(Ui.btn(T.s(TB[i][0]), func(): tab = i; draft = {}; fill(), TB[i][1], "Primary" if tab == i else ""))
	match tab:
		0: _gov()
		1: _laws()
		2: _coin()
		3: _uni()
		4: _flag()
func _gov() -> void:
	var s := G.sim; var r := s.R(); var h := Ui.h(24); body.add_child(h); var l := Ui.v(8); l.custom_minimum_size.x = 440; h.add_child(l); l.add_child(Ui.head(T.f("Estabilidad: %d|Stability: %d", [int(r.stab)]), 22)); l.add_child(Ui.bar(r.stab, 100, Ui.GOOD if r.stab > 50 else Ui.BAD, 12)); var sm := 0.0
	for x in s.stab_target(): sm += x[1]; var q := Ui.h(8); q.add_child(Ui.grow(Ui.lab(T.s(x[0]), 18, Ui.DIM))); q.add_child(Ui.lab("%+d" % int(roundf(x[1])), 18, Ui.tint_op(x[1] * 6))); l.add_child(q)
	l.add_child(Ui.lab(T.f("Tiende hacia %d|Heading towards %d", [int(clampf(sm, 0, 100))]), 18, Ui.GOLD)); l.add_child(HSeparator.new())
	for x in [["castle", T.f("Provincias: %d (gobernables %d)|Provinces: %d (manageable %d)", [r.provs.size(), s.realm_limit()])], ["village", T.f("Población: %s|Population: %s", [T.num(s._total_pop(r))])], ["crossed-swords", T.f("Fuerza militar: %d|Military strength: %d", [int(r.strength)])], ["throne-king", T.f("Vasallos: %d|Vassals: %d", [s.alive_realms().filter(func(o): return o.vassal_of == s.pr).size()])], ["shouting", T.f("Infamia: %d|Infamy: %d", [int(s.flags.get("infamy", 0.0))])]]: l.add_child(Ui.chip(x[0], x[1]))
	if DB.GOVS[r.gov].has("elect"): l.add_child(HSeparator.new()); l.add_child(Ui.chip("vote", T.f("Elecciones en el año %d · opciones %d %%|Election in year %d · chances %d%%", [r.next_vote, int(s.ev.election_odds() * 100)]), "", Ui.GOLD))
	if s.H().legacies.size():
		l.add_child(HSeparator.new()); l.add_child(Ui.head(T.s("Legados de la casa|House legacies"), 18))
		for x in s.H().legacies: l.add_child(Ui.chip(DB.LEGACIES[x].icon, T.s(DB.LEGACIES[x].n), T.s(DB.LEGACIES[x].d)))
	var rr := Ui.v(8); Ui.grow(rr); h.add_child(rr); rr.add_child(Ui.head(T.s("Forma de gobierno|Form of government"), 22)); rr.add_child(Ui.para(T.s("Solo quien gobierna sin urnas (jefes, reyes, emperadores, teócratas y dictadores) puede dar forma a la moneda, los uniformes y la bandera.|Only those who rule without ballots (chiefs, kings, emperors, theocrats and dictators) can shape the currency, uniforms and flag."), 17, Ui.DIM)); var g := Ui.grid(2, 10); rr.add_child(g)
	for k in DB.GOVS:
		if k == "nomad": continue
		var D: Dictionary = DB.GOVS[k]; var cur: bool = r.gov == k; var why := s.gov_block(k); var c := Ui.h(12); var cd := Ui.card(c, "Sel" if cur else "Card"); Ui.grow(cd); g.add_child(cd); c.add_child(Ui.ico(D.icon, 42, Ui.GOLD if cur else Color("d8cbb0"))); var v := Ui.v(2); Ui.grow(v); c.add_child(v); v.add_child(Ui.lab(T.s(D.n), 20, Ui.GOLD if cur else Ui.TEXT, "bold")); v.add_child(Ui.para((T.s("Poder absoluto|Absolute power") if D.abs else (T.s("Con elecciones|With elections") if D.has("elect") else T.s("Poder repartido|Shared power"))) + (" · " + DB.eff_text(D.eff) if D.eff.size() else ""), 16, Ui.DIM))
		if cur: v.add_child(Ui.lab(T.s("Gobierno actual|Current government"), 16, Ui.GOOD))
		else: var b := Ui.btn(T.f("Instaurar (%d de prestigio)|Establish (%d prestige)", [s.gov_cost()]), _setgov.bind(k), "", "", why); b.disabled = why != ""; v.add_child(b)
func _setgov(k: String) -> void:
	if G.sim.set_gov(k): Audio.play("fanfare"); fill()
func _laws() -> void:
	var s := G.sim; var r := s.R()
	for k in DB.LAWS:
		var L: Dictionary = DB.LAWS[k]; var c := Ui.v(8); body.add_child(Ui.card(c)); var h := Ui.h(10); c.add_child(h); h.add_child(Ui.ico(L.icon, 30, Ui.GOLD)); h.add_child(Ui.head(T.s(L.n), 21)); var o := Ui.h(10); c.add_child(o)
		for i in 3:
			var on: bool = int(r.laws.get(k, 0)) == i; var v := Ui.v(4); var cd := Ui.card(v, "Sel" if on else "Inset"); Ui.grow(cd); o.add_child(cd); v.add_child(Ui.lab(T.s(L.o[i][0]), 19, Ui.GOLD if on else Ui.TEXT, "bold")); v.add_child(Ui.para(T.s(L.o[i][1]), 17, Ui.DIM)); if L.o[i][2].size(): v.add_child(Ui.para(DB.eff_text(L.o[i][2]), 16, Ui.INFO))
			if not on: v.add_child(Ui.btn(T.s("Promulgar (10 de prestigio)|Enact (10 prestige)"), _law.bind(k, i)))
func _law(k: String, i: int) -> void:
	var e := G.sim.set_law(k, i)
	if e: Audio.play("no"); game._toast(e, "cancel", 0)
	else: Audio.play("stamp"); fill()
func _locked() -> bool:
	if G.sim.can_design(): return false
	var v := Ui.v(10); v.alignment = BoxContainer.ALIGNMENT_CENTER; Ui.fill(v); body.add_child(Ui.card(v)); var i := Ui.ico("padlock", 60, Ui.GOLD_D); i.size_flags_horizontal = Control.SIZE_SHRINK_CENTER; v.add_child(i); v.add_child(Ui.center(Ui.para(T.s("Con un gobierno elegido, estos símbolos pertenecen al pueblo. Solo un poder absoluto puede cambiarlos a su gusto.|Under an elected government these symbols belong to the people. Only absolute power can change them at will."), 21, Ui.DIM))); return true
func _coin() -> void:
	var s := G.sim; var r := s.R()
	if s.barter(): body.add_child(Ui.para(T.s("Tu gente todavía cambia pieles por grano. La primera moneda llegará con la Edad del Hierro.|Your people still trade hides for grain. The first coin will arrive with the Iron Age."), 21, Ui.DIM)); return
	if draft.is_empty(): draft = r.coin.duplicate()
	var h := Ui.h(30); body.add_child(h); var l := Ui.v(12); l.custom_minimum_size.x = 520; h.add_child(l); pv = CoinView.make(draft, Vector2(500, 420), s.ME()); l.add_child(Ui.card(pv, "Inset")); l.add_child(Ui.center(Ui.lab(T.s(draft.n), 24, Ui.GOLD, "title"))); var hv := Ui.v(9); Ui.grow(hv); h.add_child(hv)
	if not s.can_design(): h.remove_child(hv); hv.queue_free(); var keep := Ui.v(0); Ui.grow(keep); h.add_child(keep); var b0 := body; body = keep; _locked(); body = b0; return
	for x in [["n", "Nombre de la moneda|Currency name", 22], ["motto", "Lema|Motto", 26]]: hv.add_child(Ui.lab(T.s(x[1]), 18, Ui.DIM)); var e := LineEdit.new(); e.max_length = x[2]; e.text = T.s(draft[x[0]]); e.text_changed.connect(func(t): draft[x[0]] = t.replace("|", ""); pv.set_coin(draft)); hv.add_child(e)
	if draft.k == "coin":
		hv.add_child(Ui.lab(T.s("Metal|Metal"), 18, Ui.DIM)); var mh := Ui.h(6); hv.add_child(mh)
		for i in DB.METALS.size(): mh.add_child(Ui.btn(T.s(DB.METALS[i].n), _cset.bind("m", i), "", "Primary" if int(draft.m) == i else "Tab"))
		hv.add_child(Ui.lab(T.s("Forma|Shape"), 18, Ui.DIM)); var sh := Ui.h(6); hv.add_child(sh)
		for i in 4: sh.add_child(Ui.btn(T.s(["Redonda|Round","Octogonal|Octagonal","Cuadrada|Square","Con hueco|Holed"][i]), _cset.bind("shape", i), "", "Primary" if int(draft.shape) == i else "Tab"))
	else: hv.add_child(Ui.lab(T.s("Color|Colour"), 18, Ui.DIM)); hv.add_child(Ui.swatches(Heraldry.COLORS + ["4f7a5a"], draft.col, func(c): _cset("col", c)))
	hv.add_child(Ui.btn(T.s("Con el rostro del gobernante|With the ruler's face") if draft.portrait else T.s("Sin rostro|No face"), func(): _cset("portrait", not draft.portrait), "check-mark" if draft.portrait else "circle")); hv.add_child(Ui.lab(T.s("Emblema|Emblem"), 18, Ui.DIM)); var f := Ui.flow(4); hv.add_child(f)
	for e in Heraldry.EMBLEMS: f.add_child(Ui.ibtn(e if e else "cancel", _cset.bind("em", e), "", 40, "Primary" if draft.em == e else ""))
	hv.add_child(Ui.btn(T.s("Acuñar esta moneda|Mint this currency"), _mint, "stamper", "Primary"))
func _cset(k: String, v) -> void: draft[k] = v; fill()
func _mint() -> void:
	draft["custom"] = true
	if String(draft.n).strip_edges() == "": draft.n = DB.CURRENCY[G.sim.era].n
	G.sim.R().coin = draft.duplicate(); G.sim.add_log("coin", [draft.n], true, "two-coins"); Audio.play("coins"); Platform.unlock("MONEDA"); draft = {}; fill()
func _uni() -> void:
	var s := G.sim; var r := s.R()
	if draft.is_empty(): draft = r.uniform.duplicate()
	var h := Ui.h(30); body.add_child(h); v3 = View3D.new(Vector2(720, 560), 7.4, 1.0); h.add_child(Ui.card(v3, "Inset")); _troop(); var v := Ui.v(9); Ui.grow(v); h.add_child(v)
	if not s.can_design(): var b0 := body; body = v; _locked(); body = b0; return
	for x in [["coat", "Casaca|Coat"], ["trim", "Ribetes|Trim"], ["pants", "Pantalón|Trousers"], ["belt", "Correaje|Belt"]]: v.add_child(Ui.lab(T.s(x[1]), 18, Ui.DIM)); v.add_child(Ui.swatches(Heraldry.COLORS, draft[x[0]], func(c): draft[x[0]] = c; fill()))
	v.add_child(Ui.lab(T.s("Tocado|Headgear"), 18, Ui.DIM)); var hh := Ui.flow(6); v.add_child(hh); var hats: Array = Models.HATS
	for i in hats.size(): hh.add_child(Ui.btn(T.s(hats[i]), func(): draft.hat = i; fill(), "", "Primary" if int(draft.hat) == i else "Tab"))
	v.add_child(Ui.btn(T.s("Vestir así al ejército|Dress the army like this"), func(): r.uniform = draft.duplicate(); r.uniform["custom"] = true; s.add_log("uniform", [r.name], false, "shirt"); s.map_changed.emit(); Audio.play("good"); draft = {}; fill(), "shirt", "Primary"))
func _troop() -> void: var e := G.sim.era; var cp: Prov = G.sim.provs[G.sim.R().capital]; var c: String = cp._cul if cp else G.sim.H().cul; v3.put([[Models.soldier(e, draft, "inf", Folk.IDLE, c, .31), Vector3(-.75, 0, .35), 5.6], [Models.soldier(e, draft, "rng", Folk.IDLE, c, .72), Vector3(.15, 0, .75), 5.6], [Models.soldier(e, draft, "cav" if e > 1 else "inf", Folk.IDLE, c, .55), Vector3(.8, 0, -.5), 5.6 if e < 8 else 3.0], [Models.banner(G.sim.R().flag), Vector3(-.9, 0, -.8)]])
func _flag() -> void:
	var s := G.sim; var r := s.R()
	if not s.can_design() and _locked(): return
	if draft.is_empty(): draft = r.flag.duplicate()
	var h := Ui.h(10); body.add_child(h); h.add_child(Ui.lab(T.s("Nombre del país|Country name"), 20, Ui.DIM)); var e := LineEdit.new(); e.max_length = 22; e.text = T.s(r.name); e.custom_minimum_size.x = 360; h.add_child(e); h.add_child(Ui.btn(T.s("Cambiar nombre|Rename"), _rename.bind(e))); h.add_child(Ui.para(T.s("Este nombre seguirá en los mapas mientras tu casa lo sostenga, aunque nunca existiera en la historia real.|This name will stay on the maps while your house upholds it, even if it never existed in real history."), 17, Ui.DIM))
	var fe := FlagEditor.new(draft); fe.changed.connect(func(f): draft = f); body.add_child(fe)
	var b := Ui.btn(T.s("Alzar esta bandera|Raise this flag"), func(): r.flag = draft.duplicate(); s.H().flag = r.flag; r.color = Color(r.flag.a); s.add_log("flag", [], true, "flying-flag"); s.map_changed.emit(); Audio.play("fanfare"); game.refresh(), "flying-flag", "Primary"); body.add_child(b); body.move_child(b, 1)
func _rename(e: LineEdit) -> void:
	var n := e.text.replace("|", "").strip_edges()
	if n and n != T.s(G.sim.R().name): G.sim.rename_realm(n); Audio.play("stamp"); headbox.get_child(1).text = G.sim.R().title(); game.refresh()
