class_name City
extends Node3D
## Ciudad construible: rejilla de 26x26 con edificios de la era, vecinos que trabajan y pasean, trafico, animales, bosque, mar y tiempo cambiante.
signal picked(i: int)      ## indice de edificio o -1
signal placed
var pid := 0
var cam: Camera3D
var shake := 0.0            ## temblor de camara tras una calamidad
var yaw := .6
var dist := 26.0
var tdist := 26.0
var focus := Vector3(0, 0, 0)
var tfocus := Vector3(0, 0, 0)
var line := ""             ## linea que se esta colocando
var move := -1
var ghost: MeshInstance3D
var pad: MeshInstance3D
var cell := Vector2i(-1, -1)
var sel := -1
var nodes: Array = []
var walkers: Array = []
var groups := {}           ## multitudes por modelo: {clave: {n=MultiMeshInstance3D, e=[figuras], name}}
var cars: Array = []
var boats: Array = []
var lights: Array = []
var lod_now := -1
var style := 0
var cul := "latin"
var sig := ""
var _drag := false; var _rot := false; var _moved := false; var _press := Vector2.ZERO
var stage: Stage
var ground: MeshInstance3D
var gmat: ShaderMaterial
var box: Node3D            ## lo fijo de la provincia (terreno, bosque, mar)
var town: Node3D           ## lo que cambia al construir
const N := Sim.GRID
const WATER := -.35
## suelo por terreno: [base, alterna, tinte base, tinte alterno, claros de tierra]
const SOIL := {plains=["grass", "drygrass", "d8e0c0", "c8c8a0", .25], forest=["grass", "forest", "a8c090", "d8d0b8", .30], jungle=["grass", "forest", "98c078", "c0c0a0", .30], desert=["sand", "gravel", "f0e4d0", "e8d0a8", .0], tundra=["drygrass", "grass", "b8c0a8", "b0b8a8", .20], mountain=["grass", "gravel", "b8c0a0", "d0ccc0", .45], hills=["grass", "drygrass", "c8d0a8", "d0c8a0", .35], steppe=["drygrass", "dirt_", "e0d8b8", "e8d8c0", .45]}
const ROADS := ["dirt_", "dirt_", "dirt_", "road", "flag", "cobble", "cobble", "cobble", "asphalt", "concrete", "hexa"]
const YARDS := ["dirt_", "dirt_", "dirt_", "dirt_", "paving", "gravel", "paving", "flag", "paving", "paving", "concrete"]
const TREES := {forest=[["tr_oak0", 3], ["tr_oak1", 3], ["tr_oak2", 3], ["tr_birch0", 2], ["tr_birch1", 2], ["tr_pine0", 2], ["tr_bush0", 2]], jungle=[["tr_jungle0", 4], ["tr_jungle1", 5], ["tr_palm0", 2], ["tr_palm1", 2], ["tr_banana0", 3], ["tr_fern0", 5]], desert=[["tr_palm0", 3], ["tr_palm1", 3], ["tr_dead0", 1], ["rk1", 2], ["rk0", 2]], tundra=[["tr_pine0", 3], ["tr_pine1", 4], ["tr_dead0", 1], ["rk0", 1]], mountain=[["tr_pine0", 4], ["tr_pine1", 4], ["tr_pine2", 4], ["tr_birch0", 1], ["rk1", 2], ["rk2", 1]], hills=[["tr_oak0", 3], ["tr_oak1", 2], ["tr_birch0", 2], ["tr_cypress0", 2], ["tr_bush0", 3], ["tr_bush1", 2]], plains=[["tr_oak0", 3], ["tr_oak2", 2], ["tr_birch1", 2], ["tr_bush0", 3], ["tr_bush1", 2]], steppe=[["tr_acacia0", 2], ["tr_acacia1", 2], ["tr_bush1", 3], ["tr_dead0", 1], ["rk0", 2]]}
const DENS := {forest=1100, jungle=1100, desert=110, tundra=320, mountain=640, hills=560, plains=380, steppe=220}

func _ready() -> void:
	Mat.ready(); cam = Camera3D.new(); cam.fov = 36; cam.near = .12; cam.far = 260; add_child(cam); stage = Stage.new(); add_child(stage); G.settings_changed.connect(_on_settings)
func _on_settings() -> void: stage.quality(); sig = ""; refresh()

func open(p: int) -> void:
	pid = p
	for x in [box, town]: if x: x.queue_free()
	stop_place(); nodes.clear(); walkers.clear(); groups.clear(); cars.clear(); boats.clear(); lights.clear(); sig = ""; sel = -1
	var pr := G.sim.provs[pid]; cul = pr._cul; style = Folk.STYLE.get(cul, 0); box = Node3D.new(); add_child(box); town = Node3D.new(); add_child(town)
	stage.set_place(pr._lat, pr._ter, pid); stage.tint = [Color.WHITE, Color.WHITE, Color.WHITE, Color.WHITE, Color.WHITE, Color.WHITE, Color.WHITE, Color("e6dcc8"), Color("eef0ee"), Color("dff0f6"), Color("e2dcff")][G.sim.era]; stage.space = .22 if G.sim.era == 10 else 0.0
	tfocus = Vector3(0, 0, -1.0); focus = tfocus; dist = 40; tdist = 24; cam.current = true
	_terrain(); refresh()

func to3(x: float, y: float) -> Vector3: return Vector3(x - N / 2.0, 0, y - N / 2.0)
func q_() -> int: return G.q()

