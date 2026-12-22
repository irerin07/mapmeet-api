"""SessionStart: 이 클론에서 git 훅(.githooks/)이 꺼져 있으면 알린다.

.githooks의 pre-commit·commit-msg·pre-push는 클론마다 `git config core.hooksPath .githooks`를 해야 돈다.
새 클론이나 클라우드 세션에서는 이 설정이 없어 검사가 조용히 빠지므로, 세션을 시작할 때 확인한다.
설정을 대신 바꾸지는 않는다 (사용자 git 설정이므로 켤지는 사용자가 정한다).
"""
import json
import os
import subprocess
import sys

sys.stdin.reconfigure(encoding="utf-8")
sys.stdout.reconfigure(encoding="utf-8")

data = json.load(sys.stdin)
root = os.environ.get("CLAUDE_PROJECT_DIR") or data.get("cwd") or os.getcwd()

result = subprocess.run(["git", "config", "--get", "core.hooksPath"], cwd=root, capture_output=True, text=True)
hooks_path = result.stdout.strip()


def normalized(path):
    return os.path.normcase(os.path.normpath(os.path.join(root, path)))


if hooks_path and normalized(hooks_path) == normalized(".githooks"):
    sys.exit(0)

current = hooks_path or "(설정 없음)"
print(json.dumps({
    "systemMessage": f"git 훅이 꺼져 있습니다 (core.hooksPath: {current}). "
                     "pre-commit·commit-msg·pre-push 검사가 돌지 않습니다. 켜려면: git config core.hooksPath .githooks",
    "hookSpecificOutput": {
        "hookEventName": "SessionStart",
        "additionalContext": f"이 클론은 core.hooksPath가 .githooks가 아니다 ({current}). 커밋 메시지·브랜치·포맷·push 검사가 git에서 돌지 않는다. "
                             "커밋 전에 사용자에게 `git config core.hooksPath .githooks`로 켤지 묻는다. 묻지 않고 설정을 바꾸지 않는다.",
    },
}, ensure_ascii=False))
