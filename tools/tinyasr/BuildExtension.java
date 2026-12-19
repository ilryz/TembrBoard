import com.android.tools.smali.dexlib2.DexFileFactory;
import java.io.File;
public final class BuildExtension {
    public static void main(String[] args) throws Exception {
        DexFileFactory.writeDexFile(args[1], DexFileFactory.loadDexFile(new File(args[0]),null));
    }
}
