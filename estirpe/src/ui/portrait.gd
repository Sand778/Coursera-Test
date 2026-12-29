class_name Portrait
extends TextureRect
## Retrato de una persona. Se dibuja una vez en GPU y se guarda en cache.
const SZ := Vector2i(256, 320)
static var cache := {}
static var order: Array = []
static var queue: Array = []
static var studio: Studio
static var ph: Texture2D
var key := ""

class Studio extends SubViewport:
	var rect: ColorRect; var mat: ShaderMaterial; var cur: Array = []; var wait := 0
	func _init() -> void:
		size = Portrait.SZ; render_target_update_mode = SubViewport.UPDATE_DISABLED; disable_3d = true; transparent_bg = false; gui_disable_input = true
		mat = ShaderMaterial.new(); mat.shader = load("res://shaders/portrait.gdshader"); rect = ColorRect.new(); rect.material = mat; add_child(rect); process_mode = Node.PROCESS_MODE_ALWAYS
	func _process(_d: float) -> void:
		if cur.size():
			wait -= 1
			if wait > 0: return
			var im := get_texture().get_image()
			if im and not im.is_empty():
				var tx := ImageTexture.create_from_image(im)
				if not cur[1].has("_live"): Portrait._store(cur[0], tx)
				for w in cur[2]: if is_instance_valid(w) and w.key == cur[0]: w.texture = tx
			cur = []
		if Portrait.queue.size():
			cur = Portrait.queue.pop_front(); var d: Dictionary = cur[1]; size = d.get("_size", Portrait.SZ); rect.size = Vector2(size) * 2.0; rect.position = Vector2(-size.x, 0)
			for k in d: if not k.begins_with("_"): mat.set_shader_parameter(k, d[k])
			mat.set_shader_parameter("asp", float(size.x) / size.y); render_target_update_mode = SubViewport.UPDATE_ONCE; wait = 2

static func _store(k: String, tx: Texture2D) -> void:
	cache[k] = tx; order.append(k)
	if order.size() > 500: cache.erase(order.pop_front())

static func hat_of(s: Sim, p: Person) -> int:
	if s == null or p.age(s.year) < 14: return 0
	for r in ([s.R()] if p.id == s.me else ([s.realms.get(s.houses[p.house].realm)] if p.house and s.houses.has(p.house) else [])):
		if r and r.ruler == p.id: return {tribe=3, kingdom=1, empire=2 if s.era <= 4 else 1, theocracy=2}.get(r.gov, 0)
	return 0
static func params(dna: Dictionary, female: bool, age: float, era: int, c1: String, c2: String, hat := 0) -> Dictionary:
	var d := {}
	for g in DNA.GENES: d[g] = float(dna.get(g, .5))
	d.merge({hair=int(dna.get("hair", 1)), beard=int(dna.get("beard", 0)) if age >= 18 else 0, mark=int(dna.get("mark", 0)) if age >= 14 else 0, female=female, age=float(age), era=era, c1=Color(c1), c2=Color(c2), hat=hat, yaw=.38, zoom=0.0, dead=false}, true)
	return d
static func make(d: Dictionary, sz: Vector2) -> Portrait:
	var t := Portrait.new(); t.custom_minimum_size = sz; t.expand_mode = TextureRect.EXPAND_IGNORE_SIZE; t.stretch_mode = TextureRect.STRETCH_KEEP_ASPECT_COVERED; t.clip_contents = true; t.mouse_filter = Control.MOUSE_FILTER_PASS; t.set_dna(d); return t
static func of(s: Sim, p: Person, sz: Vector2) -> Portrait:
	var a: float = p.age(s.year); a = snappedf(a, 2.0) if a < 20 else snappedf(a, 6.0)
	var f: Dictionary = s.houses[p.house].flag if p.house and s.houses.has(p.house) else {a="4a4038", b="b8a888"}
	return make(params(p.dna, p.female, a, s.era, f.a, f.b, hat_of(s, p)), sz)
func set_dna(d: Dictionary) -> void:
	key = str(d.hash())
	if cache.has(key): texture = cache[key]; return
	if texture == null: texture = _silhouette()
	if d.has("_live"): queue = queue.filter(func(q): return not (q[2].size() == 1 and is_same(q[2][0], self)))
	for q in queue: if q[0] == key: q[2].append(self); return
	if studio and studio.cur.size() and studio.cur[0] == key: studio.cur[2].append(self); return
	queue.append([key, d, [self]])
static func _silhouette() -> Texture2D:
	if ph: return ph
	var im := Image.create_empty(32, 40, false, Image.FORMAT_RGBA8); im.fill(Color("1c1511"))
	for y in 40: for x in 32:
		var a := Vector2((x - 16) / 8.0, (y - 16) / 10.0).length(); var b := Vector2((x - 16) / 15.0, (y - 40) / 12.0).length()
		if a < 1 or b < 1: im.set_pixel(x, y, Color("33271d"))
	ph = ImageTexture.create_from_image(im); return ph
