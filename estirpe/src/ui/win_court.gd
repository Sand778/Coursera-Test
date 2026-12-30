class_name WinCourt
extends Box
## Consejo, grandes figuras, reliquias y educacion de los hijos.
var game: Game
var tab := 0
var sel := 0
const TABS := [["Consejo|Council","throne-king"],["Grandes figuras|Great figures","star-formation"],["Reliquias|Relics","gem-pendant"],["Educación|Education","open-book"]]
var tb: HBoxContainer
func _init(t := 0) -> void: tab = t
func _ready() -> void:
	setup(T.s("La corte|The court"), Vector2(1500, 900), "throne-king", false); tb = Ui.h(8); body.add_child(tb); fill()
func fill() -> void:
	if G.sim.court.auto: G.sim.court.fill_auto()
	while body.get_child_count() > 1: var c := body.get_child(1); body.remove_child(c); c.queue_free()
	Ui.clear(tb); Ui.clear(foot)
	for i in 4: tb.add_child(Ui.btn(T.s(TABS[i][0]), func(): tab = i; sel = 0; fill(), TABS[i][1], "Primary" if tab == i else ""))
	[_council, _figures, _relics, _school][tab].call()

# ---------------------------------------------------------------- consejo
func _council() -> void:
	var s := G.sim; var C := s.court; var h := Ui.h(12); Ui.fill(h); body.add_child(h)
	for k in CourtDB.SEATS:
		var S_: Dictionary = CourtDB.SEATS[k]; var p: Person = s.people.get(C.seats.get(k, 0)); var v := Ui.v(8); var c := Ui.card(v, "Inset" if p == null else "Card"); Ui.fill(c); h.add_child(c)
		var hd := Ui.h(8); hd.add_child(Ui.ico(S_.icon, 30, Ui.GOLD)); hd.add_child(Ui.grow(Ui.para(T.s(CourtDB.seat_name(k, s.era)), 20, Ui.GOLD, 0, "bold"))); v.add_child(hd)
		v.add_child(Ui.para(T.s(S_.d), 16, Ui.DIM))
		if p:
			var ct := CenterContainer.new(); ct.add_child(Portrait.of(s, p, Vector2(236, 295))); v.add_child(ct); v.add_child(Ui.center(Ui.lab(p.first, 22))); var sv := p.skill(k)
			v.add_child(Ui.center(Ui.lab("%s %d  ·  %s" % [T.s(DB.SKILLS[k].n), sv, T.f("%d años|aged %d", [p.age(s.year)])], 17, Ui.GOOD if sv >= 12 else (Ui.BAD if sv <= 4 else Ui.TEXT)))); var e := {}
			for x in S_.e: e[x] = S_.e[x] * sv
			var tx := Ui.para(DB.eff_text(e), 16, Color("cfe0b0")); tx.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER; v.add_child(tx)
		else: v.add_child(Ui.spring()); var n := Ui.para(T.s("Puesto vacante|Vacant seat"), 20, Ui.DIM); n.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER; v.add_child(n)
		v.add_child(Ui.spring()); v.add_child(Ui.btn(T.s("Elegir|Choose"), _choose.bind(k), "", "Primary" if p == null else ""))
	var ch := CheckButton.new(); ch.text = T.s("Cubrir las vacantes automáticamente|Fill vacancies automatically"); ch.button_pressed = C.auto; ch.toggled.connect(func(b): C.auto = b; if b: C.fill_auto(); fill()); foot.add_child(Ui.grow(Ui.para(T.s("Un hermano con un puesto en el consejo no intentará partir el reino cuando mueras.|A sibling with a council seat will not try to split the realm when you die."), 17, Ui.DIM))); foot.add_child(ch)
