class_name WinDeclare
extends Box
var game: Game
var id := 0
var cas := ""
var goal := 0
func _init(r: int) -> void: id = r
func _ready() -> void: setup(T.s("Declarar la guerra|Declare war"), Vector2(1080, 780), "crossed-swords"); fill()
func fill() -> void:
	var s := G.sim; var o: Realm = s.realms[id]; Ui.clear(body); Ui.clear(foot); var h := Ui.h(20); h.alignment = BoxContainer.ALIGNMENT_CENTER; body.add_child(h)
	for r in [s.R(), o]:
		var v := Ui.v(4); v.custom_minimum_size.x = 380; var fv := FlagView.make(r.flag, Vector2(150, 100)); fv.size_flags_horizontal = Control.SIZE_SHRINK_CENTER; v.add_child(fv); v.add_child(Ui.center(Ui.lab(r.title(), 21, Ui.TEXT, "bold"))); v.add_child(Ui.center(Ui.lab(T.f("Fuerza %d · %d provincias|Strength %d · %d provinces", [int(r.strength), r.provs.size()]), 18, Ui.DIM))); var al := []
		for x in r.allies: if s.realms.has(x) and s.realms[x].ended == 0 and x != id and x != s.pr: al.append(s.houses[s.realms[x].house].name)
		v.add_child(Ui.center(Ui.para(T.s("Aliados: |Allies: ") + (", ".join(al) if al.size() else T.s("ninguno|none")), 17, Ui.INFO))); h.add_child(v)
	body.add_child(Ui.head(T.s("Motivo|Reason"))); var cs := s.war.casus_for(s.R(), o); if cas == "": cas = cs[0][0]
	var ch := Ui.flow(8); body.add_child(ch)
	for c in cs: ch.add_child(Ui.btn(T.s(c[1]), func(): cas = c[0]; fill(), "", "Primary" if cas == c[0] else ""))
	body.add_child(Ui.para(T.s("Atacar sin más motivo que la conquista resta 3 de estabilidad y te da mala fama ante todas las casas.|Attacking for no reason but conquest costs 3 stability and earns you infamy with every house.") if cas == "conquest" else T.s("El mundo entenderá tus razones: menos infamia.|The world will understand your reasons: less infamy."), 18, Ui.DIM)); body.add_child(Ui.head(T.s("Objetivo de guerra|War goal"))); var g := Ui.flow(8); body.add_child(g); var ps := o.provs.duplicate(); ps.sort_custom(func(a, b): return int(s.borders_player(a)) * 1000 + s.provs[a].dev > int(s.borders_player(b)) * 1000 + s.provs[b].dev); if ps.is_empty(): return
	if goal == 0: goal = ps[0]
	for p in ps.slice(0, 12): g.add_child(Ui.btn("%s (%d)" % [s.provs[p].name(), int(s.provs[p].dev)], func(): goal = p; fill(), "", "Primary" if goal == p else "", T.s("Tomar el objetivo vale más en la mesa de paz.|Taking the goal is worth more at the peace table.")))
	foot.add_child(Ui.btn(T.s("Pensarlo mejor|Think again"), close)); foot.add_child(Ui.btn(T.s("¡A la guerra!|To war!"), func(): s.war.declare(s.R(), o, cas, goal); Audio.play("horn"); close(), "crossed-swords", "Danger"))
