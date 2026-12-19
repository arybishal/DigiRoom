package com.digitalroom.app

// =====================================================================
// Nepal postal codes — complete embedded directory.
//
// NEW local-level codes: all 753 palikas (metropolitan / sub-metropolitan
// cities, municipalities, rural municipalities) in all 77 districts and
// 7 provinces. A new code is 5 digits: province (1) + district (2) +
// palika (2); a ward code adds the 2-digit ward number (Kathmandu ward 5
// = 3060805). Within each district the palika codes run sequentially
// 01..N in the order listed below, so each district seed stores the
// ordered palika names and the code is prefix + position.
//
// Sources (checked Dec 2026): the Department of Postal Services /
// General Post Office (gpo.gov.np) new local-level list as reproduced in
// full by NepaliPedia "Postal codes of Nepal: all 753 local units" and
// EduSanjal "Postal Code of Nepal 2026: Full List by Province & District"
// (both agree on district prefixes, palika order and counts; province
// totals 137+136+119+85+109+79+88 = 753), cross-checked for major cities
// against DocSample / NepalPostalCodes.com (which cite the same GPO list,
// retrieved Sep-Oct 2026).
//
// LEGACY codes: the pre-2025 district post-office (DPO) code for every
// district HQ, plus a few well-known town post-office codes. Sources:
// AmarNepal district-HQ finder (cross-checked, confidence-tagged) and the
// NepalDatabase legacy post-office table; conflicts resolved against
// SolutionsNepal / SajiloX (e.g. Dolakha 45500, Ramechhap 45400,
// Sindhupalchok 45300; Makwanpur DPO 44100 vs Hetauda town 44107;
// Sunsari DPO 56700). Nawalparasi East (Kawasoti) legacy is disputed
// (33000 vs 33016; 33016 is the Kawasoti post-office code in current
// listings) — 33016 is shown and the UI tells users to confirm legacy
// codes for split districts. Legacy codes are still asked for by many
// courier / bank / e-commerce forms, so both are shown.
// =====================================================================

/** One palika (local level) with its new code and, where verified, the
 *  legacy post-office code for the same place. [aliases] holds common
 *  alternative names (HQ town, old name, neighbourhood) for search. */
data class NepalPostal(
    val place: String,
    val district: String,
    val province: String,
    val newCode: String,
    val legacyCode: String,
    val aliases: String = ""
)

data class NepalProvince(val name: String, val code: String)

data class NepalDistrict(
    val province: String,
    val name: String,
    /** District headquarters town. */
    val hq: String,
    /** Legacy district post-office (HQ) code. */
    val legacyCode: String,
    /** First 3 digits of every new palika code in this district. */
    val prefix: String
)

val NEPAL_PROVINCES: List<NepalProvince> = listOf(
    NepalProvince("Koshi", "1"),
    NepalProvince("Madhesh", "2"),
    NepalProvince("Bagmati", "3"),
    NepalProvince("Gandaki", "4"),
    NepalProvince("Lumbini", "5"),
    NepalProvince("Karnali", "6"),
    NepalProvince("Sudurpashchim", "7")
)

fun nepalProvinces(): List<NepalProvince> = NEPAL_PROVINCES

/** Compact seed: ordered palika names, "|" separated. " RM" = Rural
 *  Municipality, trailing " M" = Municipality (expanded on build). */
private data class DistrictSeed(
    val province: String, val district: String, val hq: String,
    val legacyCode: String, val prefix: String, val areas: String
)

