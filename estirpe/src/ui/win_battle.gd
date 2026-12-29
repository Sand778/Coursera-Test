class_name WinBattle
extends Box
## Batalla por rondas con soldados 3D: carga, flanqueo o muro.
var game: Game
var bt: Dictionary
var vp: SubViewport
var men := [[], []]        ## [[nodo, base], ...] por bando
var fl := [[], []]
var txt: Label
var btns: HBoxContainer
var bars := {}
var cam: Camera3D
var root: Node3D
var busy := false
var shake := 0.0
var time_ := 0.0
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
	var vc := SubViewportContainer.new(); vc.stretch = true; Ui.fill(vc); vc.custom_minimum_size.y = 520; vp = SubViewport.new(); vp.own_world_3d = true; vp.msaa_3d = Viewport.MSAA_4X; vc.add_child(vp); body.add_child(vc); _scene(a, b)
	txt = Ui.center(Ui.para(T.s("Elige cómo empieza el combate.|Choose how the fight begins."), 21)); txt.custom_minimum_size.y = 34; body.add_child(txt); btns = Ui.h(14); btns.alignment = BoxContainer.ALIGNMENT_CENTER; body.add_child(btns); _upd(); _choices()
func _upd() -> void:
	var s := G.sim
	for k in ["a", "b"]:
		var ar: Army = s.armies.get(bt[k]); if ar == null: continue
		var l := []
		for u in ar.units: if ar.units[u] >= .5: l.append("%s %s" % [T.num(ar.units[u] * SimWar.REG_MEN[s.era]), T.s(DB.UNITS[u].n[s.era]).to_lower()])
		bars[k][0].text = ", ".join(l); create_tween().tween_property(bars[k][1], "value", bt["am" if k == "a" else "bm"], .5)
