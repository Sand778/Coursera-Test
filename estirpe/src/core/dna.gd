class_name DNA
## Genoma visual: rasgos continuos 0..1 y estilos enteros. Los hijos mezclan a sus padres.
const GENES := ["skin","face_w","face_l","jaw","chin","cheek","nose_l","nose_w","nose_b","eye_s","eye_d","eye_t","eye_c","brow_t","brow_h","brow_a","lip","mouth_w","ear","hair_c","build","height","freck","asia","afri"]
const HAIRS := ["Rapado|Shaved","Corto|Short","Revuelto|Tousled","Melena|Mane","Largo liso|Long straight","Recogido|Bun","Trenzas|Braids","Cresta|Mohawk","Rizado|Curly","Coleta|Ponytail","Flequillo|Fringe","Calvo con laterales|Balding","Raya al lado|Side part","Engominado|Slicked back","Rizo corto|Short curls","Largo con raya|Long parted","Trenza francesa|French braid","Moño trenzado|Braided bun","Media melena|Lob","Melena corta|Bob","Desgreñado|Shaggy"]
const BEARDS := ["Sin barba|Clean-shaven","Sombra|Stubble","Bigote|Moustache","Perilla|Goatee","Barba corta|Short beard","Barba plena|Full beard","Barba larga|Long beard","Barba trenzada|Braided beard","Patillas|Mutton chops","Mostacho|Handlebar moustache"]
const MARKS := ["Ninguna|None","Cicatriz en el ojo|Eye scar","Cicatriz en la mejilla|Cheek scar","Pintura de guerra|War paint","Tatuaje ritual|Ritual tattoo","Banda pintada|Painted band"]
## cultura: [piel media, var, color pelo medio, color ojo medio]
const CUL := {
	nordic=[.10,.06,.18,.85], celtic=[.10,.06,.32,.75], germanic=[.13,.06,.28,.7], latin=[.26,.09,.68,.3], slavic=[.14,.06,.4,.6], greek=[.28,.08,.75,.28],
	semitic=[.42,.1,.88,.15], persian=[.38,.09,.88,.2], turkic=[.33,.08,.9,.18], siberian=[.32,.07,.95,.12], indian=[.6,.13,.96,.1], tibetan=[.42,.07,.96,.1], chinese=[.25,.07,.97,.08], japanese=[.22,.06,.97,.08],
	seasian=[.42,.09,.97,.08], malay=[.5,.09,.97,.08], polynesian=[.58,.09,.95,.1], australian=[.85,.07,.9,.08], berber=[.42,.12,.9,.18], egyptian=[.52,.12,.95,.12], ethiopian=[.76,.08,.97,.08], westafrican=[.9,.06,.98,.06], bantu=[.86,.07,.98,.06],
	inuit=[.38,.07,.97,.08], namerican=[.46,.08,.97,.1], mesoamerican=[.48,.08,.97,.1], carib=[.52,.09,.97,.1], andean=[.48,.08,.97,.1], amazonian=[.5,.08,.97,.1],
}

## parecido de cada cultura a los rostros de Asia oriental y de Africa subsahariana (0..1); el resto parte del mediterraneo
const FACE := {turkic=[.55, 0], siberian=[.8, 0], tibetan=[.8, 0], chinese=[.95, 0], japanese=[.95, 0], seasian=[.8, .08], malay=[.65, .12], polynesian=[.5, .25], australian=[.08, .72], berber=[0, .18], egyptian=[0, .25], ethiopian=[0, .6], westafrican=[0, .95], bantu=[0, .95], inuit=[.85, 0], namerican=[.55, 0], mesoamerican=[.5, .04], carib=[.45, .1], andean=[.52, 0], amazonian=[.55, .03], indian=[.05, .12], persian=[.03, .03], slavic=[.06, 0]}
## gen con valor razonable para personas guardadas antes de que existiera
static func gene(d: Dictionary, g: String) -> float:
	if d.has(g): return d[g]
	if g == "afri": return smoothstep(.62, .88, float(d.get("skin", .3)))
	if g == "asia": return (1.0 - smoothstep(.5, .7, float(d.get("skin", .3)))) * smoothstep(.86, .97, float(d.get("hair_c", .5))) * .7
	return .5

