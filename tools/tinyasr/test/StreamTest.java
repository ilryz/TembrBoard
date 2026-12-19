package local.pixelboard.asr;

import java.nio.file.*;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

public final class StreamTest {
    static final class Field implements LiveEditor.Port {
        String text = "Заметка: — конец";
        int pos = 8, from = -1;
        boolean reject, selected;
        int writes, batch;
        public LiveEditor.Snapshot snapshot() {
            return selected ? null : new LiveEditor.Snapshot(text, 0, pos);
        }
        public boolean finish() { from = -1; return true; }
        public void begin() { batch++; }
        public void end() { batch--; }
        public boolean selectDraft(int a, int b) {
            if (reject || b != pos) return false;
            from = a;
            return true;
        }
        public boolean preview(String words) {
            int p = from < 0 ? pos : from;
            text = text.substring(0,p) + words + text.substring(pos);
            from = p; pos = p + words.length(); writes++;
            return true;
        }
        public boolean commit(String words) { preview(words); return finish(); }
    }
    static void check(boolean ok) { if (!ok) throw new AssertionError(); }
    static void checkAudio() throws Exception {
        EchoAudio q=new EchoAudio();
        short[] mic=new short[EchoAudio.CAPTURE_BLOCK], frame=new short[EchoAudio.DECODE_BLOCK];
        int sent=0, seen=0;
        for(int i=0;i<910;i++){
            for(int j=0;j<mic.length;j++)mic[j]=(short)sent++;
            check(q.push(mic,mic.length));
            if(i%4==3 && i>10) {
                check(q.read(frame)==frame.length);
                for(short value:frame)check(value==(short)seen++);
            }
        }
        for(int j=0;j<83;j++)mic[j]=(short)sent++;
        check(q.push(mic,83));
        q.end(false);
        for(int n;(n=q.read(frame))>0;)for(int j=0;j<n;j++)check(frame[j]==(short)seen++);
        check(sent==seen && !q.push(mic,1));
        EchoAudio pending=new EchoAudio();
        java.util.concurrent.FutureTask<Integer> blocked=new java.util.concurrent.FutureTask<>(()->pending.read(frame));
        new Thread(blocked).start();
        pending.discard();
        check(blocked.get(2,java.util.concurrent.TimeUnit.SECONDS)==0);
        System.out.println("PASS: capture runs independently, wraparound, stop flush, cancellation, no dropped tail");
    }
    static void checkSignal() {
        short[] silence = {0,0,32000,-32000};
        short[] voice = {12000,-12000,15000,-15000};
        check(EchoSignal.amplitude(silence,2)==0);
        check(EchoSignal.amplitude(new short[]{1200,1200,1200},3)==0);
        check(EchoSignal.amplitude(new short[]{Short.MIN_VALUE,Short.MAX_VALUE},2)==255);
        check(EchoSignal.amplitude(voice,voice.length)==255);
        EchoSignal sig=new EchoSignal();
        sig.accept(voice,voice.length,1000);
        float rise=sig.step(1000);
        check(rise>0 && rise<1 && sig.speaking(1000));
        float peak=sig.step(1080);
        check(peak>rise);
        sig.accept(silence,2,1090);
        float fall=sig.step(1130);
        check(fall>0 && fall<peak);
        check(sig.step(1600)<fall && !sig.speaking(1600));
        check(EchoSignal.revised("Довольно-таки неприятно","Довольно-таки неплохо работает"));
        check(!EchoSignal.revised("Привет","Привет, я дома"));
        check(!EchoSignal.revised("буду дома.", " Буду дома!"));
        check(!EchoSignal.revised("Я буду","Я буду"));
        System.out.println("PASS: Echo PCM amplitude, silence, DC rejection, attack, decay and correction detection");
    }
    static String draft(String s) {
        return "[{\"type\":\"partial\",\"open\":[],\"tail\":[{\"text\":\""+s+"\"}]}]";
    }
    static String commit(String s) {
        return "[{\"type\":\"commit\",\"words\":[{\"text\":\""+s+"\"}]}]";
    }

