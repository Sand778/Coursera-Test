class_name WorldMap
extends Node3D
## Mapa del mundo en 3D: malla con relieve real, oceano, nombres, ejercitos, ciudades y rutas.
signal province_clicked(pid: int, right: bool)
signal army_clicked(aid: int)
signal hovered(pid: int)

const SX := 0.1            ## unidades por pixel del mapa
static var _hgt: PackedByteArray
static var _pid_img: Image
var W := 4096; var H := 1856
var cam: Camera3D
var sun: DirectionalLight3D
var env: Environment
var tmat: ShaderMaterial
var omat: ShaderMaterial
var lut_img: Image
var lut_tex: ImageTexture
var seen_img: Image
var seen_tex: ImageTexture
var focus := Vector3(205, 0, 75)
var dist := 60.0
var tdist := 60.0
var tfocus := Vector3(205, 0, 75)
var yaw := 0.0
var hover := 0
var selected := 0
var sel_army := 0
var mode := "politico"
var dirty := true
var active := true
var props: Node3D
var woods: Node3D
var chunks: Array = []
var routes_node: Node3D
var labels_node: Node3D
var army_nodes := {}
var boats: Array = []
var _drag := false
var _rot := false
var _press := Vector2.ZERO
var _moved := false
var _lights_t := 0.0
var _rdist := 40.0
var cmat: ShaderMaterial
var clouds: MeshInstance3D

func _ready() -> void:
	_build_light(); _build_terrain()
	props = Node3D.new(); add_child(props); woods = Node3D.new(); add_child(woods); routes_node = Node3D.new(); add_child(routes_node); labels_node = Node3D.new(); add_child(labels_node)
	cam = Camera3D.new(); cam.fov = 38; cam.near = .3; cam.far = 900; add_child(cam); cam.current = true
	_update_cam(1.0)

static func height_at(px: float, py: float) -> float:
	if _hgt.is_empty(): _hgt = FileAccess.get_file_as_bytes("res://assets/map/height.bin")
	var x := clampi(int(px), 0, 4095); var y := clampi(int(py), 0, 1855)
	return _hgt.decode_half((y * 4096 + x) * 2)
func to3(p: Vector2, up := 0.0) -> Vector3:
	return Vector3(p.x * SX, .05 + maxf(0.0, height_at(p.x, p.y)) * .00055 + up, p.y * SX)
func prov_at(px: float, py: float) -> int:
	if _pid_img == null: return 0
	var x := int(px); var y := int(py)
	if x < 0 or y < 0 or x >= W or y >= H: return 0
	var c := _pid_img.get_pixel(x, y)
	return int(roundf(c.r8)) if c.a8 >= 127 else 0

func _build_light() -> void:
	sun = DirectionalLight3D.new(); sun.rotation_degrees = Vector3(-42, -38, 0); sun.light_energy = 1.45; sun.light_color = Color("fff0d8"); sun.shadow_enabled = true
	sun.directional_shadow_max_distance = 160; sun.shadow_blur = 1.4; add_child(sun)
	var we := WorldEnvironment.new(); env = Environment.new(); we.environment = env; add_child(we)
	env.background_mode = Environment.BG_COLOR; env.background_color = Color("0c1219")
	env.ambient_light_source = Environment.AMBIENT_SOURCE_COLOR; env.ambient_light_color = Color("9fb4cc"); env.ambient_light_energy = .62
	env.tonemap_mode = Environment.TONE_MAPPER_ACES; env.tonemap_exposure = 1.08; env.tonemap_white = 5.0
	env.ssao_enabled = true; env.ssao_radius = 1.6; env.ssao_intensity = 1.6
	env.glow_enabled = true; env.glow_intensity = .45; env.glow_bloom = .04; env.glow_hdr_threshold = 1.1
	var sk := Sky.new(); var ps := ProceduralSkyMaterial.new(); ps.sky_top_color = Color("4a78b0"); ps.sky_horizon_color = Color("c8d4da"); ps.sun_angle_max = 12; sk.sky_material = ps; sk.radiance_size = Sky.RADIANCE_SIZE_64; env.sky = sk; env.reflected_light_source = Environment.REFLECTION_SOURCE_SKY
	env.fog_enabled = true; env.fog_light_color = Color("a9bccb"); env.fog_density = .0011; env.fog_sky_affect = 0.0
	env.adjustment_enabled = true; env.adjustment_saturation = 1.08; env.adjustment_contrast = 1.04

static func noise(sz := 512, fr := .02, oct := 5) -> Texture2D:
	var n := FastNoiseLite.new(); n.frequency = fr; n.fractal_octaves = oct; n.noise_type = FastNoiseLite.TYPE_SIMPLEX_SMOOTH
	var img := n.get_seamless_image(sz, sz); img.generate_mipmaps()
	return ImageTexture.create_from_image(img)