func _terrain() -> void:
	var p := G.sim.provs[pid]; var rn := RandomNumberGenerator.new(); rn.seed = pid * 31; var sea := p.coastal()
	var nz := FastNoiseLite.new(); nz.seed = pid; nz.frequency = .035; nz.fractal_octaves = 5
	var amp: float = {mountain=13.0, hills=6.0, forest=3.0, jungle=3.6, tundra=2.8, desert=4.0, steppe=1.8, plains=1.6}[p._ter]
	var hf := func(x: float, z: float) -> float:
		var d := maxf(absf(x), absf(z) if z < 0 or not sea else 0.0) - 13.5; var e := smoothstep(0.0, 18.0, d); var n := nz.get_noise_2d(x * 1.6, z * 1.6) * .55 + .45
		if p._ter == "mountain": n = pow(maxf(n, 0.0), 1.5) * 1.35 + .1 * absf(nz.get_noise_2d(x * 7.0, z * 7.0))
		var h: float = n * amp * e + nz.get_noise_2d(x * 6.0, z * 6.0) * .10 * smoothstep(-.5, 2.0, d)
		if sea: h = lerpf(h, -1.7, smoothstep(8.4, 14.5, z + nz.get_noise_2d(x * 3.0, 9.0) * 1.6 * smoothstep(12.0, 16.0, absf(x))))
		return h
	var st := SurfaceTool.new(); st.begin(Mesh.PRIMITIVE_TRIANGLES); st.set_smooth_group(0); var q := 150; var S := 62.0
	for j in q + 1:
		for i in q + 1:
			var u := (float(i) / q - .5) * 2.0; var v := (float(j) / q - .5) * 2.0; var x := S * (u * .55 + u * absf(u) * .45); var z := S * (v * .55 + v * absf(v) * .45); st.add_vertex(Vector3(x, hf.call(x, z) - .012, z))
	for j in q: for i in q: var a := j * (q + 1) + i; for k in [a, a + 1, a + q + 1, a + 1, a + q + 2, a + q + 1]: st.add_index(k)
	st.generate_normals(); ground = MeshInstance3D.new(); ground.mesh = st.commit(); gmat = Mat.terrain(); ground.material_override = gmat; box.add_child(ground); var so: Array = SOIL[p._ter]
	for kv in [["l_base", Mat.ids[so[0]]], ["l_alt", Mat.ids[so[1]]], ["t_base", Mat.lin(so[2]) * 1.35], ["t_alt", Mat.lin(so[3]) * 1.3], ["bare", so[4]], ["l_dirt", Mat.ids["dirt_"]], ["l_rock", Mat.ids["rock"]], ["l_shore", Mat.ids["sand"]], ["shore_y", -.12 if sea else -99.0], ["peak", 9.5 if p._ter == "mountain" else 99.0]]: gmat.set_shader_parameter(kv[0], float(kv[1]) if kv[1] is int else kv[1])
	if sea:
		var w := MeshInstance3D.new(); var pm := PlaneMesh.new(); pm.size = Vector2(190, 90); pm.subdivide_width = 120; pm.subdivide_depth = 60; w.mesh = pm; w.position = Vector3(0, WATER, 53); w.material_override = Mat.sea(); w.cast_shadow = GeometryInstance3D.SHADOW_CASTING_SETTING_OFF; box.add_child(w)
	# bosque y rocas alrededor
	var o := {}; var bag := []; var cnt := int(DENS[p._ter] * [.4, .8, 1.4, 2.0][q_()])
	for t in TREES[p._ter]: for i in t[1]: bag.append(t[0])
	if cul in ["japanese", "chinese"] and p._ter in ["forest", "hills", "plains"]: for i in 5: bag.append("tr_cherry0")
	if p._ter == "plains" and cul in ["latin", "greek"]: for i in 3: bag.append("tr_cypress0")
	for i in cnt * 2:
		var x := rn.randf_range(-52, 52); var z := rn.randf_range(-54, 34); var d := maxf(absf(x), absf(z)); var y: float = hf.call(x, z)
		if d < 14.2 or y < .02 or y > (7.5 if p._ter == "mountain" else 99.0) or (sea and z > 8.5): continue
		if nz.get_noise_2d(x * 2.4 + 300, z * 2.4) < rn.randf_range(-.35, .25) and rn.randf() < .75: continue
		var k: String = bag[rn.randi() % bag.size()]; o.get_or_add(k, []).append(Transform3D(Basis(Vector3.UP, rn.randf() * TAU).scaled(Vector3.ONE * rn.randf_range(.75, 1.3)), Vector3(x, y - .04, z)))
		if o.size() and i > cnt * 1.6: break
	for i in int(700 * [.25, .6, 1.4, 2.2][q_()]):
		var x := rn.randf_range(-26, 26); var z := rn.randf_range(-26, 20); var y: float = hf.call(x, z)
		if maxf(absf(x), absf(z)) > 13.6 and y > .02 and not (sea and z > 8.5): o.get_or_add(_tuft(p._ter, rn), []).append(Transform3D(Basis(Vector3.UP, rn.randf() * TAU).scaled(Vector3.ONE * rn.randf_range(.8, 1.5)), Vector3(x, y - .01, z)))
	if sea:
		for i in 26: var x := rn.randf_range(-40, 40); if absf(x) > 14: o.get_or_add("rk%d" % (rn.randi() % 4), []).append(Transform3D(Basis(Vector3.UP, rn.randf() * TAU).scaled(Vector3.ONE * rn.randf_range(.6, 1.6)), Vector3(x, -.4, rn.randf_range(9.5, 13))))
	var gr := {}; for k in o.keys(): if k.begins_with("gr_"): gr[k] = o[k]; o.erase(k)
	Scatter.plant(box, o, 13.0, [[14.0, 20.0, 34.0, 46.0][q_()], [36.0, 44.0, 70.0, 95.0][q_()], 400.0]); Scatter.plant(box, gr, 9.0, [0, [26.0, 34.0, 46.0, 60.0][q_()]], false, 1)
	# barcos
	if sea:
		for i in 4: var b := Models.unit("boat%d" % G.sim.era if i else ("warship%d" % G.sim.era if G.sim.era in [7, 8] else "boat%d" % G.sim.era)); b.scale = Vector3.ONE * rn.randf_range(.8, 1.05); box.add_child(b); boats.append({n=b, x=rn.randf_range(-40, 40), z=17.0 + i * 5.0 + rn.randf_range(-1, 1), d=1.0 if i % 2 else -1.0, s=rn.randf_range(.35, .7)})
	# bandada
	var bm := Folk.mesh("bird")
	if bm: var mm := MultiMesh.new(); mm.transform_format = MultiMesh.TRANSFORM_3D; mm.mesh = bm; mm.instance_count = 14; birds = MultiMeshInstance3D.new(); birds.multimesh = mm; mm.custom_aabb = AABB(Vector3(-40, 0, -40), Vector3(80, 20, 80)); birds.cast_shadow = GeometryInstance3D.SHADOW_CASTING_SETTING_OFF; box.add_child(birds)
