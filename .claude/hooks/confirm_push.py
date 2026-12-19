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

# git push, git -C <dir> push 등. 명령을 && ; || | 줄바꿈 기준으로 나눠 검사한다
GIT_PUSH = re.compile(r"^\s*git(\s+-C\s+\S+|\s+-c\s+\S+)*\s+push(\s|$)")
MAX_COMMITS = 10
MAX_FILES = 15


def is_push(command):
    return any(GIT_PUSH.match(part) for part in re.split(r"&&|\|\||;|\||\n", command))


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
    files = (git(root, "diff", "--stat=100", span) or "").splitlines()
    if not commits:
        return f"브랜치: {branch} · 새로 올라갈 커밋 없음"

    lines = [f"브랜치: {branch} · 올라갈 커밋 {len(commits)}개"]
    lines += [f"  {c}" for c in commits[:MAX_COMMITS]]
    if len(commits) > MAX_COMMITS:
        lines.append(f"  … 외 {len(commits) - MAX_COMMITS}개")
    lines.append("바뀐 파일:")
    body, total = files[:-1], files[-1:] if files else []
    lines += [f"  {f.strip()}" for f in body[:MAX_FILES]]
    if len(body) > MAX_FILES:
        lines.append(f"  … 외 {len(body) - MAX_FILES}개 파일")
    lines += [f"  {t.strip()}" for t in total]
    return "\n".join(lines)


def main():
    data = json.load(sys.stdin)
    command = (data.get("tool_input") or {}).get("command") or ""
    if not is_push(command):
        return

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
