class_name Stage
extends Node3D
## Escenario comun: cielo, sol, hora del dia, estaciones, nubes, lluvia, nieve y niebla.
enum Sky_ { CLEAR, CLOUDY, RAIN, STORM, SNOW, MIST }
const NAMES := ["Despejado|Clear", "Nublado|Cloudy", "Lluvia|Rain", "Tormenta|Storm", "Nieve|Snow", "Niebla|Mist"]
const SEASONS := ["Primavera|Spring", "Verano|Summer", "Otoño|Autumn", "Invierno|Winter"]
var sun: DirectionalLight3D
var env: Environment
var sky: ShaderMaterial
var hour := 10.0
var speed := 24.0 / 260.0     ## horas por segundo
var lat := 40.0               ## latitud: manda en las estaciones
var dry := false
var cold := false
var season := 0.6             ## 0..4
var weather := 0
var w_t := 60.0
var focus := Vector3.ZERO
var dist := 20.0
var live := true
var cover := .35; var rain := 0.0; var snow := 0.0; var wind := .7; var wet := 0.0; var mist := 0.0
var flash := 0.0
var drops: MultiMeshInstance3D
var dm: ShaderMaterial
var tint := Color.WHITE       ## matiz de la era (cielo contaminado, atmosfera futurista)
var space := 0.0
var _sig := -1.0
var rn := RandomNumberGenerator.new()

func _ready() -> void:
	rn.randomize(); sun = DirectionalLight3D.new(); sun.shadow_enabled = true; sun.directional_shadow_mode = DirectionalLight3D.SHADOW_PARALLEL_2_SPLITS; sun.directional_shadow_max_distance = 60; sun.directional_shadow_split_1 = .28; sun.shadow_blur = 1.1; sun.shadow_bias = .04; sun.shadow_normal_bias = 1.2; sun.light_angular_distance = 0.0; sun.sky_mode = DirectionalLight3D.SKY_MODE_LIGHT_ONLY; add_child(sun)
	env = Environment.new(); var we := WorldEnvironment.new(); we.environment = env; add_child(we); var s := Sky.new(); sky = ShaderMaterial.new(); sky.shader = load("res://shaders/sky.gdshader"); sky.set_shader_parameter("noise", Mat.noise()); s.sky_material = sky; s.radiance_size = Sky.RADIANCE_SIZE_64; s.process_mode = Sky.PROCESS_MODE_INCREMENTAL
	env.sky = s; env.background_mode = Environment.BG_SKY; env.ambient_light_source = Environment.AMBIENT_SOURCE_COLOR; env.reflected_light_source = Environment.REFLECTION_SOURCE_SKY; env.tonemap_mode = Environment.TONE_MAPPER_AGX; env.tonemap_exposure = 1.02; env.glow_enabled = true; env.glow_intensity = .55; env.glow_bloom = .04; env.glow_hdr_threshold = 1.15; env.fog_enabled = true; env.fog_sun_scatter = .12; env.fog_aerial_perspective = .55; env.adjustment_enabled = true; env.adjustment_saturation = 1.12; env.adjustment_contrast = 1.08
	quality(); update(0.0)

## ajusta el coste al nivel elegido por el jugador
func quality() -> void:
	var q: int = G.q(); sun.shadow_enabled = int(G.settings.shadows) > 0; env.ssao_enabled = G.settings.ssao; env.ssao_radius = .55; env.ssao_intensity = 2.2; env.ssao_detail = .5; env.glow_enabled = q > 0; env.ssil_enabled = G.settings.light; env.ssil_radius = 2.2; env.ssil_intensity = .9; env.volumetric_fog_enabled = G.settings.light; env.volumetric_fog_length = 48; env.volumetric_fog_anisotropy = .62; env.volumetric_fog_ambient_inject = .25; env.volumetric_fog_sky_affect = 0.0; sun.directional_shadow_max_distance = [34, 46, 60, 80][q]

