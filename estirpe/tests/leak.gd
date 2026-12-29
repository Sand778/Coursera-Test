extends Node
## Carga partidas y abre pantallas muchas veces y vigila que no crezcan los objetos ni la memoria. args: vueltas
func _ready() -> void:
	RenderingServer.render_loop_enabled = false; get_viewport().disable_3d = true; G.settings.hints = false
	var n := int(OS.get_cmdline_user_args()[0]); var m := Main.new(); add_child(m)
	while m.screen == null: await get_tree().process_frame
	for i in n:
		G.load_game(["t3600", "t6500"][i % 2]); m.go("game"); await _settle(m)
		for w in ["family", "realm", "tech", "market", "army", "houses", "book"]:
			m.screen.open(w); await _f(4)
			if m.screen.win: m.screen.win.close(); await _f(4)
		m.screen.enter_city(G.sim.R().capital); await _f(6); m.screen._drop_city(); await _f(4)
		for k in 15: G.sim.tick(); G.sim.queue.clear()
		m.go("menu"); await _settle(m); G.drop(); await _f(6)
		print("vuelta %d  objetos %d  nodos %d  huerfanos %d  recursos %d  memoria %.0f MB" % [i + 1, Performance.get_monitor(Performance.OBJECT_COUNT), Performance.get_monitor(Performance.OBJECT_NODE_COUNT), Performance.get_monitor(Performance.OBJECT_ORPHAN_NODE_COUNT), Performance.get_monitor(Performance.OBJECT_RESOURCE_COUNT), Performance.get_monitor(Performance.MEMORY_STATIC) / 1048576.0])
	get_tree().quit()
func _f(n: int) -> void: for i in n: await get_tree().process_frame
func _settle(m: Main) -> void:
	await _f(4)
	while m.fade.modulate.a > .01 or m.screen == null: await get_tree().process_frame
