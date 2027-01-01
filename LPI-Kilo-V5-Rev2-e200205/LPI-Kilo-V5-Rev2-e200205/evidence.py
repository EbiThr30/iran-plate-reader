"""Read-only helper for trusted local test files. No tests are executed."""
import ast, collections, pathlib, sys, xml.etree.ElementTree as ET
def check(mode, data):
    if mode == 'names':
        tree = ast.parse(data)
        total = duplicates = 0
        for scope in ast.walk(tree):
            if isinstance(scope, (ast.ClassDef, ast.Module)):
                names = collections.Counter(n.name for n in scope.body if isinstance(n, (ast.FunctionDef, ast.AsyncFunctionDef)) and n.name.startswith('test'))
                total += sum(names.values())
                duplicates += sum(names.values()) - len(names)
        print('definitions', total, 'shadowed', duplicates, 'static only')
        return int(not total or duplicates > 0)
    if mode != 'xml' or b'<!DOCTYPE' in data.upper():
        raise ValueError('Expected names or trusted local XML')
    root = ET.fromstring(data)
    if root.tag != 'testsuite' or root.find('testsuite') is not None:
        raise ValueError('Use one flat Gradle testsuite per file')
    cases = list(root.findall('testcase'))
    counts = collections.Counter(next((tag for tag in ('error','failure','skipped') if c.find(tag) is not None), 'passed') for c in cases)
    print('tests',len(cases),'passed',counts['passed'],'failures',counts['failure'],'errors',counts['error'],'skipped',counts['skipped'])
    expected = dict(tests=len(cases), failures=counts['failure'], errors=counts['error'], skipped=counts['skipped'])
    mismatch = any(int(root.get(key, '-1')) != value for key, value in expected.items())
    print('suite totals consistent', not mismatch)
    return int(mismatch or not cases or counts['passed'] != len(cases))
if __name__ == '__main__':
    path = pathlib.Path(sys.argv[2])
    if not path.is_file() or path.stat().st_size > 16000000:
        sys.exit('Expected one small local report')
    sys.exit(check(sys.argv[1],path.read_bytes()))
