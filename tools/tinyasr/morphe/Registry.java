// SPDX-License-Identifier: GPL-3.0-or-later
import org.objectweb.asm.*;
import java.nio.file.*;
import java.util.Set;

/** Link PixelBoard as dependencies of a single, version-specific public patch. */
public final class Registry {
    public static void main(String[] args) throws Exception {
        ClassReader original = new ClassReader(Files.readAllBytes(Path.of(args[0])));
        ClassWriter writer = new ClassWriter(original, 0);
        Set<String> getters = Set.of("getGboardAdvancedVoiceTypingPatch", "getGboardAiWritingToolsPatch",
                "getGboardPackageRenamePatch", "getGboardSignatureBypassPatch");
        int[] seen = new int[2];
        original.accept(new ClassVisitor(Opcodes.ASM9,writer) {
            @Override public MethodVisitor visitMethod(int access,String name,String desc,String signature,String[] exceptions) {
                if (getters.contains(name) && desc.equals("()Lapp/morphe/patcher/patch/ResourcePatch;")) {
                    seen[0]++;
                    access &= ~Opcodes.ACC_PUBLIC;
                }
                MethodVisitor out = super.visitMethod(access,name,desc,signature,exceptions);
                return new MethodVisitor(Opcodes.ASM9,out) {
                    @Override public void visitLdcInsn(Object value) {
                        if ("PixelBoard".equals(value)) { value="TembrBoard"; seen[1]++; }
                        super.visitLdcInsn(value);
                    }
                };
            }
        }, 0);
        if (seen[0]!=4 || seen[1]!=3) throw new IllegalStateException("PixelBoard registry changed");
        Files.write(Path.of(args[1]),writer.toByteArray());
    }
}
