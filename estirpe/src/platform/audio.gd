extends Node
## Musica por era con fundidos, ambiente y efectos con varias voces.
const MUS := "res://assets/audio/music/%s.ogg"
const SFX := "res://assets/audio/sfx/%s.wav"
var a: AudioStreamPlayer
var b: AudioStreamPlayer
var amb: AudioStreamPlayer
var voices: Array[AudioStreamPlayer] = []
var now := ""
var amb_now := ""
var vi := 0
var last := {}
var tw: Tween
func _ready() -> void:
	process_mode = Node.PROCESS_MODE_ALWAYS
	for n in ["Musica", "Efectos", "Ambiente"]: AudioServer.add_bus(); AudioServer.set_bus_name(AudioServer.bus_count - 1, n); AudioServer.set_bus_send(AudioServer.bus_count - 1, "Master")
	a = _pl("Musica"); b = _pl("Musica"); amb = _pl("Ambiente")
	for i in 10: voices.append(_pl("Efectos"))
	volumes()
func _pl(bus: String) -> AudioStreamPlayer: var p := AudioStreamPlayer.new(); p.bus = bus; add_child(p); return p
func volumes() -> void:
	for x in [["Master", G.settings.master], ["Musica", G.settings.music * .8], ["Ambiente", G.settings.sfx * .5], ["Efectos", G.settings.sfx]]: var i := AudioServer.get_bus_index(x[0]); AudioServer.set_bus_volume_db(i, linear_to_db(maxf(x[1], .0001))); AudioServer.set_bus_mute(i, x[1] < .005)
func _stream(path: String) -> AudioStream:
	if not ResourceLoader.exists(path): return null
	var s: AudioStream = load(path)
	if s is AudioStreamOggVorbis: s.loop = true
	return s
func music(n: String) -> void:
	if n == now: return
	var s := _stream(MUS % n)
	if s == null: return
	now = n; var o := a; a = b; b = o; a.stream = s; a.volume_db = -40; a.play()
	if tw: tw.kill()
	var t := .6 if n == "battle" else 2.2; tw = create_tween().set_parallel(); tw.tween_property(a, "volume_db", 0.0, t).set_trans(Tween.TRANS_SINE); tw.tween_property(b, "volume_db", -50.0, t).set_trans(Tween.TRANS_SINE); tw.chain().tween_callback(b.stop)
func ambient(n: String) -> void:
	if n == amb_now: return
	amb_now = n
	if n == "": amb.stop(); return
	var s := _stream(MUS % ("amb_" + n))
	if s: amb.stream = s; amb.play()
## Capas de ambiente de la ciudad (lluvia, noche, gente, motores): cada una con su volumen, 0 las apaga.
var caps := {}
func layers(v: Dictionary) -> void:
	for k in ["lluvia", "noche", "gente", "motor"]:
		var x: float = v.get(k, 0.0)
		if not caps.has(k):
			if x < .02: continue
			var s := _stream(MUS % ("cap_" + k)); if s == null: continue
			caps[k] = _pl("Ambiente"); caps[k].stream = s; caps[k].volume_db = -60
		var p: AudioStreamPlayer = caps[k]; var lv := move_toward(db_to_linear(p.volume_db), x, .03); p.volume_db = linear_to_db(maxf(lv, .001))
		if lv > .012 and not p.playing: p.play()
		elif lv <= .012 and p.playing: p.stop()
func hush() -> void: for p in caps.values(): p.stop(); p.volume_db = -60
func play(n: String) -> void:
	## el mismo efecto no se repite antes de 45 ms para no saturar
	var t := Time.get_ticks_msec()
	if t - last.get(n, -999) < 45: return
	last[n] = t; var s := _stream(SFX % n)
	if s == null: return
	vi = (vi + 1) % voices.size(); var p := voices[vi]; p.stream = s; p.pitch_scale = randf_range(.97, 1.03) if n in ["click","tick","page","coins","build"] else 1.0; p.play()
