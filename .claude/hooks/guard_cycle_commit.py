"""PreToolUse(Edit|Write|MultiEdit): 끝난 TDD 사이클을 커밋하기 전에는 다음 사이클을 시작하지 못하게 막는다.

사이클의 끝 = 기능 체크리스트(docs/ 아래 *checklist*.md)에서 항목을 [x]로 바꾼 것.
HEAD에는 [ ]인데 작업 트리에서 [x]가 된 항목이 있으면 "끝났지만 커밋하지 않은 사이클"로 본다.
그 상태에서 src/ 아래 파일(테스트·운영 코드·마이그레이션)을 고치려 하면 차단하고 커밋하라고 알려 준다.

순서: 사이클 Green(/verify) → 체크리스트에 [x] → 커밋 → 다음 사이클 Red.
체크리스트와 다른 문서는 막지 않는다 (체크 표시를 되돌리거나 커밋 전에 문서를 다듬을 수 있게).
"""
import glob
import json
import os
import re
import subprocess
import sys

sys.stdin.reconfigure(encoding="utf-8")
sys.stderr.reconfigure(encoding="utf-8")

GUARDED_DIR = "src/"
CHECKED = re.compile(r"^\s*[-*]\s+\[[xX]\]\s+(.+?)\s*$")

data = json.load(sys.stdin)
path = (data.get("tool_input") or {}).get("file_path") or ""
root = os.environ.get("CLAUDE_PROJECT_DIR") or data.get("cwd") or os.getcwd()
if not path:
    sys.exit(0)
try:
    rel = os.path.relpath(os.path.abspath(os.path.join(root, path)), root).replace("\\", "/")
except ValueError:  # 다른 드라이브
    sys.exit(0)
if not rel.startswith(GUARDED_DIR):
    sys.exit(0)


def checked_items(text):
    return {m.group(1) for m in map(CHECKED.match, text.splitlines()) if m}


def head_text(rel_path):
    result = subprocess.run(["git", "show", f"HEAD:{rel_path}"], cwd=root, capture_output=True)
    return result.stdout.decode("utf-8", "replace") if result.returncode == 0 else ""


uncommitted = []
for file in glob.glob(os.path.join(root, "docs", "**", "*checklist*.md"), recursive=True):
    checklist = os.path.relpath(file, root).replace("\\", "/")
    with open(file, encoding="utf-8") as f:
        now = checked_items(f.read())
    for item in sorted(now - checked_items(head_text(checklist))):
        uncommitted.append(f"{checklist}: {item[:80]}")

if uncommitted:
    print(
        "차단 (사이클 커밋): 끝난 사이클이 아직 커밋되지 않았습니다. 다음 사이클을 시작하기 전에 커밋하세요.\n"
        + "\n".join(f"  - {line}" for line in uncommitted)
        + f"\n고치려던 파일: {rel}\n"
        "순서: /verify로 빌드 통과 확인 → /git-flow 절차로 그 사이클을 커밋 → 다음 사이클 Red.\n"
        "사이클이 아직 안 끝났다면 체크리스트의 [x]를 [ ]로 되돌린 뒤 계속하세요.",
        file=sys.stderr,
    )
    sys.exit(2)
