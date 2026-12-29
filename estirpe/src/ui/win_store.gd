class_name WinStore
extends Box
## Compra de monedas. Sin azar: siempre se ve la cantidad exacta antes de pagar.
var game: Game
var msg := ""
var good := true
func _ready() -> void:
	setup(T.s("Casa de cambio|Exchange house"), Vector2(1180, 0), "shop", false); Platform.bought.connect(_done); Platform.catalog_ready.connect(fill); fill(); Platform.recover()
func fill() -> void:
	var s := G.sim; Ui.clear(body); var cur := T.s(DB.RES.goods.n) if s.barter() else T.s(s.R().coin.n); body.add_child(Ui.para(T.f("Compra opcional de %s para esta partida. Todo el contenido del juego se consigue jugando.|Optional purchase of %s for this game. All of the game's content can be earned by playing.", [cur.to_lower()]), 20, Ui.DIM))
	if s.barter(): body.add_child(Ui.para(T.s("En esta era aún no existe la moneda: recibirás mercancías para trocar.|Currency does not exist yet in this age: you will receive goods to barter."), 18, Ui.INFO))
	var g := Ui.h(12); body.add_child(g)
	for p in Platform.PACKS:
		var v := Ui.v(8); var c := Ui.card(v); Ui.grow(c); g.add_child(c); var i := Ui.ico(p.icon, 84, Ui.GOLD); i.size_flags_horizontal = Control.SIZE_SHRINK_CENTER; v.add_child(i); v.add_child(Ui.center(Ui.lab(T.s(p.n), 21, Ui.TEXT, "bold"))); v.add_child(Ui.center(Ui.lab("+" + T.num(Platform.pack_amount(p, s)), 28, Ui.GOLD, "title"))); v.add_child(Ui.center(Ui.lab(cur, 17, Ui.DIM))); var b := Ui.btn(Platform.prices.get(p.sku, T.s("Ver precio|See price")), func(): msg = ""; Platform.buy(p); fill(), "", "Primary"); b.disabled = Platform.busy; b.custom_minimum_size.y = 50; v.add_child(b)
	if Platform.busy: body.add_child(Ui.center(Ui.lab(T.s("Esperando la confirmación...|Waiting for confirmation..."), 19, Ui.INFO)))
	if msg: body.add_child(Ui.center(Ui.para(msg, 20, Ui.GOOD if good else Ui.BAD)))
	body.add_child(Ui.center(Ui.lab(T.f("Pago gestionado por %s|Payment handled by %s", [Platform.label()]), 16, Ui.DIM)))
func _done(_p: Dictionary, ok: bool, m: String) -> void:
	good = ok; msg = T.s("Compra completada. El tesoro ya está en tus arcas.|Purchase complete. The treasure is already in your coffers.") if ok else m; Audio.play("coins" if ok else "no"); fill(); if game: game.refresh()
