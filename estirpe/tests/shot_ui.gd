extends Node
## Recorre pantallas y guarda capturas. args: carpeta paso paso ...   paso = nombre[:arg][:arg]
var dir := ""
var m: Main
func _ready() -> void:
	var a := OS.get_cmdline_user_args(); dir = a[0]; G.settings.hints = false; G.settings.fullscreen = false
	HumanView.still = true
	if OS.has_environment("Q"): G.preset(int(OS.get_environment("Q"))); G.apply_settings()
	get_viewport().disable_3d = true
	m = Main.new(); add_child(m)
	while m.screen == null: await get_tree().process_frame
	for i in range(1, a.size()):
		var p := a[i].split(":"); await step(p)
	get_tree().quit()
func frames(n: int) -> void: for i in n: await get_tree().process_frame
func shot(n: String, three := false) -> void:
	for i in 200:
		await get_tree().process_frame
		if Portrait.queue.is_empty() and Portrait.studio.cur.all(func(c): return c.is_empty()) and i > 4 and m.fade.modulate.a < .01: break
	if three: get_viewport().disable_3d = false; await frames(1)
	await RenderingServer.frame_post_draw
	get_viewport().get_texture().get_image().save_png("%s/%s.png" % [dir, n]); get_viewport().disable_3d = true; print("captura ", n)
