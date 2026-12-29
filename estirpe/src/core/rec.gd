class_name Rec
extends RefCounted
## Registro serializable: guarda y restaura sus propias variables de script.

static var _fields := {}

func _flist() -> Array:
	var key: String = get_script().resource_path
	if not _fields.has(key):
		var l := []
		for p in get_property_list():
			if p.usage & PROPERTY_USAGE_SCRIPT_VARIABLE and not String(p.name).begins_with("_"): l.append(p.name)
		_fields[key] = l
	return _fields[key]

func pack() -> Dictionary:
	var d := {}
	for f in _flist(): d[f] = get(f)
	return d

func unpack(d: Dictionary) -> void:
	for f in _flist():
		if not d.has(f): continue
		var cur = get(f)
		if cur is Array and d[f] is Array: cur.assign(d[f])
		else: set(f, d[f])
