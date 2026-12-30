class_name WinBattle
extends Box
## Batalla por rondas con soldados 3D: carga, flanqueo o muro.
var game: Game
var bt: Dictionary
var vp: SubViewport
var txt: Label
var btns: HBoxContainer
var bars := {}
var field: Battlefield
var busy := false
func _init(b: Dictionary) -> void: bt = b
func _ready() -> void:
	esc = false; var s := G.sim; setup(T.s("Batalla de |Battle of ") + s.provs[bt.pid].name(), Vector2(1560, 930), "crossed-swords", false); headbox.get_child(headbox.get_child_count() - 1).queue_free(); Audio.music("battle")
	var a: Army = s.armies[bt.a]; var b: Army = s.armies[bt.b]; var hh := Ui.h(20); body.add_child(hh)
	for k in [["a", a], ["b", b]]:
		var ar: Army = k[1]; var r: Realm = s.realms[ar.realm]; var h := Ui.h(12); Ui.grow(h); var v := Ui.v(4); Ui.grow(v); var c: Person = s.people.get(ar.commander); var fv := FlagView.make(r.flag, Vector2(90, 60)); var nm := Ui.lab(r.title(), 21, Ui.TEXT, "bold"); var sub := Ui.lab("", 17, Ui.DIM); var mb := Ui.bar(ar.morale, 1, Ui.GOOD if k[0] == "a" else Ui.BAD, 12, T.s("Moral|Morale")); v.add_child(nm); v.add_child(sub); v.add_child(mb); bars[k[0]] = [sub, mb]
		var pt: Control = Portrait.of(s, c, Vector2(60, 75)) if c and c.alive() else Ui.ico("crested-helmet", 56, Ui.DIM); var o := [pt, fv, v]
		if k[0] == "b": o.reverse(); Ui.right(nm); Ui.right(sub); mb.fill_mode = ProgressBar.FILL_END_TO_BEGIN
		for x in o: h.add_child(x)
		hh.add_child(h)
	var vc := SubViewportContainer.new(); vc.stretch = true; Ui.fill(vc); vc.custom_minimum_size.y = 520; vp = SubViewport.new(); vp.own_world_3d = true; vc.add_child(vp); G.take_view(vp); tree_exiting.connect(G.drop_view); vc.gui_input.connect(func(ev): field.input(ev)); vc.tooltip_text = T.s("Arrastra para girar y usa la rueda para acercarte.|Drag to rotate, scroll to zoom."); body.add_child(vc); _scene(a, b)
	txt = Ui.center(Ui.para(T.s("Elige cómo empieza el combate.|Choose how the fight begins."), 21)); txt.custom_minimum_size.y = 34; body.add_child(txt); btns = Ui.h(14); btns.alignment = BoxContainer.ALIGNMENT_CENTER; body.add_child(btns); _upd(); _choices()
func _upd() -> void:
	var s := G.sim
	for k in ["a", "b"]:
		var ar: Army = s.armies.get(bt[k]); if ar == null: continue
		var l := []
		for u in ar.units: if ar.units[u] >= .5: l.append("%s %s" % [T.num(ar.units[u] * SimWar.REG_MEN[s.era]), T.s(DB.UNITS[u].n[s.era]).to_lower()])
		bars[k][0].text = ", ".join(l); create_tween().tween_property(bars[k][1], "value", bt["am" if k == "a" else "bm"], .5)
func _scene(a: Army, b: Army) -> void:
	var s := G.sim; var p := s.provs[bt.pid]; var sides := []
	for ar: Army in [a, b]: var r: Realm = s.realms[ar.realm]; sides.append({uniform=r.uniform if r.uniform.size() else Heraldry.default_uniform(r.flag), cul=s.provs[r.capital]._cul if r.capital else p._cul, flag=r.flag, units=ar.units, men=40 + ar.size() * 9.0})
	field = Battlefield.new(); vp.add_child(field); field.setup(s.era, p._ter, p._lat, bt.pid + s.year, sides)
