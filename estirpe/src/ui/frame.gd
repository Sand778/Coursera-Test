class_name Frame
extends PanelContainer
## Ventana con marco doble y cantoneras.
var paper := false
func _init() -> void: mouse_filter = Control.MOUSE_FILTER_STOP
func _draw() -> void:
	var c := Ui.GOLD if not paper else Color("8d6b43"); var r := Rect2(Vector2(6, 6), size - Vector2(12, 12))
	draw_rect(r, Color(c, .35), false, 1.0)
	for k in [[r.position, Vector2(1, 1)], [r.position + Vector2(r.size.x, 0), Vector2(-1, 1)], [r.end, Vector2(-1, -1)], [r.position + Vector2(0, r.size.y), Vector2(1, -1)]]:
		var p: Vector2 = k[0]; var d: Vector2 = k[1]
		draw_colored_polygon(PackedVector2Array([p, p + Vector2(18, 0) * d, p + Vector2(7, 7) * d, p + Vector2(0, 18) * d]), Color(c, .85))
		draw_line(p + Vector2(12, 12) * d, p + Vector2(38, 12) * d, Color(c, .4), 1.0); draw_line(p + Vector2(12, 12) * d, p + Vector2(12, 38) * d, Color(c, .4), 1.0)