var birds: MultiMeshInstance3D
func _tuft(ter: String, rn: RandomNumberGenerator) -> String:
	var r := rn.randf()
	if ter in ["desert", "steppe"]: return "gr_dry0" if r < .5 else "gr_dry1"
	if ter == "jungle" and r < .2: return "tr_fern0"
	return "gr_flower0" if r < .10 else ("gr_dry1" if r < .2 else ("gr_tuft0" if r < .6 else ("gr_tuft1" if r < .88 else "gr_cover0")))

func refresh() -> void:
	if town == null or G.sim == null: return
	var p := G.sim.provs[pid]; var rub := G.sim.calam.last.filter(func(c): return c.pid == pid and c.f.size()); var g := str(p.blds.hash(), G.sim.era, rub.size())
	if g == sig: return
	sig = g; town.queue_free(); town = Node3D.new(); add_child(town); nodes.clear(); lights.clear()
	var smoke := []; var lamps := []
	for b in p.blds:
		var z: float = DB.LINES[b.l].sz; var nm := Models.key(b.l, b.e, int(b.x * 3 + b.y), style); var n := Models.lodded(nm, [20.0, 30.0, 52.0, 80.0][q_()]); n.position = to3(b.x + z / 2, b.y + z / 2); n.rotation.y = -PI / 2 * int(b.r); town.add_child(n); nodes.append(n)
		for m in Mat.marks(nm): var q := n.transform * Vector3(m[1], m[2], m[3]); (lamps if m[0] == "lamp" else smoke).append([m[0], q, b.e, b.l])
	# caminos: del centro a cada edificio
	var roads := {}; var occ := {}
	for b in p.blds: for x in DB.LINES[b.l].sz: for y in DB.LINES[b.l].sz: occ[Vector2i(b.x + x, b.y + y)] = true
	for b in p.blds:
		if b.l in ["wall","port"]: continue
		var c := Vector2i(b.x + 1, b.y + DB.LINES[b.l].sz); var e := Vector2i(N / 2, N / 2)
		while c != e:
			if absi(c.x - e.x) > absi(c.y - e.y): c.x += signi(e.x - c.x)
			else: c.y += signi(e.y - c.y)
			if not occ.has(c): roads[c] = true
	for c in rub: for f in c.f:       # escombros donde cayeron edificios
		var z: float = f[2]; var free := true
		for x in f[2]: for y in f[2]: free = free and not occ.has(Vector2i(f[0] + x, f[1] + y))
		if not free: continue
		for x in f[2]: for y in f[2]: occ[Vector2i(f[0] + x, f[1] + y)] = true; roads.erase(Vector2i(f[0] + x, f[1] + y))
		var nm := "ruina%d" % (0 if f[3] <= 3 else (1 if f[3] <= 6 else 2)); var n := Models.lodded(nm, [20.0, 30.0, 52.0, 80.0][q_()]); n.position = to3(f[0] + z / 2, f[1] + z / 2); n.rotation.y = f[0] * 1.7 + f[1]; n.scale = Vector3.ONE * maxf(.55, z / 2.0); town.add_child(n)
		for m in Mat.marks(nm): smoke.append([m[0], n.transform * Vector3(m[1], m[2], m[3]), f[3], ""])
	_paint(p, roads); _meadow(p, occ, roads); _people(p, roads); _traffic(roads); _puffs(smoke); _lamps(lamps)

