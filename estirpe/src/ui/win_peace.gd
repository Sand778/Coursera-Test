class_name WinPeace
extends Box
var game: Game
var id := 0
var takes := []
var extra := ""
func _init(w: int) -> void: id = w
func _ready() -> void: setup(T.s("La guerra|The war"), Vector2(1240, 700), "peace-dove"); fill()
func fill() -> void:
	var s := G.sim; Ui.clear(body); Ui.clear(foot); var w: War = s.wars.get(id); if w == null or w.ended: close.call_deferred(); return
	var mine := w.side(s.pr); var foe: Realm = s.realms[w.d if mine == 1 else w.a]; var sc := s.war.my_score(w); var h := Ui.h(16); body.add_child(h); h.add_child(FlagView.make(s.R().flag, Vector2(96, 64))); var v := Ui.v(4); Ui.grow(v); h.add_child(v); v.add_child(Ui.center(Ui.lab(T.f("%s contra %s, desde el año %d|%s against %s, since year %d", [s.R().title(), foe.title(), w.start]), 21, Ui.TEXT, "bold"))); var b := Ui.bar(sc + 100, 200, Ui.GOOD if sc >= 0 else Ui.BAD, 16); v.add_child(b); v.add_child(Ui.center(Ui.lab(T.f("Marcador de guerra: %+d|War score: %+d", [int(sc)]), 20, Ui.tint_op(sc)))); h.add_child(FlagView.make(foe.flag, Vector2(96, 64)))
	var nm := func(l: Array) -> String: return ", ".join(l.filter(func(x): return x != s.pr and x != foe.id and s.realms.has(x)).map(func(x): return s.houses[s.realms[x].house].name))
	var a1: String = nm.call(w.ah if mine == 1 else w.dh); var a2: String = nm.call(w.dh if mine == 1 else w.ah); if a1: body.add_child(Ui.chip("shaking-hands", T.s("Luchan contigo: |Fighting with you: ") + a1, "", Ui.GOOD)); if a2: body.add_child(Ui.chip("crossed-swords", T.s("Luchan contra ti: |Fighting against you: ") + a2, "", Ui.BAD))
	body.add_child(Ui.para(T.s("El marcador sube al ganar batallas y al ocupar provincias enemigas. Cada exigencia tiene un precio en puntos.|The score rises by winning battles and occupying enemy provinces. Each demand has a price in points."), 17, Ui.DIM)); body.add_child(Ui.head(T.s("Provincias que has ocupado|Provinces you occupy"))); var occ := s.war.occupied(w, mine); takes = takes.filter(func(x): return occ.has(x)); var f := Ui.flow(8); body.add_child(f)
	for p in occ: f.add_child(Ui.btn("%s · %d" % [s.provs[p].name(), int(s.war.prov_price(p))], _tog.bind(p), "check-mark" if takes.has(p) else "", "Primary" if takes.has(p) else ""))
	if occ.is_empty(): f.add_child(Ui.para(T.s("Ninguna todavía. Lleva tus ejércitos a sus tierras y mantén el asedio.|None yet. March your armies into their lands and hold the siege."), 18, Ui.DIM))
	body.add_child(Ui.head(T.s("Además|In addition"))); var g := Ui.flow(8); body.add_child(g)
	for x in EX: g.add_child(Ui.btn(T.s(x[1]) + (" · %d" % x[2] if x[2] else ""), func(): extra = x[0]; fill(), "", "Primary" if extra == x[0] else "", T.s(x[3])))
	var pr := price(); var ok := s.war.offer_ok(w, pr) and (takes.size() > 0 or extra != ""); body.add_child(Ui.lab(T.f("Precio de tus condiciones: %d · tu marcador: %d|Price of your terms: %d · your score: %d", [int(pr), int(sc)]), 21, Ui.GOOD if ok else Ui.BAD))
	foot.add_child(Ui.btn(T.s("Rendirse|Surrender"), func(): Main.me.dialog(T.s("¿Aceptar la derrota?|Accept defeat?"), T.s("Entregarás lo que el enemigo haya ocupado y parte de tu tesoro.|You will hand over what the enemy has occupied and part of your treasury."), [[T.s("Seguir luchando|Fight on"), Callable()], [T.s("Rendirse|Surrender"), func(): s.war.surrender(w); Audio.play("defeat"); close(), "Danger"]]), "", "Danger")); foot.add_child(Ui.spring())
	var can_w: bool = sc > -15 and (sc < 25 or true) and (s.year - w.start >= 3 or sc > 10); var wb := Ui.btn(T.s("Paz sin condiciones|White peace"), func(): s.war.white_peace(w); Audio.play("good"); close(), "peace-dove", "", "" if can_w else T.s("Van ganando o acaban de empezar: no aceptarán.|They are winning or have just begun: they will not accept.")); wb.disabled = not can_w; foot.add_child(wb)
	var pb := Ui.btn(T.s("Imponer la paz|Impose peace"), func(): s.war.peace(w, takes, extra); Audio.play("victory"); Platform.check(s); close(), "conqueror", "Primary"); pb.disabled = not ok; foot.add_child(pb); foot.add_child(Ui.btn(T.s("Seguir en guerra|Keep fighting"), close))
const EX := [["", "Nada más|Nothing else", 0, "Solo las tierras.|Only the land."], ["tribute", "Tributo de guerra|War tribute", 15, "Un pago inmediato.|An immediate payment."], ["vassal", "Juramento de vasallaje|Oath of vassalage", 65, "Conservan su tierra, pero te sirven. Cuenta la mitad para el dominio del mundo.|They keep their land but serve you. Counts half towards world dominion."], ["mercy", "Clemencia pública|Public mercy", 10, "Renuncias a humillarlos: lo recordarán con gratitud.|You refrain from humiliating them: they will remember it gratefully."]]
func price() -> float:
	var v := 0.0
	for p in takes: v += G.sim.war.prov_price(p)
	for x in EX: if x[0] == extra: v += x[2]
	return v
func _tog(p: int) -> void:
	if takes.has(p): takes.erase(p)
	else: takes.append(p)
	fill()