func _build_terrain() -> void:
	height_at(0, 0)
	var hi := Image.create_from_data(W, H, false, Image.FORMAT_RH, _hgt); var htex := ImageTexture.create_from_image(hi)
	var ptex: Texture2D = load("res://assets/map/provinces.png"); _pid_img = ptex.get_image()
	if _pid_img.is_compressed(): _pid_img.decompress()
	var nt := noise()
	lut_img = Image.create_empty(256, 4, false, Image.FORMAT_RGBA8); lut_tex = ImageTexture.create_from_image(lut_img)
	seen_img = Image.create_empty(256, 116, false, Image.FORMAT_R8); seen_tex = ImageTexture.create_from_image(seen_img)
	Mat.ready(); tmat = ShaderMaterial.new(); tmat.shader = load("res://shaders/terrain.gdshader")
	for k in [["height_tex", htex], ["albedo_tex", load("res://assets/map/albedo.jpg")], ["normal_tex", load("res://assets/map/normal.png")], ["prov_id", ptex], ["prov_sdf", ptex], ["lut", lut_tex], ["noise_tex", nt], ["ta", Mat.arr[0]], ["tn", Mat.arr[1]], ["clouds", Mat.noise()]]: tmat.set_shader_parameter(k[0], k[1])
	omat = ShaderMaterial.new(); omat.shader = load("res://shaders/ocean.gdshader")
	for k in [["height_tex", htex], ["prov_sdf", ptex], ["noise_tex", nt], ["seen_tex", seen_tex], ["wn", load("res://gen/mat/water_n.res")], ["clouds", Mat.noise()]]: omat.set_shader_parameter(k[0], k[1])
	# malla por bloques para que la camara descarte lo que no se ve
	var cx := 16; var cy := 8; var q := 84
	for j in cy:
		for i in cx:
			var pm := ArrayMesh.new(); var arr := []; arr.resize(Mesh.ARRAY_MAX)
			var v := PackedVector3Array(); var uv := PackedVector2Array(); var nn := PackedVector3Array(); var ix := PackedInt32Array()
			var w := W * SX / cx; var h := H * SX / cy; var qy := int(q * h / w) + 1
			for y in qy + 1:
				for x in q + 1:
					var p := Vector2((i + float(x) / q) * w, (j + float(y) / qy) * h)
					v.append(Vector3(p.x, 0, p.y)); uv.append(Vector2(p.x / (W * SX), p.y / (H * SX))); nn.append(Vector3.UP)
			for y in qy:
				for x in q:
					var a := y * (q + 1) + x
					ix.append_array([a, a + 1, a + q + 1, a + 1, a + q + 2, a + q + 1])
			arr[Mesh.ARRAY_VERTEX] = v; arr[Mesh.ARRAY_TEX_UV] = uv; arr[Mesh.ARRAY_NORMAL] = nn; arr[Mesh.ARRAY_INDEX] = ix
			pm.add_surface_from_arrays(Mesh.PRIMITIVE_TRIANGLES, arr); pm.surface_set_material(0, tmat)
			pm.custom_aabb = AABB(Vector3(i * w, -1, j * h), Vector3(w, 6, h))
			var mi := MeshInstance3D.new(); mi.mesh = pm; add_child(mi); chunks.append(mi)
	var pl := PlaneMesh.new(); pl.size = Vector2(W * SX, H * SX); pl.material = omat
	var om := MeshInstance3D.new(); om.mesh = pl; om.position = Vector3(W * SX / 2, 0, H * SX / 2); om.cast_shadow = GeometryInstance3D.SHADOW_CASTING_SETTING_OFF; add_child(om)
	cmat = ShaderMaterial.new(); cmat.shader = load("res://shaders/cloudmap.gdshader"); cmat.set_shader_parameter("clouds", Mat.noise()); var cp := PlaneMesh.new(); cp.size = Vector2(W * SX * 1.3, H * SX * 1.4); clouds = MeshInstance3D.new(); clouds.mesh = cp; clouds.material_override = cmat; clouds.position = Vector3(W * SX / 2, 5.5, H * SX / 2); clouds.cast_shadow = GeometryInstance3D.SHADOW_CASTING_SETTING_OFF; clouds.sorting_offset = -50; add_child(clouds)

# ------------------------------------------------------------------ camara
var menu := false
func menu_mode(on: bool) -> void:
	## fondo del menu: el mundo desnudo, sin fronteras, girando despacio
	menu = on; dirty = not on; labels_node.visible = not on; props.visible = not on; woods.visible = not on; routes_node.visible = not on
	if on:
		for id in army_nodes.keys(): army_nodes[id].node.queue_free(); army_nodes.erase(id)
		for i in range(0, 256): lut_img.set_pixel(i, 0, Color(0, 0, 0, 0)); lut_img.set_pixel(i, 1, Color(1, 0, 0, 0)); lut_img.set_pixel(i, 2, Color.BLACK)
		lut_tex.update(lut_img); seen_img.fill(Color.WHITE); seen_tex.update(seen_img); tmat.set_shader_parameter("political", 0.0); tmat.set_shader_parameter("selected", 0); tmat.set_shader_parameter("hover", 0); tdist = 46.0; dist = 60.0; tfocus = Vector3(190, 0, 66); focus = tfocus
