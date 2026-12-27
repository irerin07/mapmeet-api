---
name: ship-next
description: mapmeet-api 로드맵의 다음 미완료 항목 하나를 결정 질문부터 TDD 구현, 검토, PR, CI 확인, 병합, 브랜치 삭제까지 끝낸다. 사용자가 /ship-next를 입력했을 때만 쓴다.
disable-model-invocation: true
---

# 로드맵 다음 항목 끝내기 (/ship-next)

인자로 로드맵 번호를 받을 수 있다. 없으면 다음 미완료 항목이다. 한 번에 한 항목만 한다.
사용자가 이 스킬을 부른 것은 그 항목의 커밋, push, PR 생성, 병합, 브랜치 삭제를 요청한 것이다.
push 승인 창은 그대로 뜬다. 거절되면 멈춘다.

## 1. 고르고 묻기

1. 저장소 루트의 `develop`에서 `git fetch` 후 `git status -sb`를 본다. 커밋하지 않은 변경이 있으면 멈추고 묻는다. 뒤처졌으면 `git pull --ff-only`.
2. `docs/roadmap.md`에서 다음 항목을 고른다. '한눈에 보기'와 상세 단계, 병합된 PR이 어긋나면 `gh pr list --state merged`로 실제 상태를 확인하고 알린다. `선행`이 끝나지 않았으면 멈추고 묻는다.
3. 기획서 원문, `docs/erd/ERD.md`, `docs/backlog.md`, 관련 코드를 읽고 사용자가 정할 것을 뽑는다. 이미 정해진 것은 다시 묻지 않는다.
4. **질문 전문을 일반 응답 본문에 쓴다.** 질문마다 선택지, 추천, 추천에 대한 가장 강한 반론, 그래도 추천하는 이유를 적는다. AskUserQuestion은 쓰지 않는다. 묻지 않고 정할 구현 세부도 한 줄씩 적는다.
5. 답을 기다린다. 답을 받기 전에는 브랜치도 만들지 않는다. 정할 것이 없으면 없다고 쓰고 이어서 진행한다.

## 2. 구현

1. `git switch -c feature/<기능> develop`
2. 답을 로드맵의 **결정** 단계에 날짜와 함께 적고, `docs/<기능>-checklist.md`를 만들어 커밋한다.
3. `/tdd`로 사이클을 돈다. 테스트 단계는 `.claude/rules/testing.md`를 따른다: 규칙마다 증명할 수 있는 가장 싼 단계에서 한 번만. 스키마 변경은 `/new-migration`.
4. 새로 애매한 규칙이 나오면 추측하지 않는다. `.claude/state/pause.md`에 사유를 쓰고 본문에서 묻는다.

## 3. 전체 테스트

`/verify`가 통과할 때까지 코드를 고친다. 최대 3번 시도하고, 그래도 실패하면 멈추고 보고한다. 환경 문제면 바로 멈춘다. 테스트를 고치거나 지워서 통과시키지 않는다.

## 4. 검토

1. `rule-reviewer` 에이전트에 `git diff origin/develop...HEAD` 범위를 커밋 해시로 준다. 사이클마다 커밋하므로 에이전트의 기본값 `git diff HEAD`는 비어 있다. 이번에 사용자가 정한 결정도 함께 알려 준다.
2. 지적마다 코드에서 확인한다. 맞는 지적은 실패하는 테스트로 재현하고 고친 뒤 커밋한다. 테스트로 재현할 수 없는 구조·문서 지적은 근거를 적고 고친다. 버린 지적은 이유를 남긴다.
3. 이어서 `/harden`을 한다. `src`나 Gradle 설정이 바뀐 브랜치는 통과 기록이 없으면 훅이 PR 생성을 막는다. 기록한 뒤 코드를 고치면 다시 해야 하므로 `rule-reviewer`를 먼저 끝낸다.

## 5. 문서 (같은 PR)

- [ ] API가 바뀌었으면 `docs/api.md`와 Claude Docs 사본
- [ ] 관련 문서: ERD, `docs/backlog.md`의 끝난 항목 삭제, 미룬 일 추가
- [ ] 기획 결정이 있었으면 기획서와 업데이트 로그
- [ ] 로드맵 상세 단계 **와** '한눈에 보기' 체크 둘 다
- [ ] 기능 체크리스트를 PR 설명으로 옮기고 파일 삭제

## 6. 커밋과 push

1. 커밋 메시지는 제목, **빈 줄**, 본문 순서다. 커밋한 뒤 `git log -1 --format=%B`로 둘째 줄이 비었는지 본다.
2. 마지막 커밋에서 `/verify`를 통과시킨다.
3. `git push -u origin feature/<기능>`을 **단독 명령으로** 실행한다. 커밋과 묶으면 훅이 막는다.

## 7. PR과 CI

1. `gh pr create --base develop --head feature/<기능>`을 단독으로 실행하고, 그 PR에 Auto-fix를 켠다.
2. `gh pr checks <번호> --watch`를 백그라운드로 돌려 기다린다. 그다음 상태를 새로 읽는다:
   `gh pr view <번호> --json state,headRefOid,mergeable,statusCheckRollup`
3. 다음이 모두 맞아야 통과다: 검사가 1개 이상 있고, 모두 끝나 성공했고, `headRefOid`가 로컬 `HEAD`와 같고, `mergeable`이 `MERGEABLE`이다. 검사가 아직 안 보이는 것은 통과가 아니라 대기다.
4. **대기 중이거나 실패한 검사가 있으면 병합하지 않는다. 사용자가 CI가 통과했다고 말해도 gh로 직접 확인한다.**
5. 실패하면 로그에서 원인을 찾아 고치고 `/verify` 후 커밋한다. 코드를 바꿨으면 4단계 검토도 고친 부분에 다시 한다. CLAUDE.md Git 절의 네 가지(원인, 수정, diff, `/verify` 결과)를 보여 준 뒤 push하고 2번부터 다시 한다.

## 8. 병합과 정리

1. `gh pr merge <번호> --merge --match-head-commit <확인한 headRefOid>`
2. `gh pr view <번호> --json state,mergedAt,mergeCommit`에서 `MERGED`를 확인한다. 아니면 브랜치를 지우지 않는다.
3. 저장소 루트에서 `git switch develop`, `git pull --ff-only`. 병합 커밋이 들어왔는지 본다.
4. `git branch -d feature/<기능>`. 거절되면 `-D`로 밀지 말고 원인을 본다.
5. `git push origin --delete feature/<기능>`을 단독으로 실행한다.
6. 루트의 `develop`이고 작업 트리가 깨끗한지 확인한다.

## 9. 보고

짧게: PR 링크, 테스트 수(마지막 `/verify`), 내린 결정, 미룬 것과 적어 둔 곳. 다음 항목은 새 세션에서 하자고 권한다.
