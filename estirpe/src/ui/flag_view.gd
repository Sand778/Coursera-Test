class_name FlagView
extends ColorRect
## Bandera dibujada en GPU. FlagView.make(flag, Vector2(90, 60))
var flag := {}
static var _m := {}
static func mat_of(f: Dictionary, spatial := false) -> ShaderMaterial:
	var k := "%d_%s" % [f.hash(), spatial]
	if _m.has(k): return _m[k]
	var m := ShaderMaterial.new(); m.shader = load("res://shaders/flag3d.gdshader" if spatial else "res://shaders/flag2d.gdshader"); fill(m, f)
	if _m.size() > 400: _m.clear()
	_m[k] = m
	return m
static func fill(m: ShaderMaterial, f: Dictionary) -> void:
	for p in [["pat", int(f.pat)], ["ca", Color(f.a)], ["cb", Color(f.b)], ["cc", Color(f.c)], ["ec", Color(f.ec)], ["es", f.es], ["epos", Vector2(f.get("ex", .5), f.get("ey", .5))], ["has_em", f.em != ""]]: m.set_shader_parameter(p[0], p[1])
	if f.em != "": m.set_shader_parameter("em", Ico.tex(f.em))
static func make(f: Dictionary, sz: Vector2) -> FlagView:
	var v := FlagView.new(); v.custom_minimum_size = sz; v.set_flag(f); v.mouse_filter = Control.MOUSE_FILTER_IGNORE; return v
func set_flag(f: Dictionary) -> void: flag = f; material = FlagView.mat_of(f)
