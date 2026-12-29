extends Node
## Mono de pruebas: juega con la interfaz al azar (botones, provincias, ciudad, teclas) con el tiempo corriendo.
## args: partida semilla segundos [ventana...]   Cualquier error de script aparece en la salida.
var rn := RandomNumberGenerator.new()
var m: Main
var hist: Array[String] = []
var n := {clicks=0, wins={}, screens=0, reload=0}
var slot := ""
var slow := {}
var fr := 0
var lt := 0
func _process(_d: float) -> void:
	## fotogramas lentos: que accion los provoco y cuanto duraron (ms)
	var t := Time.get_ticks_msec(); var d := t - lt; lt = t; fr += 1
	if d > 60 and hist.size(): var k := hist[-1].left(34); var q: Array = slow.get(k, [0, 0]); slow[k] = [q[0] + 1, maxi(q[1], d)]
func _ready() -> void:
	var a := OS.get_cmdline_user_args(); slot = a[0]; rn.seed = int(a[1]); seed(int(a[1])); var secs := float(a[2]); G.settings.hints = false; G.settings.battles = true
	RenderingServer.render_loop_enabled = false   # nada se captura: sin dibujar cubre mucho mas (requiere --fixed-fps 60)
	get_viewport().disable_3d = true; Portrait.fake = true; HumanView.still = true; m = Main.new(); add_child(m)
	while m.screen == null: await get_tree().process_frame
	await _load(); var y0 := G.sim.year; var t0 := Time.get_ticks_msec(); var stuck := 0
	for w in ["family","realm","court","faith","deeds","tech","teams","army","houses","market","stock","book","space","store","menu","intro","victory"]:
		_g().open(w); await _f(3); note("abre " + w); await _press(4)
		if is_instance_valid(_g()) and _g().win: _g().win.close()
		await _f(2)
	while Time.get_ticks_msec() - t0 < secs * 1000:
		if not (m.screen is Game) or G.sim == null or G.sim.over: n.reload += 1; await _load(); continue
		var g := _g(); await _f(1 + rn.randi() % 3)
		if not is_instance_valid(g) or m.screen != g: continue
		if g.win:
			n.wins[g.win.get_script().get_global_name()] = n.wins.get(g.win.get_script().get_global_name(), 0) + 1; stuck += 1
			if stuck > 25 and g.win.esc: g.win.close(); stuck = 0; note("cierra")
			elif stuck > 60: print("ATASCO en ", g.win.get_script().get_global_name(), " ", hist.slice(-12)); break
			else: await _press(1)
			continue
		stuck = 0; var r := rn.randf()
		if r < .30: await _press(1)
		elif r < .55: g._on_prov(rn.randi() % 251, rn.randf() < .25); note("prov")
		elif r < .62 and G.sim.R().provs.size(): g.enter_city(_mine()); note("ciudad"); await _f(3); await _city()
		elif r < .66: g._drop_city(); note("mapa")
		elif r < .72 and G.sim.armies.size(): g._on_army(G.sim.armies.keys()[rn.randi() % G.sim.armies.size()]); note("ejercito")
		elif r < .80: var e := InputEventKey.new(); e.keycode = [KEY_F,KEY_R,KEY_T,KEY_G,KEY_E,KEY_C,KEY_M,KEY_B,KEY_L,KEY_X,KEY_K,KEY_J,KEY_H,KEY_SPACE,KEY_ESCAPE][rn.randi() % 15]; e.physical_keycode = e.keycode; e.pressed = true; Input.parse_input_event(e); note("tecla " + OS.get_keycode_string(e.keycode))
		else: g.set_speed(5); note("tiempo"); await _f(20)
	var sk := slow.keys(); sk.sort_custom(func(x, y): return slow[x][1] > slow[y][1]); print("  LENTO ", fr, " fotogramas; ", sk.slice(0, 14).map(func(k): return "%s x%d %dms" % [k, slow[k][0], slow[k][1]])); print("  ultimas: ", hist.slice(-9)); print("MONO %s semilla %s: anios %d-%d, %s" % [slot, a[1], y0, G.sim.year if G.sim else -1, n]); get_tree().quit()
