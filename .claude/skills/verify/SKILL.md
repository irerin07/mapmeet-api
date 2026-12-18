---
name: verify
description: mapmeet-api의 빌드 전체(포맷 검사 + 컴파일 + 실제 MySQL 테스트)를 돌리고 결과를 요약한다. 코드를 바꾼 작업을 "끝났다"고 보고하기 전, 커밋 전, 사용자가 검증·테스트를 요청할 때 쓴다.
---

# 빌드 전체 검증

1. Docker가 떠 있는지 확인한다: `docker info --format '{{.ServerVersion}}'`. 실패하면 사용자에게 Docker Desktop을 켜 달라고 하고 멈춘다.
2. 저장소 루트에서 실행한다 (수 분 걸릴 수 있으니 timeout을 넉넉히):
   ```bash
   ./gradlew build --console=plain 2>&1 | grep -E "error:|warning: \[|FAILED|BUILD|checkFormat" | head -40
   ```
3. 포맷 검사(`checkFormat`)만 실패했다면 `./gradlew format`을 실행하고 2번을 다시 돌린다. 포맷 수정은 사용자에게 따로 묻지 않아도 된다.
4. 테스트 결과를 클래스별로 요약한다:
   ```bash
   python -c "
   import glob,re
   for f in sorted(glob.glob('build/test-results/test/*.xml')):
       s=open(f,encoding='utf-8').read()
       n,t,sk,fa,er=re.search(r'<testsuite name=\"([^\"]+)\" tests=\"(\d+)\" skipped=\"(\d+)\" failures=\"(\d+)\" errors=\"(\d+)\"',s).groups()
       print(f'{n.split(\".\")[-1]}: {t}개 중 실패 {int(fa)+int(er)}, 건너뜀 {sk}')
       for m in re.finditer(r'<testcase name=\"([^\"]+)\"[^>]*>\s*<(?:failure|error) message=\"([^\"]{0,400})',s):
           print('  실패:', m.group(1), '::', m.group(2))
   "
   ```
5. 보고: 전체 통과 여부, 테스트 수, 실패한 테스트와 원인 한 줄씩. 실패를 고치지 못했으면 고쳤다고 말하지 않는다.
