import com.android.tools.smali.dexlib2.DexFileFactory;
import com.android.tools.smali.dexlib2.builder.Label;
import com.android.tools.smali.dexlib2.builder.MutableMethodImplementation;
import com.android.tools.smali.dexlib2.builder.instruction.*;
import com.android.tools.smali.dexlib2.iface.*;
import com.android.tools.smali.dexlib2.immutable.*;
import com.android.tools.smali.dexlib2.immutable.reference.*;
import java.io.File;
import java.util.*;
import static com.android.tools.smali.dexlib2.Opcode.*;

/** Applies only to PixelBoard 1.4.1 on the 18.8.3 ARM64 base. No resource changes. */
public final class Hook {
    static final String IME="Landroid/inputmethodservice/InputMethodService;";
    static final String INSETS="Landroid/inputmethodservice/InputMethodService$Insets;";
    static final String OWNER="Lpki;", BRIDGE="Llocal/pixelboard/asr/Dictation;";
    static final Set<String> targets=Set.of("ay(Lojj;)Z", "onFinishInput()V",
        "onFinishInputView(Z)V", "onWindowHidden()V", "onDestroy()V",
        "onViewClicked(Z)V", "onStartInput(Landroid/view/inputmethod/EditorInfo;Z)V",
        "onStartInputView(Landroid/view/inputmethod/EditorInfo;Z)V", "onComputeInsets("+INSETS+")V");
    static final Set<String> found=new HashSet<>();
    static final String THEME="Lcom/akshaykadam/pixelboard/extension/keyboard/KeyboardThemeColors;";
    static final Map<String,String> languageMethods=Map.of(
        "Laakf;", "l()Lpho;", "Lpho;", "i()Lskw;", "Lskw;", "t()Ljava/util/Locale;");

    static void checkLanguage(ClassDef c, Set<String> verified) {
        String signature=languageMethods.get(c.getType());
        if (signature==null || (c.getAccessFlags() & 1)==0) return;
        int flags = c.getType().equals("Laakf;") ? 9 : 1;
        for (Method m:c.getMethods()) {
            if (signature.equals(m.getName()+"("+String.join("",m.getParameterTypes())+")"+m.getReturnType())
                    && (m.getAccessFlags() & 9)==flags) verified.add(c.getType());
        }
    }

    static Method edit(Method m) {
        String signature=m.getName()+"("+String.join("",m.getParameterTypes())+")"+m.getReturnType();
        if (!targets.contains(signature)) return m;
        if (!found.add(signature)) throw new IllegalStateException("Duplicate "+signature);
        MutableMethodImplementation b=new MutableMethodImplementation(m.getImplementation());
        int receiver=b.getRegisterCount()-1-m.getParameterTypes().size();
        if (m.getName().equals("ay")) {
            if (receiver<4) throw new IllegalStateException("Unexpected dispatch registers");
            // v0..v3 are locals. Branch directly to the intact stock dispatch for every unhandled event.
            Label stock=b.newLabelForIndex(0);
            int i=0;
            b.addInstruction(i++,new BuilderInstruction22x(MOVE_OBJECT_FROM16,1,receiver+1));
            b.addInstruction(i++,new BuilderInstruction21t(IF_EQZ,1,stock));
            b.addInstruction(i++,new BuilderInstruction35c(INVOKE_VIRTUAL,1,1,0,0,0,0,
                new ImmutableMethodReference("Lojj;","g",List.of(),"Lqey;")));
            b.addInstruction(i++,new BuilderInstruction11x(MOVE_RESULT_OBJECT,1));
            b.addInstruction(i++,new BuilderInstruction21t(IF_EQZ,1,stock));
            b.addInstruction(i++,new BuilderInstruction22c(IGET,2,1,
                new ImmutableFieldReference("Lqey;","c","I")));
            b.addInstruction(i++,new BuilderInstruction22c(IGET_OBJECT,3,1,
                new ImmutableFieldReference("Lqey;","e","Ljava/lang/Object;")));
            b.addInstruction(i++,new BuilderInstruction22x(MOVE_OBJECT_FROM16,0,receiver));
            b.addInstruction(i++,new BuilderInstruction35c(INVOKE_STATIC,3,0,2,3,0,0,
                new ImmutableMethodReference(BRIDGE,"key",List.of(IME,"I","Ljava/lang/Object;"),"Z")));
            b.addInstruction(i++,new BuilderInstruction11x(MOVE_RESULT,0));
            b.addInstruction(i++,new BuilderInstruction21t(IF_EQZ,0,stock));
            b.addInstruction(i,new BuilderInstruction11x(RETURN,0));
        } else if (m.getName().equals("onComputeInsets")) {
            // Stock code calculates its window geometry first. Replacing the return
            // keeps branches targeting the original return on the same path.
            if (receiver != 19) throw new IllegalStateException("Unexpected insets registers");
            int end=-1;
            for (int i=0;i<b.getInstructions().size();i++) {
                if (b.getInstructions().get(i).getOpcode()!=RETURN_VOID) continue;
                if (end!=-1) throw new IllegalStateException("Ambiguous insets exit");
                end=i;
            }
            if (end<0) throw new IllegalStateException("Missing insets exit");
            b.replaceInstruction(end,new BuilderInstruction3rc(INVOKE_STATIC_RANGE,receiver,2,
                new ImmutableMethodReference(BRIDGE,"insets",List.of(IME,INSETS),"V")));
            b.addInstruction(end+1,new BuilderInstruction10x(RETURN_VOID));
        } else if (m.getName().equals("onStartInputView")) {
            b.addInstruction(0,new BuilderInstruction3rc(INVOKE_STATIC_RANGE,receiver,2,
                new ImmutableMethodReference(BRIDGE,"warm",List.of(IME,"Landroid/view/inputmethod/EditorInfo;"),"V")));
        } else {
            b.addInstruction(0,new BuilderInstruction3rc(INVOKE_STATIC_RANGE,receiver,1,
                new ImmutableMethodReference(BRIDGE,"detach",List.of(IME),"V")));
        }
        return new ImmutableMethod(m.getDefiningClass(),m.getName(),m.getParameters(),
            m.getReturnType(),m.getAccessFlags(),m.getAnnotations(),m.getHiddenApiRestrictions(),b);
    }

