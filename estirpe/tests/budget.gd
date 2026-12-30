extends Node
## Presupuesto grafico: memoria de video, triangulos y llamadas de dibujo de cada escena pesada.
## args: calidad(0-3) partida escena(ciudad|mapa|batalla) [era]   Con una ventana pequena (--resolution 640x360) corrige el nivel de detalle para contar como a 1920x1080.
func _ready() -> void:
	var a := OS.get_cmdline_user_args(); G.preset(int(a[0])); G.settings.dyn = false; G.apply_settings(); HumanView.still = true; Portrait.fake = true; RenderingServer.render_loop_enabled = false; get_viewport().scaling_3d_scale = 1.0; get_viewport().mesh_lod_threshold *= get_window().size.x / 1920.0; print("umbral de detalle ", get_viewport().mesh_lod_threshold)
	var m := Main.new(); add_child(m)
	while m.screen == null: await get_tree().process_frame
	G.load_game(a[1]); await m.go("game"); var g: Game = m.screen
	for i in 4: await get_tree().process_frame
	print("cargada ", Time.get_ticks_msec())
	if a[2] == "ciudad": g.enter_city(G.sim.R().capital)
	if a[2] == "batalla":
		var s := G.sim; var e: Realm = s.alive_realms().filter(func(r): return not r.player and r.provs.size() > 2)[0]; var x := s.war.new_army(s.pr, e.capital); x.units = {inf=6.0, rng=3.0, cav=4.0}; var y := s.war.new_army(e.id, e.capital); y.units = {inf=7.0, rng=3.0, cav=2.0}; g.open("battle", s.war.make_battle(x, y))
	print("abierta ", Time.get_ticks_msec())
	for i in 10: await get_tree().process_frame
	print("lista ", Time.get_ticks_msec()); get_viewport().disable_3d = a[2] == "batalla"; RenderingServer.render_loop_enabled = true; for i in 2: await RenderingServer.frame_post_draw
	var V := RenderingServer; var vp: RID = g.win.vp.get_viewport_rid() if a[2] == "batalla" else get_viewport().get_viewport_rid(); var f := func(t, k): return V.viewport_get_render_info(vp, t, k)
	print("PRESUPUESTO %s calidad %s %s: video %d MB (texturas %d, mallas %d) · visible %.2f M tris, %d llamadas · sombras %.2f M tris, %d llamadas · RAM %d MB" % [a[1], a[0], a[2], V.get_rendering_info(V.RENDERING_INFO_VIDEO_MEM_USED) / 1048576, V.get_rendering_info(V.RENDERING_INFO_TEXTURE_MEM_USED) / 1048576, V.get_rendering_info(V.RENDERING_INFO_BUFFER_MEM_USED) / 1048576, f.call(V.VIEWPORT_RENDER_INFO_TYPE_VISIBLE, V.VIEWPORT_RENDER_INFO_PRIMITIVES_IN_FRAME) / 1e6, f.call(V.VIEWPORT_RENDER_INFO_TYPE_VISIBLE, V.VIEWPORT_RENDER_INFO_DRAW_CALLS_IN_FRAME), f.call(V.VIEWPORT_RENDER_INFO_TYPE_SHADOW, V.VIEWPORT_RENDER_INFO_PRIMITIVES_IN_FRAME) / 1e6, f.call(V.VIEWPORT_RENDER_INFO_TYPE_SHADOW, V.VIEWPORT_RENDER_INFO_DRAW_CALLS_IN_FRAME), OS.get_static_memory_usage() / 1048576])
	if OS.has_environment("OUT"): get_viewport().get_texture().get_image().save_png(OS.get_environment("OUT"))
	get_tree().quit()
