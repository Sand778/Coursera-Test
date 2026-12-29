class_name Models
## Acceso a los modelos del juego (creados con tools/forge): edificios por linea y era, vehiculos, tropa, estandartes.
const HATS := ["Según la era|By era","Casco con penacho|Crested helm","Sombrero ancho|Wide hat","Gorra alta|Tall cap","Capucha|Hood","Corona de laurel|Laurel wreath"]
static var cache := {}
static var _keys := {}
## nombre del modelo de un edificio; st = estilo de la cultura (solo cambia las casas)
static func key(l: String, e: int, vr := 0, st := 0) -> String:
	var k := "%s%d_%d_%d" % [l, e, vr % 6, st]
	if not _keys.has(k):
		var out := ""
		if l == "home" and st > 0: out = "home%d_%d%d" % [e, st, vr % 3]
		if out == "" or not has(out):
			out = "%s%d_%d" % [l, e, vr % 3]
			if not has(out): out = "%s%d_%d" % [l, e, vr % 2]
			if not has(out): out = "%s%d_0" % [l, e]
		_keys[k] = out
	return _keys[k]
static func has(n: String) -> bool: return ResourceLoader.exists("res://gen/models/%s.res" % n)
static func building(l: String, e: int, vr := 0, st := 0, lod := 0) -> ArrayMesh: var m := Mat.model(key(l, e, vr, st)); return m.lod(lod) if m else ArrayMesh.new()
static func mesh(n: String, lod := 0) -> ArrayMesh: var m := Mat.model(n); return m.lod(lod) if m else ArrayMesh.new()
## nodo con dos niveles de detalle que cambian con la distancia
static func lodded(n: String, near := 26.0) -> Node3D:
	var r := Node3D.new(); var m := Mat.model(n); if m == null: return r
	var a := MeshInstance3D.new(); a.mesh = m.lod(0); a.visibility_range_end = near; r.add_child(a); var b := MeshInstance3D.new(); b.mesh = m.lod(1); b.visibility_range_begin = near; r.add_child(b); return r
## vehiculo o barco suelto, mirando a +z
static func unit(n: String, near := 14.0) -> Node3D: return lodded(n, near)
static func glow(c: Color, depth := false) -> StandardMaterial3D:
	var m := StandardMaterial3D.new(); m.shading_mode = BaseMaterial3D.SHADING_MODE_UNSHADED; m.albedo_color = c; m.no_depth_test = not depth; m.render_priority = 3; m.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA; return m

## figura completa: cuerpo, tocado y montura. u = "inf", "rng" o "cav"
static func soldier(e: int, un: Dictionary, u := "inf", an := 0, cul := "latin", seed_ := .3) -> Node3D:
	var r := Node3D.new()
	if u == "cav" and (e < 2 or e > 7):
		if e < 2: u = "inf"
		else: r.add_child(unit("siege%d" % e)); return r
	var m := Folk.troop(un, Folk.weap(e, u), cul, true); var y := 0.0; var a2 := an
	if u == "cav":
		var hm := Folk.beast("horse").duplicate(); hm.set_shader_parameter("single", true); var h := Folk.one("q_horse%s" % ["", "2", "3"][int(seed_ * 97) % 3], hm, an, seed_); r.add_child(h); var sd := Folk.one("q_saddle", m, 0, seed_); sd.set_instance_shader_parameter("solo", Vector4(0, 0, seed_, 0)); r.add_child(sd); y = .098; a2 = Folk.RIDE
	for n in ["so%d_%s" % [e, u], Folk.hat_name(e, int(un.get("hat", 0)))]: var f := Folk.one(n, m, a2, seed_); f.position.y = y; r.add_child(f)
	return r
static func citizen(e: int, v: int, cul := "latin", an := 0) -> Node3D: var m := Folk.civil(e, cul).duplicate(); m.set_shader_parameter("single", true); var r := Node3D.new(); r.add_child(Folk.one("ci%d_%d" % [e, v % 6], m, an, fmod(v * .37 + .1, 1.0))); return r
## cambia la animacion de una figura ya creada
static func act(n: Node3D, an: int, sp := 1.0) -> void:
	for c in n.get_children():
		if c is MeshInstance3D: var s = c.get_instance_shader_parameter("solo"); if s is Vector4 and s.w > 0.0: s.y = Folk.RIDE if s.y == Folk.RIDE else an; s.w = sp; c.set_instance_shader_parameter("solo", s)

## estandarte con la bandera de la casa
static func banner(f: Dictionary) -> Mesh:
	var k := "ban%d" % f.hash()
	if cache.has(k): return cache[k]
	Mat.ready(); var am := ArrayMesh.new(); var pole := CylinderMesh.new(); pole.top_radius = .028; pole.bottom_radius = .035; pole.height = 2.6; pole.radial_segments = 8; var ball := SphereMesh.new(); ball.radius = .07; ball.height = .14; ball.radial_segments = 10; ball.rings = 6
	for it in [[pole, Vector3(0, 1.3, 0), "5b4030", 0.0], [ball, Vector3(0, 2.64, 0), "d8b25a", .9]]:
		var ar: Array = it[0].get_mesh_arrays(); var v: PackedVector3Array = ar[0]
		for i in v.size(): v[i] += it[1]
		ar[0] = v; am.add_surface_from_arrays(Mesh.PRIMITIVE_TRIANGLES, ar); var sm := StandardMaterial3D.new(); sm.albedo_color = Color(it[2]); sm.metallic = it[3]; sm.roughness = .35 if it[3] else .8; am.surface_set_material(am.get_surface_count() - 1, sm)
	var st := SurfaceTool.new(); st.begin(Mesh.PRIMITIVE_TRIANGLES); var nx := 14; var ny := 6
	for j in ny + 1: for i in nx + 1: st.set_uv(Vector2(float(i) / nx, float(j) / ny)); st.set_normal(Vector3(0, 0, 1)); st.add_vertex(Vector3(.03 + 1.35 * i / nx, 2.5 - .9 * j / ny, 0))
	for j in ny: for i in nx: var a := j * (nx + 1) + i; for q in [a, a + 1, a + nx + 1, a + 1, a + nx + 2, a + nx + 1]: st.add_index(q)
	st.commit(am); am.surface_set_material(2, FlagView.mat_of(f, true)); cache[k] = am; return am