private val DISTRICT_SEEDS: List<DistrictSeed> = listOf(
    // ---- Koshi (1) — 14 districts, 137 palikas ----
    DistrictSeed("Koshi", "Taplejung", "Phungling", "57500", "101",
        "Phaktanglung RM|Mikwakhola RM|Meringden RM|Maiwakhola RM|Aathrai Tribeni RM|Phungling M|Pathibhara Yangwarak RM|Sirijangha RM|Sidingba RM"),
    DistrictSeed("Koshi", "Sankhuwasabha", "Khandbari", "56900", "102",
        "Bhotkhola RM|Makalu RM|Silichong RM|Chichila RM|Sabhapokhari RM|Khandbari M|Panchakhapan M|Chainpur M|Madi M|Dharmadevi M"),
    DistrictSeed("Koshi", "Solukhumbu", "Salleri", "56000", "103",
        "Khumbu Pasanglhamu RM|Mahakulung RM|Sotang RM|Mapya Dudhkoshi RM|Thulung Dudhkoshi RM|Nechasalyan RM|Solududhkunda M|Likhupike RM"),
    DistrictSeed("Koshi", "Okhaldhunga", "Siddhicharan", "56100", "104",
        "Chisankhugadhi RM|Siddhicharan M|Molung RM|Khijidemba RM|Likhu RM|Champadevi RM|Sunkoshi RM|Manebhanjyang RM"),
    DistrictSeed("Koshi", "Khotang", "Diktel", "56200", "105",
        "Kepilasagadhi RM|Ainselukhark RM|Rawa Besi RM|Halesi Tuwachung M|Diktel Rupakot Majhuwagadhi M|Sakela RM|Diprung Chuichumma RM|Khotehang RM|Jantedhunga RM|Barahapokhari RM"),
    DistrictSeed("Koshi", "Bhojpur", "Bhojpur", "57000", "106",
        "Shadananda M|Salpasilichho RM|Tyamkemaiyung RM|Bhojpur M|Arun RM|Pauwadungma RM|Ramprasad Rai RM|Hatuwagadhi RM|Aamchowk RM"),
    DistrictSeed("Koshi", "Dhankuta", "Dhankuta", "56800", "107",
        "Mahalaxmi M|Pakhribas M|Chhathar Jorpati RM|Dhankuta M|Shahidbhumi RM|Sangurigadhi RM|Chaubise RM"),
    DistrictSeed("Koshi", "Terhathum", "Myanglung", "57100", "108",
        "Aathrai RM|Phedap RM|Menchayam RM|Myanglung M|Laligurans M|Chhathar RM"),
    DistrictSeed("Koshi", "Panchthar", "Phidim", "57400", "109",
        "Yangwarak RM|Hilihang RM|Falelung RM|Phidim M|Falgunanda RM|Kummayak RM|Tumbewa RM|Miklajung RM"),
    DistrictSeed("Koshi", "Ilam", "Ilam", "57300", "110",
        "Maijogmai RM|Sandakpur RM|Ilam M|Deumai M|Fakphokthum RM|Mangsebung RM|Chulachuli RM|Mai M|Suryodaya M|Rong RM"),
    DistrictSeed("Koshi", "Jhapa", "Bhadrapur", "57200", "111",
        "Mechinagar M|Buddhashanti RM|Arjundhara M|Kankai M|Shivasataxi M|Kamal RM|Damak M|Gauradhaha M|Gauriganj RM|Jhapa RM|Barhadashi RM|Birtamod M|Haldibari RM|Bhadrapur M|Kachankawal RM"),
    DistrictSeed("Koshi", "Morang", "Biratnagar", "56600", "112",
        "Miklajung RM|Letang M|Kerabari RM|Sundarharaicha M|Belbari M|Kanepokhari RM|Pathari Shanishchare M|Urlabari M|Ratuwamai M|Sunwarshi M|Rangeli M|Gramthan RM|Budhiganga RM|Biratnagar Metropolitan City|Katahari RM|Dhanpalthan RM|Jahada RM"),
    DistrictSeed("Koshi", "Sunsari", "Inaruwa", "56700", "113",
        "Dharan Sub-Metropolitan City|Barahakshetra M|Koshi RM|Bhokraha Narsingh RM|Ramdhuni M|Itahari Sub-Metropolitan City|Duhabi M|Gadhi RM|Inaruwa M|Harinagara RM|Dewanganj RM|Barju RM"),
    DistrictSeed("Koshi", "Udayapur", "Gaighat", "56300", "114",
        "Belaka M|Chaudandigadhi M|Triyuga M|Rautamai RM|Limchungbung RM|Tapli RM|Katari M|Udayapurgadhi RM"),
    // ---- Madhesh (2) — 8 districts, 136 palikas ----
    DistrictSeed("Madhesh", "Saptari", "Rajbiraj", "56400", "201",
        "Saptakoshi M|Kanchanrup M|Agnisair Krishna Savaran RM|Rupani RM|Shambhunath M|Khadak M|Surunga M|Balan Bihul RM|Bode Barsain M|Dakneshwori M|Rajgadh RM|Bishnupur RM|Rajbiraj M|Mahadeva RM|Tirahut RM|Hanumannagar Kankalini M|Tilathi Koiladi RM|Chhinnamasta RM"),
    DistrictSeed("Madhesh", "Siraha", "Siraha", "56500", "202",
        "Lahan M|Dhangadhimai M|Golbazar M|Mirchaiya M|Karjanha M|Kalyanpur M|Naraha RM|Bishnupur RM|Arnama RM|Sukhipur M|Laxmipur Patari RM|Sakhuwanankarkatti RM|Bhagawanpur RM|Nawarajpur RM|Bariyarpatti RM|Aurahi RM|Siraha M"),
    DistrictSeed("Madhesh", "Dhanusha", "Janakpur", "45600", "203",
        "Ganeshman Charnath M|Dhanusadham M|Mithila M|Bateshwor RM|Chhireshwornath M|Lakshminiya RM|Mithila Bihari M|Hansapur M|Sabaila M|Sahidnagar M|Kamala M|Janaknandani RM|Bideha M|Aaurahi RM|Janakpur Sub-Metropolitan City|Dhanauji RM|Nagarain M|Mukhiyapatti Musarmiya RM"),
    DistrictSeed("Madhesh", "Mahottari", "Jaleshwar", "45700", "204",
        "Bardibas M|Gaushala M|Sonama RM|Aurahi M|Bhangaha M|Loharpatti M|Balwa M|Ramgopalpur M|Samsi RM|Manra Siswa M|Ekdanra RM|Mahottari RM|Pipra RM|Matihani M|Jaleswor M"),
    DistrictSeed("Madhesh", "Sarlahi", "Malangwa", "45800", "205",
        "Lalbandi M|Hariwan M|Bagmati M|Barahathawa M|Haripur M|Ishworpur M|Haripurwa M|Parsa RM|Bramhapuri RM|Chandranagar RM|Kabilasi M|Chakraghatta RM|Basbariya RM|Dhankaul RM|Ramnagar RM|Balara M|Godaita M|Bishnu RM|Kaudena RM|Malangawa M"),
    DistrictSeed("Madhesh", "Rautahat", "Gaur", "44500", "206",
        "Chandrapur M|Gujara M|Phatuwa Bijayapur M|Katahariya M|Brindaban M|Gadhimai M|Madhav Narayan M|Garuda M|Dewahhi Gonahi M|Maulapur M|Baudhimai M|Paroha M|Rajpur M|Yemunamai RM|Durga Bhagwati RM|Rajdevi M|Gaur M|Ishanath M"),
    DistrictSeed("Madhesh", "Bara", "Kalaiya", "44400", "207",
        "Nijgadh M|Kolhabi M|Jitpur Simara Sub-Metropolitan City|Parwanipur RM|Prasauni RM|Bishrampur RM|Pheta RM|Kalaiya Sub-Metropolitan City|Karaiyamai RM|Baragadhi RM|Adarshkotwal RM|Simraungadh M|Pacharauta M|Mahagadhimai M|Devtal RM|Suwarna RM"),
    DistrictSeed("Madhesh", "Parsa", "Birgunj", "44300", "208",
        "Thori RM|Jirabhawani RM|Jagarnathpur RM|Paterwasugauli RM|Sakhuwa Prasauni RM|Parsagadhi M|Birgunj Metropolitan City|Bahudaramai M|Pokhariya M|Kalikamai RM|Dhobini RM|Chhipaharmai RM|Pakahamainpur RM|Bindabasini RM"),
    // ---- Bagmati (3) — 13 districts, 119 palikas ----
    DistrictSeed("Bagmati", "Dolakha", "Charikot", "45500", "301",
        "Gaurishankar RM|Bigu RM|Kalinchok RM|Baiteshwor RM|Jiri M|Tamakoshi RM|Melung RM|Sailung RM|Bhimeshwor M"),
    DistrictSeed("Bagmati", "Sindhupalchok", "Chautara", "45300", "302",
        "Bhotekoshi RM|Jugal RM|Panchpokhari Thangpal RM|Helambu RM|Melamchi M|Indrawati RM|Chautara Sangachokgadhi M|Balefi RM|Barhabise M|Tripurasundari RM|Lisangkhu Pakhar RM|Sunkoshi RM"),
    DistrictSeed("Bagmati", "Rasuwa", "Dhunche", "45000", "303",
        "Gosaikunda RM|Aamachhodingmo RM|Uttargaya RM|Kalika RM|Naukunda RM"),
    DistrictSeed("Bagmati", "Dhading", "Dhading Besi", "45100", "304",
        "Rubi Valley RM|Khaniyabash RM|Gangajamuna RM|Tripura Sundari RM|Netrawati RM|Nilakantha M|Jwalamukhi RM|Siddhalek RM|Benighat Rorang RM|Gajuri RM|Galchi RM|Thakre RM|Dhunibesi M"),
    DistrictSeed("Bagmati", "Nuwakot", "Bidur", "44900", "305",
        "Dupcheshwar RM|Tadi RM|Suryagadhi RM|Bidur M|Kispang RM|Myagang RM|Tarkeshwar RM|Belkotgadhi M|Likhu RM|Panchakanya RM|Shivapuri RM|Kakani RM"),
    DistrictSeed("Bagmati", "Kathmandu", "Kathmandu", "44600", "306",
        "Shankharapur M|Kageshwori Manahora M|Gokarneshwor M|Budhanilakantha M|Tokha M|Tarakeshwor M|Nagarjun M|Kathmandu Metropolitan City|Kirtipur M|Chandragiri M|Dakshinkali M"),
    DistrictSeed("Bagmati", "Bhaktapur", "Bhaktapur", "44800", "307",
        "Changunarayan M|Bhaktapur M|Madhyapur Thimi M|Suryabinayak M"),
    DistrictSeed("Bagmati", "Lalitpur", "Lalitpur (Patan)", "44700", "308",
        "Mahalaxmi M|Lalitpur Metropolitan City|Godawari M|Konjyosom RM|Mahankal RM|Bagmati RM"),
    DistrictSeed("Bagmati", "Kavrepalanchok", "Dhulikhel", "45200", "309",
        "Chaurideurali RM|Bhumlu RM|Mandandeupur M|Banepa M|Dhulikhel M|Panchkhal M|Temal RM|Namobuddha M|Panauti M|Bethanchowk RM|Roshi RM|Mahabharat RM|Khanikhola RM"),
    DistrictSeed("Bagmati", "Ramechhap", "Manthali", "45400", "310",
        "Umakunda RM|Gokulganga RM|Likhu Tamakoshi RM|Ramechhap M|Manthali M|Khadadevi RM|Doramba Shailung RM|Sunapati RM"),
    DistrictSeed("Bagmati", "Sindhuli", "Sindhulimadhi", "45900", "311",
        "Dudhouli M|Phikkal RM|Tinpatan RM|Golanjor RM|Kamalamai M|Sunkoshi RM|Ghanglekh RM|Marin RM|Hariharpurgadhi RM"),
    DistrictSeed("Bagmati", "Makwanpur", "Hetauda", "44100", "312",
        "Indrasarowar RM|Thaha M|Kailash RM|Raksirang RM|Manahari RM|Hetauda Sub-Metropolitan City|Bhimphedi RM|Makawanpurgadhi RM|Bakaiya RM|Bagmati RM"),
    DistrictSeed("Bagmati", "Chitwan", "Bharatpur", "44200", "313",
        "Rapti M|Kalika M|Ichchhyakamana RM|Bharatpur Metropolitan City|Ratnanagar M|Khairahani M|Madi M"),
    // ---- Gandaki (4) — 11 districts, 85 palikas ----
    DistrictSeed("Gandaki", "Gorkha", "Gorkha", "34000", "401",
        "Chum Nubri RM|Ajirkot RM|Barpak Sulikot RM|Dharche RM|Aarughat RM|Bhimsen Thapa RM|Siranchok RM|Palungtar M|Gorkha M|Sahid Lakhan RM|Gandaki RM"),
    DistrictSeed("Gandaki", "Manang", "Chame", "33500", "402",
        "Narpa Bhumi RM|Manang Ngisyang RM|Chame RM|Nashong RM"),
    DistrictSeed("Gandaki", "Mustang", "Jomsom", "33100", "403",
        "Lo-Ghekar Damodarkunda RM|Gharapjhong RM|Barhagaun Muktikhsetra RM|Lomanthang RM|Thasang RM"),
    DistrictSeed("Gandaki", "Myagdi", "Beni", "33200", "404",
        "Annapurna RM|Raghuganga RM|Dhaulagiri RM|Malika RM|Mangala RM|Beni M"),
    DistrictSeed("Gandaki", "Kaski", "Pokhara", "33700", "405",
        "Madi RM|Machhapuchchhre RM|Annapurna RM|Pokhara Metropolitan City|Rupa RM"),
    DistrictSeed("Gandaki", "Lamjung", "Besisahar", "33600", "406",
        "Dordi RM|Marsyangdi RM|Kwholasothar RM|Madhyanepal M|Besishahar M|Sundarbazar M|Rainas M|Dudhpokhari RM"),
    DistrictSeed("Gandaki", "Tanahun", "Damauli", "33900", "407",
        "Bhanu M|Byas M|Myagde RM|Shuklagandaki M|Bhimad M|Ghiring RM|Rhishing RM|Devghat RM|Bandipur RM|Anbukhaireni RM"),
    DistrictSeed("Gandaki", "Nawalparasi East", "Kawasoti", "33016", "408",
        "Gaindakot M|Bulingtar RM|Bungdikali RM|Hupsekot RM|Devchuli M|Kawasoti M|Madhyabindu M|Binayee Tribeni RM"),
    DistrictSeed("Gandaki", "Syangja", "Putalibazar", "33800", "409",
        "Putalibazar M|Phedikhola RM|Aandhikhola RM|Arjunchaupari RM|Bhirkot M|Biruwa RM|Harinas RM|Chapakot M|Waling M|Galyang M|Kaligandagi RM"),
    DistrictSeed("Gandaki", "Parbat", "Kusma", "33400", "410",
        "Modi RM|Jaljala RM|Kushma M|Phalebas M|Mahashila RM|Bihadi RM|Painyu RM"),
    DistrictSeed("Gandaki", "Baglung", "Baglung", "33300", "411",
        "Baglung M|Kanthekhola RM|Tara Khola RM|Taman Khola RM|Dhorpatan M|Nisikhola RM|Badigad RM|Galkot M|Bareng RM|Jaimuni M"),
    // ---- Lumbini (5) — 12 districts, 109 palikas ----
    DistrictSeed("Lumbini", "Rukum East", "Rukumkot", "22002", "501",
        "Putha Uttarganga RM|Sisne RM|Bhume RM"),
    DistrictSeed("Lumbini", "Rolpa", "Liwang", "22100", "502",
        "Sunchhahari RM|Thawang RM|Pariwartan RM|Gangadev RM|Madi RM|Tribeni RM|Rolpa M|Runtigadi RM|Sunil Smriti RM|Lungri RM"),
    DistrictSeed("Lumbini", "Pyuthan", "Khalanga", "22300", "503",
        "Gaumukhi RM|Naubahini RM|Jhimruk RM|Pyuthan M|Sworgadwary M|Mandavi RM|Mallarani RM|Ayirabati RM|Sarumarani RM"),
    DistrictSeed("Lumbini", "Gulmi", "Tamghas", "32600", "504",
        "Kaligandaki RM|Satyawati RM|Chandrakot RM|Musikot M|Isma RM|Malika RM|Madane RM|Dhurkot RM|Resunga M|Gulmidarbar RM|Chatrakot RM|Rurukshetra RM"),
    DistrictSeed("Lumbini", "Arghakhanchi", "Sandhikharka", "32700", "505",
        "Chhatradev RM|Malarani RM|Bhumekasthan M|Sandhikharka M|Panini RM|Sitganga M"),
    DistrictSeed("Lumbini", "Palpa", "Tansen", "32500", "506",
        "Rampur M|Purbakhola RM|Rambha RM|Bagnaskali RM|Tansen M|Ribdikot RM|Rainadevi Chhahara RM|Tinau RM|Mathagadhi RM|Nisdi RM"),
    DistrictSeed("Lumbini", "Nawalparasi West", "Parasi", "33000", "507",
        "Bardaghat M|Sunwal M|Ramgram M|Palhi Nandan RM|Sarawal RM|Pratappur RM|Susta RM"),
    DistrictSeed("Lumbini", "Rupandehi", "Siddharthanagar", "32900", "508",
        "Devdaha M|Butwal Sub-Metropolitan City|Sainamaina M|Kanchan RM|Gaidahawa RM|Suddhodhan RM|Siyari RM|Tillotama M|Omsatiya RM|Rohini RM|Siddharthanagar M|Mayadevi RM|Lumbini Sanskritik M|Kotahimai RM|Sammarimai RM|Marchawari RM"),
    DistrictSeed("Lumbini", "Kapilvastu", "Taulihawa", "32800", "509",
        "Banganga M|Buddhabhumi M|Shivaraj M|Bijayanagar RM|Krishnanagar M|Maharajgunj M|Kapilbastu M|Yashodhara RM|Mayadevi RM|Suddhodhan RM"),
    DistrictSeed("Lumbini", "Dang", "Ghorahi", "22400", "510",
        "Banglachuli RM|Ghorahi Sub-Metropolitan City|Tulsipur Sub-Metropolitan City|Shantinagar RM|Babai RM|Dangisharan RM|Lamahi M|Rapti RM|Gadhawa RM|Rajpur RM"),
    DistrictSeed("Lumbini", "Banke", "Nepalgunj", "21900", "511",
        "Rapti Sonari RM|Kohalpur M|Baijanath RM|Khajura RM|Janaki RM|Nepalgunj Sub-Metropolitan City|Duduwa RM|Narainapur RM"),
    DistrictSeed("Lumbini", "Bardiya", "Gulariya", "21800", "512",
        "Bansagadhi M|Barbardiya M|Thakurbaba M|Geruwa RM|Rajapur M|Madhuwan M|Gulariya M|Badhaiyatal RM"),
    // ---- Karnali (6) — 10 districts, 79 palikas ----
    DistrictSeed("Karnali", "Dolpa", "Dunai", "21400", "601",
        "Dolpo Buddha RM|Shey Phoksundo RM|Jagadulla RM|Mudkechula RM|Tripurasundari M|Thuli Bheri M|Kaike RM|Chharka Tangsong RM"),
    DistrictSeed("Karnali", "Mugu", "Gamgadhi", "21100", "602",
        "Mugum Karmarong RM|Chhayanath Rara M|Soru RM|Khatyad RM"),
    DistrictSeed("Karnali", "Humla", "Simikot", "21000", "603",
        "Chankheli RM|Kharpunath RM|Simkot RM|Namkha RM|Sarkegad RM|Adanchuli RM|Tanjakot RM"),
    DistrictSeed("Karnali", "Jumla", "Khalanga", "21200", "604",
        "Patrasi RM|Kanakasundari RM|Sinja RM|Chandannath M|Guthichaur RM|Tatopani RM|Tila RM|Hima RM"),
    DistrictSeed("Karnali", "Kalikot", "Manma", "21300", "605",
        "Palata RM|Pachaljharana RM|Raskot M|Sanni Tribeni RM|Naraharinath RM|Khandachakra M|Tilagufa M|Mahawai RM|Kalika RM"),
    DistrictSeed("Karnali", "Dailekh", "Narayan", "21600", "606",
        "Naumule RM|Mahabu RM|Bhairabi RM|Thantikandh RM|Aathabis M|Chamunda Bindrasaini M|Dullu M|Narayan M|Bhagawatimai RM|Dungeshwor RM|Gurans RM"),
    DistrictSeed("Karnali", "Jajarkot", "Khalanga", "21500", "607",
        "Barekot RM|Kuse RM|Junichande RM|Chhedagad M|Shiwalaya RM|Bheri M|Nalgad M"),
    DistrictSeed("Karnali", "Rukum West", "Musikot", "22000", "608",
        "Aathbiskot M|Sani Bheri RM|Banfikot RM|Musikot M|Tribeni RM|Chaurjahari M"),
    DistrictSeed("Karnali", "Salyan", "Khalanga", "22200", "609",
        "Darma RM|Kumakh RM|Bangad Kupinde M|Siddha Kumakh RM|Bagchaur M|Chhatreshwori RM|Sharada M|Kalimati RM|Tribeni RM|Kapurkot RM"),
    DistrictSeed("Karnali", "Surkhet", "Birendranagar", "21700", "610",
        "Simta RM|Chingad RM|Lekbeshi M|Gurbhakot M|Bheriganga M|Birendranagar M|Barahtal RM|Panchpuri M|Chaukune RM"),
    // ---- Sudurpashchim (7) — 9 districts, 88 palikas ----
    DistrictSeed("Sudurpashchim", "Bajura", "Martadi", "10600", "701",
        "Himali RM|Gaumul RM|Budhinanda M|Swami Kartik RM|Jagannath RM|Badimalika M|Khaptad Chhededaha RM|Budhiganga M|Tribeni M"),
    DistrictSeed("Sudurpashchim", "Bajhang", "Chainpur", "10500", "702",
        "Saipal RM|Bungal M|Surma RM|Talkot RM|Masta RM|Jayaprithvi M|Chabispathivera RM|Durgathali RM|Kedarseu RM|Bithadchir RM|Thalara RM|Khaptadchhanna RM"),
    DistrictSeed("Sudurpashchim", "Darchula", "Khalanga", "10100", "703",
        "Byas RM|Dunhu RM|Mahakali M|Naugad RM|Apihimal RM|Marma RM|Shailyashikhar M|Malikaarjun RM|Lekam RM"),
    DistrictSeed("Sudurpashchim", "Baitadi", "Khalanga", "10200", "704",
        "Dilasaini RM|Dogadakedar RM|Purchaudi M|Surnaya RM|Dasharathchanda M|Pancheshwar RM|Shivanath RM|Melauli M|Patan M|Sigas RM"),
    DistrictSeed("Sudurpashchim", "Dadeldhura", "Dadeldhura", "10300", "705",
        "Nawadurga RM|Amargadhi M|Ajaymeru RM|Bhageshwar RM|Parashuram M|Alital RM|Ganayapdhura RM"),
    DistrictSeed("Sudurpashchim", "Doti", "Dipayal", "10800", "706",
        "Purbichauki RM|Sayal RM|Adharsha RM|Shikhar M|Dipayal Silgadi M|K I Singh RM|Bogtan Phudsil RM|Badikedar RM|Jorayal RM"),
    DistrictSeed("Sudurpashchim", "Achham", "Mangalsen", "10700", "707",
        "Panchadewal Binayak M|Ramaroshan RM|Mellekh RM|Sanphebagar M|Chaurpati RM|Mangalsen M|Bannigadhi Jayagadh RM|Kamalbazar M|Dhakari RM|Turmakhad RM"),
    DistrictSeed("Sudurpashchim", "Kailali", "Dhangadhi", "10900", "708",
        "Mohanyal RM|Chure RM|Godawari M|Gauriganga M|Ghodaghodi M|Bardagoriya RM|Lamkichuha M|Janaki RM|Joshipur RM|Tikapur M|Bhajani M|Kailari RM|Dhangadhi Sub-Metropolitan City"),
    DistrictSeed("Sudurpashchim", "Kanchanpur", "Mahendranagar", "10400", "709",
        "Krishnapur M|Shuklaphanta M|Bedkot M|Bhimdatta M|Dodhara Chandani M|Laljhadi RM|Punarbas M|Belauri M|Beldandi RM")
)

