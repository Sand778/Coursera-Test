class_name Mat
## Biblioteca de materiales: tres texturas en capas (color, normal, oclusion/rugosidad/metal/luz) que comparten todos los modelos.
static var ids := {}
static var tile := {}
static var arr := []                 ## [albedo, normal, orm] como Texture2DArray
static var bld: ShaderMaterial       ## edificios y objetos
static var leaf: ShaderMaterial      ## hojas, hierba y flores
static var skip := 0                 ## niveles de detalle de textura que se descartan (0 = 1024 px, 1 = 512, 2 = 256)

static func ready() -> void:
	if arr.size(): return
	var j: Dictionary = JSON.parse_string(FileAccess.get_file_as_string("res://gen/mat/mats.json")); var n := j.size(); var ks := []; ks.resize(n)
	for k in j: ids[k] = int(j[k].i); tile[k] = float(j[k].tile); ks[int(j[k].i)] = k
	for s in ["a", "n", "o"]:
		var im: Array[Image] = []; im.resize(n)
		var g := WorkerThreadPool.add_group_task(func(i: int) -> void: im[i] = _mip(ResourceLoader.load("res://gen/mat/%s_%s.res" % [ks[i], s], "", ResourceLoader.CACHE_MODE_IGNORE)), n)
		WorkerThreadPool.wait_for_group_task_completion(g)
		var t := Texture2DArray.new(); t.create_from_images(im); arr.append(t)
	for s in ["a", "n"]:
		var im: Array[Image] = []
		for i in 16: im.append(_mip(ResourceLoader.load("res://gen/mat/leaf_%s%d.res" % [s, i], "", ResourceLoader.CACHE_MODE_IGNORE)))
		var t := Texture2DArray.new(); t.create_from_images(im); arr.append(t)
	leaf = ShaderMaterial.new(); leaf.shader = load("res://shaders/leaf.gdshader"); leaf.set_shader_parameter("ta", arr[3]); leaf.set_shader_parameter("tn", arr[4])
	bld = ShaderMaterial.new(); bld.shader = load("res://shaders/build.gdshader"); bind(bld)
static func bind(m: ShaderMaterial) -> void: m.set_shader_parameter("ta", arr[0]); m.set_shader_parameter("tn", arr[1]); m.set_shader_parameter("to", arr[2])
## quita los primeros niveles sin descomprimir
static func _mip(im: Image) -> Image:
	if skip <= 0: return im
	var s := im.get_width() >> skip; return Image.create_from_data(s, s, true, im.get_format(), im.get_data().slice(im.get_mipmap_offset(skip)))
## modelo de gen/models con sus materiales ya puestos; nulo si no existe
static var _ms := {}
static func model(n: String) -> ModelSet:
	if not _ms.has(n):
		var p := "res://gen/models/%s.res" % n; var m: ModelSet = null
		if ResourceLoader.exists(p):
			ready(); m = load(p)
			for l in m.lods: for i in l.get_surface_count(): l.surface_set_material(i, leaf if l.surface_get_name(i) == "l" else bld)
		_ms[n] = m
	return _ms[n]
static func noise() -> Texture2D: return load("res://gen/mat/noise.res")
static var _marks := {}
## puntos de humo, fuego y luz de un modelo: [[tipo, x, y, z], ...]
static func marks(n: String) -> Array:
	if _marks.is_empty(): _marks = JSON.parse_string(FileAccess.get_file_as_string("res://gen/models/marks.json"))
	return _marks.get(n, [])
static func terrain() -> ShaderMaterial: ready(); var m := ShaderMaterial.new(); m.shader = load("res://shaders/soil.gdshader"); m.set_shader_parameter("ta", arr[0]); m.set_shader_parameter("tn", arr[1]); m.set_shader_parameter("noise", noise()); return m
static func sea() -> ShaderMaterial: var m := ShaderMaterial.new(); m.shader = load("res://shaders/sea.gdshader"); m.set_shader_parameter("wn", load("res://gen/mat/water_n.res")); m.set_shader_parameter("noise", noise()); return m
static func lin(h: String) -> Vector3: var c := Color(h).srgb_to_linear(); return Vector3(c.r, c.g, c.b)
