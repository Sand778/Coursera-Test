class_name Battlefield
extends Node3D
## Campo de batalla: dos ejercitos en formacion que cargan, disparan, caen y huyen.
## sides = [{uniform, cul, flag, units={inf=..,rng=..}, men=n}, ...]; el bando 0 ataca desde la izquierda
const GAP := .165
var era := 1
var stage: Stage
var cam: Camera3D
var men := [[], []]
var sets := []              ## [{mm, body, hats...}] multitudes por bando y arma
var engines := [[], []]
var fliers: Array = []
var state := "idle"
var cheer := -1            ## bando que celebra
var yaw := 0.0; var pitch := .33; var zoom := 6.4; var auto_ := 0.0; var shake := 0.0
var shots: MultiMeshInstance3D
var fly: Array = []         ## proyectiles en vuelo
var dust: Burst
var smoke: Burst
var rn := RandomNumberGenerator.new()
var hf: Callable

func setup(e: int, ter: String, lat: float, seed_: int, sides: Array, sea := false) -> void:
	era = e; rn.seed = seed_; Mat.ready(); var q: int = G.q()
	stage = Stage.new(); add_child(stage); stage.set_place(lat, ter, seed_); stage.speed = .02; stage.hour = rn.randf_range(7.2, 17.4); stage.weather = [0, 0, 0, 1, 1, 5 if not stage.dry else 0, 2 if not stage.dry else 1][rn.randi() % 7]; stage.w_t = 9999; stage.dist = 12; stage.cover = [.30, .72, .88, 1.0, .85, .55][stage.weather]; stage.rain = .7 if stage.weather == 2 else 0.0; stage.mist = [.05, .1, .25, .3, .3, .55][stage.weather]; stage.update(0.0)
	cam = Camera3D.new(); cam.fov = 34; cam.near = .05; cam.far = 160; add_child(cam); _ground(ter, q)
	for sd in 2: _army(sd, sides[sd], q)
	var bm := BoxMesh.new(); bm.size = Vector3(.008, .008, .14) if e < 7 else Vector3(.007, .007, .26); var sm := StandardMaterial3D.new(); sm.albedo_color = Color("4a3a2a") if e < 6 else Color("ffd28a"); sm.emission_enabled = e >= 6; sm.emission = [Color.BLACK, Color("ffb860"), Color("60e0ff")][0 if e < 6 else (1 if e < 9 else 2)]; sm.emission_energy_multiplier = 4.0; bm.material = sm
	var mm := MultiMesh.new(); mm.transform_format = MultiMesh.TRANSFORM_3D; mm.mesh = bm; mm.instance_count = 160; mm.custom_aabb = AABB(Vector3(-9, -1, -9), Vector3(18, 9, 18)); shots = MultiMeshInstance3D.new(); shots.multimesh = mm; shots.cast_shadow = GeometryInstance3D.SHADOW_CASTING_SETTING_OFF; add_child(shots)
	for i in 160: mm.set_instance_transform(i, Transform3D(Basis().scaled(Vector3.ZERO), Vector3.ZERO))
	dust = _part(Color("b89a72") if ter != "tundra" else Color("d8dce0"), 90, 1.6, .5); smoke = _part(Color("cfcac2"), 70, 2.4, .7); _cam(0.0)

