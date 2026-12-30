class_name Human
extends Node3D
## Persona en 3D a partir de su ADN: cuerpo con morfos, piel, pelo, barba, ropa de la era y tocado. Unidades en metros.
const SKIN := ["e9cfba", "deb899", "cf9e77", "ba845b", "9b6742", "734730", "4f3021", "35211a"]
const HAIRC := [[0.0, "dcc692"], [.2, "b98d4c"], [.34, "9a4a22"], [.5, "6d4425"], [.7, "3d2516"], [.88, "1b120d"], [1.0, "0c0908"]]
const EYE := [0, 1, 2, 2, 3, 4, 6, 5, 7, 9, 10]
const BROW_M := [7, 5, 4, 8, 12, 9]
const BROW_F := [6, 1, 11, 2, 10, 3]
const AMP := {face_w=.9, face_l=.9, jaw=1.0, chin=.9, cheek=.9, nose_l=.9, nose_w=.9, nose_b=.9, eye_s=.8, eye_d=.8, eye_t=.8, brow_h=.8, brow_a=.8, brow_t=.8, lip=1.0, mouth_w=.9, ear=.8}
static var info := {}
static var _m := {}
var w := {}
var parts := {}            ## nombre -> MeshInstance3D
var mats := {}
var sig := ""
static func ready_() -> void: if info.is_empty(): info = JSON.parse_string(FileAccess.get_file_as_string("res://gen/human/human.json"))
static func res(n: String) -> Resource:
	if not _m.has(n): var p := "res://gen/human/%s.res" % n; _m[n] = load(p) if ResourceLoader.exists(p) else null
	return _m[n]
## ficheros que necesita un personaje, para leerlos en segundo plano antes de montarlo
static func needs(d: Dictionary) -> Array:
	ready_(); var o := outfit(d); var of: Dictionary = info.outfit[o]; var l := ["head", of.arm, "eyes", o, o + "_p", o + "_fur", "hair_strand"]; var ord := BROW_F if d.female else BROW_M; var br: int = ord[clampi(int(d.brow_t * ord.size()), 0, ord.size() - 1)]; l.append_array(["brow%d" % br, "browt%d" % (br - 1), "lash%d" % (2 if d.female else 1), "lasht%d" % (1 if d.female else 0), "eye%d" % EYE[clampi(int(round(d.eye_c * 10)), 0, 10)]])
	if of.leg != "none": l.append(of.leg)
	if int(d.hair) > 0: l.append("hair%d" % int(d.hair))
	if int(d.beard) >= 2: l.append("beard%d" % int(d.beard)); l.append("beard%d_ring" % int(d.beard))
	if hat_name(d): l.append("hat_" + hat_name(d))
	if d.get("royal", d.hat in [1, 2, 4]) and d.era >= 5 and d.era <= 7 and d.age >= 14: l.append("royal"); l.append("royal_fur")
	for k in skins(d).slice(0, 3): l.append("skin%d" % k)
	return l
## true cuando todo esta en memoria; si no, lo va pidiendo a un hilo
static func warm(d: Dictionary) -> bool:
	var ok := true
	for n: String in needs(d):
		if _m.has(n): continue
		var p := "res://gen/human/%s.res" % n
		if not ResourceLoader.exists(p): _m[n] = null; continue
		match ResourceLoader.load_threaded_get_status(p):
			ResourceLoader.THREAD_LOAD_INVALID_RESOURCE: ResourceLoader.load_threaded_request(p); ok = false
			ResourceLoader.THREAD_LOAD_IN_PROGRESS: ok = false
			ResourceLoader.THREAD_LOAD_LOADED: _m[n] = ResourceLoader.load_threaded_get(p)
			_: _m[n] = load(p)
	return ok
## [foto joven, foto mayor, foto del otro origen, mezcla de edad, mezcla de origen]
static func skins(d: Dictionary) -> Array:
	var g := 1 if d.female else 0; var a: float = d.age; var et := 1 if d.asia > maxf(.45, d.afri) else (2 if d.afri > .45 else 0); var ag := clampf((a - 26.0) / 22.0, 0, 1) + clampf((a - 48.0) / 24.0, 0, 1); var i0 := mini(int(ag), 1); var fr := ag - i0; var et2 := 0 if et else (1 if d.asia > d.afri else 2); var em := clampf(1.0 - absf((d.afri if et == 2 or (et == 0 and et2 == 2) else d.asia) - .45) * 2.2, 0, 1) * .5
	return [et * 6 + i0 * 2 + g, et * 6 + (i0 + 1) * 2 + g, et2 * 6 + i0 * 2 + g, fr, em]