func _choose(k: String) -> void:
	var s := G.sim; var b := Box.new().under(self); game.add_child(b); b.setup(T.s(CourtDB.seat_name(k, s.era)), Vector2(980, 640), CourtDB.SEATS[k].icon); var f := Ui.flow(12); b.body.add_child(f); var l := s.court.candidates(k)
	for p in l:
		var old := s.court.seat_of(p.id); var sub := "%s %d" % [T.s(DB.SKILLS[k].n), p.skill(k)] + (" · " + T.s("ocupado|busy") if old and old != k else "")
		f.add_child(PCell.make(s, p, func(): s.court.appoint(k, p.id); Audio.play("good"); b.close(); fill(), 128, sub))
	if l.is_empty(): b.body.add_child(Ui.para(T.s("No hay nadie disponible. Tus familiares adultos y las grandes figuras pueden sentarse aquí.|No one is available. Your adult relatives and great figures can sit here."), 20, Ui.DIM))
	if s.court.seats.has(k): b.foot.add_child(Ui.btn(T.s("Dejar vacante|Leave vacant"), func(): s.court.appoint(k, 0); b.close(); fill()))

# ---------------------------------------------------------------- figuras
func _figures() -> void:
	var s := G.sim; var C := s.court; body.add_child(Ui.para(T.f("Artistas, sabios y aventureros llegan a las cortes con prestigio, templos, talleres y centros del saber. Puedes acoger a %d a la vez. Mientras viven contigo dan una mejora; su obra única vale mucho más, pero después se marchan.|Artists, sages and adventurers come to courts with prestige, temples, workshops and places of learning. You can host %d at a time. While they live with you they give a bonus; their single great work is worth far more, but afterwards they leave.", [C.fig_max()]), 18, Ui.DIM))
	var g := Ui.grid(2, 14); Ui.grow(g); body.add_child(Ui.scroll(g))
	for f in C.figs:
		var p: Person = s.people.get(f.id); if p == null: continue
		var F: Dictionary = CourtDB.FIGS[f.k]; var h := Ui.h(16); var c := Ui.card(h); Ui.grow(c); g.add_child(c); h.add_child(Portrait.of(s, p, Vector2(170, 212))); var v := Ui.v(6); Ui.grow(v); h.add_child(v)
		var t := Ui.h(8); t.add_child(Ui.ico(F.icon, 28, Ui.GOLD)); t.add_child(Ui.lab(p.first, 24, Ui.GOLD, "title")); v.add_child(t); v.add_child(Ui.lab("%s · %s · %s" % [C.fig_name(f), T.f("%d años|aged %d", [p.age(s.year)]), T.f("en la corte desde %d|at court since %d", [f.y])], 16, Ui.DIM))
		v.add_child(Ui.para("«%s»" % T.s(f.bio), 18, Ui.TEXT, 0, "book_italic")); v.add_child(Ui.para(DB.eff_text(F.e), 17, Color("cfe0b0"))); v.add_child(PCell.skills(p)); var a := Ui.h(8); v.add_child(a)
		a.add_child(Ui.btn(T.s(F.act), _act.bind(f.id, F), F.icon, "Primary", T.s(F.d))); a.add_child(Ui.btn(T.s("Despedir|Dismiss"), func(): C.dismiss(f.id); fill()))
		v.add_child(Ui.para(T.s(F.d), 16, Ui.DIM))
	if C.figs.is_empty(): g.columns = 1; g.add_child(Ui.para(T.s("Nadie notable vive ahora en tu corte. Construye centros del saber, templos y talleres, y gana prestigio: vendrán.|No one of note lives at your court now. Build places of learning, temples and workshops, and gain prestige: they will come."), 21, Ui.DIM))
	foot.add_child(Ui.lab(T.f("Grandes figuras acogidas en la historia de la casa: %d|Great figures hosted in the history of the house: %d", [s.stats.get("figures", 0)]), 17, Ui.DIM))
func _act(id: int, F: Dictionary) -> void:
	var s := G.sim; var n: String = s.people[id].first
	Main.me.dialog(T.s(F.act), T.f("%s lo dará todo en esta obra y después dejará tu corte. %s|%s will give everything to this work and then leave your court. %s", [n, T.s(F.d)]), [[T.s("Adelante|Go ahead"), func(): var o := s.court.act(id); Audio.play("fanfare"); s.toast.emit(o, F.icon, 0) if o else null; fill()], [T.s("Aún no|Not yet"), Callable()]])

