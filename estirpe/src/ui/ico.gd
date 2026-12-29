class_name Ico
static var c := {}
static func tex(n: String) -> Texture2D:
	if not c.has(n):
		var p := "res://assets/icons/%s.png" % n
		c[n] = load(p) if ResourceLoader.exists(p) else load("res://assets/icons/info.png")
		if not ResourceLoader.exists(p): push_warning("icono ausente: " + n)
	return c[n]
