package local.pixelboard.asr;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

public final class LanguageTest {
    private static void check(boolean ok) { if (!ok) throw new AssertionError(); }
    private static ModelCatalog by(String tag) { return ModelCatalog.match(Locale.forLanguageTag(tag)); }

    private static void maps() {
        String bases = "af am ar as az ba be bg bn bs cs da de el en es et fa fi fr gu he hi hr hu hy id "
            + "is it ja ka kk km kn ko ku ky lo lt lv mk ml mn mr ms my nl no or pa pl pt ro ru si sk sl "
            + "sq sr sv ta te tg th tk tr tt uk ur uz vi yue zh";
        Set<ModelCatalog.Pack> packs = new HashSet<>();
        for (String base : bases.split(" ")) {
            ModelCatalog entry = by(base);
            check(entry != null && entry.pack.blob.matches("[0-9a-f]{40}"));
            EchoLabels labels = EchoLabels.forDecoder(entry.decoder);
            check(base.equals("en") == labels.locale.getLanguage().equals("en"));
            for (String value : new String[]{labels.start, labels.listening, labels.dictating, labels.refining,
                    labels.hide, labels.show, labels.stop}) check(!value.isBlank());
            check(entry.pack.bytes >= 30_000_000 && entry.pack.bytes < 40_000_000);
            check(entry.pack.bundled() == Set.of("en","ru","uk").contains(base));
            packs.add(entry.pack);
        }
        check(packs.size() == 37);
        check(EchoLabels.forDecoder(by("en-GB").decoder).dictating.equals("Dictating"));
        check(EchoLabels.forDecoder(by("en-US").decoder).listening.equals("Listening"));
        check(EchoLabels.forDecoder(by("uk-UA").decoder).listening.equals("Слухаю"));
        check(EchoLabels.forDecoder(by("ru-RU").decoder).listening.equals("Слушаю"));
        check(EchoLabels.forDecoder(by("sr-Latn-RS").decoder).listening.equals("Slušam"));
        check(EchoLabels.forDecoder(by("sr-Cyrl-RS").decoder).listening.equals("Слушам"));
        check(!EchoLabels.forDecoder(by("zh-CN").decoder).start.equals(EchoLabels.forDecoder(by("zh-TW").decoder).start));
        check(!EchoLabels.forDecoder(by("uz-Cyrl").decoder).start.equals(EchoLabels.forDecoder(by("uz-Latn").decoder).start));
        System.out.println("PASS: Echo labels follow language and script for 73 base language codes");
        check(by("en-GB").pack == by("ru-RU").pack && by("uk-UA").pack == by("en-US").pack);
        check(by("de-AT").pack == by("fr-CA").pack && by("es-419").pack == by("pt-BR").pack);
        check(by("bn-BD").pack.name.equals("bn") && by("fa-IR").pack.name.equals("fa"));
        check(by("fi-FI").pack.name.equals("hu-fi-et"));
        for (String pair : ("ru-RU:ru en-GB:en uk-UA:uk sr-Latn-RS:sr_latn sr-Cyrl-RS:sr "
                + "zh-CN:zh-Hans zh-TW:zh-Hant zh-Hans-HK:zh-Hans zh-Hant:zh-Hant yue-HK:yue "
                + "uz-Cyrl-UZ:uz-Cyrl uz-UZ:uz-Latn he-IL:he iw-IL:he in-ID:id "
                + "ar-EG:ar-EG ar-LB:ar-Levantine ar-SA:ar-Gulf ar-001:ar ar-IQ:ar-IQ "
                + "ckb-IQ:ku-Sorani kmr-TR:ku-Kurmanji ku-Arab-IQ:ku-Sorani ja-Kana-JP:ja-Kana "
                + "hi-Deva:hi-Deva mr-IN:mr nb-NO:no-Bokmål nn-NO:no-Nynorsk").split(" ")) {
            String[] parts = pair.split(":");
            check(by(parts[0]).decoder.equals(parts[1]));
        }
        check(ModelCatalog.match(null)==null && by("und")==null && by("eo-001")==null);
        System.out.println("PASS: 73 base language codes, 37 ASR packs, layout variants and unsupported languages");
    }

    private static void rejected(Path dir, ModelCatalog.Pack pack, byte[] bad) throws IOException {
        try {
            ModelStore.install(dir.toFile(), pack, new ByteArrayInputStream(bad));
            throw new AssertionError("Corrupt model accepted");
        } catch (IOException expected) {
            check(dir.toFile().list().length == 0);
        }
    }

    private static void verifySession(long models, String tag) {
        long session = Engine.start(models, by(tag).decoder);
        check(session != 0);
        try {
            Engine.events(session, new short[1280], 1280);
            Engine.events(session, null, 0);
        } finally { Engine.end(session); }
    }

    public static void main(String[] args) throws Exception {
        maps();
        if (args.length == 0) return;
        byte[] raw = Files.readAllBytes(Path.of(args[0]));
        ModelCatalog.Pack pack = by("ru-RU").pack;
        Path dir = Files.createTempDirectory("asr-test");
        File model = ModelStore.file(dir.toFile(), pack);
        try {
            rejected(dir, pack, new byte[7]);
            raw[0] ^= 1;
            rejected(dir, pack, raw);
            raw[0] ^= 1;
            ModelStore.install(dir.toFile(),pack,new ByteArrayInputStream(raw));
            check(model.isFile() && dir.toFile().list().length == 1);
            long models = Engine.load(model.getAbsolutePath(), args[1]);
            check(models != 0);
            try {
                for (String tag : new String[]{"ru-RU", "en-US", "uk-UA", "ru"}) verifySession(models,tag);
                check(Engine.start(models,"fr") == 0);
            } finally { Engine.unload(models); }
            System.out.println("PASS: bad hash and truncated download rejected, atomic install and JNI ru/en/uk/ru, wrong pack refused");
        } finally {
            model.delete();
            Files.delete(dir);
        }
        if (args.length == 3) {
            ModelCatalog.Pack french = by("fr").pack;
            dir = Files.createTempDirectory("asr-test");
            model = ModelStore.file(dir.toFile(), french);
            try {
                try (InputStream in = Files.newInputStream(Path.of(args[2]))) {
                    ModelStore.install(dir.toFile(), french, in);
                }
                long models = Engine.load(model.getAbsolutePath(), args[1]);
                check(models != 0);
                try {
                    verifySession(models, "de-CH");
                    verifySession(models, "fr-CA");
                    check(Engine.start(models,"ru") == 0);
                } finally { Engine.unload(models); }
                System.out.println("PASS: extra fr-de model installed, JNI de/fr, wrong pack refused");
            } finally {
                model.delete();
                Files.delete(dir);
            }
        }
    }
}