# ---------------------------------------------------------------- reliquias
func _relics() -> void:
	var s := G.sim; var C := s.court; var h := Ui.h(20); Ui.fill(h); body.add_child(h); var r := {}
	for x in C.relics: if x.id == sel: r = x
	if r.is_empty() and C.relics.size(): r = C.relics[-1]; sel = r.id
	var l := Ui.v(8); l.custom_minimum_size.x = 610; h.add_child(l)
	if r.is_empty():
		var rv := RelicView.make("vasija", Vector2(590, 470)); rv.modulate = Color(.13, .105, .085); l.add_child(Ui.card(rv, "Inset")); l.add_child(Ui.para(T.s("Tu casa aún no guarda ninguna reliquia. Aparecen en cuevas pintadas y ruinas, las crean los artistas, quedan de los grandes gobernantes y se toman al conquistar capitales.|Your house keeps no relics yet. They turn up in painted caves and ruins, artists create them, great rulers leave them behind, and they are taken when capitals fall."), 20, Ui.DIM)); return
	l.add_child(Ui.card(RelicView.make(r.k, Vector2(590, 440)), "Inset")); l.add_child(Ui.para(T.s(r.n), 28, Ui.GOLD, 0, "title")); var ag: int = s.year - int(r.y); l.add_child(Ui.para(T.s(r.o), 18, Ui.TEXT, 0, "book_italic"))
	l.add_child(Ui.para(T.f("Año %d · %d años de antigüedad · cuanto más antigua, más pesa|Year %d · %d years old · the older it is, the more it weighs", [r.y, ag]), 16, Ui.DIM)); l.add_child(Ui.para(DB.eff_text(C.relic_eff(r)), 19, Color("cfe0b0") if r.on else Ui.DIM))
	var a := Ui.h(8); l.add_child(a); a.add_child(Ui.btn(T.s("Guardar en el arca|Store away") if r.on else T.s("Exponer|Display"), func(): if not C.toggle(r.id): s.say(T.s("Todas las vitrinas están ocupadas|Every display case is taken"), "info"); fill(), "gem-pendant", "" if r.on else "Primary"))
	a.add_child(Ui.btn(T.s("Regalar|Give away"), _gift.bind(r), "present", "", T.s("Quien la reciba lo recordará durante siglos|Whoever receives it will remember for centuries"))); a.add_child(Ui.btn(T.f("Vender (%s)|Sell (%s)", [T.num(C.worth(r))]), func(): C.sell(r.id); sel = 0; Audio.play("coin"); fill(), "cash", "", T.s("Pierdes 10 de prestigio|You lose 10 prestige")))
	var v := Ui.v(10); Ui.fill(v); h.add_child(v); v.add_child(Ui.head(T.f("Expuestas: %d de %d · en total: %d|On display: %d of %d · in total: %d", [C.shown().size(), C.slots(), C.relics.size()]))); var f := Ui.flow(10); v.add_child(Ui.scroll(f)); var ls := C.relics.duplicate(); ls.sort_custom(func(x, y): return (int(x.on) * 100000 - int(x.y)) > (int(y.on) * 100000 - int(y.y)))
	for x in ls:
		var b := Button.new(); b.custom_minimum_size = Vector2(190, 206); b.theme_type_variation = "Primary" if x.id == sel else ""; b.tooltip_text = T.s(x.n) + "\n" + DB.eff_text(C.relic_eff(x)); b.pressed.connect(func(): sel = x.id; Audio.play("click"); fill()); var q := Ui.v(2); q.mouse_filter = Control.MOUSE_FILTER_IGNORE; Ui.full(q); b.add_child(q); var im := RelicView.thumb(x.k, 138); im.modulate = Color.WHITE if x.on or x.id == sel else Color(.55, .53, .5); q.add_child(im)
		var n := Ui.para(T.s(x.n), 16, Color("241810") if x.id == sel else (Ui.TEXT if x.on else Ui.DIM)); n.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER; n.max_lines_visible = 2; q.add_child(n)
		for c in q.find_children("*", "Control", true, false): c.mouse_filter = Control.MOUSE_FILTER_IGNORE
		f.add_child(b)