func start() -> void:
	mode = "politico"; dirty = true; sel_army = 0; var s := G.sim; look(s.band.pid if s.nomad() else s.R().capital, 34.0); focus = tfocus; dist = 70.0
func look(pid: int, d := -1.0) -> void:
	var s := G.sim; if s == null or pid <= 0: return
	var p := s.provs[pid]._pos; tfocus = Vector3(p.x * SX, 0, p.y * SX)
	if d > 0: tdist = d
func zoom01() -> float: return clampf((dist - 10.0) / 85.0, 0.0, 1.0)
func _update_cam(k: float) -> void:
	dist = lerpf(dist, tdist, k); focus = focus.lerp(tfocus, k)
	var pitch := lerpf(deg_to_rad(43), deg_to_rad(74), smoothstep(0.0, 1.0, zoom01()))
	var dir := Vector3(sin(yaw) * cos(pitch), sin(pitch), cos(yaw) * cos(pitch))
	cam.position = focus + dir * dist; cam.look_at(focus, Vector3.UP)
	var z := zoom01(); tmat.set_shader_parameter("zoom", z); omat.set_shader_parameter("zoom", z); cmat.set_shader_parameter("zoom", z); clouds.visible = z > .3 and (mode == "politico" or mode == "terreno"); var dr := fmod(Time.get_ticks_msec() * .0000012, 64.0)
	for m in [tmat, omat, cmat]: m.set_shader_parameter("drift", dr)
	var cast := GeometryInstance3D.SHADOW_CASTING_SETTING_ON if dist < 48 else GeometryInstance3D.SHADOW_CASTING_SETTING_OFF      # de lejos basta el sombreado del relieve
	if chunks[0].cast_shadow != cast: for c in chunks: c.cast_shadow = cast
	env.fog_density = lerpf(.0035, .0006, z); sun.directional_shadow_max_distance = lerpf(60, 220, z)
func _process(dt: float) -> void:
	if not active: return
	if menu: tfocus.x = 190 + sin(Time.get_ticks_msec() * .00002) * 110; _update_cam(1.0 - exp(-dt * 1.2)); return
	var mv := Vector2.ZERO; var vp := get_viewport().get_visible_rect().size; var mp := get_viewport().get_mouse_position()
	if get_window().has_focus() and not (get_viewport().gui_get_focus_owner() is LineEdit):
		if Input.is_key_pressed(KEY_A) or Input.is_key_pressed(KEY_LEFT): mv.x -= 1
		if Input.is_key_pressed(KEY_D) or Input.is_key_pressed(KEY_RIGHT): mv.x += 1
		if Input.is_key_pressed(KEY_W) or Input.is_key_pressed(KEY_UP): mv.y -= 1
		if Input.is_key_pressed(KEY_S) or Input.is_key_pressed(KEY_DOWN): mv.y += 1
		if G.settings.fullscreen and mp != Vector2.ZERO:
			if mp.x < 3: mv.x -= 1
			elif mp.x > vp.x - 3: mv.x += 1
			if mp.y < 2: mv.y -= 1
			elif mp.y > vp.y - 3: mv.y += 1
	if mv != Vector2.ZERO: tfocus += Vector3(mv.x, 0, mv.y).rotated(Vector3.UP, yaw) * dt * dist * .85
	tfocus.x = clampf(tfocus.x, 8, W * SX - 8); tfocus.z = clampf(tfocus.z, 6, H * SX - 4)
	_update_cam(1.0 - exp(-dt * 9.0))
	if dirty and G.sim: dirty = false; refresh()
	_anim(dt)

func ray_pos(m: Vector2) -> Vector2:
	var o := cam.project_ray_origin(m); var d := cam.project_ray_normal(m)
	if d.y > -.01: return Vector2(-1, -1)
	var t := (.05 - o.y) / d.y; var p := o + d * t
	for i in 3:  # afina con el relieve
		var y := .05 + maxf(0, height_at(p.x / SX, p.z / SX)) * .00055; p = o + d * ((y - o.y) / d.y)
	return Vector2(p.x / SX, p.z / SX)

