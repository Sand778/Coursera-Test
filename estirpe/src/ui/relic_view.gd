class_name RelicView
extends SubViewportContainer
## Vitrina 3D: una reliquia que gira despacio y se puede mover con el raton. thumb() da la version fija, en cache.
var yaw := .5
var tilt := .22
var zoom := 1.0
var hold := false
var room: Room
var kind := ""

class Room extends SubViewport:
	var cam := Camera3D.new(); var it := MeshInstance3D.new(); var box := AABB()
	func _init(sz: Vector2i) -> void:
		size = sz; own_world_3d = true; world_3d = World3D.new(); transparent_bg = true; gui_disable_input = true; msaa_3d = Viewport.MSAA_4X; positional_shadow_atlas_size = 1024; positional_shadow_atlas_quad_0 = Viewport.SHADOW_ATLAS_QUADRANT_SUBDIV_1
		var e := Environment.new(); e.background_mode = Environment.BG_COLOR; e.background_color = Color(0, 0, 0, 0); e.ambient_light_source = Environment.AMBIENT_SOURCE_COLOR; e.ambient_light_color = Color("a89c90"); e.ambient_light_energy = .35; e.tonemap_mode = Environment.TONE_MAPPER_ACES; e.tonemap_exposure = 1.05
		var sky := Sky.new(); var sm := ProceduralSkyMaterial.new(); sm.sky_top_color = Color("e4e8f0"); sm.sky_horizon_color = Color("8a6a4a"); sm.ground_bottom_color = Color("20160f"); sm.ground_horizon_color = Color("6a4c34"); sky.sky_material = sm; sky.radiance_size = Sky.RADIANCE_SIZE_128; e.sky = sky; e.reflected_light_source = Environment.REFLECTION_SOURCE_SKY
		cam.environment = e; cam.fov = 26; cam.near = .05; cam.far = 12; add_child(cam); add_child(it)
		var k := SpotLight3D.new(); k.position = Vector3(1.3, 2.2, 1.7); k.light_color = Color("fff0d8"); k.light_energy = 5.0; k.spot_range = 7; k.spot_angle = 30; k.spot_attenuation = .5; k.shadow_enabled = true; k.shadow_bias = .03; k.shadow_blur = 1.4; add_child(k); k.look_at_from_position(k.position, Vector3(0, .35, 0))
		for l in [[Color("ffb870"), 1.4, Vector3(-1.5, .9, -1.2)], [Color("9fc0ff"), 1.0, Vector3(1.6, .6, -1.3)], [Color("c8d4ff"), .35, Vector3(-1.4, .5, 1.8)]]: var o := OmniLight3D.new(); o.light_color = l[0]; o.light_energy = l[1]; o.position = l[2]; o.omni_range = 5; add_child(o)
	func show_(k: String) -> void:
		var m := Mat.model("rel_" + k); it.mesh = m.lod(0) if m else null; box = it.mesh.get_aabb() if m else AABB(Vector3(-.3, 0, -.3), Vector3(.6, .6, .6))
	func look(yaw_: float, tilt_: float, zoom_: float) -> void:
		it.rotation.y = yaw_; var c := Vector3(0, box.position.y + box.size.y * .5, 0); var h := maxf(box.size.y * 1.12, Vector2(box.size.x, box.size.z).length() * .98 * float(size.y) / size.x) * .5 / tan(deg_to_rad(13.0)) * zoom_ + .28
		cam.position = c + Vector3(0, sin(tilt_), cos(tilt_)) * h; cam.look_at(c)

static func make(k: String, sz: Vector2) -> RelicView:
	var v := RelicView.new(); v.kind = k; v.custom_minimum_size = sz; v.stretch = true; v.mouse_default_cursor_shape = Control.CURSOR_DRAG; v.tooltip_text = T.s("Arrastra para girar; rueda para acercar|Drag to turn; wheel to zoom"); v.room = Room.new(Vector2i(sz)); v.add_child(v.room); return v
func _ready() -> void: room.show_(kind); room.look(yaw, tilt, zoom); room.render_target_update_mode = SubViewport.UPDATE_ONCE if HumanView.still else SubViewport.UPDATE_WHEN_VISIBLE
func _process(dt: float) -> void:
	if HumanView.still or not is_visible_in_tree(): return
	if not hold: yaw += dt * .45
	room.look(yaw, tilt, zoom)
func _gui_input(e: InputEvent) -> void:
	if e is InputEventMouseButton:
		if e.button_index == MOUSE_BUTTON_LEFT: hold = e.pressed
		elif e.pressed and e.button_index == MOUSE_BUTTON_WHEEL_UP: zoom = maxf(.55, zoom * .92); accept_event()
		elif e.pressed and e.button_index == MOUSE_BUTTON_WHEEL_DOWN: zoom = minf(1.3, zoom / .92); accept_event()
	elif e is InputEventMouseMotion and hold: yaw += e.relative.x * .011; tilt = clampf(tilt + e.relative.y * .006, -.1, 1.1); accept_event()

## --- miniaturas ---
static var cache := {}
static var jobs: Array = []
static var maker: Maker
class Maker extends Node:
	var r: Room; var cur := ""; var wait := 0; var who := []
	func _init() -> void: process_mode = Node.PROCESS_MODE_ALWAYS
	func _process(_d: float) -> void:
		if cur:
			wait -= 1
			if wait > 0: return
			var im := r.get_texture().get_image()
			if im and not im.is_empty(): im.convert(Image.FORMAT_RGBA8); im.generate_mipmaps(); RelicView.cache[cur] = ImageTexture.create_from_image(im)
			for w in who: if is_instance_valid(w) and RelicView.cache.has(cur): w.texture = RelicView.cache[cur]
			cur = ""; who = []
		if RelicView.jobs.size():
			if r == null: r = Room.new(Vector2i(256, 256)); add_child(r)
			cur = RelicView.jobs[0][0]; for j in RelicView.jobs: if j[0] == cur: who.append(j[1])
			RelicView.jobs = RelicView.jobs.filter(func(j): return j[0] != cur); r.show_(cur); r.look(.5, .22, 1.0); r.render_target_update_mode = SubViewport.UPDATE_ONCE; wait = 2
static func thumb(k: String, px: float) -> TextureRect:
	var t := TextureRect.new(); t.custom_minimum_size = Vector2(px, px); t.expand_mode = TextureRect.EXPAND_IGNORE_SIZE; t.stretch_mode = TextureRect.STRETCH_KEEP_ASPECT_CENTERED; t.texture_filter = CanvasItem.TEXTURE_FILTER_LINEAR_WITH_MIPMAPS
	if cache.has(k): t.texture = cache[k]
	else:
		if maker == null or not is_instance_valid(maker): maker = Maker.new(); Main.me.add_child(maker)
		jobs.append([k, t])
	return t
