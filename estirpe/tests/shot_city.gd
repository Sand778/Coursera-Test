extends Node
## args: salida, partida, distancia, giro, [todo]
func _ready() -> void:
	G.apply_settings(); var a := OS.get_cmdline_user_args(); G.load_game(a[1]); var s := G.sim; RenderingServer.render_loop_enabled = false
	var pid := s.R().capital
	if a.size() > 4:
		var p := s.provs[pid]; p.blds.clear(); p.pop = s.base_cap(p); if a[4] != "0": s.era = int(a[4])
		for l in DB.LINE_ORDER: 
			for i in [1, 5, 1, 2, 2, 1, 2, 2, 2, 2, 1, 3, 1, 2, 1, 1][DB.LINE_ORDER.find(l)]:
				if s.era < DB.LINES[l].from: continue
				var q := s.find_spot(p, l); if q.x >= 0 and (l != "port" or p.coastal()): p.blds.append({l=l, e=s.era, x=q.x, y=q.y, r=0})
	var c := City.new(); add_child(c); c.open(pid); c.tdist = float(a[2]); c.dist = c.tdist; c.yaw = float(a[3])
	for i in 40: await get_tree().process_frame
	RenderingServer.render_loop_enabled = true
	for i in 3: await RenderingServer.frame_post_draw
	get_viewport().get_texture().get_image().save_png(a[0]); get_tree().quit()
