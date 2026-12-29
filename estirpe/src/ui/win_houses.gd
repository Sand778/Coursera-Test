class_name WinHouses
extends Box
## Diplomacia entre casas y su memoria de siglos.
var game: Game
var id := 0
var sort := 0
var q := ""
var msg := ""
var ok_ := true
var pct := 0.0
func _init(r: int) -> void: id = r
func _ready() -> void: setup(T.s("Las casas del mundo|The houses of the world"), Vector2(1620, 900), "shaking-hands", false); fill()
func known() -> Array:
	var s := G.sim; return s.alive_realms().filter(func(r): return not r.player and (r.provs.any(func(p): return s.provs[p].known) or s.houses[s.ph].mem.has(r.house)))
func fill() -> void:
	var s := G.sim; Ui.clear(body); var h := Ui.h(20); Ui.fill(h); body.add_child(h); var l := Ui.v(8); l.custom_minimum_size.x = 450; h.add_child(l); var home := s.work_province()._pos; var ks := known(); var ops := {}
	for r in ks: ops[r.id] = s.dip.opinion(r, s.R())
	var sh := Ui.h(5); l.add_child(sh)
	for i in 4: sh.add_child(Ui.btn(T.s(["Cercanas|Nearby","Amigas|Friendly","Hostiles|Hostile","Fuertes|Strong"][i]), func(): sort = i; fill(), "", "Primary" if sort == i else "Tab"))
	ks.sort_custom(func(a, b):
		match sort:
			1: return ops[a.id] > ops[b.id]
			2: return ops[a.id] < ops[b.id]
			3: return a.strength > b.strength
		return s.provs[a.capital]._pos.distance_squared_to(home) < s.provs[b.capital]._pos.distance_squared_to(home))
	var ls := Ui.v(4); l.add_child(Ui.scroll(ls)); if id == 0 and ks.size(): id = ks[0].id
	for r in ks.slice(0, 70):
		var b := Ui.btn("", func(): id = r.id; msg = ""; fill(), "", "Primary" if r.id == id else ""); b.custom_minimum_size.y = 58; var bh := Ui.h(10); Ui.full(bh); bh.offset_left = 8; bh.offset_right = -10; b.add_child(bh); bh.add_child(_mid(FlagView.make(r.flag, Vector2(54, 36)))); var v := Ui.v(0); v.alignment = BoxContainer.ALIGNMENT_CENTER; Ui.grow(v); bh.add_child(v); var on: bool = r.id == id; var n := Ui.lab(s.houses[r.house].name + (" · " + T.s("sangre tuya|your blood") if s.houses[r.house].parent == s.ph else ""), 18, Ui.INK if on else Ui.TEXT, "bold"); var n2 := Ui.lab(r.title(), 15, Ui.INK if on else Ui.DIM); n2.clip_text = true; v.add_child(n); v.add_child(n2)
		for x in [["shaking-hands", s.R().allies.has(r.id)], ["throne-king", r.vassal_of == s.pr], ["crossed-swords", s.dip.at_war(s.pr, r.id) != null], ["trade", s.R().routes.any(func(t): return t.r == r.id)]]: if x[1]: bh.add_child(Ui.ico(x[0], 20, Ui.INK if on else Ui.GOLD))
		bh.add_child(Ui.lab("%+d" % int(ops[r.id]), 20, Ui.INK if on else Ui.tint_op(ops[r.id]), "bold")); for z in bh.find_children("*", "Control", true, false): z.mouse_filter = Control.MOUSE_FILTER_IGNORE
		bh.mouse_filter = Control.MOUSE_FILTER_IGNORE; ls.add_child(b)
	if ks.is_empty(): ls.add_child(Ui.para(T.s("Aún no conoces a nadie. Explora o muévete.|You know no one yet. Explore or move."), 18, Ui.DIM))
	if s.realms.has(id): _detail(h, s.realms[id])
