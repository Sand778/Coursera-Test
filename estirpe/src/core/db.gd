class_name DB
## Datos estaticos del juego. Texto en formato "es|en".

const YEARS_PER_CHAPTER := 1000
const CHAPTERS := 10

## escala economica por era: costes y produccion crecen a la par
const ES: Array[float] = [1.0, 1.0, 1.8, 3.0, 5.0, 8.0, 13.0, 24.0, 42.0, 75.0, 130.0]
## capacidad de poblacion por era (multiplicador)
const POPCAP: Array[float] = [1.0, 1.0, 5.0, 10.0, 22.0, 30.0, 48.0, 130.0, 420.0, 800.0, 1300.0]

const ERAS := [
	{},
	{n="Edad de Piedra|Stone Age", sub="Del hielo a la primera hoguera|From the ice to the first hearth", icon="stone-axe", col="c9a26b",
	 intro="No hay reyes ni fronteras. Solo frío, hambre y un puñado de personas que confían en ti. Encuentra pareja, sigue a las manadas, aprende de quienes pintaron las cuevas antes que tú y funda la tribu que llevará tu nombre.|There are no kings and no borders. Only cold, hunger and a handful of people who trust you. Find a partner, follow the herds, learn from those who painted the caves before you, and found the tribe that will carry your name."},
	{n="Edad del Bronce|Bronze Age", sub="Las primeras ciudades|The first cities", icon="broadsword", col="cd8b45",
	 intro="El mundo entero ya es de las tribus. El trigo ata a la gente a la tierra, el cobre se vuelve bronce y las aldeas levantan sus primeras murallas. Quien organice el grano gobernará a los hombres.|The whole world now belongs to the tribes. Wheat ties people to the land, copper becomes bronze and villages raise their first walls. Whoever organises the grain will rule the people."},
	{n="Edad del Hierro|Iron Age", sub="Acero, monedas y reyes|Iron, coins and kings", icon="anvil-impact", col="8f9aa8",
	 intro="El hierro es de todos, y por eso todos hacen la guerra. Las primeras monedas pasan de mano en mano con el sello de quien manda. Es la hora de que tu sello sea el que todos reconozcan.|Iron belongs to everyone, and so everyone makes war. The first coins pass from hand to hand with the seal of whoever rules. It is time for yours to be the seal that all recognise."},
	{n="Antigüedad Clásica|Classical Antiquity", sub="Imperios y filósofos|Empires and philosophers", icon="greek-temple", col="d9c48a",
	 intro="Calzadas, leyes, legiones. Las ideas viajan tan lejos como los ejércitos y las viejas ofensas entre casas se discuten ahora en mármol.|Roads, laws, legions. Ideas travel as far as armies, and old offences between houses are now argued in marble."},
	{n="Edad Media|Middle Ages", sub="Castillos, juramentos y coronas|Castles, oaths and crowns", icon="castle", col="a3403a",
	 intro="Los imperios caen y quedan los juramentos. Cada valle tiene su castillo y cada castillo, una familia que recuerda. Construye, cásate bien y desconfía de tus primos.|Empires fall and oaths remain. Every valley has its castle, and every castle a family that remembers. Build, marry well and do not trust your cousins."},
	{n="Era de los Descubrimientos|Age of Discovery", sub="Velas, imprenta y bolsa|Sails, print and the exchange", icon="caravel", col="3f8f8a",
	 intro="El mapa se cierra sobre sí mismo. Los barcos cruzan océanos, las compañías venden acciones de viajes que aún no han vuelto y la pólvora jubila a las murallas.|The map closes upon itself. Ships cross oceans, companies sell shares of voyages that have not yet returned, and gunpowder retires the walls."},
	{n="Era Industrial|Industrial Age", sub="Carbón, raíles y papel moneda|Coal, rails and paper money", icon="factory", col="8c5a3c",
	 intro="La fuerza ya no sale de los brazos. Humo, relojes y billetes de papel cambian lo que vale una hora de vida. Los países que sobrevivan a este milenio serán los que la historia llame naciones.|Strength no longer comes from arms. Smoke, clocks and paper bills change what an hour of life is worth. The countries that survive this millennium are the ones history will call nations."},
	{n="Era Moderna|Modern Age", sub="Átomo, petróleo y masas|Atom, oil and the masses", icon="nuclear-plant", col="5b86a8",
	 intro="Por primera vez una familia puede acabar con el mundo en una tarde. La prensa, el voto y el petróleo pesan tanto como los tanques.|For the first time, a single family could end the world in one afternoon. The press, the ballot and oil weigh as much as tanks."},
	{n="Era Digital|Digital Age", sub="Datos, redes y silicio|Data, networks and silicon", icon="processor", col="43b3c9",
	 intro="El poder cabe en un chip. Las fronteras se defienden con código, el dinero es un número y las máquinas empiezan a preguntar.|Power fits on a chip. Borders are defended with code, money is a number, and machines begin to ask questions."},
	{n="Era Estelar|Stellar Age", sub="Hijos de otras estrellas|Children of other stars", icon="rocket", col="9b7bea",
	 intro="Diez mil años después de aquella hoguera, tu familia mira hacia arriba otra vez. La Tierra se ha quedado pequeña.|Ten thousand years after that first hearth, your family looks up again. Earth has become too small."},
]

const RES := {
	food={n="Alimento|Food", icon="wheat", col="d8b04a"},
	wood={n="Madera|Wood", icon="log", col="a9744a"},
	stone={n="Piedra|Stone", icon="stone-block", col="a7a49c"},
	metal={n="Metal|Metal", icon="metal-bar", col="8fa3b8"},
	goods={n="Mercancías|Goods", icon="barrel", col="c78a5a"},
	money={n="Dinero|Money", icon="coins", col="f0c95a"},
	energy={n="Energía|Energy", icon="lightning-trio", col="7fd6e8"},
	rp={n="Investigación|Research", icon="scroll-unfurled", col="8fc7ff"},
	prestige={n="Prestigio|Prestige", icon="laurel-crown", col="e6a9ff"},
}

