package com.digitalroom.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// =====================================================================
// v0.9.2 in-app language (Workspace -> Language). English is the default.
// The main UI (bottom nav, Home, Create/All Tools, Calendar, Assets,
// Workspace/Settings headings, tool-category display names and common
// buttons) is translated through this string table and applies instantly
// by recomposition — no restart, no Android locale/resource switch.
// Tool content itself stays in English for now (said honestly in the
// Language setting). Category KEYS (TOOL_CATEGORIES / ToolDef.category)
// never change; only their display names are translated, so favourites,
// grouping and saved data are unaffected. Arabic, Urdu and Persian also
// flip the whole layout to RTL (LocalLayoutDirection in DigitalRoomApp).
// The choice persists in AppData.languageCode (Store + backup JSON).
// =====================================================================

data class AppLanguage(
    val code: String, val englishName: String, val nativeName: String,
    val rtl: Boolean
)

/** The 20 supported languages, in picker order. English first/default. */
val APP_LANGUAGES: List<AppLanguage> = listOf(
    AppLanguage("en", "English", "English", false),
    AppLanguage("ne", "Nepali", "नेपाली", false),
    AppLanguage("hi", "Hindi", "हिन्दी", false),
    AppLanguage("bn", "Bengali", "বাংলা", false),
    AppLanguage("ar", "Arabic", "العربية", true),
    AppLanguage("es", "Spanish", "Español", false),
    AppLanguage("fr", "French", "Français", false),
    AppLanguage("pt", "Portuguese", "Português", false),
    AppLanguage("ru", "Russian", "Русский", false),
    AppLanguage("zh-CN", "Chinese (Simplified)", "简体中文", false),
    AppLanguage("ja", "Japanese", "日本語", false),
    AppLanguage("ko", "Korean", "한국어", false),
    AppLanguage("de", "German", "Deutsch", false),
    AppLanguage("it", "Italian", "Italiano", false),
    AppLanguage("tr", "Turkish", "Türkçe", false),
    AppLanguage("ur", "Urdu", "اردو", true),
    AppLanguage("id", "Indonesian", "Bahasa Indonesia", false),
    AppLanguage("vi", "Vietnamese", "Tiếng Việt", false),
    AppLanguage("th", "Thai", "ไทย", false),
    AppLanguage("fa", "Persian", "فارسی", true),
)

val DEFAULT_LANGUAGE_CODE = "en"

/** Unknown/blank/legacy codes fall back to English; zh variants -> zh-CN. Pure/tested. */
fun normalizeLanguageCode(stored: String?): String {
    val raw = stored?.trim()?.replace('_', '-') ?: return DEFAULT_LANGUAGE_CODE
    if (raw.isBlank()) return DEFAULT_LANGUAGE_CODE
    val match = APP_LANGUAGES.firstOrNull { it.code.equals(raw, ignoreCase = true) }
    if (match != null) return match.code
    val base = raw.substringBefore('-').lowercase()
    if (base == "zh") return "zh-CN"
    return APP_LANGUAGES.firstOrNull { it.code == base }?.code ?: DEFAULT_LANGUAGE_CODE
}

fun appLanguage(code: String?): AppLanguage =
    APP_LANGUAGES.first { it.code == normalizeLanguageCode(code) }

/** RTL languages: Arabic, Urdu, Persian. Pure/tested. */
fun isRtlLanguage(code: String?): Boolean = appLanguage(code).rtl

/** Current language code; set by DigitalRoomApp from AppData (like AppDarkState). */
val AppLanguageState = mutableStateOf(DEFAULT_LANGUAGE_CODE)

/** Every string-table key (main UI + category display names). */
val STR_KEYS: List<String> = listOf(
    "home",
    "create",
    "calendar",
    "assets",
    "workspace",
    "settings",
    "language",
    "appearance",
    "good_morning",
    "good_afternoon",
    "good_evening",
    "scheduled_posts",
    "favourite_tools",
    "all_tools",
    "modules",
    "drafts",
    "approvals",
    "brands",
    "websites",
    "templates",
    "automation",
    "rules",
    "what_making",
    "search_tools",
    "new_post",
    "bulk_add",
    "month",
    "week",
    "list",
    "today",
    "all_posts",
    "best_times",
    "asset_library",
    "add_image",
    "no_assets",
    "publishing_mode",
    "default_provider",
    "ai_providers",
    "backup",
    "app_updates",
    "danger_zone",
    "app_logs",
    "export_backup",
    "import_backup",
    "check_updates",
    "reset_app",
    "view_logs",
    "save",
    "cancel",
    "search",
    "favourite",
    "generate",
    "copy",
    "share",
    "download",
    "delete",
    "edit",
    "add",
    "back",
    "close",
    "light",
    "dark",
    "system",
    "clear_search",
    "language_note",
    "browse_tools",
    "social_accounts",
    "analytics",
    "manual",
    "approval",
    "automatic",
    "no_favourite_tools",
    "cat_social_media",
    "cat_ai_tools",
    "cat_instagram",
    "cat_facebook",
    "cat_whatsapp",
    "cat_youtube",
    "cat_tiktok",
    "cat_marketing",
    "cat_content",
    "cat_wordpress",
    "cat_design",
    "cat_business",
    "cat_job",
    "cat_pdf_tools",
    "cat_calculators",
    "cat_converters",
    "cat_developer",
    "cat_text_tools",
    "cat_seo_tools",
    "cat_nepal",
    "cat_productivity",
    "cat_manage",
)

/**
 * String table: language code -> key -> text. Positional rows in
 * STR_KEYS order; completeness (every language x every key, non-blank)
 * is enforced by LanguageTest. Platform/brand names (Instagram,
 * WordPress, SEO, PDF...) intentionally stay as-is in every language.
 */