func set_place(la: float, ter: String, hash_: int) -> void:
	lat = la; dry = ter in ["desert", "steppe"]; cold = ter in ["tundra", "mountain"] or absf(la) > 58; rn.seed = hash_; season = rn.randf_range(.2, 2.2); hour = rn.randf_range(8.5, 14.0); weather = 0; w_t = rn.randf_range(50, 110); cover = .3; rain = 0; snow = 1.0 if winter() > .8 else 0.0; wet = 0.0; mist = 0.0; update(0.0)
## cuanto hay de invierno segun latitud y estacion (0..1)
func winter() -> float:
	if dry and absf(lat) < 45: return 0.0
	var base := clampf((absf(lat) - 30.0) / 22.0, 0, 1); if cold: base = maxf(base, .75)
	var s := maxf(0.0, cos((season - 3.5) * PI / 2.0)); return base * s if not (cold and absf(lat) > 62) else maxf(.35, s)
func autumn() -> float: return clampf((absf(lat) - 26.0) / 14.0, 0, 1) * smoothstep(0.0, 1.0, maxf(0.0, cos((season - 2.6) * PI / 2.0)) * 1.4 - .3)
func _roll() -> void:
	var r := rn.randf(); var w := winter(); w_t = rn.randf_range(45, 120)
	if dry: weather = 0 if r < .72 else (1 if r < .95 else 2)
	elif w > .45: weather = 0 if r < .32 else (1 if r < .55 else (4 if r < .92 else 5))
	else: weather = 0 if r < .46 else (1 if r < .70 else (2 if r < .87 else (3 if r < .93 else 5)))
func label() -> String: return "%s · %s · %02d:%02d" % [T.s(SEASONS[int(season) % 4]), T.s(NAMES[weather]), int(hour), int(fmod(hour, 1.0) * 60)]

