class_name ModelSet
extends Resource
## Un modelo con sus niveles de detalle: 0 cercano, 1 medio, 2 lejano (mapa del mundo y sombras).
@export var lods: Array[ArrayMesh] = []
func lod(i: int) -> ArrayMesh: return lods[mini(i, lods.size() - 1)]