val STR_TABLE: Map<String, Map<String, String>> = mapOf(
    "en" to strRow(
        "Home", "Create", "Calendar", "Assets",
        "Workspace", "Settings", "Language", "Appearance",
        "Good morning", "Good afternoon", "Good evening", "Scheduled posts",
        "Favourite tools", "All tools", "Modules", "Drafts",
        "Approvals", "Brands", "Websites", "Templates",
        "Automation", "Rules", "What are we making today?", "Search tools",
        "New post", "Bulk add", "Month", "Week",
        "List", "Today", "All posts", "Best times to post",
        "Asset Library", "Add image", "No assets yet", "Publishing mode",
        "Default AI text provider", "AI providers", "Backup", "App updates",
        "Danger zone", "App logs", "Export backup", "Import backup",
        "Check for updates", "Reset app", "View app logs", "Save",
        "Cancel", "Search", "Favourite", "Generate",
        "Copy", "Share", "Download", "Delete",
        "Edit", "Add", "Back", "Close",
        "Light", "Dark", "System", "Clear search",
        "Main screens are translated. Tool content stays in English for now.", "Browse tools", "Social accounts", "Analytics",
        "Manual", "Approval", "Automatic", "No favourite tools yet",
        "Social Media", "AI Tools", "Instagram", "Facebook",
        "WhatsApp", "YouTube", "TikTok", "Marketing",
        "Content", "WordPress", "Design", "Business",
        "Job", "PDF Tools", "Calculators", "Converters",
        "Developer Tools", "Text Tools", "SEO Tools", "Nepal",
        "Productivity", "Manage"
    ),
    "ne" to strRow(
        "गृह", "सिर्जना", "पात्रो", "सम्पत्ति",
        "कार्यक्षेत्र", "सेटिङ", "भाषा", "रूप",
        "शुभ प्रभात", "शुभ दिउँसो", "शुभ साँझ", "तालिकाबद्ध पोस्ट",
        "मनपर्ने उपकरण", "सबै उपकरण", "मोड्युल", "मस्यौदा",
        "स्वीकृति", "ब्रान्ड", "वेबसाइट", "टेम्प्लेट",
        "स्वचालन", "नियम", "आज के बनाउने?", "उपकरण खोज्नुहोस्",
        "नयाँ पोस्ट", "धेरै थप्नुहोस्", "महिना", "हप्ता",
        "सूची", "आज", "सबै पोस्ट", "पोस्ट गर्ने उत्तम समय",
        "सम्पत्ति पुस्तकालय", "तस्बिर थप्नुहोस्", "अहिलेसम्म सम्पत्ति छैन", "प्रकाशन मोड",
        "पूर्वनिर्धारित AI पाठ प्रदायक", "AI प्रदायक", "ब्याकअप", "एप अपडेट",
        "खतरा क्षेत्र", "एप लग", "ब्याकअप निर्यात", "ब्याकअप आयात",
        "अपडेट जाँच्नुहोस्", "एप रिसेट", "एप लग हेर्नुहोस्", "बचत गर्नुहोस्",
        "रद्द गर्नुहोस्", "खोज्नुहोस्", "मनपर्ने", "उत्पन्न गर्नुहोस्",
        "प्रतिलिपि", "साझा गर्नुहोस्", "डाउनलोड", "मेटाउनुहोस्",
        "सम्पादन", "थप्नुहोस्", "पछाडि", "बन्द गर्नुहोस्",
        "उज्यालो", "गाढा", "प्रणाली", "खोज खाली गर्नुहोस्",
        "मुख्य स्क्रिन अनुवाद गरिएको छ। उपकरणको सामग्री अहिले अङ्ग्रेजीमै रहन्छ।", "उपकरण हेर्नुहोस्", "सामाजिक खाता", "विश्लेषण",
        "म्यानुअल", "स्वीकृति", "स्वचालित", "अहिलेसम्म मनपर्ने उपकरण छैन",
        "सामाजिक सञ्जाल", "AI उपकरण", "Instagram", "Facebook",
        "WhatsApp", "YouTube", "TikTok", "मार्केटिङ",
        "सामग्री", "WordPress", "डिजाइन", "व्यवसाय",
        "जागिर", "PDF उपकरण", "क्यालकुलेटर", "कन्भर्टर",
        "विकासकर्ता उपकरण", "पाठ उपकरण", "SEO उपकरण", "नेपाल",
        "उत्पादकता", "व्यवस्थापन"
    ),
    "hi" to strRow(
        "होम", "बनाएं", "कैलेंडर", "एसेट",
        "कार्यक्षेत्र", "सेटिंग", "भाषा", "रूप",
        "सुप्रभात", "शुभ दोपहर", "शुभ संध्या", "निर्धारित पोस्ट",
        "पसंदीदा टूल", "सभी टूल", "मॉड्यूल", "ड्राफ्ट",
        "स्वीकृति", "ब्रांड", "वेबसाइट", "टेम्पलेट",
        "स्वचालन", "नियम", "आज क्या बनाएं?", "टूल खोजें",
        "नई पोस्ट", "थोक जोड़ें", "महीना", "सप्ताह",
        "सूची", "आज", "सभी पोस्ट", "पोस्ट का सर्वोत्तम समय",
        "एसेट लाइब्रेरी", "छवि जोड़ें", "अभी कोई एसेट नहीं", "प्रकाशन मोड",
        "डिफ़ॉल्ट AI टेक्स्ट प्रदाता", "AI प्रदाता", "बैकअप", "ऐप अपडेट",
        "ख़तरा क्षेत्र", "ऐप लॉग", "बैकअप निर्यात", "बैकअप आयात",
        "अपडेट जांचें", "ऐप रीसेट", "ऐप लॉग देखें", "सहेजें",
        "रद्द करें", "खोजें", "पसंदीदा", "उत्पन्न करें",
        "कॉपी", "साझा करें", "डाउनलोड", "हटाएं",
        "संपादित करें", "जोड़ें", "पीछे", "बंद करें",
        "हल्का", "गहरा", "सिस्टम", "खोज साफ़ करें",
        "मुख्य स्क्रीन अनुवादित हैं। टूल सामग्री अभी अंग्रेज़ी में रहेगी।", "टूल देखें", "सोशल खाते", "विश्लेषण",
        "मैनुअल", "स्वीकृति", "स्वचालित", "अभी कोई पसंदीदा टूल नहीं",
        "सोशल मीडिया", "AI टूल", "Instagram", "Facebook",
        "WhatsApp", "YouTube", "TikTok", "मार्केटिंग",
        "सामग्री", "WordPress", "डिज़ाइन", "व्यवसाय",
        "नौकरी", "PDF टूल", "कैलकुलेटर", "कन्वर्टर",
        "डेवलपर टूल", "टेक्स्ट टूल", "SEO टूल", "नेपाल",
        "उत्पादकता", "प्रबंधन"
    ),
    "bn" to strRow(
        "হোম", "তৈরি", "ক্যালেন্ডার", "সম্পদ",
        "কর্মক্ষেত্র", "সেটিংস", "ভাষা", "চেহারা",
        "শুভ সকাল", "শুভ দুপুর", "শুভ সন্ধ্যা", "নির্ধারিত পোস্ট",
        "প্রিয় টুল", "সব টুল", "মডিউল", "খসড়া",
        "অনুমোদন", "ব্র্যান্ড", "ওয়েবসাইট", "টেমপ্লেট",
        "অটোমেশন", "নিয়ম", "আজ কী তৈরি করব?", "টুল খুঁজুন",
        "নতুন পোস্ট", "একসাথে যোগ", "মাস", "সপ্তাহ",
        "তালিকা", "আজ", "সব পোস্ট", "পোস্টের সেরা সময়",
        "সম্পদ লাইব্রেরি", "ছবি যোগ করুন", "এখনো কোনো সম্পদ নেই", "প্রকাশের মোড",
        "ডিফল্ট AI টেক্সট প্রদানকারী", "AI প্রদানকারী", "ব্যাকআপ", "অ্যাপ আপডেট",
        "বিপদ এলাকা", "অ্যাপ লগ", "ব্যাকআপ রপ্তানি", "ব্যাকআপ আমদানি",
        "আপডেট দেখুন", "অ্যাপ রিসেট", "অ্যাপ লগ দেখুন", "সংরক্ষণ",
        "বাতিল", "খুঁজুন", "প্রিয়", "তৈরি করুন",
        "কপি", "শেয়ার", "ডাউনলোড", "মুছুন",
        "সম্পাদনা", "যোগ করুন", "পিছনে", "বন্ধ করুন",
        "হালকা", "গাঢ়", "সিস্টেম", "খোঁজ মুছুন",
        "প্রধান স্ক্রিন অনুবাদ করা হয়েছে। টুলের বিষয়বস্তু আপাতত ইংরেজিতে থাকবে।", "টুল দেখুন", "সামাজিক অ্যাকাউন্ট", "বিশ্লেষণ",
        "ম্যানুয়াল", "অনুমোদন", "স্বয়ংক্রিয়", "এখনো প্রিয় টুল নেই",
        "সোশ্যাল মিডিয়া", "AI টুল", "Instagram", "Facebook",
        "WhatsApp", "YouTube", "TikTok", "মার্কেটিং",
        "বিষয়বস্তু", "WordPress", "ডিজাইন", "ব্যবসা",
        "চাকরি", "PDF টুল", "ক্যালকুলেটর", "কনভার্টার",
        "ডেভেলপার টুল", "টেক্সট টুল", "SEO টুল", "নেপাল",
        "উৎপাদনশীলতা", "পরিচালনা"
    ),
    "ar" to strRow(
        "الرئيسية", "إنشاء", "التقويم", "الأصول",
        "مساحة العمل", "الإعدادات", "اللغة", "المظهر",
        "صباح الخير", "طاب يومك", "مساء الخير", "المنشورات المجدولة",
        "الأدوات المفضلة", "كل الأدوات", "الوحدات", "المسودات",
        "الموافقات", "العلامات", "المواقع", "القوالب",
        "الأتمتة", "القواعد", "ماذا نصنع اليوم؟", "بحث الأدوات",
        "منشور جديد", "إضافة جماعية", "شهر", "أسبوع",
        "قائمة", "اليوم", "كل المنشورات", "أفضل أوقات النشر",
        "مكتبة الأصول", "إضافة صورة", "لا أصول بعد", "وضع النشر",
        "مزود نص AI الافتراضي", "مزودو AI", "النسخ الاحتياطي", "تحديثات التطبيق",
        "منطقة الخطر", "سجلات التطبيق", "تصدير النسخة", "استيراد النسخة",
        "التحقق من التحديثات", "إعادة تعيين التطبيق", "عرض السجلات", "حفظ",
        "إلغاء", "بحث", "مفضلة", "توليد",
        "نسخ", "مشاركة", "تنزيل", "حذف",
        "تحرير", "إضافة", "رجوع", "إغلاق",
        "فاتح", "داكن", "النظام", "مسح البحث",
        "الشاشات الرئيسية مترجمة. يبقى محتوى الأدوات بالإنجليزية حالياً.", "تصفح الأدوات", "حسابات التواصل", "التحليلات",
        "يدوي", "موافقة", "تلقائي", "لا أدوات مفضلة بعد",
        "وسائل التواصل", "أدوات AI", "Instagram", "Facebook",
        "WhatsApp", "YouTube", "TikTok", "التسويق",
        "المحتوى", "WordPress", "التصميم", "الأعمال",
        "الوظائف", "أدوات PDF", "الحاسبات", "المحولات",
        "أدوات المطور", "أدوات النص", "أدوات SEO", "نيبال",
        "الإنتاجية", "الإدارة"
    ),
    "es" to strRow(
        "Inicio", "Crear", "Calendario", "Recursos",
        "Espacio de trabajo", "Ajustes", "Idioma", "Apariencia",
        "Buenos días", "Buenas tardes", "Buenas noches", "Publicaciones programadas",
        "Herramientas favoritas", "Todas las herramientas", "Módulos", "Borradores",
        "Aprobaciones", "Marcas", "Sitios web", "Plantillas",
        "Automatización", "Reglas", "¿Qué creamos hoy?", "Buscar herramientas",
        "Nueva publicación", "Añadir en lote", "Mes", "Semana",
        "Lista", "Hoy", "Todas las publicaciones", "Mejores horas para publicar",
        "Biblioteca de recursos", "Añadir imagen", "Aún no hay recursos", "Modo de publicación",
        "Proveedor de texto AI predeterminado", "Proveedores AI", "Copia de seguridad", "Actualizaciones",
        "Zona de peligro", "Registros", "Exportar copia", "Importar copia",
        "Buscar actualizaciones", "Restablecer app", "Ver registros", "Guardar",
        "Cancelar", "Buscar", "Favorita", "Generar",
        "Copiar", "Compartir", "Descargar", "Eliminar",
        "Editar", "Añadir", "Atrás", "Cerrar",
        "Claro", "Oscuro", "Sistema", "Borrar búsqueda",
        "Las pantallas principales están traducidas. El contenido de las herramientas sigue en inglés por ahora.", "Explorar herramientas", "Cuentas sociales", "Analítica",
        "Manual", "Aprobación", "Automático", "Aún no hay favoritas",
        "Redes sociales", "Herramientas AI", "Instagram", "Facebook",
        "WhatsApp", "YouTube", "TikTok", "Marketing",
        "Contenido", "WordPress", "Diseño", "Negocios",
        "Empleo", "Herramientas PDF", "Calculadoras", "Conversores",
        "Herramientas de desarrollo", "Herramientas de texto", "Herramientas SEO", "Nepal",
        "Productividad", "Gestionar"
    ),
    "fr" to strRow(
        "Accueil", "Créer", "Calendrier", "Ressources",
        "Espace de travail", "Réglages", "Langue", "Apparence",
        "Bonjour", "Bon après-midi", "Bonsoir", "Publications programmées",
        "Outils favoris", "Tous les outils", "Modules", "Brouillons",
        "Approbations", "Marques", "Sites web", "Modèles",
        "Automatisation", "Règles", "Que créons-nous aujourd'hui ?", "Rechercher des outils",
        "Nouvelle publication", "Ajout en lot", "Mois", "Semaine",
        "Liste", "Aujourd'hui", "Toutes les publications", "Meilleurs moments pour publier",
        "Bibliothèque de ressources", "Ajouter une image", "Aucune ressource", "Mode de publication",
        "Fournisseur de texte AI par défaut", "Fournisseurs AI", "Sauvegarde", "Mises à jour",
        "Zone de danger", "Journaux", "Exporter la sauvegarde", "Importer la sauvegarde",
        "Vérifier les mises à jour", "Réinitialiser l'app", "Voir les journaux", "Enregistrer",
        "Annuler", "Rechercher", "Favori", "Générer",
        "Copier", "Partager", "Télécharger", "Supprimer",
        "Modifier", "Ajouter", "Retour", "Fermer",
        "Clair", "Sombre", "Système", "Effacer la recherche",
        "Les écrans principaux sont traduits. Le contenu des outils reste en anglais pour le moment.", "Parcourir les outils", "Comptes sociaux", "Analytique",
        "Manuel", "Approbation", "Automatique", "Aucun favori pour l'instant",
        "Réseaux sociaux", "Outils AI", "Instagram", "Facebook",
        "WhatsApp", "YouTube", "TikTok", "Marketing",
        "Contenu", "WordPress", "Design", "Entreprise",
        "Emploi", "Outils PDF", "Calculatrices", "Convertisseurs",
        "Outils développeur", "Outils texte", "Outils SEO", "Népal",
        "Productivité", "Gérer"
    ),
    "pt" to strRow(
        "Início", "Criar", "Calendário", "Recursos",
        "Espaço de trabalho", "Definições", "Idioma", "Aparência",
        "Bom dia", "Boa tarde", "Boa noite", "Publicações agendadas",
        "Ferramentas favoritas", "Todas as ferramentas", "Módulos", "Rascunhos",
        "Aprovações", "Marcas", "Sites", "Modelos",
        "Automação", "Regras", "O que criamos hoje?", "Pesquisar ferramentas",
        "Nova publicação", "Adicionar em lote", "Mês", "Semana",
        "Lista", "Hoje", "Todas as publicações", "Melhores horários para publicar",
        "Biblioteca de recursos", "Adicionar imagem", "Ainda sem recursos", "Modo de publicação",
        "Fornecedor de texto AI padrão", "Fornecedores AI", "Cópia de segurança", "Atualizações",
        "Zona de perigo", "Registos", "Exportar cópia", "Importar cópia",
        "Verificar atualizações", "Repor app", "Ver registos", "Guardar",
        "Cancelar", "Pesquisar", "Favorita", "Gerar",
        "Copiar", "Partilhar", "Transferir", "Eliminar",
        "Editar", "Adicionar", "Voltar", "Fechar",
        "Claro", "Escuro", "Sistema", "Limpar pesquisa",
        "Os ecrãs principais estão traduzidos. O conteúdo das ferramentas continua em inglês por agora.", "Explorar ferramentas", "Contas sociais", "Analítica",
        "Manual", "Aprovação", "Automático", "Ainda sem favoritas",
        "Redes sociais", "Ferramentas AI", "Instagram", "Facebook",
        "WhatsApp", "YouTube", "TikTok", "Marketing",
        "Conteúdo", "WordPress", "Design", "Negócios",
        "Emprego", "Ferramentas PDF", "Calculadoras", "Conversores",
        "Ferramentas de programador", "Ferramentas de texto", "Ferramentas SEO", "Nepal",
        "Produtividade", "Gerir"
    ),
    "ru" to strRow(
        "Главная", "Создать", "Календарь", "Ресурсы",
        "Рабочая область", "Настройки", "Язык", "Внешний вид",
        "Доброе утро", "Добрый день", "Добрый вечер", "Запланированные посты",
        "Избранные инструменты", "Все инструменты", "Модули", "Черновики",
        "Одобрения", "Бренды", "Сайты", "Шаблоны",
        "Автоматизация", "Правила", "Что создаём сегодня?", "Поиск инструментов",
        "Новый пост", "Массовое добавление", "Месяц", "Неделя",
        "Список", "Сегодня", "Все посты", "Лучшее время для публикаций",
        "Библиотека ресурсов", "Добавить изображение", "Ресурсов пока нет", "Режим публикации",
        "Поставщик текста AI по умолчанию", "Поставщики AI", "Резервная копия", "Обновления",
        "Опасная зона", "Журналы", "Экспорт копии", "Импорт копии",
        "Проверить обновления", "Сбросить приложение", "Посмотреть журналы", "Сохранить",
        "Отмена", "Поиск", "Избранное", "Сгенерировать",
        "Копировать", "Поделиться", "Скачать", "Удалить",
        "Изменить", "Добавить", "Назад", "Закрыть",
        "Светлая", "Тёмная", "Системная", "Очистить поиск",
        "Главные экраны переведены. Содержимое инструментов пока остаётся на английском.", "Смотреть инструменты", "Соц. аккаунты", "Аналитика",
        "Вручную", "Одобрение", "Автоматически", "Избранного пока нет",
        "Соцсети", "Инструменты AI", "Instagram", "Facebook",
        "WhatsApp", "YouTube", "TikTok", "Маркетинг",
        "Контент", "WordPress", "Дизайн", "Бизнес",
        "Работа", "Инструменты PDF", "Калькуляторы", "Конвертеры",
        "Инструменты разработчика", "Текстовые инструменты", "Инструменты SEO", "Непал",
        "Продуктивность", "Управление"
    ),
    "zh-CN" to strRow(
        "首页", "创建", "日历", "素材",
        "工作区", "设置", "语言", "外观",
        "早上好", "下午好", "晚上好", "已排期帖子",
        "收藏工具", "全部工具", "模块", "草稿",
        "审批", "品牌", "网站", "模板",
        "自动化", "规则", "今天创作什么？", "搜索工具",
        "新帖子", "批量添加", "月", "周",
        "列表", "今天", "全部帖子", "最佳发布时间",
        "素材库", "添加图片", "暂无素材", "发布模式",
        "默认 AI 文本服务商", "AI 服务商", "备份", "应用更新",
        "危险区", "应用日志", "导出备份", "导入备份",
        "检查更新", "重置应用", "查看日志", "保存",
        "取消", "搜索", "收藏", "生成",
        "复制", "分享", "下载", "删除",
        "编辑", "添加", "返回", "关闭",
        "浅色", "深色", "系统", "清除搜索",
        "主屏幕已翻译。工具内容目前仍为英文。", "浏览工具", "社交账号", "数据分析",
        "手动", "审批", "自动", "暂无收藏工具",
        "社交媒体", "AI 工具", "Instagram", "Facebook",
        "WhatsApp", "YouTube", "TikTok", "营销",
        "内容", "WordPress", "设计", "商业",
        "求职", "PDF 工具", "计算器", "转换器",
        "开发者工具", "文本工具", "SEO 工具", "尼泊尔",
        "效率", "管理"
    ),
    "ja" to strRow(
        "ホーム", "作成", "カレンダー", "素材",
        "ワークスペース", "設定", "言語", "外観",
        "おはようございます", "こんにちは", "こんばんは", "予約投稿",
        "お気に入りツール", "すべてのツール", "モジュール", "下書き",
        "承認", "ブランド", "ウェブサイト", "テンプレート",
        "自動化", "ルール", "今日は何を作りますか？", "ツールを検索",
        "新規投稿", "一括追加", "月", "週",
        "リスト", "今日", "すべての投稿", "投稿に最適な時間",
        "素材ライブラリ", "画像を追加", "素材はまだありません", "投稿モード",
        "既定のAIテキスト提供元", "AI提供元", "バックアップ", "アプリ更新",
        "危険ゾーン", "アプリログ", "バックアップを書き出す", "バックアップを読み込む",
        "更新を確認", "アプリをリセット", "ログを見る", "保存",
        "キャンセル", "検索", "お気に入り", "生成",
        "コピー", "共有", "ダウンロード", "削除",
        "編集", "追加", "戻る", "閉じる",
        "ライト", "ダーク", "システム", "検索をクリア",
        "メイン画面は翻訳済みです。ツールの内容は当面英語のままです。", "ツールを見る", "SNSアカウント", "分析",
        "手動", "承認", "自動", "お気に入りはまだありません",
        "SNS", "AIツール", "Instagram", "Facebook",
        "WhatsApp", "YouTube", "TikTok", "マーケティング",
        "コンテンツ", "WordPress", "デザイン", "ビジネス",
        "仕事", "PDFツール", "計算機", "変換ツール",
        "開発者ツール", "テキストツール", "SEOツール", "ネパール",
        "生産性", "管理"
    ),
    "ko" to strRow(
        "홈", "만들기", "캘린더", "자산",
        "작업 공간", "설정", "언어", "모양",
        "좋은 아침", "좋은 오후", "좋은 저녁", "예약된 게시물",
        "즐겨찾기 도구", "모든 도구", "모듈", "임시 글",
        "승인", "브랜드", "웹사이트", "템플릿",
        "자동화", "규칙", "오늘은 무엇을 만들까요?", "도구 검색",
        "새 게시물", "일괄 추가", "월", "주",
        "목록", "오늘", "모든 게시물", "게시하기 좋은 시간",
        "자산 라이브러리", "이미지 추가", "아직 자산 없음", "게시 모드",
        "기본 AI 텍스트 제공자", "AI 제공자", "백업", "앱 업데이트",
        "위험 구역", "앱 로그", "백업 내보내기", "백업 가져오기",
        "업데이트 확인", "앱 초기화", "로그 보기", "저장",
        "취소", "검색", "즐겨찾기", "생성",
        "복사", "공유", "다운로드", "삭제",
        "편집", "추가", "뒤로", "닫기",
        "밝게", "어둡게", "시스템", "검색 지우기",
        "주요 화면이 번역되었습니다. 도구 내용은 당분간 영어로 유지됩니다.", "도구 둘러보기", "소셜 계정", "분석",
        "수동", "승인", "자동", "아직 즐겨찾기 없음",
        "소셜 미디어", "AI 도구", "Instagram", "Facebook",
        "WhatsApp", "YouTube", "TikTok", "마케팅",
        "콘텐츠", "WordPress", "디자인", "비즈니스",
        "취업", "PDF 도구", "계산기", "변환기",
        "개발자 도구", "텍스트 도구", "SEO 도구", "네팔",
        "생산성", "관리"
    ),
    "de" to strRow(
        "Start", "Erstellen", "Kalender", "Medien",
        "Arbeitsbereich", "Einstellungen", "Sprache", "Aussehen",
        "Guten Morgen", "Guten Tag", "Guten Abend", "Geplante Beiträge",
        "Lieblings-Tools", "Alle Tools", "Module", "Entwürfe",
        "Freigaben", "Marken", "Websites", "Vorlagen",
        "Automatisierung", "Regeln", "Was erstellen wir heute?", "Tools suchen",
        "Neuer Beitrag", "In Masse hinzufügen", "Monat", "Woche",
        "Liste", "Heute", "Alle Beiträge", "Beste Zeiten zum Posten",
        "Medienbibliothek", "Bild hinzufügen", "Noch keine Medien", "Veröffentlichungsmodus",
        "Standard-AI-Textanbieter", "AI-Anbieter", "Sicherung", "App-Updates",
        "Gefahrenzone", "App-Protokolle", "Sicherung exportieren", "Sicherung importieren",
        "Nach Updates suchen", "App zurücksetzen", "Protokolle ansehen", "Speichern",
        "Abbrechen", "Suchen", "Favorit", "Generieren",
        "Kopieren", "Teilen", "Herunterladen", "Löschen",
        "Bearbeiten", "Hinzufügen", "Zurück", "Schließen",
        "Hell", "Dunkel", "System", "Suche löschen",
        "Die Hauptbildschirme sind übersetzt. Tool-Inhalte bleiben vorerst auf Englisch.", "Tools ansehen", "Social-Konten", "Analytik",
        "Manuell", "Freigabe", "Automatisch", "Noch keine Favoriten",
        "Social Media", "AI-Tools", "Instagram", "Facebook",
        "WhatsApp", "YouTube", "TikTok", "Marketing",
        "Inhalte", "WordPress", "Design", "Business",
        "Job", "PDF-Tools", "Rechner", "Konverter",
        "Entwickler-Tools", "Text-Tools", "SEO-Tools", "Nepal",
        "Produktivität", "Verwalten"
    ),
    "it" to strRow(
        "Home", "Crea", "Calendario", "Risorse",
        "Area di lavoro", "Impostazioni", "Lingua", "Aspetto",
        "Buongiorno", "Buon pomeriggio", "Buonasera", "Post programmati",
        "Strumenti preferiti", "Tutti gli strumenti", "Moduli", "Bozze",
        "Approvazioni", "Marchi", "Siti web", "Modelli",
        "Automazione", "Regole", "Cosa creiamo oggi?", "Cerca strumenti",
        "Nuovo post", "Aggiunta in blocco", "Mese", "Settimana",
        "Elenco", "Oggi", "Tutti i post", "Orari migliori per pubblicare",
        "Libreria risorse", "Aggiungi immagine", "Nessuna risorsa", "Modalità di pubblicazione",
        "Provider di testo AI predefinito", "Provider AI", "Backup", "Aggiornamenti",
        "Zona di pericolo", "Registri", "Esporta backup", "Importa backup",
        "Controlla aggiornamenti", "Reimposta app", "Vedi registri", "Salva",
        "Annulla", "Cerca", "Preferito", "Genera",
        "Copia", "Condividi", "Scarica", "Elimina",
        "Modifica", "Aggiungi", "Indietro", "Chiudi",
        "Chiaro", "Scuro", "Sistema", "Cancella ricerca",
        "Le schermate principali sono tradotte. I contenuti degli strumenti restano in inglese per ora.", "Esplora strumenti", "Account social", "Analisi",
        "Manuale", "Approvazione", "Automatico", "Nessun preferito",
        "Social media", "Strumenti AI", "Instagram", "Facebook",
        "WhatsApp", "YouTube", "TikTok", "Marketing",
        "Contenuti", "WordPress", "Design", "Business",
        "Lavoro", "Strumenti PDF", "Calcolatrici", "Convertitori",
        "Strumenti sviluppatore", "Strumenti di testo", "Strumenti SEO", "Nepal",
        "Produttività", "Gestisci"
    ),
    "tr" to strRow(
        "Ana sayfa", "Oluştur", "Takvim", "Varlıklar",
        "Çalışma alanı", "Ayarlar", "Dil", "Görünüm",
        "Günaydın", "İyi günler", "İyi akşamlar", "Planlanan gönderiler",
        "Favori araçlar", "Tüm araçlar", "Modüller", "Taslaklar",
        "Onaylar", "Markalar", "Web siteleri", "Şablonlar",
        "Otomasyon", "Kurallar", "Bugün ne oluşturuyoruz?", "Araç ara",
        "Yeni gönderi", "Toplu ekle", "Ay", "Hafta",
        "Liste", "Bugün", "Tüm gönderiler", "Paylaşmak için en iyi saatler",
        "Varlık kitaplığı", "Görsel ekle", "Henüz varlık yok", "Yayın modu",
        "Varsayılan AI metin sağlayıcısı", "AI sağlayıcıları", "Yedek", "Uygulama güncellemeleri",
        "Tehlikeli alan", "Uygulama günlükleri", "Yedeği dışa aktar", "Yedeği içe aktar",
        "Güncellemeleri kontrol et", "Uygulamayı sıfırla", "Günlükleri gör", "Kaydet",
        "İptal", "Ara", "Favori", "Üret",
        "Kopyala", "Paylaş", "İndir", "Sil",
        "Düzenle", "Ekle", "Geri", "Kapat",
        "Açık", "Koyu", "Sistem", "Aramayı temizle",
        "Ana ekranlar çevrildi. Araç içeriği şimdilik İngilizce kalır.", "Araçlara göz at", "Sosyal hesaplar", "Analitik",
        "Manuel", "Onay", "Otomatik", "Henüz favori yok",
        "Sosyal medya", "AI araçları", "Instagram", "Facebook",
        "WhatsApp", "YouTube", "TikTok", "Pazarlama",
        "İçerik", "WordPress", "Tasarım", "İş",
        "Kariyer", "PDF araçları", "Hesaplayıcılar", "Dönüştürücüler",
        "Geliştirici araçları", "Metin araçları", "SEO araçları", "Nepal",
        "Verimlilik", "Yönet"
    ),
    "ur" to strRow(
        "ہوم", "بنائیں", "کیلنڈر", "اثاثے",
        "ورک اسپیس", "ترتیبات", "زبان", "ظاہری شکل",
        "صبح بخیر", "دوپہر بخیر", "شام بخیر", "طے شدہ پوسٹس",
        "پسندیدہ ٹولز", "تمام ٹولز", "ماڈیولز", "مسودے",
        "منظوریاں", "برانڈز", "ویب سائٹس", "ٹیمپلیٹس",
        "آٹومیشن", "قواعد", "آج کیا بنائیں؟", "ٹول تلاش کریں",
        "نئی پوسٹ", "بڑی تعداد میں شامل کریں", "مہینہ", "ہفتہ",
        "فہرست", "آج", "تمام پوسٹس", "پوسٹ کا بہترین وقت",
        "اثاثہ لائبریری", "تصویر شامل کریں", "ابھی کوئی اثاثہ نہیں", "اشاعت کا موڈ",
        "ڈیفالٹ AI ٹیکسٹ فراہم کنندہ", "AI فراہم کنندہ", "بیک اپ", "ایپ اپ ڈیٹس",
        "خطرے کا علاقہ", "ایپ لاگز", "بیک اپ برآمد کریں", "بیک اپ درآمد کریں",
        "اپ ڈیٹس چیک کریں", "ایپ ری سیٹ کریں", "لاگز دیکھیں", "محفوظ کریں",
        "منسوخ کریں", "تلاش کریں", "پسندیدہ", "تیار کریں",
        "نقل کریں", "اشتراک کریں", "ڈاؤن لوڈ کریں", "حذف کریں",
        "ترمیم کریں", "شامل کریں", "واپس", "بند کریں",
        "ہلکا", "گہرا", "سسٹم", "تلاش صاف کریں",
        "مرکزی اسکرینز ترجمہ شدہ ہیں۔ ٹول مواد فی الحال انگریزی میں رہے گا۔", "ٹولز دیکھیں", "سوشل اکاؤنٹس", "تجزیات",
        "دستی", "منظوری", "خودکار", "ابھی کوئی پسندیدہ ٹول نہیں",
        "سوشل میڈیا", "AI ٹولز", "Instagram", "Facebook",
        "WhatsApp", "YouTube", "TikTok", "مارکیٹنگ",
        "مواد", "WordPress", "ڈیزائن", "کاروبار",
        "ملازمت", "PDF ٹولز", "کیلکولیٹرز", "کنورٹرز",
        "ڈویلپر ٹولز", "ٹیکسٹ ٹولز", "SEO ٹولز", "نیپال",
        "پیداواریت", "انتظام"
    ),
    "id" to strRow(
        "Beranda", "Buat", "Kalender", "Aset",
        "Ruang kerja", "Pengaturan", "Bahasa", "Tampilan",
        "Selamat pagi", "Selamat siang", "Selamat malam", "Postingan terjadwal",
        "Alat favorit", "Semua alat", "Modul", "Draf",
        "Persetujuan", "Merek", "Situs web", "Templat",
        "Otomatisasi", "Aturan", "Hari ini buat apa?", "Cari alat",
        "Postingan baru", "Tambah massal", "Bulan", "Minggu",
        "Daftar", "Hari ini", "Semua postingan", "Waktu terbaik untuk posting",
        "Pustaka aset", "Tambah gambar", "Belum ada aset", "Mode publikasi",
        "Penyedia teks AI default", "Penyedia AI", "Cadangan", "Pembaruan aplikasi",
        "Zona bahaya", "Log aplikasi", "Ekspor cadangan", "Impor cadangan",
        "Periksa pembaruan", "Atur ulang aplikasi", "Lihat log", "Simpan",
        "Batal", "Cari", "Favorit", "Hasilkan",
        "Salin", "Bagikan", "Unduh", "Hapus",
        "Edit", "Tambah", "Kembali", "Tutup",
        "Terang", "Gelap", "Sistem", "Hapus pencarian",
        "Layar utama sudah diterjemahkan. Konten alat tetap bahasa Inggris untuk saat ini.", "Jelajahi alat", "Akun sosial", "Analitik",
        "Manual", "Persetujuan", "Otomatis", "Belum ada alat favorit",
        "Media sosial", "Alat AI", "Instagram", "Facebook",
        "WhatsApp", "YouTube", "TikTok", "Pemasaran",
        "Konten", "WordPress", "Desain", "Bisnis",
        "Pekerjaan", "Alat PDF", "Kalkulator", "Konverter",
        "Alat pengembang", "Alat teks", "Alat SEO", "Nepal",
        "Produktivitas", "Kelola"
    ),
    "vi" to strRow(
        "Trang chủ", "Tạo", "Lịch", "Tài nguyên",
        "Không gian làm việc", "Cài đặt", "Ngôn ngữ", "Giao diện",
        "Chào buổi sáng", "Chào buổi chiều", "Chào buổi tối", "Bài đã lên lịch",
        "Công cụ yêu thích", "Tất cả công cụ", "Mô-đun", "Bản nháp",
        "Phê duyệt", "Thương hiệu", "Trang web", "Mẫu",
        "Tự động hóa", "Quy tắc", "Hôm nay tạo gì?", "Tìm công cụ",
        "Bài mới", "Thêm hàng loạt", "Tháng", "Tuần",
        "Danh sách", "Hôm nay", "Tất cả bài đăng", "Thời gian đăng tốt nhất",
        "Thư viện tài nguyên", "Thêm ảnh", "Chưa có tài nguyên", "Chế độ đăng",
        "Nhà cung cấp văn bản AI mặc định", "Nhà cung cấp AI", "Sao lưu", "Cập nhật ứng dụng",
        "Vùng nguy hiểm", "Nhật ký ứng dụng", "Xuất sao lưu", "Nhập sao lưu",
        "Kiểm tra cập nhật", "Đặt lại ứng dụng", "Xem nhật ký", "Lưu",
        "Hủy", "Tìm kiếm", "Yêu thích", "Tạo nội dung",
        "Sao chép", "Chia sẻ", "Tải xuống", "Xóa",
        "Chỉnh sửa", "Thêm", "Quay lại", "Đóng",
        "Sáng", "Tối", "Hệ thống", "Xóa tìm kiếm",
        "Màn hình chính đã được dịch. Nội dung công cụ hiện vẫn bằng tiếng Anh.", "Xem công cụ", "Tài khoản mạng xã hội", "Phân tích",
        "Thủ công", "Phê duyệt", "Tự động", "Chưa có công cụ yêu thích",
        "Mạng xã hội", "Công cụ AI", "Instagram", "Facebook",
        "WhatsApp", "YouTube", "TikTok", "Tiếp thị",
        "Nội dung", "WordPress", "Thiết kế", "Kinh doanh",
        "Việc làm", "Công cụ PDF", "Máy tính", "Bộ chuyển đổi",
        "Công cụ lập trình", "Công cụ văn bản", "Công cụ SEO", "Nepal",
        "Năng suất", "Quản lý"
    ),
    "th" to strRow(
        "หน้าแรก", "สร้าง", "ปฏิทิน", "ทรัพยากร",
        "พื้นที่ทำงาน", "การตั้งค่า", "ภาษา", "ลักษณะ",
        "สวัสดีตอนเช้า", "สวัสดีตอนบ่าย", "สวัสดีตอนเย็น", "โพสต์ที่ตั้งเวลา",
        "เครื่องมือโปรด", "เครื่องมือทั้งหมด", "โมดูล", "ฉบับร่าง",
        "การอนุมัติ", "แบรนด์", "เว็บไซต์", "เทมเพลต",
        "ระบบอัตโนมัติ", "กฎ", "วันนี้สร้างอะไรดี?", "ค้นหาเครื่องมือ",
        "โพสต์ใหม่", "เพิ่มจำนวนมาก", "เดือน", "สัปดาห์",
        "รายการ", "วันนี้", "โพสต์ทั้งหมด", "เวลาโพสต์ที่ดีที่สุด",
        "คลังทรัพยากร", "เพิ่มรูปภาพ", "ยังไม่มีทรัพยากร", "โหมดเผยแพร่",
        "ผู้ให้บริการข้อความ AI เริ่มต้น", "ผู้ให้บริการ AI", "สำรองข้อมูล", "อัปเดตแอป",
        "โซนอันตราย", "บันทึกแอป", "ส่งออกข้อมูลสำรอง", "นำเข้าข้อมูลสำรอง",
        "ตรวจหาอัปเดต", "รีเซ็ตแอป", "ดูบันทึก", "บันทึก",
        "ยกเลิก", "ค้นหา", "โปรด", "สร้างเนื้อหา",
        "คัดลอก", "แชร์", "ดาวน์โหลด", "ลบ",
        "แก้ไข", "เพิ่ม", "กลับ", "ปิด",
        "สว่าง", "มืด", "ระบบ", "ล้างการค้นหา",
        "หน้าจอหลักแปลแล้ว เนื้อหาเครื่องมือยังเป็นภาษาอังกฤษในตอนนี้", "ดูเครื่องมือ", "บัญชีโซเชียล", "วิเคราะห์",
        "ด้วยตนเอง", "อนุมัติ", "อัตโนมัติ", "ยังไม่มีเครื่องมือโปรด",
        "โซเชียลมีเดีย", "เครื่องมือ AI", "Instagram", "Facebook",
        "WhatsApp", "YouTube", "TikTok", "การตลาด",
        "เนื้อหา", "WordPress", "ออกแบบ", "ธุรกิจ",
        "งาน", "เครื่องมือ PDF", "เครื่องคิดเลข", "ตัวแปลง",
        "เครื่องมือนักพัฒนา", "เครื่องมือข้อความ", "เครื่องมือ SEO", "เนปาล",
        "ประสิทธิภาพ", "จัดการ"
    ),
    "fa" to strRow(
        "خانه", "ایجاد", "تقویم", "دارایی‌ها",
        "فضای کاری", "تنظیمات", "زبان", "ظاهر",
        "صبح بخیر", "ظهر بخیر", "عصر بخیر", "پست‌های زمان‌بندی‌شده",
        "ابزارهای محبوب", "همه ابزارها", "ماژول‌ها", "پیش‌نویس‌ها",
        "تأییدها", "برندها", "وب‌سایت‌ها", "قالب‌ها",
        "خودکارسازی", "قوانین", "امروز چه بسازیم؟", "جستجوی ابزار",
        "پست جدید", "افزودن گروهی", "ماه", "هفته",
        "فهرست", "امروز", "همه پست‌ها", "بهترین زمان انتشار",
        "کتابخانه دارایی", "افزودن تصویر", "هنوز دارایی نیست", "حالت انتشار",
        "ارائه‌دهنده پیش‌فرض متن AI", "ارائه‌دهندگان AI", "پشتیبان", "به‌روزرسانی برنامه",
        "منطقه خطر", "گزارش‌های برنامه", "خروجی پشتیبان", "وارد کردن پشتیبان",
        "بررسی به‌روزرسانی", "بازنشانی برنامه", "مشاهده گزارش‌ها", "ذخیره",
        "لغو", "جستجو", "محبوب", "تولید",
        "کپی", "اشتراک‌گذاری", "دانلود", "حذف",
        "ویرایش", "افزودن", "بازگشت", "بستن",
        "روشن", "تیره", "سیستم", "پاک کردن جستجو",
        "صفحه‌های اصلی ترجمه شده‌اند. محتوای ابزارها فعلاً انگلیسی می‌ماند.", "مرور ابزارها", "حساب‌های اجتماعی", "تحلیل",
        "دستی", "تأیید", "خودکار", "هنوز ابزار محبوبی نیست",
        "شبکه‌های اجتماعی", "ابزارهای AI", "Instagram", "Facebook",
        "WhatsApp", "YouTube", "TikTok", "بازاریابی",
        "محتوا", "WordPress", "طراحی", "کسب‌وکار",
        "شغل", "ابزارهای PDF", "ماشین‌حساب‌ها", "مبدل‌ها",
        "ابزارهای توسعه‌دهنده", "ابزارهای متن", "ابزارهای SEO", "نپال",
        "بهره‌وری", "مدیریت"
    ),
)