func _scene(a: Army, b: Army) -> void:
	var s := G.sim; root = Node3D.new(); vp.add_child(root); cam = Camera3D.new(); cam.fov = 34; vp.add_child(cam); cam.look_at_from_position(Vector3(0, 7.5, 15), Vector3(0, .2, 0)); var l := DirectionalLight3D.new(); l.rotation_degrees = Vector3(-38, -42, 0); l.light_energy = 1.5; l.light_color = Color("ffe2b8"); l.shadow_enabled = true; l.directional_shadow_max_distance = 45; vp.add_child(l)
	var e := WorldEnvironment.new(); var n := Environment.new(); n.background_mode = Environment.BG_COLOR; n.background_color = Color("c9c3b0"); n.ambient_light_source = Environment.AMBIENT_SOURCE_COLOR; n.ambient_light_color = Color("a4b4cc"); n.ambient_light_energy = .42; n.tonemap_mode = Environment.TONE_MAPPER_ACES; n.fog_enabled = true; n.fog_light_color = Color("c9c3b0"); n.fog_density = .006; e.environment = n; vp.add_child(e)
	var t: String = s.provs[bt.pid]._ter; var g := MeshInstance3D.new(); var pm := PlaneMesh.new(); pm.size = Vector2(90, 70); g.mesh = pm; var gm := ShaderMaterial.new(); gm.shader = load("res://shaders/ground.gdshader"); var gc := Color(DB.TERRAIN[t].col).darkened(.12).srgb_to_linear(); gm.set_shader_parameter("tint", Vector3(gc.r, gc.g, gc.b)); gm.set_shader_parameter("bare", 0.0 if t in ["desert","tundra"] else .7); g.material_override = gm; root.add_child(g); var rn := RandomNumberGenerator.new(); rn.seed = bt.pid + s.year; var kinds: Array = {forest=["forest","pine"], jungle=["jungle","palm"], desert=["rock","palm"], tundra=["pine","rock"], mountain=["rock","pine"], hills=["bush","forest"], plains=["bush","forest"], steppe=["bush","rock"]}[t]
	var tf := []; var dry: bool = t in ["desert", "steppe"]
	for i in 260 if t in ["desert", "tundra"] else 900: tf.append(Transform3D(Basis().rotated(Vector3.UP, rn.randf() * TAU).scaled(Vector3.ONE * rn.randf_range(.8, 1.7)), Vector3(rn.randf_range(-24, 24), 0, rn.randf_range(-26, 11))))
	var tm := MultiMesh.new(); tm.transform_format = MultiMesh.TRANSFORM_3D; tm.mesh = Models.tree("dry" if dry else "tuft"); tm.instance_count = tf.size()
	for i in tf.size(): tm.set_instance_transform(i, tf[i])
	var tn := MultiMeshInstance3D.new(); tn.multimesh = tm; tn.cast_shadow = GeometryInstance3D.SHADOW_CASTING_SETTING_OFF; root.add_child(tn)
	for i in 90:
		var x := rn.randf_range(-26, 26); var z := rn.randf_range(-20, 6); if absf(x) < 11 and z > -6.5: continue
		var mi := MeshInstance3D.new(); mi.mesh = Models.tree(kinds[i % 2]); mi.position = Vector3(x, 0, z); mi.scale = Vector3.ONE * rn.randf_range(.9, 2.0); mi.rotation.y = rn.randf() * TAU; root.add_child(mi)
	for sd in 2:
		var ar: Army = [a, b][sd]; var r: Realm = s.realms[ar.realm]; var dir := 1.0 if sd == 0 else -1.0; var sz := ar.size(); var tot := clampi(int(12 + sz * 2.0), 14, 54); var cavn := int(tot * ar.units.get("cav", 0.0) / maxf(.1, sz)); var fm := Models.soldier(s.era, r.uniform if r.uniform.size() else Heraldry.default_uniform(r.flag)); var cm := Models.soldier(s.era, r.uniform if r.uniform.size() else Heraldry.default_uniform(r.flag), true)
		for i in tot:
			var row := i / 9; var mi := MeshInstance3D.new(); mi.mesh = cm if i >= tot - cavn else fm; var bp := Vector3(-dir * (3.6 + row * .95 + rn.randf_range(-.12, .12)), 0, (i % 9 - 4) * .92 + rn.randf_range(-.14, .14)); mi.position = bp; mi.rotation.y = PI / 2 * dir; mi.scale = Vector3.ONE * 1.15; root.add_child(mi); men[sd].append([mi, bp, rn.randf() * 6.0])
		var fb := MeshInstance3D.new(); fb.mesh = Models.banner(r.flag); fb.position = Vector3(-dir * 5.4, 0, -4.9); fb.scale = Vector3.ONE * 1.5; root.add_child(fb)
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
	for sd in 2:
		var tac: String = [k, tb][sd]; var dir := 1.0 if sd == 0 else -1.0; var live: Array = men[sd].filter(func(m): return is_instance_valid(m[0]) and not m[0].has_meta("d"))
		for i in live.size():
			var m: Array = live[i]; var to: Vector3 = m[1]
			match tac:
				"charge": to.x += dir * (3.1 - (i % 9) * .02)
				"flank": to.x += dir * 3.6; to.z += (3.6 if to.z > 0 else -3.6) * .55
				"hold": to.x += dir * 1.3; to.z *= .8
			var tw := create_tween(); tw.tween_property(m[0], "position", to, .55 + randf() * .2).set_trans(Tween.TRANS_QUAD).set_ease(Tween.EASE_IN)
	await get_tree().create_timer(.7).timeout; if not is_inside_tree(): return
	shake = .35
	for sd in 2:
		var live: Array = men[sd].filter(func(m): return is_instance_valid(m[0]) and not m[0].has_meta("d")); var dn := int(ceilf(live.size() * [e.la, e.lb][sd])); live.shuffle()
		for i in mini(dn, live.size()): var n: Node3D = live[i][0]; n.set_meta("d", true); var tw := create_tween(); tw.tween_interval(randf() * .35); tw.tween_property(n, "rotation:x", -PI / 2 * (1 if randf() < .5 else -1), .32); tw.parallel().tween_property(n, "position:y", .08, .32); tw.tween_interval(1.6); tw.tween_property(n, "position:y", -.7, .8)
	var win: String = ""
	if e.ka > 1.1: win = T.f("Tu maniobra (%s) desarma la suya (%s).|Your move (%s) undoes theirs (%s).", [T.s(TT[k].n).to_lower(), T.s(TT[tb].n).to_lower()])
	elif e.ka < .9: win = T.f("Su maniobra (%s) desarma la tuya (%s).|Their move (%s) undoes yours (%s).", [T.s(TT[tb].n).to_lower(), T.s(TT[k].n).to_lower()])
	else: win = T.f("Choque frontal: %s contra %s.|Head-on clash: %s against %s.", [T.s(TT[k].n).to_lower(), T.s(TT[tb].n).to_lower()])
	txt.text = win + " " + T.f("Bajas: %d %% tuyas, %d %% suyas.|Losses: %d%% yours, %d%% theirs.", [int(e.la * 100), int(e.lb * 100)]); txt.add_theme_color_override("font_color", Ui.GOOD if e.lb > e.la else Ui.BAD); _upd()
	await get_tree().create_timer(1.0).timeout; if not is_inside_tree(): return
	if bt.over: _end(); return
	for sd in 2: for m in men[sd]: if is_instance_valid(m[0]) and not m[0].has_meta("d"): create_tween().tween_property(m[0], "position", m[1], .7)
	await get_tree().create_timer(.75).timeout; if not is_inside_tree(): return
	busy = false; _choices()
func _auto() -> void:
	var w := G.sim.war
	while not bt.over: w.round_(bt, w._ai_tactic(), w._ai_tactic())
	_upd(); _end()
func _end() -> void:
	busy = true; Ui.clear(btns); var won: bool = bt.won == 1; var los := 1 if won else 0
	for m in men[los]: if is_instance_valid(m[0]) and not m[0].has_meta("d"): create_tween().tween_property(m[0], "position:x", m[1].x + (14.0 if los == 1 else -14.0), 2.4); m[0].rotation.y += PI
	G.sim.war.finish(bt); Audio.play("victory" if won else "defeat"); txt.text = T.s("¡Victoria! El campo es tuyo.|Victory! The field is yours.") if won else (T.s("Te retiras en orden.|You withdraw in good order.") if bt.get("fled", false) else T.s("Derrota. Los supervivientes se repliegan.|Defeat. The survivors fall back.")); txt.add_theme_font_size_override("font_size", 28); txt.add_theme_color_override("font_color", Ui.GOLD if won else Ui.BAD)
	btns.add_child(Ui.btn(T.s("Continuar|Continue"), func(): Audio.music("era%d" % G.sim.era); close(), "", "Primary"))
func _process(d: float) -> void:
	time_ += d; shake = maxf(0, shake - d); if cam: cam.position = Vector3(sin(time_ * .12) * 1.4, 7.5, 15) + Vector3(randf() - .5, randf() - .5, 0) * shake * .5; cam.look_at(Vector3(0, .2, 0))
	for sd in 2: for m in men[sd]: if is_instance_valid(m[0]) and not m[0].has_meta("d"): m[0].position.y = absf(sin(time_ * 5.0 + m[2])) * .05