func _unhandled_input(e: InputEvent) -> void:
	if not active or menu: return
	if e is InputEventMouseButton:
		if e.button_index == MOUSE_BUTTON_WHEEL_UP and e.pressed:
			tdist = maxf(9.0, tdist * .86); var q := ray_pos(e.position); if q.x > 0: tfocus = tfocus.lerp(Vector3(q.x * SX, 0, q.y * SX), .12)
		elif e.button_index == MOUSE_BUTTON_WHEEL_DOWN and e.pressed: tdist = minf(210.0, tdist * 1.16)
		elif e.button_index == MOUSE_BUTTON_MIDDLE: _rot = e.pressed
		elif e.button_index in [MOUSE_BUTTON_LEFT, MOUSE_BUTTON_RIGHT]:
			if e.pressed: _press = e.position; _moved = false; _drag = e.button_index == MOUSE_BUTTON_LEFT
			else:
				_drag = false
				if not _moved:
					var a := _army_at(e.position)
					if a and e.button_index == MOUSE_BUTTON_LEFT: army_clicked.emit(a); return
					var q := ray_pos(e.position); province_clicked.emit(prov_at(q.x, q.y), e.button_index == MOUSE_BUTTON_RIGHT)
	elif e is InputEventMouseMotion:
		if e.position.distance_to(_press) > 6: _moved = true
		if _drag and _moved:
			var k := dist * .00125; tfocus -= Vector3(e.relative.x * k, 0, e.relative.y * k * 1.2).rotated(Vector3.UP, yaw)
		elif _rot: yaw = clampf(yaw - e.relative.x * .004, -.9, .9)
		else:
			var q := ray_pos(e.position); var h := prov_at(q.x, q.y)
			if h != hover: hover = h; tmat.set_shader_parameter("hover", h); hovered.emit(h)

func _army_at(m: Vector2) -> int:
	var best := 0; var bd := 34.0
	for id in army_nodes:
		var n: Node3D = army_nodes[id].node
		if not n.visible: continue
		var p := n.global_position + Vector3(0, .5 * n.scale.x, 0)
		if cam.is_position_behind(p): continue
		var d := cam.unproject_position(p).distance_to(m)
		if d < bd: bd = d; best = id
	return best

func select(pid: int) -> void: selected = pid; tmat.set_shader_parameter("selected", pid)

# ------------------------------------------------------------------ datos -> mapa
func refresh() -> void:
	var s := G.sim
	for i in range(1, s.provs.size()):
		var p := s.provs[i]; var c := Color(0, 0, 0, 0)
		if p.owner:
			var r: Realm = s.realms[p.owner]; c = r.color; c.a = 1.0
			match mode:
				"opinion":
					if r.player: c = Color("3c6fb8")
					elif r.vassal_of == s.pr: c = Color("5aa0c8")
					else: var o := s.dip.opinion(r, s.R()) / 100.0; c = Color("b5382f").lerp(Color("c9b46a"), clampf(o + 1, 0, 1)) if o < 0 else Color("c9b46a").lerp(Color("3f9a4a"), clampf(o * 1.6, 0, 1))
				"terreno": c.a = 0.0
				"poblacion": c = Color("2a3350").lerp(Color("f0b24a"), clampf(s.pf(p) * p.dev / 60.0, 0, 1))
				"fe":
					var f: Dictionary = s.faith.get_(p.faith); c = Color("6b6258")
					if f.size(): var fc := Color(f.col); c = Color.from_hsv(fc.h, clampf(fc.s * 1.45 + .12, 0, 1), fc.v * .84)
				"nacion": if s.realms.has(p.nat): c = s.realms[p.nat].color
		elif mode == "poblacion" or mode == "opinion": c = Color(.3, .3, .3, 0)
		lut_img.set_pixel(i, 0, c)
		lut_img.set_pixel(i, 1, Color(1.0 if p.known else 0.0, 0, 1.0 if p.occ else 0.0, clampf((s.era - 5) * .2, 0, 1) * clampf(p.dev / 70.0, 0, 1)))
		lut_img.set_pixel(i, 2, s.realms[p.occ].color if p.occ and s.realms.has(p.occ) else Color.BLACK)
		var cx := int(p._pos.x / W * 65535.0); var cy := int(p._pos.y / H * 65535.0); lut_img.set_pixel(i, 3, Color8(cx >> 8, cx & 255, cy >> 8, cy & 255))
	lut_tex.update(lut_img); tmat.set_shader_parameter("political", {terreno=0.0}.get(mode, .85)); tmat.set_shader_parameter("era", s.era)
	# lo caro solo se rehace cuando cambia lo que muestra
	var kn := 0; var ow := 0
	for p in s.provs: if p: kn = kn * 31 + int(p.known); ow = ow * 31 + p.owner * 7 + int(p.dev / 6.0) + (50 if p.owner and s.realms[p.owner].capital == p.id else 0) + p.cave * 100
	var k1 := hash([s.get_instance_id(), kn, s.era, G.settings.quality]); var k2 := hash([k1, ow, s.band.pid if s.nomad() else 0, s.calam.last.size(), s.calam.plague.set.hash() if s.calam.plague.size() else 0])
	if k1 != _k1: _k1 = k1; _seen(); _woods()
	if k2 != _k2: _k2 = k2; _props()
	_labels(); _routes(); armies()
var _k1 := 0
var _k2 := 0

