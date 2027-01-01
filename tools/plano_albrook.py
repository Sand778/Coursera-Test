#!/usr/bin/env python3
"""Plano oficial de Albrook Mall (Mapa-Actualizado-462026.jpg, 6153 x 3713 px) transcrito a mano.

NUMEROS: dónde está dibujado cada número de local, en píxeles del plano. Cada bloque dice su desplazamiento.
         Una ~ delante significa que el número no está rotulado y se dedujo por sus vecinos (posición aproximada).
LOCALES: quién ocupa cada número, según la lista del mismo plano.
Cuando el mall publique un plano nuevo se edita este archivo y se corre construir_datos.py.
"""
import difflib, re, unicodedata
import numpy as np
from shapely.geometry import LineString, Point

_BLOQUES = {1: [
(250, 900, """A2 354,143;A4 383,203;1 387,222;A5 394,238;A6 400,252;A7 407,270;19-1 415,291;A8 426,314;A9-2 435,349;A9-1 447,379;O1 461,411;A10 505,398;A11 533,383;A12 577,372;~A13 592,365;A14 616,350;A15 643,342;
48B 241,187;48C1 249,211;48C 255,231;48D 269,273;48E 284,308;48F 295,340;48G1 305,368;48G2 316,396;47A 327,422;47B 331,461;47C 286,481;47D 248,494;47E 212,507;47F 175,527;47G 131,542;48HA1 42,266;48H 50,301;48J 62,333;48K 81,387;48L 94,412;
Q1-A 176,612;Q2 243,590;Q2A 278,574;Q2B 311,560;Q2D 367,545;Q2C 380,579;S1 397,603;S2 405,623;S3 413,642;S04 372,642;S05 343,654;S06 309,667;S08 282,680;S09 255,690;S10 201,768;S11 210,791;S13 218,813;S14 228,838;S15 252,877;S16 306,885;S17 362,878;P10 451,808;P09 444,838;P08 437,868;P07 431,898;P01 570,752;P02 565,779;P03 560,809;P04 553,839;P05 543,867;P06 540,899;
45B 605,823;45A 681,780;44A 741,780;44 783,778;43A 825,780;43 876,780;42 934,778;41 976,778;B1 673,410;B5 562,455;B7 512,477;B9 493,516;B10 503,532;B10A 510,547;B10B 522,560;B11 521,578;B12 529,595;B13 535,611;B14 541,629;B15 551,655;B16 579,662;B17 602,662;B18 624,662;B19 694,660;B20 716,658;2A3A 739,656;2A3B 762,656;3C 784,660;4 832,606;~4B 845,606;5 874,604;6 915,611;7 956,612;8 1005,612;~9 1030,612;C9 1108,611;10 1174,611;
k1 303,171;k2 329,234;k3 359,315;k4 368,344;k5 407,437;k6 435,535;k7 451,565;~k8 613,391;k9 577,406;k11 538,421;k12 495,437;k13 321,513;k15 277,528;k17 237,545;~k19 194,563;k20 478,642;k21 498,671;k22 517,701;k23 548,718;k24 588,718;k25 627,718;k26 718,719;k27 753,719;k28 789,719;k33 829,719;k34 871,719;k35 909,719;k37 944,719;k38 1061,719;k39 1095,719;k40 1124,719;k29 512,765;k31 497,856;k46 487,886;~50 480,960;~49 205,1047;~48 255,700"""),
(1400, 1330, """C03 130,140;~C6 110,170;C08 75,224;D02 264,126;D04 228,182;D13 199,224;~D10 135,265;D11 142,275;D14 197,291;D15 219,291;D16 243,289;D17 267,289;D18 291,289;D19 316,291;D20 339,291;D21 361,291;D22 395,296;
k51 115,256;k65 93,281;k41 49,305;k42 82,322;k43 126,349;k44 161,350;~k49 178,350;k53 194,350;k55 229,350;k56 263,350;k57 298,350;k58 371,350;k59 403,350;k60 438,350;k61 472,350;~k62 505,372;k63 578,350;k64 611,350;k66 509,416;k67 508,449;~k68 508,468;k69 508,486;k70 508,531;k71 508,562;k72 508,593;k74 730,350;k75 767,350;k76 797,350;k77 833,350;k73 867,350;k78 899,350;k79 932,350;k84 1033,340;~k88 1071,268;k89 1071,254;k85 1071,283;k86 1119,232;k87 1076,419;
O14 426,392;O13 467,392;O12 437,431;O11 436,451;O10 437,474;O09 437,495;O08 434,515;O07 433,537;O06 432,560;O05 430,581;O04 430,603;O03 449,626;O02 444,650;O01 343,657;N13 552,397;N14 577,395;N15 601,395;N12 574,443;N11 572,466;N10 574,486;N09 575,506;N08 575,525;N07 575,544;N06 575,562;N05 575,581;N04 575,603;N03 556,626;N01 639,653;~52A 341,823;~53 587,812;
F23 613,278;F22 636,282;F21 653,282;F20 676,282;F19 697,282;F18 723,270;F17 744,270;F15 775,270;H4 1034,117;H5 1034,138;H6 1035,158;H7 1035,191;32 920,533;31 1013,535;30C 1074,533;30B 1109,533;30A 1140,533;30 1167,538"""),
(2450, 1280, """H3 78,168;H1 74,226;11 109,229;12 145,227;13 222,201;16 273,201;17 316,201;18 367,202;L6 83,318;L18 124,319;L18A 159,319;L5 85,354;L17 151,368;L4 86,391;L16 153,405;L3 87,421;L1 86,457;L15 157,456;L7 348,318;~L8 348,350;L9 361,419;L14 260,459;L10 352,458;~L11 300,459;K1 163,560;K2 167,595;K3 171,631;K6 271,588;29A 323,587;29B 366,587;29C 409,588;29DE 452,587;~54 194,744;~KE1 258,735;
19 429,222;20A 466,254;20B 489,254;20C 514,254;20D 537,254;21A 558,254;21B 720,262;21C 740,254;21D 764,248;22A 782,234;22B 799,221;22C 816,208;22D 776,165;~22F 800,185;I1 745,130;~I2 760,118;23A 823,127;23B 880,88;23C 912,61;~23D 938,32;23E 988,69;23F 1052,73;~23G 1140,140;~23K 1190,115;
M01 498,336;M02 534,333;M7A 618,337;M28 534,373;M07 623,373;M06 623,398;M27 538,425;M21 582,419;M20 631,434;M09 736,334;M08 713,371;M19 729,434;M17 798,430;M12A 880,283;M12 858,314;M11 832,332;M10 801,328;M15 854,387;M15A 880,419;M14 886,392;M13 917,380;M13B 955,367;24B 963,477;24A 994,464;J01 1024,438;J04 1049,459;J05 1063,476;J06 1076,490;J07 1110,527;
J8 887,184;J12 930,168;~J11 912,178;J9 926,224;~J15 960,150;~J18 1005,150;J23 960,215;J22 979,202;J21 994,189;J20 1012,185;J19 1041,181;23T2 1120,215;J32 1134,288;J30 1100,306;J24 1074,324;J25 1034,338;J26 1065,365;J27 1092,393;~J28 1112,380;J37 1139,360;J36 1168,341;J35 1192,328;25A 761,524;24E 804,526;24D 834,521;24C 867,519;25B 766,553;26A 772,583;~26B 772,600;28A 521,586;27A 582,568;~27C 660,580;27D 672,605;
kL3 157,277;kL5 312,279;kL6 359,279;kM2 411,302;kA03 193,330;kL7 554,304;kM9 605,304;kM8 649,307;kA08 662,358;kA09 669,405;kA13 758,308;kA11 782,292;kA12 808,280;kB01 832,267;kB02 856,250;kA24 855,228;kA27 917,281;kB03 852,181;kB04 892,149;kB06 1001,104;kB07 1040,127;kB08 1079,165;kA23 1179,179;kA26 1190,268;kA20 981,350;kA16 967,425;kA17 818,487;kA14 848,487;kA15 883,478;kB05 935,441;kA18 1056,424;kA19 1128,489;kA02 203,495;kK1 122,519;kK2 177,519;kK4 273,516;kK6 420,512;kK7 215,549;kM4 451,494;kM5 655,487;kM7 719,490;kA10 693,507"""),
(3600, 1230, """64A 157,196;64C 220,209;64D 247,234;64J 352,336;64H 416,373;64N 568,512;65A 341,197;65B 349,228;65C 388,232;~65L 460,275;65MN 542,353;65O 575,381;63I 556,262;63H 697,368;~63D 520,235;~63O 640,330;63 730,572;23PN 75,258;23U 230,362;23V1 133,468;23V2 111,485;23W 86,503;23X 40,495;23Z 10,511;~56 425,757;~57 628,745;66 1326,516;kA25 74,394;kA22 51,431;k00 713,436""")],
2: [
(780, 50, """48A 134,344;48B1 160,386;48B2 176,418;47A 304,412;47B 317,450;47 226,533;Q2D 347,526;Q2C 363,562;~S1 388,585;S3 400,626;S4 466,751;S5 284,698;01 575,259;A10 491,383;A16 518,406;~B07 495,450;~B09 505,505;~B10 510,522;B11 522,558;B12 528,577;~B13 535,598;B15 545,636;B16 582,636;B17 606,636;B18 630,636;B19 693,643;B20 717,643;3A 740,643;3B 764,643;~3C 788,643;05 891,586;07 971,586;09 1077,591;10 1214,602;C8 1246,650;45D 507,828;45C 551,828;45B 589,835"""),
(2000, 350, """D11 98,391;D12 133,400;D14 166,401;D15A 195,396;D16 218,397;D17 241,397;D18 267,400;D19 290,397;D20A 313,399;E37 313,306;E38 328,261;O15 380,517;O14 406,518;O13 433,516;N13 519,519;N14 549,519;N15 574,519;E40B 542,230;F20B 627,405;F20A 650,403;F19 675,405;F18 702,395;F17 728,395;F15 758,395;~L06 1130,380;L05 1132,422;L04 1135,465;L01 1135,501;L18 1177,389;L7 1209,387;~L9 1201,415;L10 1201,438;L15 1206,498;L11 1292,395;31A 962,547;31 1008,546;30B 1081,658;K3 1215,693"""),
(3100, 350, """18 331,276;L11A 234,398;L14 225,505;~21A 662,312;21B 678,309;21C 701,308;21D 720,299;21F 740,284;21E 760,276;24A 990,553;24B 958,578;24E 778,620;24D 812,618;24C 843,618;M01 464,408;M02 496,406;M06 533,417;M07 582,445;M20 591,487;M09 704,408;~M18 740,490;M19 690,486;M10 804,403;M11 823,389;M12 879,445;K4 218,659;29C 366,680;29DE 436,680;23N 1210,262;23O 1245,298;23V5 1168,453;23X 1126,510;23 1072,552"""),
(4100, 350, "63Q 470,125;65A 565,275;64J 506,372;23U 365,418")]}

