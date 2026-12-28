#!/usr/bin/env python3
"""Rebuild the BRICK PRO Java 8 libretro JAR; host compiler requires JDK 17."""
import argparse
import hashlib
import os
from pathlib import Path
import shutil
import subprocess
import tempfile
import zipfile

ROOT = Path(__file__).resolve().parent
SRC = ROOT / 'freej2me-plus' / 'src'
PATCH = ROOT / 'source-patches'
REF = ROOT / 'reference'
APP = 'Apps/J2ME-Value-Editor/'
UPSTREAM_SHA = 'ee74481a808f170453165f62ab5b44dabf49234f45e3542c3f509abdca6cea6c'
V02_SHA = 'ef04cfccb9a97e7cc3417bc52ca53a414c8d4d50798ca9f9b4441a96c561959b'
RELEASE_SHA = 'c7b6f210ec6ca5a658d6f3777b18d8f86be24fdeb7b1c53a167d2f4fde7ae25a'
JAR_ENTRY = APP + 'system/freej2me_plus-lr.jar'
EXPORT = 'java.base/jdk.internal.org.objectweb.asm=ALL-UNNAMED'
BASE_CLASSES = ('Libretro.java', 'GameLibrary.java', 'ValueMenu.java', 'ValueSearch.java')


def sha(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def run(*args):
    print('>', subprocess.list2cmdline([str(x) for x in args]), flush=True)
    subprocess.run([str(x) for x in args], check=True, cwd=ROOT)


def jar_overlay(origin, dest, entries):
    """Replace entries without duplicate names; keep all unmodified members."""
    with zipfile.ZipFile(origin) as zin, zipfile.ZipFile(dest, 'w', compression=zipfile.ZIP_DEFLATED) as zout:
        if zin.testzip() is not None:
            raise RuntimeError(f'Invalid ZIP: {origin}')
        for info in zin.infolist():
            if info.filename not in entries:
                zout.writestr(info, zin.read(info))
        for name, data in sorted(entries.items()):
            zout.writestr(name, data)


def class_entries(folder):
    return {p.relative_to(folder).as_posix(): p.read_bytes() for p in folder.rglob('*.class')}


def tools(jdk):
    suffix = '.exe' if os.name == 'nt' else ''
    bin_dir = Path(jdk).expanduser().resolve() / 'bin' if jdk else None
    java = str(bin_dir / ('java' + suffix)) if bin_dir else shutil.which('java')
    javac = str(bin_dir / ('javac' + suffix)) if bin_dir else shutil.which('javac')
    if not java or not javac:
        raise SystemExit('Install JDK 17; set JAVA_HOME or pass --jdk <jdk-directory>.')
    return java, javac


def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument('--jdk', default=os.environ.get('JAVA_HOME'))
    p.add_argument('--baseline', action='store_true', help='Apply patches to exact historical v0.2 JAR without recompiling the four source files.')
    p.add_argument('--extra-source', action='append', default=[], help='Additional source file path relative to freej2me-plus/src (repeatable).')
    p.add_argument('--release-zip', type=Path, help='Optional original v0.4.1 release; create install ZIP retaining its JRE/fonts/ARM64 core.')
    p.add_argument('--out', type=Path, default=ROOT / 'build')
    args = p.parse_args()
    if args.baseline and args.extra_source:
        p.error('--baseline cannot be used with --extra-source')
    java, javac = tools(args.jdk)
    if sha(REF / 'upstream-lr.jar') != UPSTREAM_SHA or sha(REF / 'v0.2-prepatch.jar') != V02_SHA:
        raise SystemExit('Reference JAR hash mismatch.')
    out = args.out.resolve()
    out.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(prefix='j2me-', dir=out) as tmp:
        t = Path(tmp)
        base = REF / 'v0.2-prepatch.jar'
        if not args.baseline:
            classes = t / 'base-classes'
            classes.mkdir()
            extra = [(SRC / x).resolve() for x in args.extra_source]
            if any(not x.is_relative_to(SRC) or not x.is_file() or x.suffix != '.java' for x in extra):
                p.error('Every --extra-source must be a .java file in freej2me-plus/src.')
            sources = [SRC / 'org/recompile/freej2me' / x for x in BASE_CLASSES] + extra
            run(javac, '--release', '8', '-proc:none', '-encoding', 'UTF-8', '-classpath', REF / 'upstream-lr.jar', '-sourcepath', t, '-d', classes, *sources)
            base = t / 'base.jar'
            jar_overlay(REF / 'v0.2-prepatch.jar', base, class_entries(classes))
        patchclasses = t / 'patch-classes'
        helperclasses = t / 'scan-helpers'
        lifecycle = t / 'lifecycle-helper'
        for d in (patchclasses, helperclasses, lifecycle):
            d.mkdir()
        run(javac, '--add-exports', EXPORT, '-encoding', 'UTF-8', '-d', patchclasses, *(PATCH / x for x in ('Patch.java', 'ScanPatch.java', 'LifecyclePatch.java')))
        run(javac, '--release', '8', '-encoding', 'UTF-8', '-classpath', base, '-d', helperclasses, PATCH / 'UnicodeFiles.java', PATCH / 'DirectLaunch.java')
        run(javac, '--release', '8', '-encoding', 'UTF-8', '-classpath', base, '-d', lifecycle, PATCH / 'ReturnFlow.java')
        colored, scanned, finished = (t / x for x in ('color.jar', 'scan.jar', 'final.jar'))
        for cls, src, dest, extra in (
            ('Patch', base, colored, []),
            ('ScanPatch', colored, scanned, [helperclasses]),
            ('LifecyclePatch', scanned, finished, [lifecycle]),
        ):
            run(java, '--add-exports', EXPORT, '-cp', patchclasses, cls, src, dest, *extra)
        with zipfile.ZipFile(finished) as z:
            if z.testzip() is not None or len(z.namelist()) != len(set(z.namelist())):
                raise RuntimeError('Invalid JAR or duplicate entries.')
            for n in ('DirectLaunch', 'ReturnFlow', 'UnicodeFiles'):
                b = z.read(f'org/recompile/freej2me/{n}.class')
                if int.from_bytes(b[6:8], 'big') > 52:
                    raise RuntimeError(f'{n} is incompatible with Java 8.')
        dest = out / 'freej2me_plus-lr.jar'
        shutil.copyfile(finished, dest)
        print(f'Built {dest}\nSHA256 {sha(dest)}')
        if args.release_zip:
            orig = args.release_zip.resolve()
            if sha(orig) != RELEASE_SHA:
                raise SystemExit('Expected the original BRICK-PRO-J2ME-v0.4.1.zip. Do not overwrite a different installation.')
            fontclasses = t / 'fontclasses'
            fontclasses.mkdir()
            run(javac, '--release', '8', '-encoding', 'UTF-8', '-d', fontclasses, ROOT / 'tf-overlay' / APP / 'fontfix/FontCheck.java')
            entries = {f.relative_to(ROOT / 'tf-overlay').as_posix(): f.read_bytes() for f in (ROOT / 'tf-overlay').rglob('*') if f.is_file()}
            entries[JAR_ENTRY] = dest.read_bytes()
            entries[APP + 'fontfix/FontCheck.class'] = (fontclasses / 'FontCheck.class').read_bytes()
            entries.update({APP + 'source-patches/' + f.name: f.read_bytes() for f in PATCH.glob('*.java')})
            install = out / 'BRICK-PRO-J2ME-v0.4.1-rebuilt.zip'
            jar_overlay(orig, install, entries)
            print(f'Built {install}\nSHA256 {sha(install)}')


if __name__ == '__main__':
    main()