## pinta calles, patios y sombra de contacto en la mascara del terreno
func _paint(p: Prov, roads: Dictionary) -> void:
	var e := G.sim.era; const R := 8; const M := 240; var im := Image.create(M, M, false, Image.FORMAT_RGBA8); im.fill(Color(0, 0, 0, 0)); var wd: float = [0, .34, .42, .5, .66, .6, .7, .78, .92, .92, .9][e]; var o := int((30.0 - N) / 2.0 * R)
	var red := Color(1, 0, 0, 0)
	for b in p.blds:
		var z: int = DB.LINES[b.l].sz; var soft: bool = b.l in ["farm", "hunt", "wood", "mine", "wall"] or b.e < 4; var g := 2 if soft else 3
		im.fill_rect(Rect2i(o + b.x * R - g, o + b.y * R - g, z * R + g * 2, z * R + g * 2), Color(0, 0, 1, 0) if soft else Color(0, 1, .4, 0))
	for c in roads:
		var a := int((1.0 - wd) * R / 2.0); im.fill_rect(Rect2i(o + c.x * R + a, o + c.y * R + a, R - a * 2, R - a * 2), red)
		for d in [Vector2i(1, 0), Vector2i(0, 1)]: if roads.has(c + d): im.fill_rect(Rect2i(o + c.x * R + (R - a - 1 if d.x else a), o + c.y * R + (R - a - 1 if d.y else a), a * 2 + 2 if d.x else R - a * 2, a * 2 + 2 if d.y else R - a * 2), red)
	for b in p.blds:
		if b.l in ["farm", "hunt", "wall", "port"]: continue
		var z: int = DB.LINES[b.l].sz; var r := Rect2i(o + b.x * R + 1, o + b.y * R + 1, z * R - 2, z * R - 2)
		for y in range(r.position.y, r.end.y): for x in range(r.position.x, r.end.x): var k := im.get_pixel(x, y); k.a = .85; im.set_pixel(x, y, k)
	im.resize(M / 2, M / 2, Image.INTERPOLATE_BILINEAR); im.resize(M, M, Image.INTERPOLATE_CUBIC)
	gmat.set_shader_parameter("mask", ImageTexture.create_from_image(im)); gmat.set_shader_parameter("mask_size", 30.0); gmat.set_shader_parameter("l_road", float(Mat.ids[ROADS[e]])); gmat.set_shader_parameter("l_yard", float(Mat.ids[YARDS[e]])); gmat.set_shader_parameter("s_road", .9); gmat.set_shader_parameter("road_glow", 1.0 if e >= 9 else 0.0)
	gmat.set_shader_parameter("t_road", Mat.lin(["ffffff", "e8dcc8", "f0e4c8", "e8dcc8", "f0ead8", "e0dcd4", "e8e0d4", "c8c4c0", "ffffff", "d8e0e8", "ffffff"][e]) * 1.05); gmat.set_shader_parameter("t_yard", Mat.lin(["ffffff", "e8dcc8", "f0e4c8", "e8dcc8", "f4ead0", "e0d4bc", "f0e6d0", "c8c0b4", "d8d8d4", "dce4ea", "d0d0f0"][e]))
	if e == 8:      # linea discontinua
		var t := []
		for c in roads: for d in [Vector2i(1, 0), Vector2i(0, 1)]: if roads.has(c + d) and roads.has(c - d) and not roads.has(c + Vector2i(d.y, d.x)) and not roads.has(c - Vector2i(d.y, d.x)): for s in [-.25, .25]: t.append(Transform3D(Basis(Vector3.UP, PI / 2 if d.x else 0.0), to3(c.x + .5 + d.x * s, c.y + .5 + d.y * s) + Vector3(0, .006, 0)))
		if t.size(): var bm := BoxMesh.new(); bm.size = Vector3(.028, .003, .24); var sm := StandardMaterial3D.new(); sm.albedo_color = Color("d8d4c4"); sm.roughness = .8; bm.material = sm; town.add_child(_multi(bm, t))

func _multi(m: Mesh, t: Array) -> MultiMeshInstance3D:
	var mm := MultiMesh.new(); mm.transform_format = MultiMesh.TRANSFORM_3D; mm.mesh = m; mm.instance_count = t.size()
	for i in t.size(): mm.set_instance_transform(i, t[i])
	var n := MultiMeshInstance3D.new(); n.multimesh = mm; n.cast_shadow = GeometryInstance3D.SHADOW_CASTING_SETTING_OFF; return n

## plantas y piedras en las casillas libres: cada casilla tiene siempre las mismas y se van al construir
func _meadow(p: Prov, occ: Dictionary, roads: Dictionary) -> void:
	var dry: bool = p._ter in ["desert", "steppe"]; var cold_: bool = p._ter in ["tundra", "mountain"]; var o := {}; var gr := {}; var rn := RandomNumberGenerator.new(); var lush := .30 if p._ter == "desert" else (.6 if dry or cold_ else 1.0); var dn: float = [2.0, 5.0, 8.0, 12.0][q_()]
	if G.sim.era >= 8: lush *= .7
	var bag := []
	for t in TREES[p._ter]: if t[0].begins_with("tr_") and not t[0] in ["tr_bush0", "tr_bush1", "tr_fern0", "tr_jungle0"]: bag.append(t[0])
	for x in range(-1, N + 1):
		for y in range(-1, N + 1):
			var c := Vector2i(x, y)
			if occ.has(c) or roads.has(c) or (p.coastal() and y > N - 5): continue
			rn.seed = hash(Vector3i(x, y, pid)); var edge := maxf(absf(x - N / 2.0), absf(y - N / 2.0)) / (N / 2.0); var near := false
			for d in [Vector2i(1, 0), Vector2i(-1, 0), Vector2i(0, 1), Vector2i(0, -1)]: if roads.has(c + d): near = true
			for i in int(dn * lush * rn.randf_range(.4, 1.0)): _sow(gr, _tuft(p._ter, rn), c, rn, .75, 1.35)
			if rn.randf() < .08 * lush: _sow(o, "tr_bush%d" % (rn.randi() % 2), c, rn, .5, .9)
			if rn.randf() < (.07 if dry or cold_ else .025): _sow(o, "rk%d" % [0, 2, 3][rn.randi() % 3], c, rn, .25, .55)
			if rn.randf() < .015 and p._ter in ["forest", "jungle", "hills"]: _sow(o, "rk_log", c, rn, .7, 1.0)
			if rn.randf() < .15 * edge * edge * lush + (.10 * lush if near and G.sim.era >= 6 else 0.0): _sow(o, bag[rn.randi() % bag.size()], c, rn, .6, .95)
	Scatter.plant(town, o, 13.0, [[12.0, 18.0, 32.0, 44.0][q_()], [30.0, 36.0, 60.0, 80.0][q_()], 120.0]); Scatter.plant(town, gr, 6.5, [[7.0, 10.0, 15.0, 22.0][q_()], [24.0, 34.0, 46.0, 60.0][q_()]], false)