# pasillo|número local;número local…   PA- = planta alta, k = kiosco en el centro del pasillo
_LISTA = """Dino|48C Visual Point;A9-1 Panamá Hats;48B City Moda;A10 M. Decameron;48C1 Jhonny Cotton;48D U.S Polo Association;48F King Sport;48G2 Van Heusen;A7 Cotton Candy;A9-1 As You;48HA1 Giorgio's;48H El Trapiche;48J Athen's;A6 Leonardo's;48E Joyería Sapir;A7 Eys;48K Melo Pet & Garden;A8 Oro Cash;1 Farmacia Super 99;PA-48B2 Tshirt Max;A2 Chocolatísimo;A9-2 Adore;O1 Brice;A5 Sysco Perfumery;48G1 Life Phone
Cebra|S3 Totto;Q2 Cat;Q2A Par2;Q2D Puma;47A Cueros Vélez;47B Seven Seven;47D Fashion Ten;Q2B Intima Secret;S1 Guayaberas;47G Estampa;PA-S1 Young Genious;Q1-A Nevada;PA-S3 Be Beautiful;PA-S4 Avon;PA-Q2D Ortobon;PA-47A Clínica de Ortodoncia de Panamá;S2 Mundo Celular;Q2C Tigo;47C Digital Phone;47E Canguro
León|A12 Expo Joyas;B19 Simons;B10A Joyería Gold Finger;PA-B11 Eval Joyeros;PA-B19 Visual Point;PA-3C Belum 925;A15 Cooesan;B1 Sneakers Store;B15 Tutti Bag;2A3B Mr Jones;PA-B15 Super Claw;B10B Animados;A10 Next Shoes;B7 Outdoors Adventure;A14 Tienda Total;A13 Colmoda;B14 Hello, Momo;2A3A Calvin Klein;PA-3A Caye Urbana;PA-B10 Eco Design;PA-B16 Nativo;PA-B20 Bupi Leathers;A11 Mambo Pan y Café;PA-B07 Buco Pollo;PA-B16 McDonald's;B10 Perfumería Miracle;B13 Fraiche;B17 Oro Gold Cosmetic;B20 Lurix;PA-3B Jh Salón;PA-B09 Eco Massage;PA-B13 Mr Lash;PA-B17 Solo Cejas;B9 Jonycell;B10 Twin Phone;B11 Stop Celular;B12 Feworite;B14 Tecno Life;B18 FCC Smart;PA-B12 Mi Cell Pty
Hipopótamo|P06 Optimax Visual Center;S15 Banistmo;41 Ben Betesh;43 Nike;43A All Bag;44A Calza Shoes;P01 Relojín;P04 Zaxy;44 Mumuso;45A Zara;45B Depede;3C Kenneth Cole;PA-45D Poppy's;S06 Pretelt Gourmet;S09 Nación Bistro;S10 Boulevard Albrook;S11 Leños y Carbón;S14 Slabon;S16 Tutto Fatto;P10 Gelarti;S04 Sasha;P03 Vine Vera;PA-S4 Avón;P07 ZAF;P08 El Lector;S05 Copy Red;P10 MID;50 Panafoto;49 Novey;48 Total Carbone;42 Mac;P02 Cell Tech;P05 Naftatech
Rinoceronte|D04 Coopeve;5 BBB Boots & Shoes;10 Bellini;D13 Payless Shoes;4B GoMarcas;7 Super Deportes;C9 Adidas;C03 Créditos Mundiales;D02 Todo a Dólar;PA-10 Tecnobyte Store;D10 Helios;D15 Sophie;D20 Bellagio Joyas;2A3A Calvin Klein Underwear;2A3B Mr. Jones;6 Rebaja Moda;8 DDP;C6 Tommy Jeans;D14 Hummer;D17 Elemento;PA-D19 Nation;PA-C8 Bonage;PA-09 LC Waikiki;4 Kids Republic;PA-D15A Carter's;PA-D18 Kakkoii;B20 Luryx;D16 Optica Sosa y Arango;D18 Optica López;D19 Optika Optical;PA-D17 Optical Dr. Lente;PA-D20A Only Nails;D21 Tabaco & Ron;D22 Western Union;PA-D11 Sono Shop
Elefante|N10 Panamá Roots and Culture;O08 Necty;N11 Intima Secret;N13 Carnaby;PA-E38 Music Planet;O14 Winner Sport;O13 Sku;PA-O13 Boltio;O10 New Era;O06 Ramguiflex Colchones;PA-N15 Gustavo Salazar;O11 EYS;O09 Pandora;N14 Surtijoyas;PA-E37 Victoria Pro S.;O02 Oh! Wao;N05 Up-date Shop;N08 Iconic;PA-N14 Dark Stage;N01 Old Navy;N07 Go Marcas;53 Friday's;O07 Fragance;O05 Opticentro Xpress;N09 Optiglass;PA-N13 Lezenge Sty Center;PA-O14 Mi Dentista;O03 Ntech;O01 Premier Universe;O12 Like New;52A Rodelag;N04 Xiaomi Mi Store;N06 Huawei;N15 Mobile Market;O04 Cotton Candy;PA-O15 St. Jacks;PA-O15 Lexuz Kids
Tigre|F15 Burbujas;32 Aurosport;31 Sportline World;F17 Sporting Shoes;H1 Calza Shoes;30 EverLast;11 Shoe Box;PA-31A Kicks;F19 +Flow;PA-F20A Guk;H7 Relojín;L6 Vicenza Joyeros;L6 Basilea;PA-L05 Jhonny Cotton;L1 Cueros Vélez;PA-31A Sportline Kids;H6 Mambo Pan y Café;H4 Gelarti;L3 Cinnabon;F20 Top Fitness;L5 Luryx;30A Metro Plus;PA-L01 Ladies Spa;12 El Contendor;L4 Mumuso;PA-L04 CLC Panamá;PA-F17 Sedería Don Chicho;PA-F18 Más Me Dan;PA-F19 Anime World;F18 Miniso;PA-L04 Okio Óptico;PA-L06 Chein Accesorios;PA-F20B Tecno One;F22 TopTechnology;H3 Más Móvil;F23 Cápsula Corp;H5 Dragon Cell
Canguro|PA-29C Banco General;PA-K3 Credicorp Bank;PA-L15 Caja de Ahorros;K1 Winners Sport;KE1 Athanasiou;54 Lumicentro;PA-29DE Muebles Jamar;L14 Levi's Store;L10 Kenneth Cole;29C Lacoste;29A Converse;L14 Columbia;30B City Moda;K2 Multyshop;29B Bath & Body Works;29DE Victoria's Secret;PA-K4 D'Lash Bar;K3 Factory Fashion;K6 Photura;L11 FCC Smart
Oso Panda|L18A Route 66;PA-18 Tactical Army;PA-L7 Bac Panamá;26B Banesco;18 Vans;L15 Sporting Shoes;17 OA Outdoor Aventure;16 Skechers;L8 Menta;L18 Tommy Hilfiger Kids;L16 Nautica;13 Calvin Klein;L11 Tommy Hilfiger;PA-L11 Biosalud Centro Médico;PA-L11A Clínica de Ortodoncia y Estética Dental;L17 My Party Place
Pingüino|M08 Lentemanía;PA-M01 Presta Panamá;PA-L9 Banesco;20A Mr. Jones;M01 Cases;M02 Renato Cueros;M06 Shoes Place;M12A Totto;19 Sporting Shoes;M28 Fire Combat;27D Adoc;M20 Fashion Sports;M20 New Balance;M7A Casiolandia;PA-21A Samantha Bisutería;27C Iber Joyas;PA-24B Platinum Joyeros;PA-24B Sigma Jewerly;21B Leonisa;25A Karl Lagerfeld;28A Rebaja Moda;M06 Antony Morato;M13 Adams;M19 Parfois;M20 Oscar de la Renta;M21 Psycho Bunny;M27 Ela;PA-M10 579;PA-M18 Joyce;M17 Paul;M07 All She Love;M07 Bamboo;M09 Brice;M14 Bayside Brush;PA-24A D'Uñas;PA-21C Diamond Hair;PA-21D Depilarte;PA-21E Body Building;PA-21F I Love Beauty;PA-24D Smile Experience;PA-24E Le Parfum;PA-M06 Alinearte;PA-21B Friking;PA-M02 Friki Box;20B Tecnicell;24B Movilcell;25B Play N Trade;27A Multimax;M11 Sky Land;PA-24A Technostore;PA-M07 E-Visión;PA-M09 Mobile Market
Delfín|M13B Helios;J20 Splendor;23V2 Mineral and Beads;23C Elegance;24A DG Joyeros;24A Simons;24A C.E. La Visión;J30 APC Experian;23Z Sophistic;J06 Vip Travel;23V1 Crocs;23T2 Running Balboa;J18 America Brands;23W Winner Sport;J28 Aurosport;J11 Fanatics;21A Hurley;21A Sport Fashion;M12 Muebles Modernos;J04 Worldtime;J05 Milano Joyas;M15A Invicta;23A Mega Fashion Ten;J23 Rebaja Moda;M13 Adams/Levi's;23X American Fashion;23PN Guess;J32 Estampa;J01 Desigual;PA-23 Aéropostale;PA-23X U.S Polo;PA-M10 579 Fashion Store;22D Serigraphy;PA-M12 Anime King;J07 Dr. Dress;J07 Entre Mares;23K Guayaberas;J21 Little Mic;J22 Mic;22F Fajitex;PA-23V5 Sacha Cosmetics;24C Gnc Live Well;24E Premier Salt Spa;I1 Ziora;I2 Beauty Bar by Soleil;J25 So Young;J35 Neo Saloni;PA-23N Kimmy Luxury;22C Diamond Tattoo Study;23C Pop Party;23D Happy Color;23G Hombre de la Mancha;J15 The Collector;J15 Panamá Culture and Roots;PA-23N Kioscos de Albrook;20C FCC Smart;20D Giga;20D Hanitech;J9 Phone Store Pty;J9 Technopolyz;J36 Celulares Panamá
Koala|63I Panamá Culture and Roots;65B Speedo;64H Kenneth Cole;65A Studio F;65O Lacoste;64N Rebaja Moda;63O Hadassah Glamour;63D Nativo;65L Luryx;65MN Deep Sea;PA-65A Smart Fit;56 Nación Sushi;57 Starbucks Coffee;63H Café Met
|k34 EYS Collection;k43 Cueros Vélez;k51 Bisutería Collection;k70 Bisutería Collection;k57 Mystic Planet;k64 SW Wallet;k78 H&R Cork;k79 All Bag;k20 Fitness Game;k2 I Touch Relief;kB05 I Touch Relief;k3 Hoteles Decameron;k7 Kiut;k19 Bitbase;k39 My Memory Block;k53 Stop Signs;kM7 Stop Signs;k58 Táctico;kK6 Táctico;k66 Cazu Streetwear;k72 Susaeta;k74 Zaf;kA03 Ar Carps;kA09 Greg Norman;kA11 DHL;kA22 Italtransfer;kA25 Auto Sky;kB01 Sea Pearl Ferry;kB04 Sillas de Masajes;kK1 Massage Express;kM8 Red Plus;k5 McDonald's;k62 Krispy Kreme;k9 Advanced Cell Shop;k86 Advanced Cell Shop;k13 Todo Celular One;k38 Más Móvil;k42 Tigo;k46 Quick Services;k59 Sonicel;k61 Cubitt;k62 Samsung;k69 Todo Celular;kK7 Todo Celular;k77 Sonicel Electronics;k88 Dr. Smartphone;kA14 Anker;kA19 Todo Celular Four;kA24 Smart Technology Solution;k11 Alana Accesorios;k15 Calle 5;k17 Silver Collections;k23 Jade Jewelry;k37 Silver Collection;kA10 Silver Collection;k40 Brihannas Collection;k55 Carlos Biagi;k56 Watch Me;k63 Joyería Gustavo Salazar;k84 Spazio Argento;kA17 Eternity Love;kL3 Zik Zok;kM2 Premier Salt Spa;kM4 Silver & Cute;k25 Panama Culture Inc;k85 T-Shirts Express;k87 Artesanías y Recuerdos;kA12 Lindo Panamá;k44 Tierra Santa Pty;k1 Di Fiori;k42 Di Fiori;k8 Perfumes Europeos;k9 Im Curly;k12 Alfa Care;k22 Fortoire;k29 Mundo Verde;k76 Mundo Verde;kA15 Mundo Verde;k26 Evalectric;k35 Perfumes Factory;k60 Perfumes Factory;k33 Food Health;k41 ReLife;k49 Brush's;k68 Acne Cosmetic;k71 Musk;kA08 Bloom Lab;kA16 Casa del Perfume;kA20 Sysco Perfums;kA27 Beauty Bar by Soleil Panamá;kK1 Medical Therapy;kK2 Foot Health;kL5 Santa Piel;kL7 La Esencia Internacional;kM2 Premier"""

