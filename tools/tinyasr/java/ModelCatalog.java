package local.pixelboard.asr;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** BCP 47 keyboard locale -> one immutable (decoder, package) per microphone tap. */
final class ModelCatalog {
    static final String REVISION = "27a9038d667b49350b529dfcadb45c210f98be75";

    static final class Pack {
        final String name, blob;
        final int bytes;

        private Pack(String name, int bytes, String blob) {
            this.name = name;
            this.bytes = bytes;
            this.blob = blob;
        }

        boolean bundled() { return "en-ru-uk".equals(name); }
    }

    final Pack pack;
    final String decoder;

    private ModelCatalog(Pack pack, String decoder) {
        this.pack = pack;
        this.decoder = decoder;
    }

    private static final Map<String, ModelCatalog> DECODERS = new HashMap<>();

    private static void add(String name, int bytes, String blob, String codes) {
        Pack pack = new Pack(name, bytes, blob);
        for (String code : codes.split(" ")) {
            if (DECODERS.put(code, new ModelCatalog(pack, code)) != null)
                throw new IllegalStateException("Duplicate decoder " + code);
        }
    }

    // Pinned tree models/*.tzf.gz, size in bytes and Git blob ID. Codes are read from
    // TZF headers. Prefer dedicated Persian and Bengali, and the bundled English.
    static {
        add("am", 36730123, "16a7dd25be899759c681947841406842d7687f32", "am");
        add("ar", 31288207, "e5b5af55e1ffcb6a8810ac80c3f84070c519e02d", "ar ar-EG ar-Levantine ar-Gulf ar-IQ ar-MA ar-DZ ar-TN ar-LY ar-SD ar-YE ar-MR");
        add("be", 36771925, "4511fad2161cfce94c09f848f9a7ce9930f0c2af", "be");
        add("bg-sr-hr-bs-sl-mk", 36792926, "b9ac452fb4267758da0232cb4420d6fa2fa7e804", "bg sr sr_latn hr bs sl mk");
        add("bn", 35834382, "ee34ebaeaf5d2688142e9a1fb9daab21744f19a0", "bn");
        add("el", 35845004, "5818dac493899ecc51719473660717419e3ff072", "el");
        add("en-es-it-pt", 32201841, "fa7fd4dd5521159511303a93b307cef17dfbd7b7", "es it pt");
        add("en-km", 30127841, "d27d2c9df9ecf6fdb60a7a4f5a08e22a402c2264", "km");
        add("en-ru-uk", 33400935, "b3c9fc7d8f0270eaeae847dfb85d43e81450308f", "en ru uk");
        add("fa", 35815700, "548616f1c77cf1bc24e23b851b1d4f83310f2871", "fa");
        add("fr-de", 32274593, "12ade73014b8d33d2b7b12fa23b8e8fd5e9180e0", "fr de");
        add("gu-bn-pa-si-or-as", 38290793, "55dd275c1bdfaf5ed1d01f5681bac8d145a0c1f2", "gu pa si or as");
        add("he", 37799563, "31950e1a4d12af7f8964f91aefaf7d0b8449eb45", "he");
        add("hi-mr-ur", 31845599, "27176a4e7ca0cb5f1b4fe709a5c60c257c372aeb", "hi hi-Deva mr mr-Deva ur");
        add("hu-fi-et", 37774766, "06470ed242f8447ce4fbd9ff5474ab6a1bc18161", "hu fi et");
        add("id-ms", 31307751, "e62b09365ba24bfeb475a8704dd6c37104669bf6", "id ms");
        add("ja", 38764152, "72c82e4d2acc91d8a00adabec8f50d2e7c1266e4", "ja ja-Hira ja-Kana");
        add("ka-hy", 36813389, "912d07579523bce90740b97f6c34507873ecd3dd", "ka hy");
        add("kk-ky", 37766871, "2c7ee4f5d434a94861f4b47bc2fa406a59605ee1", "kk ky");
        add("ko", 37771646, "f9bdfb76ffc02fc10a2ae16b1b759f62f5679b08", "ko");
        add("ku", 36787172, "de6b8d4792a4e1aaaba0ccf8cc228ff0fa72f65a", "ku-Kurmanji ku-Sorani");
        add("lt-lv", 36807639, "86b59bf69fd4cba0d93dbf651f8c6f20320f57d8", "lt lv");
        add("mn", 36715471, "a41a44c3da359041fa0ba9e0a9220cd4bd11a799", "mn");
        add("my", 35838550, "43675ed1906ef782fd3e6638925d9512b7a50d9a", "my");
        add("nl-sv-no-da-is-af", 38278216, "3899856af968762647f00c6d296a93497e87b93b", "nl sv no-Bokmål no-Nynorsk da is af");
        add("pl-cs-sk", 31813790, "793fdfaa21522e330f0e2d62b8bd8154be4d40df", "pl cs sk");
        add("ro-sq", 36809390, "46092b338d97dc2892daa5025f33ea5ce5cccf6c", "ro sq");
        add("ta-te-kn-ml", 38749394, "023013fca051f4992c716fc187a42eb3ffd15deb", "ta te kn ml");
        add("tg", 36742404, "4890e8659d226ac50c34392eb592f522c1387aa7", "tg");
        add("th-lo", 36804890, "63c26a1290c918b402e7cb198f3a9e934bc73ff5", "th lo");
        add("tk", 36778359, "4747052681da3087fc354083ac8924fad98e2e24", "tk");
        add("tr-az", 31313514, "1aaa2c366bd33dc6d269f126d5704a2b4aecc2c7", "tr az");
        add("tt-ba", 37754690, "a1416247f9cfb009222f5ae4fe6ee2463b132fdb", "tt ba");
        add("uz", 34192850, "c401f86636f691edb358866ac1deafed68cc812f", "uz-Latn uz-Cyrl");
        add("vi", 36794081, "eeb9ddeb0ea627bf6e808eb1381d3c5a2d6fd790", "vi");
        add("yue", 39728127, "072482a3ba57013df0d1028769ff7af8dfa1e42d", "yue");
        add("zh", 37248441, "ba43ae0609a817720c61a403bf7f7dd3039740b4", "zh-Hans zh-Hant");
    }

