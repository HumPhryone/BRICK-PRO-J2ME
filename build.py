#!/usr/bin/env python3
"""Build a complete v0.5.1 installation from the exact v0.4.1 release JAR (Java 8 target)."""
import argparse, hashlib, os, shutil, subprocess, tempfile, zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent
SRC = ROOT / 'freej2me-plus/src'
BASE = ROOT / 'reference/v0.4.1-release.jar'
BASE_SHA = '43473da8d19d60bed047e49a2f86cf990c391e87f66a44dfa5fa910cbb6327a3'
ZIP_SHA = 'c7b6f210ec6ca5a658d6f3777b18d8f86be24fdeb7b1c53a167d2f4fde7ae25a'
APP = 'Apps/J2ME-Value-Editor/'
JAR = APP + 'system/freej2me_plus-lr.jar'
SOURCES = ['org/recompile/freej2me/' + f + '.java' for f in ('Libretro','ValueMenu','ValueSearch','CheatTable')] + [
    'org/recompile/mobile/MIDletEnhancements.java','org/recompile/mobile/MobilePlatform.java']
OVERLAY = [APP+'launch.sh', APP+'ui/NotoSansSC-VF.ttf', APP+'ui/OFL-NotoSansSC.txt', APP+'INSTALL.zh-CN.md']

def sha(p):
    return hashlib.sha256(p.read_bytes()).hexdigest()

def overlay(origin, destination, entries):
    with zipfile.ZipFile(origin) as z, zipfile.ZipFile(destination,'w',zipfile.ZIP_DEFLATED) as out:
        for item in z.infolist():
            if item.filename not in entries:
                out.writestr(item,z.read(item))
        for name,data in sorted(entries.items()):
            out.writestr(name,data)

def validate(path):
    with zipfile.ZipFile(path) as z:
        assert z.testzip() is None
        assert len(z.namelist()) == len(set(z.namelist()))

def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--jdk',default=os.environ.get('JAVA_HOME'),help='JDK 17+ for javac --release 8')
    parser.add_argument('--ecj',type=Path,help='Optional ECJ 3.26 compiler JAR, tested with Java 8')
    parser.add_argument('--java',help='Java executable for ECJ')
    parser.add_argument('--release-zip',type=Path,required=True,help='Original v0.4.1 full ZIP (verified runtime dependencies)')
    parser.add_argument('--out',type=Path,default=ROOT/'build')
    args=parser.parse_args()
    if sha(BASE)!=BASE_SHA:
        raise SystemExit('v0.4.1 base JAR hash mismatch')
    if sha(args.release_zip)!=ZIP_SHA: raise SystemExit('Expected original v0.4.1 release ZIP.')
    out=args.out.resolve(); out.mkdir(parents=True,exist_ok=True)
    with tempfile.TemporaryDirectory(prefix='classes-',dir=out) as tmp:
        classes=Path(tmp); suffix='.exe' if os.name=='nt' else ''
        if args.ecj:
            java=args.java or (str(Path(args.jdk)/'bin'/('java'+suffix)) if args.jdk else shutil.which('java'))
            if not java: raise SystemExit('Specify --java <Java executable>')
            cmd=[java,'-jar',str(args.ecj.resolve()),'-1.8']
        else:
            javac=str(Path(args.jdk)/'bin'/('javac'+suffix)) if args.jdk else shutil.which('javac')
            if not javac: raise SystemExit('Install JDK 17+ or specify --ecj and --java')
            cmd=[javac,'--release','8']
        cmd+=['-proc:none','-encoding','UTF-8','-classpath',str(BASE),'-sourcepath',str(classes),'-d',str(classes)]
        cmd += [str(SRC/x) for x in SOURCES]
        subprocess.run(cmd,check=True,cwd=ROOT)
        entries={f.relative_to(classes).as_posix():f.read_bytes() for f in classes.rglob('*.class')}
        assert entries and all(b[:4]==b'\xca\xfe\xba\xbe' and int.from_bytes(b[6:8],'big')<=52 for b in entries.values())
        jar=out/'freej2me_plus-lr.jar'
        overlay(BASE,jar,entries); validate(jar)
        # Every untouched historical class/resource must stay byte-identical.
        with zipfile.ZipFile(BASE) as old,zipfile.ZipFile(jar) as new:
            assert all(old.read(n)==new.read(n) for n in old.namelist() if n not in entries)
        payload={path:(ROOT/'tf-overlay'/path).read_bytes() for path in OVERLAY}
        payload[JAR]=jar.read_bytes()
        full=out/'BRICK-PRO-J2ME-v0.5.1-FULL.zip'
        overlay(args.release_zip,full,payload)
        validate(full)
        print(f'Built {full} SHA256 {sha(full)}')
        print(f'JAR {sha(jar)}, {len(entries)} compiled classes')

if __name__=='__main__':
    main()