static func ramp(l: Array, x: float) -> Color:
	for i in l.size() - 1: if x <= l[i + 1][0]: return Color(l[i][1]).lerp(Color(l[i + 1][1]), (x - l[i][0]) / (l[i + 1][0] - l[i][0]))
	return Color(l[-1][1])
static func skin_of(x: float) -> Color: var f := clampf(x, 0, .999) * (SKIN.size() - 1); return Color(SKIN[int(f)]).lerp(Color(SKIN[int(f) + 1]), f - int(f))
static func weights(d: Dictionary) -> Dictionary:
	var o := {}; var s := "_f" if d.female else "_m"; var a: float = d.age; var kid := clampf((18.0 - a) / 9.0, 0, 1.3); var old := pow(clampf((a - 27.0) / 58.0, 0, 1.15), 1.2); var ad := 1.0 - minf(kid, 1.0)
	if d.female: o["fem"] = 1.0
	o["asia" + s] = d.asia * (.45 + .55 * ad); o["afri" + s] = d.afri * (.45 + .55 * ad); o["old" + s] = old * .92; o["child" + s] = kid
	var b: float = d.build; o["fat" + s] = maxf(0, b - .52) * (1.25 if d.female else 1.05) * ad; o["thin" + s] = maxf(0, .42 - b) * 1.6 * ad; o["mus" + s] = (.10 if d.female else .38) * (.4 + b) * ad * (1 - old * .7)
	for k in AMP: o[k] = (float(d[k]) - .5) * 2.0 * AMP[k] * (.35 + .65 * ad)
	var h := absi(hash([snappedf(d.nose_l, .001), snappedf(d.chin, .001), snappedf(d.face_w, .001)])) % 100
	if d.get("dead", false): o["shut"] = 1.0
	elif h < 45: o["smile"] = .25 + h * .009
	elif h < 70: o["smile"] = .12
	elif h < 90: o["stern"] = .25 + (h - 70) * .02
	else: o["sad"] = .3
	var r := {}
	for k in o: if absf(o[k]) > .004: r[k] = o[k]
	return r
static func outfit(d: Dictionary) -> String:
	var e: int = clampi(d.era, 1, 10); var g := "f" if d.female else "m"
	return "wk" + g if d.asia > .6 and e >= 4 and e <= 7 else "w%d%s" % [e, g]
static func hat_name(d: Dictionary) -> String:
	var e: int = d.era
	match int(d.hat):
		1: return "tribal" if e == 1 else ("diadem" if e <= 3 or e >= 9 else "crown")
		2: return "laurel" if e >= 3 else "diadem"
		3: return "tribal" if e <= 3 else "diadem"
		4: return "mitre" if e >= 4 else "diadem"
	return ""
static func make(d: Dictionary) -> Human: var h := Human.new(); h.apply(d); return h
func anchor(i: int) -> Vector3:
	var b: Array = info.anchor.base[i]; var v := Vector3(b[0], b[1], b[2]); var o := v
	for k in w: if info.anchor.has(k): var q: Array = info.anchor[k][i]; o += (Vector3(q[0], q[1], q[2]) - v) * w[k]
	return o
func _mat(k: String, sh: String) -> ShaderMaterial:
	if not mats.has(k): var m := ShaderMaterial.new(); m.shader = load("res://shaders/%s.gdshader" % sh); mats[k] = m
	return mats[k]
func _part(n: String, k: String, sh: String) -> ShaderMaterial:
	var me: ArrayMesh = res(n)
	if me == null: return null
	var i := MeshInstance3D.new(); i.mesh = me; i.name = n; add_child(i); parts[n] = i; var m := _mat(k, sh); i.material_override = m; return m
