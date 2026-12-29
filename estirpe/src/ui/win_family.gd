class_name WinFamily
extends Box
var game: Game
var id := 0
var view := 0
func _init(p: int) -> void: id = p
func _ready() -> void:
	setup(T.s("La casa |House ") + G.sim.H().name, Vector2(1560, 900), "family-tree", false); if id == 0 or not G.sim.people.has(id): id = G.sim.me
	fill()
func _go(p: int) -> void: id = p; view = 0; fill()
func fill() -> void:
	var s := G.sim; Ui.clear(body); if not s.people.has(id): id = s.me
	var p: Person = s.people[id]; var h := Ui.h(24); Ui.fill(h); body.add_child(h)
	# ficha
	var l := Ui.v(10); l.custom_minimum_size.x = 420; h.add_child(l); var hp := Ui.h(14); l.add_child(hp); hp.add_child(Ui.card(Portrait.of(s, p, Vector2(190, 238)), "Inset")); var nv := Ui.v(4); Ui.grow(nv); hp.add_child(nv)
	nv.add_child(Ui.para(p.full(), 26, Ui.GOLD, 0, "title")); if p.house and s.houses.has(p.house): var fh := Ui.h(8); fh.add_child(FlagView.make(s.houses[p.house].flag, Vector2(48, 32))); fh.add_child(Ui.lab(s.houses[p.house].name, 20)); nv.add_child(fh)
	nv.add_child(Ui.lab(T.f("%d años|Aged %d", [p.age(s.year)]) if p.alive() else T.f("%d – %d|%d – %d", [p.born, p.died]), 19)); if not p.alive(): nv.add_child(Ui.para(T.s(p.cause), 17, Ui.DIM))
	var st := T.s("Gobierna|Ruling") if p.id == s.me else (T.s("Heredero|Heir") if p.id == s.heir_id() else ""); if st: nv.add_child(Ui.chip("crown", st, "", Ui.GOLD))
	if p.wound: nv.add_child(Ui.chip("medical-pack", T.s("Con heridas|Wounded"), "", Ui.BAD))
	if p.sick: nv.add_child(Ui.chip("medical-pack", T.s("Con fiebre|Feverish"), "", Ui.BAD))
	if p.bastard: nv.add_child(Ui.lab(T.s("Sin derecho a heredar|Cannot inherit"), 16, Ui.DIM))
	l.add_child(PCell.skills(p)); l.add_child(PCell.traits(p))
	for t in p.traits: l.add_child(Ui.para("%s: %s" % [p.trait_name(t), DB.eff_text(DB.TRAITS[t].e)], 16, Ui.DIM))
	l.add_child(Ui.spring())
	if p.alive() and p.dynast and p.house == s.ph and p.spouse == 0 and p.age(s.year) >= 16 and p.age(s.year) <= 50: l.add_child(Ui.btn(T.s("Buscar pareja|Find a partner"), func(): game.open("wed", p.id), "diamond-ring", "Primary"))
	if p.alive() and p.dynast and p.house == s.ph and p.id != s.me and p.age(s.year) >= 18 and s.R().provs.size() >= 3: l.add_child(Ui.btn(T.s("Darle tierras y casa propia|Grant land and a house of their own"), func(): _branch(p), "family-tree", "", T.s("Funda una rama vasalla: recordará su origen durante milenios.|Founds a vassal branch: it will remember its origin for millennia.")))
	# arbol
	var r := Ui.v(10); Ui.fill(r); h.add_child(r); var tb := Ui.h(8); r.add_child(tb)
	for i in 3: tb.add_child(Ui.btn(T.s(["Árbol|Tree","Vivos|Living","Linaje|Lineage"][i]), func(): view = i; fill(), "", "Primary" if view == i else ""))
	var c := Ui.v(8); r.add_child(Ui.scroll(c))
	match view:
		0: _tree(c, p)
		1: _living(c)
		2: _line(c)
func _row(c: Control, t: String, ids: Array, w := 96.0) -> void:
	var s := G.sim; var l := []
	for x in ids: if s.people.has(x) and not l.has(x): l.append(x)
	if l.is_empty(): return
	c.add_child(Ui.head(t, 18)); var f := Ui.flow(8); c.add_child(f)
	for x in l: f.add_child(PCell.make(s, s.people[x], _go.bind(x), w))
func _tree(c: Control, p: Person) -> void:
	var s := G.sim; var gp := []; var sib := []; var gk := []
	for x in [p.father, p.mother]:
		if s.people.has(x): gp += [s.people[x].father, s.people[x].mother]; sib += s.people[x].kids
	sib = sib.filter(func(x): return x != p.id)
	for k in p.kids: if s.people.has(k): gk += s.people[k].kids
	_row(c, T.s("Abuelos|Grandparents"), gp, 76); _row(c, T.s("Padres|Parents"), [p.father, p.mother], 92); _row(c, T.s("Pareja|Partner"), [p.spouse] + p.exes, 104); _row(c, T.s("Hermanos|Siblings"), sib, 80); _row(c, T.s("Hijos|Children"), p.kids, 100); _row(c, T.s("Nietos|Grandchildren"), gk, 76)
	if c.get_child_count() == 0: c.add_child(Ui.para(T.s("El principio de todo: aún no hay nadie antes ni después.|The beginning of it all: no one before, no one after yet."), 20, Ui.DIM))
func _living(c: Control) -> void:
	var s := G.sim; var f := s.family(); f.sort_custom(func(a, b): return a.born < b.born); _row(c, T.f("Familia viva: %d|Living family: %d", [f.size()]), f.map(func(x): return x.id), 100)
func _line(c: Control) -> void:
	var s := G.sim; c.add_child(Ui.lab(T.f("%d gobernantes antes de ti|%d rulers before you", [s.great.size()]), 19, Ui.DIM)); var f := Ui.flow(10); c.add_child(f); var l := s.great.duplicate(); l.reverse()
	for g in l.slice(0, 90):
		var v := Ui.v(1); v.custom_minimum_size.x = 118; v.mouse_filter = Control.MOUSE_FILTER_STOP; v.tooltip_text = T.f("Vivió %d años. Causa de la muerte: %s|Lived %d years. Cause of death: %s", [g.age, T.s(g.cause)]); v.add_child(Portrait.make(Portrait.params(g.dna, g.female, minf(g.age, 60), g.era, s.H().flag.a, s.H().flag.b), Vector2(112, 134))); v.add_child(Ui.center(Ui.lab(g.name, 17))); if g.nick: v.add_child(Ui.center(Ui.lab(T.s(g.nick), 15, Ui.GOLD)))
		v.add_child(Ui.center(Ui.lab("%d–%d" % [g.from, g.to], 15, Ui.DIM))); f.add_child(v)
func _branch(p: Person) -> void:
	var s := G.sim; var l := s.R().provs.filter(func(x): return x != s.R().capital); l.sort_custom(func(a, b): return s.provs[a].dev < s.provs[b].dev); var o := []
	for x in l.slice(0, 4): o.append([s.provs[x].name(), func(): s.found_branch(p.id, x); id = s.me; Audio.play("good"); fill()])
	o.append([T.s("Cancelar|Cancel"), Callable()]); Main.me.dialog(T.s("Una nueva rama|A new branch"), T.f("%s fundará su propia casa, vasalla de la tuya. Elige qué provincia le entregas.|%s will found their own house, vassal to yours. Choose which province you hand over.", [p.first]), o, 900)