static func random(rng: RandomNumberGenerator, cul: String, female: bool) -> Dictionary:
	var c: Array = CUL.get(cul, CUL.latin)
	var d := {}
	for g in GENES: d[g] = clampf(rng.randfn(0.5, 0.2), 0.0, 1.0)
	var fc: Array = FACE.get(cul, [0, 0]); d.asia = clampf(rng.randfn(fc[0], .06), 0.0, 1.0); d.afri = clampf(rng.randfn(fc[1], .05), 0.0, 1.0)
	d.skin = clampf(rng.randfn(c[0], c[1]), 0.0, 1.0)
	d.hair_c = clampf(rng.randfn(c[2], 0.1), 0.0, 1.0)
	d.eye_c = clampf(rng.randfn(c[3], 0.12), 0.0, 1.0)
	d.freck = maxf(0.0, rng.randfn(0.0, 0.35)) if c[0] < 0.3 else 0.0
	if female:
		d.jaw *= .7; d.brow_t *= .6; d.height *= .85; d.nose_w *= .85; d.lip = minf(1.0, d.lip + .15); d.eye_s = minf(1., d.eye_s + .12)
	else: d.jaw = minf(1.0, d.jaw + .12); d.brow_t = minf(1.0, d.brow_t + .12)
	style(rng, d, female)
	return d

static var wild := true     ## crestas: solo en la prehistoria y desde la era digital
static func style(rng: RandomNumberGenerator, d: Dictionary, female: bool) -> void:
	d.hair = [3,4,5,6,9,10,15,16,17,18,19,20][rng.randi() % 12] if female else [0,1,1,2,2,3,4,7,12,12,13,14,14,20][rng.randi() % 14]
	if gene(d, "afri") > .6: d.hair = [8,8,5,6,17][rng.randi() % 5] if female else [0,0,8,8,14][rng.randi() % 5]
	if d.hair == 7 and not wild: d.hair = 14
	d.beard = 0 if female else [0,0,1,2,3,4,4,5,5,6,7,8,9][rng.randi() % 13]
	d.mark = 0 if rng.randf() < .8 else 1 + rng.randi() % 5

static func child(rng: RandomNumberGenerator, a: Dictionary, b: Dictionary, female: bool) -> Dictionary:
	var d := {}
	for g in GENES:
		var x := gene(a, g); var y := gene(b, g)
		var k := rng.randf()
		var v := x if k < .38 else (y if k < .76 else lerpf(x, y, rng.randf()))
		d[g] = clampf(v + rng.randfn(0.0, .05), 0.0, 1.0)
	d.asia = clampf(lerpf(gene(a, "asia"), gene(b, "asia"), rng.randfn(.5, .12)), 0.0, 1.0); d.afri = clampf(lerpf(gene(a, "afri"), gene(b, "afri"), rng.randfn(.5, .12)), 0.0, 1.0)
	d.skin = clampf(lerpf(a.get("skin", .5), b.get("skin", .5), rng.randfn(.5, .15)), 0.0, 1.0)
	style(rng, d, female)
	if d.mark == 1 or d.mark == 2: d.mark = 0
	return d

const PRESETS := [
	{n="Bruna", f=true, c="nordic", s=11}, {n="Ulf", f=false, c="nordic", s=22}, {n="Aitana", f=true, c="latin", s=33}, {n="Marco", f=false, c="latin", s=44},
	{n="Amina", f=true, c="westafrican", s=55}, {n="Kofi", f=false, c="westafrican", s=66}, {n="Mei", f=true, c="chinese", s=77}, {n="Temur", f=false, c="turkic", s=88},
	{n="Nayeli", f=true, c="mesoamerican", s=99}, {n="Tupac", f=false, c="andean", s=110}, {n="Priya", f=true, c="indian", s=121}, {n="Darius", f=false, c="persian", s=132},
	{n="Moana", f=true, c="polynesian", s=143}, {n="Yarran", f=false, c="australian", s=154}, {n="Zoya", f=true, c="slavic", s=165}, {n="Aneirin", f=false, c="celtic", s=176},
]
static func preset(i: int) -> Dictionary:
	var p: Dictionary = PRESETS[i]
	var r := RandomNumberGenerator.new(); r.seed = p.s * 7919
	var d := random(r, p.c, p.f)
	d.hair = [6,4,8,3,5,1,10,9,4,3,9,2,3,8,5,2][i]
	d.beard = 0 if p.f else [5,6,4,0,1,7,4,2,5,6,0,3,1,5,0,6][i]
	d.mark = [0,1,0,0,4,0,0,0,3,5,0,0,4,3,0,2][i]
	return d
