"""guard_harden(PR 생성 차단 훅)과 harden_state(통과 기록)를 확인한다.

실행: python -m unittest discover -s .claude/hooks/tests
임시 저장소에 feature 브랜치를 만들고, 훅과 기록 명령을 실제 프로세스로 실행한다.
"""
import json
import os
import shutil
import stat
import subprocess
import sys
import tempfile
import time
import unittest

HOOKS = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SERVICE = "src/main/java/App.java"
CREATE = "gh pr create --base develop --head feature/work"


def git(cwd, *args):
    subprocess.run(["git", *args], cwd=cwd, check=True, capture_output=True)


class GuardHardenTest(unittest.TestCase):

    def setUp(self):
        self.root = os.path.realpath(tempfile.mkdtemp(prefix="harden-test-"))
        self.addCleanup(self._remove_root)
        git(self.root, "init", "-q", "-b", "develop")
        for key, value in (("user.name", "t"), ("user.email", "t@example.com"), ("core.autocrlf", "false"),
                           ("core.hooksPath", "no-hooks")):
            git(self.root, "config", key, value)
        self.write(".gitignore", ".claude/state/\nbuild/\n")
        self.write(SERVICE, "class App {}\n")
        self.commit("init")
        git(self.root, "update-ref", "refs/remotes/origin/develop", "HEAD")
        git(self.root, "switch", "-q", "-c", "feature/work")

    def _remove_root(self):
        def retry(func, path, _):
            os.chmod(path, stat.S_IWRITE)
            func(path)
        shutil.rmtree(self.root, onexc=retry)

    def write(self, path, text):
        full = os.path.join(self.root, path)
        os.makedirs(os.path.dirname(full), exist_ok=True)
        with open(full, "w", encoding="utf-8", newline="\n") as f:
            f.write(text)
        return full

    def commit(self, message):
        git(self.root, "add", "-A")
        git(self.root, "commit", "-q", "-m", message)

    def change_code(self, text="class App { int a; }\n"):
        self.write(SERVICE, text)
        self.commit("code")

    def write_results(self, failures=0, age=0):
        path = self.write("build/test-results/test/TEST-App.xml",
                          f'<testsuite name="App" tests="1" skipped="0" failures="{failures}" errors="0"></testsuite>')
        when = time.time() + 5 - age
        os.utime(path, (when, when))

    def run_python(self, name, *args, stdin=None):
        env = {**os.environ, "CLAUDE_PROJECT_DIR": self.root}
        return subprocess.run([sys.executable, "-B", os.path.join(HOOKS, name + ".py"), *args], cwd=self.root,
                              env=env, input=stdin, capture_output=True, text=True, encoding="utf-8")

    def record(self, unresolved=0):
        return self.run_python("harden_state", "record", "--rounds", "2", "--fixed", "1",
                               "--unresolved", str(unresolved))

    def hook(self, command):
        return self.run_python("guard_harden", stdin=json.dumps(
            {"cwd": self.root, "session_id": "s", "tool_input": {"command": command}}))

    def assertBlocked(self, result, expected=""):
        self.assertEqual(result.returncode, 2, result.stdout + result.stderr)
        self.assertIn(expected, result.stderr)

    def assertAllowed(self, result):
        self.assertEqual((result.returncode, result.stdout), (0, ""), result.stderr)

    # 막는 경우

    def test_통과_기록이_없으면_PR을_만들_수_없다(self):
        self.change_code()
        for command in (CREATE, "gh pr new", "git status && gh pr create", "GH_TOKEN=x gh pr create",
                        "gh -R o/r pr create", 'gh pr create --body "$(cat <<\'EOF\'\n본문\nEOF\n)"'):
            with self.subTest(command):
                self.assertBlocked(self.hook(command), "/harden")

    def test_통과한_뒤_코드를_고치면_다시_막는다(self):
        self.change_code()
        self.write_results()
        self.assertEqual(self.record().returncode, 0)
        self.change_code("class App { int b; }\n")
        self.assertBlocked(self.hook(CREATE), "/harden")

    def test_통과한_뒤_공백만_바뀌어도_다시_막는다(self):
        self.change_code()
        self.write_results()
        self.record()
        self.change_code("class App { int  a; }\n")
        self.assertBlocked(self.hook(CREATE))

    def test_커밋과_PR_생성을_한_명령에_묶으면_막는다(self):
        self.change_code()
        self.write_results()
        self.record()
        self.assertBlocked(self.hook("git commit -am x && " + CREATE), "따로")

    def test_기준_브랜치를_찾지_못하면_막는다(self):
        self.change_code()
        git(self.root, "update-ref", "-d", "refs/remotes/origin/develop")
        self.assertBlocked(self.hook(CREATE), "origin/develop")

    # 허용하는 경우

    def test_통과_기록이_지금_코드와_맞으면_PR을_만들_수_있다(self):
        self.change_code()
        self.write_results()
        self.assertEqual(self.record().returncode, 0)
        self.assertAllowed(self.hook(CREATE))

    def test_통과한_뒤_문서만_고치면_그대로_허용한다(self):
        self.change_code()
        self.write_results()
        self.record()
        self.write("docs/a.md", "x\n")
        self.commit("docs")
        self.assertAllowed(self.hook(CREATE))

    def test_통과한_뒤_다른_파일이_바뀐_develop을_합쳐도_허용한다(self):
        self.change_code()
        self.write_results()
        self.record()
        git(self.root, "switch", "-q", "develop")
        self.write("src/main/java/Other.java", "class Other {}\n")
        self.commit("other")
        git(self.root, "update-ref", "refs/remotes/origin/develop", "HEAD")
        git(self.root, "switch", "-q", "feature/work")
        git(self.root, "merge", "-q", "--no-edit", "develop")
        self.assertAllowed(self.hook(CREATE))

    def test_코드가_바뀌지_않은_브랜치는_검사하지_않는다(self):
        self.write("docs/a.md", "x\n")
        self.commit("docs")
        self.assertAllowed(self.hook(CREATE))

    def test_PR_생성이_아닌_명령은_막지_않는다(self):
        self.change_code()
        for command in ("gh pr view", "gh pr checks 1", 'echo "gh pr create"', 'git commit -m "gh pr create 설명"'):
            with self.subTest(command):
                self.assertAllowed(self.hook(command))

    # 기록 명령은 근거가 없으면 통과를 남기지 않는다

    def assertNotRecorded(self, result, expected):
        self.assertEqual(result.returncode, 1, result.stdout + result.stderr)
        self.assertIn(expected, result.stderr)
        self.assertBlocked(self.hook(CREATE))

    def test_해결하지_못한_결함이_있으면_기록하지_않는다(self):
        self.change_code()
        self.write_results()
        self.assertNotRecorded(self.record(unresolved=1), "결함")

    def test_커밋하지_않은_코드가_있으면_기록하지_않는다(self):
        self.change_code()
        self.write(SERVICE, "class App { int c; }\n")
        self.write_results()
        self.assertNotRecorded(self.record(), "커밋")

    def test_테스트_결과가_없거나_실패했으면_기록하지_않는다(self):
        self.change_code()
        self.assertNotRecorded(self.record(), "테스트")
        self.write_results(failures=1)
        self.assertNotRecorded(self.record(), "테스트")

    def test_코드보다_오래된_테스트_결과로는_기록하지_않는다(self):
        self.change_code()
        self.write_results(age=3600)
        self.assertNotRecorded(self.record(), "테스트")


if __name__ == "__main__":
    unittest.main()