func _seen() -> void:
	seen_img.fill(Color.WHITE if G.sim.era >= 7 else Color.BLACK)
	if G.sim.era < 7:
		for p in G.sim.provs:
			if p and p.known:
				var r := int(8 + G.sim.era * 1.5 + sqrt(p._area) / 160.0); var c := Vector2i(int(p._pos.x / 16), int(p._pos.y / 16))
				for y in range(-r, r + 1):
					for x in range(-r, r + 1):
						var v := c + Vector2i(x, y)
						if v.x < 0 or v.y < 0 or v.x > 255 or v.y > 115: continue
						var k := clampf(1.3 - Vector2(x, y).length() / r, 0, 1)
						if k > seen_img.get_pixelv(v).r: seen_img.set_pixelv(v, Color(k, k, k))
	seen_tex.update(seen_img)

func _labels() -> void:
	for c in labels_node.get_children(): c.queue_free()
	var s := G.sim
	if mode == "fe":   # un rotulo por cada region grande que comparte creencia
		var seen := {}
		for i in range(1, s.provs.size()):
			if seen.has(i) or not s.provs[i].owner: continue
			var f: int = s.provs[i].faith; var comp := _region(i, func(q: Prov) -> bool: return q.owner > 0 and q.faith == f); seen.merge(comp)
			if comp.size() >= 3 and s.faith.get_(f).size(): _label(comp, s.faith.title(f), f == s.R().faith)
		return
	for r in s.alive_realms(): if r.provs.size(): _label(_region(r.capital, func(q: Prov) -> bool: return q.owner == r.id), T.s(r.name), r.player)
func _region(from: int, same: Callable) -> Dictionary:
	var comp := {}; var fr: Array = [from]
	while fr.size():
		var x: int = fr.pop_back()
		if comp.has(x): continue
		comp[x] = true
		for a in G.sim.provs[x]._adj: if not comp.has(a) and same.call(G.sim.provs[a]): fr.append(a)
	return comp
func _label(comp: Dictionary, nm: String, mine: bool) -> void:
	var s := G.sim; var c := Vector2.ZERO; var tot := 0.0; var kn := false
	for x in comp: var q := s.provs[x]; var w := sqrt(q._area); c += q._pos * w; tot += w; if q.known: kn = true
	if not kn: return
	c /= tot
	var mxx := 0.0; var mxy := 0.0; var myy := 0.0
	for x in comp: var d := s.provs[x]._pos - c; mxx += d.x * d.x; mxy += d.x * d.y; myy += d.y * d.y
	var ang := 0.0 if comp.size() < 2 else .5 * atan2(2 * mxy, mxx - myy)
	if ang > PI * .32 or ang < -PI * .32: ang = signf(ang) * PI * .32
	var span := 0.0
	for x in comp: span = maxf(span, absf((s.provs[x]._pos - c).rotated(-ang).x) + sqrt(s.provs[x]._area) / 14.0)
	var l := Label3D.new(); l.text = nm.to_upper(); l.font = Ui.title_font(); l.font_size = 72; l.outline_size = 14
	l.modulate = Color(1, .96, .85, .93) if not mine else Color(1, .87, .5); l.outline_modulate = Color(.05, .03, .02, .75)
	l.pixel_size = clampf(span * SX * 1.7 / (nm.length() * 52.0 + 30.0), .006, .05); l.rotation = Vector3(-PI / 2, -ang, 0); l.no_depth_test = true; l.render_priority = 5; l.outline_render_priority = 4
	l.position = Vector3(c.x * SX, 1.6, c.y * SX); l.double_sided = false; l.set_meta("sz", l.pixel_size); labels_node.add_child(l)

## arboles por terreno (se usa el nivel de detalle mas ligero)
const WOOD := {forest=["tr_oak0", "tr_oak1", "tr_birch0", "tr_oak2"], jungle=["tr_jungle0", "tr_jungle1", "tr_palm0", "tr_jungle1"], plains=["tr_oak0", "tr_bush0", "tr_birch1"], hills=["tr_oak1", "tr_cypress0", "tr_bush1"], mountain=["tr_pine0", "tr_pine1", "tr_pine2"], tundra=["tr_pine1", "tr_pine0"], steppe=["tr_acacia0", "tr_acacia1", "tr_bush1"], desert=["tr_palm0", "tr_palm1"]}
func _woods() -> void:
	for c in woods.get_children(): c.queue_free()
	var s := G.sim; var rn := RandomNumberGenerator.new(); var o := {}; var kd: float = [.8, 1.6, 2.4, 3.4][G.q()]
	for p in s.provs:
		if p == null or not p.known: continue
		rn.seed = p.id * 977; var wood: Array = WOOD[p._ter] if not (absf(p._lat) > 50 and p._ter in ["forest", "plains", "hills"]) else ["tr_pine0", "tr_pine1", "tr_birch0"]
		for i in int({forest=34, jungle=44, tundra=6, plains=8, hills=15, mountain=12, steppe=4, desert=1}[p._ter] * kd):
			var q := p._pos + Vector2(rn.randfn(0, 1), rn.randfn(0, 1)) * sqrt(p._area) / 24.0; var t := Transform3D(Basis().rotated(Vector3.UP, rn.randf() * TAU).scaled(Vector3.ONE * rn.randf_range(.17, .30)), Vector3.ZERO); var k: String = wood[rn.randi() % wood.size()]
			if prov_at(q.x, q.y) != p.id or q.distance_to(p._pos) < 9: continue
			t.origin = to3(q, -.01); o.get_or_add(k, []).append(t)
	Scatter.plant(woods, o, 32.0, [0, 0, 105.0], true, 2)
