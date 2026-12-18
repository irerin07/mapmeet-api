"""Stop 훅: 테스트가 하나라도 실패하면 Claude가 턴을 끝내지 못하게 하고, 실패 내용을 돌려줘 계속 고치게 한다.

루프:  Claude 작업 → 턴 종료 시도 → 이 훅이 ./gradlew build 실행
        ├ 통과 → 종료 허용 (통과한 코드 상태를 기록해 두고, 바뀐 게 없으면 다음엔 건너뜀)
        └ 실패 → 종료 차단 + 실패한 테스트·오류 전달 → Claude가 수정 → 다시 종료 시도 → ...

안전장치
- 코드(src, Gradle 설정)에 커밋되지 않은 변경이 없거나, 마지막 통과 이후 바뀐 게 없으면 빌드를 돌리지 않는다.
- Docker가 꺼져 있으면 테스트를 돌릴 수 없으므로 막지 않고 사용자에게 알린다.
- 실패 후 코드를 바꾸지 않고 다시 끝내려 하면(테스트가 틀렸거나 사용자 결정이 필요한 경우) 종료를 허용하고 경고만 띄운다.
- 수정 시도는 최대 MAX_ATTEMPTS번(기본 3번)이다. 세 번째 수정 뒤에도 실패하면 루프를 멈추고 사용자에게 알린다.
"""
import glob
import hashlib
import html
import json
import os
import re
import subprocess
import sys

sys.stdin.reconfigure(encoding="utf-8")
sys.stdout.reconfigure(encoding="utf-8")

MAX_ATTEMPTS = int(os.environ.get("MAPMEET_TEST_GATE_MAX", "3"))  # 실패 후 Claude에게 돌려보내는 최대 횟수
WATCHED = ["src", "build.gradle", "settings.gradle", "gradle"]

data = json.load(sys.stdin)
root = os.environ.get("CLAUDE_PROJECT_DIR") or data.get("cwd") or os.getcwd()
session = data.get("session_id") or "unknown"
state_path = os.path.join(root, ".claude", "state", "test-gate.json")


def git(*args):
    return subprocess.run(["git", *args], cwd=root, capture_output=True).stdout


def load_state():
    try:
        with open(state_path, encoding="utf-8") as f:
            return json.load(f)
    except (OSError, ValueError):
        return {}


def save_state(state):
    os.makedirs(os.path.dirname(state_path), exist_ok=True)
    with open(state_path, "w", encoding="utf-8") as f:
        json.dump(state, f, ensure_ascii=False, indent=2)


def emit(obj):
    print(json.dumps(obj, ensure_ascii=False))
    sys.exit(0)


# 1. 지켜보는 경로에 커밋되지 않은 변경이 있는가
untracked = [p for p in git("ls-files", "--others", "--exclude-standard", "--", *WATCHED).decode().splitlines() if p]
diff = git("diff", "HEAD", "--binary", "--", *WATCHED)
if not diff and not untracked:
    sys.exit(0)

# 2. 마지막으로 통과한 상태와 같은가 (같으면 다시 돌리지 않는다)
digest = hashlib.sha256(git("rev-parse", "HEAD") + diff)
for path in sorted(untracked):
    digest.update(path.encode())
    try:
        with open(os.path.join(root, path), "rb") as f:
            digest.update(f.read())
    except OSError:
        pass
fingerprint = digest.hexdigest()
state = load_state()
if state.get("green_fingerprint") == fingerprint:
    sys.exit(0)

# 실패를 받은 뒤 아무것도 고치지 않고 다시 끝내려 함 → 사용자 판단이 필요한 상황으로 보고 놓아준다
sessions = state.setdefault("sessions", {})
last = sessions.get(session) or {}
if data.get("stop_hook_active") and last.get("failed_fingerprint") == fingerprint:
    sessions.pop(session, None)
    save_state(state)
    emit({"systemMessage": "테스트 게이트: 실패하는 테스트가 남은 채로 종료했습니다 (코드 변경 없이 종료). "
          "Claude의 설명을 확인하세요.\n" + last.get("summary", "")})

# 3. Docker가 없으면 테스트를 돌릴 수 없다
if subprocess.run(["docker", "info"], capture_output=True).returncode != 0:
    emit({"systemMessage": "테스트 게이트: Docker가 꺼져 있어 테스트를 확인하지 못했습니다. Docker Desktop을 켜고 다시 확인하세요."})

# 4. 전체 빌드 (포맷 검사 + 컴파일 + 테스트)
gradlew = os.path.join(root, "gradlew.bat") if os.name == "nt" else "./gradlew"
build = subprocess.run([gradlew, "build", "--console=plain"], cwd=root, capture_output=True,
                       text=True, encoding="utf-8", errors="replace")
if build.returncode == 0:
    state["green_fingerprint"] = fingerprint
    sessions.pop(session, None)
    save_state(state)
    sys.exit(0)

# 5. 실패 요약: 실패한 테스트, 컴파일 오류, 포맷 오류
lines = []
for report in sorted(glob.glob(os.path.join(root, "build", "test-results", "test", "*.xml"))):
    with open(report, encoding="utf-8") as f:
        xml = f.read()
    suite = re.search(r'<testsuite name="([^"]+)"', xml)
    for case in re.finditer(r'<testcase name="([^"]+)"[^>]*>\s*<(?:failure|error) message="([^"]{0,300})', xml):
        message = " ".join(html.unescape(case.group(2)).split())
        lines.append(f"- {suite.group(1).split('.')[-1]}.{case.group(1)}: {message}")
output = build.stdout + build.stderr
lines += [f"- 컴파일: {m.strip()}" for m in re.findall(r"^.*\.java:\d+: error: .*$", output, re.M)[:10]]
if "checkFormat" in output and "FAILED" in output and re.search(r"Task :checkFormat\w* FAILED", output):
    lines.append("- 포맷 검사 실패: ./gradlew format 실행")
if not lines:
    lines = [l for l in output.splitlines() if "FAILED" in l or "What went wrong" in l][:10] or ["- (원인을 찾지 못함: ./gradlew build 출력 확인)"]

summary = "\n".join(lines[:20])
streak = last.get("streak", 0) + 1  # 연속 실패한 빌드 수 = 지금까지 한 수정 시도 + 1
sessions[session] = {"streak": streak, "failed_fingerprint": fingerprint, "summary": summary}
save_state(state)

if streak > MAX_ATTEMPTS:
    sessions.pop(session, None)
    save_state(state)
    emit({"systemMessage": f"테스트 게이트: {MAX_ATTEMPTS}번 수정을 시도했지만 빌드가 계속 실패해 멈췄습니다. "
          f"직접 확인이 필요합니다. 아직 실패하는 항목:\n{summary}"})

emit({
    "decision": "block",
    "reason": (
        f"테스트 게이트 (수정 시도 {streak}/{MAX_ATTEMPTS}): 빌드가 실패해 아직 끝낼 수 없습니다. 전체 테스트가 통과하도록 고치세요.\n"
        f"{summary}\n"
        "규칙: 테스트를 통과시키려고 테스트를 고치거나 지우지 마세요. 테스트가 틀렸거나 사용자 결정이 필요하면 "
        "코드를 바꾸지 말고 이유와 남은 실패를 사용자에게 설명한 뒤 끝내세요. 그때는 게이트가 종료를 허용합니다. "
        f"{MAX_ATTEMPTS}번째 수정 뒤에도 실패하면 게이트가 멈추고 사용자에게 알립니다."
    ),
})
