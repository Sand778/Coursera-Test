class_name WinDeeds
extends Box
## Las cuarenta hazanas: cuatro por era.
var game: Game
var e := 0
func _ready() -> void: e = G.sim.era; setup(T.s("Hazañas|Deeds"), Vector2(1240, 760), "laurels-trophy", false); fill()
func fill() -> void:
	Ui.clear(body); Ui.clear(foot); var s := G.sim; var C := s.court; var tb := Ui.h(6); body.add_child(tb)
	for i in range(1, 11): var n := CourtDB.deeds_of(i).filter(func(d): return C.deeds.has(d[0])).size(); var b := Ui.btn("%s  %d/4" % [T.roman(i), n], func(): e = i; fill(), "", "Primary" if e == i else "", T.s(DB.ERAS[i].n)); Ui.grow(b); b.modulate.a = 1.0 if i <= s.era else .55; tb.add_child(b)
	body.add_child(Ui.para(T.s(DB.ERAS[e].n), 26, Ui.GOLD, 0, "title")); body.add_child(Ui.para(T.s("Cada hazaña cumplida en su era da prestigio e investigación. Si cumples las cuatro, tu casa recibe una reliquia que lo recuerda.|Every deed done in its age grants prestige and research. Do all four and your house receives a relic to remember it by.") if e == s.era else (T.s("Esta era ya pasó. Lo que se hizo, hecho está.|This age has passed. What was done is done.") if e < s.era else T.s("Aún no ha llegado su tiempo.|Its time has not come yet.")), 18, Ui.DIM)); var g := Ui.grid(2, 14); Ui.fill(g); body.add_child(g)
	for d in CourtDB.deeds_of(e):
		var ok: bool = C.deeds.has(d[0]); var h := Ui.h(16); var c := Ui.card(h, "Card" if ok or e == s.era else "Inset"); Ui.fill(c); g.add_child(c); h.add_child(Ui.ico("laurels-trophy" if ok else ("hourglass" if e >= s.era else "cancel"), 64, Ui.GOLD if ok else Color("6a5a48"))); var v := Ui.v(6); Ui.fill(v); v.alignment = BoxContainer.ALIGNMENT_CENTER; h.add_child(v); v.add_child(Ui.para(T.s(d[2]), 24, Ui.GOLD if ok else Ui.TEXT, 0, "title")); v.add_child(Ui.para(T.s(C.deed_text(d)) if e == s.era or C.goals.has(d[0]) else T.s(d[3]), 18, Ui.DIM))
		if ok: v.add_child(Ui.lab(T.f("Cumplida en el año %d|Done in the year %d", [C.deeds[d[0]]]), 17, Ui.GOOD))
		elif e == s.era: var g0: Array = C.goal(d); var m := maxf(0.0, C.metric(d[4]) - g0[1]); var tot: float = g0[0] - g0[1]; v.add_child(Ui.bar(m, tot, Ui.GOLD, 12)); v.add_child(Ui.lab("%s / %s" % [T.num(minf(m, tot)), T.num(tot)], 16, Ui.DIM))
	foot.add_child(Ui.lab(T.f("%d de 40 hazañas en la historia de tu casa|%d of 40 deeds in the history of your house", [C.deeds.size()]), 18, Ui.DIM))
