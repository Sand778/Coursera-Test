class_name City
extends Node3D
## Ciudad construible: rejilla de 26x26 con edificios de la era, vecinos que pasean, arboles y mar.
signal picked(i: int)      ## indice de edificio o -1
signal placed
var pid := 0
var cam: Camera3D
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
var sig := ""
var _drag := false; var _rot := false; var _moved := false; var _press := Vector2.ZERO
var env: Environment
var sun: DirectionalLight3D
var ground: MeshInstance3D
const N := Sim.GRID

func _ready() -> void:
	cam = Camera3D.new(); cam.fov = 36; cam.near = .3; cam.far = 260; add_child(cam)
	sun = DirectionalLight3D.new(); sun.rotation_degrees = Vector3(-46, 34, 0); sun.shadow_enabled = true; sun.light_energy = 1.5; sun.light_color = Color("ffe9c8"); sun.directional_shadow_max_distance = 70; sun.shadow_blur = 1.2; add_child(sun)
	var we := WorldEnvironment.new(); env = Environment.new(); we.environment = env; add_child(we)
	env.background_mode = Environment.BG_COLOR; env.background_color = Color("b9cbd6"); env.ambient_light_source = Environment.AMBIENT_SOURCE_COLOR; env.ambient_light_color = Color("a9bcd4"); env.ambient_light_energy = .55
	env.tonemap_mode = Environment.TONE_MAPPER_ACES; env.tonemap_exposure = 1.02; env.tonemap_white = 5.0; env.ssao_enabled = true; env.ssao_radius = .9; env.ssao_intensity = 2.0; env.glow_enabled = true; env.glow_intensity = .5; env.glow_bloom = .05; env.glow_hdr_threshold = 1.0
	env.fog_enabled = true; env.fog_density = .003; env.fog_light_color = Color("c3d1d8"); env.adjustment_enabled = true; env.adjustment_saturation = 1.05

func open(p: int) -> void:
	pid = p; for c in get_children(): if c is MeshInstance3D or c is MultiMeshInstance3D: c.queue_free()
	nodes.clear(); walkers.clear(); sig = ""; line = ""; sel = -1; move = -1; ghost = null; pad = null
	tfocus = Vector3(0, 0, -1.0); focus = tfocus; dist = 40; tdist = 27; cam.current = true
	_terrain(); refresh()

func to3(x: float, y: float) -> Vector3: return Vector3(x - N / 2.0, 0, y - N / 2.0)

