extends Node
## args: salida, anios, zoom, era
func _ready() -> void:
	if OS.has_environment("Q"): G.settings.quality = int(OS.get_environment("Q"))
	G.apply_settings(); var a := OS.get_cmdline_user_args(); var r := RandomNumberGenerator.new(); r.seed = 5
	var s: Sim; var t := Time.get_ticks_msec()
	if a[1].begins_with("t"): G.load_game(a[1]); s = G.sim
	else:
		s = Sim.new(); G.sim = s
		s.new_game({seed=5, difficulty=1, first="Aru", female=false, dna=DNA.preset(1), house="Karun", flag=Heraldry.random_flag(r), pid=60, cul="latin"})
	print("sim ms ", Time.get_ticks_msec() - t, " provs ", s.R().provs.size()); t = Time.get_ticks_msec()
	RenderingServer.render_loop_enabled = false
	if a.size() > 3 and int(a[3]): for p in s.provs: if p: p.known = true
	var m := WorldMap.new(); add_child(m); print("mapa ms ", Time.get_ticks_msec() - t); t = Time.get_ticks_msec()
	var pid: int = s.band.pid if s.nomad() else s.R().capital
	m.look(pid, float(a[2])); m.dist = m.tdist; m.focus = m.tfocus; m.select(pid)
	for f in [m._seen, m._labels, m._woods, m._props, m._routes, m.armies]: var t2 := Time.get_ticks_usec(); f.call(); print(f.get_method(), " ", (Time.get_ticks_usec() - t2) / 1000)
	m.refresh(); print("refresh ms ", Time.get_ticks_msec() - t); m.dirty = false
	for i in 4: await get_tree().process_frame
	RenderingServer.render_loop_enabled = true; t = Time.get_ticks_msec()
	for i in 3: t = Time.get_ticks_msec(); await RenderingServer.frame_post_draw; print("cuadro ms ", Time.get_ticks_msec() - t)
	var V := RenderingServer; var rid := get_viewport().get_viewport_rid()
	print("tris ", V.viewport_get_render_info(rid, V.VIEWPORT_RENDER_INFO_TYPE_VISIBLE, V.VIEWPORT_RENDER_INFO_PRIMITIVES_IN_FRAME) / 1000, "k + sombra ", V.viewport_get_render_info(rid, V.VIEWPORT_RENDER_INFO_TYPE_SHADOW, V.VIEWPORT_RENDER_INFO_PRIMITIVES_IN_FRAME) / 1000, "k  dibujos ", V.viewport_get_render_info(rid, V.VIEWPORT_RENDER_INFO_TYPE_VISIBLE, V.VIEWPORT_RENDER_INFO_DRAW_CALLS_IN_FRAME), " + ", V.viewport_get_render_info(rid, V.VIEWPORT_RENDER_INFO_TYPE_SHADOW, V.VIEWPORT_RENDER_INFO_DRAW_CALLS_IN_FRAME), "  vram ", V.get_rendering_info(V.RENDERING_INFO_VIDEO_MEM_USED) >> 20, " MB")
	get_viewport().get_texture().get_image().save_png(a[0]); get_tree().quit()
