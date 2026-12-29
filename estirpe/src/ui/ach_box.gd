class_name AchBox
extends Box
func _ready() -> void:
	var a := Platform.all(); var n := a.filter(func(x): return Platform.has(x[0])).size(); setup(T.f("Logros: %d de %d|Achievements: %d of %d", [n, a.size()]), Vector2(1060, 780), "trophy"); var g := Ui.grid(2, 10); body.add_child(g)
	for x in a: var on: bool = Platform.has(x[0]); var h := Ui.h(12); var c := Ui.card(h, "Sel" if on else "Inset"); Ui.grow(c); g.add_child(c); h.add_child(Ui.ico(x[1], 42, Ui.GOLD if on else Color(.4, .37, .33))); var v := Ui.v(0); Ui.grow(v); h.add_child(v); v.add_child(Ui.lab(T.s(x[2]), 19, Ui.GOLD if on else Ui.TEXT, "bold")); v.add_child(Ui.para(T.s(x[3]), 16, Ui.DIM))
