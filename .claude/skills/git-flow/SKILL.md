---
name: git-flow
description: mapmeet-api의 브랜치 만들기, 커밋, push, PR 생성·병합, 브랜치 삭제, release·hotfix·버전 태그 절차. 사용자가 커밋·push·PR·병합·브랜치 삭제·배포를 요청할 때 쓴다.
---

# Git Flow

커밋, push, PR 생성, PR 병합, 브랜치 삭제는 사용자가 요청할 때만 한다.
예외: `feature/` 브랜치에서 TDD 사이클 하나가 끝나면(체크리스트에 `[x]`) 묻지 않고 그 사이클을 커밋한다 (`/tdd` 4단계).

## 브랜치

| 브랜치 | 역할 | 만드는 곳 → 합치는 곳 |
|---|---|---|
| `main` | 배포된 버전만. 합칠 때마다 버전 태그 `vX.Y.Z` | 직접 커밋·push 금지 |
| `develop` | 다음 배포를 모으는 통합 브랜치 | 직접 커밋·push 금지 |
| `feature/<기능>` | 기능 하나 | `develop` → `develop` |
| `release/<X.Y.Z>` | 배포 준비 (버전, 문서, 막판 버그만. 새 기능 금지) | `develop` → `main`, 그리고 `develop` |
| `hotfix/<X.Y.Z>` | 운영 긴급 수정 | `main` → `main`, 그리고 `develop` |

- 이름은 영어 소문자·숫자·하이픈: `feature/meeting-cancel-vote`, `release/0.1.0`, `hotfix/0.1.1`
- 시작: `git switch -c feature/<기능> develop`

## 커밋
- 메시지는 한국어. 첫 줄에 무엇을 했는지, 본문에 항목을 정리한다
- 커밋 전에 `/verify`로 빌드 전체가 통과했는지 확인한다. pre-commit 훅이 포맷과 브랜치 규칙을 다시 검사한다

## PR과 병합
0. 이 브랜치에서 사용자가 정한 기획 결정이 있으면, push 전에 기획서(Claude Docs, 링크는 CLAUDE.md)에 반영했는지 확인한다. 안 했으면 반영하고, Claude Docs 업데이트 로그에도 버전을 추가한 뒤(링크와 형식은 CLAUDE.md 기준 문서 절), PR 설명에 "기획서 반영: <절 이름>, 로그 vX.Y"를 적는다. 결정이 없으면 "기획서 반영: 없음". API를 추가·변경·삭제했으면 `docs/api.md`와 Claude Docs 'mapmeet API 문서'를 맞췄는지 확인하고 PR 설명에 "API 문서 반영: <API>"를 적는다
1. `git push -u origin <브랜치>` (모든 push는 `confirm_push.py` 훅이 승인 창을 띄운다)
2. `gh pr create --base develop --head feature/<기능>` (release·hotfix는 `--base main`. 합쳐지면 `develop`으로 PR을 하나 더 만든다)
   - 만든 직후 그 PR에 Auto-fix를 켠다 (`mcp__ccd_pr__set_monitor`). Auto-fix로 깨어나면 고치고 `/verify`·커밋까지 하고, push는 실패 원인·수정 diff·`/verify` 결과를 채팅에 보여 준 뒤 승인받고 한다 (CLAUDE.md Git 절)
3. 병합은 사용자가 요청할 때. 먼저 `gh pr checks <번호> --watch`로 CI(빌드 · 포맷 검사 · 테스트) 통과를 확인한다. 무료 비공개 저장소라 브랜치 보호가 없어 GitHub가 막아 주지 않는다
4. `gh pr merge <번호> --merge` (병합 커밋만 허용. 스쿼시·리베이스는 저장소에서 꺼져 있다). 로컬에서 `main`·`develop`으로 merge하지 않는다

## 병합 후
- `git switch develop && git pull --ff-only`
- 브랜치 삭제는 사용자가 요청할 때: `git branch -d <브랜치>` 후 `git push origin --delete <브랜치>`
- release·hotfix가 `main`에 합쳐지면 그 병합 커밋에 `vX.Y.Z` 태그(SemVer, 프로토타입은 `0.x`)를 붙여 push한다
- 기능 하나가 병합되고 브랜치까지 지웠으면, 다음 작업은 새 세션에서 시작하자고 권한다 (지난 기능의 대화가 다음 판단에 섞이지 않게)

## 금지
- `--no-verify`, 강제 push, 볼륨 삭제 (훅이 막는다)
- 새로 클론했으면 `git config core.hooksPath .githooks`
