# 템플릿 업데이트 지침

이 문서는 **템플릿 원본을 수정하는 작업자와 AI**가 사용한다. 처음 프로젝트를 만들거나 빌드하는 방법은 [README.md](README.md)에 있다.

## 1. 작업을 시작하기 전에

1. 사용자의 **가장 최근 요청**에서 변경할 항목과 유지할 항목을 구분한다. 이 문서의 본문은 현재 규칙이며, 하단 이력은 변경 당시의 기록이다.
2. `git status --short`로 기존 작업을 확인한다. 수정할 파일과 관련 테스트를 읽고 사용자 변경을 보존한다.
3. **Gradle은 템플릿을 업데이트할 때마다 반드시 최신 버전을 사용한다.** Gradle 버전은 별도로 묻지 않는다. 그 외에 지원 버전 추가·교체·삭제, 공통 Paper API 기준, 다른 빌드 도구 및
   플러그인 버전, 공개 API나 의존 방향 등 결정이 필요한 항목은 사용자에게 묻는다. 이미 지정한 값은 다시 묻지 않는다.
4. 본문과 코드가 다르면 차이를 확인한다. 최신 요청으로 방향이 명확하면 그에 맞춰 둘 다 정리한다. 어느 쪽이 의도인지 불분명하면 해당 변경만 보류하고 사용자에게 확인한다.

예를 들어 “새 NMS 버전을 추가해 줘”라는 요청에서 **기존 버전 삭제**, **최소 지원 버전 상향**, **플러그인 버전 증가**까지 추정하지 않는다.

## 2. 현재 규칙

### 설정을 관리하는 위치

