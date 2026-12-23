"""훅이 원래 저장소 폴더가 아니라 Claude가 실제로 작업하는 worktree를 검사하는지 확인한다.

실행: python -m unittest discover -s .claude/hooks/tests
임시 폴더에 develop에 있는 저장소와 feature 브랜치 worktree를 만들고, 훅을 실제 프로세스로 실행한다.
CLAUDE_PROJECT_DIR은 늘 원래 폴더를 가리킨다 (세션 중에 worktree로 들어가도 바뀌지 않는다).
"""
import json
import os
import shutil
import stat
import subprocess
import sys
import tempfile
import unittest

HOOKS = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
MIGRATION = "src/main/resources/db/migration/V1__init.sql"
SERVICE = "src/main/java/App.java"


def docker_running():
    try:
        return subprocess.run(["docker", "info"], capture_output=True).returncode == 0
    except OSError:
        return False


def git(cwd, *args):
    subprocess.run(["git", *args], cwd=cwd, check=True, capture_output=True)


def write(root, path, text):
    full = os.path.join(root, path)
    os.makedirs(os.path.dirname(full), exist_ok=True)
    with open(full, "w", encoding="utf-8", newline="\n") as f:
        f.write(text)
    return full


class WorktreeRootTest(unittest.TestCase):

    def setUp(self):
        self.base = os.path.realpath(tempfile.mkdtemp(prefix="hook-test-"))
        self.addCleanup(self._remove_base)
        self.main = os.path.join(self.base, "repo")
        self.tree = os.path.join(self.main, ".claude", "worktrees", "work")
        os.makedirs(self.main)
        git(self.main, "init", "-q", "-b", "develop")
        for key, value in (("user.name", "t"), ("user.email", "t@example.com"), ("core.autocrlf", "false"),
                           ("core.hooksPath", "no-hooks")):
            git(self.main, "config", key, value)
        write(self.main, ".gitignore", ".claude/worktrees/\n.claude/state/\nran-in.txt\n")
        write(self.main, MIGRATION, "SELECT 1;\n")
        write(self.main, SERVICE, "class App {}\n")
        write(self.main, "docs/work-checklist.md", "- [ ] C1. 첫 규칙\n")
        write(self.main, "gradlew.bat", "@cd > ran-in.txt\r\n")
        script = write(self.main, "gradlew", "#!/bin/sh\npwd > ran-in.txt\n")
        os.chmod(script, os.stat(script).st_mode | stat.S_IXUSR)
        git(self.main, "add", "-A")
        git(self.main, "commit", "-q", "-m", "init")
        git(self.main, "update-ref", "refs/remotes/origin/develop", "HEAD")
        git(self.main, "worktree", "add", "-q", "-b", "feature/work", self.tree)

    def _remove_base(self):
        def retry(func, path, _):
            os.chmod(path, stat.S_IWRITE)
            func(path)
        shutil.rmtree(self.base, onexc=retry)

    def hook(self, name, cwd, **data):
        env = {**os.environ, "CLAUDE_PROJECT_DIR": self.main}
        return subprocess.run([sys.executable, "-B", os.path.join(HOOKS, name + ".py")], cwd=self.main, env=env,
                              input=json.dumps({"cwd": cwd, "session_id": "s", **data}), capture_output=True,
                              text=True, encoding="utf-8")

    def bash(self, name, cwd, command):
        return self.hook(name, cwd, tool_input={"command": command})

    def edit(self, name, cwd, path):
        return self.hook(name, cwd, tool_input={"file_path": path})

    def assertBlocked(self, result):
        self.assertEqual(result.returncode, 2, result.stdout + result.stderr)

    def assertAllowed(self, result):
        self.assertEqual((result.returncode, result.stdout), (0, ""), result.stderr)

    # guard_gitflow: 커밋하는 폴더의 브랜치를 본다

    def test_feature_worktree에서는_커밋할_수_있다(self):
        self.assertAllowed(self.bash("guard_gitflow", self.tree, "git commit -m x"))

    def test_worktree의_하위_폴더에서도_커밋할_수_있다(self):
        self.assertAllowed(self.bash("guard_gitflow", os.path.join(self.tree, "docs"), "git commit -m x"))

    def test_develop에_있는_원래_폴더에서는_커밋할_수_없다(self):
        self.assertBlocked(self.bash("guard_gitflow", self.main, "git commit -m x"))

    def test_worktree에서_원래_폴더로_옮겨_커밋하는_것도_막는다(self):
        for command in (f'cd "{self.main}" && git commit -m x', f'git -C "{self.main}" commit -m x',
                        "cd ../../.. && git commit -m x", f"cd '{self.main}'\ngit commit -m x"):
            with self.subTest(command):
                self.assertBlocked(self.bash("guard_gitflow", self.tree, command))

    def test_원래_폴더에서_worktree를_지정해_커밋할_수_있다(self):
        for command in (f'cd "{self.tree}" && git commit -m x', f'git -C "{self.tree}" commit -m x'):
            with self.subTest(command):
                self.assertAllowed(self.bash("guard_gitflow", self.main, command))

    def test_괄호_안에서_옮긴_폴더는_괄호_밖에_남지_않는다(self):
        self.assertBlocked(self.bash("guard_gitflow", self.main, f'(cd "{self.tree}" && git status) && git commit -m x'))

    def test_여러_줄_명령_안의_커밋도_막는다(self):
        self.assertBlocked(self.bash("guard_gitflow", self.main, "git add -A\ngit commit -m x"))

    def test_develop을_체크아웃한_worktree에서는_커밋할_수_없다(self):
        git(self.main, "switch", "-q", "-c", "feature/other")
        git(self.tree, "switch", "-q", "develop")
        self.assertBlocked(self.bash("guard_gitflow", self.tree, "git commit -m x"))

    def test_다른_저장소로_옮겨도_이_프로젝트의_브랜치로_판단한다(self):
        other = os.path.join(self.base, "other")
        os.makedirs(other)
        git(other, "init", "-q", "-b", "feature/x")
        self.assertBlocked(self.bash("guard_gitflow", other, "git commit -m x"))

    def test_보호_브랜치로_직접_push할_수_없다(self):
        for cwd, command in ((self.tree, "git push origin develop"), (self.main, "git push"),
                             (self.tree, f'git -C "{self.main}" push origin HEAD')):
            with self.subTest(command):
                self.assertBlocked(self.bash("guard_gitflow", cwd, command))

    def test_이름_규칙에_맞지_않는_브랜치는_만들_수_없다(self):
        self.assertBlocked(self.bash("guard_gitflow", self.tree, "git switch -c MyBranch"))

    # confirm_push: 승인 창에 실제로 올라갈 내용을 보여 준다

    def test_push_승인_창에_worktree의_커밋과_파일이_나온다(self):
        write(self.tree, "docs/new.md", "x\n")
        git(self.tree, "add", "-A")
        git(self.tree, "commit", "-q", "-m", "worktree-commit")
        for cwd, command in ((self.tree, "git push -u origin feature/work"),
                             (self.main, f'git -C "{self.tree}" push'), (self.main, f'cd "{self.tree}" && git push')):
            with self.subTest(command):
                output = json.loads(self.bash("confirm_push", cwd, command).stdout)["hookSpecificOutput"]
                self.assertEqual(output["permissionDecision"], "ask")
                for expected in ("브랜치 feature/work", "worktree-commit", "docs/new.md"):
                    self.assertIn(expected, output["permissionDecisionReason"])

    def test_push와_커밋을_한_명령에_묶으면_막는다(self):
        self.assertBlocked(self.bash("confirm_push", self.tree, "git commit -m x && git push"))

    # 파일 보호 훅: 고치는 파일이 있는 worktree를 본다

    def test_worktree의_커밋된_마이그레이션도_고칠_수_없다(self):
        for cwd in (self.tree, self.main, os.path.join(self.tree, "docs")):
            with self.subTest(cwd):
                self.assertBlocked(self.edit("guard_migration", cwd, os.path.join(self.tree, MIGRATION)))

    def test_worktree의_새_마이그레이션은_만들_수_있다(self):
        path = os.path.join(self.tree, "src/main/resources/db/migration/V2__new.sql")
        self.assertAllowed(self.edit("guard_migration", self.tree, path))

    def test_worktree에서_테스트_없이_운영_코드를_고치면_승인을_묻는다(self):
        write(self.main, "src/test/java/OtherTest.java", "class OtherTest {}\n")  # 원래 폴더의 테스트는 상관없다
        self.assertIn('"ask"', self.edit("guard_tdd", self.tree, os.path.join(self.tree, SERVICE)).stdout)

    def test_worktree에_테스트_변경이_있으면_운영_코드를_고칠_수_있다(self):
        write(self.tree, "src/test/java/AppTest.java", "class AppTest {}\n")
        self.assertAllowed(self.edit("guard_tdd", self.tree, os.path.join(self.tree, SERVICE)))

    def test_worktree에_커밋하지_않은_사이클이_있으면_코드를_고칠_수_없다(self):
        write(self.tree, "docs/work-checklist.md", "- [x] C1. 첫 규칙\n")
        self.assertBlocked(self.edit("guard_cycle_commit", self.tree, os.path.join(self.tree, SERVICE)))

    def test_원래_폴더의_끝난_사이클은_worktree를_막지_않는다(self):
        write(self.main, "docs/work-checklist.md", "- [x] C1. 첫 규칙\n")
        self.assertAllowed(self.edit("guard_cycle_commit", self.tree, os.path.join(self.tree, SERVICE)))

    # test_gate, feature_loop: 턴을 끝낼 때 worktree를 검사한다

    @unittest.skipUnless(docker_running(), "Docker가 꺼져 있으면 게이트가 빌드하지 않는다")
    def test_턴을_끝낼_때_worktree에서_빌드한다(self):
        write(self.tree, "docs/work-checklist.md", "- [x] C1. 첫 규칙\n")
        write(self.tree, "src/test/java/AppTest.java", "class AppTest {}\n")
        self.assertAllowed(self.hook("test_gate", os.path.join(self.tree, "docs")))
        self.assertTrue(os.path.exists(os.path.join(self.tree, "ran-in.txt")))
        self.assertFalse(os.path.exists(os.path.join(self.main, "ran-in.txt")))

    def test_worktree의_체크리스트가_남았으면_턴을_끝낼_수_없다(self):
        self.assertIn("첫 규칙", self.hook("test_gate", self.tree).stdout)


if __name__ == "__main__":
    unittest.main()