func _mid(c: Control) -> Control: c.size_flags_vertical = Control.SIZE_SHRINK_CENTER; return c
func _detail(h: Control, o: Realm) -> void:
	var s := G.sim; var ho: House = s.houses[o.house]; var ru := s.ruler(o); var m := Ui.v(10); Ui.fill(m); h.add_child(m); var th := Ui.h(16); m.add_child(th); if ru: th.add_child(Ui.card(Portrait.of(s, ru, Vector2(120, 150)), "Inset"))
	var tv := Ui.v(3); Ui.grow(tv); th.add_child(tv); var fh := Ui.h(12); tv.add_child(fh); fh.add_child(FlagView.make(o.flag, Vector2(84, 56))); var nn := Ui.v(0); fh.add_child(nn); nn.add_child(Ui.title(T.s("Casa |House ") + ho.name, 26)); nn.add_child(Ui.lab(o.title() + " · " + T.s(DB.GOVS[o.gov].n), 18, Ui.DIM))
	if ru: tv.add_child(Ui.lab(T.f("%s, %d años|%s, aged %d", [ru.full(), ru.age(s.year)]), 19)); tv.add_child(PCell.skills(ru))
	var ih := Ui.flow(14); tv.add_child(ih); ih.add_child(Ui.chip("castle", str(o.provs.size()), T.s("Provincias|Provinces"))); ih.add_child(Ui.chip("crossed-swords", "%d / %d" % [int(o.strength), int(s.R().strength)], T.s("Su fuerza / la tuya|Their strength / yours"))); ih.add_child(Ui.chip("hourglass", T.f("desde %d|since %d", [ho.founded]), T.s("Fundación de la casa|House founding"))); if ho.parent and s.houses.has(ho.parent): ih.add_child(Ui.chip("family-tree", T.s("rama de |branch of ") + s.houses[ho.parent].name, "", Ui.GOLD))
	if o.vassal_of and s.realms.has(o.vassal_of): ih.add_child(Ui.chip("throne-king", T.s("vasallo de |vassal of ") + s.realms[o.vassal_of].title(), "", Ui.INFO))
	if msg: m.add_child(Ui.card(Ui.para(msg, 20, Ui.GOOD if ok_ else Ui.BAD), "Inset"))
	var two := Ui.h(16); Ui.fill(two); m.add_child(two)
	# memoria
	var mv := Ui.v(6); Ui.fill(mv); two.add_child(mv); var op := s.dip.opinion(o, s.R()); var oh := Ui.h(10); mv.add_child(oh); oh.add_child(Ui.head(T.s("Lo que piensan de ti|What they think of you"), 20)); oh.add_child(Ui.lab("%+d" % int(op), 26, Ui.tint_op(op), "bold"))
	for x in s.dip.opinion_parts(o, s.R()): if absf(x[1]) >= 1: var r := Ui.h(6); r.add_child(Ui.grow(Ui.lab(T.s(x[0]), 17, Ui.DIM))); r.add_child(Ui.lab("%+d" % int(x[1]), 17, Ui.tint_op(x[1] * 6))); mv.add_child(r)
	mv.add_child(HSeparator.new()); mv.add_child(Ui.head(T.s("Lo que recuerdan|What they remember"), 20)); var ml := Ui.v(5); mv.add_child(Ui.scroll(ml)); var ms := s.dip.memories(o.house, s.ph); var seen := {}
	for x in ms:
		var key := "%s_%d" % [x[2], x[3]]; seen[key] = seen.get(key, 0) + 1
		if seen[key] > 1: continue
		var many := ms.filter(func(z): return z[2] == x[2] and z[3] == x[3]).size(); var r := Ui.h(8); ml.add_child(r); r.add_child(Ui.ico(DB.MEM[x[2]].icon, 24, Ui.GOOD if x[0] > 0 else Ui.BAD)); r.add_child(Ui.para(s.dip.mem_text(x, o.house, s.ph) + (T.f("  (y %d veces más)|  (and %d more times)", [many - 1]) if many > 1 else ""), 17)); var ago := Ui.lab("%+d" % int(x[0]), 17, Ui.tint_op(x[0] * 6)); ago.tooltip_text = T.f("Hace %d años|%d years ago", [s.year - int(x[1])]); ago.mouse_filter = Control.MOUSE_FILTER_STOP; r.add_child(ago)
	if ms.is_empty(): ml.add_child(Ui.para(T.s("Nada todavía. Lo que hagas hoy se recordará dentro de siglos.|Nothing yet. What you do today will be remembered centuries from now."), 18, Ui.DIM))
	# acciones
	var av := Ui.v(6); av.custom_minimum_size.x = 400; two.add_child(av); av.add_child(Ui.head(T.s("Tratos|Dealings"), 20)); var al := Ui.v(5); av.add_child(Ui.scroll(al))
	for k in SimDip.ACTIONS:
		if (k == "free" and o.vassal_of != s.pr) or (k == "breakally" and not s.R().allies.has(o.id)) or (k == "ally" and s.R().allies.has(o.id)) or (k == "vassal" and o.vassal_of): continue
		var A: Dictionary = SimDip.ACTIONS[k]; var why := s.dip.blocked(k, o); var ch := s.dip.chance(k, o); var co := s.dip.cost(k, o); var t := T.s(A.n); if ch.l.size(): t += "  ·  %d %%" % int(ch.p * 100)
		var tip := why if why else (Ui.parts_tip(ch.l) + ("\n" if ch.l.size() and co.size() else "") + ((T.s("Coste: |Cost: ") + Ui.cost_tip(co)) if co.size() else "")); var b := Ui.btn(t, _act.bind(k, o), A.icon, "Danger" if k in ["war","murder","insult","breakally"] else "", tip); b.alignment = HORIZONTAL_ALIGNMENT_LEFT; b.disabled = why != ""; al.add_child(b)
func _act(k: String, o: Realm) -> void:
	if k == "war": game.open("declare", o.id); return
	if k == "marry": var l := G.sim.dip._marriageable(); game.open("wed", G.sim.me if l.any(func(p): return p.id == G.sim.me) else l[0].id); return
	var r := G.sim.dip.act(k, o); msg = r.t; ok_ = r.ok; Audio.play("good" if r.ok else "no"); G.sim.recalc(); Platform.check(G.sim); fill()