## moneda por defecto de cada era
const CURRENCY := [
	{}, {n="Trueque|Barter", k="barter"}, {n="Conchas y lingotes|Shells and ingots", k="barter"},
	{n="Monedas de cobre|Copper coins", k="coin", m=0}, {n="Denarios de plata|Silver denarii", k="coin", m=1},
	{n="Monedas de oro|Gold coins", k="coin", m=2}, {n="Doblones|Doubloons", k="coin", m=2},
	{n="Billetes|Banknotes", k="note"}, {n="Dólares|Dollars", k="note"}, {n="Dinero digital|Digital money", k="chip"}, {n="Créditos de energía|Energy credits", k="chip"},
]
const METALS := [{n="Cobre|Copper", c="b8683a"}, {n="Plata|Silver", c="c9ccd2"}, {n="Oro|Gold", c="e3b23c"}, {n="Hierro|Iron", c="7a7d84"}, {n="Electro|Electrum", c="d9d08a"}]

## --- lineas de edificios: cada linea tiene un nombre por era -----------------
## eff: produccion anual base (se multiplica por ES[era del edificio])
const LINES := {
	home={icon="hut", from=1, sz=2, cost={wood=14, stone=4}, eff={}, cap=0.10, d="Vivienda: aumenta la población máxima.|Housing: raises maximum population.",
		n=["", "Choza de pieles|Hide hut","Casa de adobe|Mudbrick house","Casa redonda|Roundhouse","Ínsula|Insula","Casa entramada|Timber-framed house","Casa señorial|Town house","Casas obreras|Workers' terrace","Bloque de pisos|Apartment block","Rascacielos|High-rise","Arcología|Arcology"]},
	hunt={icon="deer", from=1, sz=2, cost={wood=16}, eff={food=2.4, goods=0.4}, d="Carne y pieles.|Meat and hides.",
		n=["", "Campamento de caza|Hunting camp","Corral|Pen","Establos|Stables","Villa ganadera|Livestock villa","Granja ganadera|Livestock farm","Cortijo|Ranch","Matadero industrial|Packing house","Granja intensiva|Intensive farm","Laboratorio de carne|Cultured meat lab","Biorreactor|Bioreactor"]},
	farm={icon="wheat", from=1, sz=3, cost={wood=18, stone=2}, eff={food=3.6}, tech="siembra", d="Cosecha según la fertilidad del terreno.|Harvest according to terrain fertility.",
		n=["", "Huerto silvestre|Wild garden","Campos de trigo|Wheat fields","Granja de arado|Plough farm","Latifundio|Latifundium","Molino y campos|Mill and fields","Plantación|Plantation","Granja mecanizada|Mechanised farm","Agroindustria|Agribusiness","Granja vertical|Vertical farm","Hidroponía orbital|Orbital hydroponics"]},
	wood={icon="wood-axe", from=1, sz=2, cost={wood=10, stone=2}, eff={wood=2.4}, d="Madera y materiales de construcción.|Wood and building materials.",
		n=["", "Leñadores|Woodcutters","Carpintería|Carpentry","Aserradero de mano|Hand sawmill","Astillero de vigas|Beam yard","Serrería hidráulica|Water sawmill","Maderera|Timber company","Serrería de vapor|Steam sawmill","Planta de plásticos|Plastics plant","Impresora de materiales|Material printer","Ensamblador molecular|Molecular assembler"]},
	mine={icon="mining", from=1, sz=2, cost={wood=16, stone=6}, eff={stone=1.6, metal=1.2}, d="Piedra y metal del subsuelo.|Stone and metal from below ground.",
		n=["", "Cantera de sílex|Flint quarry","Mina de cobre|Copper mine","Mina de hierro|Iron mine","Galerías|Galleries","Mina señorial|Manorial mine","Mina de plata|Silver mine","Mina de carbón|Coal mine","Mina a cielo abierto|Open-pit mine","Mina robotizada|Robotic mine","Extractor profundo|Deep extractor"]},
	craft={icon="anvil", from=1, sz=2, cost={wood=18, stone=10}, eff={goods=2.0}, d="Convierte trabajo en mercancías.|Turns labour into goods.",
		n=["", "Taller de talla|Knapping workshop","Alfar y fundición|Kiln and foundry","Fragua|Smithy","Taller imperial|Imperial workshop","Gremio|Guild hall","Manufactura|Manufactory","Fábrica|Factory","Complejo industrial|Industrial complex","Planta robótica|Robotic plant","Nanofábrica|Nanofactory"]},
	know={icon="book-cover", from=1, sz=2, cost={wood=16, stone=12}, eff={rp=1.0}, d="Genera investigación cada año.|Generates research every year.",
		n=["", "Círculo de ancianos|Elders' circle","Casa de tablillas|House of tablets","Escuela de escribas|Scribal school","Academia|Academy","Monasterio|Monastery","Universidad|University","Instituto politécnico|Polytechnic","Laboratorio nacional|National laboratory","Centro de datos|Data centre","Mente colectiva|Collective mind"]},
	faith={icon="totem", from=1, sz=2, cost={wood=12, stone=16}, eff={prestige=0.5}, stab=2.5, d="Estabilidad y prestigio.|Stability and prestige.",
		n=["", "Tótem|Totem","Zigurat|Ziggurat","Templo|Temple","Panteón|Pantheon","Catedral|Cathedral","Basílica|Basilica","Ópera|Opera house","Memorial|Memorial","Centro cultural|Cultural centre","Santuario de la memoria|Sanctuary of memory"]},
	trade={icon="shop", from=1, sz=2, cost={wood=20, stone=8}, eff={money=2.2}, routes=1, d="Ingresos y una ruta comercial más.|Income and one more trade route.",
		n=["", "Lugar de trueque|Barter ground","Bazar|Bazaar","Ágora|Agora","Foro|Forum","Plaza del mercado|Market square","Lonja|Exchange hall","Bolsa de valores|Stock exchange","Centro comercial|Shopping centre","Distrito financiero|Financial district","Nodo comercial|Trade nexus"]},
	mil={icon="crossed-swords", from=1, sz=2, cost={wood=18, stone=8, metal=2}, eff={}, men=0.35, d="Aumenta el tamaño del ejército.|Raises army size.",
		n=["", "Círculo de guerreros|Warriors' circle","Casa de lanzas|House of spears","Cuartel|Barracks","Castra|Castra","Patio de armas|Training yard","Academia de pólvora|Gunpowder academy","Arsenal|Arsenal","Base militar|Military base","Centro de drones|Drone centre","Forja de androides|Android forge"]},
	wall={icon="stone-wall", from=1, sz=2, cost={wood=16, stone=18}, eff={}, fort=1.0, d="Fortifica la provincia.|Fortifies the province.",
		n=["", "Empalizada|Palisade","Muralla de adobe|Mudbrick wall","Fuerte de colina|Hillfort","Muralla de piedra|Stone wall","Castillo|Castle","Fuerte estrella|Star fort","Fortín|Redoubt","Búnker|Bunker","Escudo antimisiles|Missile shield","Domo de energía|Energy dome"]},
	port={icon="harbor-dock", from=1, sz=3, cost={wood=26, stone=6}, eff={food=1.4, money=1.2}, coast=true, routes=1, tech="balsas", d="Pesca, flota y comercio marítimo.|Fishing, fleet and sea trade.",
		n=["", "Embarcadero|Landing","Muelle de cañas|Reed dock","Puerto|Harbour","Puerto imperial|Imperial harbour","Puerto gremial|Guild port","Astillero real|Royal shipyard","Puerto de vapor|Steam port","Puerto de contenedores|Container port","Puerto autónomo|Autonomous port","Puerto estratosférico|Stratospheric port"]},
	gov={icon="throne-king", from=1, sz=3, cost={wood=30, stone=24}, eff={prestige=0.6, money=0.8}, stab=4.0, uniq=true, d="Sede del poder. Única por ciudad.|Seat of power. One per city.",
		n=["", "Tienda del jefe|Chief's tent","Casa grande|Great house","Fortaleza real|Royal stronghold","Palacio senatorial|Senatorial palace","Alcázar|Royal keep","Palacio|Palace","Parlamento|Parliament","Ministerio|Ministry","Sede de gobierno|Government centre","Cúpula del consejo|Council dome"]},
	power={icon="lightning-trio", from=7, sz=3, cost={stone=30, metal=30}, eff={energy=3.0}, d="Energía para la industria.|Energy for industry.",
		n=["", "","","","","","","Central de carbón|Coal plant","Central nuclear|Nuclear plant","Parque solar|Solar park","Reactor de fusión|Fusion reactor"]},
	space={icon="rocket", from=8, sz=3, cost={stone=40, metal=60, energy=20}, eff={rp=1.5, prestige=1.0}, tech="cohetes", d="Permite misiones espaciales.|Enables space missions.",
		n=["", "","","","","","","","Centro de lanzamiento|Launch centre","Espaciopuerto|Spaceport","Ascensor espacial|Space elevator"]},
	wonder={icon="egyptian-pyramids", from=1, sz=4, cost={wood=70, stone=120, goods=30}, eff={prestige=3.0, rp=0.8, money=1.5}, stab=5.0, wonder=true, d="Maravilla: solo una por era en todo tu dominio.|Wonder: only one per era in your whole realm.",
		n=["", "Círculo megalítico|Megalithic circle","Gran Pirámide|Great Pyramid","Jardines colgantes|Hanging gardens","Coliseo|Colosseum","Catedral mayor|High cathedral","Gran cúpula|Great dome","Torre de hierro|Iron tower","Gran presa|Great dam","Torre infinita|Infinite tower","Anillo orbital|Orbital ring"]},
}
const LINE_ORDER := ["gov","home","hunt","farm","wood","mine","craft","trade","know","faith","mil","wall","port","power","space","wonder"]

