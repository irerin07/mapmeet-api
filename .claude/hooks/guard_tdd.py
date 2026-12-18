"""PreToolUse(Edit|Write|MultiEdit): 테스트 변경 없이 운영 코드를 고치려 하면 사용자 승인을 요청한다.

TDD에서는 실패하는 테스트가 먼저다. 작업 트리(스테이징 포함)에 src/test 변경이 하나도 없는데
src/main/java 파일을 바꾸려 하면 "ask"로 사용자에게 묻는다. 순수 리팩터링이면 사용자가 승인하면 된다.
"""
import json
import os
import subprocess
import sys

sys.stdin.reconfigure(encoding="utf-8")
sys.stdout.reconfigure(encoding="utf-8")

MAIN_DIR = "src/main/java/"
TEST_DIR = "src/test/"

data = json.load(sys.stdin)
path = (data.get("tool_input") or {}).get("file_path") or ""
root = os.environ.get("CLAUDE_PROJECT_DIR") or data.get("cwd") or os.getcwd()
if not path:
    sys.exit(0)
try:
    rel = os.path.relpath(os.path.abspath(os.path.join(root, path)), root).replace("\\", "/")
except ValueError:
    sys.exit(0)
if not rel.lower().startswith(MAIN_DIR) or rel.endswith("package-info.java"):
    sys.exit(0)

status = subprocess.run(
    ["git", "status", "--porcelain", "--untracked-files=all", "--", TEST_DIR],
    cwd=root, capture_output=True, text=True, encoding="utf-8",
)
if status.returncode != 0 or status.stdout.strip():
    sys.exit(0)  # 테스트 변경이 있음 (또는 git 확인 불가 → 막지 않음)

print(json.dumps({
    "hookSpecificOutput": {
        "hookEventName": "PreToolUse",
        "permissionDecision": "ask",
        "permissionDecisionReason": (
            f"TDD 확인: 테스트 변경 없이 운영 코드({rel})를 수정하려 합니다. "
            "새 기능·버그 수정이면 실패하는 테스트를 먼저 작성해야 합니다. "
            "테스트가 이미 통과하는 상태의 순수 리팩터링일 때만 승인하세요."
        ),
    }
}, ensure_ascii=False))