func _sow(o: Dictionary, k: String, c: Vector2i, rn: RandomNumberGenerator, a: float, b: float) -> void:
	o.get_or_add(k, []).append(Transform3D(Basis(Vector3.UP, rn.randf() * TAU).scaled(Vector3.ONE * rn.randf_range(a, b)), to3(c.x + rn.randf_range(.06, .94), c.y + rn.randf_range(.06, .94)) - Vector3(0, .008, 0)))

# ---------------------------------------------------------------- gente
func _add(name_: String, mat: ShaderMaterial, pos: Vector3, rot: float, an: int, sc := 1.0, sp := 1.0) -> Dictionary:
	var k := "%s|%d" % [name_, mat.get_instance_id()]
	if not groups.has(k): groups[k] = {name=name_, mat=mat, e=[]}
	var f := {p=pos, r=rot, an=an, sd=randf(), ph=randf(), sc=sc, sp=sp, k=k, i=groups[k].e.size()}; groups[k].e.append(f); return f
func _person(pos: Vector3, rot: float, an: int, v := -1, tool := -1) -> Array:
	var e := G.sim.era; if v < 0: v = [0, 0, 1, 1, 2, 2, 3, 3, 4, 5][randi() % 10]
	var sc := .66 if v == 4 else (.955 if v in [2, 3] else 1.0); sc *= randf_range(.96, 1.04); var m := Folk.civil(e, cul); var f := _add("ci%d_%d" % [e, v], m, pos, rot, an, sc); var out := [f]
	if tool >= 0: var t := _add("tool%d" % tool, m, pos, rot, an, sc); t.ph = f.ph; t.sd = f.sd; out.append(t)
	return out
func _guard(pos: Vector3, rot: float, an: int, u := "inf") -> void:
	var e := G.sim.era; var r: Realm = G.sim.realms.get(G.sim.provs[pid].owner); var un: Dictionary = r.uniform if r and r.uniform.size() else {coat="8f2f3a", trim="d8b25a", pants="5a4a3a"}; var m := Folk.troop(un, Folk.weap(e, u), cul)
	var f := _add("so%d_%s" % [e, u], m, pos, rot, an); var h := _add(Folk.hat_name(e, int(un.get("hat", 0))), m, pos, rot, an); h.ph = f.ph; h.sd = f.sd
func _people(p: Prov, roads: Dictionary) -> void:
	walkers.clear(); groups.clear(); var e := G.sim.era; var rs: Array = roads.keys(); if rs.size() < 2: rs = [Vector2i(12, 13), Vector2i(13, 13), Vector2i(14, 13), Vector2i(13, 14), Vector2i(13, 12), Vector2i(12, 14), Vector2i(14, 12)]
	var set_ := {}; for r in rs: set_[r] = true
	var lim: int = [60, 140, 300, 460][q_()]
	for i in clampi(int(8 + p.blds.size() * 3.2), 10, lim):
		var c: Vector2i = rs[randi() % rs.size()]; var off := Vector2(randf_range(-.30, .30), randf_range(-.30, .30)); var tl := -1; var an := Folk.WALK
		if e <= 7 and randf() < .16: tl = 2 if randf() < .6 else 3; an = Folk.CARRY if tl == 2 else Folk.WALK
		elif e >= 9 and randf() < .12: tl = 4
		var v: int = -1 if tl < 0 else randi() % 4; walkers.append({f=_person(to3(c.x + .5 + off.x, c.y + .5 + off.y), randf() * TAU, an, v, tl), c=c, t=c, o=off, s=randf_range(.13, .20) * (1.5 if v == 4 else 1.0), set=set_, w=randf() * 2.0, an=an})
	for b in p.blds:
		var z: float = DB.LINES[b.l].sz; var o := to3(b.x + z / 2, b.y + z / 2); var B := Basis(Vector3.UP, -PI / 2 * int(b.r)); var fr := func(x: float, d: float) -> Vector3: return o + B * Vector3(x * z / 2, 0, z / 2 * d)
		if walkers.size() + groups.size() > lim * 2: break
		match b.l:
			"farm": if b.e <= 8: for i in 3: _person(fr.call(randf_range(-.7, .7), randf_range(-.1, .75)), randf() * TAU, Folk.HOE, [0, 1, 2, 3][i], 1)
			"mine", "wood", "craft": for i in 2: _person(fr.call(randf_range(-.6, .6), .88), PI + randf_range(-.7, .7) + B.get_euler().y, Folk.HAMMER, i % 2, 0)
			"trade", "port": for i in 4: _person(fr.call(randf_range(-.7, .7), randf_range(.84, .96)), randf() * TAU, [Folk.TALK, Folk.IDLE, Folk.TALK, Folk.CARRY if e <= 7 else Folk.IDLE][i], [0, 2, 3, 1][i], 2 if i == 3 and e <= 7 else -1)
			"know", "faith": for i in 3: _person(fr.call(randf_range(-.6, .6), .97), randf() * TAU, [Folk.TALK, Folk.IDLE, Folk.TALK][i], [5, 2, 0][i], 4 if e >= 9 and i == 1 else -1)
			"mil": for i in 4: _guard(fr.call(-.42 + .28 * i, .98), B.get_euler().y + (PI / 2 if i % 2 == 0 else -PI / 2), Folk.FIGHT if e < 7 else Folk.IDLE, "inf" if i < 3 else "rng")
			"gov", "wall": for s in [-1, 1]: _guard(fr.call(s * .18, 1.02), B.get_euler().y, Folk.IDLE)
			"hunt": if b.e in [2, 3, 4, 5, 6, 7]: for i in 2: _beast(["cow", "sheep", "goat", "cow2", "sheep", "pig"][(i + b.e) % 6], fr.call(randf_range(-.4, .4), 1.05), randf() * TAU, 0)
			"home": if randf() < .45: _person(fr.call(randf_range(-.5, .5), .95), randf() * TAU, Folk.TALK, -1); if randf() < .22 and e <= 9: _beast("dog", fr.call(.6, 1.0), randf() * TAU, 0)
	if p._ter in ["forest", "hills", "mountain", "plains", "tundra"]: for i in 5: _beast("deer", Vector3(14.6 + randf() * 1.5, .0, -9 + randf() * 4), randf() * TAU, 0)
	_crowds()
