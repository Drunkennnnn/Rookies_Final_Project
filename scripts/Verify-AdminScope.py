"""Fail when admin work changes tracked or new customer/shared implementation files.

Reads Git objects and working files only. Never modifies files or connects to DB.
Ignored personal settings are outside this Git-based check.
"""
import argparse
from pathlib import Path
import subprocess
import sys


def main():
    root = Path(__file__).resolve().parents[1]
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--baseline', required=True, help='Commit before the admin-only work')
    args = parser.parse_args()

    def git(*parts):
        return subprocess.check_output(['git', *parts], cwd=root)

    baseline = git('rev-parse', '--verify', args.baseline + '^{commit}').decode().strip()
    old = set(git('ls-tree', '-r', '--name-only', '-z', baseline).decode('utf-8').split('\0'))
    current = set(git('ls-files', '-c', '-o', '--exclude-standard', '-z').decode('utf-8').split('\0'))

    def protected(name):
        if name.startswith('common/src/main/'):
            return not name.startswith(('common/src/main/java/stu/admin/',
                                        'common/src/main/resources/mapper/admin/'))
        if name.startswith('shared-web/src/main/java/'):
            if name == 'shared-web/src/main/java/stu/admin/notice/AdminNoticeController.java':
                # Admin controller moved out of the shared JAR; never customer code.
                return False
            return True  # These classes are packaged in both WARs, including stu/admin.
        if name.startswith('shared-web/src/main/webapp/'):
            if name == 'shared-web/src/main/webapp/WEB-INF/tiles/adminSide.jsp':
                return False  # Admin navigation; no customer tile or screen.
            return not name.startswith('shared-web/src/main/webapp/WEB-INF/views/admin/')
        return name.startswith('web/')

    changed = []
    checked = 0
    for name in sorted(old | current):
        if not name or not protected(name):
            continue
        checked += 1
        path = root / name
        before = git('show', baseline + ':' + name) if name in old else None
        after = path.read_bytes() if path.is_file() else None
        # Git/Eclipse may use different line endings for the same source text.
        normalize = lambda data: data.replace(b'\r\n', b'\n') if data is not None else None
        if normalize(before) != normalize(after):
            changed.append(name)
    if changed:
        print('FAIL: customer/shared files changed relative to ' + baseline[:7])
        for name in changed:
            print(name)
        return 1
    print('PASS: ' + str(checked) + ' customer/shared files unchanged from ' + baseline[:7])
    return 0


if __name__ == '__main__':
    sys.exit(main())
