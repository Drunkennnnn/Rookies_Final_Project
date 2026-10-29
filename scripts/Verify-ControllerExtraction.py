"""Compare all source modules' request handlers with the original import commit.

Uses Python's standard library and Git. Does not start Spring, connect to the DB,
or execute a request handler. Run from any directory:
    python scripts/Verify-ControllerExtraction.py --baseline 951bb4c
"""
from pathlib import Path
from collections import Counter
import argparse
import re
import subprocess


def mask_java(text):
    pattern = r'"(?:\\.|[^"\\])*"|\'(?:\\.|[^\'\\])*\'|//[^\r\n]*|/\*[\s\S]*?\*/'
    return re.sub(pattern, lambda match: ''.join(
        char if char in '\r\n' else ' ' for char in match[0]), text)


def handlers(text, path):
    text = text.replace('\r\n', '\n')
    masked = mask_java(text)
    class_match = re.search(r'\bclass\s+(\w+)', masked)
    if not class_match or not re.search(r'@Controller\b', masked):
        return []
    prefix_match = re.search(r'@RequestMapping\s*\(\s*"([^"]+)"\s*\)',
                             text[:class_match.start()])
    prefix = prefix_match[1] if prefix_match else ''
    result = []
    for annotation in re.finditer(r'^[ \t]*@RequestMapping\s*\(', masked, re.M):
        if annotation.start() < class_match.start():
            continue
        annotation_end = masked.find(')', annotation.end()) + 1
        assert annotation_end > 0, path
        mapping = text[annotation.start():annotation_end]
        method = re.search(r'\bpublic\s+[\s\S]*?\b(\w+)\s*\(',
                           masked[annotation_end:])
        assert method, path
        opening = masked.find('{', annotation_end + method.end())
        assert opening >= 0, path
        depth, end = 1, opening + 1
        while depth:
            depth += (masked[end] == '{') - (masked[end] == '}')
            end += 1
        start = annotation.start()
        # QnaController places @ResponseBody immediately before @RequestMapping.
        preceding = text[:start].rstrip('\n')
        if preceding.split('\n')[-1].strip().startswith('@ResponseBody'):
            start = preceding.rfind('\n') + 1
        urls = re.findall(r'"([^"]+)"', mapping.split('method')[0].split('produces')[0])
        verbs = tuple(sorted(re.findall(r'RequestMethod\.(\w+)', mapping)))
        for url in urls:
            effective = '/' + (prefix + '/' + url.lstrip('/')).lstrip('/')
            result.append({
                'key': (effective, verbs), 'method': method[1],
                'class': class_match[1], 'path': path,
                'text': text[start:end].strip(),
            })
    return result


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--baseline', default='951bb4c')
    args = parser.parse_args()
    project = Path(__file__).resolve().parents[1]
    repo = project

    def git(*command):
        return subprocess.check_output(['git', '-C', str(repo), *command])

    original_paths = git('ls-tree', '-r', '--name-only', args.baseline,
                         '--', 'app/src/main/java').decode('utf-8').splitlines()
    before = []
    for path in original_paths:
        if path.endswith('.java'):
            before.extend(handlers(git('show', args.baseline + ':' + path).decode('utf-8'), path))
    after = []
    for path in project.glob('*/src/main/java/**/*.java'):
        after.extend(handlers(path.read_bytes().decode('utf-8'),
                              path.relative_to(repo).as_posix()))
    old_routes = Counter(record['key'] for record in before)
    new_routes = Counter(record['key'] for record in after)
    auth = {
        ('/adminLoginForm.do', ('GET',)): 'loginForm',
        ('/adminLoginAction.do', ('POST',)): 'loginAction',
        ('/adminLogout.do', ('POST',)): 'logout',
    }
    assert old_routes + Counter(auth.keys()) == new_routes, 'Unexpected mappings added, removed, or changed'
    assert all(count == 1 for count in new_routes.values()), 'Duplicate request mapping'
    for record in after:
        if record['key'] in auth:
            assert record['class'] == 'AdminLoginController' and record['method'] == auth[record['key']]
            assert record['path'] == 'admin/src/main/java/stu/admin/login/AdminLoginController.java'
    existing = [record for record in after if record['key'] not in auth]
    old_methods = {record['key']: record for record in before}
    moved = []
    for record in existing:
        old = old_methods[record['key']]
        actual_text = record['text']
        if record['key'][0] == '/common/downloadFile.do':
            actual_text = actual_text.replace(
                'new File(System.getProperty("stu.upload.directory", "D:\\\\sts4File\\\\")+storedFileName)',
                'new File("D:\\\\sts4File\\\\"+storedFileName)')
        assert old['text'] == actual_text, 'Handler text changed: ' + record['key'][0]
        if old['class'] != record['class']:
            moved.append((old['class'], record['class'], record['method']))
    assert len(before) == len(existing) == 137 and len(after) == 140, 'Unexpected mapping count'
    assert len(moved) == 20, 'Unexpected extraction count'
    goods_modify = next(record for record in after if record['key'][0] == '/shop/goodsModify.do')
    assert goods_modify['class'] == 'GoodsController'
    redirection = next(record for record in after if record['key'][0] == '/common/redirection.do')
    assert redirection['class'] == 'CommonController'
    print('PASS: original 137 mappings / 132 paths unchanged; exactly 3 admin auth mappings added; no duplicates')
    print('PASS: 136 handlers exact; downloadFile only adds upload-directory override with original fallback')
    print('PASS: 20 handlers moved; goodsModify and redirection retained')
    for old, new, method in sorted(moved):
        print('  ' + old + '.' + method + ' -> ' + new)


if __name__ == '__main__':
    main()
