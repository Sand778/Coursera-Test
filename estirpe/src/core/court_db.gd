class_name CourtDB
## Datos de la corte, la fe, las calamidades y las hazanas.
const SEATS := {
	dip={n=["Voz de la tribu|Voice of the tribe","Canciller|Chancellor","Ministerio de Exteriores|Foreign Ministry"], icon="shaking-hands", d="Habla por ti ante las demás casas.|Speaks for you before other houses.", e={op=.5, trade=.005}},
	mar={n=["Jefatura de guerra|War chief","Mariscal|Marshal","Estado Mayor|General Staff"], icon="crossed-swords", d="Recluta y prepara a tus hombres.|Recruits and drills your men.", e={men=.005, atk=.002, def=.003}},
	ste={n=["Guarda del grano|Keeper of the grain","Mayordomía|Steward","Ministerio de Hacienda|Treasury"], icon="coins", d="Cuida cosechas, obras e impuestos.|Looks after harvests, works and taxes.", e={tax=.005, food=.0025, build=.004}},
	int={n=["Ojos del clan|Eyes of the clan","Red de espías|Spymaster","Servicio de inteligencia|Intelligence Service"], icon="hooded-figure", d="Oye lo que nadie dice en voz alta.|Hears what no one says aloud.", e={plot=.012, unrest=-.012}},
	lea={n=["Memoria de los ancianos|Memory of the elders","Erudición de la corte|Court scholar","Ministerio de Ciencia|Science Ministry"], icon="book-cover", d="Guarda y ensancha lo que sabéis.|Keeps and widens what you know.", e={rp=.006, health=.005}},
}
static func seat_name(k: String, era: int) -> String: return SEATS[k].n[0 if era <= 2 else (1 if era <= 6 else 2)]

## grandes figuras: habilidad principal, efecto por estar en la corte, obra unica
const FIGS := {
	artista={n=["Artista|Artist","Artista|Artist"], icon="paint-brush", sk="dip", e={prestige=.12}, act="Obra maestra|Masterpiece", d="Crea una reliquia para tu casa y mucho prestigio.|Creates a relic for your house and much prestige."},
	sabio={n=["Sabio|Sage","Sabia|Sage"], icon="owl", sk="lea", e={rp=.08}, act="Gran hallazgo|Great discovery", d="Entrega de golpe un gran avance en la investigación.|Delivers a great leap in research at once."},
	estratega={n=["Estratega|Strategist","Estratega|Strategist"], icon="crossed-sabres", sk="mar", e={atk=.03, def=.03}, act="Reforma del ejército|Army reform", d="+10 % ataque y defensa durante 40 años.|+10% attack and defence for 40 years."},
	mercader={n=["Mercader|Merchant","Mercader|Merchant"], icon="cash", sk="ste", e={trade=.10}, act="Gran caravana|Great caravan", d="Una fortuna ahora y mejor comercio 40 años.|A fortune now and better trade for 40 years."},
	predicador={n=["Predicador|Preacher","Predicadora|Preacher"], icon="holy-symbol", sk="dip", e={stab=4}, act="Gran prédica|Great sermon", d="Calma a tu pueblo y extiende vuestra fe.|Calms your people and spreads your faith."},
	constructor={n=["Maestro de obras|Master builder","Maestra de obras|Master builder"], icon="stone-tower", sk="ste", e={build=.08}, act="Gran plan de obras|Great works plan", d="-25 % al coste de construir durante 40 años.|-25% building cost for 40 years."},
	explorador={n=["Explorador|Explorer","Exploradora|Explorer"], icon="compass", sk="int", e={explore=.25}, act="Gran expedición|Great expedition", d="Descubre tierras lejanas y puede traer una reliquia.|Discovers distant lands and may bring back a relic."},
	sanador={n=["Sanador|Healer","Sanadora|Healer"], icon="medical-pack", sk="lea", e={health=.10}, act="Gran remedio|Great remedy", d="Corta la epidemia en tus tierras y mejora la salud 50 años.|Ends the epidemic in your lands and improves health for 50 years."},
}
const BIOS := {
	artista=["De niño pintaba con barro en las paredes ajenas.|As a child, painted with mud on other people's walls.","Dice que las manos piensan antes que la cabeza.|Says the hands think before the head does.","Nadie ha visto dos veces la misma obra suya.|No one has seen the same work of theirs twice."],
	sabio=["Hace preguntas que incomodan a los mayores.|Asks questions that trouble the elders.","Cuenta las estrellas y no se cansa.|Counts the stars and never tires.","Duerme poco y anota mucho.|Sleeps little and writes down much."],
	estratega=["Perdió su primera batalla y no lo ha olvidado.|Lost their first battle and has not forgotten it.","Mueve piedras sobre un mapa hasta el amanecer.|Moves stones over a map until dawn.","Conoce el nombre de cada uno de sus hombres.|Knows the name of every soldier."],
	mercader=["Llegó con las manos vacías y tres idiomas.|Arrived with empty hands and three languages.","Huele el precio de las cosas.|Can smell the price of things.","Ha cruzado mares que otros solo cuentan.|Has crossed seas others only talk about."],
	predicador=["Habla en voz baja y todos callan.|Speaks softly and everyone falls silent.","Vive en una choza y rechaza regalos.|Lives in a hut and refuses gifts.","Dice haber oído el nombre de todas las cosas.|Claims to have heard the name of all things."],
	constructor=["Mide dos veces y corta una.|Measures twice and cuts once.","Se ríe de los muros torcidos.|Laughs at crooked walls.","Sueña con un arco que no se caiga nunca.|Dreams of an arch that will never fall."],
	explorador=["No soporta ver una colina sin subirla.|Cannot see a hill without climbing it.","Vuelve siempre con una cicatriz nueva.|Always returns with a new scar.","Dibuja costas de memoria.|Draws coastlines from memory."],
	sanador=["Aprendió las hierbas de su abuela.|Learned herbs from their grandmother.","Se lava las manos y nadie entiende por qué.|Washes their hands and no one understands why.","Ha sentado en la cama a muchos que daban por muertos.|Has raised many given up for dead."],
}