func update(dt: float) -> void:
	if live and G.settings.get("daynight", true):
		var nk := 1.9 if hour > 20.5 or hour < 5.0 else 1.0; hour += speed * dt * nk; season = fmod(season + speed * dt / 24.0, 4.0)
		if hour >= 24.0: hour -= 24.0
		w_t -= dt; if w_t <= 0: _roll()
	elif dt > 0: hour = lerpf(hour, 10.5, minf(1, dt)); weather = 0
	var k := minf(1.0, dt * .22) if dt > 0 else 1.0; var W := weather
	cover = lerpf(cover, [.30, .72, .88, 1.0, .85, .55][W], k); rain = lerpf(rain, [0, 0, .7, 1.0, 0, 0][W], k * 1.5); mist = lerpf(mist, [0.0, .05, .25, .35, .3, 1.0][W], k); wind = lerpf(wind, [.6, .9, 1.1, 1.7, .7, .3][W], k); wet = clampf(wet + (rain * .06 - .012) * dt, 0, 1) if dt > 0 else wet
	var ws := winter(); var tgt := 1.0 if W == 4 or (cold and ws > .6) else (.55 if ws > .7 else 0.0); snow = move_toward(snow, tgt if ws > .3 or W == 4 else 0.0, dt * (.05 if tgt > snow else .025))
	# sol
	var a := (hour - 6.0) / 12.0 * PI; var tilt := deg_to_rad(clampf(absf(lat) * .55, 8, 34)); var sd := Vector3(cos(a) * .92, sin(a) * cos(tilt), sin(a) * sin(tilt) + .28).normalized(); var h := sd.y
	var night := smoothstep(.06, -.16, h); var dusk := smoothstep(.42, .02, absf(h)) * (1.0 - night * .75); var ld := sd if h > -.04 else Vector3(-sd.x, maxf(.45, -sd.y), sd.z).normalized(); ld.y = maxf(ld.y, .16); ld = ld.normalized()
	if ld.dot(Vector3.UP) < .999: sun.basis = Basis.looking_at(-ld, Vector3.UP)
	var sc := Color("fff2dc").lerp(Color("ff9a52"), dusk * .85); var ov := clampf((cover - .5) * 1.7, 0, 1); flash = maxf(0.0, flash - dt * 4.0)
	if W == 3 and dt > 0 and rn.randf() < dt * .10: flash = 1.0; get_tree().create_timer(rn.randf_range(.4, 2.0)).timeout.connect(func(): if is_visible_in_tree(): Audio.play("thunder"))
	sun.light_color = sc.lerp(Color("8fa8d8"), night); sun.light_energy = lerpf(lerpf(1.9, .75, ov) * smoothstep(-.07, .15, h) + .02, .30 * (1.0 - ov * .6), night) + flash * 1.8
	var top := Color("3a72bd").lerp(Color("44506e"), dusk * .6).lerp(Color("76818c"), ov * .85).lerp(Color("060a16"), night); var hor := Color("bcd3e4").lerp(Color("f0a468"), dusk * .75 * (1.0 - ov * .6)).lerp(Color("aeb6bc"), ov * .8).lerp(Color("131c30"), night)
	top = top.lerp(top * tint, .6); hor = hor.lerp(hor * tint, .6); if space > 0: top = top.lerp(Color("05060d"), space); hor = hor.lerp(Color("141a33"), space)
	sky.set_shader_parameter("top", top); sky.set_shader_parameter("hor", hor); sky.set_shader_parameter("gnd", hor.darkened(.35)); sky.set_shader_parameter("suncol", sc * (1.0 - ov * .6)); sky.set_shader_parameter("sund", sd); sky.set_shader_parameter("night", night); sky.set_shader_parameter("cover", cover); sky.set_shader_parameter("space", space); sky.set_shader_parameter("drift", fmod(Time.get_ticks_msec() * .0000012 * (1.0 + wind), 100.0))
	env.ambient_light_color = Color("a9c1e2").lerp(Color("c2a6b4"), dusk * .6).lerp(Color("b4bcc4"), ov * .7).lerp(Color("3b4c78"), night); env.ambient_light_energy = lerpf(lerpf(.52, .74, ov) + dusk * .26, .46, night) + flash; env.background_energy_multiplier = 1.0 + flash * .8
	env.fog_light_color = hor.lerp(Color("c8d0d6"), mist * .4 * (1 - night)); env.fog_density = lerpf(.0045, .0016, clampf(dist / 50.0, 0, 1)) * (1.0 + mist * 9.0); env.fog_sky_affect = clampf(mist * .8, .0, .8); if env.volumetric_fog_enabled: env.volumetric_fog_density = .007 * (1.0 + mist * 2.0) * (1.0 - space); env.volumetric_fog_albedo = hor.lerp(Color.WHITE, .55)
	for g in [["g_night", night], ["g_snow", snow], ["g_wet", wet if snow < .3 else 0.0], ["g_wind", wind], ["g_autumn", autumn()]]: RenderingServer.global_shader_parameter_set(g[0], g[1])
	_drops()
func _drops() -> void:
	var sn := weather == 4 or (snow > .3 and rain > .05); var am := rain if not sn else (.9 if weather == 4 else 0.0)
	if am < .03:
		if drops: drops.visible = false
	else:
		if drops == null:
			var mm := MultiMesh.new(); mm.transform_format = MultiMesh.TRANSFORM_3D; mm.use_custom_data = true; var qm := QuadMesh.new(); mm.mesh = qm; mm.instance_count = [900, 1800, 3200, 4800][G.q()]
			for i in mm.instance_count: mm.set_instance_custom_data(i, Color(rn.randf(), rn.randf(), rn.randf(), rn.randf()))
			mm.custom_aabb = AABB(Vector3(-200, -50, -200), Vector3(400, 200, 400)); drops = MultiMeshInstance3D.new(); drops.multimesh = mm; dm = ShaderMaterial.new(); dm.shader = load("res://shaders/rain.gdshader"); drops.material_override = dm; drops.cast_shadow = GeometryInstance3D.SHADOW_CASTING_SETTING_OFF; add_child(drops)
		drops.visible = true; dm.set_shader_parameter("snow", 1.0 if sn else 0.0); dm.set_shader_parameter("amount", am); dm.set_shader_parameter("center", focus)
func _exit_tree() -> void: for g in ["g_night", "g_snow", "g_wet", "g_autumn"]: RenderingServer.global_shader_parameter_set(g, 0.0)