func _part(c: Color, n: int, life: float, sz: float) -> Burst: var b := Burst.new(c, n, life, sz); add_child(b); return b
func _ground(ter: String, q: int) -> void:
	var nz := FastNoiseLite.new(); nz.seed = rn.randi() % 9999; nz.frequency = .05; nz.fractal_octaves = 4; var amp: float = {mountain=7.0, hills=3.4, forest=1.8, jungle=2.0, tundra=1.6, desert=2.4, steppe=1.0, plains=1.0}[ter]
	hf = func(x: float, z: float) -> float: var d := Vector2(x * .75, z).length(); return (nz.get_noise_2d(x, z) * .6 + .35) * amp * smoothstep(4.0, 17.0, d) + nz.get_noise_2d(x * 5.0, z * 5.0) * .05
	var st := SurfaceTool.new(); st.begin(Mesh.PRIMITIVE_TRIANGLES); var n := 110; var S := 44.0
	for j in n + 1: for i in n + 1: var u := (float(i) / n - .5) * 2.0; var v := (float(j) / n - .5) * 2.0; var x := S * (u * .35 + u * absf(u) * .65); var z := S * (v * .35 + v * absf(v) * .65); st.add_vertex(Vector3(x, hf.call(x, z), z))
	for j in n: for i in n: var a := j * (n + 1) + i; for k in [a, a + 1, a + n + 1, a + 1, a + n + 2, a + n + 1]: st.add_index(k)
	st.generate_normals(); var g := MeshInstance3D.new(); g.mesh = st.commit(); var m := Mat.terrain(); g.material_override = m; add_child(g); var so: Array = City.SOIL[ter]
	for kv in [["l_base", float(Mat.ids[so[0]])], ["l_alt", float(Mat.ids[so[1]])], ["t_base", Mat.lin(so[2]) * 1.35], ["t_alt", Mat.lin(so[3]) * 1.3], ["bare", so[4] + .25], ["l_dirt", float(Mat.ids["dirt_"])], ["l_rock", float(Mat.ids["rock"])], ["l_shore", float(Mat.ids["sand"])], ["shore_y", -99.0], ["peak", 5.5 if ter == "mountain" else 99.0], ["mask_size", 14.0]]: m.set_shader_parameter(kv[0], kv[1])
	var im := Image.create(64, 64, false, Image.FORMAT_RGBA8)       # hierba pisoteada en el centro
	for y in 64: for x in 64: var d := Vector2((x - 31.5) / 27.0, (y - 31.5) / 15.0).length(); im.set_pixel(x, y, Color(0, 0, clampf(1.0 - d, 0, 1) * .8, 0))
	m.set_shader_parameter("mask", ImageTexture.create_from_image(im)); var o := {}; var gr := {}; var bag := []
	for t in City.TREES[ter]: for i in t[1]: bag.append(t[0])
	for i in int(City.DENS[ter] * [.3, .5, .7, .9][q]):
		var x := rn.randf_range(-34, 34); var z := rn.randf_range(-36, 9); var d := Vector2(x * .62, z).length(); if d < 4.6 or (z > -3.5 and Vector2(x, z).length() < 13.0): continue   # nada tapa la vista desde la camara
		o.get_or_add(bag[rn.randi() % bag.size()], []).append(Transform3D(Basis(Vector3.UP, rn.randf() * TAU).scaled(Vector3.ONE * rn.randf_range(.7, 1.25)), Vector3(x, hf.call(x, z) - .03, z)))
	for i in int([500, 1100, 2000, 3000][q] * (.35 if ter in ["desert", "tundra"] else 1.0)):
		var x := rn.randf_range(-11, 11); var z := rn.randf_range(-10, 5); if rn.randf() < .7 * float(absf(x) < 3.2 and absf(z) < 1.9): continue
		gr.get_or_add(_tuft(ter), []).append(Transform3D(Basis(Vector3.UP, rn.randf() * TAU).scaled(Vector3.ONE * rn.randf_range(.28, .62)), Vector3(x, hf.call(x, z) - .005, z)))
	Scatter.plant(self, o, 13.0, [14.0, 40.0, 200.0]); Scatter.plant(self, gr, 5.0, [6.0, 22.0], false)
func _tuft(ter: String) -> String:
	if ter in ["desert", "steppe"]: return "gr_dry0" if rn.randf() < .5 else "gr_dry1"
	var r := rn.randf(); return "gr_flower0" if r < .06 else ("gr_dry1" if r < .25 else ("gr_tuft0" if r < .65 else "gr_tuft1"))

