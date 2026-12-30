class_name Chron
## La cronica de la familia: convierte registros en prosa y cierra cada capitulo del libro.
const TX := {
	born=["%s, de la casa %s, reúne a los suyos alrededor del fuego y echa a andar.|%s, of house %s, gathers their people around the fire and sets out.", "campfire"],
	found=["nace la tribu %s en tierras de %s. %s clava el primer poste.|the %s tribe is born in %s. %s drives in the first post.", "totem"],
	birth=["nace %s, de %s y %s.|%s is born to %s and %s.", "baby-face"], wed=["%s toma por pareja a %s, de la casa %s.|%s weds %s, of house %s.", "diamond-ring"], wed0=["%s toma por pareja a %s, de familia humilde.|%s weds %s, of humble birth.", "diamond-ring"],
	death=["muere %s a los %s años. Causa: %s.|%s dies aged %s. Cause: %s.", "tombstone"], succ=["%s sucede a %s con %s años.|%s succeeds %s at the age of %s.", "crown"],
	cadet_heir=["sin herederos directos, %s, de la rama %s, recoge el nombre de la familia.|with no direct heirs, %s, of the %s branch, takes up the family name.", "family-tree"],
	cousin=["la línea directa se rompe; %s, de sangre lejana, toma el nombre de la familia.|the direct line breaks; %s, of distant blood, takes the family name.", "family-tree"],
	settle=["la familia se asienta en %s.|the family settles in %s.", "footprint"], cave=["las pinturas de una cueva en %s revelan saberes antiguos.|the paintings of a cave in %s reveal ancient knowledge.", "cave-entrance"],
	tech=["se domina un nuevo saber: %s.|a new craft is mastered: %s.", "scroll-unfurled"], wonder=["queda terminada una gran obra: %s, en %s.|a great work is completed: %s, in %s.", "egyptian-pyramids"], palace=["se estrena una nueva sede de gobierno: %s, en %s.|a new seat of government opens: %s, in %s.", "throne-king"],
	war=["la casa %s declara la guerra a la casa %s (%s).|house %s declares war on house %s (%s).", "crossed-swords"], battle_won=["se gana la batalla de %s frente a la casa %s; combatieron %s almas.|the battle of %s is won against house %s; %s souls fought.", "sword-clash"],
	battle_lost=["se pierde la batalla de %s ante la casa %s; combatieron %s almas.|the battle of %s is lost to house %s; %s souls fought.", "broken-shield"], siege=["cae %s tras el asedio.|%s falls after a siege.", "castle"],
	conquer=["%s pasa a manos de la familia, arrebatada a la casa %s.|%s passes into the family's hands, taken from house %s.", "conqueror"], lost=["se pierde %s ante la casa %s.|%s is lost to house %s.", "broken-shield"],
	annex=["la casa %s pierde su último hogar; %s desaparece de los mapas.|house %s loses its last home; %s vanishes from the maps.", "burning-embers"], peace=["se firma la paz con la casa %s.|peace is signed with house %s.", "peace-dove"],
	ally=["las casas %s y %s sellan una alianza.|houses %s and %s seal an alliance.", "shaking-hands"], betray=["la casa %s traiciona a la casa %s.|house %s betrays house %s.", "backstab"],
	vassal=["la casa %s, señora de %s, dobla la rodilla.|house %s, lord of %s, bends the knee.", "throne-king"], unvassal=["%s rompe su juramento.|%s breaks its oath.", "breaking-chain"], freed=["la familia devuelve la libertad a la casa %s.|the family gives house %s back its freedom.", "breaking-chain"],
	amends=["la casa %s acepta enterrar viejas ofensas.|house %s agrees to bury old offences.", "dove"], route=["se abre una ruta con la casa %s: llegan cargamentos de %s.|a route opens with house %s: shipments of %s arrive.", "trade"],
	assim=["las gentes de %s ya se llaman a sí mismas %s.|the people of %s now call themselves %s.", "three-friends"], gov=["%s instaura un nuevo orden: %s.|%s establishes a new order: %s.", "crown"], law=["cambia la ley (%s): %s.|the law changes (%s): %s.", "scales"],
	rename=["el país adopta un nuevo nombre: %s.|the country takes a new name: %s.", "flying-flag"], coin=["se acuña una nueva moneda: %s.|a new currency is issued: %s.", "two-coins"], flag=["la familia alza una nueva bandera.|the family raises a new flag.", "flying-flag"], uniform=["las tropas estrenan uniforme.|the troops receive new uniforms.", "clothes"],
	branch=["%s funda la casa %s en %s, rama fiel de la familia %s.|%s founds house %s in %s, a loyal branch of the %s family.", "family-tree"], schism=["%s se alza y funda la casa %s en %s. La sangre %s queda dividida.|%s rises and founds house %s in %s. The %s blood is divided.", "cracked-shield"],
	ai_schism=["la casa %s se parte: la rama %s reclama %s.|house %s splits: the %s branch claims %s.", "family-tree"], reborn=["%s vuelve a existir bajo la casa %s, %s años después de su fundación.|%s exists once more under house %s, %s years after its founding.", "flying-flag"],
	revolt=["%s se levanta en armas y se separa.|%s rises in arms and breaks away.", "torch"], crush=["la revuelta de %s es sofocada.|the revolt of %s is put down.", "sword-brandish"], era=["comienza una nueva era: %s.|a new age begins: %s.", "hourglass"],
	election=["%s gana las elecciones.|%s wins the election.", "vote"], election_lost=["%s pierde las elecciones; la familia pasa a la oposición.|%s loses the election; the family goes into opposition.", "vote"],
	launch=["despega una misión hacia %s.|a mission lifts off for %s.", "rocket"], colony=["se funda la colonia de %s. La casa %s vive bajo otro cielo.|the %s colony is founded. House %s lives under another sky.", "flag-objective"], mission_lost=["se pierde el contacto con la misión a %s.|contact is lost with the mission to %s.", "death-skull"],
	v33=["un tercio del mundo responde a la casa %s.|a third of the world answers to house %s.", "planet-conquest"], ten=["diez mil años después, la casa %s sigue aquí.|ten thousand years later, house %s is still here.", "galaxy"], end=["se apaga la casa %s.|house %s is extinguished.", "death-skull"],
	figure=["llega a la corte %s, %s.|%s arrives at court: %s.", "star-formation"], figact=["%s deja su legado: %s.|%s leaves a legacy: %s.", "laurels-trophy"], relic=["la casa guarda un nuevo tesoro: %s.|the house keeps a new treasure: %s.", "gem-pendant"],
	relic_sold=["se vende %s.|%s is sold.", "cash"], relic_gift=["%s viaja como regalo a la casa %s.|%s travels as a gift to house %s.", "present"], relic_lost=["se pierde %s; ahora está en manos de la casa %s.|%s is lost; it is now in the hands of house %s.", "broken-heart"],
	faith=["%s funda una nueva fe: %s.|%s founds a new faith: %s.", "holy-symbol"], convert=["%s abraza una nueva fe: %s.|%s embraces a new faith: %s.", "holy-symbol"], reform=["un concilio reforma %s: %s.|a council reforms %s: %s.", "holy-symbol"], fsplit=["se parte %s: nace %s.|%s splits: %s is born.", "cracked-shield"],
	calam=["la desgracia golpea %s: %s.|disaster strikes %s: %s.", "earth-crack"], plague=["%s alcanza %s.|%s reaches %s.", "virus"], plague_end=["%s se apaga tras cruzar %s provincias.|%s burns out after crossing %s provinces.", "medical-pack"], feat=["se cumple una hazaña que se contará siempre: %s.|a deed is done that will always be told: %s.", "laurels-trophy"],
	exile=["la familia pierde su última tierra y se refugia en %s.|the family loses its last land and takes refuge in %s.", "footprint"], deed=["%s|%s", "quill-ink"],
}
static func icon(k: String) -> String: return TX.get(k, ["", "info"])[1]
static func line(e: Dictionary) -> String:
	var a := []; for x in e.a: a.append(T.s(str(x)))
	var k: String = e.k; if k == "wed" and a.size() > 2 and a[2] == "—": k = "wed0"; a.resize(2)
	if k in ["death", "gov", "election", "election_lost"] and a.size(): a[0] = T.s(Names.both_nick(str(e.a[0])))
	if k == "calam" and a.size() > 1: a.reverse()
	if k in ["calam", "route", "figure"] and a.size() > 1: a[1] = str(a[1]).left(1).to_lower() + str(a[1]).substr(1)
	var t: Array = TX.get(k, ["%s|%s", "info"])
	var f := T.s(t[0])
	var n := f.count("%s")
	while a.size() < n: a.append("—")
	return _soft(f % a.slice(0, n))
