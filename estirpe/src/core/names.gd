class_name Names
const FIRST := {
	nordic=["Leif Ulf Sven Bjorn Harald Erik Knut Olaf Ragnar Sigurd Torsten Gunnar Hakon Ivar Arne Einar","Bruna Astrid Freya Ingrid Sigrid Helga Gudrun Thora Solveig Ragna Hilda Liv Runa Alva Dagny Yrsa"],
	celtic=["Aneirin Bran Conall Dylan Finn Lugh Cormac Owain Taran Eoin Niall Ronan Brennus Ciaran Mael Kelan","Aine Brigid Deirdre Maeve Niamh Rhian Morgan Una Enya Gwen Nuala Eira Orla Sorcha Muirne Tara"],
	germanic=["Otto Konrad Dieter Lothar Albrecht Ludwig Gerhard Friedrich Ulrich Egon Bruno Rolf Emmerich Volker Sigmund Arnulf","Adela Gisela Mathilde Brunhild Greta Ida Elke Irmgard Frieda Hedwig Klara Liesel Ute Berta Herta Sabine"],
	latin=["Marco Lucio Aurelio Tito Rodrigo Diego Alfonso Fernando Livio Cayo Hugo Bruno Sancho Fabio Julio Dante","Aitana Livia Julia Aurelia Beatriz Leonor Isabel Claudia Flavia Marcela Elvira Lucrecia Silvia Carmen Jimena Octavia"],
	slavic=["Igor Oleg Boris Mirko Vladan Yaroslav Dragan Casimir Milos Stanislav Radek Bogdan Zoran Ivan Kiril Lech","Zoya Milena Olga Vesna Danica Ludmila Irina Katya Bozena Mirela Nadia Svetla Radka Yelena Zlata Jadwiga"],
	greek=["Nikias Leandro Ajax Teseo Kleon Damon Linos Solon Pirro Lisandro Orestes Filipo Creon Timeo Zenon Argos","Dafne Electra Helena Ariadna Casandra Calista Penelope Xenia Irene Thais Ismene Medea Cloe Lidia Berenice Rea"],
	semitic=["Hakim Omar Elías Tariq Yusuf Samir Naram Sargon Enki Hamid Rashid Adad Ezra Malik Nabu Karim","Layla Nadia Yasmin Zahra Miriam Salma Ishara Noor Semira Dalila Rania Inanna Samira Judith Aisha Leila"],
	persian=["Darius Ciro Cambises Arash Bahram Rostam Farid Kaveh Mitra Jamshid Navid Shapur Yazdan Kamran Sohrab Babak","Roxana Shirin Parisa Atossa Yasna Soraya Anahita Laleh Mina Golnar Azadeh Mandana Parvin Tahmina Ziba Simin"],
	turkic=["Temur Batu Alp Arslan Kaan Ogedai Tolui Bayan Sartak Timur Kublai Altan Esen Yesugei Orhan Bilge","Borte Aygul Saran Altani Oyun Temulun Sorga Khulan Nergui Tomris Aylin Selin Gulnar Enkha Yesui Zaya"],
	siberian=["Nanuk Tayga Evenk Ilya Syrdon Omak Kutkh Anvar Yurka Tumen Orok Sakha Chagan Erlik Buga Ulan","Sayana Aisa Nurguyana Tuyara Umay Ayta Kunney Aurika Sardana Ilgana Naira Altana Dolgan Kysa Olonkho Yana"],
	indian=["Arjun Ashoka Vikram Rajan Chandra Harsha Kiran Ravi Devan Surya Anand Bhima Indra Mohan Pravin Skanda","Priya Lakshmi Meera Anjali Devi Kavya Sita Radha Asha Nandini Leela Padma Usha Indira Tara Gayatri"],
	tibetan=["Tenzin Dorje Karma Pema Sonam Norbu Lobsang Tashi Jigme Rinchen Gyatso Songtsen Kunga Namri Wangdu Phuntsok","Dolma Yangchen Lhamo Deki Dawa Choden Pasang Sangmo Nima Tsering Kelsang Palden Yeshi Diki Metok Bhuti"],
	chinese=["Wei Jun Liang Shen Bo Cheng Feng Guo Han Jian Long Ming Qiang Tao Yong Zhen","Mei Lin Hua Xia Yan Ying Lan Fang Jing Ning Qing Shu Wan Xue Yue Zhi"],
	japanese=["Kenji Haru Takeshi Ryo Akira Daichi Isamu Jiro Kaito Masaru Noboru Osamu Shin Yasuo Hideo Goro","Aiko Hana Yuki Sakura Emi Kaede Michiko Naomi Rin Sayuri Tomoe Akemi Chiyo Fumiko Ume Himari"],
	seasian=["Anan Chai Kiet Narong Somsak Thien Long Vinh Bao Kosal Rithy Samnang Aung Zaw Minh Dara","Mali Lan Ngoc Linh Bopha Chantrea Kanya Suda Thida Hoa Mai Phuong Sopheap Nari Khin Su"],
	malay=["Adi Budi Hang Rizal Lapu Surya Wira Jaya Rajah Datu Gajah Panji Raden Bayu Damar Agung","Dewi Putri Melati Indah Ratna Sari Amihan Mayumi Tala Kirana Wulan Ayu Laksmi Intan Nyai Dayang"],
	polynesian=["Kupe Maui Tane Rangi Koa Tamatea Hotu Keoni Manu Sione Tui Ariki Kahu Afa Nui Losa","Moana Hina Leilani Aroha Mahina Sina Pele Lani Nalani Tiare Malia Hine Anahera Kiri Ula Vaea"],
	australian=["Yarran Bunji Jarrah Koorong Mirri Tarka Warrin Daku Lowan Burnum Kirra Yindi Bindar Gelar Marlu Tjala","Kylie Alinta Merindah Tarni Kirrily Lowanna Mirrin Jedda Allira Bindi Coorah Nareen Yarra Dheran Maali Wirri"],
	berber=["Yugurta Masinisa Izem Amastan Ziri Badis Tarik Juba Aksil Meddur Idir Syphax Anir Usem Yufayyur Gaya","Tihya Dihya Kahina Tala Numidia Silya Tanit Elissa Ziva Massylia Thiyya Lunja Tafat Damya Sofonisba Yelli"],
	egyptian=["Ramses Seti Amon Khufu Horemheb Menes Tutmosis Ani Pepi Djoser Neco Senuhe Osorkon Taharqa Piye Khafra","Nefer Isis Hatsu Nitocris Merit Tiye Anippe Kiya Ankhes Sitra Neith Amanirenas Satet Mutnofret Iaret Shani"],
	ethiopian=["Ezana Kaleb Lalibela Menelik Yared Tewodros Amda Dawit Abebe Haile Bekele Desta Gebre Tesfaye Iyasu Yohannes","Makeda Gudit Tsehay Almaz Hirut Saba Mentewab Taytu Eleni Marta Selam Zewditu Aster Liya Seble Tigist"],
	westafrican=["Kofi Kwame Sundiata Musa Sekou Mansa Askia Oba Femi Ade Chidi Emeka Bakari Sonni Kwaku Idrissa","Amina Yaa Ama Efua Nana Abeni Ngozi Adaeze Sade Aminata Fatou Binta Oluchi Ife Zuri Kadiatu"],
	bantu=["Shaka Jabari Mosi Tendai Themba Sipho Nyatsimba Lwazi Kato Baraka Mandla Tau Simba Zuberi Afonso Mutota","Nandi Nzinga Zuri Thandi Ayana Imani Nia Lindiwe Zola Naledi Asha Chipo Lerato Makena Rudo Wanjiru"],
	inuit=["Nanook Amaruq Siku Tulok Panuk Aklaq Miki Kallik Ujarak Iluq Tikaani Atka Suluk Pilip Qaniq Uki","Sedna Anana Nukka Pipaluk Aput Kaya Ukaleq Yuka Siqiniq Akna Tapeesa Arnaaluk Nauja Aguta Ivalu Saqqa"],
	namerican=["Tecumseh Hiawatha Tahoma Takoda Chayton Ahanu Kitchi Mato Nashoba Otaktay Wapasha Yuma Waban Honovi Kuruk Enapay","Winona Aiyana Kaya Halona Tala Nita Wenona Chenoa Dakota Aponi Kimama Lomasi Magena Onawa Shada Yona"],
	mesoamerican=["Cuauhtli Itzcoatl Tlaloc Tizoc Ahuitzotl Pakal Kinich Yaxkin Xipe Nezahual Tonatiuh Ollin Ikal Balam Canek Chimal","Nayeli Xochitl Citlali Itzel Ixchel Malinal Izel Yaretzi Tlalli Akna Papan Sasil Nicte Zyanya Anacaona Eloxo"],
	carib=["Hatuey Caonabo Guarionex Agueybana Yukayeke Urayoan Cacimar Baracoa Mabey Orocobix Arasibo Guama Tamanaco Guaicaipuro Yaracuy Maroa","Anacaona Yuiza Guanina Loiza Higuanama Tanama Yara Aruma Inaru Nainoa Bara Casiguaya Isa Urimare Wanadi Yari"],
	andean=["Tupac Manco Pachacuti Huayna Sinchi Amaru Atoc Illapa Inti Mayta Rumi Wayra Lautaro Caupolican Titu Apo","Sumaq Killa Urpi Nayra Wara Chaska Ima Qori Sami Guacolda Fresia Mama Cusi Ayelen Millaray Illari"],
	amazonian=["Ubirajara Cauan Raoni Iberá Tupí Araribóia Peri Tarcuá Moacir Ajuricaba Jacy Apoena Piatã Yby Itagi Sepé","Iracema Jaci Potira Yara Moema Anahí Tainá Araci Jurema Kerana Mayara Iara Bartira Jandira Ceci Ibotira"],
}
static var TRIBE_A: PackedStringArray = "Ka Ru Ta No Mi Sha Bal Or Ven Ig Tor Za Quel Ha Um Ner Al Do Ish Per Ka Lu Mor Te Wa Yan Chi Bru Ged Ost".split(" ")
static var TRIBE_B: PackedStringArray = "ru rak ndi mani kash lun tek var sha goth ru nari wen dol gar mek tani bara shi zul kaya ron ti lla uk".split(" ")
static var HOUSE_A: PackedStringArray = "Al Bar Cor Dra Es Fal Gor Hal Is Kar Lo Mar Nor Or Pal Quin Ros Sal Tor Ul Val Wes Yor Zar Be Ce Du Mon Ar Vi".split(" ")
static var HOUSE_B: PackedStringArray = "van dren mont garde ril thar bian neth cor dian mar gues lith rad ven tor bel gan dur nes rigo sola ric vast hold mere kai ndra run lez".split(" ")