## --- unidades: nombre por era ------------------------------------------------
const UNITS := {
	inf={icon="spear-feather", atk=1.0, def=1.2, cost={food=6, goods=2}, up=0.10, n=["", "Guerreros|Warriors","Lanceros|Spearmen","Espadachines|Swordsmen","Legionarios|Legionaries","Hombres de armas|Men-at-arms","Tercios|Pikemen","Fusileros|Riflemen","Infantería mecanizada|Mechanised infantry","Exoinfantería|Exo-infantry","Androides|Androids"]},
	rng={icon="high-shot", atk=1.3, def=0.7, cost={food=5, wood=5}, up=0.12, n=["", "Honderos|Slingers","Arqueros|Archers","Arqueros compuestos|Composite archers","Ballesteros|Crossbowmen","Arcos largos|Longbowmen","Arcabuceros|Arquebusiers","Ametralladoras|Machine gunners","Lanzamisiles|Missile teams","Enjambre de drones|Drone swarm","Láseres|Laser troops"]},
	cav={icon="cavalry", atk=1.6, def=0.9, cost={food=12, metal=3}, up=0.18, from=2, n=["", "","Carros|Chariots","Jinetes|Horsemen","Catafractos|Cataphracts","Caballeros|Knights","Reiters|Reiters","Húsares|Hussars","Tanques|Tanks","Blindados autónomos|Autonomous armour","Mechas|Mechs"]},
	art={icon="catapult", atk=2.0, def=0.4, siege=3.0, cost={wood=10, metal=8}, up=0.22, from=3, n=["", "","","Arietes|Rams","Catapultas|Catapults","Trabuquetes|Trebuchets","Cañones|Cannon","Artillería|Artillery","Obuses|Howitzers","Artillería de riel|Railguns","Cañón orbital|Orbital cannon"]},
	nav={icon="trireme", atk=1.4, def=1.2, naval=true, cost={wood=16, goods=4}, up=0.2, from=2, n=["", "","Barcas de guerra|War canoes","Birremes|Biremes","Trirremes|Triremes","Cocas de guerra|War cogs","Galeones|Galleons","Acorazados|Ironclads","Portaaviones|Carriers","Submarinos sigilosos|Stealth submarines","Cruceros aéreos|Sky cruisers"]},
	air={icon="jet-fighter", atk=2.6, def=1.0, cost={metal=20, energy=8}, up=0.4, from=8, n=["", "","","","","","","","Cazabombarderos|Fighter-bombers","Cazas furtivos|Stealth fighters","Interceptores|Interceptors"]},
}
const UNIT_ORDER := ["inf","rng","cav","art","nav","air"]

