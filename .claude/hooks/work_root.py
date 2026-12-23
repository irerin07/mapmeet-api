"""훅이 검사할 폴더(작업 트리의 최상위)를 정한다. 다른 훅이 불러 쓴다.

CLAUDE_PROJECT_DIR은 세션을 시작한 폴더라, 세션 중에 worktree로 들어가도 바뀌지 않는다. 훅 입력의 cwd가 Claude를 따라간다
(https://code.claude.com/docs/en/worktrees 의 "Hook paths don't follow the worktree").

- 명령을 검사하는 훅: 명령이 실행되는 폴더(cwd, 명령 안의 cd, git -C)의 작업 트리
- 파일을 검사하는 훅: 그 파일이 들어 있는 작업 트리
- 이 프로젝트의 작업 트리가 아니거나 알 수 없으면 CLAUDE_PROJECT_DIR로 돌아간다 (검사를 건너뛰지 않는다)
"""
import os
import re
import subprocess

SEPARATOR = re.compile(r"&&|\|\||;|\||\n")
WORD = re.compile(r"""(?:"[^"]*"|'[^']*'|[^\s"'])+""")
ASSIGNMENT = re.compile(r"^\w+=")
CHANGE_DIR = ("cd", "pushd", "set-location", "sl")
GIT_OPTIONS_WITH_VALUE = ("-C", "-c", "--git-dir", "--work-tree", "--namespace")


def _git(cwd, *args):
    try:
        result = subprocess.run(["git", *args], cwd=cwd, capture_output=True, text=True, encoding="utf-8")
    except OSError:
        return None
    return result.stdout.strip() if result.returncode == 0 else None


def _repository(cwd):
    """같은 저장소의 worktree끼리 같은 값"""
    path = _git(cwd, "rev-parse", "--path-format=absolute", "--git-common-dir")
    return os.path.normcase(os.path.realpath(path)) if path else None


def _start_dir(data):
    return data.get("cwd") or os.environ.get("CLAUDE_PROJECT_DIR") or os.getcwd()


def _join(base, path):
    if os.name == "nt":  # Git Bash의 /c/Users/... 형태
        path = re.sub(r"^/([a-zA-Z])(?=/|$)", r"\1:/", path)
    return os.path.normpath(os.path.join(base, os.path.expanduser(path)))


def tree_of(path):
    """path(아직 없는 파일이어도 된다)가 들어 있는 이 프로젝트 작업 트리의 최상위 폴더"""
    project = os.environ.get("CLAUDE_PROJECT_DIR")
    folder = path
    while not os.path.isdir(folder):
        parent = os.path.dirname(folder)
        if parent == folder:
            break
        folder = parent
    top = _git(folder, "rev-parse", "--show-toplevel")
    if top and (not project or _repository(folder) == _repository(project)):
        return os.path.normpath(top)
    return project or folder


def work_root(data):
    """Claude가 지금 작업하는 작업 트리의 최상위 폴더"""
    return tree_of(_start_dir(data))


def locate_file(data):
    """고치려는 파일의 (작업 트리 최상위, 그 안에서의 경로). 파일이 없거나 작업 트리 밖이면 None"""
    path = (data.get("tool_input") or {}).get("file_path") or ""
    if not path:
        return None
    full = os.path.realpath(_join(_start_dir(data), path))
    root = tree_of(full)
    try:
        rel = os.path.relpath(full, os.path.realpath(root)).replace("\\", "/")
    except ValueError:  # 다른 드라이브
        return None
    return None if rel.startswith("../") else (root, rel)


def git_commands(data):
    """셸 명령에 들어 있는 git 명령마다 (실행되는 작업 트리, 하위 명령, 인자 목록)를 돌려준다.

    && ; || | 줄바꿈으로 나누고 앞선 cd와 git -C를 따라간다. 괄호 안의 cd는 괄호가 끝나면 되돌린다.
    변수처럼 알 수 없는 경로는 무시하고 그 전 폴더로 본다.
    """
    folder = _start_dir(data)
    outer = []
    found = []
    for part in SEPARATOR.split((data.get("tool_input") or {}).get("command") or ""):
        part = part.strip()
        while part[:1] in ("(", "{"):
            if part[0] == "(":
                outer.append(folder)
            part = part[1:].lstrip()
        closing = len(part) - len(part.rstrip(") \t"))
        closed = part[len(part) - closing:].count(")") if closing else 0
        words = [w.replace('"', "").replace("'", "") for w in WORD.findall(part[:len(part) - closing])]
        while words and ASSIGNMENT.match(words[0]):
            words.pop(0)

        if words and words[0].lower() in CHANGE_DIR:
            targets = [w for w in words[1:] if not w.startswith("-")]
            folder = _existing(folder, targets[0]) if targets else folder
        elif words and words[0] == "git":
            where, rest = folder, words[1:]
            while rest and rest[0].startswith("-"):
                option = rest.pop(0)
                if option in GIT_OPTIONS_WITH_VALUE and rest:
                    value = rest.pop(0)
                    where = _existing(where, value) if option == "-C" else where
            if rest:
                found.append((tree_of(where), rest[0], rest[1:]))

        for _ in range(closed):
            folder = outer.pop() if outer else folder
    return found


def _existing(base, path):
    target = _join(base, path)
    return target if os.path.isdir(target) else base