## reliquias: era desde, hasta, efecto base, modelo
const RELICS := {
	lanza={n="Lanza|Spear", of="La lanza de %s|The spear of %s", icon="spear-feather", era=[1,5], e={atk=.03}}, idolo={n="Ídolo|Idol", of="El ídolo de %s|The idol of %s", icon="tribal-mask", era=[1,3], e={stab=2}},
	vasija={n="Vasija|Vessel", of="La vasija de %s|The vessel of %s", icon="amphora", era=[1,6], e={food=.03}}, mascara={n="Máscara|Mask", of="La máscara de %s|The mask of %s", icon="greek-sphinx", era=[2,5], e={op=3}},
	tablilla={n="Tablilla|Tablet", of="La tablilla de %s|The tablet of %s", icon="stone-tablet", era=[2,4], e={rp=.04}}, espada={n="Espada|Sword", of="La espada de %s|The sword of %s", icon="shining-sword", era=[2,7], e={atk=.03, def=.02}},
	corona={n="Corona|Crown", of="La corona de %s|The crown of %s", icon="crown", era=[2,8], e={prestige=.08, stab=1}}, casco={n="Yelmo|Helm", of="El yelmo de %s|The helm of %s", icon="visored-helm", era=[3,6], e={def=.04}},
	caliz={n="Cáliz|Chalice", of="El cáliz de %s|The chalice of %s", icon="chalice-drops", era=[4,8], e={stab=1, health=.03}}, libro={n="Libro|Book", of="El libro de %s|The book of %s", icon="spell-book", era=[4,9], e={rp=.05}},
	estandarte={n="Estandarte|Banner", of="El estandarte de %s|The banner of %s", icon="flying-flag", era=[3,9], e={men=.05}}, astrolabio={n="Astrolabio|Astrolabe", of="El astrolabio de %s|The astrolabe of %s", icon="astrolabe", era=[5,7], e={explore=.15, searange=.08}},
	cuadro={n="Cuadro|Painting", of="El retrato de %s|The portrait of %s", icon="mona-lisa", era=[6,9], e={prestige=.12}}, reloj={n="Reloj|Clock", of="El reloj de %s|The clock of %s", icon="pocket-watch", era=[6,8], e={goods=.05}},
	cristal={n="Cristal de memoria|Memory crystal", of="El cristal de memoria de %s|The memory crystal of %s", icon="crystal-shine", era=[9,10], e={rp=.07}}, nucleo={n="Núcleo estelar|Star core", of="El núcleo estelar de %s|The star core of %s", icon="star-formation", era=[9,10], e={energy=.08, prestige=.08}},
}

