class_name Ending
extends Control
## Cierre de la partida: victoria, extincion o exilio, con la historia en cifras.
var map: WorldMap
var kind = "victory"
class Graph extends Control:
	var d: Array = []
	var k := 1
	var col := Color.WHITE
	func _draw() -> void:
		draw_rect(Rect2(Vector2.ZERO, size), Color(0, 0, 0, .35))
		if d.size() < 2: return
		var mx := 1.0
		for x in d: mx = maxf(mx, float(x[k]))
		var y0: float = d[0][0]; var y1: float = d[-1][0]; var pts := PackedVector2Array(); var st := maxi(1, d.size() / 300)
		for i in range(0, d.size(), st): pts.append(Vector2((d[i][0] - y0) / maxf(1, y1 - y0) * size.x, size.y - 8 - float(d[i][k]) / mx * (size.y - 34)))
		for c in range(1, 11): var x := (c * 1000 - y0) / maxf(1, y1 - y0) * size.x; if x < size.x: draw_line(Vector2(x, 0), Vector2(x, size.y), Color(1, 1, 1, .07)); draw_string(Ui.body_font(), Vector2(x - 26, 16), T.roman(c + 1) if c < 10 else "", 0, -1, 13, Color(1, 1, 1, .3))
		if pts.size() > 1: draw_polyline(pts, col, 2.4, true)
func _ready() -> void:
	var s := G.sim; mouse_filter = Control.MOUSE_FILTER_IGNORE; var bg := Ui.full(ColorRect.new()); bg.color = Color(.03, .022, .016, .80); add_child(bg); if s == null: return
	Audio.music("ending"); var f := Frame.new(); f.set_anchors_preset(Control.PRESET_CENTER); f.grow_horizontal = Control.GROW_DIRECTION_BOTH; f.grow_vertical = Control.GROW_DIRECTION_BOTH; f.custom_minimum_size = Vector2(1500, 900); add_child(f); var v := Ui.v(12); f.add_child(Ui.margin(v, 26, 18, 26, 14)); var win: bool = kind == "victory"
	v.add_child(Ui.center(Ui.title(T.s({victory="La historia de tu casa|The story of your house", extinct="El último nombre|The last name", exile="El exilio|The exile"}.get(kind, "")), 46, Ui.GOLD if win else Color("c98a6a"))))
	v.add_child(Ui.center(Ui.para({victory=T.f("La casa %s llegó a dominar el %.0f %% del mundo. Cuando los niños pregunten quién levantó todo esto, habrá un libro entero para responderles.|House %s came to rule %.0f%% of the world. When children ask who built all this, there will be a whole book to answer them.", [s.H().name, s.share() * 100]), extinct=T.f("No quedó nadie que llevara el nombre %s. Otros ocuparon sus casas y contaron otras historias.|No one was left to carry the name %s. Others took their houses and told other stories.", [s.H().name]), exile=T.f("La casa %s perdió su última tierra. El libro termina a media página.|House %s lost its last land. The book ends mid-page.", [s.H().name])}.get(kind, ""), 23, Ui.TEXT, 0, "book")))
	var h := Ui.h(24); Ui.fill(h); v.add_child(h); var l := Ui.v(10); l.custom_minimum_size.x = 400; h.add_child(l); var c := CenterContainer.new(); c.add_child(FlagView.make(s.R().flag, Vector2(330, 220))); l.add_child(c); l.add_child(Ui.center(Ui.lab(s.R().title(), 24, Ui.GOLD, "title")))
	for x in [["hourglass", T.f("%d años de historia|%d years of history", [s.year])], ["crown", T.f("%d gobernantes|%d rulers", [s.great.size() + 1])], ["conqueror", T.f("%d guerras ganadas, %d perdidas|%d wars won, %d lost", [s.stats.wars_won, s.stats.wars_lost])], ["book-cover", T.f("%d saberes|%d crafts", [s.R().techs.size()])], ["village", T.f("%d edificios levantados|%d buildings raised", [s.stats.built])], ["galaxy", T.f("%d colonias espaciales|%d space colonies", [s.cosmos.own.size()])]]: l.add_child(Ui.chip(x[0], x[1], "", Ui.TEXT, 28))
	var r := Ui.v(8); Ui.fill(r); h.add_child(r)
	for g in [[1, "Provincias a lo largo del tiempo|Provinces over time", "d9b25f"], [2, "Población|Population", "8fce7a"], [3, "Prestigio|Prestige", "c59bff"]]: r.add_child(Ui.lab(T.s(g[1]), 18, Color(g[2]))); var gr := Graph.new(); gr.d = s.history; gr.k = g[0]; gr.col = Color(g[2]); Ui.fill(gr); r.add_child(gr)
	r.add_child(Ui.lab(T.s("Los grandes nombres|The great names"), 18, Ui.GOLD)); var gh := Ui.h(8); r.add_child(gh); var best := s.great.duplicate(); best.sort_custom(func(a, b): return (a.to - a.from) + (20 if a.nick else 0) > (b.to - b.from) + (20 if b.nick else 0))
	for q in best.slice(0, 9): var w := Ui.v(0); gh.add_child(w); w.add_child(Portrait.make(Portrait.params(q.dna, q.female, minf(q.age, 60), q.era, s.H().flag.a, s.H().flag.b), Vector2(98, 118))); w.add_child(Ui.center(Ui.lab(q.name, 15))); w.add_child(Ui.center(Ui.lab("%d–%d" % [q.from, q.to], 13, Ui.DIM)))
	var b := Ui.h(12); b.alignment = BoxContainer.ALIGNMENT_CENTER; v.add_child(b); b.add_child(Ui.btn(T.s("Leer el libro completo|Read the whole book"), func(): add_child(WinBook.new()), "open-book")); if win: b.add_child(Ui.btn(T.s("Seguir jugando|Keep playing"), func(): Main.me.go("game"), "galaxy"))
	b.add_child(Ui.btn(T.s("Menú principal|Main menu"), func(): Main.me.go("menu"), "", "Primary"))
