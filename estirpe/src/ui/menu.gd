class_name Menu
extends Control
func _ready() -> void:
	mouse_filter = Control.MOUSE_FILTER_IGNORE
	var gr := TextureRect.new(); var g := GradientTexture2D.new(); var gg := Gradient.new(); gg.colors = PackedColorArray([Color(.03, .022, .016, .97), Color(.03, .022, .016, .72), Color(.03, .022, .016, 0)]); gg.offsets = PackedFloat32Array([0, .34, .72]); g.gradient = gg; gr.texture = g; Ui.full(gr); gr.mouse_filter = Control.MOUSE_FILTER_IGNORE; add_child(gr)
	var v := Ui.v(10); v.position = Vector2(130, 150); v.custom_minimum_size.x = 440; add_child(v)
	v.add_child(Ui.title("ESTIRPE", 104)); v.add_child(Ui.lab(T.s("Diez milenios de una sola familia|Ten millennia of a single family"), 28, Ui.TEXT, "book_italic")); v.add_child(Ui.gap(34))
	var sv := G.saves(); var b: Button
	if sv.size():
		var m: Dictionary = sv[0]; b = _b(T.s("Continuar|Continue"), func(): _load(m.slot), "Primary"); v.add_child(b); v.add_child(Ui.lab(T.f("Casa %s · año %d · %s|House %s · year %d · %s", [m.house, m.year, T.s(DB.ERAS[m.era].n)]), 17, Ui.DIM)); v.add_child(Ui.gap(4))
	v.add_child(_b(T.s("Nueva estirpe|New lineage"), func(): Main.me.go("new"), "Primary" if sv.is_empty() else ""))
	if sv.size(): v.add_child(_b(T.s("Cargar partida|Load game"), func(): add_child(SaveBox.new())))
	v.add_child(_b(T.s("Ajustes|Settings"), func(): add_child(SettingsBox.new()))); v.add_child(_b(T.s("Créditos|Credits"), _credits)); v.add_child(_b(T.s("Salir|Quit"), func(): Main.me.quit()))
	var f := Ui.h(10); f.set_anchors_and_offsets_preset(Control.PRESET_BOTTOM_RIGHT); f.grow_horizontal = Control.GROW_DIRECTION_BEGIN; f.grow_vertical = Control.GROW_DIRECTION_BEGIN; f.offset_right = -30; f.offset_bottom = -22; add_child(f)
	f.add_child(Ui.btn("Español", func(): G.set_lang(0), "", "" if T.lang else "Primary")); f.add_child(Ui.btn("English", func(): G.set_lang(1), "", "Primary" if T.lang else "")); f.add_child(Ui.lab("v" + G.VERSION + ("  ·  " + Platform.label() if Platform.label() else ""), 17, Ui.TEXT))
	v.modulate.a = 0; create_tween().tween_property(v, "modulate:a", 1.0, .8)
	for c in v.get_children(): if c is Button: c.grab_focus(); break
func _b(t: String, cb: Callable, kind := "") -> Button:
	var b := Ui.btn(t, cb, "", kind); b.custom_minimum_size = Vector2(380, 54); b.alignment = HORIZONTAL_ALIGNMENT_LEFT; b.add_theme_font_size_override("font_size", 24); return b
func _load(slot: String) -> void:
	if G.load_game(slot): Main.me.go("game")
	else: Main.me.dialog(T.s("No se pudo cargar|Could not load"), T.s("El archivo está dañado o es de otra versión.|The file is damaged or from another version."), [[T.s("Aceptar|OK"), Callable()]])
func _credits() -> void:
	var b := Box.new(); b.setup(T.s("Créditos|Credits"), Vector2(820, 720)); add_child(b)
	for x in [["Estirpe: Diez Milenios", T.s("Diseño y dirección: titular del proyecto. Código, modelos, música y textos creados con ayuda de Claude Code (Anthropic).|Design and direction: project owner. Code, models, music and texts created with the help of Claude Code (Anthropic).")],
		["Godot Engine", "© 2014-presente Godot Engine contributors · © 2007-2014 Juan Linietsky, Ariel Manzur · MIT"], [T.s("Iconos|Icons"), "Icons made by Delapouite, Lorc, Skoll, Sbed, Lucas, Caro Asercion, DarkZaitzev, HeavenlyDog, Faithtoken, Guard13007, Zeromancer, Lord Berandas, John Colburn, John Redman, Pierre Leducq, Carl Olsen, Cathelineau · game-icons.net · CC BY 3.0 · https://creativecommons.org/licenses/by/3.0/ · " + T.s("recoloreados y redimensionados|recoloured and resized")],
		[T.s("Mapa|Map"), "Natural Earth (" + T.s("dominio público|public domain") + ") · SRTM/ETOPO (NASA, NOAA) · NASA Blue Marble"], [T.s("Tipografías|Typefaces"), "Cinzel, Alegreya, Alegreya Sans · SIL Open Font License 1.1"]]:
		b.body.add_child(Ui.head(x[0], 21)); b.body.add_child(Ui.para(x[1], 18)); b.body.add_child(Ui.gap(8))
	b.body.add_child(Ui.btn(T.s("Licencias completas de Godot|Full Godot licences"), func(): var l := Ui.para(Engine.get_license_text(), 15, Ui.DIM); b.body.add_child(l)))
