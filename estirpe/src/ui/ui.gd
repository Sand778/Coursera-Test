class_name Ui
## Tema visual y piezas comunes de interfaz.
const BG := Color("14100d"); const PANEL := Color("1b1511"); const CARD := Color("261d16"); const INSET := Color("110d0a")
const GOLD := Color("d9b25f"); const GOLD_D := Color("7d6237"); const TEXT := Color("ece2cf"); const DIM := Color("a99a82"); const GOOD := Color("8fce7a"); const BAD := Color("f08a72"); const INFO := Color("8fc7ff"); const PAPER := Color("eadcbd"); const INK := Color("3a2718")
static var _f := {}
static var _theme: Theme
static func font(n: String) -> Font:
	if not _f.has(n): _f[n] = load("res://assets/fonts/%s.woff2" % n)
	return _f[n]
static func title_font() -> Font: return font("title")
static func body_font() -> Font: return font("body")
static func bold_font() -> Font: return font("bold")
static func book_font() -> Font: return font("book")
static func italic_font() -> Font: return font("book_italic")

static func box(bg: Color, border := Color.TRANSPARENT, bw := 0, rad := 4, pad := 10, pv := -1) -> StyleBoxFlat:
	var s := StyleBoxFlat.new(); s.bg_color = bg; s.border_color = border; s.set_border_width_all(bw); s.set_corner_radius_all(rad)
	s.content_margin_left = pad; s.content_margin_right = pad; s.content_margin_top = pad if pv < 0 else pv; s.content_margin_bottom = pad if pv < 0 else pv
	return s

