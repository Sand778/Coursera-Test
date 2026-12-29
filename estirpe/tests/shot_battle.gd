extends Node
## args: salida, partida, era, terreno, fase(0 formacion, 1 choque), [giro, altura, distancia]
func _ready() -> void:
	G.settings.quality = int(OS.get_environment("Q")) if OS.has_environment("Q") else 2; G.apply_settings(); var a := OS.get_cmdline_user_args(); var e := int(a[2]); var r := RandomNumberGenerator.new(); r.seed = 4; var sides := []
	for i in 2: var f := Heraldry.random_flag(r); sides.append({uniform=Heraldry.default_uniform(f), cul=["latin", "bantu"][i], flag=f, units={inf=6.0, rng=3.0, cav=3.0, art=2.0 if e > 2 else 0.0, air=2.0 if e > 7 else 0.0}, men=int(OS.get_environment("MEN")) if OS.has_environment("MEN") else 150})
	RenderingServer.render_loop_enabled = false; var t := Time.get_ticks_msec(); var b := Battlefield.new(); add_child(b); b.setup(e, a[3], 42.0, int(OS.get_environment("SEED")) if OS.has_environment("SEED") else 5, sides); print("montar ms ", Time.get_ticks_msec() - t)
	if a.size() > 5: b.yaw = float(a[5]); b.pitch = float(a[6]); b.zoom = float(a[7])
	await get_tree().process_frame
	if int(a[4]) == 1:
		for sd in 2: b.order(sd, ["charge", "hold"][sd]); b.volley(sd)
		for i in 9: b._process(.1); b.dust._process(.1); await get_tree().process_frame
		b.clash(true); for sd in 2: b.kill(sd, 22)
		for i in 10: b._process(.1); b.dust._process(.04); await get_tree().process_frame
		for sd in 2: b.volley(sd)
		for i in 2: b._process(.1); b.smoke._process(.2); await get_tree().process_frame
	t = Time.get_ticks_usec(); for i in 10: b._process(.016)
	print("logica por cuadro us ", (Time.get_ticks_usec() - t) / 10); b.set_process(false); RenderingServer.render_loop_enabled = true
	for i in 1: t = Time.get_ticks_msec(); await RenderingServer.frame_post_draw; print("cuadro ms ", Time.get_ticks_msec() - t)
	var V := RenderingServer; var rid := get_viewport().get_viewport_rid()
	print("tris ", V.viewport_get_render_info(rid, V.VIEWPORT_RENDER_INFO_TYPE_VISIBLE, V.VIEWPORT_RENDER_INFO_PRIMITIVES_IN_FRAME) / 1000, "k + sombra ", V.viewport_get_render_info(rid, V.VIEWPORT_RENDER_INFO_TYPE_SHADOW, V.VIEWPORT_RENDER_INFO_PRIMITIVES_IN_FRAME) / 1000, "k  dibujos ", V.viewport_get_render_info(rid, V.VIEWPORT_RENDER_INFO_TYPE_VISIBLE, V.VIEWPORT_RENDER_INFO_DRAW_CALLS_IN_FRAME))
	get_viewport().get_texture().get_image().save_png(a[0]); get_tree().quit()
