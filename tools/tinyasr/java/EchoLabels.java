package local.pixelboard.asr;

import java.util.Locale;

/** One immutable set of strings per session. A pack can serve several languages. */
final class EchoLabels {
    final Locale locale;
    final String start, listening, dictating, refining, hide, show, stop;

    private EchoLabels(String tag, String start, String listening, String dictating,
                       String refining, String hide, String show, String stop) {
        this.locale = Locale.forLanguageTag(tag);
        this.start = start;
        this.listening = listening;
        this.dictating = dictating;
        this.refining = refining;
        this.hide = hide;
        this.show = show;
        this.stop = stop;
    }

    static EchoLabels forDecoder(String decoder) {
        // Dialects share standard Arabic. Script-specific decoders are kept separate.
        String key = decoder.startsWith("ar-") ? "ar" : decoder;
        switch (key) {
            case "ru": return new EchoLabels("ru",
                    "Запуск", "Слушаю", "Диктовка", "Уточняю", "Свернуть клавиатуру", "Показать клавиатуру", "Завершить диктовку");
            case "en": return new EchoLabels("en",
                    "Starting", "Listening", "Dictating", "Refining", "Hide keyboard", "Show keyboard", "Stop dictation");
            case "uk": return new EchoLabels("uk",
                    "Запуск", "Слухаю", "Диктування", "Уточнюю", "Згорнути клавіатуру", "Показати клавіатуру", "Завершити диктування");
            case "be": return new EchoLabels("be",
                    "Запуск", "Слухаю", "Дыктоўка", "Удакладняю", "Згарнуць клавіятуру", "Паказаць клавіятуру", "Спыніць дыктоўку");
            case "bg": return new EchoLabels("bg",
                    "Стартиране", "Слушам", "Диктовка", "Уточнявам", "Скриване на клавиатурата", "Показване на клавиатурата", "Спиране на диктовката");
            case "sr": return new EchoLabels("sr",
                    "Покретање", "Слушам", "Диктирање", "Исправљам", "Сакриј тастатуру", "Прикажи тастатуру", "Заустави диктирање");
            case "sr_latn": return new EchoLabels("sr-Latn",
                    "Pokretanje", "Slušam", "Diktiranje", "Ispravljam", "Sakrij tastaturu", "Prikaži tastaturu", "Zaustavi diktiranje");
            case "hr": return new EchoLabels("hr",
                    "Pokretanje", "Slušam", "Diktiranje", "Ispravljam", "Sakrij tipkovnicu", "Prikaži tipkovnicu", "Zaustavi diktiranje");
            case "bs": return new EchoLabels("bs",
                    "Pokretanje", "Slušam", "Diktiranje", "Ispravljam", "Sakrij tastaturu", "Prikaži tastaturu", "Zaustavi diktiranje");
            case "sl": return new EchoLabels("sl",
                    "Zagon", "Poslušam", "Narekovanje", "Popravljam", "Skrij tipkovnico", "Prikaži tipkovnico", "Ustavi narekovanje");
            case "mk": return new EchoLabels("mk",
                    "Стартување", "Слушам", "Диктирање", "Поправам", "Скриј ја тастатурата", "Прикажи ја тастатурата", "Запри го диктирањето");
            case "pl": return new EchoLabels("pl",
                    "Uruchamianie", "Słucham", "Dyktowanie", "Poprawiam", "Ukryj klawiaturę", "Pokaż klawiaturę", "Zakończ dyktowanie");
            case "cs": return new EchoLabels("cs",
                    "Spouštění", "Poslouchám", "Diktování", "Opravuji", "Skrýt klávesnici", "Zobrazit klávesnici", "Ukončit diktování");
            case "sk": return new EchoLabels("sk",
                    "Spúšťanie", "Počúvam", "Diktovanie", "Opravujem", "Skryť klávesnicu", "Zobraziť klávesnicu", "Ukončiť diktovanie");
            case "de": return new EchoLabels("de",
                    "Starten", "Ich höre zu", "Diktat", "Korrigieren", "Tastatur ausblenden", "Tastatur einblenden", "Diktat beenden");
            case "fr": return new EchoLabels("fr",
                    "Démarrage", "À l’écoute", "Dictée", "Correction", "Masquer le clavier", "Afficher le clavier", "Arrêter la dictée");
            case "es": return new EchoLabels("es",
                    "Iniciando", "Escuchando", "Dictando", "Corrigiendo", "Ocultar teclado", "Mostrar teclado", "Detener dictado");
            case "it": return new EchoLabels("it",
                    "Avvio", "In ascolto", "Dettatura", "Correzione", "Nascondi tastiera", "Mostra tastiera", "Interrompi dettatura");
            case "pt": return new EchoLabels("pt",
                    "Iniciando", "Ouvindo", "Ditando", "Corrigindo", "Ocultar teclado", "Mostrar teclado", "Parar ditado");
            case "ro": return new EchoLabels("ro",
                    "Pornire", "Ascult", "Dictare", "Corectez", "Ascunde tastatura", "Arată tastatura", "Oprește dictarea");
            case "sq": return new EchoLabels("sq",
                    "Po filloj", "Po dëgjoj", "Diktim", "Po korrigjoj", "Fshih tastierën", "Shfaq tastierën", "Ndalo diktimin");
            case "el": return new EchoLabels("el",
                    "Εκκίνηση", "Ακούω", "Υπαγόρευση", "Διόρθωση", "Απόκρυψη πληκτρολογίου", "Εμφάνιση πληκτρολογίου", "Διακοπή υπαγόρευσης");
            case "hu": return new EchoLabels("hu",
                    "Indítás", "Figyelek", "Diktálás", "Javítás", "Billentyűzet elrejtése", "Billentyűzet megjelenítése", "Diktálás leállítása");
            case "fi": return new EchoLabels("fi",
                    "Käynnistys", "Kuuntelen", "Sanelu", "Korjaan", "Piilota näppäimistö", "Näytä näppäimistö", "Lopeta sanelu");
            case "et": return new EchoLabels("et",
                    "Käivitamine", "Kuulan", "Dikteerimine", "Parandan", "Peida klaviatuur", "Näita klaviatuuri", "Lõpeta dikteerimine");
            case "lt": return new EchoLabels("lt",
                    "Paleidžiama", "Klausau", "Diktavimas", "Taisau", "Slėpti klaviatūrą", "Rodyti klaviatūrą", "Baigti diktavimą");
            case "lv": return new EchoLabels("lv",
                    "Sākšana", "Klausos", "Diktēšana", "Laboju", "Paslēpt tastatūru", "Parādīt tastatūru", "Beigt diktēšanu");
            case "nl": return new EchoLabels("nl",
                    "Starten", "Ik luister", "Dicteren", "Corrigeren", "Toetsenbord verbergen", "Toetsenbord tonen", "Dicteren stoppen");
            case "sv": return new EchoLabels("sv",
                    "Startar", "Lyssnar", "Dikterar", "Korrigerar", "Dölj tangentbord", "Visa tangentbord", "Avsluta diktering");
            case "no-Bokmål": return new EchoLabels("nb",
                    "Starter", "Lytter", "Dikterer", "Retter", "Skjul tastatur", "Vis tastatur", "Stopp diktering");
            case "no-Nynorsk": return new EchoLabels("nn",
                    "Startar", "Lyttar", "Dikterer", "Rettar", "Skjul tastaturet", "Vis tastaturet", "Stopp diktering");
            case "da": return new EchoLabels("da",
                    "Starter", "Lytter", "Dikterer", "Retter", "Skjul tastatur", "Vis tastatur", "Stop diktering");
            case "is": return new EchoLabels("is",
                    "Ræsi", "Hlusta", "Upplestur", "Leiðrétti", "Fela lyklaborð", "Sýna lyklaborð", "Stöðva upplestur");
            case "af": return new EchoLabels("af",
                    "Begin", "Luister", "Dikteer", "Korrigeer", "Versteek sleutelbord", "Wys sleutelbord", "Stop diktee");
            case "tr": return new EchoLabels("tr",
                    "Başlatılıyor", "Dinliyorum", "Dikte", "Düzeltiyorum", "Klavyeyi gizle", "Klavyeyi göster", "Dikteyi durdur");
            case "az": return new EchoLabels("az",
                    "Başlayır", "Dinləyirəm", "Diktə", "Düzəldirəm", "Klaviaturanı gizlət", "Klaviaturanı göstər", "Diktəni dayandır");
            case "kk": return new EchoLabels("kk",
                    "Іске қосу", "Тыңдап тұрмын", "Диктант", "Түзетіп жатырмын", "Пернетақтаны жасыру", "Пернетақтаны көрсету", "Дауыспен енгізуді тоқтату");
            case "ky": return new EchoLabels("ky",
                    "Ишке кирүүдө", "Угуп жатам", "Үн менен терүү", "Оңдоп жатам", "Баскычтопту жашыруу", "Баскычтопту көрсөтүү", "Үн менен терүүнү токтотуу");
            case "uz-Latn": return new EchoLabels("uz-Latn",
                    "Boshlanmoqda", "Tinglayapman", "Ovozli kiritish", "Tuzatyapman", "Klaviaturani yashirish", "Klaviaturani ko‘rsatish", "Ovozli kiritishni to‘xtatish");
            case "uz-Cyrl": return new EchoLabels("uz-Cyrl",
                    "Бошланмоқда", "Тинглаяпман", "Овозли киритиш", "Тузатяпман", "Клавиатурани яшириш", "Клавиатурани кўрсатиш", "Овозли киритишни тўхтатиш");
            case "tt": return new EchoLabels("tt",
                    "Башлау", "Тыңлыйм", "Тавыш белән язу", "Төзәтәм", "Клавиатураны яшерү", "Клавиатураны күрсәтү", "Тавыш белән язуны туктату");
            case "ba": return new EchoLabels("ba",
                    "Башлау", "Тыңлайым", "Тауыш менән яҙыу", "Төҙәтәм", "Клавиатураны йәшереү", "Клавиатураны күрһәтеү", "Тауыш менән яҙыуҙы туҡтатыу");
            case "tk": return new EchoLabels("tk",
                    "Başlaýar", "Diňleýärin", "Ses bilen ýazmak", "Düzedýärin", "Klawiaturany gizle", "Klawiaturany görkez", "Ses bilen ýazmagy bes et");
            case "tg": return new EchoLabels("tg",
                    "Оғоз", "Гӯш мекунам", "Диктант", "Ислоҳ мекунам", "Пинҳон кардани клавиатура", "Нишон додани клавиатура", "Қатъи диктант");
            case "hy": return new EchoLabels("hy",
                    "Մեկնարկ", "Լսում եմ", "Թելադրություն", "Ուղղում եմ", "Թաքցնել ստեղնաշարը", "Ցույց տալ ստեղնաշարը", "Դադարեցնել թելադրությունը");
            case "ka": return new EchoLabels("ka",
                    "გაშვება", "გისმენთ", "კარნახი", "ვასწორებ", "კლავიატურის დამალვა", "კლავიატურის ჩვენება", "კარნახის შეწყვეტა");
            case "mn": return new EchoLabels("mn",
                    "Эхэлж байна", "Сонсож байна", "Дуугаар бичих", "Засаж байна", "Гарыг нуух", "Гарыг харуулах", "Дуугаар бичихийг зогсоох");
            case "am": return new EchoLabels("am",
                    "በመጀመር ላይ", "እያዳመጥኩ ነው", "በድምፅ መጻፍ", "በማረም ላይ", "የቁልፍ ሰሌዳውን ደብቅ", "የቁልፍ ሰሌዳውን አሳይ", "በድምፅ መጻፍ አቁም");
            case "ar": return new EchoLabels("ar",
                    "بدء التشغيل", "أستمع", "إملاء", "تصحيح", "إخفاء لوحة المفاتيح", "إظهار لوحة المفاتيح", "إيقاف الإملاء");
            case "he": return new EchoLabels("he",
                    "מפעיל", "מקשיב", "הכתבה", "מתקן", "הסתרת המקלדת", "הצגת המקלדת", "עצירת ההכתבה");
            case "fa": return new EchoLabels("fa",
                    "راه‌اندازی", "گوش می‌دهم", "دیکته", "اصلاح", "پنهان کردن صفحه‌کلید", "نمایش صفحه‌کلید", "توقف دیکته");
            case "ku-Kurmanji": return new EchoLabels("ku-Latn",
                    "Dest pê dike", "Guh didim", "Dîkte", "Sererast dikim", "Klavyeyê veşêre", "Klavyeyê nîşan bide", "Dîkteyê rawestîne");
            case "ku-Sorani": return new EchoLabels("ckb",
                    "دەستپێکردن", "گوێ دەگرم", "دیکتە", "ڕاستکردنەوە", "شاردنەوەی تەختەکلیل", "پیشاندانی تەختەکلیل", "وەستاندنی دیکتە");
            case "ur": return new EchoLabels("ur",
                    "آغاز", "سن رہا ہوں", "صوتی ٹائپنگ", "درستی", "کی بورڈ چھپائیں", "کی بورڈ دکھائیں", "صوتی ٹائپنگ روکیں");
            case "hi-Deva": case "hi": return new EchoLabels("hi",
                    "शुरू हो रहा है", "सुन रहा हूँ", "वॉइस टाइपिंग", "सुधार रहा हूँ", "कीबोर्ड छिपाएँ", "कीबोर्ड दिखाएँ", "वॉइस टाइपिंग रोकें");
            case "mr-Deva": case "mr": return new EchoLabels("mr",
                    "सुरू होत आहे", "ऐकत आहे", "आवाजाने टायपिंग", "सुधारत आहे", "कीबोर्ड लपवा", "कीबोर्ड दाखवा", "आवाजाने टायपिंग थांबवा");
            case "bn": return new EchoLabels("bn",
                    "শুরু হচ্ছে", "শুনছি", "ভয়েস টাইপিং", "সংশোধন করছি", "কীবোর্ড লুকান", "কীবোর্ড দেখান", "ভয়েস টাইপিং বন্ধ করুন");
            case "gu": return new EchoLabels("gu",
                    "શરૂ થઈ રહ્યું છે", "સાંભળું છું", "વૉઇસ ટાઇપિંગ", "સુધારી રહ્યો છું", "કીબોર્ડ છુપાવો", "કીબોર્ડ બતાવો", "વૉઇસ ટાઇપિંગ બંધ કરો");
            case "pa": return new EchoLabels("pa",
                    "ਸ਼ੁਰੂ ਹੋ ਰਿਹਾ ਹੈ", "ਸੁਣ ਰਿਹਾ ਹਾਂ", "ਵੌਇਸ ਟਾਈਪਿੰਗ", "ਸੁਧਾਰ ਰਿਹਾ ਹਾਂ", "ਕੀਬੋਰਡ ਲੁਕਾਓ", "ਕੀਬੋਰਡ ਦਿਖਾਓ", "ਵੌਇਸ ਟਾਈਪਿੰਗ ਰੋਕੋ");
            case "si": return new EchoLabels("si",
                    "ආරම්භ වෙමින්", "සවන් දෙමින්", "හඬින් ටයිප් කිරීම", "නිවැරදි කරමින්", "යතුරුපුවරුව සඟවන්න", "යතුරුපුවරුව පෙන්වන්න", "හඬින් ටයිප් කිරීම නවත්වන්න");
            case "or": return new EchoLabels("or",
                    "ଆରମ୍ଭ ହେଉଛି", "ଶୁଣୁଛି", "ଭଏସ୍ ଟାଇପିଂ", "ସଂଶୋଧନ କରୁଛି", "କୀବୋର୍ଡ୍ ଲୁଚାନ୍ତୁ", "କୀବୋର୍ଡ୍ ଦେଖାନ୍ତୁ", "ଭଏସ୍ ଟାଇପିଂ ବନ୍ଦ କରନ୍ତୁ");
            case "as": return new EchoLabels("as",
                    "আৰম্ভ হৈছে", "শুনি আছোঁ", "ভইচ টাইপিং", "শুধৰাই আছোঁ", "কীব’ৰ্ড লুকুৱাওক", "কীব’ৰ্ড দেখুৱাওক", "ভইচ টাইপিং বন্ধ কৰক");
            case "ta": return new EchoLabels("ta",
                    "தொடங்குகிறது", "கேட்கிறேன்", "குரல் தட்டச்சு", "திருத்துகிறேன்", "விசைப்பலகையை மறை", "விசைப்பலகையைக் காட்டு", "குரல் தட்டச்சை நிறுத்து");
            case "te": return new EchoLabels("te",
                    "ప్రారంభిస్తోంది", "వింటున్నాను", "వాయిస్ టైపింగ్", "సవరిస్తున్నాను", "కీబోర్డ్‌ను దాచు", "కీబోర్డ్‌ను చూపు", "వాయిస్ టైపింగ్ ఆపు");
            case "kn": return new EchoLabels("kn",
                    "ಪ್ರಾರಂಭವಾಗುತ್ತಿದೆ", "ಕೇಳುತ್ತಿದ್ದೇನೆ", "ಧ್ವನಿ ಟೈಪಿಂಗ್", "ತಿದ್ದುತ್ತಿದ್ದೇನೆ", "ಕೀಬೋರ್ಡ್ ಮರೆಮಾಡಿ", "ಕೀಬೋರ್ಡ್ ತೋರಿಸಿ", "ಧ್ವನಿ ಟೈಪಿಂಗ್ ನಿಲ್ಲಿಸಿ");
            case "ml": return new EchoLabels("ml",
                    "തുടങ്ങുന്നു", "കേൾക്കുന്നു", "ശബ്ദ ടൈപ്പിങ്", "തിരുത്തുന്നു", "കീബോർഡ് മറയ്ക്കുക", "കീബോർഡ് കാണിക്കുക", "ശബ്ദ ടൈപ്പിങ് നിർത്തുക");
            case "km": return new EchoLabels("km",
                    "កំពុងចាប់ផ្ដើម", "កំពុងស្ដាប់", "វាយតាមសំឡេង", "កំពុងកែតម្រូវ", "លាក់ក្ដារចុច", "បង្ហាញក្ដារចុច", "បញ្ឈប់ការវាយតាមសំឡេង");
            case "id": return new EchoLabels("id",
                    "Memulai", "Mendengarkan", "Dikte", "Mengoreksi", "Sembunyikan keyboard", "Tampilkan keyboard", "Hentikan dikte");
            case "ms": return new EchoLabels("ms",
                    "Bermula", "Mendengar", "Imlak", "Membetulkan", "Sembunyikan papan kekunci", "Tunjukkan papan kekunci", "Hentikan imlak");
            case "my": return new EchoLabels("my",
                    "စတင်နေသည်", "နားထောင်နေသည်", "အသံဖြင့်ရိုက်ခြင်း", "ပြင်ဆင်နေသည်", "ကီးဘုတ်ကို ဖျောက်ရန်", "ကီးဘုတ်ကို ပြရန်", "အသံဖြင့်ရိုက်ခြင်းကို ရပ်ရန်");
            case "th": return new EchoLabels("th",
                    "กำลังเริ่ม", "กำลังฟัง", "พิมพ์ด้วยเสียง", "กำลังแก้ไข", "ซ่อนแป้นพิมพ์", "แสดงแป้นพิมพ์", "หยุดพิมพ์ด้วยเสียง");
            case "lo": return new EchoLabels("lo",
                    "ກຳລັງເລີ່ມ", "ກຳລັງຟັງ", "ພິມດ້ວຍສຽງ", "ກຳລັງແກ້ໄຂ", "ເຊື່ອງແປ້ນພິມ", "ສະແດງແປ້ນພິມ", "ຢຸດພິມດ້ວຍສຽງ");
            case "vi": return new EchoLabels("vi",
                    "Đang bật", "Đang nghe", "Nhập bằng giọng nói", "Đang sửa", "Ẩn bàn phím", "Hiện bàn phím", "Dừng nhập bằng giọng nói");
            case "ko": return new EchoLabels("ko",
                    "시작 중", "듣는 중", "받아쓰기", "수정 중", "키보드 숨기기", "키보드 표시", "받아쓰기 중지");
            case "ja-Kana": case "ja-Hira": case "ja": return new EchoLabels("ja",
                    "起動中", "聞き取り中", "音声入力中", "修正中", "キーボードを隠す", "キーボードを表示", "音声入力を停止");
            case "yue": return new EchoLabels("yue-Hant",
                    "啟動中", "聆聽中", "語音輸入中", "修正中", "隱藏鍵盤", "顯示鍵盤", "停止語音輸入");
            case "zh-Hans": return new EchoLabels("zh-Hans",
                    "正在启动", "正在聆听", "语音输入中", "正在修正", "隐藏键盘", "显示键盘", "停止语音输入");
            case "zh-Hant": return new EchoLabels("zh-Hant",
                    "正在啟動", "正在聆聽", "語音輸入中", "正在修正", "隱藏鍵盤", "顯示鍵盤", "停止語音輸入");
            default: return forDecoder("en");
        }
    }
}