func _terrain() -> void:
	var p := G.sim.provs[pid]; var ter: Dictionary = DB.TERRAIN[p._ter]; var rn := RandomNumberGenerator.new(); rn.seed = pid * 31
	var nz := FastNoiseLite.new(); nz.seed = pid; nz.frequency = .035; nz.fractal_octaves = 4
	var amp: float = {mountain=9.0, hills=5.0, forest=2.6, jungle=3.0, tundra=2.4, desert=3.2, steppe=1.4, plains=1.2}[p._ter]
	var hf := func(x: float, z: float) -> float:
		var d := maxf(absf(x), absf(z) if z < 0 or not p.coastal() else 0.0) - 13.5; var e := smoothstep(0.0, 14.0, d)
		var h: float = (nz.get_noise_2d(x * 2.0, z * 2.0) * .55 + .45) * amp * e
		if p.coastal(): h = lerpf(h, -1.6, smoothstep(8.6, 12.0, z))
		return h
	var st := SurfaceTool.new(); st.begin(Mesh.PRIMITIVE_TRIANGLES); st.set_smooth_group(0); var q := 84; var S := 58.0
	var base := Color(ter.col).srgb_to_linear(); var rock := Color("8d877c").srgb_to_linear(); var sand := Color("dcc692").srgb_to_linear(); var snow := Color("eef2f4").srgb_to_linear()
	for j in q + 1:
		for i in q + 1:
			var x := (float(i) / q - .5) * 2 * S; var z := (float(j) / q - .5) * 2 * S; var y: float = hf.call(x, z)
			var c := base.darkened(.12).lerp(base.darkened(.5), clampf(nz.get_noise_2d(x * 5, z * 5) * .8 + .3, 0, 1)); c = c.lerp(rock, smoothstep(2.5, 6.0, y)); if y > 7.0: c = c.lerp(snow, smoothstep(7.0, 8.4, y))
			if y < .0: c = c.lerp(sand, clampf(-y * 3.0 + .3, 0, 1))
			elif p.coastal() and z > 7.6: c = c.lerp(sand, smoothstep(7.6, 9.2, z))
			st.set_color(c); st.add_vertex(Vector3(x, y - .02, z))
	for j in q: for i in q: var a := j * (q + 1) + i; for k in [a, a + 1, a + q + 1, a + 1, a + q + 2, a + q + 1]: st.add_index(k)
	st.generate_normals(); MB.mats(); ground = MeshInstance3D.new(); ground.mesh = st.commit(); var gm := ShaderMaterial.new(); gm.shader = load("res://shaders/ground.gdshader"); gm.set_shader_parameter("bare", {plains=.25, forest=.35, jungle=.3, desert=0.0, tundra=.2, mountain=.6, hills=.4, steppe=.75}[p._ter]); ground.material_override = gm; add_child(ground)
	if p.coastal():
		var w := MeshInstance3D.new(); var pm := PlaneMesh.new(); pm.size = Vector2(140, 60); w.mesh = pm; w.position = Vector3(0, -.42, 38); var m := ShaderMaterial.new(); m.shader = load("res://shaders/water.gdshader"); w.material_override = m; w.cast_shadow = GeometryInstance3D.SHADOW_CASTING_SETTING_OFF; add_child(w)
	# vegetacion alrededor
	var kinds: Array = {forest=["forest","pine"], jungle=["jungle","palm"], desert=["palm","rock"], tundra=["pine","rock"], mountain=["pine","rock"], hills=["forest","bush"], plains=["forest","bush"], steppe=["bush","rock"]}[p._ter]
	var cnt: int = {forest=420, jungle=460, desert=60, tundra=130, mountain=240, hills=240, plains=170, steppe=90}[p._ter]
	for kn in 2:
		var tr := []
		for i in int(cnt * (.7 if kn == 0 else .4)):
			var x := rn.randf_range(-46, 46); var z := rn.randf_range(-46, 30); var y: float = hf.call(x, z)
			if maxf(absf(x), absf(z)) < 14.5 or y < 0.0 or y > 6.5 or (p.coastal() and z > 8): continue
			tr.append(Transform3D(Basis().rotated(Vector3.UP, rn.randf() * TAU).scaled(Vector3.ONE * rn.randf_range(.8, 1.7)), Vector3(x, y - .05, z)))
		if tr.size(): add_child(_multi(Models.tree(kinds[kn]), tr))

func _multi(m: Mesh, t: Array) -> MultiMeshInstance3D:
	var mm := MultiMesh.new(); mm.transform_format = MultiMesh.TRANSFORM_3D; mm.mesh = m; mm.instance_count = t.size()
	for i in t.size(): mm.set_instance_transform(i, t[i])
	var n := MultiMeshInstance3D.new(); n.multimesh = mm; return n

