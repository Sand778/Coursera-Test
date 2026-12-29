class_name WinMenu
extends Box
var game: Game
func _ready() -> void:
	setup(T.s("Pausa|Paused"), Vector2(480, 0), "pause-button", false)
	for x in [["Volver al juego|Back to game", close, "Primary"], ["Guardar o cargar|Save or load", func(): add_child(SaveBox.new(game)), ""], ["Ajustes|Settings", func(): add_child(SettingsBox.new()), ""], ["Logros|Achievements", func(): add_child(AchBox.new()), ""], ["Menú principal|Main menu", func(): G.save("auto"); Main.me.go("menu"), ""], ["Guardar y salir|Save and quit", func(): Main.me.quit(), "Danger"]]: var b := Ui.btn(T.s(x[0]), x[1], "", x[2]); b.custom_minimum_size.y = 52; body.add_child(b)