## --- tecnologias: 8 por era ---------------------------------------------------
## [id, era, nombre, icono, efectos, req]
const TECHS := [
	["fuego",1,"Dominio del fuego|Mastery of fire","campfire",{food=.10,health=.1},""],
	["lanza",1,"Lanza arrojadiza|Throwing spear","thrown-spear",{hunt=.25,atk=.1},""],
	["pieles",1,"Pieles cosidas|Sewn hides","animal-hide",{health=.15,goods=.1},"fuego"],
	["pintura",1,"Pintura rupestre|Cave painting","cave-entrance",{rp=.2,prestige=.1},"fuego"],
	["perro",1,"Lobos domesticados|Tamed wolves","wolf-head",{hunt=.2,explore=.3},"lanza"],
	["siembra",1,"Siembra|Sowing","plant-seed",{farm=.15,unlock="farm"},"pieles"],
	["balsas",1,"Balsas y canoas|Rafts and canoes","canoe",{sea=600,unlock="port"},"perro"],
	["entierros",1,"Ritos funerarios|Burial rites","tombstone",{stab=3,prestige=.1},"pintura"],

	["riego",2,"Riego|Irrigation","water-drop",{farm=.2},""],
	["bronce",2,"Bronce|Bronze","broadsword",{atk=.12,mine=.15},""],
	["escritura",2,"Escritura|Writing","stone-tablet",{rp=.2},"riego"],
	["rueda",2,"La rueda|The wheel","old-wagon",{trade=.15,move=.2},"bronce"],
	["ceramica",2,"Torno de alfarero|Potter's wheel","painted-pottery",{goods=.2,food=.05},"riego"],
	["carros",2,"Carros de guerra|War chariots","ancient-columns",{atk=.1,def=.05},"rueda"],
	["vela",2,"Vela cuadrada|Square sail","small-fishing-sailboat",{sea=1300,trade=.05},"rueda"],
	["codigo",2,"Código de leyes|Code of laws","scales",{stab=4,tax=.1},"escritura"],

	["hierro",3,"Hierro forjado|Wrought iron","anvil-impact",{atk=.12,mine=.15},""],
	["moneda",3,"Acuñación|Coinage","two-coins",{trade=.2,tax=.1},""],
	["alfabeto",3,"Alfabeto|Alphabet","scroll-quill",{rp=.2},"moneda"],
	["arado",3,"Arado de hierro|Iron plough","plow",{farm=.2},"hierro"],
	["fortif",3,"Fuertes de colina|Hillforts","hill-fort",{def=.15},"hierro"],
	["quilla",3,"Quilla y remos|Keel and oars","trireme",{sea=2000,trade=.08},"moneda"],
	["mitos",3,"Epopeyas|Epics","lyre",{prestige=.2,stab=2},"alfabeto"],
	["caballeria",3,"Caballería|Cavalry","cavalry",{atk=.1,move=.2},"arado"],

	["filosofia",4,"Filosofía|Philosophy","greek-sphinx",{rp=.25},""],
	["calzadas",4,"Calzadas|Roads","road",{move=.3,trade=.1},""],
	["hormigon",4,"Hormigón|Concrete","aqueduct",{build=.15,def=.1},"calzadas"],
	["derecho",4,"Derecho civil|Civil law","gavel",{stab=4,tax=.12},"filosofia"],
	["legion",4,"Ejército profesional|Professional army","centurion-helmet",{atk=.12,def=.08} ,"calzadas"],
	["acueducto",4,"Acueductos|Aqueducts","well",{pop=.15,health=.1},"hormigon"],
	["matematica",4,"Geometría|Geometry","abacus",{rp=.1,build=.1},"filosofia"],
	["faros",4,"Faros y cartas|Lighthouses and charts","lighthouse",{sea=3000,trade=.1},"matematica"],

	["feudal",5,"Vasallaje|Vassalage","knight-banner",{tax=.1,men=.1},""],
	["rotacion",5,"Rotación de cultivos|Crop rotation","field",{farm=.25},""],
	["estribo",5,"Estribo|Stirrup","saddle",{atk=.12},"feudal"],
	["castillos",5,"Castillos de piedra|Stone castles","castle",{def=.2},"feudal"],
	["molinos",5,"Molinos|Mills","windmill",{goods=.15,wood=.15},"rotacion"],
	["gremios",5,"Gremios|Guilds","cogsplosion",{goods=.15,trade=.1},"molinos"],
	["escolastica",5,"Escolástica|Scholasticism","bookshelf",{rp=.2,stab=2},"rotacion"],
	["brujula",5,"Brújula|Compass","compass",{sea=4500},"escolastica"],

	["imprenta",6,"Imprenta|Printing press","bookmarklet",{rp=.3},""],
	["polvora",6,"Pólvora|Gunpowder","powder",{atk=.18},""],
	["carabela",6,"Navegación oceánica|Ocean navigation","caravel",{sea=9000,trade=.1},"imprenta"],
	["banca",6,"Banca|Banking","bank",{tax=.12,trade=.1,unlock="stock"},"imprenta"],
	["optica",6,"Óptica|Optics","spyglass",{rp=.1,explore=.3},"carabela"],
	["traza",6,"Traza italiana|Star forts","defensive-wall",{def=.18},"polvora"],
	["colonias",6,"Administración colonial|Colonial administration","treasure-map",{stab=3,tax=.08},"banca"],
	["metodo",6,"Método científico|Scientific method","microscope",{rp=.2},"optica"],

	["vapor",7,"Máquina de vapor|Steam engine","steam-locomotive",{goods=.25,mine=.2},""],
	["vacunas",7,"Vacunas|Vaccines","syringe",{health=.3,pop=.15},""],
	["ferrocarril",7,"Ferrocarril|Railway","rail-road",{move=.5,trade=.15},"vapor"],
	["papel",7,"Papel moneda|Paper money","banknote",{tax=.12,trade=.1},"vapor"],
	["rifle",7,"Ánima rayada|Rifling","winchester-rifle",{atk=.18},"vapor"],
	["telegrafo",7,"Telégrafo|Telegraph","radio-tower",{stab=3,move=.1},"ferrocarril"],
	["quimica",7,"Química|Chemistry","chemical-drop",{farm=.25,rp=.1},"vacunas"],
	["educacion",7,"Escuela pública|Public schooling","teacher",{rp=.25,stab=2},"vacunas"],

	["petroleo",8,"Petróleo|Petroleum","oil-pump",{goods=.2,energy=.2},""],
	["antibioticos",8,"Antibióticos|Antibiotics","medicines",{health=.3,pop=.2},""],
	["aviacion",8,"Aviación|Aviation","jet-fighter",{atk=.15,move=.4},"petroleo"],
	["atomo",8,"Fisión nuclear|Nuclear fission","nuclear",{energy=.3,atk=.12},"petroleo"],
	["radio",8,"Radio y televisión|Radio and television","tv",{stab=4,prestige=.2},"antibioticos"],
	["cohetes",8,"Cohetería|Rocketry","rocket",{rp=.15,unlock="space"},"aviacion"],
	["verde",8,"Revolución verde|Green revolution","sprout",{farm=.3},"antibioticos"],
	["computo",8,"Computadoras|Computers","vintage-robot",{rp=.3},"atomo"],

	["internet",9,"Internet|Internet","world",{rp=.25,trade=.15},""],
	["genoma",9,"Edición genética|Gene editing","dna1",{health=.4,pop=.1},""],
	["ia",9,"Inteligencia artificial|Artificial intelligence","brain",{rp=.35,goods=.15},"internet"],
	["robotica",9,"Robótica|Robotics","robot-golem",{goods=.2,mine=.2},"internet"],
	["renovables",9,"Energía limpia|Clean energy","solar-power",{energy=.4,stab=2},"genoma"],
	["cripto",9,"Dinero digital|Digital currency","mesh-network",{tax=.1,trade=.12},"internet"],
	["sigilo",9,"Guerra autónoma|Autonomous warfare","delivery-drone",{atk=.2},"robotica"],
	["marte",9,"Vuelo interplanetario|Interplanetary flight","ringed-planet",{space=1,prestige=.2},"renovables"],

	["fusion",10,"Fusión|Fusion","atom-core",{energy=.6},""],
	["longevidad",10,"Longevidad|Longevity","caduceus",{health=.8},""],
	["nanotec",10,"Nanotecnología|Nanotechnology","nano-bot",{goods=.3,build=.2},"fusion"],
	["antimateria",10,"Motor de antimateria|Antimatter drive","jetpack",{space=1},"fusion"],
	["escudos",10,"Escudos de plasma|Plasma shields","bolt-shield",{def=.3},"nanotec"],
	["conciencia",10,"Mentes enlazadas|Linked minds","brain-tentacle",{rp=.4,stab=5},"longevidad"],
	["terraforma",10,"Terraformación|Terraforming","world",{pop=.2,space=1},"longevidad"],
	["agujero",10,"Puentes de Einstein|Einstein bridges","magic-portal",{space=2,prestige=.5},"antimateria"],
]
const TECH_COST: Array[float] = [0, 28, 130, 250, 460, 780, 1350, 2700, 5000, 9200, 16500]

