class_name FamTree
extends Control
## Arbol cercano de una persona: abuelos, padres, hermanos, parejas, hijos y nietos, unidos por lineas de parentesco.
const GAP := 34.0
const LINE := Color(.80, .62, .30, .55)
const MAIN := Color(.98, .80, .42, .95)
var s: Sim; var p: Person; var go: Callable
var segs := []        ## [puntos, color]
var me_box := Rect2()
var w_done := 0.0
static func make(sim: Sim, who: Person, cb: Callable) -> FamTree: var t := FamTree.new(); t.s = sim; t.p = who; t.go = cb; return t
func _ready() -> void: resized.connect(_layout); _layout()

func _known(l: Array) -> Array:
	var o := []
	for x in l: if s.people.has(x) and not o.has(x): o.append(x)
	return o
func _cell(id: int, cx: float, top: float, w: float) -> Rect2:
	var c := PCell.make(s, s.people[id], go.bind(id), w); c.position = Vector2(cx - w / 2, top); c.size = c.custom_minimum_size; add_child(c); return Rect2(c.position, c.size)
func _seg(a: Array, main := false) -> void: segs.append([PackedVector2Array(a), MAIN if main else LINE])
## linea horizontal entre dos retratos vecinos; devuelve el punto medio, de donde baja la descendencia
func _couple(a: Rect2, b: Rect2, w: float, main := false) -> Vector2:
	var y := a.position.y + w * .62; _seg([Vector2(a.end.x, y), Vector2(b.position.x, y)], main); return Vector2((a.end.x + b.position.x) / 2, y)
func _more(n: int, x: float, y: float) -> void:
	if n > 0: var l := Ui.lab("+%d" % n, 18, Ui.DIM); l.position = Vector2(x, y); add_child(l)

func _layout() -> void:
	if size.x < 200 or absf(size.x - w_done) < 2: return
	w_done = size.x; segs.clear()
	for c in get_children(): c.queue_free()
	var mid := size.x / 2; var y := 0.0
	# abuelos y padres
	var par := _known([p.father, p.mother]); var px := {}; var gw := 60.0; var pw := 78.0; var has_gp := false
	for i in par.size(): px[par[i]] = mid if par.size() == 1 else mid + (i * 2 - 1) * 130.0
	var down := {}
	for x in par:
		var gp := _known([s.people[x].father, s.people[x].mother]); if gp.is_empty(): continue
		has_gp = true
		if gp.size() == 1: var r := _cell(gp[0], px[x], y, gw); down[x] = Vector2(px[x], r.end.y)
		else: var a := _cell(gp[0], px[x] - 48, y, gw); var b := _cell(gp[1], px[x] + 48, y, gw); down[x] = _couple(a, b, gw)
	if has_gp: y += gw * 1.25 + 44 + GAP
	var from := Vector2.ZERO
	if par.size():
		var rs := []
		for x in par:
			rs.append(_cell(x, px[x], y, pw))
			if down.has(x): _seg([down[x], Vector2(px[x], y)])
		from = _couple(rs[0], rs[1], pw, true) if rs.size() == 2 else Vector2(mid, rs[0].end.y); y += pw * 1.25 + 44 + GAP
	# hermanos, la persona y sus parejas
	var sib := []
	for x in par: sib += s.people[x].kids
	sib = _known(sib).filter(func(x: int) -> bool: return x != p.id); sib.sort_custom(func(a: int, b: int) -> bool: return s.people[a].born < s.people[b].born)
	var mates := _known([p.spouse] + p.exes); var mw := 100.0; var ew := 82.0; var sw := 72.0; var extra_m := maxi(0, mates.size() - 3); mates = mates.slice(0, 3)
	var used := mw + mates.size() * (ew + 26.0); var room := int((size.x - used - 60) / (sw + 10)); var extra_s := maxi(0, sib.size() - room); sib = sib.slice(0, room)
	var older := sib.filter(func(x: int) -> bool: return s.people[x].born <= p.born); var younger := sib.filter(func(x: int) -> bool: return s.people[x].born > p.born)
	var tot := used + sib.size() * (sw + 10); var x0 := clampf(mid - older.size() * (sw + 10) - mw / 2, 0, maxf(0, size.x - tot - 30)); var tops := []; var at := x0
	for x in older: _cell(x, at + sw / 2, y, sw); tops.append(at + sw / 2); at += sw + 10
	var me := _cell(p.id, at + mw / 2, y, mw); me_box = Rect2(me.position, Vector2(mw, mw * 1.25)).grow(3); var mx := at + mw / 2; at += mw; var kid_from := Vector2(mx, me.end.y); var last := me
	for i in mates.size():
		at += 26; var r := _cell(mates[i], at + ew / 2, y, ew); at += ew; var q := _couple(last, r, ew, i == 0); last = r
		if i == 0: kid_from = q
	_more(extra_m, at + 6, y + 40); at += 10
	for x in younger: _cell(x, at + sw / 2, y, sw); tops.append(at + sw / 2); at += sw + 10
	_more(extra_s, at + 2, y + 40)
	if par.size():
		var by := y - GAP * .45; _seg([from, Vector2(from.x, by), Vector2(mx, by), Vector2(mx, y)], true)
		for t in tops: _seg([Vector2(from.x, by), Vector2(t, by), Vector2(t, y)])
	y = me.end.y + GAP
	# hijos y nietos
	var kids := _known(p.kids); kids.sort_custom(func(a: int, b: int) -> bool: return s.people[a].born < s.people[b].born); var kw := 76.0
	if kids.size():
		var fit := int(size.x / (kw + 14)); var ek := maxi(0, kids.size() - fit); kids = kids.slice(0, fit); var kt := kids.size() * (kw + 14) - 14; var kx := clampf(kid_from.x - kt / 2, 0, maxf(0, size.x - kt - 34)); var by := y - GAP * .45; var pos := {}
		for x in kids: var cx := kx + kw / 2; _cell(x, cx, y, kw); pos[x] = cx; _seg([kid_from, Vector2(kid_from.x, by), Vector2(cx, by), Vector2(cx, y)], x == s.heir_id() and p.id == s.me); kx += kw + 14
		_more(ek, kx, y + 36); var ky := y + kw * 1.25 + 44; y = ky + GAP
		var gk := []
		for x in kids: for k in _known(s.people[x].kids): gk.append([k, x])
		if gk.size():
			var nw := 60.0; var gfit := int(size.x / (nw + 10)); var eg := maxi(0, gk.size() - gfit); gk = gk.slice(0, gfit); var gt := gk.size() * (nw + 10) - 10; var gx := clampf(kid_from.x - gt / 2, 0, maxf(0, size.x - gt - 34)); var lv := 0; var prev := -1
			for g in gk:
				if g[1] != prev: prev = g[1]; lv += 1
				var cx := gx + nw / 2; var b := ky + 8 + (lv % 5) * 5.0; _cell(g[0], cx, y, nw); _seg([Vector2(pos[g[1]], ky - 2), Vector2(pos[g[1]], b), Vector2(cx, b), Vector2(cx, y)]); gx += nw + 10
			_more(eg, gx, y + 30); y += nw * 1.25 + 44 + 6
	custom_minimum_size.y = y; queue_redraw()
func _draw() -> void:
	for pass_ in 2: for g in segs: if (g[1] == MAIN) == (pass_ == 1): draw_polyline(g[0], g[1], 2.0 if pass_ == 0 else 3.0, true)
	draw_rect(me_box, Ui.GOLD, false, 3.0)