NUMEROS = {}     # (piso, número) -> (x, y, seguro)
for _f, _bs in _BLOQUES.items():
    for _dx, _dy, _t in _bs:
        for _e in re.split(r'[;\n]+', _t):
            if _e.strip():
                _n, _p = _e.strip().rsplit(' ', 1); _x, _y = map(int, _p.split(',')); NUMEROS[_f, _n.lstrip('~')] = (_x + _dx, _y + _dy, _n[0] != '~')
LOCALES = []     # dict(name, zone, floor, unit, kiosk)
for _l in _LISTA.split('\n'):
    _z, _r = _l.split('|')
    for _e in _r.split(';'):
        _u, _n = _e.strip().split(' ', 1); _pa = _u.startswith('PA-'); _u = _u[3:] if _pa else _u
        LOCALES.append(dict(name=_n, zone=_z, floor=2 if _pa else 1, unit=_u, kiosk=_u[0] == 'k'))

# Baños, cajeros e información dibujados en el plano: tipo -> piso -> puntos
def _pts(dx, dy, *ps): return [(dx + x, dy + y) for x, y in ps]
SERVICIOS = {
    'wc': {1: _pts(250, 900, (344, 271), (332, 597), (1000, 716)) + _pts(1400, 1330, (347, 215), (684, 215)) + _pts(2450, 1280, (447, 436), (799, 383), (1067, 242), (1113, 86)) + _pts(3600, 1230, (158, 358), (796, 435)),
           2: _pts(780, 50, (200, 129), (1071, 700)) + _pts(2000, 350, (308, 338), (646, 340)) + _pts(3100, 350, (400, 466), (725, 450), (1125, 262), (1137, 136), (1198, 414)) + _pts(4100, 350, (633, 406))},
    'atm': {1: _pts(250, 900, (403, 121), (673, 716), (426, 783), (279, 838)) + _pts(1400, 1330, (651, 345), (911, 318), (1040, 380)) + _pts(3600, 1230, (441, 206), (825, 462), (143, 419), (1290, 568)),
            2: _pts(780, 50, (430, 341)) + _pts(2000, 350, (460, 258), (521, 258), (1208, 536), (1213, 618)) + _pts(3100, 350, (340, 376), (361, 490), (378, 615)) + _pts(4100, 350, (390, 484))},
    'info': {1: _pts(250, 900, (466, 726)) + _pts(2450, 1280, (993, 404))}}