func _g() -> Game: return m.screen as Game
func _mine() -> int: var p: Array = G.sim.R().provs; return p[rn.randi() % p.size()] if p.size() else G.sim.R().capital
func note(t: String) -> void: hist.append(t); if hist.size() > 60: hist = hist.slice(-40)
func _f(k: int) -> void: for i in k: await get_tree().process_frame
func _load() -> void:
	while m.fade.modulate.a > .01: await get_tree().process_frame
	if not G.load_game(slot): print("NO CARGA ", slot); get_tree().quit(1); return
	await m.go("game"); await _f(4); n.screens += 1
func _press(k: int) -> void:
	for i in k:
		var top: Node = m.root; var bs := top.find_children("*", "BaseButton", true, false).filter(func(b): return b.is_visible_in_tree() and not b.disabled and not _bad(b) and _reach(b))
		if bs.is_empty(): await _f(1); return
		var b: BaseButton = bs[rn.randi() % bs.size()]; note("boton " + (b.text if b is Button and b.text else b.tooltip_text).left(50) + (" [%s cola %d de %d; %s]" % [_g().win.ev.id, G.sim.queue.size(), bs.size(), _chain(b)] if _g() and _g().win is WinEvent else ("" if b.text else " <%s>" % _chain(b)))); n.clicks += 1
		if b is OptionButton:
			if b.item_count: b.select(rn.randi() % b.item_count); b.item_selected.emit(b.selected)
		elif b.toggle_mode: b.button_pressed = not b.button_pressed; b.pressed.emit()
		else: b.pressed.emit()
		await _f(1)
		for e in m.root.find_children("*", "LineEdit", true, false):
			if e.is_visible_in_tree() and rn.randf() < .3: e.text = ["Prueba", "", "Ñandú 'x' %s", "Reino de Baviera con un nombre muy largo"][rn.randi() % 4]; e.text_changed.emit(e.text)
		for e in m.root.find_children("*", "Range", true, false):
			if e.is_visible_in_tree() and not e is ScrollBar and not e is ProgressBar and rn.randf() < .2: e.value = rn.randf_range(e.min_value, e.max_value)
## solo cuenta como pulsable lo que no esta tapado por una ventana posterior
func _reach(b: Control) -> bool:
	var g := _g()
	if g == null or not is_instance_valid(g) or g.win == null: return true
	return g.win.is_ancestor_of(b) or not g.is_ancestor_of(b)
func _chain(b: Node) -> String:
	var l := []; var x: Node = b.get_parent()
	while x and x != m.root:
		if x.get_script(): l.append(String(x.get_script().get_global_name()))
		x = x.get_parent()
	return "<".join(l)
func _bad(b: BaseButton) -> bool:
	var t: String = b.text if b is Button else ""
	for x in ["Salir", "Quit", "Menú principal", "Main menu", "Menú", "xit", "desktop", "escritorio", "pantalla completa", "Fullscreen"]: if x.to_lower() in t.to_lower(): return true
	return false
func _city() -> void:
	var g := _g(); if g == null or g.city == null: return
	await _press(1 + rn.randi() % 2); var c := g.city
	if not is_instance_valid(c) or g.city != c or g.win: return
	for i in 1 + rn.randi() % 5:
		var q := Vector2(rn.randf_range(480, 1500), rn.randf_range(200, 850)); var mv := InputEventMouseMotion.new(); mv.position = q; c._press = q; c._unhandled_input(mv)
		for down in [true, false]: var k := InputEventMouseButton.new(); k.button_index = MOUSE_BUTTON_LEFT if rn.randf() < .9 else MOUSE_BUTTON_RIGHT; k.position = q; k.pressed = down; if is_instance_valid(c): c._unhandled_input(k)
		note("obra"); await _f(1)
		if not is_instance_valid(c): return
