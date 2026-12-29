class_name Studio3D
extends SubViewport
## Estudio de retrato: fondo, tres luces y camara para una persona en 3D.
var cam := Camera3D.new()
var man: Human
var piv := Node3D.new()
var back := MeshInstance3D.new()
var key := SpotLight3D.new()
func _init(sz: Vector2i, live := false) -> void:
	size = sz; own_world_3d = true; world_3d = World3D.new(); transparent_bg = false; gui_disable_input = true; msaa_3d = Viewport.MSAA_4X; positional_shadow_atlas_size = 2048 if live else 1024; positional_shadow_atlas_quad_0 = Viewport.SHADOW_ATLAS_QUADRANT_SUBDIV_1; render_target_update_mode = UPDATE_WHEN_VISIBLE if live else UPDATE_DISABLED
	var e := Environment.new(); e.background_mode = Environment.BG_COLOR; e.background_color = Color("14100d"); e.ambient_light_source = Environment.AMBIENT_SOURCE_COLOR; e.ambient_light_color = Color("8d93a6"); e.ambient_light_energy = .34; e.tonemap_mode = Environment.TONE_MAPPER_ACES; e.tonemap_exposure = 1.0; e.ssao_enabled = true; e.ssao_radius = .07; e.ssao_intensity = 2.2; e.ssao_power = 1.4
	var sky := Sky.new(); var sm := ProceduralSkyMaterial.new(); sm.sky_top_color = Color("aab4c4"); sm.sky_horizon_color = Color("5a4a3c"); sm.ground_bottom_color = Color("1a1410"); sm.ground_horizon_color = Color("4a3a2c"); sky.sky_material = sm; sky.radiance_size = Sky.RADIANCE_SIZE_64; e.sky = sky; e.reflected_light_source = Environment.REFLECTION_SOURCE_SKY
	var we := WorldEnvironment.new(); we.environment = e; add_child(we); add_child(piv); add_child(cam); cam.near = .05; cam.far = 20.0; cam.environment = e
	key.light_color = Color("ffe9cf"); key.light_energy = 1.2; key.spot_range = 6.0; key.spot_angle = 32.0; key.spot_attenuation = .4; key.shadow_enabled = true; key.shadow_bias = .03; key.shadow_normal_bias = 2.0; key.shadow_blur = 1.6; key.light_size = .05; add_child(key)
	for l in [[Color("9db4d8"), .22, Vector3(-1.6, .3, 1.4)], [Color("ffd2a0"), 1.1, Vector3(-1.1, .7, -1.5)], [Color("a8c0ff"), .7, Vector3(1.5, .5, -1.3)]]: var o := OmniLight3D.new(); o.light_color = l[0]; o.light_energy = l[1]; o.omni_range = 5.0; o.omni_attenuation = .5; o.set_meta("p", l[2]); o.name = "l%d" % get_child_count(); add_child(o); o.add_to_group("fill")
	var q := QuadMesh.new(); q.size = Vector2(9, 9); back.mesh = q; var m := ShaderMaterial.new(); m.shader = load("res://shaders/backdrop.gdshader"); m.set_shader_parameter("noise", Mat.noise()); back.material_override = m; add_child(back)
func pose(d: Dictionary, yaw := .38, full := 0.0) -> void:
	if man == null: man = Human.new(); piv.add_child(man)
	man.apply(d); back.material_override.set_shader_parameter("c1", Color(d.c1)); frame(yaw, full)
func frame(yaw: float, full: float) -> void:
	man.rotation.y = yaw; var s := man.scale.x; var eye := man.anchor(0) * s; var chin := man.anchor(1) * s; var top := man.anchor(3) * s; var hd := eye.y - chin.y; var asp := float(size.x) / size.y
	var c := Vector3(0, lerpf(eye.y - hd * .62, top.y * .52, full), 0); var h := lerpf(hd * 4.3, top.y * 1.13, full); if asp < .72: h *= .72 / asp * lerpf(1.0, .93, full)
	cam.fov = lerpf(20.0, 26.0, full); var dist := h * .5 / tan(deg_to_rad(cam.fov * .5)); cam.position = c + Vector3(0, hd * .25 + full * .15, dist); cam.look_at(c); back.position = c + Vector3(0, 0, -1.6); back.scale = Vector3.ONE * lerpf(.16, .42, full)
	key.position = c + Vector3(.95, .95, 1.5) * lerpf(1.0, 1.5, full); key.look_at(c + Vector3(0, hd * .2, 0))
	for l in get_children(): if l is OmniLight3D: l.position = c + l.get_meta("p") * lerpf(.9, 1.4, full)
