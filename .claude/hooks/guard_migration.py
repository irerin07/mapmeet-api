"""PreToolUse(Edit|Write|MultiEdit): 커밋된 Flyway 마이그레이션 파일 수정을 막는다.

이미 적용된 마이그레이션을 고치면 Flyway 체크섬이 달라져 기존 DB에서 앱이 뜨지 않는다.
새 파일(HEAD에 없는 V 파일)은 허용한다.
"""
import json
import subprocess
import sys

from work_root import locate_file

sys.stdin.reconfigure(encoding="utf-8")
sys.stderr.reconfigure(encoding="utf-8")

MIGRATION_DIR = "src/main/resources/db/migration/"

data = json.load(sys.stdin)
located = locate_file(data)
if not located:
    sys.exit(0)
root, rel = located
if not rel.lower().startswith(MIGRATION_DIR):
    sys.exit(0)

committed = subprocess.run(["git", "cat-file", "-e", f"HEAD:{rel}"], cwd=root, capture_output=True).returncode == 0
if committed:
    print(
        f"차단: {rel} 은(는) 이미 커밋된 Flyway 마이그레이션입니다. "
        "고치면 기존 DB의 체크섬 검증이 실패합니다. "
        "변경 내용은 새 파일 V{n}__설명.sql 로 추가하세요 (/new-migration 스킬).",
        file=sys.stderr,
    )
    sys.exit(2)