static func theme() -> Theme:
	if _theme: return _theme
	var t := Theme.new(); _theme = t; t.default_font = body_font(); t.default_font_size = 20
	t.set_color("font_color", "Label", TEXT)
	for k in [["Button", CARD, GOLD_D, TEXT], ["Primary", Color("b9893a"), Color("f0d28a"), Color("1c130a")], ["Ghost", Color(1, 1, 1, 0), Color(1, 1, 1, 0), TEXT], ["Danger", Color("5a2119"), Color("b5513c"), Color("ffe3da")], ["Tab", Color(0, 0, 0, .25), Color(1, 1, 1, 0), DIM], ["Paper", Color(.24, .15, .08, .12), Color("8d6b43"), INK]]:
		var n: String = k[0]
		if n != "Button": t.set_type_variation(n, "Button")
		var c: Color = k[1]; var b: Color = k[2]
		t.set_stylebox("normal", n, box(c, b, 1, 3, 14, 7)); t.set_stylebox("hover", n, box(c.lightened(.10) if c.a > .5 else Color(GOLD, .16), b.lightened(.25) if b.a > 0 else Color(GOLD, .4), 1, 3, 14, 7))
		t.set_stylebox("pressed", n, box(c.darkened(.18) if c.a > .5 else Color(GOLD, .28), GOLD, 1, 3, 14, 7)); t.set_stylebox("hover_pressed", n, t.get_stylebox("pressed", n))
		t.set_stylebox("disabled", n, box(Color(c, c.a * .35), Color(b, b.a * .35), 1, 3, 14, 7)); t.set_stylebox("focus", n, box(Color.TRANSPARENT, Color(GOLD, .9), 2, 3, 14, 7))
		for q in ["font_color","font_focus_color"]: t.set_color(q, n, k[3])
		t.set_color("font_hover_color", n, Color("fff3d6") if n not in ["Primary","Paper"] else k[3]); t.set_color("font_pressed_color", n, GOLD if n not in ["Primary","Paper"] else k[3]); t.set_color("font_hover_pressed_color", n, GOLD if n not in ["Primary","Paper"] else k[3]); t.set_color("font_disabled_color", n, Color(DIM, .5))
		t.set_color("icon_disabled_color", n, Color(1, 1, 1, .3)); t.set_constant("h_separation", n, 9); t.set_constant("icon_max_width", n, 26)
		if n == "Primary": t.set_font("font", n, bold_font()); for q in ["icon_normal_color","icon_hover_color","icon_pressed_color","icon_focus_color"]: t.set_color(q, n, k[3])
	for k in [["PanelContainer", box(Color(PANEL, .965), GOLD_D, 1, 4, 16)], ["Card", box(Color(CARD, .92), Color(GOLD_D, .45), 1, 4, 12)], ["Inset", box(Color(INSET, .75), Color(0, 0, 0, .5), 1, 3, 10)], ["Bare", StyleBoxEmpty.new()], ["PaperPanel", box(PAPER, Color("b79a6a"), 2, 3, 28)], ["Sel", box(Color("3b2d1c"), GOLD, 1, 4, 12)]]:
		if k[0] != "PanelContainer": t.set_type_variation(k[0], "PanelContainer")
		if k[1] is StyleBoxFlat and k[0] == "PanelContainer": k[1].shadow_color = Color(0, 0, 0, .45); k[1].shadow_size = 12
		t.set_stylebox("panel", k[0], k[1])
	t.set_stylebox("panel", "TooltipPanel", box(Color("100c09", .97), GOLD_D, 1, 3, 12, 8)); t.set_color("font_color", "TooltipLabel", TEXT); t.set_font_size("font_size", "TooltipLabel", 18)
	t.set_stylebox("normal", "LineEdit", box(INSET, GOLD_D, 1, 3, 12, 8)); t.set_stylebox("focus", "LineEdit", box(Color.TRANSPARENT, GOLD, 2, 3, 12, 8)); t.set_color("font_color", "LineEdit", TEXT); t.set_color("caret_color", "LineEdit", GOLD); t.set_color("font_placeholder_color", "LineEdit", Color(DIM, .6))
	t.set_stylebox("background", "ProgressBar", box(INSET, Color(0, 0, 0, .5), 1, 3, 0)); t.set_stylebox("fill", "ProgressBar", box(GOLD, Color.TRANSPARENT, 0, 2, 0))
	for d in ["VScrollBar","HScrollBar"]:
		var tr := box(Color(0, 0, 0, .25), Color.TRANSPARENT, 0, 4, 5); t.set_stylebox("scroll", d, tr)
		t.set_stylebox("grabber", d, box(GOLD_D, Color.TRANSPARENT, 0, 4, 5)); t.set_stylebox("grabber_highlight", d, box(GOLD, Color.TRANSPARENT, 0, 4, 5)); t.set_stylebox("grabber_pressed", d, box(GOLD, Color.TRANSPARENT, 0, 4, 5))
	t.set_stylebox("slider", "HSlider", box(INSET, Color(GOLD_D, .6), 1, 4, 0, 4)); t.set_stylebox("grabber_area", "HSlider", box(Color(GOLD, .55), Color.TRANSPARENT, 0, 4, 0, 4)); t.set_stylebox("grabber_area_highlight", "HSlider", box(Color(GOLD, .75), Color.TRANSPARENT, 0, 4, 0, 4))
	var dot := _dot(20, GOLD); var dot2 := _dot(22, Color("ffe2a0"))
	t.set_icon("grabber", "HSlider", dot); t.set_icon("grabber_highlight", "HSlider", dot2); t.set_icon("grabber_disabled", "HSlider", dot)
	t.set_stylebox("separator", "HSeparator", _line()); t.set_constant("separation", "HSeparator", 10)
	return t
static func _line() -> StyleBoxLine:
	var l := StyleBoxLine.new(); l.color = Color(GOLD_D, .5); l.thickness = 1; return l
static func _dot(n: int, c: Color) -> ImageTexture:
	var im := Image.create_empty(n, n, false, Image.FORMAT_RGBA8); var r := n / 2.0
	for y in n: for x in n:
		var d := Vector2(x + .5 - r, y + .5 - r).length(); im.set_pixel(x, y, Color(c.darkened(.25 if d > r - 3 else 0.0), clampf(r - d, 0, 1)))
	return ImageTexture.create_from_image(im)

# ---------------------------------------------------------------- piezas
static func lab(txt: String, sz := 20, col := TEXT, f := "") -> Label:
	var l := Label.new(); l.text = txt; l.add_theme_font_size_override("font_size", sz); l.add_theme_color_override("font_color", col)
	if f: l.add_theme_font_override("font", font(f))
	l.vertical_alignment = VERTICAL_ALIGNMENT_CENTER; return l