func refresh() -> void:
	var p := G.sim.provs[pid]; var g := str(p.blds.hash(), G.sim.era)
	if g == sig: return
	sig = g
	for n in nodes: n.queue_free()
	nodes.clear()
	for i in p.blds.size():
		var b: Dictionary = p.blds[i]; var z: float = DB.LINES[b.l].sz; var mi := MeshInstance3D.new(); mi.mesh = Models.building(b.l, b.e, int(b.x * 3 + b.y))
		mi.position = to3(b.x + z / 2, b.y + z / 2); mi.rotation.y = -PI / 2 * int(b.r); add_child(mi); nodes.append(mi)
	# caminos: del centro a cada edificio
	var roads := {}
	var occ := {}
	for b in p.blds: for x in DB.LINES[b.l].sz: for y in DB.LINES[b.l].sz: occ[Vector2i(b.x + x, b.y + y)] = true
	for b in p.blds:
		if b.l in ["wall","port"]: continue
		var c := Vector2i(b.x + 1, b.y + DB.LINES[b.l].sz); var e := Vector2i(N / 2, N / 2)
		while c != e:
			if absi(c.x - e.x) > absi(c.y - e.y): c.x += signi(e.x - c.x)
			else: c.y += signi(e.y - c.y)
			if not occ.has(c): roads[c] = true
	if roads.size():
		var era := G.sim.era; var m := MB.new(); m.b(0, -.02, 0, 1.02, .045, 1.02, ["", "9c8158","b09468","a08a64","b9b0a0","998d7a","a89f8e","7f7a72","55585b","5d6a72","6f738f"][era])
		if era >= 9: m.glow().b(0, .026, 0, .08, .005, 1.0, "43d0e8" if era == 9 else "a98bff").glow(false)
		var t := []
		for c in roads: t.append(Transform3D(Basis(), to3(c.x + .5, c.y + .5)))
		var mm := _multi(m.mesh(), t); add_child(mm); nodes.append(mm)
	_meadow(p, occ, roads)
	_people(roads.keys())

## plantas y piedras en las casillas libres: cada casilla tiene siempre las mismas y se van al construir
func _meadow(p: Prov, occ: Dictionary, roads: Dictionary) -> void:
	var dry: bool = p._ter in ["desert", "steppe"]; var cold: bool = p._ter in ["tundra", "mountain"]
	var big: String = {forest="pine", jungle="jungle", desert="palm", tundra="pine", mountain="pine", hills="forest", plains="forest", steppe="bush"}[p._ter]
	var o := {}; var rn := RandomNumberGenerator.new(); var lush := .5 if dry else (.65 if cold else 1.0)
	if G.sim.era >= 8: lush *= .7
	for x in range(-1, N + 1):
		for y in range(-1, N + 1):
			var c := Vector2i(x, y)
			if occ.has(c) or roads.has(c) or (p.coastal() and y > N - 5): continue
			rn.seed = hash(Vector3i(x, y, pid)); var edge := maxf(absf(x - N / 2.0), absf(y - N / 2.0)) / (N / 2.0)
			for i in rn.randi_range(1, 4):
				if rn.randf() < lush * .8: _sow(o, "dry" if dry or rn.randf() < .22 else "tuft", c, rn, .8, 1.5)
			if rn.randf() < .10 * lush and not dry: _sow(o, "flowers", c, rn, .8, 1.3)
			if rn.randf() < .07: _sow(o, "bush", c, rn, .6, 1.1)
			if rn.randf() < (.10 if dry or cold else .03): _sow(o, "rock", c, rn, .3, .7)
			if rn.randf() < .16 * edge * edge * lush: _sow(o, big, c, rn, .7, 1.15)
	for k in o:
		var mm := _multi(Models.tree(k), o[k]); add_child(mm); nodes.append(mm)
		if k in ["tuft", "dry", "flowers"]: mm.cast_shadow = GeometryInstance3D.SHADOW_CASTING_SETTING_OFF
func _sow(o: Dictionary, k: String, c: Vector2i, rn: RandomNumberGenerator, a: float, b: float) -> void:
	if not o.has(k): o[k] = []
	o[k].append(Transform3D(Basis().rotated(Vector3.UP, rn.randf() * TAU).scaled(Vector3.ONE * rn.randf_range(a, b)), to3(c.x + rn.randf_range(.1, .9), c.y + rn.randf_range(.1, .9))))

