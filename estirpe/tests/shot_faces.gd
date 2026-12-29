extends Node
func _ready() -> void:
	G.apply_settings(); var t0 := Time.get_ticks_msec()
	Portrait.studio = Portrait.Studio.new(); add_child(Portrait.studio)
	var g := GridContainer.new(); g.columns = 8; g.theme = Ui.theme(); add_child(g)
	var n := int(OS.get_cmdline_user_args()[1]) if OS.get_cmdline_user_args().size() > 1 else 16
	for i in n:
		var p: Dictionary = DNA.PRESETS[i]; g.add_child(Portrait.make(Portrait.params(DNA.preset(i), p.f, [24, 30, 26, 44, 8, 35, 28, 62][i % 8], 1 + i % 10, Heraldry.COLORS[i], Heraldry.COLORS[(i + 7) % 18], [0, 3, 0, 1, 0, 2, 0, 0][i % 8]), Vector2(236, 295) if n > 2 else Vector2(480, 600)))
	print('listo ', Time.get_ticks_msec() - t0)
	while Portrait.queue.size() or Portrait.studio.cur.size(): await get_tree().process_frame
	print("16 retratos ms ", Time.get_ticks_msec() - t0)
	await get_tree().process_frame; await RenderingServer.frame_post_draw
	get_viewport().get_texture().get_image().save_png(OS.get_cmdline_user_args()[0]); get_tree().quit()
