"""PreToolUse(Bash|PowerShell): 되돌리기 어려운 명령을 막는다.

막는 것: 강제 push, 훅 우회(--no-verify), 로컬 DB 볼륨 삭제, Flyway clean, 셸로 운영 코드 쓰기.
정말 필요하면 Claude가 아니라 사용자가 직접 실행한다.
"""
import json
import re
import sys

sys.stdin.reconfigure(encoding="utf-8")
sys.stderr.reconfigure(encoding="utf-8")

RULES = [
    (r"\bgit\s+push\b[^\n;&|]*\s(--force\b|--force-with-lease\b|-f\b|\+\S+)", "강제 push"),
    (r"--no-verify\b", "git 훅 우회(--no-verify)"),
    (r"\bdocker(\s+compose|-compose)\s+down\b[^\n;&|]*\s(-v\b|--volumes\b)", "DB 볼륨 삭제(compose down -v)"),
    (r"\bdocker\s+volume\s+(rm|prune)\b", "Docker 볼륨 삭제"),
    (r"flyway\S*\s*clean|flywayClean|spring\.flyway\.clean-disabled\s*=\s*false", "Flyway clean"),
    # TDD 훅(guard_tdd.py)은 Edit/Write에만 걸리므로, 셸로 운영 코드를 쓰는 것도 막는다
    (r"(>>?|\btee\b|\bsed\s+-i|\bperl\s+-[a-z]*i|Set-Content|Add-Content|Out-File)[^\n;&|]*src[/\\]main[/\\]java",
     "셸로 운영 코드(src/main/java) 쓰기 — Edit/Write 도구로 고쳐야 TDD 확인을 거칩니다"),
]

data = json.load(sys.stdin)
command = (data.get("tool_input") or {}).get("command") or ""
for pattern, label in RULES:
    if re.search(pattern, command, re.IGNORECASE):
        print(
            f"차단: {label}은(는) 이 프로젝트에서 Claude가 실행하지 않습니다. "
            "필요하면 이유와 함께 사용자에게 직접 실행을 요청하세요.",
            file=sys.stderr,
        )
        sys.exit(2)
