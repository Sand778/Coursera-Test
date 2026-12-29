class_name FlagEditor
extends HBoxContainer
## Editor de bandera: trama, tres colores, emblema, tamano y posicion.
signal changed(flag: Dictionary)
var flag: Dictionary
var view: FlagView
var side: VBoxContainer
var pats: GridContainer
var ems: HFlowContainer
func _init(f: Dictionary) -> void: flag = f.duplicate()
func _ready() -> void:
	add_theme_constant_override("separation", 26)
	var l := Ui.v(12); add_child(l); view = FlagView.make(flag, Vector2(420, 280)); l.add_child(Ui.card(view, "Inset"))
	l.add_child(Ui.btn(T.s("Al azar|Random"), func(): var r := RandomNumberGenerator.new(); r.randomize(); flag = Heraldry.random_flag(r); _upd(true), "rolling-dices"))
	side = Ui.v(8); l.add_child(side)
	var r := Ui.v(8); Ui.fill(r); add_child(r)
	r.add_child(Ui.head(T.s("Trama|Pattern"))); pats = Ui.grid(9, 6); r.add_child(pats)
	r.add_child(Ui.head(T.s("Emblema|Emblem"))); ems = Ui.flow(5); r.add_child(ems); _upd(true)
func _upd(rebuild := false) -> void:
	view.set_flag(flag); changed.emit(flag.duplicate())
	if not rebuild: return
	Ui.clear(side)
	for k in [["a", "Fondo|Field"], ["b", "Segundo color|Second colour"], ["c", "Tercer color|Third colour"], ["ec", "Color del emblema|Emblem colour"]]:
		side.add_child(Ui.lab(T.s(k[1]), 17, Ui.DIM)); side.add_child(Ui.swatches(Heraldry.COLORS, flag[k[0]], func(c): flag[k[0]] = c; _upd(true), 26))
	for k in [["es", "Tamaño|Size", .2, .95], ["ex", "Horizontal|Horizontal", .15, .85], ["ey", "Vertical|Vertical", .2, .8]]:
		var h := Ui.h(10); var t := Ui.lab(T.s(k[1]), 17, Ui.DIM); t.custom_minimum_size.x = 96; h.add_child(t); h.add_child(Ui.slider(flag[k[0]], func(x): flag[k[0]] = x; _upd(), k[2], k[3])); side.add_child(h)
	Ui.clear(pats); Ui.clear(ems)
	for i in Heraldry.PATTERNS.size():
		var g := flag.duplicate(); g.pat = i; g.em = ""; var b := Button.new(); b.custom_minimum_size = Vector2(76, 54); b.tooltip_text = T.s(Heraldry.PATTERNS[i]); b.theme_type_variation = "Primary" if i == int(flag.pat) else ""
		var v := FlagView.make(g, Vector2(60, 40)); v.mouse_filter = Control.MOUSE_FILTER_IGNORE; b.add_child(v); v.position = Vector2(8, 7); v.size = Vector2(60, 40)
		b.pressed.connect(func(): Audio.play("tick"); flag.pat = i; _upd(true)); pats.add_child(b)
	for e in Heraldry.EMBLEMS: ems.add_child(Ui.ibtn(e if e else "cancel", func(): flag.em = e; _upd(true), "" if e else T.s("Sin emblema|No emblem"), 46, "Primary" if flag.em == e else ""))