## --- fe -------------------------------------------------------------------------
const TENETS := {
	ancestros={n="Culto a los ancestros|Ancestor worship", icon="family-tree", e={stab=4}}, guerra={n="La espada bendita|The blessed sword", icon="winged-sword", e={atk=.05, men=.04}},
	caridad={n="Manos abiertas|Open hands", icon="receive-money", e={health=.08, food=.04}}, saber={n="El libro abierto|The open book", icon="open-book", e={rp=.08}},
	peregrinos={n="Peregrinación|Pilgrimage", icon="footprint", e={trade=.08, prestige=.1}}, tierra={n="Madre tierra|Mother earth", icon="wheat", e={farm=.08}},
	trabajo={n="Orar trabajando|Work as prayer", icon="anvil", e={goods=.07, build=.05}}, tolerancia={n="Todos los caminos|All paths", icon="dove", e={unrest=-.25, op=5}},
	celo={n="Celo misionero|Missionary zeal", icon="public-speaker", e={prestige=.05}, d="Se extiende mucho más deprisa.|Spreads much faster."}, astros={n="Los astros hablan|The stars speak", icon="polar-star", e={explore=.2, searange=.1}},
	hogar={n="Hogar sagrado|Sacred hearth", icon="baby-face", e={fert=.2}}, austeridad={n="Vida sobria|Sober life", icon="candle-holder", e={tax=.07}},
}
const FAITH_IC := ["holy-symbol","sun","moon","oak","polar-star","candle-holder","eye-shield","lotus-flower","campfire","big-wave","mountains","dove","ankh","yin-yang","spiral-shell","feathered-wing"]
const FAITH_A := ["La Senda|The Path","El Culto|The Cult","La Llama|The Flame","La Alianza|The Covenant","Los Hijos|The Children","La Voz|The Voice","El Templo|The Temple","La Rueda|The Wheel","Los Guardianes|The Keepers","El Canto|The Song"]
const FAITH_B := ["del Sol|of the Sun","de la Luna|of the Moon","del Río|of the River","del Fuego|of Fire","de las Doce Estrellas|of the Twelve Stars","del Árbol|of the Tree","del Silencio|of Silence","del Alba|of the Dawn","de la Montaña|of the Mountain","del Espejo|of the Mirror","del Viento|of the Wind","de la Semilla|of the Seed","del Abismo|of the Deep","de la Lluvia|of the Rain"]
const FAITH_C := ["d9b25f","7fb6d9","c96a4a","8fbf6a","b58ad0","e0d6c0","5fb9a6","d98aa8","9aa6d8","c9a27a","a8c95a","d0705f","4f7fc0","7a9a3a","a04a7a","3f8f8a"]

