# SPDX-License-Identifier: GPL-3.0-or-later
"""Verify MPP, patching result and class references against the Manager used for the test."""
from pathlib import Path
from zipfile import ZipFile
from collections import Counter
import os, sys, re, json, struct, hashlib, subprocess, tempfile

if not __debug__:
    raise RuntimeError("Run with Python assertions enabled")
bundle, apk, manager, events = [Path(p).resolve() for p in sys.argv[1:]]
tools = Path(os.environ["BUILD_TOOLS"]).resolve()

def run(tool, *args):
    return subprocess.check_output([tools/tool,*args]).decode('utf-8',errors='replace')

def dexnames(data):
    u=lambda i:struct.unpack_from('<I',data,i)[0]
    assert data.startswith(b'dex\n') and hashlib.sha1(data[32:]).digest()==data[12:32]
    assert u(88)<=65536
    def resolve(k):
        a=u(u(60)+4*k)
        while data[a]>127:a+=1
        return data[a+1:data.index(b'\0',a+1)]
    return [resolve(u(u(68)+4*u(u(100)+32*n))) for n in range(u(96))]

def dexes(z):
    return [name for name in z.namelist() if re.fullmatch(r'classes\d*\.dex',name)]

assert hashlib.sha256(manager.read_bytes()).hexdigest()=='fd5611bb56aaaaa4e060110789590b263fbf4f30edb49aa23663d57cf83fe54a'
lines=[json.loads(line) for line in events.read_text().splitlines()]
assert lines[-1]=={'type':'finished','failure':None}
assert [line['name'] for line in lines if line['type']=='patch']==['TembrBoard']
print('PASS: Morphe Manager 2.11.0 JVM host applied one public patch')
with ZipFile(bundle) as z, ZipFile(apk) as out, ZipFile(manager) as android, tempfile.TemporaryDirectory() as t:
    assert not z.testzip() and not out.testzip()
    assert len(set(z.namelist()))==len(z.namelist()) and len(set(out.namelist()))==len(out.namelist())
    assert b'Patcher-Version: 2.9.0' in z.read('META-INF/MANIFEST.MF')
    assert all(not n.endswith(('.apk','.apkm','.jks','.pem','.keystore','.p12')) for n in z.namelist())
    assert dexes(z)==['classes.dex']
    patchtypes=dexnames(z.read('classes.dex'))
    roots=[n for n in patchtypes if n.endswith(b'/registry/TembrBoard;')]
    assert len(roots)==1 and (roots[0][1:-1].decode()+'.class') in z.namelist()
    assert not any(n.startswith((b'Lcom/google/android/inputmethod/', b'Lcom/google/android/apps/inputmethod/')) for n in patchtypes)
    assert 'extensions/tembrboard.rve' in z.namelist()
    assert 'extensions/pixelboard-patches.rve' in z.namelist()
    classes=set(c for n in dexes(android) for c in dexnames(android.read(n)))
    for dep in ('app/morphe/patcher/patch/PatchKt','app/morphe/patcher/patch/BytecodePatchContext',
                'app/morphe/patcher/util/proxy/mutableTypes/MutableMethod','com/android/tools/smali/dexlib2/immutable/ImmutableMethod'):
        assert ('L'+dep+';').encode() in classes,dep
    print('PASS: Manager Android DEX, JVM class and both runtime extensions present')
    table=z.read('tembr/contents.txt').decode().splitlines()
    for line in table:
        digest,name=line.split(' ',1)
        assert hashlib.sha256(z.read('tembr/payload/'+name)).hexdigest()==digest
        assert hashlib.sha256(out.read(name)).hexdigest()==digest
    assert b'Silero Team' in out.read('assets/tembrboard/LICENSES/Silero-VAD-MIT.txt')
    assert out.getinfo('lib/arm64-v8a/libpbtiny.so').compress_type==0
    assert out.getinfo('assets/tinyasr/en-ru-uk.tzf.gz').file_size==33400935
    print('PASS:',len(table),'assets and library entries, each SHA-256 matched')
    counts=Counter()
    edited=[]
    for dex in dexes(out):
        raw=out.read(dex)
        names=dexnames(raw)
        counts.update(names)
        if b'Lpki;' in names or any(c.endswith(b'/VoiceSettingsFragment;') for c in names) or any(
                c.endswith(b'/GboardPatchesSettingsActivity;') for c in names):
            f=Path(t)/dex
            f.write_bytes(raw)
            edited.append(run('dexdump','-d',str(f)))
    assert not any(n!=1 for n in counts.values())
    for name in dexnames(z.read("extensions/tembrboard.rve")):
        assert counts[name]==1,name
    for target,expected in [('Dictation;.key:',1),('Dictation;.warm:',1),('Dictation;.insets:',1),
                            ('Dictation;.detach:',6),('VoiceSettings;.rows:',1),('VoiceSettings;.bind:',1),
                            ('VoiceSettings;.stock:',1),('VoiceSettings;.toggle:',1),('VoiceSettings;.rambler:',1)]:
        actual=sum(text.count('Llocal/pixelboard/asr/'+target) for text in edited)
        assert actual==expected,(target,actual)
    print('PASS:',len(counts),'unique classes, all microphone, lifecycle and STT settings calls verified')

run('zipalign','-c','-P','16','4',str(apk))
info=run('aapt','dump','badging',str(apk))
assert "name='com.tembrboard.android.ime'" in info and "application-label:'TembrBoard'" in info
assert "versionName='18.8.3.1022711984-release-arm64-v8a'" in info
assert "native-code: 'arm64-v8a'" in info and "android.permission.RECORD_AUDIO" in info
manifest=run('aapt','dump','xmltree',str(apk),'AndroidManifest.xml')
assert 'com.tembrboard.android.ime.gboard_patches' in manifest
assert 'com.android.inputmethod.latin.LatinIME' in manifest
assert not any("com.akshaykadam." in line and "authorities(" in line for line in manifest.splitlines())
print("PASS: TembrBoard, independent package and authorities, ARM64, 16 KiB APK alignment")
print('MPP SHA256',hashlib.sha256(bundle.read_bytes()).hexdigest())