func _beast(k: String, pos: Vector3, rot: float, an: int) -> void: _add("q_" + k, Folk.beast(k), pos, rot, an, randf_range(.9, 1.06))
func _crowds() -> void:
	lod_now = -1
	for k in groups:
		var g: Dictionary = groups[k]
		if Folk.mesh(g.name) == null: continue
		g.n = Folk.crowd(g.name, g.mat, g.e.size()); g.n.multimesh.custom_aabb = AABB(Vector3(-18, -1, -18), Vector3(36, 3, 36)); town.add_child(g.n)
		for f in g.e: _fig(g.n, f)
func _fig(n: MultiMeshInstance3D, f: Dictionary) -> void: Folk.put(n, f.i, Transform3D(Basis(Vector3.UP, f.r).scaled(Vector3.ONE * f.sc), f.p), f.ph, f.an, f.sd, f.sp)

func _traffic(roads: Dictionary) -> void:
	cars.clear(); var e := G.sim.era; if e < 2 or roads.size() < 12: return
	var rs := roads.keys()
	for i in clampi(roads.size() / 11, 1, [6, 12, 24, 34][q_()]):
		var nm := "wagon%d" % e
		if e == 7 and i % 3 == 0: nm = "car9"
		elif e == 8 and i % 4: nm = "car%d" % (randi() % 6)
		elif e == 9 and i % 3: nm = "car%d" % (6 + randi() % 3)
		elif e == 10 and i % 4: nm = "car%d" % (10 + randi() % 3)
		var n := Models.unit(nm); town.add_child(n); var c: Vector2i = rs[randi() % rs.size()]; n.position = to3(c.x + .5, c.y + .5); cars.append({n=n, c=c, t=c, d=Vector2i(0, 1), s=(.30 if e < 7 else (.8 if e < 9 else 1.0)) * randf_range(.85, 1.15), y=.0 if e < 10 else randf_range(.12, .5), set=roads})

## humo, fuego y vapor en un solo dibujo
func _puffs(l: Array) -> void:
	var o := []
	for m in l:
		var e: int = m[2]
		match m[0]:
			"smoke": for i in 6: o.append([m[1], Color(i / 6.0 + randf() * .1, 0, .13, .95)])
			"stack": for i in 9: o.append([m[1], Color(i / 9.0 + randf() * .06, 1 if e <= 7 else 3, .30, 2.4)])
			"fire":
				for i in 5: o.append([m[1], Color(i / 5.0 + randf() * .1, 2, .11, .22)])
				for i in 4: o.append([m[1] + Vector3(0, .15, 0), Color(i / 4.0 + randf() * .1, 0, .12, 1.1)])
			"torch": for i in 3: o.append([m[1], Color(i / 3.0 + randf() * .1, 2, .045, .09)])
	if o.is_empty(): return
	var mm := MultiMesh.new(); mm.transform_format = MultiMesh.TRANSFORM_3D; mm.use_custom_data = true; mm.mesh = QuadMesh.new(); mm.instance_count = o.size()
	for i in o.size(): mm.set_instance_transform(i, Transform3D(Basis(), o[i][0])); mm.set_instance_custom_data(i, o[i][1])
	mm.custom_aabb = AABB(Vector3(-16, 0, -16), Vector3(32, 9, 32)); var n := MultiMeshInstance3D.new(); n.multimesh = mm; var sm := ShaderMaterial.new(); sm.shader = load("res://shaders/puff.gdshader"); sm.set_shader_parameter("noise", Mat.noise()); n.material_override = sm; n.cast_shadow = GeometryInstance3D.SHADOW_CASTING_SETTING_OFF; town.add_child(n)
## luces de noche: unas pocas, repartidas
func _lamps(l: Array) -> void:
	var p := G.sim.provs[pid]; var e := G.sim.era; var pts := []
	for m in l: pts.append(m[1])
	for b in p.blds: if b.l in ["home", "trade", "gov", "faith", "craft"]: var z: float = DB.LINES[b.l].sz; pts.append(to3(b.x + z / 2, b.y + z / 2) + Basis(Vector3.UP, -PI / 2 * int(b.r)) * Vector3(0, .35, z / 2 + .05))
	var keep := []; pts.shuffle()
	for q in pts:
		if keep.size() >= [0, 8, 16, 26][q_()]: break
		if keep.all(func(o): return o.distance_to(q) > 2.4): keep.append(q)
	for q in keep: var n := OmniLight3D.new(); n.position = q; n.omni_range = 2.6; n.omni_attenuation = 1.3; n.light_color = Color("ffb46a") if e < 8 else (Color("ffe0b0") if e == 8 else Color("a8e4ff")); n.light_energy = 0.0; n.shadow_enabled = false; n.light_specular = .3; n.distance_fade_enabled = true; n.distance_fade_begin = 30; town.add_child(n); lights.append(n)