static func title(txt: String, sz := 28, col := GOLD) -> Label: return lab(txt, sz, col, "title")
static func head(txt: String, sz := 19) -> Label: return lab(txt, sz, GOLD, "bold")
static func para(txt: String, sz := 19, col := TEXT, w := 0.0, f := "") -> Label:
	var l := lab(txt, sz, col, f); l.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART; l.size_flags_horizontal = Control.SIZE_EXPAND_FILL; l.custom_minimum_size.x = w; return l
static func center(l: Label) -> Label: l.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER; return l
static func right(l: Label) -> Label: l.horizontal_alignment = HORIZONTAL_ALIGNMENT_RIGHT; return l
static func ico(n: String, px := 26, col := Color.WHITE) -> TextureRect:
	var t := TextureRect.new(); t.texture = Ico.tex(n); t.custom_minimum_size = Vector2(px, px); t.expand_mode = TextureRect.EXPAND_IGNORE_SIZE; t.stretch_mode = TextureRect.STRETCH_KEEP_ASPECT_CENTERED; t.modulate = col; t.size_flags_vertical = Control.SIZE_SHRINK_CENTER; t.mouse_filter = Control.MOUSE_FILTER_PASS; return t
static func btn(txt: String, cb: Callable, icon := "", kind := "", tip := "", snd := "click") -> Button:
	var b := Button.new(); b.text = txt; b.theme_type_variation = kind; b.tooltip_text = tip; b.mouse_default_cursor_shape = Control.CURSOR_POINTING_HAND
	if icon: b.icon = Ico.tex(icon); b.expand_icon = txt == ""
	if cb.is_valid(): b.pressed.connect(func(): Audio.play(snd); cb.call())
	return b
static func ibtn(icon: String, cb: Callable, tip := "", px := 44, kind := "") -> Button:
	var b := btn("", cb, icon, kind, tip); b.custom_minimum_size = Vector2(px, px); b.icon_alignment = HORIZONTAL_ALIGNMENT_CENTER; b.add_theme_constant_override("icon_max_width", int(px * .62))
	for s in ["normal","hover","pressed","disabled","hover_pressed","focus"]:
		var x: StyleBoxFlat = theme().get_stylebox(s, kind if kind else "Button").duplicate(); x.set_content_margin_all(px * .17); b.add_theme_stylebox_override(s, x)
	return b
static func v(sep := 8) -> VBoxContainer: var c := VBoxContainer.new(); c.add_theme_constant_override("separation", sep); return c
static func h(sep := 8) -> HBoxContainer: var c := HBoxContainer.new(); c.add_theme_constant_override("separation", sep); return c
static func flow(sep := 8) -> HFlowContainer: var c := HFlowContainer.new(); c.add_theme_constant_override("h_separation", sep); c.add_theme_constant_override("v_separation", sep); return c
static func grid(n: int, sep := 8) -> GridContainer: var c := GridContainer.new(); c.columns = n; c.add_theme_constant_override("h_separation", sep); c.add_theme_constant_override("v_separation", sep); return c
static func panel(kind := "") -> PanelContainer: var p := PanelContainer.new(); p.theme_type_variation = kind; return p
static func card(child: Control, kind := "Card") -> PanelContainer: var p := panel(kind); p.add_child(child); return p
static func grow(c: Control, k := 1.0) -> Control: c.size_flags_horizontal = Control.SIZE_EXPAND_FILL; c.size_flags_stretch_ratio = k; return c
static func fill(c: Control) -> Control: c.size_flags_horizontal = Control.SIZE_EXPAND_FILL; c.size_flags_vertical = Control.SIZE_EXPAND_FILL; return c
static func full(c: Control) -> Control: c.set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT); return c
static func gap(px := 8) -> Control: var c := Control.new(); c.custom_minimum_size = Vector2(px, px); c.mouse_filter = Control.MOUSE_FILTER_IGNORE; return c
static func spring() -> Control: var c := Control.new(); c.size_flags_horizontal = Control.SIZE_EXPAND_FILL; c.size_flags_vertical = Control.SIZE_EXPAND_FILL; c.mouse_filter = Control.MOUSE_FILTER_IGNORE; return c
static func scroll(child: Control) -> ScrollContainer:
	var s := ScrollContainer.new(); s.horizontal_scroll_mode = ScrollContainer.SCROLL_MODE_DISABLED; s.size_flags_horizontal = Control.SIZE_EXPAND_FILL; s.size_flags_vertical = Control.SIZE_EXPAND_FILL
	var m := MarginContainer.new(); m.add_theme_constant_override("margin_right", 14); m.size_flags_horizontal = Control.SIZE_EXPAND_FILL; m.size_flags_vertical = Control.SIZE_EXPAND_FILL; m.add_child(child); child.size_flags_horizontal = Control.SIZE_EXPAND_FILL; s.add_child(m); return s