const EFF_NAMES := {food="alimento|food",health="salud|health",hunt="caza|hunting",atk="ataque|attack",def="defensa|defence",goods="mercancías|goods",rp="investigación|research",prestige="prestigio|prestige",farm="cosechas|harvests",sea="km de alcance naval|km naval range",stab="estabilidad|stability",mine="minería|mining",trade="comercio|trade",move="velocidad de marcha|march speed",tax="impuestos|taxes",explore="exploración|exploration",build="coste de construcción|building cost",pop="población máxima|maximum population",men="tamaño del ejército|army size",wood="madera|wood",energy="energía|energy",space="alcance espacial|space range",op="opinión de las demás casas|opinion of other houses",plot="éxito de las intrigas|scheme success",unrest="malestar en tierras conquistadas|unrest in conquered lands",fert="natalidad|birth rate",searange="alcance naval|naval range"}

## --- maestrias: saberes repetibles cuando ya se conoce todo lo de la era -------
const MASTERY := {
	campo={n="Maestría del campo|Mastery of the land", icon="wheat", e={farm=.03, hunt=.03, pop=.02}},
	oficio={n="Maestría de los oficios|Mastery of crafts", icon="anvil", e={goods=.03, mine=.03, wood=.03, build=.01}},
	armas={n="Maestría de las armas|Mastery of arms", icon="crossed-swords", e={atk=.02, def=.02, men=.02}},
	corte={n="Maestría de la corte|Mastery of the court", icon="crown", e={prestige=.03, trade=.03, tax=.02}},
}

