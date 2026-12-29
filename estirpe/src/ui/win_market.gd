class_name WinMarket
extends Box
var game: Game
var amt := 10
func _ready() -> void: setup(T.s("Comercio|Trade"), Vector2(1360, 860), "trade"); fill()
func fill() -> void:
	var s := G.sim; var r := s.R(); Ui.clear(body); var cur := "goods" if s.barter() else "money"; var unit := int(maxf(1, roundf(s.es()))); var h := Ui.h(24); body.add_child(h); var l := Ui.v(8); Ui.grow(l, 1.25); h.add_child(l); var hh := Ui.h(8); l.add_child(hh); hh.add_child(Ui.head(T.s("El mercado|The market"), 22)); hh.add_child(Ui.spring()); hh.add_child(Ui.lab(T.s("Lote:|Batch:"), 17, Ui.DIM))
	for a in [10, 50, 200]: hh.add_child(Ui.btn(T.num(a * unit), func(): amt = a; fill(), "", "Primary" if amt == a else "Tab"))
	l.add_child(Ui.para(T.s("Todavía no hay moneda: las mercancías hacen de precio.|There is no currency yet: goods act as the price.") if s.barter() else T.f("Se paga en %s.|Paid in %s.", [T.s(r.coin.n).to_lower()]), 17, Ui.DIM)); var q := float(amt * unit)
	for k in ["food","wood","stone","metal","goods","energy"]:
		if k == cur or (k == "energy" and s.era < 7) or (k == "metal" and s.era < 2): continue
		var c := Ui.h(12); l.add_child(Ui.card(c)); c.add_child(Ui.ico(DB.RES[k].icon, 34, Color(DB.RES[k].col).lightened(.3))); var v := Ui.v(0); Ui.grow(v); c.add_child(v); v.add_child(Ui.lab(T.s(DB.RES[k].n), 20, Ui.TEXT, "bold")); v.add_child(Ui.lab(T.f("Tienes %s|You have %s", [T.num(r.res.get(k, 0.0))]), 16, Ui.DIM)); var p: float = s.prices[k]; c.add_child(Ui.chip("upgrade" if p > 1.08 else ("falling" if p < .92 else "scales"), "%d %%" % int(p * 100), T.s("Precio respecto a lo habitual|Price compared with the usual"), Ui.BAD if p > 1.2 else (Ui.GOOD if p < .85 else Ui.TEXT)))
		for buy in [true, false]: var pr := s.dip.market(k, q, buy); var b := Ui.btn(T.f("Comprar · %s|Buy · %s" if buy else "Vender · %s|Sell · %s", [T.num(pr)]), _trade.bind(k, q, buy), "", "Primary" if buy else ""); b.disabled = r.res.get(cur, 0.0) < pr if buy else r.res.get(k, 0.0) < q; b.custom_minimum_size.x = 150; c.add_child(b)
	if r.debt > 0: var dh := Ui.h(12); l.add_child(Ui.card(dh, "Inset")); dh.add_child(Ui.grow(Ui.lab(T.f("Deuda: %s (6 %% de interés al año)|Debt: %s (6%% yearly interest)", [T.num(r.debt)]), 19, Ui.BAD))); var pb := Ui.btn(T.s("Pagar lo que pueda|Pay what I can"), func(): var x := minf(r.debt, r.res.money); r.debt = int(r.debt - x); r.res.money -= x; fill()); dh.add_child(pb)
	var rv := Ui.v(8); Ui.grow(rv); h.add_child(rv); rv.add_child(Ui.head(T.f("Rutas comerciales: %d de %d|Trade routes: %d of %d", [r.routes.size(), s.dip.max_routes()]), 22))
	for rt in r.routes:
		var o: Realm = s.realms.get(rt.r)
		if o == null: continue
		var c := Ui.h(10); rv.add_child(Ui.card(c)); c.add_child(FlagView.make(o.flag, Vector2(48, 32))); var v := Ui.v(0); Ui.grow(v); c.add_child(v); v.add_child(Ui.lab(o.title(), 18)); v.add_child(Ui.chip(DB.GOODS[rt.g].icon, T.s(DB.GOODS[rt.g].n) + T.f(" · desde %d| · since %d", [rt.since]), "", Ui.DIM, 18)); c.add_child(Ui.lab(T.signed(s.dip.route_income(rt)), 20, Ui.GOOD, "bold")); c.add_child(Ui.ibtn("cancel", func(): r.routes.erase(rt); s.map_changed.emit(); fill(), T.s("Cerrar la ruta|Close the route"), 34, "Ghost"))
	if r.routes.is_empty(): rv.add_child(Ui.para(T.s("Abre rutas desde la ventana de Casas. Cuanto más lejano y raro el género, más deja; y comerciar crea buena memoria.|Open routes from the Houses window. The farther and rarer the goods, the more they earn; and trade builds good memories."), 18, Ui.DIM))
	rv.add_child(Ui.btn(T.s("Buscar socios|Find partners"), func(): game.open("houses"), "shaking-hands")); rv.add_child(HSeparator.new()); rv.add_child(Ui.head(T.s("Lo que dan tus tierras|What your lands yield"), 20)); var gc := {}; var f := Ui.flow(10); rv.add_child(f)
	for p in r.provs: for g in [s.provs[p].good, s.provs[p].good2]: if g: gc[g] = gc.get(g, 0) + 1
	for g in gc: f.add_child(Ui.chip(DB.GOODS[g].icon, "%s ×%d" % [T.s(DB.GOODS[g].n), gc[g]]))
	if s.era >= 6: rv.add_child(Ui.btn(T.s("Ir a la bolsa|Go to the exchange"), func(): game.open("stock"), "chart", "Primary"))
func _trade(k: String, q: float, buy: bool) -> void: Audio.play("coins" if G.sim.dip.market_trade(k, q, buy) else "no"); fill()