_TIPOS = {'wc': 'Baños', 'atm': 'Cajero automático', 'info': 'Información'}
AFUERA = {'48', '49', '50', '52A', '53', '54', 'KE1', '56', '57'}     # edificios sueltos en el estacionamiento

# Mismos puntos en este plano y en las coordenadas que usa geometria.py: entradas y baños rotulados
_REF = {1: [((538, 1057), 'L', (290, 118)), ((340, 1540), 'L', (165, 430)), ((940, 1288), 'L', (553, 270)), ((724, 1885), 'L', (412, 655)), ((1621, 1452), 'L', (992, 382)), ((1899, 2119), 'L', (1172, 795)), ((2473, 1435), 'L', (1541, 368)),
            ((2670, 1984), 'L', (1668, 715)), ((3176, 2004), 'D', (402, 690)), ((3627, 1870), 'D', (683, 608)), ((4150, 1833), 'D', (1000, 590)), ((4878, 1895), 'D', (1444, 630))],
        2: [((980, 179), 'U', (145, 67)), ((2492, 584), 'U', (731, 225)), ((4733, 756), 'U', (1598, 291)), ((3825, 800), 'U', (1247, 308)), ((4225, 612), 'U', (1402, 235)), ((1932, 907), 'U', (513, 350)),
            ((2769, 930), 'U', (838, 358)), ((3906, 1038), 'U', (1278, 400)), ((5272, 1030), 'U', (1807, 396))]}