func _props() -> void:
	for c in props.get_children(): c.queue_free()
	var s := G.sim; var rn := RandomNumberGenerator.new()
	for p in s.provs:
		if p == null or not p.known: continue
		rn.seed = p.id * 977
		if p.owner:
			var cap: bool = s.realms[p.owner].capital == p.id; var big := cap or p.dev > 38; var sc := clampf(.42 + p.dev / 95.0 + (.12 if cap else 0.0), .42, 1.05); if big: sc *= .72
			sc = minf(sc, sqrt(p._area) * SX * .55 / (2.9 if big else 1.6)); var y := 0.0
			for a in 6: var v := Vector2.from_angle(a * TAU / 6) * sc * 7.0; y = maxf(y, to3(p._pos + v).y) if prov_at(p._pos.x + v.x, p._pos.y + v.y) else y
			var n := Node3D.new(); n.position = Vector3(p._pos.x * SX, maxf(y - .02, to3(p._pos).y), p._pos.y * SX); n.rotation.y = rn.randf() * TAU; n.scale = Vector3.ONE * sc; props.add_child(n); var ms := Mat.model("map%d_%d" % [s.era, 1 if big else 0]); var rg := [0.0, 20.0, 46.0, 170.0]
			for l in 3: var mi := MeshInstance3D.new(); mi.mesh = ms.lod(l); mi.visibility_range_begin = rg[l]; mi.visibility_range_end = rg[l + 1]; n.add_child(mi)
		if p.cave == 2: _marker(p, "cave-entrance", Color("ffd98a"))
	for c in s.calam.last: if s.provs[c.pid].known and s.year - c.y < 5: _marker(s.provs[c.pid], CourtDB.BAD[c.k].icon, Color("ff8a5a"))
	if s.calam.plague.size(): for q in s.calam.plague.set: if s.provs[q].known: _marker(s.provs[q], "virus", Color("a8e06a"), .8)
	if s.nomad(): _marker(s.provs[s.band.pid], "campfire", Color("ffb050"), 1.5)
	if s.era >= 3: _roads()

## caminos entre provincias vecinas del mismo dueno
func _roads() -> void:
	var s := G.sim; var st := SurfaceTool.new(); st.begin(Mesh.PRIMITIVE_TRIANGLES); var any := false; var w: float = [0, 0, 0, .020, .026, .026, .028, .034, .040, .040, .034][s.era]; var nz := FastNoiseLite.new(); nz.frequency = .02
	for p in s.provs:
		if p == null or not p.known or p.owner == 0: continue
		for a in p._adj:
			if a < p.id or s.provs[a].owner != p.owner: continue
			var A := p._pos; var B: Vector2 = s.provs[a]._pos; var L := A.distance_to(B); if L > 260: continue
			var n := maxi(4, int(L / 2.5)); var o := (B - A).orthogonal().normalized(); var pts := []; var ok := true
			for i in n + 1: var u := float(i) / n; var q := A.lerp(B, u) + o * nz.get_noise_2d(A.x + u * L, p.id * 13.0) * minf(L * .16, 14.0) * sin(u * PI); pts.append(q); ok = ok and prov_at(q.x, q.y) > 0
			if not ok: continue
			for i in n:
				var d: Vector2 = (pts[i + 1] - pts[i]).orthogonal().normalized() * w; var D := Vector3(d.x, 0, d.y); var P := to3(pts[i], .022); var Q := to3(pts[i + 1], .022); var v0: float = i * .2; var v1 := v0 + .2
				for x in [[P - D, 0, v0], [P + D, 1, v0], [Q + D, 1, v1], [P - D, 0, v0], [Q + D, 1, v1], [Q - D, 0, v1]]: st.set_normal(Vector3.UP); st.set_uv(Vector2(x[1], x[2])); st.add_vertex(x[0])
			any = true
	if not any: return
	var m := StandardMaterial3D.new(); m.albedo_color = Color([ "", "", "", "a08458", "b8ac94", "a08c6a", "a89878", "8f8a82", "4a4c50", "5a646e", "6a7ad0"][s.era]); m.roughness = .95; m.cull_mode = BaseMaterial3D.CULL_DISABLED; m.render_priority = 1
	if s.era >= 9: m.emission_enabled = true; m.emission = m.albedo_color; m.emission_energy_multiplier = .5
	var mi := MeshInstance3D.new(); mi.mesh = st.commit(); mi.material_override = m; mi.visibility_range_end = 0.0; mi.cast_shadow = GeometryInstance3D.SHADOW_CASTING_SETTING_OFF; props.add_child(mi)

