class_name Folk
## Vecinos, tropa y animales: mallas articuladas en la tarjeta grafica y paletas por era y continente.
enum { IDLE, WALK, HAMMER, HOE, CARRY, SIT, TALK, MARCH, RUN, FIGHT, SHOOT, RIDE = 12, CHEER = 14 }
const C1 := [[], ["8a6440","7a5236","a5825a","6b4a2e","94704a","5f4630","b08c62","7d5a3c"], ["efe6d0","e6d9b8","d9b78a","f4eee0","c98f5a","e9e0c6","b5563a","3f7f86"], ["9b3b2c","6f7a4a","4a6a7a","8a5a34","c9a24b","5f4a6a","7a3f2c","a8854a"], ["efe8d8","f4efe2","c9764a","8f2f3a","d8b25a","7f8f5a","e6d3a8","5f7a9a"], ["2f4f7a","7d3f30","6f7a4a","8a6a3a","8f2f3a","3f6a5a","5a4030","a07a3a"], ["1f4d3a","6a2f46","8f4a2c","2a2a30","3a4a6a","7a5a2c","8a2f36","4a3a30"], ["2a2c32","4a3a30","3a4a5a","5a4a3a","6a2f36","3f4a3a","7a6a52","2f3a4f"], ["c23b2e","2c6fa6","d8d8d4","3a3f48","e0a92e","3f7a5a","8a8f96","6a4a7a"], ["34505f","43b3c9","edf1f4","5a646a","2a3a44","c9d2d6","e8a23a","4a6a5a"], ["dfe3f5","a98bff","3a3e5c","ffd9a0","c9ccda","6a5ac0","8fd0e0","f0e8ff"]]
const C2 := [[], ["6b4a2e","5f4630","8a6440","4a3626","7a5236","94704a","6b4a2e","5f4630"], ["f0e8d4","c9b08a","3f7f86","e6d9b8","b5563a","d8b25a","efe6d0","8a5a34"], ["5a4a34","6a5a40","4a3a2c","7a6a4a","5a5a4a","6b4a2e","3f4a4a","806a48"], ["8f2f3a","d8b25a","5f7a9a","efe8d8","7f8f5a","c9764a","6a4a6a","e6d3a8"], ["5a4636","3f4a5a","6a5a3a","7a3a2c","4a4a3a","2f3f4f","8a7a5a","5f3a2a"], ["2a2622","4a3426","3a3a40","6a4a2c","1f2f3f","5a2f2a","7a6a4a","2f3a2f"], ["3a3a3e","2a2a2e","5a5248","4a4a4e","6a6256","2f3440","3f3a34","5a5a5e"], ["2f3f5a","26303f","4a5a72","2a2a2e","6a6258","3f4a5a","1f2a3a","7a7468"], ["2a3238","3a4248","1f2a30","4a5258","2a3a40","5a6268","20282c","3a444a"], ["c9ccda","dfe3f5","8a8fb0","3a3e5c","ffd76b","a98bff","b7bccb","5a5f80"]]
const SKIN_R := ["f8dcc6","eebf9c","dca274","bd8654","9a6440","744830","523020","362016"]
const HAIR_R := ["e2c68c","b98a4c","96592c","6a3f22","46301f","2a1c14","18110d","0f0b09"]
## estilo de casas por cultura: 0 Europa, 1 Asia oriental, 2 tierras secas y Africa, 3 America y Oceania
const STYLE := {chinese=1, japanese=1, tibetan=1, seasian=1, malay=1, siberian=0, turkic=2, semitic=2, persian=2, indian=2, berber=2, egyptian=2, ethiopian=2, westafrican=2, bantu=2, polynesian=3, australian=3, inuit=3, namerican=3, mesoamerican=3, carib=3, andean=3, amazonian=3}
static func ramp(r: Array, x: float) -> Color: var f := clampf(x, 0, 1) * (r.size() - 1); var i := mini(int(f), r.size() - 2); return Color(r[i]).lerp(Color(r[i + 1]), f - i)
static func _body(m: ShaderMaterial, cul: String) -> void:
	var c: Array = DNA.CUL.get(cul, DNA.CUL.latin); var a := []; var b := []
	for i in 6: a.append(ramp(SKIN_R, c[0] + c[1] * (i / 2.5 - 1.0)).to_html(false)); b.append(ramp(HAIR_R, c[2] + (.16 if c[2] < .8 else .05) * (i / 2.5 - 1.0)).to_html(false))
	b[5] = "a8a29a"; m.set_shader_parameter("sk", _pal(a)); m.set_shader_parameter("hr", _pal(b))
