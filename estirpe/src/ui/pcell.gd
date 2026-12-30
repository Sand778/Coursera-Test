class_name PCell
## Tarjeta de persona: retrato, nombre y edad.
static func make(s: Sim, p: Person, cb: Callable, w := 96.0, sub := "") -> Button:
	var b := Button.new(); b.custom_minimum_size = Vector2(w, w * 1.25 + 44); b.theme_type_variation = "Ghost"; b.mouse_default_cursor_shape = Control.CURSOR_POINTING_HAND
	var v := Ui.v(1); v.mouse_filter = Control.MOUSE_FILTER_IGNORE; Ui.full(v); v.grow_horizontal = Control.GROW_DIRECTION_BOTH; b.add_child(v); var t := Portrait.of(s, p, Vector2(w, w * 1.25)); t.mouse_filter = Control.MOUSE_FILTER_IGNORE; v.add_child(t)
	if not p.alive(): t.modulate = Color(.62, .6, .58)
	var tag := ""
	if p.id == s.me: tag = "crown"
	elif p.id == s.heir_id(): tag = "star-formation"
	var h := Ui.h(3); h.alignment = BoxContainer.ALIGNMENT_CENTER; h.mouse_filter = Control.MOUSE_FILTER_IGNORE; v.add_child(h)
	if tag: h.add_child(Ui.ico(tag, 16, Ui.GOLD))
	var n := Ui.lab(p.first, 17 if w >= 74 else 15, Ui.TEXT if p.alive() else Ui.DIM); h.add_child(n)
	v.add_child(Ui.center(Ui.lab(sub if sub else (str(p.age(s.year)) if p.alive() else "† %d" % p.died), 15, Ui.DIM)))
	for x in v.find_children("*", "Control", true, false): x.mouse_filter = Control.MOUSE_FILTER_IGNORE
	b.tooltip_text = tip(s, p)
	if cb.is_valid(): b.pressed.connect(func(): Audio.play("click"); cb.call())
	return b
static func tip(s: Sim, p: Person) -> String:
	var l := [p.full()]
	if p.house and s.houses.has(p.house): l[0] += " " + s.houses[p.house].name
	l.append(T.f("Nace en %d|Born in %d", [p.born]) + (T.f(" · muere en %d (%s)| · dies in %d (%s)", [p.died, T.s(p.cause)]) if p.died else ""))
	var sk := []
	for k in DB.SKILLS: sk.append("%s %d" % [T.s(DB.SKILLS[k].n), p.skill(k)])
	l.append(", ".join(sk)); l.append(", ".join(p.traits.map(func(t): return p.trait_name(t)))); return "\n".join(l)
static func skills(p: Person) -> Control:
	var g := Ui.h(10)
	for k in DB.SKILLS: var v := p.skill(k); g.add_child(Ui.chip(DB.SKILLS[k].icon, str(v), T.s(DB.SKILLS[k].n), Ui.GOOD if v >= 12 else (Ui.BAD if v <= 3 else Ui.TEXT), 24))
	return g
static func traits(p: Person, px := 34) -> Control:
	var f := Ui.flow(6)
	for t in p.traits: var i := Ui.ico(DB.TRAITS[t].icon, px, Color("e6cf98")); i.tooltip_text = p.trait_name(t) + "\n" + DB.eff_text(DB.TRAITS[t].e); i.mouse_filter = Control.MOUSE_FILTER_STOP; f.add_child(i)
	return f
