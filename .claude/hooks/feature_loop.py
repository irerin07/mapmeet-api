"""기능 루프: 기능 체크리스트가 끝날 때까지 Claude가 턴을 끝내지 못하게 하고 다음 사이클로 돌려보낸다.

test_gate.py(Stop 훅)가 빌드가 Green이라 종료를 허용하려는 순간에만 불린다. 빌드가 실패하거나 환경 문제로
게이트가 멈춘 경우에는 불리지 않으므로, 오류 보고는 test_gate의 규칙을 그대로 따른다.

루프:  사이클 Green → 체크 → 커밋 → 턴 종료 시도 → 이 모듈
        ├ feature/ 브랜치이고 체크리스트에 남은 항목이 있음 → 종료 차단 + "다음 항목 진행" 지시
        ├ Claude가 멈춤 신호(.claude/state/pause.md)를 남김 → 종료 허용 + 사유를 사용자에게 표시
        ├ 연속 두 번 차단했는데 코드·커밋에 아무 진척이 없음 → 막힌 것으로 보고 종료 허용 + 알림
        └ 남은 항목 없음 → 종료 허용 (기능 완료 보고)

남은 항목 = docs/ 아래 *checklist*.md의 "- [ ]" 줄. "(요청 시)"가 붙은 항목(push·PR 등)은 사용자 요청이 있어야
하므로 세지 않는다.
"""
import glob
import hashlib
import json
import os
import re
import subprocess

UNCHECKED = re.compile(r"^\s*[-*]\s+\[ \]\s+(.+?)\s*$")
ON_REQUEST = "(요청 시)"
PAUSE_FILE = os.path.join(".claude", "state", "pause.md")
STATE_FILE = os.path.join(".claude", "state", "feature-loop.json")
MAX_IDLE_BLOCKS = 2


def _git(root, *args):
    return subprocess.run(["git", *args], cwd=root, capture_output=True).stdout


def _remaining(root):
    items = []
    for file in sorted(glob.glob(os.path.join(root, "docs", "**", "*checklist*.md"), recursive=True)):
        checklist = os.path.relpath(file, root).replace("\\", "/")
        with open(file, encoding="utf-8") as f:
            for line in f:
                match = UNCHECKED.match(line)
                if match and ON_REQUEST not in match.group(1):
                    items.append((checklist, match.group(1)))
    return items


def _load(path):
    try:
        with open(path, encoding="utf-8") as f:
            return json.load(f)
    except (OSError, ValueError):
        return {}


def _save(path, state):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        json.dump(state, f, ensure_ascii=False, indent=2)


def decide(root, data):
    """종료를 허용하면 None 또는 {"systemMessage": ...}, 막으면 {"decision": "block", "reason": ...}를 돌려준다."""
    session = data.get("session_id") or "unknown"
    state_path = os.path.join(root, STATE_FILE)
    state = _load(state_path)

    pause_path = os.path.join(root, PAUSE_FILE)
    if os.path.exists(pause_path):
        with open(pause_path, encoding="utf-8") as f:
            reason = f.read().strip()
        os.remove(pause_path)
        state.pop(session, None)
        _save(state_path, state)
        return {"systemMessage": f"기능 루프: Claude가 진행을 멈췄습니다. 확인이 필요합니다.\n{reason[:1500]}"}

    branch = _git(root, "symbolic-ref", "--quiet", "--short", "HEAD").decode().strip()
    remaining = _remaining(root) if branch.startswith("feature/") else []
    if not remaining:
        if state.pop(session, None) is not None:
            _save(state_path, state)
        return None

    # 진척 = HEAD 커밋이나 작업 트리(체크리스트 포함)가 지난 차단 이후 바뀐 것. 훅 상태 파일은 빼고 본다
    exclude = ":(exclude).claude/state"
    progress = hashlib.sha256(_git(root, "rev-parse", "HEAD") + _git(root, "status", "--porcelain", "--", ".", exclude)
                              + _git(root, "diff", "HEAD", "--", ".", exclude)).hexdigest()
    last = state.get(session) or {}
    idle = last.get("idle", 0) + 1 if last.get("progress") == progress else 0
    if idle >= MAX_IDLE_BLOCKS:
        state.pop(session, None)
        _save(state_path, state)
        return {"systemMessage": "기능 루프: 다음 사이클로 돌려보냈지만 진척이 없어 멈췄습니다. 확인이 필요합니다.\n"
                f"남은 항목 {len(remaining)}개, 다음: {remaining[0][1][:120]}"}
    state[session] = {"progress": progress, "idle": idle}
    _save(state_path, state)

    checklist, item = remaining[0]
    return {
        "decision": "block",
        "reason": (
            f"기능 루프: {checklist}에 남은 항목이 {len(remaining)}개 있어 아직 끝낼 수 없습니다. "
            f"사용자에게 묻지 말고 다음 항목을 이어서 진행하세요.\n다음: {item}\n"
            "순서: (진행 중인 사이클이 있으면 마저) Green → /verify → 체크리스트 [x] → 커밋 → 다음 항목 Red.\n"
            "멈춰야 하는 경우(사용자 결정이 필요한 애매한 규칙, 테스트가 틀린 것 같음, 환경 문제, 예상 못 한 특이사항)에만 "
            f"{PAUSE_FILE.replace(os.sep, '/')} 파일에 사유와 확인할 내용을 쓰고 끝내세요. 그때는 종료를 허용합니다."
        ),
    }