func _army(sd: int, a: Dictionary, q: int) -> void:
	var dir := 1.0 if sd == 0 else -1.0; var un: Dictionary = a.uniform; var tot := clampi(int(a.men), 24, [90, 150, 210, 300][q]); var us: Dictionary = a.units; var land := 0.0
	for u in ["inf", "rng", "cav"]: land += us.get(u, 0.0)
	var nc := int(tot * us.get("cav", 0.0) / maxf(.1, land) * .7); var nr := int(tot * us.get("rng", 0.0) / maxf(.1, land)); if land < .1: nc = 0; nr = 0
	var ni := maxi(tot - nc - nr, 6); var wide := 18 if tot > 120 else 13; var row := 0; var lo := 0 if q >= 2 else 1
	for it in [["inf", ni], ["rng", nr], ["cav", nc]]:
		var u: String = it[0]; var n: int = it[1]; if n <= 0: continue
		if u == "cav" and (era < 2 or era > 7):
			for i in clampi(n / 9, 1, 5): _engine(sd, "siege%d" % era if era > 7 else "wagon1", Vector3(-dir * (1.9 + row * GAP), 0, (i - n / 18.0) * .75), dir)
			continue
		var m := Folk.troop(un, Folk.weap(era, u), a.cul); var g := {sd=sd, u=u, parts=[], y=0.0}; var names := ["so%d_%s" % [era, u], Folk.hat_name(era, int(un.get("hat", 0)))]
		if u == "cav": g.y = .098; g.parts.append([Folk.crowd("q_horse%s" % ["", "2"][sd], Folk.beast("horse"), n, lo), 0.0]); g.parts.append([Folk.crowd("q_saddle", m, n, lo), 0.0])
		for k in names: if Folk.mesh(k): g.parts.append([Folk.crowd(k, m, n, lo), g.y])
		for p in g.parts: p[0].multimesh.custom_aabb = AABB(Vector3(-9, -1, -9), Vector3(18, 4, 18)); add_child(p[0])
		sets.append(g); var k0 := sets.size() - 1
		for i in n:
			var r := i / wide; var c := i % wide; var last := n - r * wide; var cnt := mini(wide, last); var h: Vector3
			if u == "cav": var wing := 1.0 if i % 2 else -1.0; var j := i / 2; h = Vector3(-dir * (1.25 + (j / 4) * .42), 0, wing * (wide * GAP * .5 + .35 + (j % 4) * .24))
			else: h = Vector3(-dir * (1.05 + (row + r) * GAP * 1.15), 0, (c - (cnt - 1) * .5) * GAP)
			h += Vector3(rn.randf_range(-.02, .02), 0, rn.randf_range(-.02, .02)); men[sd].append({g=k0, i=i, p=h, h=h, t=h, r=PI / 2 * dir, an=Folk.IDLE, sd=rn.randf(), ph=rn.randf(), u=u, dead=0.0, dl=0.0, v=rn.randf_range(.85, 1.15), fd=1.0 if rn.randf() < .5 else -1.0, off=rn.randf_range(-.1, .1)})
		if u != "cav": row += int(ceilf(float(n) / wide)) + 1
	for i in clampi(int(ceilf(us.get("art", 0.0) * .8)), 0, 5): _engine(sd, "siege%d" % era, Vector3(-dir * (1.4 + row * GAP * 1.15), 0, (i - 2) * .85 + .2), dir)
	for i in clampi(int(ceilf(us.get("air", 0.0) * .6)), 0, 4): var n := Models.unit("drone", 30.0); n.scale = Vector3.ONE * 1.4; add_child(n); fliers.append({n=n, sd=sd, a=rn.randf() * TAU, y=rn.randf_range(1.3, 1.9)})
	for z in [-1, 1]: var b := MeshInstance3D.new(); b.mesh = Models.banner(a.flag); b.scale = Vector3.ONE * .30; b.position = Vector3(-dir * 1.35, 0, z * (wide * GAP * .5 + .14)); add_child(b); engines[sd].append({n=b, h=b.position, flag=true})
func _engine(sd: int, nm: String, p: Vector3, dir: float) -> void: var n := Models.unit(nm, 30.0); n.position = p; n.rotation.y = PI / 2 * dir; add_child(n); engines[sd].append({n=n, h=p, flag=false})

