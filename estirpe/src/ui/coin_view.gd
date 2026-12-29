class_name CoinView
extends Control
## Dibuja la moneda del reino: disco acunado, billete o ficha digital, con lema y retrato.
var c := {}
var bg: ColorRect
var over: Control
var port: Portrait
static func make(coin: Dictionary, sz: Vector2, who: Person = null) -> CoinView:
	var v := CoinView.new(); v.custom_minimum_size = sz; v.size = sz; v.mouse_filter = Control.MOUSE_FILTER_PASS; v.bg = ColorRect.new(); v.bg.mouse_filter = Control.MOUSE_FILTER_IGNORE; var m := ShaderMaterial.new(); m.shader = load("res://shaders/coin.gdshader"); v.bg.material = m; v.add_child(v.bg); v.over = Control.new(); v.over.mouse_filter = Control.MOUSE_FILTER_IGNORE; Ui.full(v.over); v.over.draw.connect(v._text); v.add_child(v.over)
	if who: v.port = Portrait.of(G.sim, who, Vector2(8, 10)); v.port.visible = false; v.add_child(v.port)
	v.set_coin(coin); return v
func set_coin(coin: Dictionary) -> void:
	c = coin; var m: ShaderMaterial = bg.material; var k: int = {coin=0, note=1, chip=2}.get(c.get("k", "coin"), 0); m.set_shader_parameter("kind", k); m.set_shader_parameter("metal", Color(DB.METALS[int(c.get("m", 1))].c)); m.set_shader_parameter("ink", Color(c.get("col", "4f7a5a"))); m.set_shader_parameter("shape", int(c.get("shape", 0)))
	var e: String = c.get("em", ""); m.set_shader_parameter("has_em", e != ""); if e: m.set_shader_parameter("em", Ico.tex(e))
	_lay(); over.queue_redraw()
func _ready() -> void: resized.connect(_lay); _lay()
func _process(_d: float) -> void:
	if port and bg: var ok: bool = c.get("portrait", true) and Portrait.cache.has(port.key); bg.material.set_shader_parameter("has_face", ok); if ok: bg.material.set_shader_parameter("face", port.texture)
func rc() -> Rect2:
	if c.get("k", "coin") == "note": var w := minf(size.x, size.y * 2.2); bg.material.set_shader_parameter("asp", 2.2); return Rect2((size - Vector2(w, w / 2.2)) / 2, Vector2(w, w / 2.2))
	var q := minf(size.x, size.y); return Rect2((size - Vector2(q, q)) / 2, Vector2(q, q))
func _lay() -> void: var r := rc(); bg.position = r.position; bg.size = r.size; over.queue_redraw()
func _text() -> void:
	var r := rc(); var f := Ui.title_font(); var mo := T.s(String(c.get("motto", ""))).to_upper(); var ctr := r.get_center(); var k: String = c.get("k", "coin")
	if k == "note":
		var u := r.size.y; var ink := Color(c.get("col", "4f7a5a")).darkened(.45); var n := T.s(c.n).to_upper(); var fs := int(u * .085)
		over.draw_string(f, r.position + Vector2(u * .10, u * .20), n, HORIZONTAL_ALIGNMENT_LEFT, r.size.x * .36, fs, ink); over.draw_string(f, r.position + Vector2(u * .12, u * .62), "100", HORIZONTAL_ALIGNMENT_LEFT, -1, int(u * .27), ink); if mo: over.draw_string(Ui.italic_font(), r.position + Vector2(u * .10, u * .88), T.s(String(c.motto)), HORIZONTAL_ALIGNMENT_LEFT, r.size.x * .38, int(u * .075), ink)
		if G.sim: over.draw_string(f, r.position + Vector2(r.size.x - u * .84, u * .20), G.sim.R().title().to_upper(), HORIZONTAL_ALIGNMENT_RIGHT, u * .74, int(u * .055), ink); over.draw_string(f, r.position + Vector2(r.size.x - u * .84, u * .88), "%06d" % (G.sim.year * 7), HORIZONTAL_ALIGNMENT_RIGHT, u * .74, int(u * .07), Color("8c1f28"))
		return
	if mo == "": mo = T.s(G.sim.R().name).to_upper() if G.sim else ""
	if r.size.x < 80: return
	var R := r.size.x * .5 * .755; var fz := int(r.size.x * .058); var col: Color = Color(DB.METALS[int(c.get("m", 1))].c).lightened(.45) if k == "coin" else Color(c.get("col", "4fd0e8")).lightened(.5); var tot := 0.0; var ws := []
	for i in mo.length(): var w := f.get_string_size(mo[i], 0, -1, fz).x + fz * .16; ws.append(w); tot += w
	var a := -PI / 2 - tot / R / 2
	for i in mo.length():
		a += ws[i] / R / 2; over.draw_set_transform(ctr + Vector2(cos(a), sin(a)) * R, a + PI / 2); over.draw_string(f, Vector2(-ws[i] / 2 + 1, fz * .35 + 1), mo[i], 0, -1, fz, Color(0, 0, 0, .55)); over.draw_string(f, Vector2(-ws[i] / 2, fz * .35), mo[i], 0, -1, fz, col); a += ws[i] / R / 2
	over.draw_set_transform(Vector2.ZERO)