def convertidor(G):
    """Devuelve f(piso, x, y) -> metros, con la misma deformación que usan los pasillos."""
    base = dict(L=G._lc, D=G._rc, U=G._uc); M, err = {}, {}
    for f, r in _REF.items():
        A = np.array([[x, y, 1] for (x, y), _, _ in r], float); B = np.array([base[k](p) for _, k, p in r], float)
        M[f] = np.linalg.lstsq(A, B, rcond=None)[0]; err[f] = float(np.abs(A @ M[f] - B).max())
    def f(piso, x, y): return tuple(float(v) for v in G._TX((np.array([[x, y, 1]], float) @ M[piso]))[0])
    f.error = err; return f

def limpio(s):
    s = unicodedata.normalize('NFD', s.lower().replace('´', "'")); return re.sub(r'[^a-z0-9]+', '', ''.join(c for c in s if unicodedata.category(c) != 'Mn'))

# El directorio web y el plano a veces escriben distinto el mismo negocio: (nombre web, pasillo web o None) -> (nombre en el plano, número)
_IGUALES = {('BBB Shoes & Boots', None): ('BBB Boots & Shoes', '5'), ('APC Intelidat', None): ('APC Experian', 'J30'), ('Alberto Pons Guayaberas', None): ('Guayaberas', 'S1'), ('Clínica Especializada de la Visión', None): ('C.E. La Visión', '24A'),
    ('CLC Librería', None): ('CLC Panamá', 'L04'), ('Don Chicho', None): ('Sedería Don Chicho', 'F17'), ('Empeños Más Me Dan', None): ('Más Me Dan', 'F18'), ('EYS Collection', 'Elefante'): ('EYS', 'O11'), ('Jamar', None): ('Muebles Jamar', '29DE'),
    ('Joyería Basilea Orfebres', None): ('Basilea', 'L6'), ('Mac Store', None): ('Mac', '42'), ('Mi', None): ('Xiaomi Mi Store', 'N04'), ('Sacha', 'Delfín'): ('Sacha Cosmetics', '23V5'), ('U.S. Polo Assn.', 'Dino'): ('U.S Polo Association', '48D'), ('U.S. Polo Assn.', 'Delfín'): ('U.S Polo', '23X'),
    ('Vélez', 'Tigre'): ('Cueros Vélez', 'L1'), ('Vélez', 'Dino'): ('Cueros Vélez', '47A'), ('Vélez', 'Rinoceronte'): ('Cueros Vélez', 'k43'), ('Multivacaciones Decameron', None): ('Hoteles Decameron', 'k3'), ('Cell Shop', None): ('Advanced Cell Shop', 'k86'), ('Rodelag', None): ('Rodelag', '52A'), ('S3rigrafhy', None): ('Serigraphy', '22D')}
