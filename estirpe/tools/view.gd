extends Node3D
## Visor de modelos: tools/view.tscn -- <salida.png> <lod> <noche 0-1> <distancia> <giro> modelo [modelo...] [+ otra hoja...]
func _ready() -> void:
	Mat.skip = 1; Mat.ready(); var sheets := [[]]
	for x in OS.get_cmdline_user_args():
		if x == "+": sheets.append([])
		else: sheets[-1].append(x)
	var step := float(OS.get_environment("STEP") if OS.has_environment("STEP") else "2.2")
	var we := WorldEnvironment.new(); var e := Environment.new(); we.environment = e; add_child(we); e.background_mode = Environment.BG_SKY; var sk := Sky.new(); var pm := ProceduralSkyMaterial.new(); sk.sky_material = pm; e.sky = sk; e.ambient_light_source = Environment.AMBIENT_SOURCE_SKY; e.tonemap_mode = Environment.TONE_MAPPER_AGX; e.ssao_enabled = true; e.ssao_radius = .5; e.ssao_intensity = 2.0; e.glow_enabled = true; pm.ground_bottom_color = Color("8a8577"); pm.ground_horizon_color = Color("b9b3a2")
	var sun := DirectionalLight3D.new(); sun.rotation_degrees = Vector3(-42, 38, 0); sun.shadow_enabled = true; sun.light_color = Color("fff0d8"); sun.directional_shadow_max_distance = 60; add_child(sun)
	var g := MeshInstance3D.new(); var pl := PlaneMesh.new(); pl.size = Vector2(80, 80); g.mesh = pl; var gm := StandardMaterial3D.new(); gm.albedo_color = Color("6f7a48"); g.material_override = gm; g.position.y = -.004; add_child(g)
	var cam := Camera3D.new(); cam.fov = 32; add_child(cam); cam.current = true; get_viewport().msaa_3d = Viewport.MSAA_2X
	for a in sheets:
		var lod := int(a[1]); var night := float(a[2]); var dist := float(a[3]); var yaw := float(a[4]); var ms: Array = a.slice(5); var box := Node3D.new(); add_child(box)
		RenderingServer.global_shader_parameter_set("g_night", night); e.ambient_light_energy = lerpf(1.0, .12, night); e.background_energy_multiplier = lerpf(1.0, .08, night); sun.light_energy = lerpf(1.7, .1, night)
		var cols := ceili(sqrt(ms.size() * 1.6)); var rows := ceili(float(ms.size()) / cols); var st := step if ms.size() > 1 else 0.0
		for i in ms.size():
			var s := Mat.model(ms[i]); var m := MeshInstance3D.new(); m.mesh = s.lod(lod); _dress(m, ms[i]); m.position = Vector3((i % cols - (cols - 1) / 2.0) * st, 0, (i / cols - (rows - 1) / 2.0) * st).rotated(Vector3.UP, yaw - .5); m.rotation.y = 0.0; box.add_child(m); var t := []
			for l in s.lods: t.append(l.surface_get_array_index_len(0) / 3)
			print(ms[i], " tri ", t)
		var p := .52; cam.position = Vector3(sin(yaw) * cos(p), sin(p), cos(yaw) * cos(p)) * dist + Vector3(0, .5, 0); cam.look_at(Vector3(0, .45, 0))
		for i in 2: await RenderingServer.frame_post_draw
		get_viewport().get_texture().get_image().save_png(a[0]); box.queue_free()
	get_tree().quit()
## gente: ci<era>_<v>, so<era>_<u>, q_<animal>; ANIM elige la animacion
func _dress(m: MeshInstance3D, n: String) -> void:
	var an := int(OS.get_environment("ANIM") if OS.has_environment("ANIM") else "1"); var u := {coat="8f2f3a", trim="d8b25a", pants="5a4a3a"}
	if n.begins_with("ci"): var e := int(n.substr(2).get_slice("_", 0)); m.material_override = Folk.civil(e).duplicate(); m.material_override.set_shader_parameter("single", true)
	elif n.begins_with("so"): var e := int(n.substr(2).get_slice("_", 0)); m.material_override = Folk.troop(u, Folk.weap(e, n.get_slice("_", 1)), "latin", true); var h := MeshInstance3D.new(); h.mesh = Folk.mesh("hat0_%d" % e); h.material_override = m.material_override; m.add_child(h); h.set_instance_shader_parameter("solo", Vector4(.2, an, .3, 1))
	elif n.begins_with("q_"): m.material_override = Folk.beast(n.substr(2) if n != "q_saddle" else "horse").duplicate(); m.material_override.set_shader_parameter("single", true)
	else: return
	m.set_instance_shader_parameter("solo", Vector4(.2, an, fmod(n.hash() * .0137, 1.0), 1))