private fun strRow(vararg values: String): Map<String, String> {
    require(values.size == STR_KEYS.size) {
        "String row has ${values.size} values, expected ${STR_KEYS.size}" }
    return STR_KEYS.zip(values.toList()).toMap()
}

/** Pure lookup: language -> English -> key itself (never blank/crash). */
fun trFor(code: String?, key: String): String {
    val table = STR_TABLE[normalizeLanguageCode(code)]
    return table?.get(key)?.takeIf { it.isNotBlank() }
        ?: STR_TABLE.getValue(DEFAULT_LANGUAGE_CODE)[key]
        ?: key
}

/** Composable lookup; reading AppLanguageState subscribes to changes. */
@Composable fun tr(key: String): String = trFor(AppLanguageState.value, key)

/** Tool-category KEY -> string-table key (keys themselves never change). */
val CATEGORY_STR_KEYS: Map<String, String> = mapOf(
    "Social Media" to "cat_social_media",
    "AI Tools" to "cat_ai_tools",
    "Instagram" to "cat_instagram",
    "Facebook" to "cat_facebook",
    "WhatsApp" to "cat_whatsapp",
    "YouTube" to "cat_youtube",
    "TikTok" to "cat_tiktok",
    "Marketing" to "cat_marketing",
    "Content" to "cat_content",
    "WordPress" to "cat_wordpress",
    "Design" to "cat_design",
    "Business" to "cat_business",
    "Job" to "cat_job",
    "PDF Tools" to "cat_pdf_tools",
    "Calculators" to "cat_calculators",
    "Converters" to "cat_converters",
    "Developer Tools" to "cat_developer",
    "Text Tools" to "cat_text_tools",
    "SEO Tools" to "cat_seo_tools",
    "Nepal" to "cat_nepal",
    "Productivity" to "cat_productivity",
    "Manage" to "cat_manage",
)

