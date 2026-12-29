class_name WinTeams
extends Box
## Equipos de trabajo: caceria, siembra, tala... con jefe, nombre y reparto de brazos.
var game: Game
var tot: Label
var outs := {}
func _ready() -> void: setup(T.s("Equipos de trabajo|Work teams"), Vector2(1240, 860), "three-friends"); fill(); closed.connect(func(): G.sim.income())
func total() -> int:
	var n := 0
	for t in G.sim.R().teams: n += int(t.share)
	return n
func fill() -> void:
	var s := G.sim; var r := s.R(); Ui.clear(body); outs.clear(); var h := Ui.h(12); body.add_child(h); tot = Ui.lab("", 21, Ui.GOLD, "bold"); h.add_child(tot); h.add_child(Ui.para(T.s("Reparte a tu gente. Un jefe con talento hace rendir más al equipo.|Split your people. A gifted leader makes the team produce more."), 18, Ui.DIM))
	for t in r.teams:
		var D: Dictionary = DB.TEAMS[t.k]; var c := Ui.h(14); body.add_child(Ui.card(c)); c.add_child(Ui.ico(D.icon, 46, Color("ecd9a8"))); var v := Ui.v(4); Ui.grow(v); c.add_child(v); var nh := Ui.h(10); v.add_child(nh)
		var e := LineEdit.new(); e.text = t.name if t.name else T.s(D.n); e.max_length = 24; e.custom_minimum_size.x = 260; e.text_changed.connect(func(x): t.name = x.strip_edges()); nh.add_child(e); nh.add_child(Ui.para(T.s(D.d), 17, Ui.DIM))
		var sh := Ui.h(12); v.add_child(sh); var pl := Ui.lab("%d %%" % int(t.share), 20, Ui.TEXT, "bold"); pl.custom_minimum_size.x = 64; sh.add_child(pl); var sl := Ui.slider(t.share, func(x): pass, 0, 100, 5); sh.add_child(sl); sl.value_changed.connect(_share.bind(t, pl, sl)); var o := Ui.h(10); o.custom_minimum_size.x = 260; sh.add_child(o); outs[t.id] = [o, t]
		var ld: Person = s.people.get(t.lead); var lb := MenuButton.new(); lb.flat = false; lb.text = (T.s("Jefe: |Leader: ") + ld.first + " (%d)" % ld.skill(D.sk)) if ld else T.s("Elegir jefe|Choose leader"); lb.custom_minimum_size.x = 210; lb.size_flags_vertical = Control.SIZE_SHRINK_CENTER; c.add_child(lb); lb.about_to_popup.connect(_leaders.bind(lb, t))
		c.add_child(Ui.ibtn("trash-can", func(): r.teams.erase(t); fill(), T.s("Disolver el equipo|Disband the team"), 40, "Ghost"))
	body.add_child(Ui.head(T.s("Formar un equipo nuevo|Form a new team"), 19)); var f := Ui.flow(8); body.add_child(f)
	for k in DB.TEAMS:
		if r.teams.any(func(x): return x.k == k): continue
		var D: Dictionary = DB.TEAMS[k]; var why := ""
		if D.has("tech") and not s.has_tech(r, D.tech): why = T.s("Falta investigar: |Research needed: ") + T.s(DB.tech(D.tech)[2])
		elif D.get("coast", false) and not s.work_province().coastal(): why = T.s("Necesita costa.|Needs a coast.")
		var b := Ui.btn(T.s(D.n), func(): r.teams.append(s.new_team(k, mini(20, 100 - total()))); fill(), D.icon, "", why if why else T.s(D.d)); b.disabled = why != ""; f.add_child(b)
	_upd()
func _share(x: float, t: Dictionary, pl: Label, sl: HSlider) -> void:
	var o := total() - int(t.share); t.share = mini(int(x), 100 - o); if int(x) != t.share: sl.set_value_no_signal(t.share)
	pl.text = "%d %%" % int(t.share); _upd()
func _upd() -> void:
	var s := G.sim; tot.text = T.f("Brazos ocupados: %d %%|Hands at work: %d%%", [total()])
	for k in outs:
		var o: Control = outs[k][0]; Ui.clear(o); var y := s.team_yield(outs[k][1])
		for q in y: o.add_child(Ui.chip(DB.RES[q].icon, T.signed(y[q]), T.s(DB.RES[q].n), Ui.GOOD, 20))
func _leaders(b: MenuButton, t: Dictionary) -> void:
	var s := G.sim; var p := b.get_popup(); p.clear(); var sk: String = DB.TEAMS[t.k].sk; var l := s.family().filter(func(x): return x.age(s.year) >= 14); if s.people.has(s.ME().spouse): l.append(s.people[s.ME().spouse])
	l.sort_custom(func(a, c): return a.skill(sk) > c.skill(sk)); p.add_item(T.s("Nadie|No one"), 0)
	for x in l.slice(0, 16): p.add_item("%s · %s %d" % [x.first, T.s(DB.SKILLS[sk].n), x.skill(sk)], x.id)
	for q in p.id_pressed.get_connections(): p.id_pressed.disconnect(q.callable)
	p.id_pressed.connect(_lead.bind(t))
func _lead(i: int, t: Dictionary) -> void:
	for u in G.sim.R().teams: if u.lead == i: u.lead = 0
	t.lead = i; fill()
