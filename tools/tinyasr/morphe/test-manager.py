# SPDX-License-Identifier: GPL-3.0-or-later
"""Run the official Morphe Manager 2.11.0 patch host on Linux, without installing anything."""
from pathlib import Path
from zipfile import ZipFile
from tempfile import TemporaryDirectory
import hashlib, json, lzma, os, shutil, subprocess, sys

if len(sys.argv)!=4:
    sys.exit('Usage: python3 test-manager.py TembrBoard.mpp morphe-manager-2.11.0.apk gboard.apk')
mpp, manager, stock = [Path(p).resolve() for p in sys.argv[1:]]
def check(file,digest):
    if hashlib.sha256(file.read_bytes()).hexdigest()!=digest:
        sys.exit('Unexpected input file: '+file.name)
check(manager,'fd5611bb56aaaaa4e060110789590b263fbf4f30edb49aa23663d57cf83fe54a')
check(stock,'d328f3d6a73651af9db543ae278123da9f35ff481d7dafb83cdd82b4ac092f3b')
with TemporaryDirectory(prefix="tembrboard-test-") as temp:
    d=Path(temp)
    with ZipFile(manager) as apk:
        (d/'host.jar').write_bytes(lzma.decompress(apk.read('assets/jvm/patcher-host.jar.xz')))
    for name in ['tmp','workspace']: (d/name).mkdir()
    shutil.copyfile(stock,d/'input.apk')
    def path(name):
        return str(d/name)
    request=dict(packageName="com.google.android.inputmethod.latin", inputFile=path('input.apk'),
        outputFile=path("output.apk"), mergedApkFile=path("merged.apk"),
        temporaryDir=path("tmp"),workspaceDir=path("workspace"),
        bundles=[dict(uid=1,patchesFile=str(mpp),patches=['TembrBoard'],options={})],
        stripUnusedNativeLibs=True,device=dict(supportedAbis=['arm64-v8a'],localeTags=['ru-RU','en-US'],densityDpi=420))
    (d/'request').write_text(json.dumps(request))
    (d/'commands').write_text(json.dumps(dict(type='preload',bundles=[str(mpp)]))+'\n'
                           +json.dumps(dict(type='run',requestFile=path('request')))+'\n')
    (d/'events').touch()
    java=os.environ.get('HOST_JAVA','java')
    result=subprocess.run([java,'-Djava.io.tmpdir='+path('tmp'),'-Xmx1500m','-XX:ActiveProcessorCount=4',
       '-cp',os.pathsep.join([path('host.jar'),str(manager)]),'app.morphe.manager.patcher.host.HostMainKt',
       path('commands'),path('events')],cwd=d)
    if result.returncode or not (d/'output.apk').is_file():
        print((d/'events').read_text()[-2800:],file=sys.stderr)
        sys.exit('Manager host failed')
    subprocess.run([sys.executable,Path(__file__).with_name('verify.py').resolve(),mpp,
                    d/'output.apk',manager,d/'events'],check=True)