## --- equipos de trabajo -------------------------------------------------------
const TEAMS := {
	hunt={n="Cacería|Hunting", icon="deer", sk="mar", out={food=5.2, goods=1.1}, d="Persiguen manadas. Más rendimiento en bosque y estepa.|They track herds. Better in forest and steppe."},
	gather={n="Recolección|Gathering", icon="berries-bowl", sk="ste", out={food=4.0, wood=1.6}, d="Frutos, raíces y leña.|Fruit, roots and firewood."},
	farm={n="Siembra|Sowing", icon="plant-seed", sk="ste", tech="siembra", out={food=8.0}, d="Trabajan los campos. Exige conocer la siembra.|They work the fields. Requires sowing."},
	fish={n="Pesca|Fishing", icon="fishing-net", sk="ste", tech="balsas", coast=true, out={food=6.4}, d="Redes y barcas en la costa.|Nets and boats on the coast."},
	log={n="Tala|Logging", icon="wood-axe", sk="ste", out={wood=5.4}, d="Madera para construir.|Wood for building."},
	mine={n="Cantera|Quarrying", icon="mining", sk="ste", out={stone=3.8, metal=1.5}, d="Piedra y mineral.|Stone and ore."},
	explore={n="Exploración|Exploration", icon="cave-entrance", sk="lea", out={rp=0.35}, d="Buscan cuevas, ruinas y saberes olvidados.|They look for caves, ruins and lost knowledge."},
	craft={n="Artesanía|Crafting", icon="anvil", sk="ste", out={goods=3.6}, d="Fabrican mercancías.|They make goods."},
	study={n="Estudio|Study", icon="scroll-unfurled", sk="lea", tech="pintura", out={rp=0.9}, d="Observan, enseñan y recuerdan.|They observe, teach and remember."},
	raid={n="Milicia|Militia", icon="crossed-swords", sk="mar", out={}, d="Entrenan: el ejército recupera hombres más rápido.|They train: the army recovers men faster."},
}

## --- gobiernos ---------------------------------------------------------------
const GOVS := {
	nomad={n="Banda nómada|Nomadic band", r=["Guía|Guide","Guía|Guide"], from=1, abs=false, icon="campfire", eff={}},
	tribe={n="Tribu|Tribe", r=["Jefe|Chief","Jefa|Chieftess"], from=1, abs=true, icon="totem", eff={men=.1}},
	kingdom={n="Reino|Kingdom", r=["Rey|King","Reina|Queen"], from=2, abs=true, icon="crown", eff={stab=5,tax=.05}},
	empire={n="Imperio|Empire", r=["Emperador|Emperor","Emperatriz|Empress"], from=3, abs=true, need=12, icon="imperial-crown", eff={prestige=.3,men=.1,stab=-3}},
	republic={n="República|Republic", r=["Cónsul|Consul","Cónsul|Consul"], from=4, abs=false, elect=12, icon="ionic-column", eff={trade=.2,rp=.1}},
	theocracy={n="Teocracia|Theocracy", r=["Pontífice|Pontiff","Pontífice|Pontiff"], from=2, abs=true, icon="holy-symbol", eff={stab=10,rp=-.1}},
	democracy={n="Democracia|Democracy", r=["Presidente|President","Presidenta|President"], from=7, abs=false, elect=8, icon="vote", eff={rp=.2,trade=.15,stab=4,men=-.1}},
	dictatorship={n="Dictadura|Dictatorship", r=["Dictador|Dictator","Dictadora|Dictator"], from=7, abs=true, icon="crossed-sabres", eff={men=.25,atk=.1,stab=-4,trade=-.05}},
	technocracy={n="Tecnocracia|Technocracy", r=["Rector|Rector","Rectora|Rector"], from=9, abs=true, icon="processor", eff={rp=.35,goods=.1,stab=-2}},
}

## --- leyes ---------------------------------------------------------------------
const LAWS := {
	succ={n="Sucesión|Succession", icon="family-tree", o=[["Primogenitura|Primogeniture","Hereda el mayor.|The eldest inherits.",{}],["Ultimogenitura|Ultimogeniture","Hereda el menor: reinados largos.|The youngest inherits: longer reigns.",{stab=-1}],["El más capaz|The most able","Hereda quien más talento tenga. Los demás no lo olvidan.|The most gifted inherits. The others do not forget.",{stab=-3}]]},
	army={n="Reclutamiento|Recruitment", icon="crossed-swords", o=[["Voluntarios|Volunteers","Sin efectos.|No effect.",{}],["Leva|Levy","Más hombres, menos cosecha.|More men, smaller harvests.",{men=.25,food=-.08}],["Movilización total|Total mobilisation","Todo para la guerra.|Everything for the war.",{men=.5,food=-.12,stab=-5}]]},
	learn={n="Saber|Learning", icon="book-cover", o=[["Tradición oral|Oral tradition","Estable y lento.|Stable and slow.",{stab=2}],["Maestros|Masters","Se paga a quien enseña.|Those who teach are paid.",{rp=.12,tax=-.05}],["Saber abierto|Open knowledge","Ideas libres, súbditos inquietos.|Free ideas, restless subjects.",{rp=.25,stab=-4}]]},
	trade={n="Comercio|Trade", icon="shop", o=[["Libre|Free","Sin efectos.|No effect.",{}],["Aranceles|Tariffs","Más impuestos, menos comercio.|More tax, less trade.",{tax=.12,trade=-.1}],["Monopolio de la casa|House monopoly","La familia primero.|Family first.",{trade=.15,stab=-3}]]},
	folk={n="Pueblos sometidos|Subject peoples", icon="three-friends", o=[["Tolerancia|Tolerance","Menos revueltas.|Fewer revolts.",{unrest=-.3,tax=-.04}],["Asimilación|Assimilation","Tu cultura se extiende antes.|Your culture spreads sooner.",{assim=1.0,unrest=.1}],["Mano dura|Iron hand","Tributo alto, memoria larga.|High tribute, long memory.",{tax=.15,unrest=.35}]]},
}

