extends SceneTree
## Convierte los originales de art/ en recursos listos para la tarjeta grafica en gen/ (no va a git).
## godot --headless --path . -s tools/build_assets.gd -- [mat|models|people] [parte/total]
func _init() -> void:
	var a := OS.get_cmdline_user_args(); var what: String = a[0] if a.size() else "all"; var part := [0, 1]
	if a.size() > 1: part = [int(a[1].get_slice("/", 0)), int(a[1].get_slice("/", 1))]
	var t := Time.get_ticks_msec()
	if what in ["mat", "all"]: _mat(part)
	if what in ["mat", "veg", "all"] and part[0] == 0: _leaves()
	if what in ["models", "all"]: _models(part)
	if what in ["human", "all"]: _human()
	print("assets ", what, " ", (Time.get_ticks_msec() - t) / 1000.0, " s"); quit()

func _fresh(src: String, dst: String) -> bool: return FileAccess.file_exists(dst) and FileAccess.get_modified_time(dst) >= FileAccess.get_modified_time(src)

func _mat(part: Array) -> void:
	DirAccess.make_dir_recursive_absolute("res://gen/mat"); var j: Dictionary = JSON.parse_string(FileAccess.get_file_as_string("res://art/mat/mats.json")); var i := 0
	DirAccess.copy_absolute("res://art/mat/mats.json", "res://gen/mat/mats.json")
	for k in j:
		i += 1
		if i % part[1] != part[0]: continue
		for s in ["a", "n", "o"]:
			var src := "res://art/mat/%s_%s.webp" % [k, s]; var dst := "res://gen/mat/%s_%s.res" % [k, s]
			if _fresh(src, dst): continue
			var im := Image.new(); var e := im.load_webp_from_buffer(FileAccess.get_file_as_bytes(src)); assert(e == OK)
			if s == "a": im.convert(Image.FORMAT_RGB8);
			im.generate_mipmaps(s == "n")
			if s == "n": im.compress(Image.COMPRESS_S3TC, Image.COMPRESS_SOURCE_NORMAL)
			elif s == "a": im.compress(Image.COMPRESS_BPTC, Image.COMPRESS_SOURCE_SRGB)
			else: im.compress(Image.COMPRESS_BPTC, Image.COMPRESS_SOURCE_GENERIC)
			ResourceSaver.save(im, dst, ResourceSaver.FLAG_COMPRESS)

## hojas: 16 capas de 512 px con cobertura de transparencia conservada en cada nivel
func _leaves() -> void:
	DirAccess.make_dir_recursive_absolute("res://gen/mat")
	for w in ["water_n", "noise"]:
		if _fresh("res://art/veg/%s.webp" % w, "res://gen/mat/%s.res" % w): continue
		var wi := Image.new(); wi.load_webp_from_buffer(FileAccess.get_file_as_bytes("res://art/veg/%s.webp" % w)); wi.convert(Image.FORMAT_RGB8 if w == "water_n" else Image.FORMAT_RGBA8); wi.generate_mipmaps(w == "water_n"); wi.compress(Image.COMPRESS_S3TC if w == "water_n" else Image.COMPRESS_BPTC, Image.COMPRESS_SOURCE_NORMAL if w == "water_n" else Image.COMPRESS_SOURCE_GENERIC); ResourceSaver.save(ImageTexture.create_from_image(wi), "res://gen/mat/%s.res" % w, ResourceSaver.FLAG_COMPRESS)
	for s in ["a", "n"]:
		var src := "res://art/veg/leaf_%s.webp" % s
		if _fresh(src, "res://gen/mat/leaf_%s15.res" % s): continue
		var im := Image.new(); im.load_webp_from_buffer(FileAccess.get_file_as_bytes(src))
		for i in 16:
			var c := im.get_region(Rect2i(i % 4 * 512, i / 4 * 512, 512, 512)); c.convert(Image.FORMAT_RGBA8 if s == "a" else Image.FORMAT_RGB8); c.generate_mipmaps(s == "n")
			if s == "a": c = _coverage(c); c.compress(Image.COMPRESS_BPTC, Image.COMPRESS_SOURCE_SRGB)
			else: c.compress(Image.COMPRESS_S3TC, Image.COMPRESS_SOURCE_NORMAL)
			ResourceSaver.save(c, "res://gen/mat/leaf_%s%d.res" % [s, i], ResourceSaver.FLAG_COMPRESS)