    static ModelCatalog match(Locale locale) {
        if (locale == null) return null;
        String language = locale.getLanguage();
        String script = locale.getScript();
        String region = locale.getCountry();
        String code = language;
        switch (language) {
            case "in": code = "id"; break;
            case "iw": code = "he"; break;
            case "nn": code = "no-Nynorsk"; break;
            case "no": case "nb":
                code = "NY".equals(locale.getVariant()) ? "no-Nynorsk" : "no-Bokmål";
                break;
            case "uz": code = "Cyrl".equals(script) ? "uz-Cyrl" : "uz-Latn"; break;
            case "sr": if ("Latn".equals(script)) code = "sr_latn"; break;
            case "zh": case "cmn":
                boolean traditional = "Hant".equals(script) || (script.isEmpty() &&
                    ("TW".equals(region) || "HK".equals(region) || "MO".equals(region)));
                code = traditional ? "zh-Hant" : "zh-Hans";
                break;
            case "ja":
                if ("Hira".equals(script) || "Kana".equals(script)) code = "ja-" + script;
                break;
            case "hi": case "mr":
                if ("Deva".equals(script)) code = language + "-Deva";
                break;
            case "ckb": code = "ku-Sorani"; break;
            case "kmr": code = "ku-Kurmanji"; break;
            case "ku":
                boolean sorani = "Arab".equals(script) || (script.isEmpty() &&
                    ("IQ".equals(region) || "IR".equals(region)));
                code = sorani ? "ku-Sorani" : "ku-Kurmanji";
                break;
            case "ar":
                switch (region) {
                    case "JO": case "LB": case "PS": case "SY": code = "ar-Levantine"; break;
                    case "AE": case "BH": case "KW": case "OM": case "QA": case "SA": code = "ar-Gulf"; break;
                    default: if (DECODERS.containsKey("ar-" + region)) code = "ar-" + region;
                }
                break;
        }
        // Never silently substitute the phone language, a secondary layout or Russian.
        return DECODERS.get(code);
    }
}