const QUAD := {horse=[1.05, .25, .95, 1.55], cow=[.85, .30, .35, 1.5], sheep=[.45, .24, .2, .85], goat=[.5, .17, .3, .8], deer=[.85, .17, .65, 1.15], dog=[.36, .11, .2, .62], pig=[.4, .24, .08, .95], camel=[1.25, .27, .9, 1.6], elephant=[1.35, .62, .2, 2.4], wolf=[.5, .13, .2, .8], boar=[.45, .22, .08, .95]}
static var _m := {}
static func _pal(l: Array) -> PackedVector3Array:
	var r := PackedVector3Array()
	for c in l: var k := Color(c).srgb_to_linear(); r.append(Vector3(k.r, k.g, k.b))
	return r
static func _base() -> ShaderMaterial: Mat.ready(); var m := ShaderMaterial.new(); m.shader = load("res://shaders/folk.gdshader"); Mat.bind(m); return m
## ropa de calle; cul = cultura (DNA.CUL)
static func civil(e: int, cul := "latin") -> ShaderMaterial:
	var k := "c%d%s" % [e, cul]
	if not _m.has(k): var m := _base(); m.set_shader_parameter("c1", _pal(C1[e])); m.set_shader_parameter("c2", _pal(C2[e])); _body(m, cul); m.set_shader_parameter("spear", 0.0); _m[k] = m
	return _m[k]
## tropa con los colores de su uniforme; w: 0 espada, 1 asta, 2 fuego
static func troop(u: Dictionary, w: int, cul := "latin", single := false) -> ShaderMaterial:
	var k := "t%d%d%s%s" % [u.hash(), w, cul, single]
	if not _m.has(k):
		var m := _base(); var a := []; var b := []; var c := Color(u.get("coat", "8f2f3a")); var d := Color(u.get("trim", "d8b25a")); var p := Color(u.get("pants", "5a4a3a"))
		for i in 8: a.append(c.darkened(.04 * (i % 3)).to_html(false)); b.append(d.darkened(.04 * (i % 2)).to_html(false))
		m.set_shader_parameter("c1", _pal(a)); m.set_shader_parameter("c2", _pal(b)); m.set_shader_parameter("pa", _pal([p.to_html(false)])[0]); m.set_shader_parameter("be", _pal([Color(u.get("belt", "5a3a24")).to_html(false)])[0]); _body(m, cul); m.set_shader_parameter("spear", float(w)); m.set_shader_parameter("single", single); _m[k] = m
	return _m[k]
static func beast(kind: String) -> ShaderMaterial:
	var b := kind.rstrip("0123456789"); var k := "q" + b
	if not _m.has(k): var q: Array = QUAD[b]; var B: float = q[0] + q[1] * .85; var Z: float = q[3] * .5; var m := _base(); m.set_shader_parameter("quad", Vector4(q[0] + q[1] * .5, Z * .62, -Z * .7, B + q[1] * .25)); _m[k] = m
	return _m[k]
## arma que corresponde a cada unidad: 0 mano, 1 asta, 2 disparo
static func weap(e: int, u: String) -> int:
	match u:
		"inf": return [0, 1, 1, 0, 0, 0, 1, 2, 2, 2, 2][e]
		"cav": return [0, 0, 1, 1, 1, 1, 0, 0, 2, 2, 2][e]
	return 0 if e == 1 else 2
static func mesh(n: String, lod := 0) -> ArrayMesh: var s := Mat.model(n); return s.lod(lod) if s else null
## multitud: datos por instancia (transform, fase, animacion, semilla, velocidad)
static func crowd(n: String, mat: ShaderMaterial, cnt: int, lod := 0, shadow := true) -> MultiMeshInstance3D:
	var mm := MultiMesh.new(); mm.transform_format = MultiMesh.TRANSFORM_3D; mm.use_custom_data = true; mm.mesh = mesh(n, lod); mm.instance_count = cnt
	var i := MultiMeshInstance3D.new(); i.multimesh = mm; i.material_override = mat; i.cast_shadow = GeometryInstance3D.SHADOW_CASTING_SETTING_ON if shadow else GeometryInstance3D.SHADOW_CASTING_SETTING_OFF; return i
static func put(i: MultiMeshInstance3D, k: int, t: Transform3D, ph: float, an: int, seed_: float, sp := 1.0) -> void: i.multimesh.set_instance_transform(k, t); i.multimesh.set_instance_custom_data(k, Color(ph, float(an), seed_, sp))
## figura suelta (escaparates, estandartes)
static func one(n: String, mat: ShaderMaterial, an := 0, seed_ := .3, sp := 1.0, ph := 0.0) -> MeshInstance3D: var m := MeshInstance3D.new(); m.mesh = mesh(n); m.material_override = mat; m.set_instance_shader_parameter("solo", Vector4(ph, an, seed_, sp)); return m
static func hat_name(e: int, h: int) -> String: return "hat0_%d" % e if h <= 0 or h > 5 else "hat%d" % h