## --- rasgos ----------------------------------------------------------------------
const TRAITS := {
	valiente={n="Valiente|Brave", icon="lion", e={mar=2,health=-.03}, opp="cobarde"}, cobarde={n="Cauto|Cautious", icon="rabbit", e={mar=-2,health=.05}, opp="valiente"},
	justo={n="Justo|Just", icon="scales", e={ste=2,int=-1,stab=2}, opp="cruel"}, cruel={n="Cruel|Cruel", icon="bloody-sword", e={mar=1,dip=-2,stab=-2,int=1}, opp="justo"},
	generoso={n="Generoso|Generous", icon="receive-money", e={dip=2,ste=-1}, opp="avaro"}, avaro={n="Avaro|Greedy", icon="cash", e={ste=2,dip=-1}, opp="generoso"},
	sabio={n="Sabio|Wise", icon="owl", e={lea=3}, opp="simple"}, simple={n="Sencillo|Plain", icon="wood-club", e={lea=-2,health=.04}, opp="sabio"},
	astuto={n="Astuto|Cunning", icon="fox-head", e={int=3}, opp="honesto"}, honesto={n="Honesto|Honest", icon="heart-shield", e={dip=2,int=-2}, opp="astuto"},
	rencoroso={n="Rencoroso|Vengeful", icon="daggers", e={int=1,grudge=1.5}, opp="clemente"}, clemente={n="Clemente|Forgiving", icon="dove", e={dip=1,grudge=.5}, opp="rencoroso"},
	robusto={n="Robusto|Robust", icon="muscle-up", e={mar=1,health=.15}, opp="enfermizo"}, enfermizo={n="Enfermizo|Sickly", icon="medical-pack", e={health=-.15}, opp="robusto"},
	ambicioso={n="Ambicioso|Ambitious", icon="mountain-climbing", e={mar=1,ste=1,int=1,stab=-1}, opp="sereno"}, sereno={n="Sereno|Serene", icon="lotus-flower", e={dip=1,health=.05,stab=1}, opp="ambicioso"},
	fertil={n="Fértil|Fertile", icon="baby-bottle", e={fert=.5}}, genio={n="Genio|Genius", icon="brain", e={dip=2,mar=2,ste=2,int=2,lea=3}, rare=true}, gigante={n="Gigante|Giant", icon="giant", e={mar=3,health=-.05}, rare=true}, bello={n="Belleza legendaria|Legendary beauty", icon="flower-emblem", e={dip=3}, rare=true},
}
const SKILLS := {dip={n="Diplomacia|Diplomacy", icon="shaking-hands"}, mar={n="Marcial|Martial", icon="crossed-swords"}, ste={n="Administración|Stewardship", icon="coins"}, int={n="Intriga|Intrigue", icon="hooded-assassin"}, lea={n="Saber|Learning", icon="book-cover"}}

## --- legados de la casa (uno por capitulo) ------------------------------------------
const LEGACIES := {
	sangre={n="Sangre guerrera|Warrior blood", icon="sword-brandish", d="+12 % ataque y defensa|+12% attack and defence", e={atk=.12,def=.12}},
	raices={n="Raíces hondas|Deep roots", icon="oak", d="+8 estabilidad|+8 stability", e={stab=8}},
	memoria={n="Memoria larga|Long memory", icon="tree-face", d="+20 % investigación|+20% research", e={rp=.20}},
	graneros={n="Graneros llenos|Full granaries", icon="granary", d="+18 % alimento|+18% food", e={food=.18}},
	mercader={n="Olfato de mercader|Merchant's nose", icon="cash", d="+20 % comercio e impuestos|+20% trade and taxes", e={trade=.2,tax=.1}},
	cuna={n="Cuna fecunda|Fruitful cradle", icon="baby-bottle", d="Más hijos y mejor salud|More children and better health", e={fert=.35,health=.15}},
	piedra={n="Maestros constructores|Master builders", icon="stone-tower", d="-20 % coste de construcción|-20% building cost", e={build=.2}},
	palabra={n="Palabra de honor|Word of honour", icon="shaking-hands", d="+20 de opinión de todas las casas|+20 opinion with every house", e={op=20}},
	sombras={n="Hijos de la sombra|Children of shadow", icon="hooded-assassin", d="+30 % éxito en intrigas|+30% scheme success", e={plot=.3}},
	marea={n="Señores de la marea|Lords of the tide", icon="big-wave", d="+30 % alcance naval, +15 % comercio|+30% naval range, +15% trade", e={searange=.3,trade=.15}},
	acero={n="Voluntad de acero|Will of steel", icon="metal-bar", d="+25 % minería y mercancías|+25% mining and goods", e={mine=.25,goods=.15}},
	estrella={n="Bajo la estrella|Under the star", icon="polar-star", d="+30 % prestigio|+30% prestige", e={prestige=.3}},
}

## --- memorias entre casas: peso, semivida en anos --------------------------------------
const MEM := {
	war={w=-28, hl=500, n="%s declaró la guerra a %s|%s declared war on %s", icon="crossed-swords"},
	took={w=-34, hl=900, n="%s arrebató tierras a %s|%s seized land from %s", icon="castle"},
	annexed={w=-85, hl=3500, n="%s destruyó el dominio de %s|%s destroyed the realm of %s", icon="burning-embers"},
	betray={w=-70, hl=2500, n="%s traicionó una alianza con %s|%s betrayed an alliance with %s", icon="backstab"},
	murder={w=-75, hl=2800, n="%s mandó asesinar a un miembro de %s|%s had a member of %s murdered", icon="daggers"},
	insult={w=-14, hl=160, n="%s insultó a %s|%s insulted %s", icon="shouting"},
	raid={w=-22, hl=350, n="%s saqueó a %s|%s raided %s", icon="torch"},
	tribute={w=-20, hl=400, n="%s exigió tributo a %s|%s demanded tribute from %s", icon="tribal-pendant"},
	schism={w=-40, hl=2200, n="%s se separó de %s|%s split from %s", icon="cracked-shield"},
	refuse={w=-6, hl=60, n="%s rechazó a %s|%s turned down %s", icon="cancel"},
	gift={w=12, hl=140, n="%s hizo un regalo a %s|%s sent a gift to %s", icon="present"},
	marriage={w=26, hl=500, n="%s y %s se unieron en matrimonio|%s and %s were joined in marriage", icon="ages"},
	ally={w=22, hl=450, n="%s y %s sellaron una alianza|%s and %s sealed an alliance", icon="shaking-hands"},
	aid={w=45, hl=1600, n="%s luchó junto a %s|%s fought beside %s", icon="shield-reflect"},
	trade={w=14, hl=300, n="%s abrió una ruta comercial con %s|%s opened a trade route with %s", icon="trade"},
	freed={w=65, hl=2600, n="%s devolvió la libertad a %s|%s gave %s back its freedom", icon="breaking-chain"},
	relic={w=42, hl=2000, n="%s regaló una reliquia a %s|%s gave a relic to %s", icon="present"},
	looted={w=-45, hl=2600, n="%s se llevó una reliquia de %s|%s carried off a relic of %s", icon="broken-heart"},
	relief={w=36, hl=1300, n="%s socorrió a %s en la desgracia|%s helped %s in misfortune", icon="receive-money"},
	kin={w=30, hl=1500, n="%s y %s comparten sangre|%s and %s share blood", icon="family-tree"},
	mercy={w=30, hl=900, n="%s perdonó a %s|%s showed mercy to %s", icon="dove"},
	peace={w=8, hl=200, n="%s y %s firmaron la paz|%s and %s made peace", icon="peace-dove"},
}

