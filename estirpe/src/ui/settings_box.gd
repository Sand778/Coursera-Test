class_name SettingsBox
extends Box
func _ready() -> void:
	setup(T.s("Ajustes|Settings"), Vector2(820, 760), "cog"); _fill(); closed.connect(func(): G.save_settings())
func _row(t: String, c: Control, tip := "") -> void:
	var h := Ui.h(16); var l := Ui.lab(t, 20); l.custom_minimum_size.x = 330; l.tooltip_text = tip; l.mouse_filter = Control.MOUSE_FILTER_STOP; h.add_child(l); Ui.grow(c); h.add_child(c); body.add_child(h)
func _seg(k: String, opts: Array, cb := Callable()) -> Control:
	var h := Ui.h(6)
	for i in opts.size():
		var v = opts[i][1]; h.add_child(Ui.btn(T.s(opts[i][0]), _pick.bind(k, v, cb), "", "Primary" if G.settings[k] == v else ""))
	return h
func _pick(k: String, v, cb: Callable) -> void:
	G.settings[k] = v; G.apply_settings()
	if cb.is_valid(): cb.call()
	if is_inside_tree(): _fill.call_deferred()
func _fill() -> void:
	Ui.clear(body); var yn := [["Sí|On", true], ["No|Off", false]]
	body.add_child(Ui.head(T.s("Imagen|Display"))); _row(T.s("Idioma|Language"), _seg("lang", [["Español|Español", 0], ["English|English", 1]], func(): G.lang_changed.emit()))
	_row(T.s("Pantalla completa|Full screen"), _seg("fullscreen", yn)); _row(T.s("Sincronía vertical|V-Sync"), _seg("vsync", yn)); _row(T.s("Límite de imágenes|Frame limit"), _seg("fps", [["30|30", 30], ["60|60", 60], ["120|120", 120], ["Sin límite|Unlimited", 0]]))
	_row(T.s("Tamaño de interfaz|Interface scale"), _seg("ui_scale", [["80 %|80%", .8], ["90 %|90%", .9], ["100 %|100%", 1.0], ["120 %|120%", 1.2], ["140 %|140%", 1.4]]))
	body.add_child(HSeparator.new()); body.add_child(Ui.head(T.s("Gráficos|Graphics"))); var qh := Ui.h(6)
	for i in 4: qh.add_child(Ui.btn(T.s(["Baja|Low", "Media|Medium", "Alta|High", "Ultra|Ultra"][i]), func(): G.preset(i); _pick("quality", i, Callable()), "", "Primary" if G.q() == i else ""))
	_row(T.s("Calidad general|Overall quality"), qh, T.f("Cambia todo lo de abajo de una vez. Tu tarjeta: %s.|Changes everything below at once. Your card: %s.", [G.settings.seen_gpu]))
	_row(T.s("Resolución 3D|3D resolution"), _seg("res", [["60 %|60%", .6], ["75 %|75%", .75], ["85 %|85%", .85], ["100 %|100%", 1.0]]), T.s("La interfaz siempre va a resolución completa.|The interface always runs at full resolution."))
	_row(T.s("Ajuste automático|Automatic scaling"), _seg("dyn", yn), T.s("Baja la resolución 3D un poco cuando la tarjeta no llega al límite de imágenes.|Lowers 3D resolution slightly when the card can't keep up with the frame limit."))
	_row(T.s("Sombras|Shadows"), _seg("shadows", [["No|Off", 0], ["Bajas|Low", 1], ["Medias|Medium", 2], ["Altas|High", 3]])); _row(T.s("Oclusión ambiental|Ambient occlusion"), _seg("ssao", yn)); _row(T.s("Luz avanzada|Advanced lighting"), _seg("light", yn), T.s("Luz rebotada y rayos de sol entre la bruma, en ciudades y batallas. Es lo que más exige a la tarjeta.|Bounced light and sun rays through the haze, in cities and battles. The most demanding option for your card.")); _row(T.s("Texturas|Textures"), _seg("tex", [["Medias|Medium", 0], ["Altas|High", 1]]), T.s("Se aplica al volver a abrir el juego.|Applies next time you start the game."))
	_row(T.s("Día, noche y clima|Day, night and weather"), _seg("daynight", yn), T.s("Si lo desactivas, en las ciudades siempre es una mañana despejada.|If off, cities always enjoy a clear morning."))
	body.add_child(HSeparator.new()); body.add_child(Ui.head(T.s("Sonido|Sound")))
	for k in [["master", "Volumen general|Master volume"], ["music", "Música|Music"], ["sfx", "Efectos|Effects"]]: _row(T.s(k[1]), Ui.slider(G.settings[k[0]], func(x): G.settings[k[0]] = x; Audio.volumes()))
	body.add_child(HSeparator.new()); body.add_child(Ui.head(T.s("Partida|Game")))
	_row(T.s("Dirigir las batallas|Command battles"), _seg("battles", yn), T.s("Si lo desactivas, los combates se resuelven solos.|If off, battles resolve on their own.")); _row(T.s("Guardado automático|Autosave"), _seg("autosave", [["25 años|25 years", 25], ["50 años|50 years", 50], ["100 años|100 years", 100], ["Nunca|Never", 0]])); _row(T.s("Consejos|Hints"), _seg("hints", yn))
	body.add_child(HSeparator.new()); body.add_child(Ui.head(T.s("Controles|Controls")))
	body.add_child(Ui.para(T.s("Mover: WASD, flechas o arrastrar · Acercar: rueda · Girar: botón central (en la ciudad, también el derecho)\nEspacio: pausa · 1-5: velocidad · Clic derecho en el mapa: mover el ejército elegido\nF Familia · R Reino · T Saberes · E Ejércitos · C Casas · M Mercado · B Bolsa · L Libro · V Ciudad · X Espacio · Esc Menú|Move: WASD, arrows or drag · Zoom: wheel · Rotate: middle button (in the city, also right button)\nSpace: pause · 1-5: speed · Right-click on the map: move the selected army\nF Family · R Realm · T Knowledge · E Armies · C Houses · M Market · B Exchange · L Book · V City · X Space · Esc Menu"), 18, Ui.DIM))
