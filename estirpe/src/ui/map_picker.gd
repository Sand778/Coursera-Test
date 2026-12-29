class_name MapPicker
extends Control
## Mapamundi plano para elegir provincia.
signal picked(pid: int)
var pid := 1
var hov := 0
var tex: Texture2D = load("res://assets/map/albedo.jpg")
var bg: TextureRect
func _ready() -> void:
	custom_minimum_size = Vector2(700, 320); mouse_filter = Control.MOUSE_FILTER_STOP; mouse_default_cursor_shape = Control.CURSOR_CROSS; resized.connect(func(): var q := _rc(); bg.position = q.position; bg.size = q.size; queue_redraw())
	bg = TextureRect.new(); bg.texture = tex; bg.expand_mode = TextureRect.EXPAND_IGNORE_SIZE; bg.mouse_filter = Control.MOUSE_FILTER_IGNORE; bg.show_behind_parent = true; var m := ShaderMaterial.new(); m.shader = load("res://shaders/map2d.gdshader"); m.set_shader_parameter("prov", load("res://assets/map/provinces.png")); bg.material = m; add_child(bg)
func _rc() -> Rect2:
	var a := 4096.0 / 1856.0; var s := size; var w := minf(s.x, s.y * a); return Rect2((s - Vector2(w, w / a)) / 2, Vector2(w, w / a))
func _pv(m: Vector2) -> int:
	var r := _rc(); var q := (m - r.position) / r.size; return Main.me.map.prov_at(q.x * 4096, q.y * 1856)
func _draw() -> void:
	var r := _rc(); draw_rect(r, Ui.GOLD_D, false, 2)
	for k in [[hov, Color(1, 1, 1, .8)], [pid, Color("ffcf5a")]]:
		if k[0] == 0: continue
		var p: Dictionary = Sim.load_world().provinces[k[0] - 1]; var c := r.position + Vector2(p.x / 4096.0, p.y / 1856.0) * r.size; draw_circle(c, 9, Color(0, 0, 0, .5)); draw_circle(c, 7, k[1]); draw_arc(c, 13, 0, TAU, 24, k[1], 2.0, true)
		var t: String = p.es if T.lang == 0 else p.en; var f := Ui.bold_font(); var w := f.get_string_size(t, 0, -1, 20).x; var tp := c + Vector2(20 if c.x < size.x - w - 40 else -w - 20, 7); draw_string_outline(f, tp, t, 0, -1, 20, 6, Color(0, 0, 0, .85)); draw_string(f, tp, t, 0, -1, 20, k[1])
func _gui_input(e: InputEvent) -> void:
	if e is InputEventMouseMotion:
		var h := _pv(e.position)
		if h != hov: hov = h; queue_redraw()
	elif e is InputEventMouseButton and e.pressed and e.button_index == MOUSE_BUTTON_LEFT:
		var h := _pv(e.position)
		if h: pid = h; Audio.play("click"); picked.emit(h); queue_redraw()