func _multi(m: Mesh, t: Array) -> MultiMeshInstance3D:
	var mm := MultiMesh.new(); mm.transform_format = MultiMesh.TRANSFORM_3D; mm.mesh = m; mm.instance_count = t.size()
	for i in t.size(): mm.set_instance_transform(i, t[i])
	var n := MultiMeshInstance3D.new(); n.multimesh = mm; n.visibility_range_end = 150.0; return n

func _marker(p: Prov, icon: String, col: Color, sz := 1.0) -> void:
	var sp := Sprite3D.new(); sp.texture = Ico.tex(icon); sp.modulate = col; sp.billboard = BaseMaterial3D.BILLBOARD_ENABLED; sp.fixed_size = true; sp.pixel_size = .00032 * sz; sp.no_depth_test = true; sp.render_priority = 6
	sp.position = to3(p._pos, 1.4); props.add_child(sp)

# ------------------------------------------------------------------ rutas y ejercitos
func sea_pts(a: int, b: int) -> PackedVector2Array:
	var s := G.sim; var out := PackedVector2Array()
	for l in s.provs[a]._sea:
		if l[0] == b:
			var r: Array = Sim.world.sea[l[2]][3]
			for i in range(0, r.size(), 2): out.append(Vector2(r[i], r[i + 1]))
			if int(Sim.world.sea[l[2]][0]) != a: out.reverse()
			return out
	return out
func path_pts(path: Array) -> PackedVector2Array:
	var s := G.sim; var out := PackedVector2Array([s.provs[path[0]]._pos])
	for i in path.size() - 1:
		var a := s.provs[path[i]]; var b := s.provs[path[i + 1]]
		if not a._adj.has(b.id): out.append(a._port); out.append_array(sea_pts(a.id, b.id)); out.append(b._port)
		out.append(b._pos)
	return out
func _routes() -> void:
	for c in routes_node.get_children(): c.queue_free()
	boats.clear(); var s := G.sim; _rdist = dist; var rw := clampf(dist * .0016, .03, .2)
	for rt in s.R().routes:
		if rt.path.size() < 2: continue
		var pts := path_pts(rt.path); routes_node.add_child(_line(pts, Color(1, .84, .46, .8), rw, true))
		var b := Node3D.new(); var bw := Models.unit("boat%d" % s.era, 30.0); var wg := Models.unit("wagon%d" % s.era, 30.0); wg.scale = Vector3.ONE * 1.3; b.add_child(bw); b.add_child(wg); bw.visible = false; b.scale = Vector3.ONE * .5; routes_node.add_child(b); boats.append({n=b, bt=bw, wg=wg, p=pts, t=randf(), len=_plen(pts)})
func _plen(p: PackedVector2Array) -> float:
	var l := 0.0
	for i in p.size() - 1: l += p[i].distance_to(p[i + 1])
	return maxf(l, 1.0)
func _line(pts: PackedVector2Array, col: Color, w: float, dash := false) -> MeshInstance3D:
	var im := ImmediateMesh.new(); var m := StandardMaterial3D.new(); m.shading_mode = BaseMaterial3D.SHADING_MODE_UNSHADED; m.albedo_color = col; m.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA; m.no_depth_test = true; m.render_priority = 2; m.cull_mode = BaseMaterial3D.CULL_DISABLED
	im.surface_begin(Mesh.PRIMITIVE_TRIANGLES, m)
	for i in pts.size() - 1:
		var a := pts[i]; var b := pts[i + 1]; if a.distance_to(b) > 1500: continue
		var n := maxi(1, int(a.distance_to(b) / 4.0))
		for k in n:
			if dash and k % 2: continue
			var p := a.lerp(b, float(k) / n); var q := a.lerp(b, float(k + 1) / n); var d := (q - p).orthogonal().normalized() * w
			var A := to3(p, .12); var B := to3(q, .12); var D := Vector3(d.x, 0, d.y)
			for v in [A - D, A + D, B + D, A - D, B + D, B - D]: im.surface_add_vertex(v)
	im.surface_end()
	var mi := MeshInstance3D.new(); mi.mesh = im; mi.cast_shadow = GeometryInstance3D.SHADOW_CASTING_SETTING_OFF; return mi