func step(p: PackedStringArray) -> void:
	match p[0]:
		"go": m.go(p[1]); await frames(3); while m.fade.modulate.a > .01 or m.screen == null: await get_tree().process_frame
		"lang": G.set_lang(int(p[1])); await frames(30)
		"load": G.load_game(p[1]); await step(["go", "game"])
		"shot": await shot(p[1], p.size() > 2)
		"tab": m.screen.tab = int(p[1]); m.screen._show(); await frames(2)
		"sect": m.screen.sect = int(p[1]); m.screen._show(); await frames(2)
		"open": m.screen.open(p[1]) if p.size() < 3 else m.screen.open(p[1], int(p[2])); await frames(6)
		"call": m.screen.callv(p[1], Array(p.slice(2)).map(func(x): return int(x) if x.is_valid_int() else x)); await frames(6)
		"win": var w = m.screen.win; w.callv(p[1], Array(p.slice(2)).map(func(x): return int(x) if x.is_valid_int() else x)); await frames(6)
		"sel": m.screen._on_prov(int(p[1]), false); await frames(4)
		"city": m.screen.enter_city(m.screen.s.R().capital if p.size() < 2 else int(p[1])); await frames(8)
		"hour": var sg: Stage = m.screen.city.stage; sg.hour = float(p[1]); sg.speed = 0; sg.weather = 0 if p.size() < 3 else int(p[2]); sg.w_t = 9999; sg.season = 1.0 if p.size() < 4 else float(p[3]); sg.cover = [.30, .72, .88, 1.0, .85, .55][sg.weather]; sg.rain = [0, 0, .7, 1.0, 0, 0][sg.weather]; sg.snow = 1.0 if sg.weather == 4 else 0.0; sg.mist = 0.0
		"cam": var ct: City = m.screen.city; ct.tdist = float(p[1]); ct.dist = ct.tdist; ct.yaw = float(p[2]); await frames(4)
		"rtab": m.screen.win.tab = int(p[1]); m.screen.win.draft = {}; m.screen.win.fill(); await frames(6)
		"battle":
			var s: Sim = G.sim; var e: Realm = s.alive_realms().filter(func(r): return not r.player and r.provs.size() > 2)[0]; var at: int = int(p[1]) if p.size() > 1 else e.capital; if p.size() > 1 and s.provs[at].owner != s.pr and s.provs[at].owner: e = s.realms[s.provs[at].owner]
			var a := s.war.new_army(s.pr, at); a.units = {inf=6.0, rng=3.0, cav=4.0}; var b := s.war.new_army(e.id, at); b.units = {inf=7.0, rng=3.0, cav=2.0}
			m.screen.open("battle", s.war.make_battle(a, b)); await frames(8)
		"event": G.sim.queue.append({id="x", icon="campfire", title="La noche larga|The long night", text="Tres días sin caza. Los mayores piden volver al valle; los jóvenes miran las montañas.|Three days without game. The elders ask to return to the valley; the young look at the mountains.", who=G.sim.me, opts=[{t="Volver al valle|Return to the valley", e={food=30, stab=2}}, {t="Cruzar las montañas|Cross the mountains", e={prestige=10, p=.6, win={rp=20}, lose={food=-20}, wt="Al otro lado había ciervos y agua clara.|On the other side there were deer and clear water.", lt="La nieve se cobró su precio.|The snow took its toll."}}], c={}}); m.screen.open("event", G.sim.queue[-1]); await frames(6)
		"succ": m.screen.open("succession", [0, G.sim.me]); await frames(6)
		"end": m.go("end", p[1]); await frames(3); while m.fade.modulate.a > .01: await get_tree().process_frame
		"wedme":
			for q in G.sim.people.values(): if q.alive() and q.house == G.sim.ph and q.spouse == 0 and q.age(G.sim.year) >= 18 and q.age(G.sim.year) < 45: m.screen.open("wed", q.id); break
			await frames(8)
		"war":
			var e2: Realm = G.sim.alive_realms().filter(func(r): return not r.player and r.provs.size() > 1 and G.sim.dip.at_war(G.sim.pr, r.id) == null)[int(p[1])]; m.screen.open("declare", e2.id); await frames(8)
		"peaceany":
			for w in G.sim.wars.values(): if w.ended == 0 and w.side(G.sim.pr) != 0: m.screen.open("peace", w.id); break
			await frames(8)
		"fire": for i in int(p[1]): G.sim.tick(); G.sim.queue.clear()
		"round":   # juega rondas de la batalla abierta con la interfaz
			for i in int(p[1]): if m.screen.win and not m.screen.win.bt.over: m.screen.win._round(["charge", "flank", "hold"][i % 3]); await get_tree().create_timer(2.6).timeout
		"ach": m.screen.win.add_child(AchBox.new()); await frames(6)
		"figs": for i in 3: G.sim.court.arrive()
		"savebox": m.screen.win.add_child(SaveBox.new(m.screen)); await frames(6)
		"settings": m.screen.win.add_child(SettingsBox.new()); await frames(6)
		"place":   # coloca un edificio con el raton
			var c: City = m.screen.city; c.start_place(p[1]); var done := false
			for y in range(250, 800, 40):
				for x in range(520, 1400, 40):
					if done: break
					var n0: int = G.sim.provs[c.pid].blds.size(); c.hover_at(Vector2(x, y)); if G.sim.fits(G.sim.provs[c.pid], p[1], c.cell.x, c.cell.y, -1): c._place(); done = G.sim.provs[c.pid].blds.size() > n0
			print("colocado ", p[1], " ", done); await frames(40)
		"look": m.screen.map.look(G.sim.R().capital if p[1] == "cap" else int(p[1]), float(p[2])); await get_tree().create_timer(1.6).timeout
		"colonies": for q in p.slice(1): G.sim.cosmos.own[q] = {y=G.sim.year - 40, dev=2}
		"node": m.screen.win.sel = p[1]; m.screen.win.fill(); await frames(6)
		"cave":
			var r0 := G.sim.R(); var c0: int = G.sim.band.pid if G.sim.nomad() else r0.capital; G.sim.provs[c0].cave = 2; m.screen.open("cave", c0); await frames(8)
		"allknown":
			for t in DB.techs_of(G.sim.era): if not G.sim.R().techs.has(t[0]): G.sim.learn(t[0])
			G.sim.R().res.rp = 1e7
		"scroll":   # baja hasta el final la ventana abierta
			for q in m.screen.win.find_children("*", "ScrollContainer", true, false): q.scroll_vertical = 99999
			await frames(4)
		"upall":
			var old: Dictionary = G.sim.R().res.duplicate()
			for q in G.sim.R().res: G.sim.R().res[q] = 1e9
			print("modernizados ", G.sim.upgrade_all(m.screen.city.pid)); G.sim.R().res = old; m.screen.city.refresh(); m.screen.cityui.fill(); await frames(6)
		"mode": m.screen.map.mode = p[1]; m.screen.map.dirty = true; m.screen._mode_sel(); await frames(4)
		"quake":   # calamidad en la capital
			var c := G.sim.provs[G.sim.R().capital]; G.sim.calam.strike(p[1], c); G.sim.calam.last[-1].f = G.sim.calam.last[-1].f; await frames(3)
		"relics": for k in CourtDB.RELICS: if G.sim.court.relics.size() < 12: G.sim.court.add_relic(k, "Karun", "Hallada en una cueva.|Found in a cave.")
		"wait": await get_tree().create_timer(float(p[1])).timeout
