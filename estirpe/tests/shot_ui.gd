extends Node
## Recorre pantallas y guarda capturas. args: carpeta paso paso ...   paso = nombre[:arg][:arg]
var dir := ""
var m: Main
func _ready() -> void:
	var a := OS.get_cmdline_user_args(); dir = a[0]; G.settings.hints = false; G.settings.fullscreen = false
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
		if Portrait.queue.is_empty() and Portrait.studio.cur.is_empty() and i > 4 and m.fade.modulate.a < .01: break
	if three: get_viewport().disable_3d = false; await frames(4)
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
		"city": m.screen.enter_city(m.screen.s.R().capital); await frames(8)
		"rtab": m.screen.win.tab = int(p[1]); m.screen.win.draft = {}; m.screen.win.fill(); await frames(6)
		"battle":
			var s: Sim = G.sim; var e: Realm = s.alive_realms().filter(func(r): return not r.player and r.provs.size() > 2)[0]; var a := s.war.new_army(s.pr, e.capital); a.units = {inf=6.0, rng=3.0, cav=4.0}; var b := s.war.new_army(e.id, e.capital); b.units = {inf=7.0, rng=3.0, cav=2.0}
			m.screen.open("battle", s.war.make_battle(a, b)); await frames(8)
		"event": G.sim.queue.append({id="x", icon="campfire", title="La noche larga|The long night", text="Tres días sin caza. Los mayores piden volver al valle; los jóvenes miran las montañas.|Three days without game. The elders ask to return to the valley; the young look at the mountains.", who=G.sim.me, opts=[{t="Volver al valle|Return to the valley", e={food=30, stab=2}}, {t="Cruzar las montañas|Cross the mountains", e={prestige=10, p=.6, win={rp=20}, lose={food=-20}, wt="Al otro lado había ciervos y agua clara.|On the other side there were deer and clear water.", lt="La nieve se cobró su precio.|The snow took its toll."}}], c={}}); m.screen.open("event", G.sim.queue[-1]); await frames(6)
		"succ": m.screen.open("succession", [0, G.sim.me]); await frames(6)
		"end": m.go("end", p[1]); await frames(3); while m.fade.modulate.a > .01: await get_tree().process_frame
		"wait": await get_tree().create_timer(float(p[1])).timeout
