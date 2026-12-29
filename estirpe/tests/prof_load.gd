extends Node
## mide cuanto tarda cada paso de abrir la partida (ms de reloj). args: partida
func _ready() -> void:
	RenderingServer.render_loop_enabled = false; get_viewport().disable_3d = true; Portrait.fake = true; HumanView.still = true; var t := Time.get_ticks_msec(); print("arranque ", t); var m := Main.new(); add_child(m)
	while m.screen == null: await get_tree().process_frame
	t = _p("menu", t); G.load_game(OS.get_cmdline_user_args()[0]); t = _p("leer partida", t); await m.go("game"); t = _p("entrar", t)
	for i in 3: await get_tree().process_frame
	t = _p("3 fotogramas", t); var g: Game = m.screen
	for w in ["family", "realm", "court", "faith", "deeds", "tech", "teams", "army", "houses", "market", "book"]:
		g.open(w); t = _p(w + " abrir", t); await get_tree().process_frame; await get_tree().process_frame; t = _p(w + " fotogramas", t); if g.win: g.win.close()
	g.enter_city(G.sim.R().capital); t = _p("ciudad", t); await get_tree().process_frame; await get_tree().process_frame; t = _p("ciudad fotogramas", t); get_tree().quit()
func _p(k: String, t: int) -> int: var n := Time.get_ticks_msec(); print("%6d  %s" % [n - t, k]); return n