var ear := 0.0
func _process(dt: float) -> void:
	if not visible or not cam.current: return
	ear -= dt
	if ear < 0: ear = .1; var nt := smoothstep(18.8, 20.6, stage.hour) + 1.0 - smoothstep(4.6, 6.2, stage.hour); var near := clampf(1.3 - stage.dist / 40.0, .25, 1.0); Audio.layers({lluvia = stage.rain * 1.1, noche = nt * (.7 if G.sim.era < 8 else .3) * (1.0 - stage.rain) * (1.0 - stage.winter()), gente = (1.0 - nt * .8) * near * clampf(town.get_child_count() / 30.0, .1, .8), motor = (near * .8 if G.sim.era >= 7 else 0.0) * (1.0 - nt * .5)})
	var mv := Vector2.ZERO
	if not (get_viewport().gui_get_focus_owner() is LineEdit):
		if Input.is_key_pressed(KEY_A) or Input.is_key_pressed(KEY_LEFT): mv.x -= 1
		if Input.is_key_pressed(KEY_D) or Input.is_key_pressed(KEY_RIGHT): mv.x += 1
		if Input.is_key_pressed(KEY_W) or Input.is_key_pressed(KEY_UP): mv.y -= 1
		if Input.is_key_pressed(KEY_S) or Input.is_key_pressed(KEY_DOWN): mv.y += 1
	tfocus += Vector3(mv.x, 0, mv.y).rotated(Vector3.UP, yaw) * dt * dist * .7; tfocus.x = clampf(tfocus.x, -14, 14); tfocus.z = clampf(tfocus.z, -14, 14)
	var k := 1.0 - exp(-dt * 8.0); dist = lerpf(dist, tdist, k); focus = focus.lerp(tfocus, k)
	var pt := lerpf(.24, .92, smoothstep(2.0, 34.0, dist)); cam.position = focus + Vector3(sin(yaw) * cos(pt), sin(pt), cos(yaw) * cos(pt)) * dist; if shake > 0.0: shake = maxf(0.0, shake - dt * .55); cam.position += Vector3(sin(shake * 91.0), sin(shake * 73.0 + 1.0), sin(shake * 83.0 + 2.0)) * shake * shake * dist * .012
	cam.look_at(focus + Vector3(0, lerpf(.25, .6, clampf(dist / 12.0, 0, 1)), 0))
	stage.focus = focus; stage.dist = dist; stage.update(dt); _live(dt, k)
func _live(dt: float, k: float) -> void:
	var l := 0 if dist < 12.0 else (1 if dist < 26.0 else 2)
	if l != lod_now:
		lod_now = l
		for g in groups: if groups[g].has("n"): groups[g].n.multimesh.mesh = Folk.mesh(groups[g].name, l); groups[g].n.cast_shadow = GeometryInstance3D.SHADOW_CASTING_SETTING_ON if l < 2 else GeometryInstance3D.SHADOW_CASTING_SETTING_OFF
	for w in walkers:
		var f: Dictionary = w.f[0]; var an: int = w.an; var go := true
		if w.w > 0: w.w -= dt; an = w.idle if w.has("idle") else Folk.IDLE; go = false
		else:
			var to := to3(w.t.x + .5 + w.o.x, w.t.y + .5 + w.o.y); var d: Vector3 = to - f.p; d.y = 0
			if d.length() < .05:
				w.c = w.t; var op := []
				for q in [Vector2i(1, 0), Vector2i(-1, 0), Vector2i(0, 1), Vector2i(0, -1)]: if w.set.has(w.c + q): op.append(w.c + q)
				if op.size(): w.t = op[randi() % op.size()]
				if randf() < .14: w.w = randf_range(1.5, 6.0); w.idle = Folk.TALK if randf() < .5 else Folk.IDLE
			else: f.p += d.normalized() * w.s * dt; f.r = lerp_angle(f.r, atan2(d.x, d.z), k * .6)
		var ch: bool = f.an != an; f.an = an; f.sp = w.s / .165 if go else 1.0
		if not go and not ch: continue
		for x in w.f:
			if x != f: x.p = f.p; x.r = f.r; x.an = f.an if x.k.begins_with("tool2") or go else Folk.IDLE; x.sp = f.sp
			if groups[x.k].has("n"): _fig(groups[x.k].n, x)
	for c in cars:
		var rt := Vector3(-c.d.y, 0, c.d.x) * .19; var to := to3(c.t.x + .5, c.t.y + .5) + rt; to.y = c.y; var d: Vector3 = to - c.n.position
		if Vector2(d.x, d.z).length() < .08:
			c.c = c.t; var op := []
			for q in [Vector2i(1, 0), Vector2i(-1, 0), Vector2i(0, 1), Vector2i(0, -1)]: if c.set.has(c.c + q) and q != -c.d: op.append(q)
			if op.is_empty(): op.append(-c.d if c.set.has(c.c - c.d) else Vector2i.ZERO)
			c.d = op[randi() % op.size()]; c.t = c.c + c.d
			if c.d == Vector2i.ZERO: c.d = Vector2i(0, 1)
		else: c.n.position += d.normalized() * c.s * dt; c.n.rotation.y = lerp_angle(c.n.rotation.y, atan2(d.x, d.z), k * .7)
	var tm := Time.get_ticks_msec() * .001
	for b in boats:
		b.x += b.d * b.s * dt; if absf(b.x) > 62: b.x = -62 * b.d
		b.n.position = Vector3(b.x, WATER + sin(tm * 1.1 + b.z) * .03, b.z); b.n.rotation = Vector3(sin(tm * .9 + b.z) * .02, PI / 2 * b.d, sin(tm * 1.3 + b.z) * .035)
	if birds:
		for i in birds.multimesh.instance_count: var a := tm * .16 + (i % 7) * .07 + (PI if i > 6 else 0.0); var r := 13.0 + (i % 4) * .8; var q := Vector3(cos(a) * r, 5.5 + sin(tm * .4 + i) * .5 + (i % 3) * .3, sin(a) * r - 4.0); birds.multimesh.set_instance_transform(i, Transform3D(Basis(Vector3.UP, -a).scaled(Vector3(1.5, .4 + 1.6 * absf(sin(tm * 7.0 + i * 1.7)), 1.5) * maxf(.001, smoothstep(5.0, 8.0, q.distance_to(cam.position)))), q))
	var nl := smoothstep(6.6, 5.6, stage.hour) + smoothstep(18.0, 19.0, stage.hour)
	for i in lights.size(): lights[i].light_energy = nl * (1.5 + .22 * sin(tm * 9.0 + i * 5.0) * float(G.sim.era < 7)); lights[i].visible = nl > .01

