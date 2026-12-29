class_name Scatter
## Reparte muchos modelos iguales por trozos de terreno, con niveles de detalle segun la distancia.
## o = {modelo: [Transform3D]}; ends = distancia hasta la que se ve cada nivel de detalle
static func plant(root: Node3D, o: Dictionary, chunk := 12.0, ends := [16.0, 42.0, 400.0], shadow := true, first := 0) -> Array:
	var out := []
	for k in o:
		var ms := Mat.model(k); if ms == null: continue
		var by := {}
		for t: Transform3D in o[k]: var c := Vector2i(floori(t.origin.x / chunk), floori(t.origin.z / chunk)); by.get_or_add(c, []).append(t)
		for c in by:
			var ts: Array = by[c]; var o0 := Vector3((c.x + .5) * chunk, 0, (c.y + .5) * chunk)
			for l in range(first, ends.size()):
				if ends[l] <= 0: continue
				var mm := MultiMesh.new(); mm.transform_format = MultiMesh.TRANSFORM_3D; mm.mesh = ms.lod(l); mm.instance_count = ts.size()
				for i in ts.size(): var t: Transform3D = ts[i]; t.origin -= o0; mm.set_instance_transform(i, t)
				var n := MultiMeshInstance3D.new(); n.multimesh = mm; n.position = o0; n.visibility_range_begin = 0.0 if l == first else ends[l - 1]; n.visibility_range_end = ends[l]
				n.cast_shadow = GeometryInstance3D.SHADOW_CASTING_SETTING_ON if shadow and l < 2 else GeometryInstance3D.SHADOW_CASTING_SETTING_OFF; root.add_child(n); out.append(n)
	return out