static func margin(child: Control, l := 0, t := 0, r := 0, b := 0) -> MarginContainer:
	var m := MarginContainer.new()
	for k in [["margin_left", l], ["margin_top", t], ["margin_right", r], ["margin_bottom", b]]: m.add_theme_constant_override(k[0], k[1])
	m.add_child(child); return m
static func clear(n: Node) -> void: for c in n.get_children(): n.remove_child(c); c.queue_free()
static func add(p: Node, l: Array) -> Node:
	for c in l: if c: p.add_child(c)
	return p
static func bar(v_: float, mx: float, col := GOLD, ht := 10, tip := "") -> ProgressBar:
	var b := ProgressBar.new(); b.max_value = maxf(mx, .001); b.step = 0.0; b.value = v_; b.show_percentage = false; b.custom_minimum_size.y = ht; b.size_flags_vertical = Control.SIZE_SHRINK_CENTER; b.size_flags_horizontal = Control.SIZE_EXPAND_FILL; b.tooltip_text = tip
	b.add_theme_stylebox_override("fill", box(col, Color.TRANSPARENT, 0, 2, 0)); return b
static func chip(icon: String, txt: String, tip := "", col := TEXT, px := 22) -> HBoxContainer:
	var c := h(5); c.tooltip_text = tip; c.mouse_filter = Control.MOUSE_FILTER_STOP; c.add_child(ico(icon, px, col.lerp(Color.WHITE, .3))); c.add_child(lab(txt, 18, col)); return c
static func cost(d: Dictionary, s: Sim = null) -> HBoxContainer:
	var c := h(12)
	for k in d:
		if d[k] <= 0: continue
		var ok: bool = s == null or s.R().res.get(k, 0.0) >= d[k]
		c.add_child(chip(DB.RES[k].icon, T.num(d[k]), T.s(DB.RES[k].n) + ("" if s == null else ": %s / %s" % [T.num(s.R().res.get(k, 0.0)), T.num(d[k])]), TEXT if ok else BAD, 20))
	return c
static func cost_tip(d: Dictionary) -> String:
	var l := []
	for k in d: if d[k] > 0: l.append("%s %s" % [T.num(d[k]), T.s(DB.RES[k].n).to_lower()])
	return ", ".join(l)
static func slider(v_: float, cb: Callable, mn := 0.0, mx := 1.0, st := .01) -> HSlider:
	var s := HSlider.new(); s.min_value = mn; s.max_value = mx; s.step = st; s.value = v_; s.size_flags_horizontal = Control.SIZE_EXPAND_FILL; s.size_flags_vertical = Control.SIZE_SHRINK_CENTER; s.custom_minimum_size = Vector2(120, 26); s.scrollable = false
	s.value_changed.connect(func(x): cb.call(x)); return s
static func tint_op(v_: float) -> Color: return GOOD if v_ > 5 else (BAD if v_ < -5 else TEXT)
static func parts_tip(l: Array) -> String:
	var o := []
	for x in l: if absf(x[1]) >= .5: o.append("%s %s" % [("%+d" % int(roundf(x[1]))), T.s(x[0])])
	return "\n".join(o)
static func swatches(cols: Array, cur: String, cb: Callable, px := 32) -> HFlowContainer:
	var f := flow(5)
	for c in cols:
		var b := Button.new(); b.custom_minimum_size = Vector2(px, px); b.focus_mode = Control.FOCUS_NONE; b.mouse_default_cursor_shape = Control.CURSOR_POINTING_HAND; var on: bool = c == cur
		for s in ["normal","hover","pressed","focus"]: b.add_theme_stylebox_override(s, box(Color(c), Color("fff0c8") if on else (GOLD if s == "hover" else Color(0, 0, 0, .6)), 3 if on else 1, 3, 0))
		b.pressed.connect(func(): Audio.play("tick"); cb.call(c)); f.add_child(b)
	return f
