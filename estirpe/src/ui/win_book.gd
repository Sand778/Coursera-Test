class_name WinBook
extends Box
## El libro de la estirpe: crece con cada capitulo. Doble pagina con pergamino.
var game: Game
var pages: Array = []      ## cada pagina: Array de piezas {k, ...}
var idx := 0
var marks := {}            ## capitulo -> pagina
var lp: Control
var rp: Control
var tabs: VBoxContainer
var book: Control
const PW := 640.0
const PH := 760.0
func _init() -> void: pass
func _ready() -> void:
	color = Color(0, 0, 0, .72); Ui.full(self); mouse_filter = Control.MOUSE_FILTER_STOP; _paginate(); book = Control.new(); book.set_anchors_preset(Control.PRESET_CENTER); add_child(book); var W := PW * 2 + 60; book.offset_left = -W / 2; book.offset_right = W / 2; book.offset_top = -PH / 2 - 10; book.offset_bottom = PH / 2 + 30; book.draw.connect(_draw_book); lp = Control.new(); lp.position = Vector2(46, 34); lp.size = Vector2(PW - 80, PH - 60); book.add_child(lp); rp = Control.new(); rp.position = Vector2(PW + 72, 34); rp.size = lp.size; book.add_child(rp)
	tabs = Ui.v(4); tabs.position = Vector2(W + 14, 30); book.add_child(tabs); var b1 := Ui.ibtn("cancel", close, T.s("Cerrar (Esc)|Close (Esc)"), 46); b1.position = Vector2(W + 14, -46); book.add_child(b1); var p := Ui.ibtn("previous-button", _turn.bind(-2), "", 54); p.position = Vector2(-74, PH / 2); book.add_child(p); var n := Ui.ibtn("next-button", _turn.bind(2), "", 54); n.position = Vector2(W + 14, PH / 2 + 140); book.add_child(n)
	idx = maxi(0, (pages.size() - 1) / 2 * 2); _show()
func _turn(d: int) -> void:
	var n := clampi(idx + d, 0, (pages.size() - 1) / 2 * 2)
	if n != idx: idx = n; Audio.play("page"); _show()
func _unhandled_key_input(e: InputEvent) -> void:
	if e.is_action_pressed("ui_left"): _turn(-2)
	elif e.is_action_pressed("ui_right"): _turn(2)
func _draw_book() -> void:
	var W := PW * 2 + 60; var H := PH + 24; var th := 6.0 + G.sim.chapters.size() * 2.4; var lf := float(idx) / maxf(1, pages.size())
	book.draw_rect(Rect2(-22 - th, -18, W + 44 + th * 2, H + 36), Color("3a2015")); book.draw_rect(Rect2(-22 - th, -18, W + 44 + th * 2, H + 36), Color("8d6b2f"), false, 3); book.draw_rect(Rect2(-14 - th, -10, W + 28 + th * 2, H + 20), Color("5e3a1e"), false, 2)
	for i in int(th): var f := i / th; var a := th * lf * f; var b := th * (1 - lf) * f; book.draw_line(Vector2(-a, 2), Vector2(-a, H - 2), Color("c9b48a").darkened(.12 if i % 2 else 0.0), 1.2); book.draw_line(Vector2(W + b, 2), Vector2(W + b, H - 2), Color("c9b48a").darkened(.12 if i % 2 else 0.0), 1.2)
	for sd in 2:
		var x0 := 0.0 if sd == 0 else W / 2; var pts := PackedVector2Array([Vector2(x0, 0), Vector2(x0 + W / 2, 0), Vector2(x0 + W / 2, H), Vector2(x0, H)]); var a := Color("ecdcb8"); var b := Color("c7ae80"); book.draw_polygon(pts, PackedColorArray([a, b, b, a] if sd == 0 else [b, a, a, b]))
	for i in 26: var k := 1.0 - i / 26.0; book.draw_line(Vector2(W / 2 - i, 0), Vector2(W / 2 - i, H), Color(.25, .14, .05, .30 * k * k), 1.0); book.draw_line(Vector2(W / 2 + i, 0), Vector2(W / 2 + i, H), Color(.25, .14, .05, .30 * k * k), 1.0)
	for sd in 2: var r := Rect2(22 + sd * W / 2, 18, W / 2 - 44, H - 36); book.draw_rect(r, Color("8d6b43", .55), false, 1.5); book.draw_rect(r.grow(-5), Color("8d6b43", .3), false, 1.0)
func _show() -> void:
	book.queue_redraw(); Ui.clear(tabs); var s := G.sim
	for c in marks: var on: bool = idx <= marks[c] and marks[c] <= idx + 1; tabs.add_child(Ui.btn(T.roman(c), func(): idx = marks[c] / 2 * 2; Audio.play("page"); _show(), "", "Primary" if on else "", T.s(DB.ERAS[mini(c, 10)].n)))
	for k in 2: _page([lp, rp][k], idx + k)
	lp.modulate.a = 0; rp.modulate.a = 0; var tw := create_tween().set_parallel(); tw.tween_property(lp, "modulate:a", 1.0, .22); tw.tween_property(rp, "modulate:a", 1.0, .3)
