class_name WinStock
extends Box
## Bolsa de valores: cotizaciones, grafica y cartera.
var game: Game
var sel := 0
class Chart extends Control:
	var h: Array = []
	var small := false
	func _draw() -> void:
		if h.size() < 2: return
		var mn: float = h.min(); var mx: float = h.max(); if mx - mn < .001: mx = mn + 1.0
		var pad := 2.0 if small else 34.0; var w := size.x - (4.0 if small else 90.0); var hh := size.y - pad * 2; var pts := PackedVector2Array(); var up: bool = h[-1] >= h[0]; var col := Ui.GOOD if up else Ui.BAD
		if not small:
			for i in 5: var y := pad + hh * i / 4.0; draw_line(Vector2(0, y), Vector2(w, y), Color(1, 1, 1, .08), 1); draw_string(Ui.body_font(), Vector2(w + 10, y + 6), T.num(mx - (mx - mn) * i / 4.0), 0, -1, 16, Ui.DIM)
		for i in h.size(): pts.append(Vector2(w * i / (h.size() - 1.0), pad + hh * (1.0 - (h[i] - mn) / (mx - mn))))
		if not small:
			var pg := pts.duplicate(); pg.append(Vector2(w, pad + hh)); pg.append(Vector2(0, pad + hh)); var cs := PackedColorArray()
			for i in pg.size(): cs.append(Color(col, .22 if i < pts.size() else 0.0))
			if Geometry2D.triangulate_polygon(pg).size(): draw_polygon(pg, cs)
			draw_circle(pts[-1], 5, col)
		draw_polyline(pts, col, 1.6 if small else 2.6, true)
func _ready() -> void: setup(T.s("Bolsa de valores|Stock exchange"), Vector2(1480, 880), "chart", false); fill()
func fill() -> void:
	var s := G.sim; var st := s.stock; Ui.clear(body); if st.cos.is_empty(): st.open()
	sel = clampi(sel, 0, st.cos.size() - 1); var th := Ui.h(20); body.add_child(th); th.add_child(Ui.chip("cash", T.f("Tesoro: %s|Treasury: %s", [T.num(s.R().res.money)]), "", Ui.GOLD, 26)); th.add_child(Ui.chip("chart", T.f("Cartera: %s|Portfolio: %s", [T.num(st.value())]), "", Ui.TEXT, 26)); th.add_child(Ui.chip("receive-money", T.f("Dividendos al año: %s|Yearly dividends: %s", [T.signed(st.dividends())]), "", Ui.GOOD, 26)); th.add_child(Ui.para(T.s(st.news), 18, Ui.DIM, 0, "book_italic")); var h := Ui.h(20); Ui.fill(h); body.add_child(h); var l := Ui.v(4); var sc := Ui.scroll(l); sc.custom_minimum_size.x = 600; sc.size_flags_horizontal = Control.SIZE_FILL; h.add_child(sc)
	for i in st.cos.size():
		var c: Dictionary = st.cos[i]; var on := i == sel; var b := Ui.btn("", func(): sel = i; fill(), "", "Primary" if on else ""); b.custom_minimum_size.y = 52; var bh := Ui.h(10); Ui.full(bh); bh.offset_left = 10; bh.offset_right = -10; b.add_child(bh); bh.add_child(Ui.ico(DB.GOODS[c.good].icon, 26, Ui.INK if on else Color("d8cbb0"))); bh.add_child(Ui.grow(Ui.lab(T.s(c.n), 18, Ui.INK if on else Ui.TEXT))); if c.own: bh.add_child(Ui.lab("×%d" % c.own, 17, Ui.INK if on else Ui.GOLD))
		var ch := Chart.new(); ch.small = true; ch.h = c.h.slice(-24); ch.custom_minimum_size = Vector2(96, 30); ch.size_flags_vertical = Control.SIZE_SHRINK_CENTER; bh.add_child(ch); var d: float = (c.p / c.h[-2] - 1.0) * 100 if c.h.size() > 1 else 0.0; var pl := Ui.right(Ui.lab(T.num(c.p), 18, Ui.INK if on else Ui.TEXT, "bold")); pl.custom_minimum_size.x = 70; bh.add_child(pl); var dl := Ui.right(Ui.lab("%+.1f %%" % d, 16, Ui.INK if on else (Ui.GOOD if d >= 0 else Ui.BAD))); dl.custom_minimum_size.x = 74; bh.add_child(dl); bh.mouse_filter = Control.MOUSE_FILTER_IGNORE
		for z in bh.find_children("*", "Control", true, false): z.mouse_filter = Control.MOUSE_FILTER_IGNORE
		l.add_child(b)
	var c: Dictionary = st.cos[sel]; var r := Ui.v(10); Ui.fill(r); h.add_child(r); r.add_child(Ui.title(T.s(c.n), 26)); var ch := Chart.new(); ch.h = c.h; Ui.fill(ch); r.add_child(Ui.fill(Ui.card(ch, "Inset"))); r.add_child(Ui.para(T.s("Las guerras, los pánicos y la fiebre especulativa mueven los precios. El dividendo se cobra cada año.|Wars, panics and speculative fever move prices. The dividend is paid every year."), 17, Ui.DIM)); r.add_child(Ui.lab(T.f("Tienes %d de 1000 acciones · dividendo %.1f %%|You own %d of 1000 shares · dividend %.1f%%", [c.own, c.div * 50.0]), 20)); var bh := Ui.h(8); r.add_child(bh)
	for n in [1, 10, 100]: var b := Ui.btn(T.f("Comprar %d · %s|Buy %d · %s", [n, T.num(c.p * n)]), func(): Audio.play("coins" if st.buy(sel, n) else "no"); Platform.check(s); fill(), "", "Primary"); b.disabled = s.R().res.money < c.p * n or c.own + n > 1000; bh.add_child(b)
	var b2 := Ui.h(8); r.add_child(b2)
	for n in [1, 10, 100]: var b := Ui.btn(T.f("Vender %d|Sell %d", [n]), func(): Audio.play("coins" if st.sell(sel, n) else "no"); fill()); b.disabled = c.own < n; b2.add_child(b)
	if c.own: b2.add_child(Ui.btn(T.s("Vender todo|Sell all"), func(): st.sell(sel, c.own); Audio.play("coins"); fill()))