/** Translated category display name; unknown categories show as-is. Pure/tested. */
fun categoryDisplayName(category: String, code: String?): String {
    val key = CATEGORY_STR_KEYS[category] ?: return category
    return trFor(code, key)
}

@Composable fun categoryLabel(category: String): String =
    categoryDisplayName(category, AppLanguageState.value)

/**
 * Exact-match common-button labels (Save/Cancel/...) so shared buttons
 * inside otherwise-English tool screens still translate, without
 * touching every tool. Longer labels ("Save key") stay English. Pure/tested.
 */
val COMMON_BUTTON_KEYS: Map<String, String> = mapOf(
    "Save" to "save", "Cancel" to "cancel", "Search" to "search",
    "Favourite" to "favourite", "Favorite" to "favourite",
    "Generate" to "generate", "Copy" to "copy", "Share" to "share",
    "Download" to "download", "Delete" to "delete", "Edit" to "edit",
    "Add" to "add", "Back" to "back", "Close" to "close"
)

fun localizedCommonLabel(label: String, code: String?): String {
    val key = COMMON_BUTTON_KEYS[label] ?: return label
    return trFor(code, key)
}

@Composable fun localizedCommon(label: String): String =
    localizedCommonLabel(label, AppLanguageState.value)

/** Exact-match main-screen titles for the shared Screen() header. */
val SCREEN_TITLE_KEYS: Map<String, String> = mapOf(
    "Home" to "home", "Create" to "create", "Calendar" to "calendar",
    "Assets" to "assets", "Asset Library" to "asset_library",
    "Workspace" to "workspace", "Settings" to "settings"
)

