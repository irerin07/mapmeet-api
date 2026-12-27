"""PreToolUse(Bash|PowerShell): /harden을 통과하지 않은 코드로 PR을 만들지 못하게 막는다.

- 통과 기록(harden_state.py)이 이 브랜치가 바꾼 코드와 같을 때만 gh pr create를 허용한다
- 코드(src, Gradle 설정)를 바꾸지 않은 브랜치(문서·훅만 고침)는 검사하지 않는다
- 기준 브랜치를 찾지 못해 비교할 수 없으면 막는다
- 막지 못하는 것: gh api로 만드는 PR, GitHub 웹이나 앱 버튼으로 만드는 PR
"""
import json
import re
import sys

from harden_state import base_branch, fingerprint, passed_fingerprint
from work_root import git_commands

sys.stdin.reconfigure(encoding="utf-8")
sys.stderr.reconfigure(encoding="utf-8")

# git_commands가 cd와 여러 명령을 따라가 주므로, gh pr create를 git 하위 명령처럼 바꿔 넘긴다
CREATE_PR = re.compile(r"(?<![\w./\\-])gh(?:\.exe)?(?:\s+(?:-R|--repo)[\s=]\S+)?\s+pr\s+(?:create|new)\b")
MARK = "gh-pr-create"
HISTORY_CHANGE = ("commit", "merge", "pull", "cherry-pick", "revert", "reset", "rebase", "am", "switch", "checkout")


def block(message):
    print(f"차단 (harden): {message}", file=sys.stderr)
    sys.exit(2)


def main():
    data = json.load(sys.stdin)
    command = (data.get("tool_input") or {}).get("command") or ""
    commands = git_commands({**data, "tool_input": {"command": CREATE_PR.sub(f"git {MARK}", command)}})
    roots = [root for root, sub, _ in commands if sub == MARK]
    if not roots:
        return

    if any(sub in HISTORY_CHANGE for _, sub, _ in commands):
        block("commit·merge 같은 명령과 PR 생성을 묶으면 실행 전 코드로 검사하게 됩니다. gh pr create만 따로 실행하세요.")

    for root in roots:
        current = fingerprint(root)
        if current is None:
            block(f"{base_branch(root)}을(를) 찾지 못해 바뀐 코드를 비교할 수 없습니다. git fetch 후 다시 실행하세요.")
        if current and current != passed_fingerprint(root):
            block("이 브랜치의 지금 코드는 /harden을 통과하지 않았습니다 (통과한 뒤 코드를 고쳤어도 다시 해야 합니다). "
                  "/harden을 실행해 통과를 기록한 뒤 PR을 만드세요.")


if __name__ == "__main__":
    main()
