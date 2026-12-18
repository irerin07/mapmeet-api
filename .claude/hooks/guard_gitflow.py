"""PreToolUse(Bash|PowerShell): Git Flow 규칙을 어기는 git 명령을 실행 전에 막는다.

- main·develop에 있을 때 git commit / git merge 금지 (합치기는 GitHub PR로만)
- main·develop으로 직접 git push 금지 (태그 push는 허용)
- 새 브랜치 이름은 feature/<소문자-하이픈>, release/X.Y.Z, hotfix/X.Y.Z 만 허용
git 훅(.githooks/)도 같은 규칙을 검사하지만, 여기서 먼저 막아 Claude에게 바로 고칠 방법을 알려 준다.
"""
import json
import os
import re
import subprocess
import sys

sys.stdin.reconfigure(encoding="utf-8")
sys.stderr.reconfigure(encoding="utf-8")

PROTECTED = ("main", "develop")
BRANCH_PATTERN = re.compile(
    r"^(feature/[a-z0-9]+(-[a-z0-9]+)*|release/\d+\.\d+\.\d+|hotfix/\d+\.\d+\.\d+)$")
# 보호 브랜치 이름이 단독으로 쓰인 경우만 (feature/develop-x 같은 이름은 제외)
PROTECTED_REF = re.compile(r"(?<![\w/.-])(?:refs/heads/)?(main|develop)(?![\w/.-])")

data = json.load(sys.stdin)
command = (data.get("tool_input") or {}).get("command") or ""
root = os.environ.get("CLAUDE_PROJECT_DIR") or data.get("cwd") or os.getcwd()


def block(message):
    print(f"차단 (Git Flow): {message}", file=sys.stderr)
    sys.exit(2)


def current_branch():
    result = subprocess.run(["git", "symbolic-ref", "--quiet", "--short", "HEAD"],
                            cwd=root, capture_output=True, text=True)
    return result.stdout.strip()


# 명령을 && ; || | 기준으로 나눠 git 명령마다 검사한다
for part in re.split(r"&&|\|\||;|\|", command):
    words = part.strip().split()
    if len(words) < 2 or words[0] != "git":
        continue
    sub, args = words[1], words[2:]

    if sub in ("commit", "merge") and "--abort" not in args:
        branch = current_branch()
        if branch in PROTECTED:
            block(f"'{branch}'에서 git {sub}을(를) 할 수 없습니다. "
                  "작업은 feature/release/hotfix 브랜치에서 하고, 합치기는 GitHub PR(병합 커밋)로 하세요.")

    elif sub == "push":
        refspecs = [a for a in args if not a.startswith("-")][1:]  # 첫 번째는 원격 이름
        tags_only = "--tags" in args or (refspecs and all(r.startswith("v") or "refs/tags/" in r for r in refspecs))
        if tags_only:
            continue
        targets = refspecs or [current_branch()]
        for refspec in targets:
            destination = refspec.split(":")[-1]
            if destination == "HEAD":
                destination = current_branch()
            if PROTECTED_REF.fullmatch(destination or ""):
                block(f"{destination}에는 직접 push할 수 없습니다. 작업 브랜치를 push하고 "
                      "gh pr create로 PR을 만드세요.")

    elif sub in ("switch", "checkout", "branch"):
        name = None
        if sub == "switch" and args[:1] and args[0] in ("-c", "-C", "--create", "--force-create"):
            name = args[1] if len(args) > 1 else None
        elif sub == "checkout" and args[:1] and args[0] in ("-b", "-B"):
            name = args[1] if len(args) > 1 else None
        elif sub == "branch" and args and not args[0].startswith("-"):
            name = args[0]
        elif sub == "branch" and args[:1] and args[0] in ("-m", "-M") and len(args) > 1:
            name = args[-1]
        if name and not BRANCH_PATTERN.match(name.strip("'\"")):
            block(f"브랜치 이름 '{name}'이(가) 규칙에 맞지 않습니다. "
                  "feature/<영어-소문자-하이픈>, release/X.Y.Z, hotfix/X.Y.Z 중 하나로 만드세요 "
                  "(예: git switch -c feature/signup-login develop).")