| 대상                                   | 수정할 곳과 확인할 사항                                                                                                                                                                                                                                 |
|----------------------------------------|---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| 이름과 플러그인 정보                   | [gradle.properties](gradle.properties)의 `pluginName` 하나로 루트 이름, Paper 이름, 배포 JAR 이름을 관리한다. 이름만 바꿀 때 패키지와 메인 클래스는 유지한다.                                                                                           |
| Java, Kotlin, Paper, 빌드 도구, 테스트 | [버전 카탈로그](gradle/libs.versions.toml)를 루트와 `build-logic`이 공유한다. 모듈별 빌드 파일에 같은 버전을 반복해서 쓰지 않는다.                                                                                                                      |
| Gradle                                 | [공식 릴리스 목록](https://gradle.org/releases/)에서 최신 버전을 확인한다. [Wrapper 설정](gradle/wrapper/gradle-wrapper.properties)의 배포 URL과 SHA-256을 해당 버전에 맞추고 Wrapper 스크립트와 JAR도 확인한다.                                        |
| 모듈과 빌드 설정                       | [settings.gradle.kts](settings.gradle.kts)가 모듈을 탐색한다. [Conventions.kt](build-logic/src/main/kotlin/buildlogic/Conventions.kt)가 공통 설정과 의존성을 적용한다.                                                                                  |
| 생성과 검증                            | [생성 작업](gradle/generation.gradle.kts)은 새 모듈의 코드를 만든다. [루트 빌드](build.gradle.kts)는 구조, 의존성, NMS 버전과 JAR을 검사한다.                                                                                                           |
| 배포 설정                              | [PluginConvention](build-logic/src/main/kotlin/buildlogic/Conventions.kt)의 `configureMetadata`에서 Resource Factory로 `paper-plugin.yml`을 생성한다. `api-version`은 공통 Paper API 버전에서 가져온다. 수동 YAML이나 별도 치환 작업을 추가하지 않는다. |
| 런타임 의존성                          | `configureDownloads`에서 Gremlin과 Maven Central을 설정한다. Kotlin 표준 라이브러리는 카탈로그의 Kotlin 버전을 공유하고 `runtimeDownload`로 제공한다.                                                                                                   |
| 테스트 서버                            | `configureServers`에서 run-paper의 기본 작업과 NMS 모듈별 실행 작업을 구성한다. `plugin/run/` 아래의 월드, 설정과 캐시는 Git에서 제외한다.                                                                                                              |

현재 적용된 버전은 위 설정 파일에서 읽는다. README의 예시, 이전 작업 보고, 로컬 캐시에 남은 번호를 새 기준으로 삼지 않는다. 최신 Gradle에서 호환성 문제가 발생하면 원인과 필요한 변경 사항을
보고한다. 임의로 이전 버전으로 낮추지 않는다.

### 모듈과 실행 규칙

- **`core`**에는 순수 Kotlin 공용 코드만 둔다. Paper, Minecraft, 다른 내부 모듈에 의존하지 않는다.
- **`features`**는 기능을 등록하고 생명주기를 관리한다. 공통 계약은 `features:api`에 둔다. 기본 템플릿은 개별 기능이 없어도 동작해야 한다. 예제나 검증용 기능을 남기지 않는다.
- **개별 기능**은 다른 기능의 공개 API에 의존하고 `ServiceRegistry`로 서비스를 조회한다. 실행 순서가 필요하면 `Feature.dependencies`에도 기능 ID를 명시한다. NMS가
  필요한 기능에만 `nms:api`를 연결하고 생성자로 전달한다.
- **`nms`**는 서버 버전과 정확히 일치하는 팩토리만 실행한다. 공통 계약은 `nms:api`에 두고, Minecraft 내부 클래스와 Paperweight 개발 번들은 버전별 구현 모듈에서만 사용한다.
- **`plugin`**은 `Main`에서 NMS를 먼저 초기화하고 기능을 시작한다. 개별 구현체
  등록은 [FeatureRegistry](features/src/main/kotlin/dev/blueind/features/FeatureRegistry.kt)
  와 [NmsRegistry](nms/src/main/kotlin/dev/blueind/nms/NmsRegistry.kt)가 담당한다. **Gradle이 모듈을 찾아도 실행 목록에는 직접 등록해야 한다.**
- **실패와 종료** 시에는 초기화에 진입한 기능까지 역순으로 정리하고 서비스 참조를 비운 뒤 NMS를 종료한다. 지원하지 않는 서버이거나 초기화가 실패하면 원인을 기록하고 플러그인 전체를 비활성화한다.
- **게임에 표시하는 모든 텍스트는 반드시 Adventure `Component`(`net.kyori.adventure.text.Component`)를 사용한다.** 채팅, 명령어 응답, 액션바, 타이틀, 보스바,
  인벤토리 제목, 아이템 이름·설명, 엔티티 이름, 접속 종료 사유에도 적용한다. 공용 메시지 API도 `Component`를 주고받는다.
    - 일반 문구는 `Component.text(...)`로 만든다. 설정 파일의 MiniMessage 문구는 읽는 단계에서 `Component`로 변환한다. 사용자 입력은 태그로 해석하지 않고 일반 텍스트로
      삽입한다.
    - 문자열을 직접 전달하는 오버로드와 레거시 색상 코드(`§`, `&`)를 사용하지 않는다. 전송 전에 `toString()`으로 변환하지 않는다.
- **한국어 출력**을 유지한다. 직접 작성하는 로그, 예외, 생성·검증 안내, 작업 설명, 주석과 테스트 이름은 한국어로 쓴다. 명령어, 식별자, 버전, 경로와 원인 예외는 진단할 수 있도록 보존한다. 서버 진단
  로그와 예외 메시지는 문자열로 작성한다.

## 3. 변경 유형별 절차

### Paper 또는 NMS 업데이트

현재 `26.4.1.build.+`는 **26.4.1 계열의 빌드 선택 범위**다. 실행 시 지원하는 서버 버전은 정확히 `26.4.1`다. 빌드 번호가 바뀌어도 `26.4.2`가 자동으로 지원되지는 않는다.

| 요청                    | 적용 방법                                                                                                                                         |
|-------------------------|---------------------------------------------------------------------------------------------------------------------------------------------------|
| 같은 계열에서 빌드 갱신 | `.\gradlew.bat buildPlugin --refresh-dependencies`로 갱신하고 실제 선택된 API와 개발 번들 버전을 확인한다. `+`를 임의로 고정값으로 바꾸지 않는다. |
| 지원 버전 추가          | 아래 순서로 새 버전 모듈을 추가한다. 기존 모듈과 공통 API 기준을 유지한다.                                                                        |
| 공통 API 기준 변경      | 카탈로그의 `paper-api.version.ref`가 가리키는 키를 변경한다. 기준 버전 모듈, 생성된 `api-version`, 모든 지원 버전의 호환성을 확인한다.            |
| 지원 버전 교체·제거     | 사용자와 합의한 대상만 정리한다. 모듈, 등록문, 테스트, 문서를 함께 수정한다. 카탈로그 키는 다른 참조가 없는지 확인한 뒤 제거한다.                 |

새 버전을 추가할 때는 다음 순서를 지킨다.

1. 대상 버전의 Paper API와 개발 번들 제공 여부, 요구 JDK와 매핑 방식을 확인한다. 현재 생성기와 빌드 규칙은 `<버전>.build.+` 형식을 전제로 한다.
2. 루트에서 `.\gradlew.bat createNms "-PmcVersion=<승인된 버전>"`을 실행한다. **다음 Gradle 동기화 전에** 출력된 키를 카탈로그의 `[versions]`에 추가한다.
3. 버전별 구현을 확인하고 `NmsRegistry.register`에 지연 생성 팩토리를 추가한다. 경로, 키, 패키지, 등록 문자열의 대응 예시는 `nms/v26.4.1` → `paper-v26-4-1` →
   `v26_4_1` → `"26.4.1"`다.
4. [기존 버전 테스트](nms/v26.4.1/src/test/kotlin/dev/blueind/nms/v26_4_1/NmsV26_4_1Test.kt)를 참고해 새 구현이 개발 번들에서 올바른 버전을 읽는지
   검증한다. [등록 목록 테스트](nms/src/test/kotlin/dev/blueind/nms/NmsManagerTest.kt)도 통과해야 한다.
5. `.\gradlew.bat :plugin:tasks --all`에서 추가한 버전의 실행 작업을 확인한다. 버전 모듈을 삭제하면 해당 실행 작업도 목록에서 사라져야 한다.

### jpenilla 플러그인 업데이트

세 플러그인의 버전은 [버전 카탈로그](gradle/libs.versions.toml)에서 관리한다. [build-logic 의존성](build-logic/build.gradle.kts)과
`template.plugin`의 적용 ID를 함께 확인한다.

| 플러그인                                         | 유지할 동작과 검증                                                                                                                                                                                                                           |
|--------------------------------------------------|----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `xyz.jpenilla.run-paper`                         | `:plugin:runServer`는 공통 API 기준 버전, `:plugin:runServer26_4_1`은 `nms/v26.4.1`에 대응한다. 두 작업 모두 `:plugin:shadowJar` 결과물을 사용한다. 버전별 실행 경로는 `plugin/run/<버전>/`이다. 같은 경로를 쓰는 작업은 동시에 실행하지 않는다. |
| `xyz.jpenilla.resource-factory-paper-convention` | `:plugin:mainResourceFactory`가 생성한 YAML의 이름·버전·작성자·메인 클래스·API 버전·로더를 확인한다. 생성물 대신 생성 규칙을 수정한다.                                                                                                       |
| `xyz.jpenilla.gremlin-gradle`                    | `:plugin:writeDependencies`가 `dependencies.txt`에 다운로드 대상과 SHA-256을 기록한다. Gremlin의 Java 로더 `DefaultsPaperPluginLoader`가 Kotlin 진입점보다 먼저 실행되어야 한다.                                                             |

Kotlin 표준 라이브러리 자동 추가를 끈 설정을 유지한다. 각 모듈은 컴파일과 테스트에 표준 라이브러리를 사용하고, 배포 JAR에는 Gremlin 로더와 목록을 포함한다. 다른 라이브러리를 추가할 때는
`runtimeDownload`와 Shadow의 `implementation` 중 어디에 둘지 확인한다. Gremlin 대상은 서버에서 접근 가능한 저장소에 있어야 한다.

Windows에서는 `configureServers`가 서버 JVM의 표준 입출력과 오류 출력을 UTF-8로 지정한다. 서버 실행 설정을 바꿨다면 로컬 서버의 활성화 로그와 `say 한글 테스트` 입력을 실제
콘솔에서 검증한다.

로더나 다운로드 구성을 바꾸면 별도 테스트 환경의 빈 캐시에서 첫 다운로드와 재시작 시 캐시 재사용을 확인한다. 기존 서버의 `libraries/`를 지우지 않는다. 실행 방법은 [README](README.md)를
따른다.

### 기능·공통 API·빌드 규칙 업데이트

- 기능 생명주기를 바꾸면 [FeatureManager](features/src/main/kotlin/dev/blueind/features/FeatureManager.kt)
  와 [관련 테스트](features/src/test/kotlin/dev/blueind/features/FeatureManagerTest.kt)를 함께 확인한다. 누락·중복·순환 의존성, 부분 초기화 실패, 역순
  종료와 빈 목록을 검증한다.
- 모듈 구조나 의존 규칙을 바꾸면 **탐색 → Convention Plugin → 생성 작업 → 검증 작업**을 차례로 대조한다. 검증에 실패하면 규칙과 구현 중 무엇이 달라졌는지 확인한다. 통과만을 위해 검사를
  끄지 않는다.
- 생성기를 바꾸면 별도 복사본에서 `createFeature` 또는 `createNms`로 새 모듈을 만들고, 안내대로 등록한 뒤 컴파일한다. 같은 경로로 다시 실행해 기존 파일을 보존하는지도 확인한다.
- 패키지를 변경하면 소스와 `pluginMain`, `pluginGroup`, 생성기의 패키지 경로, JAR 검증 경로를 함께 확인한다. 이름만 바꿀 때는 `pluginName` 한 곳으로 세 이름이 모두 바뀌는지
  확인한다.

## 4. 완료 전 확인

코드나 빌드 설정을 변경했다면 루트에서 다음 명령을 **순서대로** 실행한다.

```powershell
.\gradlew.bat projects
.\gradlew.bat clean buildPlugin
```

- [ ] `.\gradlew.bat --version`으로 확인한 Gradle 버전이 업데이트 시점의 공식 최신 버전과 일치한다.
- [ ] 탐색된 모듈이 요청과 일치하며 테스트와 `verifyModuleStructure`, `verifyModuleDependencies`, `verifyNmsVersions`, `verifyPluginJar`가
  통과했다.
- [ ] `build/libs/<pluginName>-<pluginVersion>.jar`에 진입점, API, 등록한 구현체, Gremlin 로더, `dependencies.txt`와
  `paper-plugin.yml`이 들어 있다. Paper API, 서버 클래스와 Kotlin 표준 라이브러리 클래스는 포함하지 않는다.
- [ ] 실행 작업을 바꿨다면 `.\gradlew.bat :plugin:runServer :plugin:runServer26_4_1 --dry-run`으로 작업 연결을 확인한다. 버전별 작업명은 현재 지원 목록에
  맞춘다. 이 검사는 실제 서버 기동과 구분한다.
- [ ] 서버 동작을 변경했다면 지원 버전별 활성화·종료를 확인한다. 실제 서버에서 확인하지 못한 항목은 빌드·단위 테스트 결과와 구분해 보고한다.
- [ ] 게임에 표시하는 텍스트를 추가하거나 변경했다면 공용 API부터 최종 출력까지 `Component`를 유지했는지 확인한다.
- [ ] 사용법이 달라지면 README를, 규칙이 바뀌면 이 문서 본문과 아래 이력을 함께 수정했다. 문서만 바꾼 경우에는 링크, 경로, 명령과 설명이 현재 코드에 맞는지 대조한다.
- [ ] 마지막으로 `git status --short`와 변경 파일을 확인하고, 변경한 규칙·검증 결과·미확인 사항을 사용자에게 전달한다.

## 5. 규칙 변경 이력

새 항목은 표 맨 위에 추가한다. **실제로 바뀐 규칙과 적용 방법만** 남긴다. 검토 중인 제안, 단순 오탈자 수정, 빌드 결과는 기록하지 않는다.

| 변경일     | 바뀐 규칙                                                       | 적용 방법                                                                                                                     |
|------------|-----------------------------------------------------------------|-------------------------------------------------------------------------------------------------------------------------------|
| 2026-12-22 | Windows 테스트 서버 JVM의 표준 입출력을 UTF-8로 지정한다.       | `configureServers`의 UTF-8 시스템 속성을 유지하고 한글 로그와 명령 입력을 확인한다.                                           |
| 2026-12-22 | 게임에 표시하는 모든 텍스트에 Adventure `Component`를 사용한다. | 공용 메시지 API와 출력 지점에 `Component`를 전달하고 문자열 오버로드와 레거시 색상 코드를 제거한다.                           |
| 2026-12-22 | Kotlin 표준 라이브러리를 Gremlin으로 내려받는다.                | `runtimeDownload`와 체크섬 목록을 확인하고, 첫 실행과 캐시 재사용을 검증한다.                                                 |
| 2026-12-22 | Resource Factory가 Paper 메타데이터를 생성한다.                 | `configureMetadata`와 프로젝트 속성을 수정하고 JAR 내 `paper-plugin.yml`을 확인한다.                                          |
| 2026-12-22 | run-paper로 기준 버전과 NMS 버전별 서버를 실행한다.             | NMS 모듈을 변경하면 실행 작업, 대상 버전, 서버 폴더와 Shadow JAR 연결을 대조한다.                                             |
| 2026-12-22 | 템플릿 업데이트 시 Gradle은 항상 최신 버전을 사용한다.          | 공식 릴리스 목록을 확인하고 Wrapper에 최신 버전을 적용한 뒤 실제 실행 버전을 대조한다.                                        |
| 2026-12-22 | 템플릿이 직접 출력하는 영어 메시지를 한국어로 통일했다.         | 실행 로그와 예외뿐 아니라 Gradle 작업 설명·생성 안내·검증 오류도 한국어로 작성한다. 메시지를 검사하는 테스트도 함께 갱신한다. |
