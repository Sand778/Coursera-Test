extends Node
## Mide cuanto tarda en construirse cada ventana y cada tick. args: partida
func _ready() -> void:
	RenderingServer.render_loop_enabled = false; get_viewport().disable_3d = true
	var m := Main.new(); add_child(m)
	while m.screen == null or m.fade.modulate.a > .01: await get_tree().process_frame
	var slot := OS.get_cmdline_user_args()[0]; var t := Time.get_ticks_usec(); G.load_game(slot); print("cargar %.0f ms" % ((Time.get_ticks_usec() - t) / 1000.0)); await m.go("game"); print("pantalla ", m.screen)
	for i in 9: await get_tree().process_frame; print("  fotograma ", Time.get_ticks_msec())
	var g: Game = m.screen; var out := []; g.pending.clear(); if g.win: g.win.close()
	for w in ["family","realm","tech","teams","army","houses","market","stock","book","space","store","menu"]:
		g.held = 0; t = Time.get_ticks_usec(); g.open(w); var a := (Time.get_ticks_usec() - t) / 1000.0; t = Time.get_ticks_usec(); await get_tree().process_frame; await get_tree().process_frame; var b := (Time.get_ticks_usec() - t) / 1000.0
		out.append("%s %.0f+%.0f" % [w, a, b]); print("  ", out[-1])
		if g.win: g.win.close()
		for i in 3: await get_tree().process_frame
	print(slot, " abrir ventana (ms crear+primer fotograma): ", ", ".join(out))
	g.open("realm"); var w: WinRealm = g.win; var rr := []
	for i in 5:
		w.tab = i; w.draft = {}; t = Time.get_ticks_usec(); w.fill(); var a := (Time.get_ticks_usec() - t) / 1000.0; t = Time.get_ticks_usec(); for k in 3: await get_tree().process_frame
		rr.append("tab%d %.0f+%.0f" % [i, a, (Time.get_ticks_usec() - t) / 1000.0])
		var bs := w.body.find_children("*", "BaseButton", true, false).filter(func(b): return not b.disabled and b.text == "" and b.is_visible_in_tree())
		for j in [0, bs.size() / 2, bs.size() - 1]:
			if j < 0 or j >= bs.size() or not is_instance_valid(bs[j]): continue
			t = Time.get_ticks_usec(); bs[j].pressed.emit(); a = (Time.get_ticks_usec() - t) / 1000.0; t = Time.get_ticks_usec(); for k in 3: await get_tree().process_frame
			rr.append(" pulsar%d %.0f+%.0f" % [j, a, (Time.get_ticks_usec() - t) / 1000.0])
	print("reino: ", rr); w.close(); await get_tree().process_frame
	t = Time.get_ticks_usec(); g.refresh(); print("refresh %.1f ms" % ((Time.get_ticks_usec() - t) / 1000.0)); t = Time.get_ticks_usec(); g._on_prov(G.sim.R().capital, false); print("provincia %.1f ms" % ((Time.get_ticks_usec() - t) / 1000.0))
	var mx := 0.0; var tot := 0.0
	for i in 40: t = Time.get_ticks_usec(); G.sim.tick(); var d := (Time.get_ticks_usec() - t) / 1000.0; tot += d; mx = maxf(mx, d); G.sim.queue.clear(); g.pending.clear(); G.sim.war.battle = {}
	print("tick medio %.1f ms, maximo %.1f ms" % [tot / 40, mx]); t = Time.get_ticks_usec(); g.map.dirty = true; g.map._process(.016); print("mapa sucio %.1f ms" % ((Time.get_ticks_usec() - t) / 1000.0))
	t = Time.get_ticks_usec(); g.enter_city(G.sim.R().capital); print("ciudad %.0f ms" % ((Time.get_ticks_usec() - t) / 1000.0)); t = Time.get_ticks_usec(); G.save("bench"); print("guardar %.0f ms" % ((Time.get_ticks_usec() - t) / 1000.0)); G.delete_save("bench"); get_tree().quit()