    public static void main(String[] args) throws Exception {
        var container=DexFileFactory.loadDexContainer(new File(args[0]),null);
        int matched=0;
        Set<String> languageVerified=new HashSet<>();
        Set<String> palette=new HashSet<>(Set.of("extractKeyboardBackgroundColor(Landroid/view/View;)I",
            "extractKeyFillColor(Landroid/view/View;I)I","extractForegroundColor(Landroid/view/View;)I"));
        Map<String,List<ClassDef>> modified=new LinkedHashMap<>();
        ClassDef voiceFragment=null;
        String settingsDex=null;
        for (String name:container.getDexEntryNames()) {
            var dex=container.getEntry(name).getDexFile();
            boolean changed=false;
            List<ClassDef> classes=new ArrayList<>();
            for (ClassDef c:dex.getClasses()) {
                checkLanguage(c,languageVerified);
                VoiceHooks.check(c);
                if (THEME.equals(c.getType()) && (c.getAccessFlags() & 1)!=0) {
                    for (Method m:c.getMethods()) if ((m.getAccessFlags() & 9)==9)
                        palette.remove(m.getName()+"("+String.join("",m.getParameterTypes())+")"+m.getReturnType());
                }
                if (c.getType().equals(BRIDGE)) throw new IllegalArgumentException("Already patched");
                boolean ime=OWNER.equals(c.getType());
                if (!ime && !VoiceHooks.hosts.contains(c.getType())) { classes.add(c); continue; }
                if (ime) {
                    if (!IME.equals(c.getSuperclass())) throw new IllegalStateException("IME base changed");
                    matched++;
                }
                List<Method> methods=new ArrayList<>();
                for (Method m:c.getMethods()) methods.add(ime ? edit(m) : VoiceHooks.edit(m));
                ClassDef rewritten=new ImmutableClassDef(c.getType(),c.getAccessFlags(),c.getSuperclass(),
                        c.getInterfaces(),c.getSourceFile(),c.getAnnotations(),c.getFields(),methods);
                if (VoiceHooks.ACTIVITY.equals(c.getType())) settingsDex=name;
                if (VoiceHooks.FRAGMENT.equals(c.getType())) voiceFragment=rewritten;
                else classes.add(rewritten);
                changed=true;
            }
            if (changed) modified.put(name,classes);
        }
        VoiceHooks.verify();
        if (!found.equals(targets)) throw new IllegalStateException("Missing entry point: "+found);
        if (matched!=1) throw new IllegalStateException("Missing or ambiguous IME");
        if (!palette.isEmpty()) throw new IllegalStateException("Missing PixelBoard theme API "+palette);
        System.out.println("PixelBoard keyboard background, key and foreground methods verified");
        if (!languageVerified.equals(languageMethods.keySet()))
            throw new IllegalStateException("Missing active keyboard language methods: "+languageVerified);
        System.out.println("Active keyboard language methods OK: "+languageVerified);
        // The original classes3.dex already uses all 65,536 method references.
        // Place the edited fragment in the same dex as the other settings hooks.
        modified.get(settingsDex).add(Objects.requireNonNull(voiceFragment));
        for (var entry:modified.entrySet()) {
            String name=entry.getKey();
            var opcodes=container.getEntry(name).getDexFile().getOpcodes();
            DexFileFactory.writeDexFile(new File(args[1],name).toString(),new ImmutableDexFile(opcodes,entry.getValue()));
            System.out.println("Rebuilt "+name+" ("+entry.getValue().size()+" classes)");
        }
    }
}
