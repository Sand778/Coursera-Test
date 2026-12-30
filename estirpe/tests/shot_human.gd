extends Node
## Lamina de personas: salida modo(bust|full|pre|hair|beard|age|era) [ancho alto columnas]
func _ready() -> void:
	var a := OS.get_cmdline_user_args(); var mode: String = a[1]; var w := int(a[2]) if a.size() > 2 else 256; var hh := int(a[3]) if a.size() > 3 else 320; var cols := int(a[4]) if a.size() > 4 else 8; var L := []
	var t := Time.get_ticks_msec(); Human.ready_(); Mat.ready(); print("listo ms ", Time.get_ticks_msec() - t); var mk := func(i: int, age: float, era: int, x := {}) -> Dictionary: var d := Portrait.params(DNA.preset(i), DNA.PRESETS[i].f, age, era, "8c2f2a", "d9a648", 0); d.merge(x, true); return d
	match mode:
		"pre": for i in 16: L.append(mk.call(i, 26, 1 + i % 10))
		"hair": for i in DNA.HAIRS.size(): L.append(mk.call([2, 3][i % 2], 26, 2, {hair=i, beard=0}))
		"beard": for i in DNA.BEARDS.size(): L.append(mk.call([3, 1, 11, 5][i % 4], 34, 3, {beard=i, hair=1, mark=0}))
		"king": for i in DNA.BEARDS.size(): L.append(mk.call([3, 1, 11, 5][i % 4], 44, 5, {beard=i, hair=1, mark=0, hat=1}))
		"age": for g in [3, 2]: for q in [2, 6, 11, 17, 30, 45, 62, 80]: L.append(mk.call(g, q, 5))
		"mark": for i in 6: L.append(mk.call([1, 2, 5, 9][i % 4], 28, 2, {mark=i, hair=1}))
		"hat": for i in range(1, 5): for e in [1, 3, 5, 7]: L.append(mk.call([3, 2, 5, 6][i - 1], 40, e, {hat=i}))
		_: for e in range(1, 11): for f in 2: L.append(mk.call([3, 2, 1, 14][f + 2 * (e % 2)], 30, e))
	if a.size() > 5: L = L.slice(int(a[5].get_slice("-", 0)), int(a[5].get_slice("-", 1)))
	var im := Image.create_empty(w * cols, hh * int(ceil(L.size() / float(cols))), false, Image.FORMAT_RGB8); var st := Studio3D.new(Vector2i(w, hh)); add_child(st)
	for i in L.size():
		t = Time.get_ticks_msec(); st.pose(L[i], .38, 1.0 if mode == "full" else 0.0); var t1 := Time.get_ticks_msec(); st.render_target_update_mode = SubViewport.UPDATE_ONCE
		for k in 3: await get_tree().process_frame
		var g := st.get_texture().get_image(); g.convert(Image.FORMAT_RGB8); im.blit_rect(g, Rect2i(0, 0, w, hh), Vector2i(i % cols * w, i / cols * hh)); if i < 3: print("pose ", t1 - t, " cuadro ", Time.get_ticks_msec() - t1)
	im.save_png(a[0]); print("captura ", a[0]); get_tree().quit()
