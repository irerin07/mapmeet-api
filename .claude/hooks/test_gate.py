"""Stop 훅: 테스트가 하나라도 실패하면 Claude가 턴을 끝내지 못하게 하고, 실패 내용을 돌려줘 계속 고치게 한다.

루프:  Claude 작업 → 턴 종료 시도 → 이 훅이 ./gradlew build 실행
        ├ 통과 → 기능 루프(feature_loop.py)에 넘김: 체크리스트가 남았으면 다음 사이클로 돌려보내고, 끝났으면 종료 허용
        │        (통과한 코드 상태를 기록해 두고, 바뀐 게 없으면 다음엔 빌드를 건너뜀)
        └ 실패 → 종료 차단 + 실패한 테스트·오류 전달 → Claude가 수정 → 다시 종료 시도 → ...

안전장치
- 코드(src, Gradle 설정)에 커밋되지 않은 변경이 없거나, 마지막 통과 이후 바뀐 게 없으면 빌드를 돌리지 않는다.
- Docker가 꺼져 있으면 테스트를 돌릴 수 없으므로 막지 않고 사용자에게 알린다.
- 실패 후 코드를 바꾸지 않고 다시 끝내려 하면(테스트가 틀렸거나 사용자 결정이 필요한 경우) 종료를 허용하고 경고만 띄운다.
- 수정 시도는 최대 MAX_ATTEMPTS번(기본 3번)이다. 세 번째 수정 뒤에도 실패하면 루프를 멈추고 사용자에게 알린다.
- 실패가 기능·로직·알고리즘(코드) 오류가 아니면 루프에 넣지 않고 바로 사용자에게 알린다.
    · 환경 문제: Docker/Testcontainers, 네트워크, 디스크, 파일 잠금, JDK, 권한 등 → Claude가 코드로 고칠 수 없다
    · 원인 불명: 실패한 테스트·컴파일 오류·포맷 오류 중 무엇도 확인되지 않음 → 추측으로 코드를 고치지 않는다
"""
import glob
import hashlib
import html
import json
import os
import re
import shutil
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


def green():
    """빌드가 Green(또는 확인할 코드 변경 없음)이라 종료할 수 있는 상태. 기능 루프가 남은 사이클이 있으면 막는다."""
    sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
    import feature_loop

    decision = feature_loop.decide(root, data)
    if decision:
        emit(decision)
    sys.exit(0)


# 1. 지켜보는 경로에 커밋되지 않은 변경이 있는가
untracked = [p for p in git("ls-files", "--others", "--exclude-standard", "--", *WATCHED).decode().splitlines() if p]
diff = git("diff", "HEAD", "--binary", "--", *WATCHED)
if not diff and not untracked:
    green()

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
    green()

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

# 4. 전체 빌드 (포맷 검사 + 컴파일 + 테스트). --continue로 실패를 한 번에 모은다.
#    이전 실행의 테스트 결과가 남아 있으면 컴파일 실패 때 옛 실패를 보고하게 되므로 먼저 지운다.
results_dir = os.path.join(root, "build", "test-results", "test")
shutil.rmtree(results_dir, ignore_errors=True)
gradlew = os.path.join(root, "gradlew.bat") if os.name == "nt" else "./gradlew"
build = subprocess.run([gradlew, "build", "--continue", "--console=plain"], cwd=root, capture_output=True,
                       text=True, encoding="utf-8", errors="replace")
if build.returncode == 0:
    state["green_fingerprint"] = fingerprint
    sessions.pop(session, None)
    save_state(state)
    green()

output = build.stdout + build.stderr
reports = []
for report in sorted(glob.glob(os.path.join(results_dir, "*.xml"))):
    with open(report, encoding="utf-8") as f:
        reports.append(f.read())
# 환경 문제는 실패 메시지·스택 트레이스와 Gradle 출력에서만 찾는다. 테스트의 일반 로그(system-out/err)에는
# "Found Docker environment ..." 같은 정상 메시지가 있어 잘못 걸리기 때문이다.
failures_only = [re.sub(r"<system-(?:out|err)>.*?</system-(?:out|err)>", "", xml, flags=re.S) for xml in reports]
everything = output + "\n".join(failures_only)

