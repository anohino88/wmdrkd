# AugmentWild 8.2.1 설치 및 업그레이드

이 배포물은 **출시 후보**다. [최종 감사와 품질 게이트](https://github.com/anohino88/wmdrkd/blob/work/docs/phase821-final-audit-ko.md)에서 검증 상태를 확인할 수 있다.

## 새 서버

1. Java 25와 [Paper 공식 다운로드](https://papermc.io/downloads/paper)에서 Minecraft 26.3 서버 JAR을 준비한다. 반복 비교에서 사용한 고정 빌드는 **26.3 build 257 STABLE**이다.
2. 새 디렉터리에서 운영자가 Minecraft EULA를 확인한 다음 Paper를 시작하고 정상 종료한다.
3. 이 ZIP의 `plugins/AugmentWild.jar`를 서버의 `plugins/`에 놓고 부팅한 뒤 종료한다. 생성한 설정을 유지하고 `config.example.yml`의 필요한 값만 옮긴다. 운영 월드가 실제로 존재하는지 확인한다.
4. ZIP의 `SHA256SUMS`를 `sha256sum -c SHA256SUMS`로 확인할 수 있다. 공개 팩은 `python3 scripts/install-pack.py --url '<config.example.yml의 URL>'`로 바이트 단위 검증한다.
5. 시작 후 콘솔에서 `aw admin dashboard`, `aw admin arena check`, `aw admin config check`, `aw admin art validate`를 실행한다. 이전 기록이 있으면 참가자로 `/aw history last`를 확인한다.

## 업그레이드와 롤백

1. 진행 중 경기를 종료하고, 복원 대기와 저장 대기열을 확인한 뒤 서버를 정상 종료한다.
2. 기존 JAR과 플러그인 데이터 디렉터리 전체를 백업한다. `config.yml`, `analytics/`, `match-history/`, 플레이어 스냅샷, 보급 복구 원장과 월드 백업을 보존한다.
3. JAR만 교체한다. 부팅 뒤 `/aw admin config migrate --dry-run`으로 변경 내용을 확인하고, 적용하기로 결정하면 `/aw admin config migrate --apply` 후 서버를 재시작한다. 팩 URL과 SHA-1은 그대로 호환된다.
4. 롤백은 서버를 끄고 백업한 JAR 및 데이터로 수행한다. PART 5 결과 파일 스키마 2는 PART 4에서 읽을 수 없다. 최신 데이터를 따로 보존하고, 구버전을 시험할 때는 업그레이드 전 데이터 복제본을 별도 디렉터리에 사용한다. 백업 뒤 기록은 구버전에서 자동으로 가져오지 않는다.

## 명령 및 조작

| 사용자 | 명령과 조작 |
| --- | --- |
| 참가자 | `/aw menu`, `/aw join`, `/aw leave`, `/aw guide` |
| 증강 및 스킬 | `/aw augments`, `/aw skill menu`, `/aw skill bind 1 <id>`, `/aw skill select 1`, `/aw skill use`, 웅크리기 + 손 교환 |
| 정보 | `/aw ui`, `/aw supply`, `/aw track`, `/aw combatlog`, `/aw death`, `/aw history` |
| 관리자 | `/aw admin dashboard`, `/aw admin start`, `/aw admin stop`, `/aw admin stats`, `/aw admin stats export`, `/aw admin recover history` |
| 실험실 | 운영 월드와 다른 기존 월드를 로드하고 `/aw admin test check` 및 `/aw admin test preview`를 사용한다. |

팩을 거부하거나 불러오지 못했다면 메뉴에서 바닐라 표현을 사용할 수 있다. 실제 그래픽과 배율 검증 절차는 [촬영 체크리스트](client-checklist.md)에 있다.