# ---------------------------------------------------------------- ordenes
func alive(sd: int) -> Array: return men[sd].filter(func(m): return m.dead == 0.0)
func order(sd: int, tac: String) -> void:
	var dir := 1.0 if sd == 0 else -1.0
	for m in alive(sd):
		var t: Vector3 = m.h; var near: bool = m.u != "rng"
		match tac:
			"charge": t.x += dir * (1.02 if near else .25)
			"flank": t.x += dir * (1.35 if near else .3); t.z += signf(t.z) * (.75 if near else 0.0)
			"hold": t.x += dir * (.30 if near else .12); t.z *= .86
			"back": t = m.h
			"flee": t.x -= dir * 9.0; t.z += rn.randf_range(-1.5, 1.5)
		m.t = t + Vector3(m.off, 0, m.off * .4); m.dl = rn.randf() * (.28 if tac != "flee" else .9); m.k = 1.55 if tac in ["charge", "flank", "flee"] else .8
	if tac == "flee": for e in engines[sd]: if e.flag: e.gone = true
	if tac == "charge" or tac == "flank": dust.position = Vector3(-dir * .5, .05, 0); dust.fire()
func volley(sd: int) -> void:
	var dir := 1.0 if sd == 0 else -1.0; var foes := alive(1 - sd); if foes.is_empty(): return
	for m in alive(sd): if m.u == "rng" or (era >= 6 and m.u == "inf" and rn.randf() < .5): m.fire = .9; if fly.size() < 150: var to: Vector3 = foes[rn.randi() % foes.size()].p; fly.append({a=m.p + Vector3(dir * .1, .24, 0), b=to + Vector3(0, .12, 0), t=-rn.randf() * .5, T=.75 if era < 6 else .16, h=.9 if era < 6 else 0.0})
	if era >= 6: smoke.position = Vector3(-dir * 1.1, .2, 0); smoke.fire()
	for e in engines[sd]: if not e.flag: e.kick = 1.0; fly.append({a=e.n.position + Vector3(dir * .3, .35, 0), b=foes[rn.randi() % foes.size()].p, t=-rn.randf() * .3, T=.9 if era < 7 else .3, h=1.4 if era < 6 else .25})
func clash(on: bool) -> void: state = "clash" if on else "idle"; shake = .3 if on else 0.0
func kill(sd: int, n: int) -> void:
	var l := alive(sd); l.sort_custom(func(a, b): return absf(a.p.x) + a.sd * .5 < absf(b.p.x) + b.sd * .5)
	for i in mini(n, l.size()): l[i].dead = -.001 - rn.randf() * .7      # negativo = a punto de caer