@Composable fun localizedScreenTitle(title: String): String {
    val key = SCREEN_TITLE_KEYS[title] ?: return title
    return tr(key)
}

/** Language picker: native name first (findable after a switch), English beside it. */
@Composable
fun LanguagePickerDialog(currentCode: String, onDismiss: () -> Unit,
                         onSelect: (String) -> Unit) {
    val current = normalizeLanguageCode(currentCode)
    AlertDialog(onDismissRequest = onDismiss, containerColor = Card,
        title = { Text(tr("language"), fontWeight = FontWeight.SemiBold, color = Ink) },
        text = {
            Column {
                Text(tr("language_note"), color = Muted, fontSize = 12.sp,
                    lineHeight = 17.sp)
                Spacer(Modifier.height(12.dp))
                LazyColumn(Modifier.heightIn(max = 420.dp)) {
                    items(APP_LANGUAGES, key = { it.code }) { lang ->
                        val selected = lang.code == current
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                            .background(if (selected) Soft else Card)
                            .border(1.dp, if (selected) Ink else Hairline,
                                RoundedCornerShape(16.dp))
                            .clickable { onSelect(lang.code) }
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(lang.nativeName, fontWeight = FontWeight.SemiBold,
                                    fontSize = 15.sp, color = Ink)
                                Text(lang.englishName +
                                    if (lang.rtl) " · RTL" else "",
                                    color = Muted, fontSize = 12.sp)
                            }
                            if (selected) Icon(Icons.Filled.Check, null, tint = Ink,
                                modifier = Modifier.size(20.dp))
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(tr("close"), color = Ink, fontWeight = FontWeight.Bold) }
        })
}

