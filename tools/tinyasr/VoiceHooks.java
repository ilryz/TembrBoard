import com.android.tools.smali.dexlib2.builder.MutableMethodImplementation;
import com.android.tools.smali.dexlib2.builder.instruction.*;
import com.android.tools.smali.dexlib2.iface.*;
import com.android.tools.smali.dexlib2.iface.instruction.*;
import com.android.tools.smali.dexlib2.iface.reference.*;
import com.android.tools.smali.dexlib2.immutable.*;
import com.android.tools.smali.dexlib2.immutable.reference.*;
import java.util.*;
import static com.android.tools.smali.dexlib2.Opcode.*;

/** 18.8.3 and PixelBoard 1.4.1 only. Reject changed call sites instead of guessing registers. */
final class VoiceHooks {
    static final String EXT="Lcom/akshaykadam/pixelboard/extension/";
    static final String ACTIVITY=EXT+"settings/GboardPatchesSettingsActivity;";
    static final String PANEL=EXT+"rambler/GboardRamblerVoiceSettingsFeature;";
    static final String RAMBLER=EXT+"rambler/GboardRamblerSettings;";
    static final String SCOPE=EXT+"rambler/GboardRambler1803OfficialSelectionRuntime;";
    static final String ADVANCED=EXT+"advancedvoice/GboardAdvancedVoiceSettings;";
    static final String FRAGMENT="Lcom/google/android/apps/inputmethod/latin/preference/VoiceSettingsFragment;";
    static final String ROW="Lcom/google/android/libraries/inputmethod/preferencewidgets/CustomSelectorWithWidgetPreference;";
    static final String PREF="Landroidx/preference/Preference;", GROUP="Landroidx/preference/PreferenceGroup;";
    static final String STATE="Landroidx/preference/TwoStatePreference;";
    static final String SELECTOR="Lcom/android/settingslib/widget/SelectorWithWidgetPreference;";
    static final String CTX="Landroid/content/Context;", STR="Ljava/lang/String;", OBJ="Ljava/lang/Object;";
    static final String SEQ="Ljava/lang/CharSequence;", BRIDGE="Llocal/pixelboard/asr/VoiceSettings;";
    static final Set<String> hosts=Set.of(ACTIVITY,PANEL,FRAGMENT);
    static final Set<String> applied=new HashSet<>();
    static final Map<String,Set<String>> dependencies=new HashMap<>();
    static void require(String owner,String... signatures) {
        dependencies.put(owner,new HashSet<>(Arrays.asList(signatures)));
    }
    static { reset(); }
    // Morphe Manager may reuse the same patch class loader for subsequent runs.
    static void reset() {
        applied.clear();
        dependencies.clear();
        require(RAMBLER, "isRamblerEnabled("+CTX+")Z","writeRamblerEnabled("+CTX+"Z)Z");
        require(SCOPE,"enterVoiceSettingsScope()V","exitVoiceSettingsScope()V");
        require(ADVANCED,"writeEnabled("+CTX+"Z)Z","writeBackend("+CTX+STR+")Z");
        require(EXT+"settings/GboardPatchesSettingsContract$RadioRow;","<init>("+SEQ+STR+"ZZLjava/lang/Runnable;)V");
        require(PREF,"j:"+CTX,"G:"+GROUP,"p:I","w:Z","P("+STR+")V","V("+SEQ+")V","n("+SEQ+")V","Q(I)V",
                "N(Landroid/graphics/drawable/Drawable;)V");
        require(GROUP,"l("+SEQ+")"+PREF,"an("+PREF+")V");
        require(STATE,"k(Z)V");
        require(SELECTOR,"c:Ldsq;");
        require("Ldsq;","a()V");
        require(ROW,"<init>("+CTX+"Landroid/util/AttributeSet;)V");
    }
    static String signature(MethodReference m) {
        return m.getName()+"("+String.join("",m.getParameterTypes())+")"+m.getReturnType();
    }
    static void check(ClassDef c) {
        Set<String> expected=dependencies.get(c.getType());
        if (expected==null) return;
        for (Method m:c.getMethods()) if ((m.getAccessFlags() & 1)!=0) expected.remove(signature(m));
        for (Field f:c.getFields()) if ((f.getAccessFlags() & 1)!=0) expected.remove(f.getName()+":"+f.getType());
    }
    static void verify() {
        for (var entry:dependencies.entrySet()) if (!entry.getValue().isEmpty())
            throw new IllegalStateException("Missing "+entry);
        if (!applied.equals(Set.of("rows","rambler","toggle","bind","stock","aK()V","aN()Z","footer")))
            throw new IllegalStateException("Incomplete voice hooks: "+applied);
        System.out.println("Verified voice controls "+applied);
    }
    static BuilderInstruction35c call(String name,List<String> args,String result,int first,int second,int third) {
        if (!applied.add(name)) throw new IllegalStateException("Ambiguous voice hook "+name);
        return new BuilderInstruction35c(INVOKE_STATIC,args.size(),first,second,third,0,0,
            new ImmutableMethodReference(BRIDGE,name,args,result));
    }
    static boolean invokes(Instruction i,String owner,String target) {
        if (!(i instanceof ReferenceInstruction ref) || !(ref.getReference() instanceof MethodReference m)) return false;
        return m.getDefiningClass().equals(owner) && signature(m).equals(target);
    }
    static BuilderInstruction35c scopeCall(String action) {
        return new BuilderInstruction35c(INVOKE_STATIC,0,0,0,0,0,0,
            new ImmutableMethodReference(SCOPE,action+"VoiceSettingsScope",List.of(),"V"));
    }
    // PixelBoard scopes its older Gboard selectors so switching away from Rambler
    // doesn't hide the selector. On 18.8.3 these are aN (layout) and aK (binding).
    static void settingsScope(MutableMethodImplementation b,String sig) {
        var ins=b.getInstructions();
        int end=ins.size()-1;
        var ret=ins.get(end);
        if (!b.getTryBlocks().isEmpty() || ret.getOpcode()!=(sig.equals("aN()Z") ? RETURN : RETURN_VOID)
                || !applied.add(sig)) throw new IllegalStateException("Unexpected selector "+sig);
        for (int i=0;i<end;i++) if (ins.get(i).getOpcode()==RETURN || ins.get(i).getOpcode()==RETURN_VOID
                || invokes(ins.get(i),SCOPE,"enterVoiceSettingsScope()V"))
            throw new IllegalStateException("Selector already scoped or changed");
        // Keep the original label on exit so all branches perform cleanup.
        b.replaceInstruction(end,scopeCall("exit"));
        b.addInstruction(ret);
        b.addInstruction(new BuilderInstruction11x(MOVE_EXCEPTION,0));
        b.addInstruction(scopeCall("exit"));
        b.addInstruction(new BuilderInstruction11x(THROW,0));
        b.addInstruction(0,scopeCall("enter"));
        b.addCatch(b.newLabelForIndex(1),b.newLabelForIndex(end+1),b.newLabelForIndex(end+3));
    }
    static Method edit(Method m) {
        String host=m.getDefiningClass(), sig=signature(m);
        if (m.getImplementation()==null) return m;
        boolean root=host.equals(ACTIVITY) && sig.equals("buildRootScreen()"+EXT+"settings/GboardPatchesSettingsContract$Screen;");
        boolean setup=host.equals(FRAGMENT) && sig.equals("aK()V");
        boolean layout=host.equals(FRAGMENT) && sig.equals("aN()Z");
        boolean content=host.equals(ACTIVITY) && m.getName().equals("buildContentView");
        boolean pick=host.equals(FRAGMENT) && sig.equals("aF(ZLqzm;"+ROW+ROW+")V");
        if (!(root || setup || layout || pick || content || host.equals(PANEL))) return m;
        MutableMethodImplementation b=new MutableMethodImplementation(m.getImplementation());
        int count=b.getRegisterCount();
        var ins=b.getInstructions();
        boolean changed=false;
        for (int i=0;i<ins.size();i++) {
            if (content && ins.get(i) instanceof BuilderInstruction21c text && text.getOpcode()==CONST_STRING
                    && text.getReference() instanceof StringReference value && value.getString().equals("PixelBoard ")) {
                if (!applied.add("footer")) throw new IllegalStateException("Ambiguous footer");
                b.replaceInstruction(i,new BuilderInstruction21c(CONST_STRING,text.getRegisterA(),
                        new ImmutableStringReference("TembrBoard v9 · PixelBoard ")));
                changed=true;
                continue;
            }
            if (!(ins.get(i) instanceof BuilderInstruction35c app)) continue;
            if (root && count==32 && invokes(app,EXT+"settings/GboardPatchesSettingsContract$Section;",
                    "<init>("+STR+"Ljava/util/List;)V") && app.getRegisterC()==3 && app.getRegisterD()==4
                    && app.getRegisterE()==1 && i>=3 && ins.get(i-3) instanceof ReferenceInstruction ref
                    && ref.getReference() instanceof FieldReference field
                    && field.getName().equals("gboard_patches_section_rambler_voice")
                    && ins.get(i-1).getOpcode()==MOVE_RESULT_OBJECT) {
                // Replace the title lookup with a call returning the label and updating the list.
                b.replaceInstruction(i-2,call("rows",List.of("Landroid/app/Activity;","Ljava/util/List;"),STR,0,1,0));
            } else if (setup && count==12 && invokes(app,STATE,"k(Z)V") && app.getRegisterC()==4
                    && i>=2 && invokes(ins.get(i-2),STATE,"k(Z)V")
                    && ((FiveRegisterInstruction)ins.get(i-2)).getRegisterC()==3) {
                b.addInstruction(i+1,call("bind",List.of(OBJ,OBJ),"V",3,4,0));
            } else if (pick && count==5 && invokes(app,"Lcgm;","q(IZ)V")
                    && app.getRegisterC()==2 && app.getRegisterE()==1) {
                // Before the stock method inverts v1 to update the Standard radio.
                b.addInstruction(i+1,call("stock",List.of("Z",OBJ,OBJ),"V",1,3,4));
            } else if (host.equals(PANEL) && invokes(app,RAMBLER,"isRamblerEnabled("+CTX+")Z")) {
                b.replaceInstruction(i,call("rambler",List.of(CTX),"Z",app.getRegisterC(),0,0));
            } else if (host.equals(PANEL) && invokes(app,RAMBLER,"writeRamblerEnabled("+CTX+"Z)Z")) {
                b.replaceInstruction(i,call("toggle",List.of(CTX,"Z"),"Z",app.getRegisterC(),app.getRegisterD(),0));
            } else continue;
            changed=true;
        }
        if (layout || setup) settingsScope(b,sig);
        else if (!changed) return m;
        return new ImmutableMethod(host,m.getName(),m.getParameters(),m.getReturnType(),m.getAccessFlags(),
                m.getAnnotations(),m.getHiddenApiRestrictions(),b);
    }
}
