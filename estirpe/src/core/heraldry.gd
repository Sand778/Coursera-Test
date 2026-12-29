class_name Heraldry
## Banderas y monedas: definicion pura (el dibujo esta en ui/flag_view.gd).
const COLORS := ["8c1f28","c23b2e","d9702b","e0a92e","f0d77a","3f6b35","1f4d3a","2f8f83","2c6fa6","1e3a6e","5a3b86","8f4a86","3a2a22","1c1b1e","efe9da","9a9a96","c98f6b","6e4a2c"]
const PATTERNS := ["Liso|Plain","Franja vertical|Vertical band","Franja horizontal|Horizontal band","Tricolor vertical|Vertical tricolour","Tricolor horizontal|Horizontal tricolour","Cuartelado|Quartered","Diagonal|Diagonal","Aspa|Saltire","Cruz|Cross","Cruz nórdica|Nordic cross","Triángulo|Hoist triangle","Cheurón|Chevron","Rayas|Stripes","Bordura|Border","Rayos|Rays","Losange|Lozenge","Mitad|Halved","Escaques|Chequy"]
const EMBLEMS := ["","sun","moon","star-formation","polar-star","spiral-shell","hand","oak-leaf","oak","pine-tree","mountains","wolf-head","bear-head","lion","eagle-emblem","raven","stag-head","bull-horns","boar","horse-head","elephant","tiger-head","snake","dragon-head","dolphin","fish-monster","scorpion","spider-alt","owl","hawk-emblem","rooster","turtle","crossed-axes","crossed-swords","spears","trident","bow-arrow","winged-sword","crown","castle","anchor","wheat","fleur-de-lys","rose","triple-corn","cross-shield","ankh","yin-yang","eye-shield","holy-symbol","gear-hammer","atom","rocket","lightning-trio","maple-leaf","lotus","skull-shield","feathered-wing","dove","egyptian-bird","unicorn","sea-serpent","trefoil-lily","fire","volcano","world","galaxy"]

static func random_flag(rng: RandomNumberGenerator) -> Dictionary:
	var a := rng.randi() % COLORS.size(); var b := rng.randi() % COLORS.size(); var c := rng.randi() % COLORS.size()
	while _near(a, b): b = rng.randi() % COLORS.size()
	while _near(c, a) or _near(c, b) or _grim([a, b, c]): c = rng.randi() % COLORS.size()
	return {pat=rng.randi() % PATTERNS.size(), a=COLORS[a], b=COLORS[b], c=COLORS[c], em=EMBLEMS[1 + rng.randi() % (EMBLEMS.size() - 1)], ec=COLORS[c], es=rng.randf_range(.5, .72), ex=.5, ey=.5}
## el azar no debe juntar rojo, blanco y negro: con segun que emblema recuerda a simbolos que no caben en este juego
static func _grim(l: Array) -> bool:
	var red := false; var white := false; var black := false
	for i in l:
		var k := Color(COLORS[i])
		if k.v < .32: black = true
		elif k.s < .22 and k.v > .75: white = true
		elif k.s > .5 and (k.h < .045 or k.h > .94): red = true
	return red and white and black
static func _near(i: int, j: int) -> bool:
	var x := Color(COLORS[i]); var y := Color(COLORS[j])
	return absf(x.r - y.r) + absf(x.g - y.g) + absf(x.b - y.b) < .55
static func cadet(rng: RandomNumberGenerator, f: Dictionary) -> Dictionary:
	var g := f.duplicate()
	g.a = f.b; g.b = f.a if rng.randf() < .5 else f.a
	g.pat = rng.randi() % PATTERNS.size()
	return g
static func default_coin(era: int) -> Dictionary:
	var c: Dictionary = DB.CURRENCY[era]
	return {n=c.n, k=c.k, m=c.get("m", 1), motto="", rev="", shape=0, em="", portrait=true, col="4f7a5a"}
static func default_uniform(f: Dictionary) -> Dictionary:
	return {coat=f.get("a", "8c1f28"), trim=f.get("b", "e0a92e"), pants="3a2a22", hat=0, belt=f.get("c", "efe9da"), emblem=true}
