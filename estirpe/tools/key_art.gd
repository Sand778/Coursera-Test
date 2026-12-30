extends Node3D
## Arte de tienda hecho con los modelos del juego: diez eras en una misma tierra. args: salida.png plano(ancho|calle|detalle) [semilla]
## Uso: xvfb-run -a godot --path . --resolution 1920x620 res://tools/key_art.tscn -- salida.png ancho
var r := RandomNumberGenerator.new()
func _put(m: Mesh, p: Vector3, yaw := 0.0, sc := 1.0) -> MeshInstance3D: var n := MeshInstance3D.new(); n.mesh = m; n.position = p; n.rotation.y = yaw; n.scale = Vector3.ONE * sc; add_child(n); return n
func _ready() -> void:
	var a := OS.get_cmdline_user_args(); var plan: String = a[1]; r.seed = 5 if a.size() < 3 else int(a[2]); RenderingServer.render_loop_enabled = false; get_viewport().msaa_3d = Viewport.MSAA_4X; Mat.ready()
	var cam := Camera3D.new(); add_child(cam); cam.far = 400; cam.current = true
	# el mismo cielo y la misma luz que las ciudades del juego, a la hora dorada
	G.preset(3); G.settings.light = false; G.settings.res = 1.0; G.settings.dyn = false; G.apply_settings(); var sg := Stage.new(); add_child(sg); sg.speed = 0; sg.lat = 38; sg.season = 1.2; sg.weather = 0; sg.w_t = 9999; sg.cover = {ancho=.42, calle=.50, detalle=.55}[plan]
	sg.hour = {ancho=17.4, calle=17.6, detalle=17.25}[plan]; sg.dist = 34.0; sg.snow = 0.0; sg.live = false; sg.update(0.0); sg.live = true; sg.sun.directional_shadow_max_distance = 110; sg.env.fog_density = .0005 if plan == "ancho" else .0022; sg.env.tonemap_exposure = 1.22; sg.env.adjustment_saturation = 1.24
	# tierra: de sabana a pradera y a losas, con el mismo suelo del juego
	var nz := FastNoiseLite.new(); nz.seed = 4; nz.frequency = .02; nz.fractal_octaves = 4; var q := 170; var S := 120.0; pass
	var st := SurfaceTool.new(); st.begin(Mesh.PRIMITIVE_TRIANGLES); st.set_smooth_group(0)
	for j in q + 1: for i in q + 1: var x := (float(i) / q - .5) * 2 * S; var z := (float(j) / q - .5) * 2 * S; st.add_vertex(Vector3(x, _h(nz, x, z), z))
	for j in q: for i in q: var k0 := j * (q + 1) + i; for k in [k0, k0 + 1, k0 + q + 1, k0 + 1, k0 + q + 2, k0 + q + 1]: st.add_index(k)
	st.generate_normals(); var gr := MeshInstance3D.new(); gr.mesh = st.commit(); var gm := Mat.terrain(); gr.material_override = gm; add_child(gr); var im := Image.create_empty(256, 256, false, Image.FORMAT_RGBA8)
	for y in 256: for x in 256: var wx := (x / 256.0 - .5) * 76.0; var wz := (y / 256.0 - .5) * 76.0; var road := clampf(1.6 - absf(wz - 5.6) * .8, 0, 1); var lot := 1.0 if wz > -16 and wz < 4 and absf(wx) < 33 else 0.0; im.set_pixel(x, y, Color(road if wx > -14 else 0.0, lot * smoothstep(-8.0, 2.0, wx) * .6, (road if wx <= -14 else 0.0) + lot * .45, 0))
	for kv in [["l_base", Mat.ids["grass"]], ["l_alt", Mat.ids["drygrass"]], ["l_dirt", Mat.ids["dirt_"]], ["l_rock", Mat.ids["rock"]], ["l_road", Mat.ids["cobble"]], ["l_yard", Mat.ids["flag"]], ["t_base", Vector3(1.0, 1.1, .8)], ["t_alt", Vector3(1.1, 1.0, .8)], ["bare", .35], ["shore_y", -99.0], ["peak", 99.0], ["mask_size", 76.0], ["mask", ImageTexture.create_from_image(im)]]: gm.set_shader_parameter(kv[0], kv[1])
	# diez barrios, uno por era
	var W := 6.4
	for er in range(1, 11):
		var cx := (er - 5.5) * W; var ls := ["gov","home","faith","home","know","craft","home","trade","home","mil","farm","home","wall","power","home"]; var i := 0
		for row in 5:
			for col in 3:
				var l: String = ls[i % ls.size()]; i += 1
				if er < DB.LINES[l].from: l = "home"
				if l == "faith" and er == 1: l = "home"
				if row > 2 and l in ["farm", "wall"]: l = "home"
				if row == 0 and l == "gov" and er == 1: l = "home"
				var z: float = DB.LINES[l].sz; var px := cx - W / 2 + .3 + col * (W - .4) / 3.0; var pz := 2.6 - row * 3.4; _put(Models.building(l, er, i), Vector3(px, .02, pz), 0.0, .92 if z < 3 else .72)
		if er in [3, 5, 8, 10]: _put(Models.building("wonder", er), Vector3(cx - 1.6, 0, -15.5), 0.0, 1.5)
		for k in 7: _put(Models.mesh(["tr_acacia0","tr_acacia1","tr_palm0","tr_cypress0","tr_oak0","tr_oak1","tr_oak2","tr_birch0","tr_cherry0","tr_cherry0"][er - 1]), Vector3(cx + r.randf_range(-3, 3), 0, r.randf_range(-24, -18) if k < 5 or plan == "ancho" else r.randf_range(8.4, 11.0)), r.randf() * TAU, r.randf_range(.9, 1.6))
	for k in 900:
		var x := r.randf_range(-100, 100); var z := r.randf_range(-90, -24); _put(Models.mesh("tr_pine%d" % (k % 3) if k % 3 else "tr_oak%d" % (k % 2), 0 if z > -52 else 1), Vector3(x, _h(nz, x, z) - .05, z), r.randf() * TAU, r.randf_range(.8, 1.5))
	# la familia camina por todas las eras con la misma bandera
	var flag := {pat=10, a="8c1f28", b="e0a92e", c="1c1b1e", em="stag-head", ec="efe9da", es=.62, ex=.58, ey=.5}
	for er in range(1, 11):
		var cx := (er - 5.5) * W
		for k in 5:
			var ci := Models.citizen(er, k + er * 3, "latin", 1); add_child(ci); ci.position = Vector3(cx - 2.6 + k * 1.15 + r.randf_range(-.2, .2), .0, 5.4 + r.randf_range(-.55, .55)); ci.rotation.y = PI / 2; ci.scale = Vector3.ONE * 2.0
		if er % 2 == 1 or plan != "ancho":
			var b := _put(Models.banner(flag), Vector3(cx + .9, .0, 5.0), 0.0, 1.0); b.scale = Vector3.ONE * 1.25
	match plan:
		"ancho": cam.fov = 13.0; cam.position = Vector3(0, 6.0, 72); cam.look_at(Vector3(0, 5.9, 0))
		"calle": cam.fov = 44; cam.position = Vector3(-36, 4.6, 8.6); cam.look_at(Vector3(-8, 5.2, 0.5))
		"detalle": cam.fov = 27; cam.position = Vector3(-27, 5.0, 19.5); cam.look_at(Vector3(-1, 4.4, -1.5))
	for i in 20: await get_tree().process_frame
	RenderingServer.render_loop_enabled = true
	for i in 3: await RenderingServer.frame_post_draw
	get_viewport().get_texture().get_image().save_png(a[0]); print("arte ", a[0]); get_tree().quit()
func _h(nz: FastNoiseLite, x: float, z: float) -> float:
	var d := smoothstep(16.0, 60.0, absf(z + 4.0)) if z < 0 else 0.0; return (nz.get_noise_2d(x * 1.4, z * 1.4) * .5 + .5) * 13.0 * d * smoothstep(-8.0, -70.0, z) - .02