_DISTINTOS = {('Nation', 'Nativo'), ('Mi', 'Mic'), ('MW Movil', 'Más Móvil'), ('Sacha', 'Sasha'), ('Foot Health', 'Food Health')}

# Categoría de los locales que solo aparecen en el plano, por las secciones de su lista
_CATS = {'moda': "Young Genious|Colmoda|Caye Urbana|Nativo|Guayaberas|Depede|DDP|Hummer|Rebaja Moda|Oh! Wao|Iconic|Go Marcas|Dark Stage|Victoria Pro S.|Factory Fashion|Leonisa|Karl Lagerfeld|579|Joyce|Adams/Levi's|American Fashion|Estampa|Dr. Dress|Entre Mares|Hadassah Glamour|Cotton Candy|As You|Van Heusen|U.S Polo Association|Jhonny Cotton|Calvin Klein|Fashion Sports|Desigual|Sport Fashion|Hurley|Carnaby|Mr Jones|Animados|Cazu Streetwear|Cueros Vélez|Friki Box|Cápsula Corp|Anime World|T-Shirts Express|Adams|Aéropostale|Lacoste|Nation",
 'calzado': "Cat|Par2|BBB Boots & Shoes|Bellini|GoMarcas|Vans|Converse|Cases|Shoes Place|Adoc|Sporting Shoes|Vip Travel|Tutti Bag|Kicks|Sneakers Store|Next Shoes|Crocs", 'accesorios': "EYS Collection|Helios|Chein Accesorios|Elegance|SW Wallet|H&R Cork|Alana Accesorios|Bisutería Collection|Samantha Bisutería|Visual Point|Splendor|Bupi Leathers",
 'salud': "Opticentro Xpress|Eys|EYS|Okio Óptico|C.E. La Visión|Optical Dr. Lente|Ortobon|Gnc Live Well|Smile Experience|Alinearte|Medical Therapy|Foot Health|Food Health|Optiglass|Biosalud Centro Médico", 'joyeria': "Expo Joyas|Simons|Eval Joyeros|Belum 925|Bellagio Joyas|Pandora|Surtijoyas|Vicenza Joyeros|Basilea|Multyshop|Sigma Jewerly|DG Joyeros|Milano Joyas|Calle 5|Silver Collections|Silver Collection|Jade Jewelry|Eternity Love|Zik Zok|Silver & Cute|Joyería Gustavo Salazar|Platinum Joyeros",
 'belleza': "Beauty Bar by Soleil|Brice|Sysco Perfumery|Be Beautiful|Avon|Avón|Perfumería Miracle|Lurix|Jh Salón|Eco Massage|Mr Lash|Solo Cejas|Guk|All She Love|Bayside Brush|D'Uñas|Diamond Hair|Neo Saloni|So Young|Sacha Cosmetics|Kimmy Luxury|Fajitex|Di Fiori|Perfumes Europeos|Im Curly|Alfa Care|Fortoire|Mundo Verde|ReLife|Brush's|Acne Cosmetic|Musk|Bloom Lab|Casa del Perfume|Sysco Perfums|Beauty Bar by Soleil Panamá|Santa Piel|La Esencia Internacional|Zaf|Premier Salt Spa|Evalectric|Perfumes Factory|Sasha",
 'deportes': "Nike|New Era|Sku|Winner Sport|Winners Sport|Aurosport|Fanatics|America Brands|+Flow|Fitness Game|Speedo|Hombre de la Mancha", 'tecnologia': "Cubitt|Todo Celular Four|Jonycell|Twin Phone|Stop Celular|Feworite|Tecno Life|Mi Cell Pty|Mac|Cell Tech|Xiaomi Mi Store|Huawei|Mobile Market|Tecno One|Movilcell|Sky Land|Hanitech|Technopolyz|Celulares Panamá|Advanced Cell Shop|Todo Celular One|Tigo|Quick Services|Sonicel Electronics|Anker|Smart Technology Solution|Bitbase|Más Móvil",
 'hogar': "Eco Design|Muebles Jamar|Muebles Modernos|Total Carbone|Miniso", 'ninos': "Mic|Kids Republic|Lexuz Kids|Sportline Kids|Kiut", 'comida': "Nación Sushi|Pretelt Gourmet|Slabon|Tutto Fatto|Buco Pollo|McDonald's", 'cafe': "Krispy Kreme|Café Met", 'entretenimiento': "Super Claw|My Party Place", 'bancos': "Western Union|Banesco|Presta Panamá|Más Me Dan|Coopeve|Cooesan",
 'regalos': "Panamá Culture and Roots|Panamá Roots and Culture|Hello, Momo|Panama Culture Inc|Lindo Panamá|Tierra Santa Pty|Artesanías y Recuerdos|Stop Signs|Susaeta|Sedería Don Chicho|CLC Panamá|Pop Party", 'servicios': "M. Decameron|MID|Sono Shop|APC Experian|Diamond Tattoo Study|I Touch Relief|My Memory Block|Táctico|Ar Carps|Greg Norman|DHL|Italtransfer|Auto Sky|Sea Pearl Ferry|Sillas de Masajes|Massage Express|Red Plus|Kioscos de Albrook"}