/** Verified legacy post-office code for a specific palika, by new code.
 *  (District HQ codes live on [NepalDistrict.legacyCode]; these are the
 *  town codes people still type on forms, e.g. Hetauda 44107.) */
private val LEGACY_BY_NEW_CODE: Map<String, String> = mapOf(
    "30608" to "44600", // Kathmandu Metropolitan City (GPO)
    "30601" to "44601", // Shankharapur (Sankhu)
    "30609" to "44618", // Kirtipur
    "30802" to "44700", // Lalitpur (Patan)
    "30702" to "44800", // Bhaktapur
    "30905" to "45200", // Dhulikhel
    "31304" to "44200", // Bharatpur
    "31305" to "44204", // Ratnanagar
    "31206" to "44107", // Hetauda town (Makwanpur DPO is 44100)
    "40504" to "33700", // Pokhara
    "40806" to "33016", // Kawasoti
    "11214" to "56600", // Biratnagar
    "11301" to "56700", // Dharan (Sunsari DPO code)
    "11306" to "56705", // Itahari
    "11107" to "57217", // Damak (Jhapa DPO Bhadrapur is 57200)
    "11112" to "57204", // Birtamod
    "11003" to "57300", // Ilam
    "10505" to "56200", // Diktel
    "20315" to "45600", // Janakpur
    "20708" to "44400", // Kalaiya
    "20807" to "44300", // Birgunj
    "50802" to "32907", // Butwal
    "50811" to "32900", // Siddharthanagar (Bhairahawa)
    "51106" to "21900", // Nepalgunj
    "51002" to "22400", // Ghorahi
    "50605" to "32500", // Tansen
    "61006" to "21700", // Birendranagar
    "70813" to "10900", // Dhangadhi
    "70904" to "10400"  // Bhimdatta (Mahendranagar)
)

