"""PreToolUse(Bash|PowerShell): git push는 실행 전에 항상 사용자 승인을 받는다.

Auto-fix(앱이 CI 실패·충돌·리뷰 댓글로 세션을 깨우는 기능)는 기본으로 고친 커밋을 묻지 않고 push한다.
이 프로젝트는 push를 사용자가 확인하고 하므로, 규칙을 잊어도 push 앞에서 승인 창이 뜨게 한다.
main·develop으로의 push는 guard_gitflow.py가 먼저 막는다.
"""
import json
import re
import sys

sys.stdin.reconfigure(encoding="utf-8")
sys.stdout.reconfigure(encoding="utf-8")

# git push, git -C <dir> push 등. 명령을 && ; || | 줄바꿈 기준으로 나눠 검사한다
GIT_PUSH = re.compile(r"^\s*git(\s+-C\s+\S+|\s+-c\s+\S+)*\s+push(\s|$)")


def is_push(command):
    return any(GIT_PUSH.match(part) for part in re.split(r"&&|\|\||;|\||\n", command))


def main():
    data = json.load(sys.stdin)
    command = (data.get("tool_input") or {}).get("command") or ""
    if not is_push(command):
        return

    print(json.dumps({
        "hookSpecificOutput": {
            "hookEventName": "PreToolUse",
            "permissionDecision": "ask",
            "permissionDecisionReason": "이 프로젝트는 git push 전에 사용자 승인을 받습니다 (Auto-fix로 고친 커밋 포함). "
                                        "무엇을 왜 push하는지 확인하고 승인해 주세요.",
        }
    }, ensure_ascii=False))


if __name__ == "__main__":
    main()
