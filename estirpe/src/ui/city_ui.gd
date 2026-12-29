class_name CityUi
extends Control
## Mandos de la ciudad: catalogo de edificios y ficha del edificio elegido.
var game: Game
var list: VBoxContainer
var info: PanelContainer
var hd: VBoxContainer
var sky: Label
func _process(_d: float) -> void:
	if sky and game.city and game.city.stage: sky.text = game.city.stage.label()
func _ready() -> void:
	Ui.full(self); mouse_filter = Control.MOUSE_FILTER_IGNORE; var l := Frame.new(); l.position = Vector2(14, 104); l.anchor_bottom = 1; l.offset_bottom = -14; l.offset_right = 444; l.custom_minimum_size.x = 430; add_child(l); var v := Ui.v(8); l.add_child(v); hd = Ui.v(6); v.add_child(hd); list = Ui.v(6); v.add_child(Ui.scroll(list))
	info = Ui.panel(); info.set_anchors_preset(Control.PRESET_BOTTOM_RIGHT); info.grow_horizontal = Control.GROW_DIRECTION_BEGIN; info.grow_vertical = Control.GROW_DIRECTION_BEGIN; info.offset_right = -16; info.offset_bottom = -16; info.custom_minimum_size.x = 420; add_child(info)
	game.city.picked.connect(func(_i): _info()); game.city.placed.connect(func(): fill(); game.refresh()); fill()
func fill() -> void:
	var s := G.sim; var p := s.provs[game.city.pid]; Ui.clear(hd); Ui.clear(list); var h := Ui.h(8); hd.add_child(h)
	var e := LineEdit.new(); e.text = p.name() if p.city == "" else p.city; e.max_length = 22; e.tooltip_text = T.s("Pulsa para dar otro nombre a la ciudad|Click to rename the city"); Ui.grow(e); e.text_submitted.connect(func(t): p.city = t.strip_edges(); e.release_focus()); e.focus_exited.connect(func(): p.city = e.text.strip_edges()); h.add_child(e); h.add_child(Ui.btn(T.s("Volver al mapa|Back to map"), game._drop_city, "world"))
	var f := Ui.flow(14); hd.add_child(f); f.add_child(Ui.chip("village", T.num(p.pop) + " / " + T.num(s.cap(p)), T.s("Población / máximo|Population / maximum"))); f.add_child(Ui.chip("three-friends", "%d / %d" % [s.used_slots(p), s.slots(p)], T.s("Edificios atendidos / manos disponibles. Las viviendas y murallas no cuentan.|Staffed buildings / available hands. Housing and walls do not count."))); f.add_child(Ui.chip("sprout", "%d" % int(p.dev), T.s("Desarrollo|Development")))
	var old := s.old_blds(p).size(); var uh := Ui.h(8); hd.add_child(uh)
	if old:
		var ub := Ui.btn(T.f("Modernizar todo (%d)|Upgrade all (%d)", [old]), _upgrade_all, "upgrade", "Primary", T.s("Coste total: |Total cost: ") + Ui.cost_tip(s.upgrade_all_cost(p)) + "\n" + T.s("Si no alcanza, se modernizan primero los más antiguos.|If you cannot afford it all, the oldest go first.")); Ui.grow(ub); uh.add_child(ub)
	if s.era > 1:
		var ab := Ui.btn(T.s("Automático: |Automatic: ") + (T.s("sí|on") if s.auto_up() else T.s("no|off")), func(): s.flags["auto_up"] = not s.auto_up(); fill(), "check-mark" if s.auto_up() else "circle", "", T.s("Cada año se modernizan solos algunos edificios de todo el reino, sin gastar nunca más de la mitad de tus reservas.|Every year a few buildings across the realm upgrade on their own, never spending more than half your stores.")); uh.add_child(ab)
	sky = Ui.lab("", 16, Ui.DIM); hd.add_child(sky); hd.add_child(HSeparator.new())
	for l in DB.LINE_ORDER:
		var L: Dictionary = DB.LINES[l]
		if s.era < L.from: continue
		var why := s.why_not_build(p, l); var b := Button.new(); b.disabled = why != ""; b.custom_minimum_size.y = 78; b.mouse_default_cursor_shape = Control.CURSOR_POINTING_HAND; b.tooltip_text = T.s(L.d) + ("\n" + why if why else "\n" + T.s("Mantén Mayús para seguir colocando.|Hold Shift to keep placing.")); var bh := Ui.h(10); Ui.full(bh); bh.offset_left = 10; bh.offset_right = -10; bh.mouse_filter = Control.MOUSE_FILTER_IGNORE; b.add_child(bh)
		bh.add_child(Ui.ico(L.icon, 40, Color("ecd9a8") if why == "" else Ui.DIM)); var bv := Ui.v(2); bv.alignment = BoxContainer.ALIGNMENT_CENTER; Ui.grow(bv); bh.add_child(bv); var n := p.count(l); bv.add_child(Ui.lab(T.s(L.n[s.era]) + ("  ×%d" % n if n else ""), 19, Ui.TEXT if why == "" else Ui.DIM)); bv.add_child(Ui.cost(s.build_cost(p, l), s))
		for q in bh.find_children("*", "Control", true, false): q.mouse_filter = Control.MOUSE_FILTER_IGNORE
		b.pressed.connect(func(): Audio.play("click"); game.city.start_place(l)); list.add_child(b)
	_info()
func _info() -> void:
	var s := G.sim; var c := game.city; var p := s.provs[c.pid]; Ui.clear(info); info.visible = c.sel >= 0 and c.sel < p.blds.size()
	if not info.visible: return
	var i := c.sel; var b: Dictionary = p.blds[i]; var L: Dictionary = DB.LINES[b.l]; var v := Ui.v(8); info.add_child(v); var h := Ui.h(10); v.add_child(h); h.add_child(Ui.ico(L.icon, 34, Ui.GOLD)); h.add_child(Ui.grow(Ui.head(T.s(L.n[b.e]), 22))); h.add_child(Ui.ibtn("cancel", func(): c.sel = -1; _info(), "", 34, "Ghost")); v.add_child(Ui.para(T.s(L.d), 18, Ui.DIM)); v.add_child(Ui.lab(T.s("Época: |Age: ") + T.s(DB.ERAS[b.e].n), 17, Ui.DIM))
	if b.e < s.era and b.l != "wonder": var u := Ui.btn(T.s("Modernizar a |Upgrade to ") + T.s(L.n[s.era]), _upgrade.bind(p.id, i), "upgrade", "Primary"); u.disabled = not s.can_pay(s.upgrade_cost(p, i)); v.add_child(u); v.add_child(Ui.cost(s.upgrade_cost(p, i), s))
	var bh := Ui.h(8); v.add_child(bh); bh.add_child(Ui.btn(T.s("Mover|Move"), func(): c.start_move(i))); bh.add_child(Ui.ibtn("clockwise-rotation", func(): b.r = (int(b.r) + 1) % 4; c.refresh(), T.s("Girar|Rotate"), 42)); bh.add_child(Ui.spring()); bh.add_child(Ui.btn(T.s("Derribar|Demolish"), func(): s.demolish(p.id, i); c.sel = -1; c.refresh(); fill(), "", "Danger"))
func _upgrade(p: int, i: int) -> void:
	if G.sim.upgrade(p, i): Audio.play("build"); game.city.refresh(); fill()
func _upgrade_all() -> void:
	var n := G.sim.upgrade_all(game.city.pid)
	if n: Audio.play("build"); game.city.refresh(); fill(); game.refresh()
	else: Audio.play("no")