## --- calamidades: eras, terreno, peso, perdida de poblacion, edificios, texto -----------
const BAD := {
	terremoto={n="Terremoto|Earthquake", icon="earth-crack", era=[1,10], ter=["mountain","hills"], w=2.0, pop=.07, bld=3, t="La tierra tembló bajo {prov} hasta que nada quedó en su sitio.|The ground shook under {prov} until nothing was left in its place."},
	volcan={n="Erupción|Eruption", icon="volcano", era=[1,10], ter=["mountain"], w=.8, pop=.12, bld=4, t="La montaña se abrió sobre {prov}. Tres días sin sol y ceniza hasta la rodilla.|The mountain opened above {prov}. Three days without sun, and ash up to the knee."},
	inundacion={n="Inundación|Flood", icon="big-wave", era=[1,10], ter=["plains","jungle","forest"], w=2.0, pop=.05, bld=2, t="El agua entró de noche en {prov} y se llevó graneros, puentes y animales.|The water came by night into {prov} and took granaries, bridges and animals."},
	incendio={n="Gran incendio|Great fire", icon="burning-embers", era=[2,9], ter=[], w=1.8, pop=.03, bld=4, t="Una chispa bastó. Medio barrio de {prov} arde todavía.|One spark was enough. Half a district of {prov} is still burning."},
	huracan={n="Huracán|Hurricane", icon="tornado", era=[1,10], ter=["coast"], w=1.6, pop=.05, bld=3, t="El mar se levantó contra {prov}. No queda un tejado entero.|The sea rose against {prov}. Not one roof is whole."},
	langosta={n="Plaga de langosta|Locust swarm", icon="cricket", era=[1,8], ter=["plains","steppe","desert"], w=1.4, pop=.02, bld=0, food=26, t="Una nube marrón cubrió los campos de {prov}. Cuando se fue, no quedaba nada verde.|A brown cloud covered the fields of {prov}. When it left, nothing green remained."},
	helada={n="Gran helada|Great frost", icon="snowing", era=[1,8], ter=["tundra","mountain","forest"], w=1.2, pop=.04, bld=0, food=18, t="El frío rompió las tinajas y los árboles de {prov}. El grano se perdió en la tierra.|The cold split jars and trees in {prov}. The grain was lost in the ground."},
	accidente={n="Accidente industrial|Industrial accident", icon="hazard-sign", era=[8,10], ter=[], w=1.3, pop=.04, bld=2, t="Una explosión en {prov} dejó en silencio a toda la ciudad.|An explosion in {prov} left the whole city silent."},
	apagon={n="Gran apagón|Great blackout", icon="power-lightning", era=[8,10], ter=[], w=1.2, pop=.0, bld=0, energy=30, t="Todo se detuvo a la vez en {prov}: trenes, luces, hospitales.|Everything stopped at once in {prov}: trains, lights, hospitals."},
	solar={n="Tormenta solar|Solar storm", icon="sun", era=[9,10], ter=[], w=1.0, pop=.0, bld=1, energy=45, rp=.2, t="El cielo de {prov} se tiñó de rojo y las máquinas olvidaron lo que sabían.|The sky over {prov} turned red and the machines forgot what they knew."},
}
const PLAGUES := ["La peste negra|The black plague","La fiebre roja|The red fever","El mal del sueño|The sleeping sickness","La tos gris|The grey cough","El sudor|The sweating sickness","La fiebre de los puertos|Harbour fever","La viruela de ceniza|Ash pox","El temblor|The shaking"]

