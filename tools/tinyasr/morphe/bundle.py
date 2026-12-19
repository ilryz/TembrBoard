# SPDX-License-Identifier: GPL-3.0-or-later
"""Build a dual JVM/Android patch bundle locally. Never accept or embed a Gboard APK."""
from pathlib import Path
from zipfile import ZipFile, ZIP_DEFLATED, ZIP_STORED
import hashlib, json, os, re, subprocess, sys
D = Path(__file__).resolve().parents[1]
ROOT = D.parents[1]
sys.path.insert(0,str(D))
import notices

mode, tmp, upstream = sys.argv[1:]
W, A = Path(tmp), Path(upstream)
P = Path(os.environ["TB_PATCHER"])
cp = os.pathsep.join([str(W/"tools"),str(P),os.environ["TB_ASM"]])
registry = 'com/akshaykadam/pixelboard/patches/gboard/registry'
version = '1.4.1-tb9.1'
target = '18.8.3.1022711984-release-arm64-v8a'
old, new = b'com.akshaykadam.pixelboard', b'com.tembrboard.android.ime'
assert len(old)==len(new)
src = ROOT/'patches/PixelBoard.mpp'
assert hashlib.sha256(src.read_bytes()).hexdigest() == 'b38e919a4430ebd4e47b04c694817ffffe1314f7fe91062fe8a4fc17aa425026'

def stage():
    with ZipFile(src) as base, ZipFile(W/'base.jar','w') as dest:
        for name in base.namelist():
            if not name.endswith('.class'): continue
            data = re.sub(re.escape(old)+br'(?!\.extension\.)',new,base.read(name))
            if name == registry+'/GboardPatchRegistryKt.class':
                (W/'original.class').write_bytes(data)
                subprocess.run(['java','-cp',cp,'Registry',W/'original.class',W/'registry.class'],check=True)
                data = (W/'registry.class').read_bytes()
            dest.writestr(name,data)
        ext = base.read('extensions/pixelboard-patches.rve')
        (W/'input.dex').write_bytes(ext.replace(old,new))
        subprocess.run(['java','-cp',cp,'BuildExtension',W/'input.dex',W/'extension.dex'],check=True)
    # Share the tested edit routines with build-local.sh. Omit the desktop entry
    # point, and avoid Java 9+ collection factories on older Android runtimes.
    for file in ('Hook.java','VoiceHooks.java'):
        body=(D/file).read_text(encoding="utf-8")
        if file=='Hook.java':
            body=body.split('    public static void main(')[0]
            assert 'static Method edit(' in body
            body+=("""
    static Set<String> set(String... strings) { return new LinkedHashSet<>(Arrays.asList(strings)); }
    static Map<String,String> pairs(String... data) {
        Map<String,String> map = new HashMap<>();
        for (int i=0;i<data.length;i+=2) map.put(data[i],data[i+1]);
        return map;
    }
}
""")
        body=body.replace('List.of(', 'Arrays.asList(').replace('Set.of(', 'Hook.set(').replace('Map.of(', 'Hook.pairs(')
        (W/'generated'/file).write_text('package '+registry.replace('/','.')+';\n'+body,encoding='utf-8')

def classes():
    with ZipFile(W/'base.jar') as base, ZipFile(W/'all.jar','w') as jar:
        for name in base.namelist(): jar.writestr(name,base.read(name))
        for f in sorted((W/'add').rglob('*.class')):
            name=f.relative_to(W/'add').as_posix()
            assert name not in jar.namelist()
            jar.write(f,name)

def finish():
    dex, = (W/'android').glob('classes*.dex')
    manifest = [
        'Manifest-Version: 1.0','Name: TembrBoard','Description: TembrBoard voice input for Gboard ARM64.',
        'Version: '+version, 'Timestamp: 1797681600000', 'Author: TembrBoard contributors',
        'License: GPL-3.0-or-later','Patcher-Version: 2.9.0','','']
    entries = {'assets/tembrboard/'+name:data for name,data in notices.files()}
    entries['assets/tinyasr/LICENSE']=(A/'LICENSE').read_bytes()
    entries['assets/tinyasr/SOURCE.txt']=(
        'TembrBoard · PixelBoard 1.4.1 and TinyASR 27a9038. See assets/tembrboard/NOTICE.md.\n'
        'https://github.com/dkaraush/tinyasr/tree/27a9038d667b49350b529dfcadb45c210f98be75\n').encode()
    entries['lib/arm64-v8a/libpbtiny.so']=(W/'libpbtiny.so').read_bytes()
    for model,digest in {
        'en-ru-uk.tzf.gz':'5215d4e6c90b9c119f1267862d83833ba5b6ea9c28c5df4ebefe4265e26f2f53',
        'silero_vad.onnx.gz':'4f4fd094f7d05a852d037c5c190c91fd2c0b87047f4f788da63ad7322e7fbc13',
    }.items():
        data=(A/'models'/model).read_bytes()
        if hashlib.sha256(data).hexdigest()!=digest: raise ValueError(model)
        entries['assets/tinyasr/'+model]=data
    with ZipFile(src) as base, ZipFile(W/'all.jar') as jar, ZipFile(W/'final.mpp','w',compression=ZIP_DEFLATED) as z:
        z.writestr('META-INF/MANIFEST.MF','\r\n'.join(manifest))
        for n in base.namelist():
            if n.endswith(('/','.class')) or n in ('META-INF/MANIFEST.MF','classes.dex','extensions/pixelboard-patches.rve',
                    'patches-list.json','patches-bundle.json'): continue
            z.writestr(n,base.read(n))
        for n in jar.namelist(): z.writestr(n,jar.read(n))
        z.write(dex,'classes.dex')
        z.write(W/'extension.dex','extensions/pixelboard-patches.rve')
        z.write(W/'dex/classes.dex','extensions/tembrboard.rve')
        z.writestr('patches-list.json',json.dumps({'version':version,'patches':[{
            'name':'TembrBoard','description':'TinyASR, Echo and selectable voice input.',
            'use':True,'dependencies':[],'options':[],
            'compatiblePackages':{'com.google.android.inputmethod.latin':[target]}}]},indent=2))
        z.write(D/'LICENSE','LICENSE')
        z.write(D/'NOTICE.md','NOTICE.md')
        for path in sorted((D/'LICENSES').glob('*.txt')): z.write(path,'LICENSES/'+path.name)
        z.writestr('tembr/contents.txt',''.join(hashlib.sha256(data).hexdigest()+' '+name+'\n' for name,data in entries.items()))
        for name,data in entries.items():
            z.writestr('tembr/payload/'+name,data,compress_type=ZIP_STORED if name.endswith('.gz') else ZIP_DEFLATED)
    with ZipFile(W/'final.mpp') as z:
        assert not z.testzip() and len(set(z.namelist()))==len(z.namelist())
        assert not any(n.lower().endswith(('.apk','.apkm','.jks','.keystore','.pem','.p12')) for n in z.namelist())

{'stage':stage,'classes':classes,'finish':finish}[mode]()