func _coverage(im: Image) -> Image:
	var d := im.get_data(); var n0 := 512 * 512; var cnt := 0
	for i in range(3, n0 * 4, 4): if d[i] > 110: cnt += 1
	var want := float(cnt) / n0
	for l in range(1, im.get_mipmap_count() + 1):
		var o := im.get_mipmap_offset(l); var w := maxi(1, 512 >> l); var n := w * w; var h := PackedInt32Array(); h.resize(256)
		for i in n: h[d[o + i * 4 + 3]] += 1
		var acc := 0; var th := 255
		while th > 1 and float(acc) / n < want: acc += h[th]; th -= 1
		var k := 110.0 / maxf(8.0, th + 1.0)
		for i in n: d[o + i * 4 + 3] = mini(255, int(d[o + i * 4 + 3] * k))
	return Image.create_from_data(512, 512, true, Image.FORMAT_RGBA8, d)

func _models(part: Array) -> void:
	var d := "res://art/models"
	if not DirAccess.dir_exists_absolute(d): return
	DirAccess.make_dir_recursive_absolute("res://gen/models"); var i := 0; DirAccess.copy_absolute(d + "/marks.json", "res://gen/models/marks.json")
	for f in DirAccess.get_files_at(d):
		if not f.ends_with(".bin"): continue
		i += 1
		if i % part[1] != part[0]: continue
		var src := d + "/" + f; var dst := "res://gen/models/" + f.get_basename() + ".res"
		if _fresh(src, dst): continue
		var set_ := ModelSet.new(); var b := FileAccess.get_file_as_bytes(src).decompress_dynamic(-1, FileAccess.COMPRESSION_DEFLATE); var o := 4
		for q in b.decode_u32(0):
			var n := b.decode_u32(o); var m := b.decode_u32(o + 4); o += 8; var ar := []; ar.resize(Mesh.ARRAY_MAX)
			ar[Mesh.ARRAY_VERTEX] = _v3(b.slice(o, o + n * 12).to_float32_array()); o += n * 12
			ar[Mesh.ARRAY_NORMAL] = _v3(b.slice(o, o + n * 12).to_float32_array()); o += n * 12
			ar[Mesh.ARRAY_TANGENT] = b.slice(o, o + n * 16).to_float32_array(); o += n * 16
			ar[Mesh.ARRAY_TEX_UV] = _v2(b.slice(o, o + n * 8).to_float32_array()); o += n * 8
			ar[Mesh.ARRAY_TEX_UV2] = _v2(b.slice(o, o + n * 8).to_float32_array()); o += n * 8
			var c := PackedColorArray(); c.resize(n)
			for x in n: c[x] = Color(b[o + x * 4] / 255.0, b[o + x * 4 + 1] / 255.0, b[o + x * 4 + 2] / 255.0, b[o + x * 4 + 3] / 255.0)
			ar[Mesh.ARRAY_COLOR] = c; o += n * 4; var ix := b.slice(o, o + m * 12).to_int32_array(); o += m * 12
			# las hojas (capa >= 100) van en su propia superficie, con recorte por transparencia
			var am := ArrayMesh.new(); var sol := PackedInt32Array(); var lf := PackedInt32Array(); var u2: PackedVector2Array = ar[Mesh.ARRAY_TEX_UV2]
			for t in range(0, ix.size(), 3): (lf if u2[ix[t]].x >= 99.5 else sol).append_array(ix.slice(t, t + 3))
			for it in [[sol, "s"], [lf, "l"]]:
				if it[0].is_empty(): continue
				var a2 := _pick(ar, it[0]); am.add_surface_from_arrays(Mesh.PRIMITIVE_TRIANGLES, a2, [], {}, Mesh.ARRAY_FLAG_COMPRESS_ATTRIBUTES); am.surface_set_name(am.get_surface_count() - 1, it[1])
			set_.lods.append(am)
		ResourceSaver.save(set_, dst, ResourceSaver.FLAG_COMPRESS)
## se queda solo con los vertices que usa un grupo de triangulos
func _pick(ar: Array, ix: PackedInt32Array) -> Array:
	var n: int = ar[Mesh.ARRAY_VERTEX].size(); var mp := PackedInt32Array(); mp.resize(n); mp.fill(-1); var us := PackedInt32Array()
	for i in ix.size():
		var v := ix[i]
		if mp[v] < 0: mp[v] = us.size(); us.append(v)
		ix[i] = mp[v]
	var r := []; r.resize(Mesh.ARRAY_MAX); r[Mesh.ARRAY_INDEX] = ix
	if us.size() == n and mp[0] == 0 and mp[n - 1] == n - 1 and us == PackedInt32Array(range(n)):
		for k in Mesh.ARRAY_INDEX: r[k] = ar[k]
		return r
	for k in Mesh.ARRAY_INDEX:
		if ar[k] == null: continue
		var o = ar[k].duplicate()
		if k == Mesh.ARRAY_TANGENT:
			o.resize(us.size() * 4)
			for i in us.size(): for c in 4: o[i * 4 + c] = ar[k][us[i] * 4 + c]
		else:
			o.resize(us.size())
			for i in us.size(): o[i] = ar[k][us[i]]
		r[k] = o
	return r
