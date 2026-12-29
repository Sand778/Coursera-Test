extends Node3D
## Arte de tienda hecho con los modelos del juego: diez eras en una misma tierra. args: salida.png plano(ancho|calle|detalle) [semilla]
## Uso: xvfb-run -a godot --path . --resolution 1920x620 res://tools/key_art.tscn -- salida.png ancho
const SKY := "shader_type sky; uniform vec3 sund; uniform float disc = 0.03; void sky(){ vec3 e = normalize(EYEDIR); float h = clamp(e.y, -0.05, 1.0); vec3 top = vec3(.012,.030,.075); vec3 mid = vec3(.26,.13,.19); vec3 low = vec3(.80,.30,.10); vec3 c = mix(low, mid, smoothstep(0.0, .16, h)); c = mix(c, top, smoothstep(.09, .42, h)); float d = max(dot(e, normalize(sund)), 0.0); c += vec3(1.0,.62,.28) * pow(d, 14.0) * .35 + vec3(1.0,.85,.6) * pow(d, 220.0) * .6; c += vec3(1.0,.93,.8) * smoothstep(cos(disc), cos(disc * .93), d) * 2.0; vec3 q = e * 170.0; vec3 g = floor(q); float s = fract(sin(dot(g, vec3(12.98,78.23,37.71))) * 43758.5); c += vec3(.9,.95,1.0) * step(.985, s) * (1.0 - smoothstep(.06, .06 + .16 * fract(s * 91.0), length(q - g - .5))) * smoothstep(.10, .45, h); COLOR = c; }"
var r := RandomNumberGenerator.new()
func _put(m: Mesh, p: Vector3, yaw := 0.0, sc := 1.0) -> MeshInstance3D: var n := MeshInstance3D.new(); n.mesh = m; n.position = p; n.rotation.y = yaw; n.scale = Vector3.ONE * sc; add_child(n); return n
func _ready() -> void:
	var a := OS.get_cmdline_user_args(); var plan: String = a[1]; r.seed = 5 if a.size() < 3 else int(a[2]); RenderingServer.render_loop_enabled = false; get_viewport().msaa_3d = Viewport.MSAA_4X; Mat.ready()
	var cam := Camera3D.new(); add_child(cam); cam.far = 400; cam.current = true
	var sd := Vector3(.115, .062, -1) if plan == "ancho" else (Vector3(1, .10, -.10) if plan == "calle" else Vector3(.92, .13, -.62))
	var we := WorldEnvironment.new(); var e := Environment.new(); we.environment = e; add_child(we); var sk := Sky.new(); var sm := ShaderMaterial.new(); sm.shader = Shader.new(); sm.shader.code = SKY; sm.set_shader_parameter("sund", sd); sm.set_shader_parameter("disc", .021 if plan == "ancho" else .042); sk.sky_material = sm; e.sky = sk; e.background_mode = Environment.BG_SKY; e.ambient_light_source = Environment.AMBIENT_SOURCE_COLOR; e.ambient_light_color = Color("8f8fc0"); e.ambient_light_energy = .5
	e.tonemap_mode = Environment.TONE_MAPPER_ACES; e.tonemap_exposure = .95; e.tonemap_white = 5.0; e.ssao_enabled = true; e.ssao_radius = 1.0; e.ssao_intensity = 2.0; e.glow_enabled = true; e.glow_intensity = .55; e.glow_bloom = .08; e.fog_enabled = true; e.fog_sky_affect = .0; e.fog_density = .0016 if plan == "ancho" else .0032; e.fog_light_color = Color("b8643c"); e.fog_sun_scatter = .15; e.adjustment_enabled = true; e.adjustment_saturation = 1.12; e.adjustment_contrast = 1.05
	var key := DirectionalLight3D.new(); key.light_color = Color("ffc58a"); key.light_energy = 1.35; key.shadow_enabled = true; key.directional_shadow_max_distance = 120; add_child(key); key.look_at_from_position(Vector3.ZERO, Vector3(.55, -.42, -.72) if plan == "ancho" else Vector3(.50, -.45, -.62))
	var rim := DirectionalLight3D.new(); rim.light_color = Color("ff9a5c"); rim.light_energy = .8; add_child(rim); rim.look_at_from_position(Vector3.ZERO, -sd * Vector3(1, 3.2, 1))
	# tierra: de sabana a pradera y a losas, con el mismo suelo del juego
	var nz := FastNoiseLite.new(); nz.seed = 4; nz.frequency = .02; nz.fractal_octaves = 4; var q := 170; var S := 120.0; RenderingServer.global_shader_parameter_set("g_night", .55); RenderingServer.global_shader_parameter_set("g_snow", 0.0); RenderingServer.global_shader_parameter_set("g_autumn", .25)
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
	for k in 420:
		var x := r.randf_range(-100, 100); var z := r.randf_range(-90, -24); _put(Models.mesh("tr_pine%d" % (k % 3) if k % 3 else "tr_oak%d" % (k % 2), 1), Vector3(x, _h(nz, x, z) - .05, z), r.randf() * TAU, r.randf_range(.8, 1.5))
	# la familia camina por todas las eras con la misma bandera
	var flag := {pat=10, a="8c1f28", b="e0a92e", c="1c1b1e", em="stag-head", ec="efe9da", es=.62, ex=.58, ey=.5}
	for er in range(1, 11):
		var cx := (er - 5.5) * W
		for k in 5:
			var ci := Models.citizen(er, k + er * 3, "latin", 1); add_child(ci); ci.position = Vector3(cx - 2.6 + k * 1.15 + r.randf_range(-.2, .2), .0, 5.4 + r.randf_range(-.55, .55)); ci.rotation.y = PI / 2; ci.scale = Vector3.ONE * 2.0
		if er % 2 == 1 or plan != "ancho":
			var b := _put(Models.banner(flag), Vector3(cx + .9, .0, 5.0), 0.0, 1.0); b.scale = Vector3.ONE * 1.7
	match plan:
		"ancho": cam.fov = 13.0; cam.position = Vector3(0, 6.0, 72); cam.look_at(Vector3(0, 5.9, 0))
		"calle": cam.fov = 44; cam.position = Vector3(-36, 4.6, 8.6); cam.look_at(Vector3(-8, 5.2, 0.5))
		"detalle": cam.fov = 25; cam.position = Vector3(-31, 6.6, 33); cam.look_at(Vector3(0, 6.2, 0))
	for i in 20: await get_tree().process_frame
	RenderingServer.render_loop_enabled = true
	for i in 3: await RenderingServer.frame_post_draw
	get_viewport().get_texture().get_image().save_png(a[0]); print("arte ", a[0]); get_tree().quit()
func _h(nz: FastNoiseLite, x: float, z: float) -> float:
	var d := smoothstep(16.0, 60.0, absf(z + 4.0)) if z < 0 else 0.0; return (nz.get_noise_2d(x * 1.4, z * 1.4) * .5 + .5) * 13.0 * d * smoothstep(-8.0, -70.0, z) - .02