# 5. 코드 오류가 아닌 실패(환경 문제)는 루프 없이 바로 사용자에게 알린다
#    (분류, 찾을 문구, 사용자가 할 일). 위에서부터 먼저 맞는 것을 쓴다.
ENVIRONMENT = [
    ("Docker·Testcontainers", r"Could not find a valid Docker environment|Cannot connect to the Docker daemon|"
     r"ContainerLaunchException|ContainerFetchException|DockerClientException|toomanyrequests",
     "Docker Desktop이 켜져 있는지, 이미지를 받을 수 있는지 확인하세요."),
    ("네트워크", r"UnknownHostException|Could not (?:GET|HEAD|resolve) '?https?://|Connect(?:ion)? timed out|Read timed out|"
     r"SSLHandshakeException|PKIX path building failed|Network is unreachable",
     "인터넷 연결이나 프록시·방화벽 설정을 확인하세요 (의존성·이미지 다운로드 실패)."),
    ("디스크 공간", r"No space left on device|not enough space on the disk",
     "디스크 공간을 확보하세요."),
    ("파일 잠금·권한", r"being used by another process|Timeout waiting to lock|Unable to delete (?:file|directory)|"
     r"Permission denied|Access is denied",
     "IDE나 다른 Gradle·Java 프로세스가 파일을 잡고 있는지 확인하세요."),
    ("JDK·Gradle 환경", r"No matching toolchains|Could not determine java version|Unsupported class file major version|"
     r"Gradle build daemon disappeared unexpectedly|Could not create the Java Virtual Machine",
     "JDK 21 설치와 Gradle 데몬 상태를 확인하세요 (./gradlew --stop 후 재시도)."),
]
for label, pattern, action in ENVIRONMENT:
    hits = [l.strip() for l in everything.splitlines() if re.search(pattern, l)]
    if hits:
        cleaned = [re.sub(r"<[^>]*>", "", html.unescape(h)).strip()[:200] for h in hits]
        evidence = "\n".join(f"  {c}" for c in list(dict.fromkeys(cleaned))[:3])
        sessions.pop(session, None)
        save_state(state)
        emit({"systemMessage": f"테스트 게이트: 코드 오류가 아니라 환경 문제({label})로 빌드가 실패해 수정 루프를 돌리지 않았습니다.\n"
              f"{action}\n근거:\n{evidence}"})

# 6. 코드 오류 모으기: 실패한 테스트, 컴파일 오류, 의존성 설정 오류, 포맷 오류
lines = []
for xml in reports:
    suite = re.search(r'<testsuite name="([^"]+)"', xml)
    for case in re.finditer(r'<testcase name="([^"]+)"[^>]*>\s*<(?:failure|error) message="([^"]{0,300})', xml):
        message = " ".join(html.unescape(case.group(2)).split())
        lines.append(f"- {suite.group(1).split('.')[-1]}.{case.group(1)}: {message}")
lines += [f"- 컴파일: {m.strip()}" for m in re.findall(r"^.*\.java:\d+: error: .*$", output, re.M)[:10]]
lines += [f"- 의존성 설정: {m.strip()}" for m in re.findall(r"^\s*> Could not find [\w.\-]+:[\w.\-]+:\S+.*$", output, re.M)[:5]]
if re.search(r"Task :checkFormat\w* FAILED", output):
    lines.append("- 포맷 검사 실패: ./gradlew format 실행")

if not lines:
    # 코드 오류로 확인되지 않음 → 추측으로 고치지 않고 사용자에게 알린다
    detail = [l.strip() for l in output.splitlines() if "What went wrong" in l or l.strip().startswith(">")][:8]
    sessions.pop(session, None)
    save_state(state)
    emit({"systemMessage": "테스트 게이트: 빌드가 실패했지만 실패한 테스트·컴파일 오류·포맷 오류가 확인되지 않아 "
          "코드 문제로 판단할 수 없습니다. 수정 루프를 돌리지 않았습니다. ./gradlew build 출력을 확인하세요.\n"
          + "\n".join(f"  {d}" for d in detail)})

summary = "\n".join(list(dict.fromkeys(lines))[:20])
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
        f"테스트 게이트 (수정 시도 {streak}/{MAX_ATTEMPTS}): 코드 오류로 빌드가 실패해 아직 끝낼 수 없습니다. 전체 테스트가 통과하도록 고치세요.\n"
        f"{summary}\n"
        "규칙: 테스트를 통과시키려고 테스트를 고치거나 지우지 마세요. 테스트가 틀렸거나 사용자 결정이 필요하면 "
        "코드를 바꾸지 말고 이유와 남은 실패를 사용자에게 설명한 뒤 끝내세요. 그때는 게이트가 종료를 허용합니다. "
        f"{MAX_ATTEMPTS}번째 수정 뒤에도 실패하면 게이트가 멈추고 사용자에게 알립니다."
    ),
})