static func first(rng: RandomNumberGenerator, cul: String, female: bool) -> String:
	var l: PackedStringArray = String(FIRST.get(cul, FIRST.latin)[1 if female else 0]).split(" ")
	return l[rng.randi() % l.size()]
static func tribe(rng: RandomNumberGenerator) -> String:
	return TRIBE_A[rng.randi() % TRIBE_A.size()] + TRIBE_B[rng.randi() % TRIBE_B.size()]
static func house(rng: RandomNumberGenerator, used: Dictionary) -> String:
	for i in 60:
		var n: String = HOUSE_A[rng.randi() % HOUSE_A.size()] + HOUSE_B[rng.randi() % HOUSE_B.size()]
		if rng.randf() < .3: n += ["a","o","is","en","ar"][rng.randi() % 5]
		if not used.has(n): return n
	return HOUSE_A[rng.randi() % HOUSE_A.size()] + HOUSE_B[rng.randi() % HOUSE_B.size()] + HOUSE_B[rng.randi() % HOUSE_B.size()]
## nombre con apodo guardado en un solo idioma (partidas antiguas) -> en los dos
static func both_nick(n: String) -> String:
	if n.contains("|"): return n
	for d in [NICKS, NICKS_F]: for l in d.values(): for k in l: for i in 2: if n.ends_with(" " + k.get_slice("|", i)): var f := n.trim_suffix(k.get_slice("|", i)); return f + k.get_slice("|", 0) + "|" + f + k.get_slice("|", 1)
	return n