## --- mercancias de provincia ----------------------------------------------------------
const GOODS := {
	pieles={n="Pieles|Furs", icon="animal-hide", from=1, v=1.0}, sal={n="Sal|Salt", icon="powder-bag", from=1, v=1.1}, obsidiana={n="Obsidiana|Obsidian", icon="flint-spark", from=1, v=1.2}, ambar={n="Ámbar|Amber", icon="gem-pendant", from=1, v=1.3},
	pescado={n="Pescado|Fish", icon="fishing", from=1, v=.9}, grano={n="Grano|Grain", icon="wheat", from=1, v=.9}, madera={n="Maderas nobles|Fine timber", icon="log", from=1, v=1.0}, ganado={n="Ganado|Livestock", icon="cow", from=1, v=1.0},
	cobre={n="Cobre|Copper", icon="metal-bar", from=2, v=1.3}, hierro={n="Hierro|Iron", icon="ore", from=3, v=1.3}, vino={n="Vino|Wine", icon="grapes", from=2, v=1.4}, incienso={n="Incienso|Incense", icon="candle-holder", from=2, v=1.6},
	oro={n="Oro|Gold", icon="gold-stack", from=2, v=2.2}, plata={n="Plata|Silver", icon="metal-bar", from=2, v=1.8}, marfil={n="Marfil|Ivory", icon="elephant", from=2, v=1.8}, seda={n="Seda|Silk", icon="rolled-cloth", from=3, v=2.0},
	especias={n="Especias|Spices", icon="chili-pepper", from=3, v=2.0}, te={n="Té|Tea", icon="teapot", from=4, v=1.6}, cacao={n="Cacao|Cocoa", icon="coffee-beans", from=3, v=1.6}, azucar={n="Azúcar|Sugar", icon="sugar-cane", from=5, v=1.7}, algodon={n="Algodón|Cotton", icon="cotton-flower", from=3, v=1.4},
	gemas={n="Gemas|Gems", icon="cut-diamond", from=2, v=2.3}, cafe={n="Café|Coffee", icon="coffee-beans", from=6, v=1.7},
	carbon={n="Carbón|Coal", icon="coal-wagon", from=7, v=1.8, strat=true}, petroleo={n="Petróleo|Oil", icon="oil-drum", from=8, v=2.8, strat=true}, uranio={n="Uranio|Uranium", icon="nuclear", from=8, v=3.0, strat=true}, litio={n="Litio|Lithium", icon="battery-pack", from=9, v=2.8, strat=true}, raras={n="Tierras raras|Rare earths", icon="crystal-cluster", from=9, v=3.0, strat=true},
}

const TERRAIN := {
	plains={n="Llanura|Plains", food=1.25, wood=.9, stone=.8, def=1.0, cap=1.35, col="93a85a"}, forest={n="Bosque|Forest", food=1.0, wood=1.5, stone=.9, def=1.15, cap=1.0, col="4f7a3d"},
	jungle={n="Selva|Jungle", food=.95, wood=1.5, stone=.7, def=1.25, cap=.75, col="2f6b35"}, desert={n="Desierto|Desert", food=.55, wood=.4, stone=1.2, def=1.05, cap=.4, col="d9b679"},
	tundra={n="Tundra|Tundra", food=.5, wood=.7, stone=1.1, def=1.1, cap=.22, col="c9d2d3"}, mountain={n="Montaña|Mountains", food=.65, wood=.9, stone=1.7, def=1.5, cap=.5, col="8d8577"},
	hills={n="Colinas|Hills", food=.95, wood=1.1, stone=1.4, def=1.25, cap=.95, col="7f8f55"}, steppe={n="Estepa|Steppe", food=1.0, wood=.6, stone=.9, def=.95, cap=.75, col="b9a866"},
}

static var _tech_idx := {}
static func tech(id: String) -> Array:
	if _tech_idx.is_empty():
		for t in TECHS: _tech_idx[t[0]] = t
	return _tech_idx[id]

static func techs_of(era: int) -> Array:
	return TECHS.filter(func(t): return t[1] == era)

static func eff_text(e: Dictionary) -> String:
	var out: Array[String] = []
	for k in e:
		if k == "unlock":
			var u: String = e[k]
			if LINES.has(u): out.append(T.s("desbloquea: |unlocks: ") + T.s(String(LINES[u].n[LINES[u].from])))
			elif u == "stock": out.append(T.s("abre la bolsa de valores|opens the stock exchange"))
			continue
		if SKILLS.has(k): out.append("%+d %s" % [int(e[k]), T.s(SKILLS[k].n).to_lower()]); continue
		if not EFF_NAMES.has(k): continue
		var nm: String = T.s(EFF_NAMES[k])
		var v: float = e[k]
		if k == "sea": out.append("%d %s" % [int(v), nm])
		elif k in ["stab", "space", "op"]: out.append("%+d %s" % [int(v), nm])
		elif k == "build": out.append("%d %% %s" % [-int(roundf(v * 100)), nm])
		else: out.append("%+d %% %s" % [int(roundf(v * 100)), nm])
	return ", ".join(out)