func _process(dt: float) -> void:
	if stage == null: return
	dt = minf(dt, .1); stage.focus = Vector3.ZERO; stage.update(dt); _cam(dt)
	for sd in 2:
		var dir := 1.0 if sd == 0 else -1.0
		for m in men[sd]:
			var g: Dictionary = sets[m.g]; var an: int = Folk.IDLE; var sp := 1.0; var B: Basis
			if m.dead < 0.0: m.dead += dt; if m.dead >= 0.0: m.dead = .001
			if m.dead > 0.0:
				if m.dead >= 9.0: continue
				m.dead = minf(9.0, m.dead + dt); var f := minf(1.0, m.dead * 3.2); f = f * f * (3 - 2 * f); var sink := clampf(m.dead - 7.0, 0, 1) * .16
				B = Basis(Vector3.UP, m.r) * Basis(Vector3(0, 0, 1) if m.u == "cav" else Vector3(1, 0, 0), m.fd * f * PI * .47); _put(g, m, B, m.p + Vector3(0, f * .035 - sink, 0), Folk.IDLE, 0.0); continue
			if m.dl > 0: m.dl -= dt
			else:
				var d: Vector3 = m.t - m.p; var l := d.length()
				if l > .03: var v: float = m.get("k", 1.0) * m.v * (1.5 if m.u == "cav" else 1.0); m.p += d / l * minf(l, v * dt * 1.15); m.r = lerp_angle(m.r, atan2(d.x, d.z), minf(1, dt * 7)); an = Folk.RUN if v > 1.1 else Folk.MARCH; sp = v * (.8 if v > 1.1 else 1.4)
				else:
					m.r = lerp_angle(m.r, PI / 2 * dir + (sin(m.sd * 40.0 + stage.hour) * .2 if state == "clash" else 0.0), minf(1, dt * 6))
					if cheer == sd: an = Folk.CHEER
					if state == "clash" and m.u != "rng" and absf(m.p.x) < 1.0: an = Folk.FIGHT
			if m.get("fire", 0.0) > 0: m.fire -= dt; an = Folk.SHOOT
			var y: float = hf.call(m.p.x, m.p.z); _put(g, m, Basis(Vector3.UP, m.r), Vector3(m.p.x, y, m.p.z), an, sp)
		for e in engines[sd]:
			e.n.position.y = hf.call(e.n.position.x, e.n.position.z); e.kick = maxf(0.0, e.get("kick", 0.0) - dt * 2.0); if not e.flag: e.n.position.x = e.h.x - dir * e.kick * .12
			if e.get("gone", false) and e.flag: e.n.rotation.z = lerpf(e.n.rotation.z, 1.45 * dir, dt * 2.0)
	for f in fliers: f.a += dt * .6; f.n.position = Vector3(cos(f.a) * 2.6, f.y + sin(f.a * 3.0) * .06, sin(f.a) * 1.6); f.n.rotation.y = -f.a
	var mm := shots.multimesh; var i := 0; var left := []
	for f in fly:
		f.t += dt; if f.t > f.T: continue
		left.append(f); if i >= 160: continue
		var u := clampf(f.t / f.T, 0, 1); var p: Vector3 = f.a.lerp(f.b, u) + Vector3(0, f.h * 4 * u * (1 - u), 0); var u2 := u + .02; var p2: Vector3 = f.a.lerp(f.b, u2) + Vector3(0, f.h * 4 * u2 * (1 - u2), 0); var d := p2 - p
		mm.set_instance_transform(i, Transform3D(Basis.looking_at(d, Vector3.UP if absf(d.normalized().y) < .98 else Vector3.RIGHT) if f.t >= 0 and d.length() > .0001 else Basis().scaled(Vector3.ZERO), p)); i += 1
	for j in range(i, mini(160, i + fly.size() - left.size() + 1)): mm.set_instance_transform(j, Transform3D(Basis().scaled(Vector3.ZERO), Vector3.ZERO))
	fly = left
func _put(g: Dictionary, m: Dictionary, B: Basis, p: Vector3, an: int, sp: float) -> void:
	for k in g.parts.size():
		var a := an
		if g.u == "cav": a = an if k < 1 else (0 if k == 1 else Folk.RIDE)
		if g.u == "cav" and k == 0: a = Folk.WALK if an == Folk.MARCH else (Folk.RUN if an == Folk.RUN else 0)
		Folk.put(g.parts[k][0], m.i, Transform3D(B, p + B * Vector3(0, g.parts[k][1], 0)), m.ph, a, m.sd, sp)
func _cam(dt: float) -> void:
	auto_ += dt; shake = maxf(0, shake - dt); var y := yaw + sin(auto_ * .09) * .16; var c := Vector3(sin(y) * cos(pitch), sin(pitch), cos(y) * cos(pitch)) * zoom; cam.look_at_from_position(c + Vector3(rn.randf() - .5, rn.randf() - .5, 0) * shake * .10, Vector3(0, .12, -.25))
func input(e: InputEvent) -> void:
	if e is InputEventMouseMotion and e.button_mask: yaw -= e.relative.x * .005; pitch = clampf(pitch + e.relative.y * .004, .10, 1.2)
	elif e is InputEventMouseButton and e.pressed: if e.button_index == MOUSE_BUTTON_WHEEL_UP: zoom = maxf(2.2, zoom * .9)
	if e is InputEventMouseButton and e.pressed and e.button_index == MOUSE_BUTTON_WHEEL_DOWN: zoom = minf(11.0, zoom * 1.1)