/** Search aliases by new code: HQ towns, old names, neighbourhoods and
 *  common spelling variants. */
private val ALIASES_BY_NEW_CODE: Map<String, String> = mapOf(
    "10106" to "Taplejung",
    "10307" to "Salleri",
    "10402" to "Okhaldhunga",
    "10505" to "Diktel",
    "11003" to "Illam",
    "11403" to "Gaighat",
    "20315" to "Janakpurdham",
    "20415" to "Jaleshwar",
    "20520" to "Malangwa",
    "30109" to "Charikot",
    "30207" to "Chautara",
    "30301" to "Dhunche",
    "30406" to "Dhading Besi Dhadingbesi",
    "30608" to "Chabahil Bouddha Boudha Bansbari Maharajgunj",
    "30601" to "Sankhu",
    "30802" to "Patan",
    "31105" to "Sindhulimadhi",
    "31304" to "Narayangadh Narayangarh",
    "40109" to "Gorkha Bazar",
    "40302" to "Jomsom",
    "40605" to "Besisahar",
    "40702" to "Damauli",
    "40801" to "Gaidakot",
    "40806" to "Nawalpur",
    "41003" to "Kusma",
    "50102" to "Rukumkot",
    "50207" to "Liwang",
    "50308" to "Airawati",
    "50409" to "Tamghas",
    "50703" to "Parasi",
    "50811" to "Bhairahawa",
    "50907" to "Taulihawa Kapilvastu",
    "60106" to "Dunai",
    "60202" to "Gamgadhi",
    "60303" to "Simikot",
    "60404" to "Jumla Khalanga",
    "60506" to "Manma",
    "60608" to "Dailekh",
    "60706" to "Jajarkot Khalanga",
    "60907" to "Salyan Khalanga",
    "70106" to "Martadi",
    "70206" to "Chainpur",
    "70303" to "Darchula Khalanga",
    "70405" to "Baitadi Khalanga Dasharathchand",
    "70502" to "Dadeldhura",
    "70605" to "Dipayal Silgadhi",
    "70904" to "Mahendranagar"
)

