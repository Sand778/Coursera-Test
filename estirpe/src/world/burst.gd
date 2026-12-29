class_name Burst
extends MultiMeshInstance3D
## Nube de polvo o humo que sale de golpe y se deshace. Todo el movimiento lo hace la tarjeta grafica.
var m := ShaderMaterial.new()
var life := 1.6
var age := 1.0
func _init(c: Color, n: int, life_: float, sz: float, box := Vector3(.8, .05, 1.7)) -> void:
	life = life_; m.shader = load("res://shaders/burst.gdshader"); m.set_shader_parameter("noise", Mat.noise()); m.set_shader_parameter("col", c); m.set_shader_parameter("size", sz); m.set_shader_parameter("box", box); material_override = m
	var mm := MultiMesh.new(); mm.transform_format = MultiMesh.TRANSFORM_3D; mm.use_custom_data = true; mm.mesh = QuadMesh.new(); mm.instance_count = n; mm.custom_aabb = AABB(-box - Vector3.ONE, box * 2 + Vector3.ONE * 3)
	for i in n: mm.set_instance_custom_data(i, Color(randf(), randf(), randf(), randf()))
	multimesh = mm; cast_shadow = GeometryInstance3D.SHADOW_CASTING_SETTING_OFF; visible = false
func fire() -> void: age = 0.0; visible = true
func _process(dt: float) -> void:
	if not visible: return
	age += dt / life; m.set_shader_parameter("age", age); visible = age < 1.0