## --- hazanas: cuatro por era ---------------------------------------------------------
const DEEDS := [
	["huellas",1,"Huellas largas|Long footprints","Conoce 25 tierras|Discover 25 lands","known",25], ["pinturas",1,"Lo que dicen las paredes|What the walls say","Explora 2 cuevas pintadas|Explore 2 painted caves","caves",2], ["clan",1,"Un fuego lleno|A full fire","Reúne 8 familiares vivos|Gather 8 living relatives","family",8], ["hogar",1,"Tierra propia|A land of our own","Domina 3 provincias|Hold 3 provinces","provs",3],
	["bronce",2,"Señores del bronce|Lords of bronze","Domina 7 provincias|Hold 7 provinces","provs",7], ["caminos",2,"Los primeros caminos|The first roads","Mantén 2 rutas comerciales|Keep 2 trade routes","routes",2], ["fe",2,"Algo en lo que creer|Something to believe in","Ten una fe seguida por 5 provincias|Have a faith followed by 5 provinces","faith",5], ["mesa",2,"Mesa llena|A full table","Llena los cinco puestos del consejo|Fill all five council seats","council",5],
	["hierro",3,"Voluntad de hierro|Iron will","Gana 5 batallas|Win 5 battles","battles",5], ["tesoro",3,"El primer tesoro|The first treasure","Reúne 4 reliquias|Gather 4 relics","relics",4], ["maravillas",3,"Que lo vean los dioses|Let the gods see","Levanta 2 maravillas|Raise 2 wonders","wonders",2], ["pactos",3,"Palabra dada|A word given","Mantén 2 alianzas|Keep 2 alliances","allies",2],
	["foro",4,"El centro del mundo|The centre of the world","Alcanza 60 de desarrollo en una provincia|Reach 60 development in a province","dev",60], ["ideas",4,"Mesa de filósofos|A table of philosophers","Acoge a 12 grandes figuras a lo largo de la historia|Host 12 great figures over history","figures",12], ["legiones",4,"Hasta donde alcanza la vista|As far as the eye can see","Domina 18 provincias|Hold 18 provinces","provs",18], ["orden",4,"Paz en casa|Peace at home","Alcanza 80 de estabilidad|Reach 80 stability","stab",80],
	["murallas",5,"Piedra sobre piedra|Stone upon stone","Ten 6 provincias amuralladas|Have 6 walled provinces","walls",6], ["vasallos",5,"Rodilla en tierra|On bended knee","Ten 2 casas vasallas|Have 2 vassal houses","vassals",2], ["cruz",5,"Una sola oración|A single prayer","Que 25 provincias sigan tu fe|Have 25 provinces follow your faith","faith",25], ["linaje",5,"Rama tras rama|Branch after branch","Funda una rama de tu familia|Found a branch of your family","branches",1],
	["mares",6,"Todos los mares|Every sea","Ten 8 provincias con puerto|Have 8 provinces with a port","ports",8], ["bolsa",6,"El precio de todo|The price of everything","Reúne 5 rutas comerciales|Keep 5 trade routes","routes",5], ["museo",6,"Gabinete de maravillas|Cabinet of wonders","Reúne 8 reliquias|Gather 8 relics","relics",8], ["mundo",6,"El mapa sin huecos|A map without gaps","Domina 28 provincias|Hold 28 provinces","provs",28],
	["vapor",7,"Humo en el horizonte|Smoke on the horizon","Construye 12 talleres o fábricas|Build 12 workshops or factories","craft",12], ["escuelas",7,"Que todos lean|Let everyone read","Construye 10 centros del saber|Build 10 places of learning","know",10], ["fortuna",7,"La gran fortuna|The great fortune","Acumula una fortuna digna de la era|Amass a fortune worthy of the age","rich",1], ["socorro",7,"Manos tendidas|Outstretched hands","Socorre a 3 casas tras una calamidad|Aid 3 houses after a calamity","relief",3],
	["electrica",8,"La ciudad que no duerme|The city that never sleeps","Construye 8 centrales de energía|Build 8 power stations","power",8], ["orbita",8,"Más arriba|Higher still","Funda una colonia espacial|Found a space colony","colonies",1], ["potencia",8,"Gran potencia|Great power","Domina el 20 % del mundo|Rule 20% of the world","share",20], ["desarrollo",8,"El buen vivir|The good life","Alcanza 85 de desarrollo en una provincia|Reach 85 development in a province","dev",85],
	["sistema",9,"El sistema entero|The whole system","Funda 6 colonias espaciales|Found 6 space colonies","colonies",6], ["archivo",9,"El archivo infinito|The endless archive","Reúne 12 reliquias|Gather 12 relics","relics",12], ["concordia",9,"Concordia|Concord","Alcanza 90 de estabilidad|Reach 90 stability","stab",90], ["figuras",9,"Los nombres que quedan|The names that remain","Acoge a 60 grandes figuras a lo largo de la historia|Host 60 great figures over history","figures",60],
	["estrellas",10,"Bajo otros soles|Under other suns","Funda 10 colonias espaciales|Found 10 space colonies","colonies",10], ["tercio",10,"Un tercio del mundo|A third of the world","Domina el 33 % del mundo|Rule 33% of the world","share",33], ["maestria",10,"No queda pregunta|No question left","Alcanza 6 maestrías|Reach 6 masteries","mast",6], ["milenios",10,"La mesa más larga|The longest table","Reúne 20 familiares vivos|Gather 20 living relatives","family",20],
]
static func deeds_of(era: int) -> Array: return DEEDS.filter(func(d): return d[1] == era)