private fun expandAreaName(raw: String): String = when {
    raw.endsWith(" RM") -> raw.dropLast(3) + " Rural Municipality"
    raw.endsWith(" M") -> raw.dropLast(2) + " Municipality"
    else -> raw
}

val NEPAL_DISTRICTS: List<NepalDistrict> = DISTRICT_SEEDS.map {
    NepalDistrict(it.province, it.district, it.hq, it.legacyCode, it.prefix)
}

/** All 753 palikas with new local-level codes. */
val NEPAL_POSTAL: List<NepalPostal> = DISTRICT_SEEDS.flatMap { seed ->
    seed.areas.split("|").mapIndexed { index, raw ->
        val code = seed.prefix + (index + 1).toString().padStart(2, '0')
        NepalPostal(
            place = expandAreaName(raw.trim()),
            district = seed.district,
            province = seed.province,
            newCode = code,
            legacyCode = LEGACY_BY_NEW_CODE[code] ?: "",
            aliases = ALIASES_BY_NEW_CODE[code] ?: ""
        )
    }
}

/** Districts of a province (all 77 when [province] is null/blank). */
fun nepalDistricts(province: String? = null): List<NepalDistrict> =
    if (province.isNullOrBlank()) NEPAL_DISTRICTS
    else NEPAL_DISTRICTS.filter { it.province.equals(province, ignoreCase = true) }

