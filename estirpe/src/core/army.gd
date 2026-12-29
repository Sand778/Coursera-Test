class_name Army
extends Rec
var id := 0
var realm := 0
var name := ""
var pid := 0
var path: Array = []
var prog := 0.0
var units := {}
var commander := 0
var morale := 1.0
var war := 0
var _fx := Vector2.ZERO
func size() -> float:
	var n := 0.0
	for k in units: n += units[k]
	return n