func _page(c: Control, i: int) -> void:
	Ui.clear(c)
	if i >= pages.size(): return
	var y := 0.0; var w := c.size.x; var s := G.sim
	for p in pages[i]:
		var n: Control
		match p.k:
			"t": n = Ui.center(Ui.lab(p.t, p.sz, Color(p.get("c", "3a2415")), p.get("f", "title")))
			"p": n = Ui.para(p.t, p.sz, Color(p.get("c", "3a2415")), w, p.get("f", "book"))
			"flag": n = FlagView.make(p.f, Vector2(p.h * 1.5, p.h)); n.position.x = (w - p.h * 1.5) / 2
			"coin": n = CoinView.make(p.c, Vector2(p.h * (2.2 if p.c.k == "note" else 1.0), p.h)); n.position.x = (w - n.custom_minimum_size.x) / 2
			"ico": n = Ui.ico(p.i, p.h, Color("7a4a22")); n.position.x = (w - p.h) / 2
			"face": n = Portrait.make(p.d, Vector2(p.h * .8, p.h)); n.position.x = (w - p.h * .8) / 2
			"line": n = ColorRect.new(); n.color = Color("8d6b43", .5); n.position.x = w * .25
			"gap": y += p.h; continue
		c.add_child(n); n.position.y = y; n.size = Vector2(w if p.k in ["t","p"] else (w * .5 if p.k == "line" else n.custom_minimum_size.x), p.h); y += p.h
	var num := Ui.center(Ui.lab(str(i + 1), 16, Color("7a5a35"), "book")); num.position = Vector2(0, c.size.y - 18); num.size = Vector2(w, 20); c.add_child(num)
func _mh(t: String, sz: int, f := "book") -> float: return Ui.font(f).get_multiline_string_size(t, HORIZONTAL_ALIGNMENT_LEFT, PW - 82, sz).y + 6
func _paginate() -> void:
	var s := G.sim; var cur := []; var left := PH - 90; var H := PH - 90
	pages = []; marks = {}
	pages.append([{k="gap", h=110}, {k="t", t=T.s("El libro de la casa|The book of House"), sz=26, h=40, f="book_italic"}, {k="t", t=s.H().name.to_upper(), sz=54, h=80}, {k="gap", h=18}, {k="flag", f=s.H().flag, h=170}, {k="gap", h=36}, {k="line", h=2}, {k="gap", h=20}, {k="t", t=T.f("%d gobernantes · %d capítulos cerrados|%d rulers · %d chapters closed", [s.great.size() + 1, s.chapters.size()]), sz=20, h=30, f="book"}, {k="t", t=T.f("Escrito hasta el año %d|Written up to the year %d", [s.year]), sz=20, h=30, f="book_italic"}])
	var last := mini(int((s.year - 2) / 1000) + 1, 9999)
	for ch in range(1, last + 1):
		if pages.size() % 2 == 1: pages.append([])
		marks[ch] = pages.size(); var c: Dictionary = {}
		for x in s.chapters: if x.n == ch: c = x
		var pg := [{k="gap", h=26}, {k="t", t=T.s("Capítulo |Chapter ") + T.roman(ch), sz=24, h=36, f="book"}, {k="t", t=T.s(DB.ERAS[mini(ch, 10)].n), sz=38, h=58}, {k="t", t=(T.f("Años %d a %d|Years %d to %d", [(ch - 1) * 1000 + 1, ch * 1000])), sz=19, h=30, f="book_italic"}]
		if c.size():
			pg.append_array([{k="t", t="«%s»" % T.s(c.ep), sz=23, h=38, f="book_italic", c="7a2f1c"}, {k="gap", h=6}, {k="flag", f=c.flag, h=112}, {k="t", t=T.s(c.realm), sz=22, h=34}]); if c.coin.k != "barter": pg.append({k="coin", c=c.coin, h=86.0})
			pg.append({k="gap", h=10}); var st := Chron.summary(s, c); pg.append({k="p", t=st, sz=19, h=_mh(st, 19)})
			if c.get("legacy", ""): pg.append({k="gap", h=8}); pg.append({k="t", t=T.s("Legado: |Legacy: ") + T.s(DB.LEGACIES[c.legacy].n), sz=19, h=28, f="book_italic", c="7a2f1c"})
		else: var it := T.s(DB.ERAS[mini(ch, 10)].intro); pg.append_array([{k="gap", h=30}, {k="ico", i=DB.ERAS[mini(ch, 10)].icon, h=120}, {k="gap", h=30}, {k="p", t=it, sz=20, h=_mh(it, 20), f="book_italic"}, {k="gap", h=14}, {k="t", t=T.s("Este capítulo aún se está escribiendo.|This chapter is still being written."), sz=18, h=30, f="book_italic", c="7a5a35"}])
		pages.append(pg)
		# cronica en prosa, con los retratos de los grandes gobernantes
		var es := s.chron.filter(func(e): return e.y > (ch - 1) * 1000 and e.y <= ch * 1000); cur = []; left = H; var faces := s.great.filter(func(g): return g.to > (ch - 1) * 1000 and g.to <= ch * 1000 and (g.nick != "" or g.to - g.from >= 30)); var fi := 0
		for e in es:
			var t := Chron.prose(e); var h := _mh(t, 18) + 5
			if h > left: pages.append(cur); cur = []; left = H
			if cur.is_empty() and fi < faces.size() and faces[fi].to <= e.y + 160 and pages.size() % 2 == 0: var g: Dictionary = faces[fi]; cur.append({k="face", d=Portrait.params(g.dna, g.female, minf(g.age, 62), g.era, s.H().flag.a, s.H().flag.b), h=170.0}); cur.append({k="t", t=(g.name + " " + T.s(g.nick)).strip_edges() + ", %d–%d" % [g.from, g.to], sz=18, h=30, f="book_italic"}); left -= 200; fi += 1
			cur.append({k="p", t=t, sz=18, h=h, c="3a2415" if e.m else "4a3724"}); left -= h
		if cur.size(): pages.append(cur)
