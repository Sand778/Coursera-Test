class_name WinWed
extends Box
var game: Game
var id := 0
var msg := ""
func _init(p: int) -> void: id = p
func _ready() -> void: setup(T.s("Pretendientes para |Suitors for ") + G.sim.people[id].first, Vector2(1065, 800), "diamond-ring"); fill()
func fill() -> void:
	var s := G.sim; var p: Person = s.people[id]; Ui.clear(body); body.add_child(Ui.para(T.s("Un matrimonio une dos casas durante generaciones: los hijos heredan rasgos de ambos y la alianza de sangre queda en la memoria.|A marriage joins two houses for generations: children inherit traits from both and the blood tie stays in memory."), 19, Ui.DIM)); if msg: body.add_child(Ui.para(msg, 20, Ui.GOLD))
	var f := Ui.flow(12); body.add_child(f)
	for c in s.dip.candidates(p):
		var q := Person.new(); q.unpack(c.p); var v := Ui.v(6); v.custom_minimum_size.x = 296; f.add_child(Ui.card(v)); var h := Ui.h(10); v.add_child(h); h.add_child(Portrait.of(s, q, Vector2(104, 130))); var nv := Ui.v(3); Ui.grow(nv); h.add_child(nv); nv.add_child(Ui.lab(q.first, 21, Ui.TEXT, "bold")); nv.add_child(Ui.lab(T.f("%d años|Aged %d", [q.age(s.year)]), 17, Ui.DIM))
		if c.h: var fh := Ui.h(6); fh.add_child(FlagView.make(s.houses[c.h].flag, Vector2(36, 24))); fh.add_child(Ui.lab(s.houses[c.h].name, 17)); nv.add_child(fh); nv.add_child(Ui.para(s.realms[c.r].title(), 15, Ui.DIM))
		else: nv.add_child(Ui.para(T.s("De tu propio pueblo|From your own people"), 16, Ui.DIM))
		v.add_child(PCell.skills(q)); v.add_child(PCell.traits(q, 28)); var ch: float = s.dip.wed_chance(c); var no: bool = c.get("no", 0) > s.year
		var b := Ui.btn(T.f("Proponer (%d %%)|Propose (%d%%)", [int(ch * 100)]) if not no else T.s("Ya dijeron que no|They already said no"), _propose.bind(p, c), "", "Primary", Ui.parts_tip(s.dip.chance("marry", s.realms[c.r]).l) if c.h else ""); b.disabled = no; v.add_child(b)
func _propose(p: Person, c: Dictionary) -> void:
	var r := G.sim.dip.propose(p, c); msg = r.t; Audio.play("good" if r.ok else "no")
	if r.ok: close(); game._toast(r.t, "diamond-ring", 0)
	else: fill()