func _people(roads: Array) -> void:
	for w in walkers: w.n.queue_free()
	walkers.clear()
	if roads.size() < 2: roads = [Vector2i(12, 13), Vector2i(14, 13), Vector2i(13, 14), Vector2i(11, 12)]
	var p := G.sim.provs[pid]; var set_ := {}
	for r in roads: set_[r] = true
	for i in clampi(int(5 + p.blds.size() * 1.4), 6, 56):
		var mi := MeshInstance3D.new(); mi.mesh = Models.citizen(G.sim.era, i); var c: Vector2i = roads[randi() % roads.size()]; var off := Vector2(randf_range(-.3, .3), randf_range(-.3, .3))
		mi.position = to3(c.x + .5 + off.x, c.y + .5 + off.y); add_child(mi); walkers.append({n=mi, c=c, t=c, o=off, s=randf_range(.35, .8), set=set_, w=randf() * 2.0})

func _process(dt: float) -> void:
	if not visible or not cam.current: return
	var mv := Vector2.ZERO
	if not (get_viewport().gui_get_focus_owner() is LineEdit):
		if Input.is_key_pressed(KEY_A) or Input.is_key_pressed(KEY_LEFT): mv.x -= 1
		if Input.is_key_pressed(KEY_D) or Input.is_key_pressed(KEY_RIGHT): mv.x += 1
		if Input.is_key_pressed(KEY_W) or Input.is_key_pressed(KEY_UP): mv.y -= 1
		if Input.is_key_pressed(KEY_S) or Input.is_key_pressed(KEY_DOWN): mv.y += 1
	tfocus += Vector3(mv.x, 0, mv.y).rotated(Vector3.UP, yaw) * dt * dist * .7; tfocus.x = clampf(tfocus.x, -14, 14); tfocus.z = clampf(tfocus.z, -14, 14)
	var k := 1.0 - exp(-dt * 8.0); dist = lerpf(dist, tdist, k); focus = focus.lerp(tfocus, k)
	var pt := lerpf(.50, .95, clampf((dist - 8) / 40.0, 0, 1)); cam.position = focus + Vector3(sin(yaw) * cos(pt), sin(pt), cos(yaw) * cos(pt)) * dist; cam.look_at(focus + Vector3(0, .6, 0))
	env.fog_density = lerpf(.0035, .0018, clampf(dist / 50.0, 0, 1))
	for w in walkers:
		if w.w > 0: w.w -= dt; continue
		var to := to3(w.t.x + .5 + w.o.x, w.t.y + .5 + w.o.y); var d: Vector3 = to - w.n.position; d.y = 0
		if d.length() < .06:
			w.c = w.t; var op := []
			for q in [Vector2i(1, 0), Vector2i(-1, 0), Vector2i(0, 1), Vector2i(0, -1)]: if w.set.has(w.c + q): op.append(w.c + q)
			if op.size(): w.t = op[randi() % op.size()]
			if randf() < .12: w.w = randf_range(.5, 3.0)
		else: w.n.position += d.normalized() * w.s * dt; w.n.position.y = absf(sin(Time.get_ticks_msec() * .011 * w.s * 1.6)) * .03 + .03; w.n.rotation.y = lerp_angle(w.n.rotation.y, atan2(d.x, d.z), k)

# ---------------------------------------------------------------- colocar
func start_place(l: String) -> void:
	stop_place(); line = l; _mk_ghost(l)
func start_move(i: int) -> void:
	stop_place(); move = i; line = G.sim.provs[pid].blds[i].l; _mk_ghost(line); nodes[i].visible = false
func _mk_ghost(l: String) -> void:
	ghost = MeshInstance3D.new(); ghost.mesh = Models.building(l, G.sim.era if move < 0 else int(G.sim.provs[pid].blds[move].e)); ghost.cast_shadow = GeometryInstance3D.SHADOW_CASTING_SETTING_OFF; add_child(ghost)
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
		if e.button_index == MOUSE_BUTTON_WHEEL_UP and e.pressed: tdist = maxf(7.0, tdist * .87)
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
				else: sel = at(_cell(e.position)); picked.emit(sel)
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