func _v3(f: PackedFloat32Array) -> PackedVector3Array:
	var r := PackedVector3Array(); r.resize(f.size() / 3)
	for i in r.size(): r[i] = Vector3(f[i * 3], f[i * 3 + 1], f[i * 3 + 2])
	return r
func _v2(f: PackedFloat32Array) -> PackedVector2Array:
	var r := PackedVector2Array(); r.resize(f.size() / 2)
	for i in r.size(): r[i] = Vector2(f[i * 2], f[i * 2 + 1])
	return r

## personas: mallas con morfos, pieles, pelo y telas
func _human() -> void:
	var d := "res://art/human"; var g := "res://gen/human"; DirAccess.make_dir_recursive_absolute(g); DirAccess.copy_absolute(d + "/human.json", g + "/human.json"); var fs := DirAccess.get_files_at(d); var bins := []
	for f in fs: if f.ends_with(".bin") and not _fresh(d + "/" + f, g + "/" + f.get_basename() + ".res"): bins.append(f.get_basename())
	for q in bins: _hmesh(d + "/" + q + ".bin", g + "/" + q + ".res")   # en el hilo principal: crear mallas necesita al servidor grafico
	for f in fs:
		var n: String = f.get_basename(); var dst := g + "/" + n + ".res"
		if not f.ends_with(".webp") or _fresh(d + "/" + f, dst): continue
		var im := Image.new(); im.load_webp_from_buffer(FileAccess.get_file_as_bytes(d + "/" + f)); var al := n.begins_with("hair") or n.begins_with("brow") or n.begins_with("lash") or n.begins_with("eye"); im.convert(Image.FORMAT_RGBA8 if al else Image.FORMAT_RGB8); im.generate_mipmaps()
		im.compress(Image.COMPRESS_BPTC, Image.COMPRESS_SOURCE_SRGB); ResourceSaver.save(ImageTexture.create_from_image(im), dst, ResourceSaver.FLAG_COMPRESS)
func _hmesh(src: String, dst: String) -> void:
	var b := FileAccess.get_file_as_bytes(src).decompress_dynamic(-1, FileAccess.COMPRESSION_DEFLATE); var hl := b.decode_u32(0); var h: Dictionary = JSON.parse_string(b.slice(4, 4 + hl).get_string_from_utf8()); var o := 4 + hl; var n := int(h.n); var ar := []; ar.resize(Mesh.ARRAY_MAX)
	var v := b.slice(o, o + n * 12).to_vector3_array(); o += n * 12; var m := b.slice(o, o + n * 12).to_vector3_array(); o += n * 12; ar[Mesh.ARRAY_VERTEX] = v; ar[Mesh.ARRAY_NORMAL] = m
	ar[Mesh.ARRAY_TEX_UV] = b.slice(o, o + n * 8).to_vector2_array(); o += n * 8; ar[Mesh.ARRAY_TEX_UV2] = b.slice(o, o + n * 8).to_vector2_array(); o += n * 8
	var c := PackedColorArray(); c.resize(n)
	for x in n: c[x] = Color(b[o + x * 4] / 255.0, b[o + x * 4 + 1] / 255.0, b[o + x * 4 + 2] / 255.0, b[o + x * 4 + 3] / 255.0)
	ar[Mesh.ARRAY_COLOR] = c; o += n * 4; ar[Mesh.ARRAY_INDEX] = b.slice(o, o + int(h.i) * 4).to_int32_array(); o += int(h.i) * 4
	var me := ArrayMesh.new(); me.blend_shape_mode = Mesh.BLEND_SHAPE_MODE_NORMALIZED; var sh := []
	for s in h.sh:
		me.add_blend_shape(s); var dv := b.slice(o, o + n * 12).to_vector3_array(); o += n * 12; var dn := b.slice(o, o + n * 12).to_vector3_array(); o += n * 12
		for i in n: dv[i] += v[i]; dn[i] = (dn[i] + m[i]).normalized()
		var a := []; a.resize(Mesh.ARRAY_MAX); a[Mesh.ARRAY_VERTEX] = dv; a[Mesh.ARRAY_NORMAL] = dn; sh.append(a)
	me.add_surface_from_arrays(Mesh.PRIMITIVE_TRIANGLES, ar, sh); me.surface_set_name(0, h.kind); me.set_meta("tex", h.tex); ResourceSaver.save(me, dst, ResourceSaver.FLAG_COMPRESS)
