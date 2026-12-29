class_name View3D
extends SubViewportContainer
## Pequeno escaparate 3D giratorio (soldados, barcos, edificios).
var vp: SubViewport
var root: Node3D
var spin := .5
func _init(sz: Vector2, dist := 4.0, h := 1.0) -> void:
	custom_minimum_size = sz; stretch = true; vp = SubViewport.new(); vp.size = Vector2i(sz); vp.own_world_3d = true; vp.transparent_bg = true; vp.msaa_3d = Viewport.MSAA_4X; add_child(vp); root = Node3D.new(); vp.add_child(root)
	var c := Camera3D.new(); c.fov = 30; vp.add_child(c); c.position = Vector3(0, h + dist * .22, dist); c.look_at_from_position(c.position, Vector3(0, h * .5, 0)); var l := DirectionalLight3D.new(); l.rotation_degrees = Vector3(-42, -38, 0); l.light_energy = 1.5; l.light_color = Color("ffe9c8"); l.shadow_enabled = true; vp.add_child(l)
	var e := WorldEnvironment.new(); var n := Environment.new(); n.background_mode = Environment.BG_CLEAR_COLOR; n.ambient_light_source = Environment.AMBIENT_SOURCE_COLOR; n.ambient_light_color = Color("9fb2cc"); n.ambient_light_energy = .6; n.tonemap_mode = Environment.TONE_MAPPER_ACES; e.environment = n; vp.add_child(e)
func put(meshes: Array) -> void:
	for c in root.get_children(): c.queue_free()
	for m in meshes: var i := MeshInstance3D.new(); i.mesh = m[0]; i.position = m[1]; root.add_child(i)
func _process(d: float) -> void: root.rotation.y += d * spin
