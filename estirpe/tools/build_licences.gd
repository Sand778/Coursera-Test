extends SceneTree
## Escribe docs/LICENCIAS.txt con todos los avisos legales que deben acompanar al juego.
## Uso: godot --headless --path . -s tools/build_licences.gd
func _init() -> void:
	var o := "ESTIRPE: DIEZ MILENIOS\nLicencias de terceros / Third-party licences\n\nEste archivo debe distribuirse junto al juego. / This file must be distributed with the game.\n"
	o += _h("ICONOS / ICONS  -  game-icons.net") + "Creative Commons Attribution 3.0 Unported (CC BY 3.0): https://creativecommons.org/licenses/by/3.0/\nCambios: convertidos a PNG blanco de 128 px, recoloreados y redimensionados. / Changes: converted to white 128 px PNG, recoloured and resized.\n\n" + FileAccess.get_file_as_string("res://docs/licenses/iconos-autores.txt")
	o += _h("MAPA / MAP") + "Natural Earth: dominio publico / public domain. https://www.naturalearthdata.com/about/terms-of-use/\nRelieve: SRTM (NASA) y ETOPO (NOAA), dominio publico / public domain.\nImagen de base: NASA Blue Marble, NASA Earth Observatory.\n"
	o += _h("MATERIALES / MATERIALS  -  Poly Haven, ambientCG") + "Dominio publico, CC0 1.0: https://creativecommons.org/publicdomain/zero/1.0/\nPoly Haven (https://polyhaven.com): texturas escaneadas de suelos, piedra, madera, telas y tejados.\nambientCG (https://ambientcg.com), Lennart Demes: Wood027, WoodFloor041, Metal009, Snow004.\nNo obligan a citar; se citan por cortesia. / Attribution not required; given as a courtesy.\n"
	o += _h("PERSONAS / PEOPLE  -  MakeHuman") + "Datos y prendas de MakeHuman publicados como CC0 1.0: https://creativecommons.org/publicdomain/zero/1.0/\nCuerpo base y formas / Base mesh and targets: Data Collection AB, Joel Palmius, Jonas Hauquier.\nPrendas y peinados / Clothes and hair: Margaret Toigo, Elvaerwyn, culturalibre, RehmanPolanski, aethelraed, mindfront, wdg.\nCambios: ropa por eras, barbas, edades, texturas y materiales propios. / Changes: own era outfits, beards, ageing, textures and materials.\n"
	for f in ["Cinzel", "Alegreya", "AlegreyaSans"]: o += _h("TIPOGRAFIA / TYPEFACE  -  " + f) + FileAccess.get_file_as_string("res://docs/licenses/%s-OFL.txt" % f)
	o += _h("GODOT ENGINE") + Engine.get_license_text() + "\n\nComponentes de terceros incluidos en Godot / Third-party components in Godot:\n\n"
	for c in Engine.get_copyright_info():
		o += "- " + c.name + "\n"
		for p in c.parts: o += "    " + "\n    ".join(p.copyright) + "\n    Licencia / License: " + p.license + "\n"
	var L := Engine.get_license_info()
	for k in L: o += _h(k) + L[k] + "\n"
	var w := FileAccess.open("res://docs/LICENCIAS.txt", FileAccess.WRITE); w.store_string(o); w.close(); print("LICENCIAS.txt ", o.length(), " caracteres"); quit()
func _h(t: String) -> String: return "\n\n" + "=".repeat(78) + "\n" + t + "\n" + "=".repeat(78) + "\n"
