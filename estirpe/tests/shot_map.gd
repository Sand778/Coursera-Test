extends Node
## args: salida, anios, zoom, era
func _ready() -> void:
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
	m.refresh(); print("refresh ms ", Time.get_ticks_msec() - t); m.dirty = false
	for i in 4: await get_tree().process_frame
	RenderingServer.render_loop_enabled = true; t = Time.get_ticks_msec()
	for i in 3: await RenderingServer.frame_post_draw
	print("cuadros ms ", Time.get_ticks_msec() - t)
	get_viewport().get_texture().get_image().save_png(a[0]); get_tree().quit()