## los nombres que empiezan por articulo van en minuscula cuando no abren la frase
static var _art: RegEx
static func _soft(t: String) -> String:
	if _art == null: _art = RegEx.create_from_string("(?<=[^.:!?] )(El|La|Los|Las|The) (?=\\p{L})")
	var o := t
	for m in _art.search_all(t): o[m.get_start()] = t[m.get_start()].to_lower()
	return o

const OPEN_ES := ["En el año %d, ", "Corría el año %d cuando ", "Del año %d se recuerda que ", "Año %d: ", "Hacia el año %d ", "Los viejos cuentan que en el %d "]
const OPEN_EN := ["In the year %d, ", "It was the year %d when ", "Of the year %d it is remembered that ", "Year %d: ", "Around the year %d ", "The old ones tell that in %d "]
static func prose(e: Dictionary) -> String:
	var o: Array = OPEN_ES if T.lang == 0 else OPEN_EN
	var l := line(e)
	return _soft(o[(e.y * 7 + l.length()) % o.size()] % e.y + l)

const EPITHETS := {
	war=["El milenio de la espada|The millennium of the sword"], build=["El milenio de la piedra|The millennium of stone"], wise=["El milenio del saber|The millennium of knowledge"], trade=["El milenio de los caminos|The millennium of roads"],
	peace=["El milenio en calma|The quiet millennium"], fall=["El milenio de las cenizas|The millennium of ashes"], blood=["El milenio de la sangre partida|The millennium of divided blood"], first=["Los que caminaron|Those who walked"],
}
static func close_chapter(s: Sim, ch: int) -> void:
	var from := (ch - 1) * 1000 + 1; var es := s.chron.filter(func(e): return e.y >= from)
	var c := {}
	for e in es: c[e.k] = c.get(e.k, 0) + 1
	var k := "peace"; var conq: int = c.get("conquer", 0) + c.get("battle_won", 0)
	if c.get("lost", 0) + c.get("battle_lost", 0) > conq + 1: k = "fall"
	elif c.get("schism", 0) >= 2: k = "blood"
	elif conq >= 6: k = "war"
	elif c.get("cave", 0) + c.get("tech", 0) >= 10: k = "wise"
	elif c.get("route", 0) >= 5: k = "trade"
	elif c.get("wonder", 0) >= 1: k = "build"
	if ch == 1 and k == "peace": k = "first"
	var major := es.filter(func(e): return e.m)
	# un capitulo largo se resume: se conservan los hechos mayores y una muestra de los menores
	var minor := es.filter(func(e): return not e.m and e.k in ["birth","cave","settle","route","tech","assim","palace","law","siege","peace","figure","faith"])
	while minor.size() > 40: minor.remove_at((minor.size() * 7) % minor.size() if minor.size() % 2 else minor.size() / 2)
	while major.size() > 110:
		var i := -1
		for j in major.size(): if major[j].k in ["death","tech","battle_won","battle_lost"]: i = j; if s.rng.randf() < .2: break
		if i < 0: break
		major.remove_at(i)
	var keep := major + minor; keep.sort_custom(func(a, b): return a.y < b.y)
	s.chron = s.chron.filter(func(e): return e.y < from) + keep
	var rulers := s.great.filter(func(g): return g.to >= from)
	var best := {}
	for g in rulers: if best.is_empty() or (g.to - g.from) + (12 if g.nick != "" else 0) > (best.to - best.from) + (12 if best.nick != "" else 0): best = g
	var r := s.R()
	s.chapters.append({n=ch, ep=EPITHETS[k][0], realm=r.name, gov=r.gov, flag=r.flag.duplicate(), coin=r.coin.duplicate(), provs=r.provs.size(), pop=int(s._total_pop(r)), rulers=rulers.size(), wars=c.get("war", 0), won=c.get("battle_won", 0), lost=c.get("battle_lost", 0), conq=c.get("conquer", 0), births=c.get("birth", 0), techs=c.get("tech", 0), best=best, prestige=int(r.res.prestige), legacy=""})