func apply(d: Dictionary) -> void:
	ready_(); w = weights(d); var o := outfit(d); var hn := hat_name(d); var hr: int = d.hair; var bd: int = d.beard; var royal: bool = d.get("royal", d.hat in [1, 2, 4]) and d.era >= 5 and d.era <= 7 and d.age >= 14; var ord := BROW_F if d.female else BROW_M; var br: int = ord[clampi(int(d.brow_t * ord.size()), 0, ord.size() - 1)]
	var s := str([o, hn, hr, bd, royal, br, d.female])
	if s != sig:
		sig = s
		for c in get_children(): remove_child(c); c.queue_free()
		parts.clear(); mats.clear(); var of: Dictionary = info.outfit[o]; _part("head", "skin", "skin"); _part(of.arm, "skin", "skin")
		if of.leg != "none": _part(of.leg, "skin", "skin")
		_part("eyes", "eye", "eye"); _part("brow%d" % br, "brow", "hair"); _part("lash%d" % (2 if d.female else 1), "lash", "hair")
		if hr > 0: _part("hair%d" % hr, "hair", "hair")
		if bd >= 2: _part("beard%d" % bd, "beard", "hair"); _part("beard%d_ring" % bd, "wear", "wear")
		_part(o, "wear", "wear"); _part(o + "_p", "cloth", "cloth"); _part(o + "_fur", "fur", "hair")
		if royal: _part("royal", "wear", "wear"); _part("royal_fur", "fur", "hair")
		if hn: _part("hat_" + hn, "wear", "wear")
		if mats.has("hair"): mats.hair.set_shader_parameter("tx", res("hair_" + String(parts["hair%d" % hr].mesh.get_meta("tex"))))
		if mats.has("beard"): mats.beard.set_shader_parameter("tx", res("hair_strand")); mats.beard.set_shader_parameter("cut", .3); mats.beard.set_shader_parameter("front", .05)
		if mats.has("fur"): mats.fur.set_shader_parameter("tx", res("hair_strand")); mats.fur.set_shader_parameter("own", 1.0); mats.fur.set_shader_parameter("cut", .3)
		mats.brow.set_shader_parameter("tx", res("browt%d" % (br - 1))); mats.brow.set_shader_parameter("cut", .25); mats.lash.set_shader_parameter("tx", res("lasht%d" % (1 if d.female else 0))); mats.lash.set_shader_parameter("cut", .2); mats.lash.set_shader_parameter("hairc", Color("0a0807"))
		if mats.has("wear"): Mat.ready(); Mat.bind(mats.wear)
		if mats.has("cloth"): mats.cloth.set_shader_parameter("tx", res("cloth_" + String(parts[o + "_p"].mesh.get_meta("tex"))))
		mats.skin.set_shader_parameter("noise", Mat.noise())
	for n in parts:
		var i: MeshInstance3D = parts[n]; var me: ArrayMesh = i.mesh
		for k in me.get_blend_shape_count(): i.set_blend_shape_value(k, w.get(String(me.get_blend_shape_name(k)), 0.0))
	# piel: hasta tres fotos mezcladas segun origen y edad
	var a: float = d.age; var sk := skins(d)
	var m: ShaderMaterial = mats.skin; for k in 3: m.set_shader_parameter("t%d" % k, res("skin%d" % sk[k]))
	m.set_shader_parameter("tw", Vector3((1 - sk[3]) * (1 - sk[4]), sk[3] * (1 - sk[4]), sk[4]))
	var hc := ramp(HAIRC, d.hair_c); var grey := clampf((a - 38.0) / 34.0, 0, 1); var gh := hc.lerp(Color("a9a49c"), grey * .9)
	var u := {skin=skin_of(d.skin), hairc=gh, paint=Color(d.c1) if d.mark == 3 else Color("8c2f1c"), shave={0: .62, 11: .85}.get(hr, .92), bald=1.0 if hr == 11 else 0.0, stub={0: 0.0, 1: .75}.get(bd, .55) if a >= 17 else 0.0, freck=d.freck * 1.4, flush=.75 if a < 16 else .5, lipc=.75 if d.female and a > 13 else .25, old=clampf((a - 40) / 40.0, 0, 1), mark=int(d.mark), dead=1.0 if d.get("dead", false) else 0.0}
	for k in u: m.set_shader_parameter(k, u[k])
	for k in ["hair", "beard", "brow"]: if mats.has(k): mats[k].set_shader_parameter("hairc", hc if k != "brow" else hc.darkened(.25)); mats[k].set_shader_parameter("grey", grey * (.9 if k != "brow" else .55))
	mats.eye.set_shader_parameter("tx", res("eye%d" % EYE[clampi(int(round(d.eye_c * 10)), 0, 10)])); mats.eye.set_shader_parameter("dead", u.dead)
	for k in ["wear", "cloth"]: if mats.has(k): mats[k].set_shader_parameter("c1", Color(d.c1)); mats[k].set_shader_parameter("c2", Color(d.c2))
	scale = Vector3.ONE * lerpf(.95, 1.05, d.height) * (1.0 if a >= 9 else lerpf(.62, 1.0, clampf((a - 1) / 8.0, 0, 1)))