const NICKS := {
	war=["el Conquistador|the Conqueror","el Lobo|the Wolf","Mano de Hierro|Iron Hand","el Terrible|the Terrible"], build=["el Constructor|the Builder","el Arquitecto|the Architect"], wise=["el Sabio|the Wise","el Estudioso|the Learned"],
	kind=["el Bueno|the Good","el Amado|the Beloved"], cruel=["el Cruel|the Cruel","el Sangriento|the Bloody"], old=["el Viejo|the Old","el Longevo|the Long-lived"], rich=["el Dorado|the Golden","el Rico|the Rich"], young=["el Breve|the Brief","el Malogrado|the Ill-fated"]}
const NICKS_F := {
	war=["la Conquistadora|the Conqueror","la Loba|the She-Wolf","Mano de Hierro|Iron Hand","la Terrible|the Terrible"], build=["la Constructora|the Builder","la Arquitecta|the Architect"], wise=["la Sabia|the Wise","la Estudiosa|the Learned"],
	kind=["la Buena|the Good","la Amada|the Beloved"], cruel=["la Cruel|the Cruel","la Sangrienta|the Bloody"], old=["la Vieja|the Old","la Longeva|the Long-lived"], rich=["la Dorada|the Golden","la Rica|the Rich"], young=["la Breve|the Brief","la Malograda|the Ill-fated"]}