static func summary(s: Sim, c: Dictionary) -> String:
	var hn := s.H().name; var nm := T.s(c.realm); var best: Dictionary = c.best
	var p := []
	if T.lang == 0:
		p.append("Mil años caben en pocas páginas. La casa %s vio pasar a %d gobernantes y acabó este capítulo al frente de %s, con %d %s bajo su bandera." % [hn, c.rulers, nm, c.provs, "provincia" if c.provs == 1 else "provincias"])
		if best.size(): p.append("De todos ellos, el nombre que más se repite junto al fuego es el de %s, que gobernó %d años." % [best.name + ("" if best.nick == "" else " " + T.s(best.nick)), best.to - best.from])
		if c.wars: p.append("Hubo %d %s. En los campos de batalla quedaron %d %s y %d %s." % [c.wars, "guerra" if c.wars == 1 else "guerras", c.won, "victoria" if c.won == 1 else "victorias", c.lost, "derrota" if c.lost == 1 else "derrotas"])
		else: p.append("No hubo guerra digna de ser escrita, y eso también merece recordarse.")
	else:
		p.append("A thousand years fit in a few pages. House %s saw %d rulers pass and ended this chapter at the head of %s, with %d %s under its banner." % [hn, c.rulers, nm, c.provs, "province" if c.provs == 1 else "provinces"])
		if best.size(): p.append("Of them all, the name most often spoken by the fire is that of %s, who ruled for %d years." % [best.name + ("" if best.nick == "" else " " + T.s(best.nick)), best.to - best.from])
		if c.wars: p.append("There were %d %s. The battlefields saw %d victories and %d defeats." % [c.wars, "war" if c.wars == 1 else "wars", c.won, c.lost])
		else: p.append("There was no war worth writing down, and that too deserves to be remembered.")
	return " ".join(p)
