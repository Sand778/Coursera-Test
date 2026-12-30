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
static var fake := false    ## solo para pruebas sin tarjeta grafica: guarda la silueta en vez de dibujar

## Cola de retratos: dos estudios 3D se reparten el trabajo sin frenar el juego.
class Studio extends Node:
	var st: Array[Studio3D] = []; var cur := [[], []]; var wait := [0, 0]
	func _init() -> void: process_mode = Node.PROCESS_MODE_ALWAYS
	func _process(_d: float) -> void:
		for i in 2:
			if cur[i].size():
				wait[i] -= 1
				if wait[i] > 0: continue
				var im := st[i].get_texture().get_image()
				if im and not im.is_empty():
					if im.get_width() > Portrait.SZ.x: im.shrink_x2()
					im.convert(Image.FORMAT_RGBA8); im.generate_mipmaps(); var tx := ImageTexture.create_from_image(im); Portrait._store(cur[i][0], tx)
					for w in cur[i][2]: if is_instance_valid(w) and w.key == cur[i][0]: w.texture = tx
				cur[i] = []
			if Portrait.fake: for q in Portrait.queue: Human.weights(q[1]); Portrait._store(q[0], Portrait._silhouette())
			if Portrait.fake: Portrait.queue.clear()
			if Portrait.queue.size() and Human.warm(Portrait.queue[0][1]):
				if st.size() <= i: st.append(Studio3D.new(Portrait.SZ)); add_child(st[i])
				st[i].size = Portrait.SZ * (1 if G.settings.quality == 0 else 2); cur[i] = Portrait.queue.pop_front(); st[i].pose(cur[i][1], cur[i][1].yaw); st[i].render_target_update_mode = SubViewport.UPDATE_ONCE; wait[i] = 2

static func _store(k: String, tx: Texture2D) -> void:
	cache[k] = tx; order.append(k)
	if order.size() > 500: cache.erase(order.pop_front())

static func hat_of(s: Sim, p: Person) -> int:
	if s == null or p.age(s.year) < 14: return 0
	for r in ([s.R()] if p.id == s.me else ([s.realms.get(s.houses[p.house].realm)] if p.house and s.houses.has(p.house) else [])):
		if r and r.ruler == p.id: return {tribe=3, kingdom=1, empire=2 if s.era <= 4 else 1, theocracy=4}.get(r.gov, 0)
	return 0
static func params(dna: Dictionary, female: bool, age: float, era: int, c1: String, c2: String, hat := 0) -> Dictionary:
	var d := {}
	for g in DNA.GENES: d[g] = DNA.gene(dna, g)
	var hr := int(dna.get("hair", 1)); if hr == 7 and era > 1 and era < 9: hr = 14   # la cresta solo se lleva en la prehistoria y en el futuro
	d.merge({hair=hr, beard=int(dna.get("beard", 0)) if age >= 18 else 0, mark=int(dna.get("mark", 0)) if age >= 14 else 0, female=female, age=float(age), era=era, c1=Color(c1), c2=Color(c2), hat=hat, yaw=.38, dead=false}, true)
	return d
static func make(d: Dictionary, sz: Vector2) -> Portrait:
	var t := Portrait.new(); t.custom_minimum_size = sz; t.expand_mode = TextureRect.EXPAND_IGNORE_SIZE; t.stretch_mode = TextureRect.STRETCH_KEEP_ASPECT_COVERED; t.texture_filter = CanvasItem.TEXTURE_FILTER_LINEAR_WITH_MIPMAPS; t.clip_contents = true; t.mouse_filter = Control.MOUSE_FILTER_PASS; t.set_dna(d); return t
static func of(s: Sim, p: Person, sz: Vector2) -> Portrait:
	var a: float = p.age(s.year); a = snappedf(a, 2.0) if a < 20 else snappedf(a, 6.0)
	var f: Dictionary = s.houses[p.house].flag if p.house and s.houses.has(p.house) else {a="4a4038", b="b8a888"}
	return make(params(p.dna, p.female, a, s.era, f.a, f.b, hat_of(s, p)), sz)
func set_dna(d: Dictionary) -> void:
	key = str(d.hash())
	if cache.has(key): texture = cache[key]; return
	if texture == null: texture = _silhouette()
	for q in queue: if q[0] == key: q[2].append(self); return
	if studio: for c in studio.cur: if c.size() and c[0] == key: c[2].append(self); return
	queue.append([key, d, [self]])
static func _silhouette() -> Texture2D:
	if ph: return ph
	var im := Image.create_empty(32, 40, false, Image.FORMAT_RGBA8); im.fill(Color("1c1511"))
	for y in 40: for x in 32:
		var a := Vector2((x - 16) / 8.0, (y - 16) / 10.0).length(); var b := Vector2((x - 16) / 15.0, (y - 40) / 12.0).length()
		if a < 1 or b < 1: im.set_pixel(x, y, Color("33271d"))
	ph = ImageTexture.create_from_image(im); return ph
