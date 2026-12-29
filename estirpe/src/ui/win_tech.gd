class_name WinTech
extends Box
## Arbol de saberes de la era, con sus requisitos.
var game: Game
class Lines extends Control:
	var l: Array = []
	func _draw() -> void:
		for x in l:
			var a: Control = x[0]; var b: Control = x[1]; var p := a.global_position - global_position + Vector2(a.size.x, a.size.y / 2) ; var q := b.global_position - global_position + Vector2(0, b.size.y / 2); p /= get_global_transform().get_scale(); q /= get_global_transform().get_scale()
			var c := Curve2D.new(); c.add_point(p, Vector2.ZERO, Vector2(50, 0)); c.add_point(q, Vector2(-50, 0)); draw_polyline(c.get_baked_points(), Ui.GOLD if x[2] else Color(Ui.GOLD_D, .7), 3.0 if x[2] else 2.0, true)
func _ready() -> void: setup(T.s("Saberes de la |Knowledge of the ") + T.s(DB.ERAS[G.sim.era].n), Vector2(1500, 880), "book-cover"); fill()
func fill() -> void:
	var s := G.sim; var r := s.R(); Ui.clear(body); var h := Ui.h(20); body.add_child(h); h.add_child(Ui.chip("scroll-unfurled", T.f("%s puntos de investigación (%s al año)|%s research points (%s per year)", [T.num(r.res.rp), T.signed(r.inc.get("rp", 0.0))]), "", Ui.GOLD, 28)); h.add_child(Ui.para(T.s("Ganas puntos con exploradores, cuevas pintadas, ruinas, escuelas y estudio. Cada saber encarece el siguiente.|You earn points with scouts, painted caves, ruins, schools and study. Each craft makes the next one dearer."), 17, Ui.DIM))
	var ts := DB.techs_of(s.era); var col := {}; var get_col := func(t: Array, f: Callable) -> int: return 0 if t[5] == "" or DB.tech(t[5])[1] != s.era else 1 + int(f.call(DB.tech(t[5]), f))
	var mx := 0
	for t in ts: col[t[0]] = get_col.call(t, get_col); mx = maxi(mx, col[t[0]])
	var area := Control.new(); var ln := Lines.new(); var cells := {}; var rows := {}; var W := 330.0; var HH := 152.0; var gx := (1430.0 - W) / maxi(1, mx) if mx else 0.0; gx = minf(gx, W + 90)
	area.add_child(ln); Ui.full(ln); ln.mouse_filter = Control.MOUSE_FILTER_IGNORE; var order := ts.duplicate(); order.sort_custom(func(a, b): return col[a[0]] < col[b[0]])
	var maxr := 0.0
	for t in order:
		var c: int = col[t[0]]; var y: float = rows.get(c, 0.0); if t[5] and cells.has(t[5]): y = maxf(y, cells[t[5]].position.y)
		var card := _card(t); card.position = Vector2(c * gx, y); card.size = Vector2(W, HH - 14); area.add_child(card); cells[t[0]] = card; rows[c] = y + HH; maxr = maxf(maxr, y + HH)
		if t[5] and cells.has(t[5]): ln.l.append([cells[t[5]], card, r.techs.has(t[5])])
	area.custom_minimum_size = Vector2(1430, maxr); body.add_child(area)
	if s.all_known():
		body.add_child(HSeparator.new()); body.add_child(Ui.head(T.s("Maestrías|Masteries"), 20)); body.add_child(Ui.para(T.s("Ya conoces todo lo que esta era puede enseñar. Lo que sigue es perfeccionarlo: cada nivel suma y cuesta más que el anterior.|You already know everything this era can teach. What follows is perfecting it: each level adds up and costs more than the last."), 18, Ui.DIM)); var mh := Ui.h(12); body.add_child(mh)
		for k in DB.MASTERY:
			var M: Dictionary = DB.MASTERY[k]; var c := Ui.panel("Card"); Ui.grow(c); mh.add_child(c); var cv := Ui.v(5); c.add_child(cv); var ch := Ui.h(8); cv.add_child(ch); ch.add_child(Ui.ico(M.icon, 34, Ui.GOLD)); ch.add_child(Ui.lab(T.s(M.n), 19, Ui.TEXT, "bold")); cv.add_child(Ui.lab(T.f("Nivel %d|Level %d", [s.mast(k)]), 17, Ui.GOLD)); cv.add_child(Ui.para(DB.eff_text(M.e), 16, Ui.INFO)); cv.add_child(Ui.spring())
			var b := Ui.btn(T.f("Perfeccionar · %s|Perfect · %s", [T.num(s.mast_cost(k))]), _mast.bind(k), "", "Primary"); b.disabled = r.res.rp < s.mast_cost(k); cv.add_child(b)
	if s.era == 1: return
	body.add_child(HSeparator.new()); body.add_child(Ui.head(T.s("Lo que tu gente ya sabe|What your people already know"), 18)); var f := Ui.flow(6); body.add_child(f)
	for t in DB.TECHS: if t[1] < s.era: var i := Ui.ico(t[3], 30, Color("bda878")); i.tooltip_text = T.s(t[2]); i.mouse_filter = Control.MOUSE_FILTER_STOP; f.add_child(i)
func _card(t: Array) -> Control:
	var s := G.sim; var have: bool = s.R().techs.has(t[0]); var why := s.can_research(t[0]); var p := Ui.panel("Sel" if have else "Card"); var v := Ui.v(4); p.add_child(v); var h := Ui.h(10); v.add_child(h); h.add_child(Ui.ico(t[3], 42, Ui.GOLD if have else Color("d8cbb0"))); var nv := Ui.v(0); Ui.grow(nv); h.add_child(nv); nv.add_child(Ui.lab(T.s(t[2]), 20, Ui.GOLD if have else Ui.TEXT, "bold")); nv.add_child(Ui.para(DB.eff_text(t[4]), 16, Ui.DIM))
	if have: v.add_child(Ui.chip("check-mark", T.f("Desde el año %d|Since year %d", [s.R().techs[t[0]]]), "", Ui.GOOD, 18))
	else: var b := Ui.btn(T.f("Investigar · %s|Research · %s", [T.num(s.tech_cost(t[0]))]), _do.bind(t[0]), "", "Primary" if why == "" else "", why); b.disabled = why != ""; v.add_child(b)
	return p
func _do(id: String) -> void:
	if G.sim.research(id): Audio.play("good"); Platform.check(G.sim); fill()
func _mast(k: String) -> void:
	if G.sim.study_mast(k): Audio.play("good"); fill()