func _choices() -> void:
	Ui.clear(btns)
	for k in SimWar.TACTICS: var t: Dictionary = SimWar.TACTICS[k]; var b := Ui.btn(T.s(t.n), _round.bind(k), t.icon, "Primary", T.s(t.d)); b.custom_minimum_size = Vector2(230, 56); btns.add_child(b)
	btns.add_child(Ui.btn(T.s("Resolver sin mí|Resolve without me"), _auto)); btns.add_child(Ui.btn(T.s("Retirada|Retreat"), func(): G.sim.war.retreat(bt); _end(), "", "Danger"))
	btns.add_child(Ui.para(T.s("La carga rompe el flanqueo, el flanqueo rodea el muro y el muro frena la carga.|The charge breaks the flank, the flank surrounds the wall and the wall stops the charge."), 16, Ui.DIM, 330))
func _round(k: String) -> void:
	if busy: return
	busy = true
	for c in btns.get_children(): if c is Button: c.disabled = true
	var s := G.sim; var tb := s.war._ai_tactic(); var e := s.war.round_(bt, k, tb); Audio.play("battle"); var TT := SimWar.TACTICS
	for sd in 2: field.order(sd, [k, tb][sd]); field.volley(sd)
	await get_tree().create_timer(.75).timeout; if not is_inside_tree(): return
	field.clash(true)
	for sd in 2: field.kill(sd, int(ceilf(field.alive(sd).size() * [e.la, e.lb][sd])))
	var win: String = ""
	if e.ka > 1.1: win = T.f("Tu maniobra (%s) desarma la suya (%s).|Your move (%s) undoes theirs (%s).", [T.s(TT[k].n).to_lower(), T.s(TT[tb].n).to_lower()])
	elif e.ka < .9: win = T.f("Su maniobra (%s) desarma la tuya (%s).|Their move (%s) undoes yours (%s).", [T.s(TT[tb].n).to_lower(), T.s(TT[k].n).to_lower()])
	else: win = T.f("Choque frontal: %s contra %s.|Head-on clash: %s against %s.", [T.s(TT[k].n).to_lower(), T.s(TT[tb].n).to_lower()])
	txt.text = win + " " + T.f("Bajas: %d %% tuyas, %d %% suyas.|Losses: %d%% yours, %d%% theirs.", [int(e.la * 100), int(e.lb * 100)]); txt.add_theme_color_override("font_color", Ui.GOOD if e.lb > e.la else Ui.BAD); _upd()
	await get_tree().create_timer(1.6).timeout; if not is_inside_tree(): return
	field.clash(false)
	if bt.over: _end(); return
	for sd in 2: field.order(sd, "back")
	await get_tree().create_timer(.9).timeout; if not is_inside_tree(): return
	busy = false; _choices()
func _auto() -> void:
	var w := G.sim.war
	while not bt.over: w.round_(bt, w._ai_tactic(), w._ai_tactic())
	_upd(); _end()
func _end() -> void:
	busy = true; Ui.clear(btns); var won: bool = bt.won == 1; var los := 1 if won else 0
	field.clash(false); field.order(los, "flee"); field.cheer = 1 - los
	G.sim.war.finish(bt); Audio.play("victory" if won else "defeat"); txt.text = T.s("¡Victoria! El campo es tuyo.|Victory! The field is yours.") if won else (T.s("Te retiras en orden.|You withdraw in good order.") if bt.get("fled", false) else T.s("Derrota. Los supervivientes se repliegan.|Defeat. The survivors fall back.")); txt.add_theme_font_size_override("font_size", 28); txt.add_theme_color_override("font_color", Ui.GOLD if won else Ui.BAD)
	btns.add_child(Ui.btn(T.s("Continuar|Continue"), func(): Audio.music("era%d" % G.sim.era); close(), "", "Primary"))
