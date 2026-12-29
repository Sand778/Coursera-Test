class_name WinCave
extends Box
## Descifrar pinturas: repetir a la luz de la antorcha el orden en que se cuentan los dibujos.
var game: Game
var id := 0
const GL := ["deer","bison","mammoth","horse-head","hand","sun","moon","fish-corpse","bow-arrow","campfire","person","trail","wolf-howl","raven","water-drop","pine-tree"]
var wall: ColorRect
var seq: Array = []
var btn_: Array = []
var pos := 0
var good := 0
var err := 0
var msg: Label
var play_ := false
var lvl := 5
func _init(p: int) -> void: id = p
func _ready() -> void:
	var s := G.sim; esc = false; setup(T.s("La cueva de |The cave of ") + s.provs[id].name(), Vector2(1280, 860), "cave-entrance", false); wall = ColorRect.new(); Ui.fill(wall); var m := ShaderMaterial.new(); m.shader = load("res://shaders/cave.gdshader"); wall.material = m; body.add_child(wall); msg = Ui.center(Ui.para(T.s("Quien pintó esto contaba una historia. Mira en qué orden se iluminan los dibujos y repítelo.|Whoever painted this was telling a story. Watch the order in which the drawings light up and repeat it."), 21, Ui.TEXT, 0, "book")); body.add_child(msg)
	lvl = clampi(4 + s.era / 3 + s.difficulty, 4, 8); await get_tree().process_frame; await get_tree().process_frame; _paint(); foot.alignment = BoxContainer.ALIGNMENT_CENTER; foot.add_child(Ui.btn(T.s("Mirar las pinturas|Watch the paintings"), _show, "", "Primary")); foot.add_child(Ui.btn(T.s("Dejarlo a los sabios|Leave it to the wise"), _end.bind(.35), "", "", T.s("Sin jugar: obtienes parte del saber.|Without playing: you gain part of the knowledge.")))
func _paint() -> void:
	var r := RandomNumberGenerator.new(); r.seed = id * 77 + 5; var g := GL.duplicate()
	for i in range(g.size() - 1, 0, -1): var j := r.randi() % (i + 1); var t = g[i]; g[i] = g[j]; g[j] = t
	var sz := wall.size; wall.material.set_shader_parameter("px", sz)
	for i in 10:
		var c := Vector2((i % 5 + .5) / 5.0 * (sz.x - 120) + 60, (.29 if i < 5 else .71) * sz.y) + Vector2(r.randf_range(-34, 34), r.randf_range(-26, 26)); var b := Button.new(); b.flat = true
		for k in ["normal","hover","pressed","disabled","focus"]: b.add_theme_stylebox_override(k, StyleBoxEmpty.new() if k != "focus" else Ui.box(Color.TRANSPARENT, Color(Ui.GOLD, .5), 2, 40))
		b.icon = Ico.tex(g[i]); b.expand_icon = true; b.add_theme_constant_override("icon_max_width", 0); b.icon_alignment = HORIZONTAL_ALIGNMENT_CENTER
		for k in ["icon_normal_color","icon_hover_color","icon_pressed_color","icon_disabled_color","icon_focus_color"]: b.add_theme_color_override(k, Color.WHITE)
		b.size = Vector2.ONE * 142; b.position = c - b.size / 2; b.pivot_offset = b.size / 2; b.rotation = r.randf_range(-.16, .16); b.self_modulate = _base(i); b.disabled = true; b.mouse_default_cursor_shape = Control.CURSOR_POINTING_HAND; b.pressed.connect(_hit.bind(i)); wall.add_child(b); btn_.append(b)
	for i in lvl:
		var k := r.randi() % 10
		while i and k == seq[-1]: k = r.randi() % 10
		seq.append(k)
func _base(i: int) -> Color: return Color(["6e1d0c","1d100a","8a3a14"][i % 3], .92)
func _glow(i: int, c: Color, t := .55) -> void: var b: Button = btn_[i]; b.self_modulate = c; var tw := create_tween(); tw.tween_property(b, "self_modulate", _base(i), t)
func _process(_d: float) -> void:
	if wall and not play_: wall.material.set_shader_parameter("torch", wall.get_local_mouse_position() / maxf(1, wall.size.x) * Vector2(1, wall.size.x / maxf(1, wall.size.y)) if wall.get_global_rect().has_point(get_global_mouse_position()) else Vector2(.5, .5))
func _show() -> void:
	Ui.clear(foot); play_ = true; msg.text = T.s("Observa...|Watch..."); await get_tree().create_timer(.5).timeout
	for k in seq:
		if not is_inside_tree(): return
		var b: Button = btn_[k]; create_tween().tween_method(func(v): wall.material.set_shader_parameter("torch", v), wall.material.get_shader_parameter("torch"), (b.position + b.size / 2) / wall.size, .25); _glow(k, Color("ffd27a"), .7); Audio.play("glyph%d" % (k % 5)); await get_tree().create_timer(.82).timeout
	play_ = false; if not is_inside_tree(): return
	msg.text = T.s("Ahora tú: toca los dibujos en el mismo orden.|Your turn: touch the drawings in the same order.")
	for b in btn_: b.disabled = false
	btn_[0].grab_focus()
func _hit(i: int) -> void:
	if pos >= seq.size(): return
	if seq[pos] == i: good += 1; _glow(i, Color("ffe2a0")); Audio.play("glyph%d" % (i % 5))
	else: err += 1; _glow(i, Color("ff6040")); _glow(seq[pos], Color("ffd27a"), 1.0); Audio.play("no")
	pos += 1; msg.text = T.f("%d de %d|%d of %d", [pos, seq.size()])
	if pos >= seq.size(): for b in btn_: b.disabled = true
	if pos >= seq.size(): await get_tree().create_timer(.8).timeout; if is_inside_tree(): _end(float(good) / seq.size())
func _end(q: float) -> void:
	var r := G.sim.explore_cave(id, q); Audio.play("good"); Ui.clear(foot); msg.text = (T.s("La historia se entiende entera: una caza, un fuego y un nombre. |The story is fully understood: a hunt, a fire and a name. ") if q > .95 else (T.s("Entendéis lo esencial. |You grasp the essentials. ") if q > .5 else T.s("Apenas unas sombras, pero algo se aprende. |Barely shadows, but something is learned. "))) + T.f("Ganas %s puntos de investigación.|You gain %s research points.", [T.num(r.rp)]); msg.add_theme_color_override("font_color", Ui.GOLD); if q > .95: Platform.unlock("GLIFOS")
	foot.add_child(Ui.btn(T.s("Salir de la cueva|Leave the cave"), close, "", "Primary"))
