class_name WinEvent
extends Box
## Suceso con retrato, texto y opciones.
var game: Game
var ev: Dictionary
func _init(e: Dictionary) -> void: ev = e
func _ready() -> void:
	esc = false; var s := G.sim; setup(ev.title if not ev.title.contains("|") else T.s(ev.title), Vector2(940, 0), ev.icon, false); headbox.get_child(headbox.get_child_count() - 1).queue_free(); Audio.play("event"); var h := Ui.h(20); body.add_child(h); var w: Person = s.people.get(ev.get("who", 0)); if w: h.add_child(Ui.card(Portrait.of(s, w, Vector2(170, 212)), "Inset"))
	else: h.add_child(Ui.ico(ev.icon, 130, Ui.GOLD))
	h.add_child(Ui.para(T.s(ev.text), 22, Ui.TEXT, 0, "book")); body.add_child(Ui.gap(4))
	for i in ev.opts.size():
		var o: Dictionary = ev.opts[i]; var tip := s.ev.tip(o.e); var b := Ui.btn("", _pick.bind(i)); var ok := s.ev.can_choose(o); b.disabled = not ok; var v := Ui.v(0); v.mouse_filter = Control.MOUSE_FILTER_IGNORE; v.alignment = BoxContainer.ALIGNMENT_CENTER; Ui.full(v); v.offset_left = 18; v.offset_right = -18; v.add_child(Ui.lab(T.s(o.t), 21, Ui.TEXT if ok else Ui.DIM, "bold")); if tip: v.add_child(Ui.lab(tip, 16, Ui.INFO))
		b.custom_minimum_size.y = 66 if tip else 50; b.add_child(v); body.add_child(b)
func _pick(i: int) -> void:
	var s := G.sim; var r := s.ev.choose(ev, i); Platform.check(s)
	if r.t == "": close(); return
	Ui.clear(body); body.add_child(Ui.center(Ui.para(r.t, 23, Ui.TEXT, 0, "book"))); if r.fx.size(): body.add_child(Ui.center(Ui.lab("   ".join(r.fx.map(func(x): return str(x) if not str(x).contains("|") else T.s(str(x)))), 18, Ui.INFO)))
	var b := Ui.btn(T.s("Continuar|Continue"), close, "", "Primary"); b.custom_minimum_size = Vector2(240, 50); b.size_flags_horizontal = Control.SIZE_SHRINK_CENTER; body.add_child(b); frame.reset_size.call_deferred(); b.grab_focus()