CATS = {limpio(n): c for c, l in _CATS.items() for n in l.split('|')}

def servicios(G):
    """Baños, cajeros e información del plano, con el nombre del pasillo más cercano."""
    f = convertidor(G); res = []
    for tipo, pisos in SERVICIOS.items():
        for piso, ps in pisos.items():
            por = {}
            for p in ps:
                xy = f(piso, *p); c = min((c for c in G.ALBROOK['corridors'][piso] if c['zone']), key=lambda c: LineString(c['pts']).distance(Point(xy))); por.setdefault(c['zone'], []).append(xy)
            for z, l in por.items():
                l.sort(key=lambda q: -q[1])
                for i, xy in enumerate(l):
                    cual = ('', ' norte', ' centro' + (f' {i}' if len(l) > 3 else ''), ' sur')[0 if len(l) == 1 else 1 if i == 0 else 3 if i == len(l) - 1 else 2]
                    res.append((tipo, piso, f"{_TIPOS[tipo]} {z}{cual}" + (' (planta alta)' if piso == 2 else ''), xy, 2))
    return res

def cruza(dirs, G):
    """Asigna número y posición del plano a cada local del directorio web.
    Devuelve ({índice: (local del plano, (x, y), seguro)}, [locales que solo están en el plano])."""
    a_metros = convertidor(G); pas = {}
    for f, cs in G.ALBROOK['corridors'].items():
        for c in cs:
            if c['zone']: pas.setdefault(c['zone'], []).append(LineString(c['pts']))
    L = [dict(l, k=limpio(l['name']), xy=a_metros(l['floor'], *NUMEROS[l['floor'], l['unit']][:2]), seguro=NUMEROS[l['floor'], l['unit']][2]) for l in LOCALES]
    lejos = lambda z, xy: min(l.distance(Point(xy)) for l in pas[z]) if z in pas else 0
    usados, sal, cand = set(), {}, []
    for i, d in enumerate(dirs):
        q = _IGUALES.get((d['name'], d.get('zone'))) or _IGUALES.get((d['name'], None))
        if q:
            j = next((j for j, l in enumerate(L) if (l['name'], l['unit']) == q and j not in usados), None)
            if j is not None: sal[i] = j; usados.add(j)
    for i, d in enumerate(dirs):
        if i in sal or d.get('food') or d['level'] == 3: continue
        a = limpio(d['name'])
        for j, l in enumerate(L):
            if j in usados or (d['name'], l['name']) in _DISTINTOS: continue
            b = l['k']; r = 1.0 if a == b else .93 if min(len(a), len(b)) >= 5 and (a.startswith(b) or b.startswith(a)) else difflib.SequenceMatcher(None, a, b).ratio()
            if r < .8: continue
            m = 0 if d.get('zone') and d['zone'] == l['zone'] else lejos(d.get('zone'), l['xy'])
            if m > 48: continue                       # mismo nombre pero en otra punta del mall: es otra sucursal
            cand.append((r - m / 300 + (.05 if d['level'] == l['floor'] else 0) + (.08 if bool(d.get('kiosk')) == l['kiosk'] else 0), i, j))
    for _, i, j in sorted(cand, reverse=True):
        if i not in sal and j not in usados: sal[i] = j; usados.add(j)
    solo = []         # un local de esquina sale en la lista de dos pasillos: se deja una sola vez
    igual = lambda a, b: a in b or b in a or difflib.SequenceMatcher(None, a, b).ratio() > .8
    for j, l in enumerate(L):
        if j in usados: continue
        otros = [L[k] for k in usados] + solo
        if not any(o['floor'] == l['floor'] and o['unit'] == l['unit'] and igual(o['k'], l['k']) for o in otros): solo.append(l)
    return {i: (L[j], L[j]['xy'], L[j]['seguro']) for i, j in sal.items()}, solo

if __name__ == '__main__':
    import geometria as G
    print('números', len(NUMEROS), 'locales', len(LOCALES), 'desajuste máximo (unidades del plano)', convertidor(G).error)
    print('sin posición:', [l for l in LOCALES if (l['floor'], l['unit']) not in NUMEROS])
    import json; from pathlib import Path
    d = json.loads((Path(__file__).parent / 'fuentes' / 'directorio_albrook.json').read_text()); con, solo = cruza(d, G)
    print(f'{len(con)} de {len(d)} locales del directorio tienen número; {len(solo)} aparecen solo en el plano')
    print('solo plano, sin categoría:', [l['name'] for l in solo if limpio(l['name']) not in CATS]); print('directorio sin número:', [(x['name'], x['zone'], x['level']) for i, x in enumerate(d) if i not in con and not x['food']]); print('solo plano:', [(l['name'], l['zone'], l['unit']) for l in solo])
    a = {limpio(l['name']): l for l in solo}
    print('mismo nombre en los dos lados:', [(x['name'], x['zone'], x['level'], a[limpio(x['name'])]['zone'], a[limpio(x['name'])]['unit']) for i, x in enumerate(d) if i not in con and limpio(x['name']) in a])