func _gift(r: Dictionary) -> void:
	var s := G.sim; var b := Box.new().under(self); game.add_child(b); b.setup(T.s("¿A qué casa?|To which house?"), Vector2(900, 640), "present"); var l := s.alive_realms().filter(func(o): return not o.player and s.provs[o.capital].known); l.sort_custom(func(x, y): return x.provs.size() > y.provs.size()); var g := Ui.grid(2, 8); Ui.grow(g); b.body.add_child(g)
	for o in l.slice(0, 40):
		var op := s.dip.opinion(o, s.R()); var bt := Ui.btn("", func(): s.court.give(r.id, o.house); sel = 0; Audio.play("good"); b.close(); fill()); bt.custom_minimum_size.y = 58; Ui.grow(bt); var h := Ui.h(10); h.mouse_filter = Control.MOUSE_FILTER_IGNORE; Ui.full(h); h.offset_left = 10; h.offset_right = -10; bt.add_child(h); var fl := FlagView.make(s.houses[o.house].flag, Vector2(54, 36)); fl.size_flags_vertical = Control.SIZE_SHRINK_CENTER; h.add_child(fl); h.add_child(Ui.grow(Ui.lab(o.title(), 18))); h.add_child(Ui.lab(T.signed(op), 18, Ui.tint_op(op))); g.add_child(bt)
		for c in h.find_children("*", "Control", true, false): c.mouse_filter = Control.MOUSE_FILTER_IGNORE

# ---------------------------------------------------------------- educacion
func _school() -> void:
	var s := G.sim; var C := s.court; body.add_child(Ui.para(T.s("Entre los 5 y los 15 años los hijos de la casa aprenden una materia. Ayuda quien ocupa ese puesto en el consejo; si además les enseñas tú, avanzan más. A los 15 pueden ganar un rasgo.|Between 5 and 15 the children of the house learn one subject. Whoever holds that council seat helps; if you teach them yourself, they progress further. At 15 they may gain a trait."), 18, Ui.DIM)); var v := Ui.v(12); Ui.grow(v); body.add_child(Ui.scroll(v)); var l := C.kids()
	for p in l:
		var h := Ui.h(16); v.add_child(Ui.card(h)); h.add_child(Portrait.of(s, p, Vector2(112, 140))); var q := Ui.v(6); Ui.grow(q); h.add_child(q); var t := Ui.h(8); q.add_child(t); if p.id == s.heir_id(): t.add_child(Ui.ico("star-formation", 24, Ui.GOLD))
		t.add_child(Ui.lab(p.first, 23, Ui.GOLD, "title")); t.add_child(Ui.lab(T.f("%d años|aged %d", [p.age(s.year)]) + ("  ·  " + T.s("heredero|heir") if p.id == s.heir_id() else ""), 17, Ui.DIM)); q.add_child(PCell.skills(p)); var e := Ui.h(6); q.add_child(e); var cur := C.edu_of(p)
		for k in DB.SKILLS: e.add_child(Ui.btn(T.s(DB.SKILLS[k].n), func(): C.edu[p.id] = k; fill(), DB.SKILLS[k].icon, "Primary" if cur == k else "", T.s("Posibles rasgos: |Possible traits: ") + ", ".join(C.EDU_TR[k].map(func(x): return p.trait_name(x)))))
		var on: bool = C.tutor == p.id; h.add_child(Ui.btn(T.s("Aprende contigo|Learning with you") if on else T.s("Enseñarle en persona|Teach in person"), func(): C.tutor = 0 if on else p.id; fill(), "open-book", "Primary" if on else "", T.s("Solo puedes enseñar a uno a la vez|You can only teach one at a time")))
	if l.is_empty(): v.add_child(Ui.para(T.s("Ahora no hay niños en edad de aprender.|There are no children of learning age right now."), 21, Ui.DIM))
