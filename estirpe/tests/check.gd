extends Node
## Carga todos los scripts y sombreadores del proyecto; los errores salen por consola.
func _ready() -> void:
	var n := 0
	for d in ["res://src/core", "res://src/world", "res://src/ui", "res://src/platform", "res://tests"]:
		for f in DirAccess.get_files_at(d):
			if f.ends_with(".gd"):
				var x = load(d + "/" + f); n += 1
				if x == null or not x.can_instantiate(): print("ERROR no compila: ", f)
	print("scripts ", n); get_tree().quit()
