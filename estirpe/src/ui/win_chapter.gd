class_name WinChapter
extends Box
## Cierre de capitulo: emblema, resumen, legado y paso a la era siguiente.
var game: Game
var n := 0
var opts: Array = []
var step := 0
func _init(c: int) -> void: n = c
func _ready() -> void:
	esc = false; var s := G.sim; setup(T.f("Fin del capítulo %s|End of chapter %s", [T.roman(n)]), Vector2(1240, 860), "open-book"); headbox.get_child(headbox.get_child_count() - 1).queue_free(); Audio.music("menu"); Audio.play("fanfare"); var l: Array = DB.LEGACIES.keys().filter(func(k): return not s.H().legacies.has(k)); l.shuffle(); opts = l.slice(0, 3) if n <= 10 else []; Platform.check(s); fill()
func fill() -> void:
	Ui.clear(body); Ui.clear(foot); var s := G.sim; var c: Dictionary = s.chapters[-1]
	if step == 0:
		var h := Ui.h(28); body.add_child(h); var l := Ui.v(10); l.custom_minimum_size.x = 330; h.add_child(l); var fv := FlagView.make(c.flag, Vector2(310, 206)); l.add_child(Ui.card(fv, "Inset")); l.add_child(Ui.center(Ui.lab(T.s(c.realm), 24, Ui.GOLD, "title"))); if c.coin.k != "barter": var cv := CoinView.make(c.coin, Vector2(310, 150), s.ME()); l.add_child(cv)
		var v := Ui.v(12); Ui.grow(v); h.add_child(v); v.add_child(Ui.lab(T.s("Este milenio se recordará como|This millennium will be remembered as"), 19, Ui.DIM, "book_italic")); v.add_child(Ui.title("«%s»" % T.s(c.ep), 34)); v.add_child(Ui.para(Chron.summary(s, c), 21, Ui.TEXT, 0, "book")); var g := Ui.grid(3, 10); v.add_child(g)
		for x in [["crown", c.rulers, "Gobernantes|Rulers"], ["castle", c.provs, "Provincias|Provinces"], ["village", T.num(c.pop), "Población|Population"], ["crossed-swords", "%d / %d" % [c.won, c.lost], "Batallas ganadas / perdidas|Battles won / lost"], ["conqueror", c.conq, "Conquistas|Conquests"], ["baby-face", c.births, "Nacimientos|Births"], ["book-cover", c.techs, "Saberes|Knowledge"], ["laurels", T.num(c.prestige), "Prestigio|Prestige"], ["world", "%.1f %%" % (s.share() * 100), "Dominio del mundo|World dominion"]]: var q := Ui.h(10); q.add_child(Ui.ico(x[0], 32, Ui.GOLD)); var qv := Ui.v(0); q.add_child(qv); qv.add_child(Ui.lab(str(x[1]), 22, Ui.TEXT, "bold")); qv.add_child(Ui.lab(T.s(x[2]), 15, Ui.DIM)); var cd := Ui.card(q); Ui.grow(cd); g.add_child(cd)
		if opts.size():
			body.add_child(Ui.gap(4)); body.add_child(Ui.head(T.s("Elige el legado que pasará a tus descendientes|Choose the legacy that will pass to your descendants"), 21)); var o := Ui.h(12); body.add_child(o)
			for k in opts: var L: Dictionary = DB.LEGACIES[k]; var b := Ui.btn("", _pick.bind(k), "", "", T.s(L.d), "good"); b.custom_minimum_size = Vector2(0, 118); Ui.grow(b); var bv := Ui.v(4); bv.alignment = BoxContainer.ALIGNMENT_CENTER; Ui.full(bv); bv.mouse_filter = Control.MOUSE_FILTER_IGNORE; b.add_child(bv); var ic := Ui.ico(L.icon, 38, Ui.GOLD); ic.size_flags_horizontal = Control.SIZE_SHRINK_CENTER; bv.add_child(ic); bv.add_child(Ui.center(Ui.lab(T.s(L.n), 20, Ui.TEXT, "bold"))); bv.add_child(Ui.center(Ui.lab(T.s(L.d), 16, Ui.INFO))); o.add_child(b)
		else: foot.add_child(Ui.btn(T.s("Continuar|Continue"), _next, "", "Primary"))
	else:
		var E: Dictionary = DB.ERAS[s.era]; var ic := Ui.ico(E.icon, 120, Color(E.col)); ic.size_flags_horizontal = Control.SIZE_SHRINK_CENTER; body.add_child(ic); body.add_child(Ui.center(Ui.lab(T.s("Capítulo |Chapter ") + T.roman(s.era), 22, Ui.DIM, "book_italic"))); body.add_child(Ui.center(Ui.title(T.s(E.n), 46, Color(E.col)))); body.add_child(Ui.center(Ui.lab(T.s(E.sub), 23, Ui.TEXT, "book_italic"))); var ip := Ui.para(T.s(E.intro), 22, Ui.TEXT, 0, "book"); body.add_child(Ui.margin(ip, 90, 10, 90, 10)); body.add_child(HSeparator.new()); body.add_child(Ui.head(T.s("De golpe, el mundo cambia|All at once, the world changes"), 21)); var f := Ui.flow(12); body.add_child(f)
		for t in DB.techs_of(s.era): if s.R().techs.has(t[0]): f.add_child(Ui.card(Ui.chip(t[3], T.s(t[2]), DB.eff_text(t[4]), Ui.GOLD, 28)))
		for k in DB.LINE_ORDER: if DB.LINES[k].from == s.era: f.add_child(Ui.card(Ui.chip(DB.LINES[k].icon, T.s(DB.LINES[k].n[s.era]), T.s(DB.LINES[k].d), Ui.TEXT, 28)))
		for k in DB.GOVS: if DB.GOVS[k].from == s.era: f.add_child(Ui.card(Ui.chip(DB.GOVS[k].icon, T.s(DB.GOVS[k].n), T.s("Nuevo gobierno posible|New possible government"), Ui.INFO, 28)))
		if DB.CURRENCY[s.era].k != DB.CURRENCY[s.era - 1].k or s.era == 3: f.add_child(Ui.card(Ui.chip("two-coins", T.s("Nueva moneda: |New currency: ") + T.s(s.R().coin.n), "", Ui.GOLD, 28)))
		if s.era == 6: f.add_child(Ui.card(Ui.chip("chart", T.s("Abre la bolsa de valores|The stock exchange opens"), "", Ui.GOLD, 28)))
		if s.era == 2: f.add_child(Ui.card(Ui.chip("totem", T.s("El mundo entero se ha llenado de tribus|The whole world has filled with tribes"), "", Ui.BAD, 28)))
		body.add_child(Ui.para(T.s("Tus edificios antiguos siguen en pie. Se irán modernizando solos; también puedes hacerlo tú, o apagar la modernización automática, desde cada ciudad.|Your old buildings still stand. They will be upgraded over time; you can also do it yourself, or turn automatic upgrades off, from any city."), 18, Ui.DIM)); foot.add_child(Ui.btn(T.s("Leer el libro|Read the book"), func(): Audio.music("era%d" % s.era); game.open("book"), "open-book")); foot.add_child(Ui.btn(T.s("Comenzar la nueva era|Begin the new age"), _done, "", "Primary"))
func _pick(k: String) -> void: var s := G.sim; s.H().legacies.append(k); s.chapters[-1]["legacy"] = k; s.recalc(); _next()
func _next() -> void:
	if n >= 10: _done()
	else: step = 1; Audio.play("fanfare"); fill()
func _done() -> void: Audio.music("era%d" % G.sim.era); G.save("auto"); close()
