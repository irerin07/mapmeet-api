"""/harden 통과 기록. guard_harden.py(PR 생성 차단 훅)가 읽는다.

기록: python .claude/hooks/harden_state.py record --rounds 2 --fixed 3 --unresolved 0
통과는 "이 브랜치가 바꾼 코드"에 대해 남긴다. 코드가 한 글자라도 달라지면 무효가 되고, 문서만 고치거나 다른 파일이 바뀐
develop을 합치는 것은 괜찮다. 기록 파일은 .claude/state/(git에 올리지 않음)에 있다.

막을 수 있는 것과 없는 것: 커밋하지 않은 코드, 실패했거나 코드보다 오래된 테스트 결과, 남은 결함이 있으면 기록하지 않는다.
하지만 --unresolved 0이 사실인지는 스크립트가 알 수 없다. 실수로 빠뜨리는 것을 막는 장치이지 속이는 것을 막는 장치는 아니다.
"""
import argparse
import glob
import hashlib
import json
import os
import re
import subprocess
import sys
from datetime import datetime

from work_root import work_root

WATCHED = ("src", "build.gradle", "settings.gradle", "gradle")
STATE_FILE = os.path.join(".claude", "state", "harden.json")


def _git(root, *args):
    result = subprocess.run(["git", *args], cwd=root, capture_output=True)
    return result.stdout if result.returncode == 0 else None


def base_branch(root):
    """hotfix는 main에서, 나머지(feature·release)는 develop에서 갈라진 뒤의 변경을 본다"""
    branch = (_git(root, "symbolic-ref", "--quiet", "--short", "HEAD") or b"").decode().strip()
    return "origin/main" if branch.startswith("hotfix/") else "origin/develop"


def fingerprint(root):
    """이 브랜치가 바꾼 코드의 지문. 바꾼 코드가 없으면 "", 기준 브랜치를 찾지 못하면 None"""
    diff = _git(root, "diff", "--binary", "--no-color", "--no-ext-diff", f"{base_branch(root)}...HEAD", "--", *WATCHED)
    if diff is None:
        return None
    # 줄 번호와 파일 해시는 뺀다. develop을 합치면 내 변경이 그대로여도 이 값은 달라진다
    lines = [line for line in diff.split(b"\n") if not line.startswith((b"index ", b"@@ "))]
    return hashlib.sha256(b"\n".join(lines)).hexdigest() if diff else ""


def passed_fingerprint(root):
    try:
        with open(os.path.join(root, STATE_FILE), encoding="utf-8") as f:
            return json.load(f).get("fingerprint")
    except (OSError, ValueError):
        return None


def _test_problem(root):
    """테스트 결과를 통과 근거로 쓸 수 없는 이유. 쓸 수 있으면 None"""
    reports = glob.glob(os.path.join(root, "build", "test-results", "test", "*.xml"))
    if not reports:
        return "테스트 결과가 없습니다. /verify를 먼저 실행하세요."

    for report in reports:
        with open(report, encoding="utf-8") as f:
            suite = re.search(r"<testsuite [^>]*>", f.read())
        if not suite or re.search(r'(?:failures|errors)="[1-9]', suite.group(0)):
            return f"테스트가 실패했습니다: {os.path.basename(report)}"

    changed = (_git(root, "diff", "--name-only", "-z", f"{base_branch(root)}...HEAD", "--", *WATCHED) or b"").decode()
    paths = [os.path.join(root, path) for path in changed.split("\0") if path]
    newest_code = max((os.path.getmtime(path) for path in paths if os.path.exists(path)), default=0)
    if max(map(os.path.getmtime, reports)) < newest_code:
        return "테스트 결과가 코드보다 오래됐습니다. /verify를 다시 실행하세요."
    return None


def record(root, rounds, fixed, unresolved):
    """통과를 기록하고 None을, 기록할 수 없으면 이유를 돌려준다"""
    if unresolved:
        return f"해결하지 못한 결함이 {unresolved}개 있습니다. 고치거나 사용자에게 어떻게 할지 물어보세요."
    if _git(root, "status", "--porcelain", "--untracked-files=all", "--", *WATCHED):
        return "커밋하지 않은 코드가 있습니다. 커밋한 뒤 기록하세요."
    passed = fingerprint(root)
    if passed is None:
        return f"{base_branch(root)}을(를) 찾지 못했습니다. git fetch를 실행하세요."
    problem = _test_problem(root)
    if problem:
        return problem

    path = os.path.join(root, STATE_FILE)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        json.dump({"fingerprint": passed, "commit": (_git(root, "rev-parse", "HEAD") or b"").decode().strip(),
                   "rounds": rounds, "fixed": fixed, "recorded_at": datetime.now().isoformat(timespec="seconds")},
                  f, ensure_ascii=False, indent=2)
    return None


def main():
    sys.stdout.reconfigure(encoding="utf-8")
    sys.stderr.reconfigure(encoding="utf-8")
    parser = argparse.ArgumentParser(description="/harden 통과를 기록한다")
    options = parser.add_subparsers(dest="command", required=True).add_parser("record")
    for name in ("--rounds", "--fixed", "--unresolved"):
        options.add_argument(name, type=int, required=True)
    args = parser.parse_args()

    problem = record(work_root({"cwd": os.getcwd()}), args.rounds, args.fixed, args.unresolved)
    if problem:
        print(f"기록하지 않음: {problem}", file=sys.stderr)
        sys.exit(1)
    print("/harden 통과를 기록했습니다.")


if __name__ == "__main__":
    main()
