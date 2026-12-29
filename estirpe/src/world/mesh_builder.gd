class_name MB
## Constructor de mallas low-poly con color por vertice. Superficie 0: mate, 1: emisiva.
var v := [PackedVector3Array(), PackedVector3Array()]
var n := [PackedVector3Array(), PackedVector3Array()]
var c := [PackedColorArray(), PackedColorArray()]
var gl := 0
var off := Vector3.ZERO
var rot := 0.0
var sc := 1.0
static var _cols := {}
static func col(h: String) -> Color:
	if not _cols.has(h): var c0 := Color(h); c0.s *= .86; c0.v *= .90; _cols[h] = c0.srgb_to_linear()
	return _cols[h]
func _t(p: Vector3) -> Vector3: return (p * sc).rotated(Vector3.UP, rot) + off
func tri(a: Vector3, b: Vector3, d: Vector3, k: Color) -> void:
	a = _t(a); b = _t(b); d = _t(d); var m := (d - a).cross(b - a).normalized()
	for p in [a, b, d]: v[gl].append(p); n[gl].append(m); c[gl].append(k)
func quad(a: Vector3, b: Vector3, d: Vector3, e: Vector3, k: Color) -> void: tri(a, b, d, k); tri(a, d, e, k)
## caja con base en y
func b(x: float, y: float, z: float, w: float, h: float, d: float, h_: String, r := 0.0) -> MB:
	var k := col(h_); var P := []
	for s in [[-1,0,-1],[1,0,-1],[1,0,1],[-1,0,1],[-1,1,-1],[1,1,-1],[1,1,1],[-1,1,1]]:
		P.append(Vector3(s[0] * w * .5, s[1] * h, s[2] * d * .5).rotated(Vector3.UP, r) + Vector3(x, y, z))
	quad(P[4], P[5], P[6], P[7], k); quad(P[3], P[7], P[6], P[2], k * .94); quad(P[1], P[5], P[4], P[0], k * .9); quad(P[0], P[4], P[7], P[3], k * .86); quad(P[2], P[6], P[5], P[1], k * .97)
	return self
## tejado a dos aguas, cumbrera en x
func r(x: float, y: float, z: float, w: float, h: float, d: float, h_: String, turn := false, gable := "") -> MB:
	var k := col(h_); var g := col(gable) if gable != "" else k * .85; var a := PI / 2 if turn else 0.0; var o := Vector3(x, y, z)
	var A := Vector3(-w / 2, 0, -d / 2).rotated(Vector3.UP, a) + o; var B := Vector3(w / 2, 0, -d / 2).rotated(Vector3.UP, a) + o; var C := Vector3(w / 2, 0, d / 2).rotated(Vector3.UP, a) + o; var D := Vector3(-w / 2, 0, d / 2).rotated(Vector3.UP, a) + o
	var E := Vector3(-w / 2, h, 0).rotated(Vector3.UP, a) + o; var F := Vector3(w / 2, h, 0).rotated(Vector3.UP, a) + o
	quad(D, E, F, C, k); quad(B, F, E, A, k * .88); tri(A, E, D, g); tri(C, F, B, g); return self
## piramide
func p(x: float, y: float, z: float, w: float, h: float, d: float, h_: String, r := 0.0) -> MB:
	var k := col(h_); var o := Vector3(x, y, z); var t := o + Vector3(0, h, 0); var q := []
	for s in [[-1,-1],[1,-1],[1,1],[-1,1]]: q.append(Vector3(s[0] * w / 2, 0, s[1] * d / 2).rotated(Vector3.UP, r) + o)
	for i in 4: tri(q[(i + 1) % 4], t, q[i], k * (1.0 - i * .05))
	return self
## cilindro / cono (r0 base, r1 arriba)
func cy(x: float, y: float, z: float, r0: float, r1: float, h: float, h_: String, m := 10, cap := true) -> MB:
	var k := col(h_); var o := Vector3(x, y, z)
	for i in m:
		var a := TAU * i / m; var e := TAU * (i + 1) / m; var sh := .88 + .12 * cos(a - .8)
		var A := o + Vector3(cos(a) * r0, 0, sin(a) * r0); var B := o + Vector3(cos(e) * r0, 0, sin(e) * r0); var C := o + Vector3(cos(e) * r1, h, sin(e) * r1); var D := o + Vector3(cos(a) * r1, h, sin(a) * r1)
		if r1 > .001: quad(A, D, C, B, k * sh)
		else: tri(A, D, B, k * sh)
		if cap and r1 > .001: tri(D, o + Vector3(0, h, 0), C, k)
	return self
## cupula o esfera
func s(x: float, y: float, z: float, r_: float, h_: String, full := false, m := 10, sy := 1.0) -> MB:
	var k := col(h_); var o := Vector3(x, y, z); var rs := 4 if not full else 7; var a0 := 0.0 if not full else -PI / 2
	for j in rs:
		var u := a0 + (PI / 2 - a0) * j / rs; var w := a0 + (PI / 2 - a0) * (j + 1) / rs
		for i in m:
			var a := TAU * i / m; var e := TAU * (i + 1) / m
			var f := func(t: float, q: float) -> Vector3: return o + Vector3(cos(q) * cos(t) * r_, sin(t) * r_ * sy, sin(q) * cos(t) * r_)
			quad(f.call(u, a), f.call(w, a), f.call(w, e), f.call(u, e), k * (.9 + .1 * float(j) / rs))
	return self
func ring(x: float, y: float, z: float, R: float, t: float, h_: String, m := 24, tilt := 0.0) -> MB:
	var k := col(h_)
	for i in m:
		var a := TAU * i / m; var e := TAU * (i + 1) / m
		for j in 5:
			var u := TAU * j / 5; var w := TAU * (j + 1) / 5
			var f := func(q: float, g: float) -> Vector3: return Vector3((R + cos(g) * t) * cos(q), sin(g) * t, (R + cos(g) * t) * sin(q)).rotated(Vector3.RIGHT, tilt) + Vector3(x, y, z)
			quad(f.call(a, u), f.call(a, w), f.call(e, w), f.call(e, u), k)
	return self
func glow(on := true) -> MB: gl = 1 if on else 0; return self
static var mat_m: StandardMaterial3D
static var mat_g: StandardMaterial3D
static func mats() -> void:
	if mat_m: return
	mat_m = StandardMaterial3D.new(); mat_m.vertex_color_use_as_albedo = true; mat_m.roughness = .88; mat_m.metallic_specular = .25
	mat_g = StandardMaterial3D.new(); mat_g.vertex_color_use_as_albedo = true; mat_g.emission_enabled = true; mat_g.emission = Color(1, .82, .5); mat_g.emission_energy_multiplier = .5; mat_g.emission_operator = BaseMaterial3D.EMISSION_OP_MULTIPLY; mat_g.roughness = .3
func mesh() -> ArrayMesh:
	mats(); var m := ArrayMesh.new()
	for i in 2:
		if v[i].is_empty(): continue
		var a := []; a.resize(Mesh.ARRAY_MAX); a[Mesh.ARRAY_VERTEX] = v[i]; a[Mesh.ARRAY_NORMAL] = n[i]; a[Mesh.ARRAY_COLOR] = c[i]
		m.add_surface_from_arrays(Mesh.PRIMITIVE_TRIANGLES, a); m.surface_set_material(m.get_surface_count() - 1, mat_m if i == 0 else mat_g)
	return m