# ---------------------------------------------------------------- colocar
func start_place(l: String) -> void:
	stop_place(); line = l; _mk_ghost(l)
func start_move(i: int) -> void:
	stop_place(); move = i; line = G.sim.provs[pid].blds[i].l; _mk_ghost(line); nodes[i].visible = false
func _mk_ghost(l: String) -> void:
	ghost = MeshInstance3D.new(); ghost.mesh = Models.building(l, G.sim.era if move < 0 else int(G.sim.provs[pid].blds[move].e), 0, style); ghost.cast_shadow = GeometryInstance3D.SHADOW_CASTING_SETTING_OFF; add_child(ghost)
	pad = MeshInstance3D.new(); var pm := PlaneMesh.new(); var z: float = DB.LINES[l].sz; pm.size = Vector2(z, z); pad.mesh = pm; pad.material_override = Models.glow(Color(.4, 1, .4, .45)); add_child(pad); ghost.visible = false; pad.visible = false
	if l == "port" or move >= 0: pass
func stop_place() -> void:
	if move >= 0 and move < nodes.size(): nodes[move].visible = true
	line = ""; move = -1
	for x in [ghost, pad]: if x: x.queue_free()
	ghost = null; pad = null
func _cell(m: Vector2) -> Vector2:
	var o := cam.project_ray_origin(m); var d := cam.project_ray_normal(m)
	if d.y > -.01: return Vector2(-99, -99)
	var q := o + d * (-o.y / d.y); return Vector2(q.x + N / 2.0, q.z + N / 2.0)
func at(c: Vector2) -> int:
	var p := G.sim.provs[pid]
	for i in p.blds.size():
		var b: Dictionary = p.blds[i]; var z: int = DB.LINES[b.l].sz
		if c.x >= b.x and c.y >= b.y and c.x < b.x + z and c.y < b.y + z: return i
	return -1
func _unhandled_input(e: InputEvent) -> void:
	if not visible or not cam.current: return
	if e is InputEventMouseButton:
		if e.button_index == MOUSE_BUTTON_WHEEL_UP and e.pressed: tdist = maxf(2.6, tdist * .87)
		elif e.button_index == MOUSE_BUTTON_WHEEL_DOWN and e.pressed: tdist = minf(48.0, tdist * 1.15)
		elif e.button_index == MOUSE_BUTTON_MIDDLE: _rot = e.pressed
		elif e.button_index == MOUSE_BUTTON_RIGHT and e.pressed: stop_place(); _rot = true
		elif e.button_index == MOUSE_BUTTON_RIGHT: _rot = false
		elif e.button_index == MOUSE_BUTTON_LEFT:
			if e.pressed: _press = e.position; _moved = false; _drag = true
			else:
				_drag = false
				if _moved: return
				if line != "": _place()
				else: sel = at(_cell(e.position)); _mark(); picked.emit(sel)
	elif e is InputEventMouseMotion:
		if e.position.distance_to(_press) > 6: _moved = true
		if _rot: yaw -= e.relative.x * .006
		elif _drag and _moved: tfocus -= Vector3(e.relative.x, 0, e.relative.y * 1.3).rotated(Vector3.UP, yaw) * dist * .0011
		if line != "": hover_at(e.position)
func hover_at(m: Vector2) -> void:
	var z: int = DB.LINES[line].sz; var c := _cell(m); cell = Vector2i(roundi(c.x - z / 2.0), roundi(c.y - z / 2.0))
	if line == "port": cell.y = N - 2 - z
	var ok := G.sim.fits(G.sim.provs[pid], line, cell.x, cell.y, move); var q := to3(cell.x + z / 2.0, cell.y + z / 2.0)
	ghost.visible = true; pad.visible = true; ghost.position = q + Vector3(0, .08, 0); pad.position = q + Vector3(0, .07, 0); pad.material_override.albedo_color = Color(.4, 1, .45, .5) if ok else Color(1, .25, .2, .55)
## resalta el edificio elegido
func _mark() -> void:
	for i in nodes.size(): for c in nodes[i].get_children(): if c is MeshInstance3D: c.material_overlay = Models.glow(Color(1, .86, .45, .20), true) if i == sel else null
func _place() -> void:
	var s := G.sim
	if move >= 0:
		if s.fits(s.provs[pid], line, cell.x, cell.y, move): var b: Dictionary = s.provs[pid].blds[move]; b.x = cell.x; b.y = cell.y; Audio.play("build"); stop_place(); refresh(); placed.emit()
		else: Audio.play("no")
		return
	if s.build(pid, line, cell.x, cell.y):
		Audio.play("build"); refresh(); placed.emit(); var n: Node3D = nodes[s.provs[pid].blds.size() - 1]; n.scale = Vector3(1, .05, 1); create_tween().tween_property(n, "scale", Vector3.ONE, .55).set_trans(Tween.TRANS_BACK).set_ease(Tween.EASE_OUT)
		if s.why_not_build(s.provs[pid], line) != "" or not Input.is_key_pressed(KEY_SHIFT): stop_place()
	else: Audio.play("no")