/** Palikas of one district, in new-code order. */
fun nepalAreas(province: String, district: String): List<NepalPostal> =
    NEPAL_POSTAL.filter {
        it.province.equals(province, ignoreCase = true) &&
            it.district.equals(district, ignoreCase = true)
    }

fun nepalDistrict(province: String, district: String): NepalDistrict? =
    NEPAL_DISTRICTS.firstOrNull {
        it.province.equals(province, ignoreCase = true) &&
            it.name.equals(district, ignoreCase = true)
    }

/**
 * Search palikas by place, alias/HQ town, district, province, new code
 * (exact or prefix, incl. 7-digit ward codes) or legacy code (palika
 * town code or district HQ code). Blank query returns all 753.
 * Best matches first: exact code, then place-name matches.
 */
fun searchNepalPostal(query: String): List<NepalPostal> {
    val q = query.trim()
    if (q.isBlank()) return NEPAL_POSTAL
    val districtLegacy = NEPAL_DISTRICTS
        .filter { it.legacyCode == q }
        .map { it.province + "|" + it.name }
        .toSet()
    fun score(p: NepalPostal): Int = when {
        p.newCode == q || p.legacyCode == q -> 0
        q.length == 7 && q.all { it.isDigit() } && q.startsWith(p.newCode) -> 1
        p.place.substringBefore(" ").equals(q, ignoreCase = true) -> 2
        p.place.startsWith(q, ignoreCase = true) -> 3
        p.aliases.split(" ").any { it.equals(q, ignoreCase = true) } -> 4
        p.place.contains(q, ignoreCase = true) -> 5
        p.aliases.contains(q, ignoreCase = true) -> 6
        p.newCode.startsWith(q) || (p.legacyCode.isNotEmpty() && p.legacyCode.startsWith(q)) -> 7
        p.district.contains(q, ignoreCase = true) -> 8
        (p.province + "|" + p.district) in districtLegacy -> 9
        p.province.contains(q, ignoreCase = true) -> 10
        else -> -1
    }
    return NEPAL_POSTAL
        .map { it to score(it) }
        .filter { it.second >= 0 }
        .sortedWith(compareBy({ it.second }, { it.first.newCode }))
        .map { it.first }
}