    static void checkEndings() throws Exception {
        for (String[] pair : new String[][] {
                {"Завтра.", "Завтра"}, {"Уже здесь?", "Уже здесь?"}, {"Привет!", "Привет!"},
                {"Версия 1.4.1.", "Версия 1.4.1"}, {"Да. Конечно.", "Да. Конечно"},
                {"Hello.", "Hello"}, {"你好。", "你好"}, {"Привіт!", "Привіт!"},
                {"नमस्ते।", "नमस्ते"}, {"سلام۔", "سلام"}, {"你好？", "你好？"},
                {"Стой...", "Стой..."}, {"Мы дома", "Мы дома"}, {"Слово. ", "Слово"}}) {
            for (int mode=0; mode<3; mode++) {
                Field f = new Field();
                LiveEditor ed = new LiveEditor(f);
                Transcript t = new Transcript(ed.needSpace);
                check(ed.render(t.decode(draft(pair[0]),false)));
                if (mode==1) check(ed.render(t.decode(commit(pair[0]),false)));
                check(ed.render(t.decode(mode==0 ? commit(pair[0]) : "[]",true)));
                ed.close();
                check(f.from==-1 && f.text.equals("Заметка: " + pair[1] + " — конец"));
            }
        }
        Field f = new Field();
        LiveEditor ed = new LiveEditor(f);
        Transcript t = new Transcript(ed.needSpace);
        check(ed.render(t.decode(commit("Первое."),false)));
        check(f.text.equals("Заметка: Первое — конец"));
        check(ed.render(t.decode(draft("Шум."),false)));
        check(f.text.equals("Заметка: Первое. Шум — конец"));
        check(ed.render(t.decode("[]",false)));
        check(ed.render(t.decode(draft(""),false)));
        check(f.text.equals("Заметка: Первое — конец"));
        check(ed.render(t.decode(draft("Второе."),false)));
        check(ed.render(t.decode(commit("Второе."),false)));
        check(ed.render(t.decode(commit("Третье."),true)));
        ed.close();
        check(f.text.equals("Заметка: Первое. Второе. Третье — конец"));
        f = new Field(); f.text="Вручную."; f.pos=f.text.length();
        ed = new LiveEditor(f); t = new Transcript(ed.needSpace);
        check(ed.render(t.decode("[]",true)));
        ed.close();
        check(f.text.equals("Вручную.") && f.writes==0);
        System.out.println("PASS: terminal periods, early and late stops, pauses, withdrawn preview, punctuation, pre-existing text");
    }
    static void checkCases() throws Exception {
        Field f = new Field();
        LiveEditor ed = new LiveEditor(f);
        Transcript t = new Transcript(ed.needSpace);
        check(ed.render(t.decode(draft("Я буду дамой"), false)));
        f.from = -1; // Host forgot composing region.
        check(ed.render(t.decode(draft("Я буду дома"), false)));
        check(f.text.equals("Заметка: Я буду дома — конец"));
        check(ed.render(t.decode(draft("Я буду дома"), false)) && f.writes == 2);
        check(ed.render(t.decode("[{\"type\":\"commit\",\"words\":[{\"text\":\"Я буду дома.\"}]},"
                + "{\"type\":\"partial\",\"open\":[{\"text\":\"В\"}],\"tail\":[{\"text\":\"пять\"}]}]", false)));
        check(f.text.equals("Заметка: Я буду дома. В пять — конец"));
        check(ed.render(t.decode(draft("В шесть"), false)));
        check(ed.render(t.decode("[{\"type\":\"commit\",\"words\":[{\"text\":\"В шесть\"},{\"text\":\"!\",\"join\":true}]},"
                + "{\"type\":\"partial\",\"open\":[],\"tail\":[]}]", true)));
        ed.close();
        check(f.text.equals("Заметка: Я буду дома. В шесть! — конец"));
        check(f.batch == 0 && !ed.render(new Transcript.Update("Лишнее","")));
        for (int i=0; i<5; i++) {
            f = new Field();
            ed = new LiveEditor(f);
            check(ed.render(new Transcript.Update(""," Привет")));
            if (i==0) f.pos--;
            if (i==1) f.text = f.text.replace("Привет","пРиВеТ");
            if (i==2) f.selected=true;
            if (i==3) f.reject=true;
            if (i==4) f.text=f.text.replace("конец","текст");
            String before=f.text;
            check(!ed.render(new Transcript.Update(" Ошибка","")));
            check(f.text.equals(before) && f.batch == 0);
        }
        f=new Field(); ed=new LiveEditor(f); t=new Transcript(ed.needSpace);
        check(ed.render(t.decode(draft("Шум"),false)));
        check(ed.render(t.decode("[{\"type\":\"partial\",\"open\":[],\"tail\":[]}]",false)));
        check(f.text.equals("Заметка: — конец"));
        System.out.println("PASS: corrections, selection, cursor, suffix, changed text, refusal, duplicate, close, withdrawal");
    }
    public static void main(String[] args) throws Exception {
        checkAudio();
        checkSignal();
        checkCases();
        checkEndings();
        if (args.length==0) return;
        long m = Engine.load(args[0],args[1]); check(m!=0);
        long s = Engine.start(m,"ru"); check(s!=0);
        ByteBuffer pcm = ByteBuffer.wrap(Files.readAllBytes(Paths.get(args[2]))).order(ByteOrder.LITTLE_ENDIAN);
        short[] frame = new short[1280];
        Field f = new Field();
        LiveEditor ed = new LiveEditor(f);
        Transcript t = new Transcript(ed.needSpace);
        int changes=0, commits=0, edits=0;
        String old = "";
        for (;;) {
            boolean done = !pcm.hasRemaining();
            int n=0;
            while (pcm.hasRemaining() && n<frame.length) frame[n++]=pcm.getShort();
            String raw = Engine.events(s, done ? null : frame, n);
            Transcript.Update u=t.decode(raw,done);
            if (u!=null) {
                check(ed.render(u));
                check(f.text.startsWith("Заметка:") && f.text.endsWith(" — конец"));
                changes++;
                if (!u.fixed.isEmpty()) commits++;
                String line=f.text.substring(8, f.pos);
                if (!line.startsWith(old)) edits++;
                System.out.printf("%5d ms  %s%n",pcm.position()/32,line);
                old=line;
            }
            if (done) break;
        }
        ed.close(); Engine.end(s);
        Engine.unload(m);
        check(changes>=2 && commits>0 && edits>0 && f.from==-1);
        System.out.printf("PASS: %d updates, %d commits, %d revisions%n", changes,commits,edits);
    }
}
