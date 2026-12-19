"""PreToolUse(Bash|PowerShell): git push는 실행 전에 항상 사용자 승인을 받는다.

Auto-fix(앱이 CI 실패·충돌·리뷰 댓글로 세션을 깨우는 기능)는 기본으로 고친 커밋을 묻지 않고 push한다.
이 프로젝트는 push를 사용자가 확인하고 하므로, 규칙을 잊어도 push 앞에서 승인 창이 뜨게 한다.
승인 창에는 올라갈 커밋과 바뀐 파일을 넣어, 무엇을 push하는지 그 자리에서 볼 수 있게 한다.
main·develop으로의 push는 guard_gitflow.py가 먼저 막는다.
"""
import json
import os
import re
import subprocess
import sys

sys.stdin.reconfigure(encoding="utf-8")
sys.stdout.reconfigure(encoding="utf-8")
sys.stderr.reconfigure(encoding="utf-8")

# git push, git -C <dir> push 등. 명령을 && ; || | 줄바꿈 기준으로 나눠 검사한다
GIT_PUSH = re.compile(r"^\s*git(\s+-C\s+\S+|\s+-c\s+\S+)*\s+push(\s|$)")
MAX_COMMITS = 10
MAX_FILES = 15


# push와 한 명령에 묶이면 승인 창이 실행 전 상태를 보여 주게 되는 기록 변경 명령
HISTORY_CHANGE = re.compile(
    r"^\s*git(\s+-C\s+\S+|\s+-c\s+\S+)*\s+(commit|merge|pull|cherry-pick|revert|reset|rebase|am|switch|checkout)(\s|$)")


def parts(command):
    return re.split(r"&&|\|\||;|\||\n", command)


def is_push(command):
    return any(GIT_PUSH.match(part) for part in parts(command))


def changes_history(command):
    return any(HISTORY_CHANGE.match(part) for part in parts(command))


def git(root, *args):
    result = subprocess.run(["git", *args], cwd=root, capture_output=True, text=True, encoding="utf-8")
    return result.stdout.strip() if result.returncode == 0 else None


def outgoing_range(root):
    """원격에 아직 없는 커밋 범위. 처음 push하는 브랜치는 origin/develop 기준으로 본다"""
    if git(root, "rev-parse", "--abbrev-ref", "@{u}"):
        return "@{u}..HEAD"
    if git(root, "rev-parse", "--verify", "--quiet", "origin/develop"):
        return "origin/develop..HEAD"
    return None


def summary(root):
    branch = git(root, "rev-parse", "--abbrev-ref", "HEAD") or "?"
    span = outgoing_range(root)
    if not span:
        return f"브랜치: {branch} (올라갈 커밋을 계산하지 못함)"

    commits = (git(root, "log", "--format=%h %s", span) or "").splitlines()
    if not commits:
        return f"브랜치 {branch} ‖ 새로 올라갈 커밋 없음"

    # 승인 창은 줄바꿈을 지우므로 한 줄로 읽히게 만든다
    shown = " ".join(f"[{c}]" for c in commits[:MAX_COMMITS])
    if len(commits) > MAX_COMMITS:
        shown += f" … 외 {len(commits) - MAX_COMMITS}개"

    files, added, deleted = [], 0, 0
    for line in (git(root, "diff", "--numstat", span) or "").splitlines():
        plus, minus, path = line.split("\t", 2)
        files.append(path)
        added += int(plus) if plus.isdigit() else 0
        deleted += int(minus) if minus.isdigit() else 0
    file_list = ", ".join(files[:MAX_FILES]) or "없음"
    if len(files) > MAX_FILES:
        file_list += f" … 외 {len(files) - MAX_FILES}개"

    return (f"브랜치 {branch} ‖ 올라갈 커밋 {len(commits)}개: {shown} ‖ "
            f"바뀐 파일 {len(files)}개 (+{added} −{deleted}): {file_list}")


def main():
    data = json.load(sys.stdin)
    command = (data.get("tool_input") or {}).get("command") or ""
    if not is_push(command):
        return

    if changes_history(command):
        print("차단: git push를 commit·merge·reset 같은 명령과 한 번에 실행하지 마세요. 승인 창은 명령 실행 전에 "
              "만들어져서, 묶으면 실제로 올라갈 커밋을 보여 주지 못합니다. 앞 명령을 먼저 실행하고 git push만 따로 실행하세요.",
              file=sys.stderr)
        sys.exit(2)

    root = os.environ.get("CLAUDE_PROJECT_DIR") or data.get("cwd") or os.getcwd()
    print(json.dumps({
        "hookSpecificOutput": {
            "hookEventName": "PreToolUse",
            "permissionDecision": "ask",
            "permissionDecisionReason": "git push 전 사용자 승인 (Auto-fix로 고친 커밋 포함). 코드 diff는 채팅에 있습니다.\n"
                                        + summary(root),
        }
    }, ensure_ascii=False))


if __name__ == "__main__":
    main()