func armies() -> void:
	var s := G.sim
	for id in army_nodes.keys(): if not s.armies.has(id): army_nodes[id].node.queue_free(); army_nodes.erase(id)
	for a in s.armies.values():
		if not army_nodes.has(a.id):
			var r: Realm = s.realms[a.realm]; var n := Node3D.new(); add_child(n)
			var un: Dictionary = r.uniform if r.uniform.size() else Heraldry.default_uniform(r.flag); var cul: String = s.provs[r.capital]._cul if r.capital else "latin"; var fg := []; var tot := maxf(.1, a.size())
			for k in [3, 5, 6, 6][G.q()]:
				var u := "inf"; var f: float = (k + .5) / 6.0 * tot
				for z in ["inf", "rng", "cav", "art"]:
					if f < a.units.get(z, 0.0): u = z; break
					f -= a.units.get(z, 0.0)
				var so: Node3D = Models.unit("siege%d" % s.era, 60.0) if u == "art" else Models.soldier(s.era, un, u, Folk.IDLE, cul, fmod(k * .371 + a.id * .13, 1.0)); so.scale = Vector3.ONE * (5.0 if u != "art" else 2.4); so.position = Vector3(-.62 + (k % 3) * .62, 0, .55 - (k / 3) * .8); n.add_child(so); if u != "art": fg.append(so)
			var fl := MeshInstance3D.new(); fl.mesh = Models.banner(r.flag); fl.position = Vector3(0, 0, .15); n.add_child(fl)
			var lb := Label3D.new(); lb.font = Ui.bold_font(); lb.font_size = 44; lb.outline_size = 14; lb.billboard = BaseMaterial3D.BILLBOARD_ENABLED; lb.fixed_size = true; lb.pixel_size = .00042; lb.no_depth_test = true; lb.render_priority = 8; lb.outline_render_priority = 7; lb.position = Vector3(0, 3.0, 0); n.add_child(lb)
			var ring := MeshInstance3D.new(); var tm := TorusMesh.new(); tm.inner_radius = 1.0; tm.outer_radius = 1.18; ring.mesh = tm; ring.material_override = Models.glow(Color("ffd766")); ring.visible = false; ring.scale.y = .2; n.add_child(ring)
			n.position = to3(s.provs[a.pid]._pos, 0) + Vector3(1.35, 0, 1.0); army_nodes[a.id] = {node=n, men=fg, go=false, label=lb, ring=ring, path=null}
		var d: Dictionary = army_nodes[a.id]; var p := s.provs[a.pid]
		d.label.text = T.num(s.war.men_of(a)); d.label.modulate = Color("9fe0a0") if a.realm == s.pr else (Color("ff9a8a") if s.dip.at_war(a.realm, s.pr) else Color("e8dcc0"))
		d.node.visible = p.known; d.ring.visible = a.id == sel_army
		var pos := p._pos
		if a.path.size() and a.prog > 0:
			var st := path_pts([a.pid, a.path[0]]); pos = _along(st, a.prog)
		d["to"] = to3(pos) + Vector3(1.35, 0, 1.0)
		if d.path: d.path.queue_free(); d.path = null
		if a.id == sel_army and a.path.size(): d.path = _line(path_pts([a.pid] + a.path), Color(1, .9, .5, .9), clampf(dist * .0022, .05, .3)); add_child(d.path)
func _along(pts: PackedVector2Array, t: float) -> Vector2:
	var l := _plen(pts) * clampf(t, 0, 1)
	for i in pts.size() - 1:
		var d := pts[i].distance_to(pts[i + 1])
		if l <= d: return pts[i].lerp(pts[i + 1], l / maxf(d, .001))
		l -= d
	return pts[-1]
func _anim(dt: float) -> void:
	var k := clampf(dist / 42.0, .42, 2.6)
	for id in army_nodes:
		var d: Dictionary = army_nodes[id]; var n: Node3D = d.node
		if d.has("to"):
			var to: Vector3 = d.to
			var go := n.position.distance_to(to) > .06
			if go: n.position = n.position.lerp(to, 1.0 - exp(-dt * 3.0))
			if go != d.go: d.go = go; for m in d.men: Models.act(m, Folk.MARCH if go else Folk.IDLE)
		n.scale = Vector3.ONE * k * .55; d.label.scale = Vector3.ONE / (k * .55)
	for b in boats:
		b.t = fposmod(b.t + dt * 9.0 / b.len, 2.0); var u: float = b.t if b.t < 1 else 2.0 - b.t
		var p := _along(b.p, u); var q := _along(b.p, clampf(u + (.01 if b.t < 1 else -.01), 0, 1)); b.n.position = to3(p, .02); var wet := height_at(p.x, p.y) < 0
		if b.get("wet", not wet) != wet: b["wet"] = wet; b.bt.visible = wet; b.wg.visible = not wet
		if p.distance_to(q) > .01: b.n.rotation.y = atan2(q.x - p.x, q.y - p.y)
		b.n.scale = Vector3.ONE * clampf(k * .55, .3, 1.1)
	labels_node.visible = dist > 26
	for l in labels_node.get_children():
		var w: float = l.get_meta("sz") * l.text.length() * 52.0 / dist
		l.modulate.a = clampf((w - .035) * 22.0, 0, 1) * clampf((dist - 26) / 20.0, 0, .95); l.outline_modulate.a = l.modulate.a * .8; l.visible = l.modulate.a > .02
	if G.sim and routes_node.get_child_count() and (dist > _rdist * 1.5 or dist < _rdist / 1.5): _routes()
	_lights_t += dt; var nl := .35 + .25 * sin(_lights_t * .05) if G.sim and G.sim.era >= 6 else 0.0; tmat.set_shader_parameter("night", nl); sun.light_energy = 1.45 - nl * .45 
