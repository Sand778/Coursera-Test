extends Node
## args: salida, partida, distancia, giro, era|-, hora, tiempo(0-5), estacion(0-4|-1), [clase de terreno o cultura]
func _ready() -> void:
	print("inicio ", Time.get_ticks_msec())
	G.settings.quality = int(OS.get_environment("Q")) if OS.has_environment("Q") else 2; G.apply_settings(); var a := OS.get_cmdline_user_args(); G.load_game(a[1]); var s := G.sim
	var pid := s.R().capital
	for k in a: if k.begins_with("ter:"): for i in s.provs.size(): if s.provs[i] and s.provs[i]._ter == k.substr(4) and (not "sea" in a or s.provs[i].coastal()): pid = i; break
	for k in a: if k.begins_with("cul:"): for i in s.provs.size(): if s.provs[i] and s.provs[i]._cul == k.substr(4) and (not "sea" in a or s.provs[i].coastal()): pid = i; break
	if a.size() > 4 and a[4] != "-":
		var p := s.provs[pid]; p.blds.clear(); p.pop = s.base_cap(p); if a[4] != "0": s.era = int(a[4])
		for l in DB.LINE_ORDER:
			for i in {home=11, hunt=1, farm=3, wood=1, mine=2, craft=2, know=2, faith=1, trade=3, mil=2, wall=4, port=1, gov=1, power=1, space=1, wonder=1}[l]:
				if s.era < DB.LINES[l].from: continue
				var q := s.find_spot(p, l); if q.x >= 0 and (l != "port" or p.coastal()): p.blds.append({l=l, e=s.era, x=q.x, y=q.y, r=0})
	var t0 := Time.get_ticks_msec(); var c := City.new(); add_child(c); c.open(pid); var t1 := Time.get_ticks_msec(); c.tdist = float(a[2]); c.dist = c.tdist; c.yaw = float(a[3])
	if a.size() > 5: c.stage.hour = float(a[5])
	if a.size() > 6: c.stage.weather = int(a[6]); c.stage.w_t = 999; c.stage.cover = [.30, .72, .88, 1.0, .85, .55][c.stage.weather]; c.stage.rain = [0, 0, .7, 1.0, 0, 0][c.stage.weather]; c.stage.wet = c.stage.rain; c.stage.mist = [0.0, .05, .25, .35, .3, 1.0][c.stage.weather]; c.stage.snow = 1.0 if c.stage.weather == 4 else c.stage.snow
	if a.size() > 7 and float(a[7]) >= 0: c.stage.season = float(a[7])
	c.stage.speed = 0; for x in OS.get_environment("FOC").split_floats(",", false).size() / 2: c.tfocus = Vector3(OS.get_environment("FOC").split_floats(",")[0], 0, OS.get_environment("FOC").split_floats(",")[1]); c.focus = c.tfocus
	print("abierta ", t1 - t0, " ms"); RenderingServer.render_loop_enabled = false
	for i in 12: await get_tree().process_frame
	RenderingServer.render_loop_enabled = true
	for i in 3: var tf := Time.get_ticks_msec(); await RenderingServer.frame_post_draw; print("fotograma ", Time.get_ticks_msec() - tf, " ms")
	var V := RenderingServer; var rid := get_viewport().get_viewport_rid()
	print("abrir ", t1 - t0, " ms  ter ", s.provs[pid]._ter, " cul ", s.provs[pid]._cul, " edif ", s.provs[pid].blds.size(), "  tris ", V.viewport_get_render_info(rid, V.VIEWPORT_RENDER_INFO_TYPE_VISIBLE, V.VIEWPORT_RENDER_INFO_PRIMITIVES_IN_FRAME) / 1000, "k + sombra ", V.viewport_get_render_info(rid, V.VIEWPORT_RENDER_INFO_TYPE_SHADOW, V.VIEWPORT_RENDER_INFO_PRIMITIVES_IN_FRAME) / 1000, "k  dibujos ", V.viewport_get_render_info(rid, V.VIEWPORT_RENDER_INFO_TYPE_VISIBLE, V.VIEWPORT_RENDER_INFO_DRAW_CALLS_IN_FRAME), " + ", V.viewport_get_render_info(rid, V.VIEWPORT_RENDER_INFO_TYPE_SHADOW, V.VIEWPORT_RENDER_INFO_DRAW_CALLS_IN_FRAME), "  vram ", V.get_rendering_info(V.RENDERING_INFO_VIDEO_MEM_USED) >> 20, " MB")
	get_viewport().get_texture().get_image().save_png(a[0]); get_tree().quit()
