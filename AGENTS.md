# AGENTS.md

이 문서는 이 템플릿으로 Paper 플러그인을 개발·수정하는 **사용자와 AI 에이전트**가 따라야 할 아키텍처 계약, 구현 규칙, 작업 절차와 검증 기준을 정리합니다.

- 처음 설치·실행하는 방법: [README.md](README.md)
- 템플릿 원본 자체(Gradle·Paper·빌드 규칙 등)를 업그레이드할 때: [UPDATE.md](UPDATE.md)

## 1. 프로젝트 개요 및 기본 전제

- **템플릿 시작 시 최신 버전 세팅**: 이 템플릿을 내려받아 새 프로젝트를 시작할 때는 개발에 들어가기 전에 [gradle-wrapper.properties](gradle/wrapper/gradle-wrapper.properties)와 [gradle/libs.versions.toml](gradle/libs.versions.toml)의 Gradle, Java(Paper 요구 버전), Kotlin, Paper API·개발 번들, 빌드 플러그인·테스트 라이브러리 전체를 최신 버전으로 확인·갱신합니다. Paper 버전이 바뀌었다면 `nms/v<버전>/` 모듈과 [NmsRegistry.kt](nms/src/main/kotlin/dev/blueind/nms/NmsRegistry.kt)도 함께 교체하고 `.\gradlew.bat clean buildPlugin` 통과를 확인한 뒤 개발을 시작합니다.
- **대상 환경**: Paper `26.4.1`, JDK `25`, Kotlin `2.5.0`, Gradle `9.9.4`, JUnit `6.1.3`
- **명령 실행**: Windows PowerShell 기준 `.\gradlew.bat` 사용 (Linux/macOS는 `./gradlew`).
- **설정 일원화**:
    - 프로젝트·플러그인 메타데이터: [gradle.properties](gradle.properties) (`pluginName`, `pluginGroup`, `pluginMain`,
      `pluginAuthor`, `pluginVersion`)
    - 모든 도구·라이브러리 버전: [gradle/libs.versions.toml](gradle/libs.versions.toml) (루트와 `build-logic` 공유). 모듈별
      `build.gradle.kts`에 버전 문자열을 중복 작성하지 않습니다.
    - 모듈 공통 빌드 설정: [Conventions.kt](build-logic/src/main/kotlin/buildlogic/Conventions.kt)
- **이름·패키지 변경 범위**:
    - 플러그인 이름만 바꿀 때는 [gradle.properties](gradle.properties)의 `pluginName` 한 곳만 수정합니다.
    - 패키지를 변경할 때는 소스 패키지, `pluginGroup`,
      `pluginMain`, [gradle/generation.gradle.kts](gradle/generation.gradle.kts), [build.gradle.kts](build.gradle.kts)의
      `verifyPluginJar` 경로를 함께 맞춥니다.
- **메타데이터 생성**: `paper-plugin.yml`은 Resource Factory가 `PluginConvention.configureMetadata`에서 자동 생성합니다.
  `src/main/resources/paper-plugin.yml`이나 `plugin.yml`을 수동 생성하지 않습니다.

## 2. 모듈 구조와 의존 규칙

아래 경계는 루트 [build.gradle.kts](build.gradle.kts)의 `verifyModuleStructure`와 `verifyModuleDependencies`로 자동 강제됩니다.

| 모듈                   | Convention 플러그인    | 역할                                                     | 허용되는 내부 모듈 의존성                          | 금지 사항                                                                                     |
|------------------------|------------------------|----------------------------------------------------------|----------------------------------------------------|-----------------------------------------------------------------------------------------------|
| `:core`                | `template.core`        | Paper/Minecraft 독립 공용 Kotlin 코드                    | 없음                                               | `io.papermc.*`, `org.bukkit`, `org.spigotmc`, `net.minecraft` 의존 금지                       |
| `:features:api`        | `template.feature-api` | `Feature`, `FeatureContext`, `ServiceRegistry` 공통 계약 | `:core`                                            | 구현체·NMS 내부 클래스 포함 금지                                                              |
| `:features:<이름>:api` | `template.feature-api` | 기능의 공개 서비스 인터페이스·DTO                        | `:core`                                            | 기능 구현 모듈 의존 금지                                                                      |
| `:features:<이름>`     | `template.feature`     | 개별 기능 구현                                           | `:core`, `:features:api`, 공개 `*:api`, `:nms:api` | 다른 기능 구현 모듈(`:features:<다른이름>`) 직접 의존 금지, `net.minecraft`·`dev-bundle` 금지 |
| `:features`            | `template.features`    | 기능 등록·생명주기·서비스 관리                           | `:features:api`, `:nms:api`, 개별 기능 모듈        | 비즈니스 로직 직접 구현 지양                                                                  |
| `:nms:api`             | `template.nms-api`     | 버전에 독립적인 `Nms` 인터페이스                         | `:core`                                            | `net.minecraft`·`dev-bundle` 금지                                                             |
| `:nms:v<버전>`         | `template.nms-version` | 마인크래프트 버전별 NMS 구현                             | `:core`, `:nms:api`                                | **유일하게** `net.minecraft.*` 및 Paperweight `dev-bundle` 사용 허용                          |
| `:nms`                 | `template.nms`         | 서버 버전에 맞는 NMS 구현체 선택·종료                    | `:nms:api`, `:nms:v<버전>`                         | 버전별 구현 로직 직접 작성 금지                                                               |
| `:plugin`              | `template.plugin`      | 진입점(`Main`), Shadow JAR, Gremlin, `run-paper`         | `:features`, `:nms`                                | 개별 기능·NMS 구현체 직접 참조 금지                                                           |

## 3. 핵심 구현 규칙

### 모듈 탐색과 등록

- [settings.gradle.kts](settings.gradle.kts)가 `features/<이름>/build.gradle.kts`와 `nms/v<버전>/build.gradle.kts`를 자동 탐색해
  Gradle 모듈로 포함합니다.
- **탐색만으로 서버에서 실행되지 않습니다.** 실행할 구현체는 반드시 레지스트리에 직접 등록합니다.
    - 기능 등록: [FeatureRegistry.kt](features/src/main/kotlin/dev/blueind/features/FeatureRegistry.kt)
    - NMS 등록: [NmsRegistry.kt](nms/src/main/kotlin/dev/blueind/nms/NmsRegistry.kt)
- 새 기능이나 NMS 버전을 추가할 때 [Main.kt](plugin/src/main/kotlin/dev/blueind/Main.kt)는 수정하지 않습니다.

### 기능 생명주기와 서비스 연동

- `Feature` 구현 클래스의 생성자는 의존성 수신 용도로만 사용하고, 리소스 초기화는 `onLoad()`/`onEnable()`, 해제는 `onDisable()`에 둡니다.
- `onLoad()` 또는 `onEnable()` 도중 예외가
  발생해도 [FeatureManager](features/src/main/kotlin/dev/blueind/features/FeatureManager.kt)가 진입한 기능까지 역순으로 `onDisable()`을
  호출합니다. 일부 자원만 초기화된 상태에서도 안전하게 정리되도록 구현합니다.
- **필수 기능 연동**:
    1. 제공 측 `features/<제공>/api/build.gradle.kts`에 `plugins { id("template.feature-api") }`를 적용하고 인터페이스를 정의합니다
       (`FeatureConvention`이 같은 기능의 `:api`를 자동 연결).
    2. 소비 측 `features/<소비>/build.gradle.kts`에 `implementation(project(":features:<제공>:api"))`를 추가합니다.
    3. 소비 측 `Feature`에 `override val dependencies = setOf("<제공>")`을 선언합니다.
    4. 제공 측 `onEnable()`에서 공개 인터페이스 타입으로 등록합니다: `context.services.register(MyService::class, impl)`
    5. 소비 측 `onEnable()`에서 조회합니다: `context.services.get<MyService>()` (또는 `get(MyService::class)`).
- **선택적 기능 연동**: `context.services.getOrNull<MyService>()`를 사용합니다. `dependencies`에 선언하지 않은 경우 `onEnable()` 순서는 보장되지 않으므로
  실제 이벤트·명령어 처리 시점에 조회합니다.
- **NMS 사용**: NMS가 필요한 기능에만 `implementation(project(":nms:api"))`를 추가하고 `FeatureRegistry`에서 생성자로 `nms`를 전달합니다.

### 게임 텍스트 (Adventure Component 전용)

- 게임에 표시하는 모든 텍스트는 반드시 `net.kyori.adventure.text.Component`로 작성합니다.
    - 대상: 채팅, 명령어 응답, 액션바, 타이틀, 보스바, 인벤토리 제목, 아이템 이름·설명, 엔티티 이름, 접속 종료 사유, 공용 메시지 API.
- 일반 문구는 `Component.text(...)`로 만들고, 설정 파일의 MiniMessage 문구는 읽는 단계에서 `Component`로 파싱합니다. 사용자 입력은 태그로 해석하지 않고 일반 텍스트로
  삽입합니다.
- 문자열을 직접 전송하는 레거시 오버로드, 레거시 색상 코드(`§`, `&`), 전송 전 `toString()` 변환을 사용하지 않습니다.

### 한국어 메시지 규칙

- 직접 작성하는 서버 콘솔 로그, 예외 메시지, Gradle 작업 설명·오류, 주석, 테스트 이름은 한국어 문자열로 작성합니다.
- 명령어, 식별자, 버전, 파일 경로, 원인 예외는 진단에 필요한 원형을 그대로 보존합니다.

### 라이브러리 및 패키징

- [gradle.properties](gradle.properties)에 `kotlin.stdlib.default.dependency=false`가 설정되어 있으며, Kotlin 표준 라이브러리는 Gremlin
  (`runtimeDownload`)이 서버 시작 시 내려받습니다.
- 새 외부 라이브러리는 제공 방식에 따라 한 곳에만 올바르게 선언합니다.
    - 서버 제공 라이브러리: 사용하는 모듈에 `compileOnly`
    - 배포 JAR에 번들링: 사용하는 모듈에 `implementation` (Shadow가 포함)
    - 서버 시작 시 Gremlin 다운로드: [plugin/build.gradle.kts](plugin/build.gradle.kts)에 `add("runtimeDownload", libs.<별칭>)` +
      사용하는 모듈에 `compileOnly` (필요 시 `testImplementation`). 같은 라이브러리를 `implementation`으로 중복 포함하지 않습니다.

### Gradle Configuration Cache 유지

- [gradle.properties](gradle.properties)에 `org.gradle.configuration-cache=true`가 활성화되어 있습니다.
- 루트나 `gradle/`의 커스텀 Gradle 작업을 수정·추가할 때 `doLast` 안에서 `Project`, `subprojects`, `providers`, 스크립트 최상위 함수를 직접 참조하지 마세요.
  구성 시점에 필요한 값만 캡처하거나 정적 객체·태스크 클래스로 분리합니다.

## 4. 자주 쓰는 작업 절차

### 새 기능 모듈 추가

1. 루트에서 생성기 실행:
   ```powershell
   .\gradlew.bat createFeature -PmoduleName=<기능명>
   ```
    - `<기능명>`은 영문 소문자로 시작하는 소문자·숫자·하이픈 조합이며 `api`, `build`, `src`, `out`은 예약어입니다.
2. 공개 서비스가 필요하면 `features/<기능명>/api/build.gradle.kts`에 `plugins { id("template.feature-api") }`를 추가합니다.
3. [FeatureRegistry.kt](features/src/main/kotlin/dev/blueind/features/FeatureRegistry.kt)의 `register`에
   `manager.register(...)`를 추가합니다.
4. 단위 테스트를 작성하고 아래 검증 명령을 실행합니다.

### 새 NMS 버전 모듈 추가

1. 루트에서 생성기 실행:
   ```powershell
   .\gradlew.bat createNms "-PmcVersion=<버전>"
   ```
2. **다음 Gradle 동기화 전에** [gradle/libs.versions.toml](gradle/libs.versions.toml)의 `[versions]`에
   `paper-v<버전-하이픈> = "<버전>.build.+"` 항목을 추가합니다(예: `paper-v26-4-1 = "26.4.1.build.+"`).
3. 생성된 `nms/v<버전>/` 구현을 작성하고 [NmsV26_4_1Test.kt](nms/v26.4.1/src/test/kotlin/dev/blueind/nms/v26_4_1/NmsV26_4_1Test.kt)를 참고해 버전
   조회 테스트를 추가합니다.
4. [NmsRegistry.kt](nms/src/main/kotlin/dev/blueind/nms/NmsRegistry.kt)에 지연 생성 팩토리(`manager.register("<버전>") { ... }`)를
   등록합니다.

## 5. 작업 완료 전 필수 검증

코드나 빌드 설정을 변경한 뒤에는 루트에서 아래 명령을 순서대로 실행해 통과를 확인합니다.

```powershell
.\gradlew.bat projects
.\gradlew.bat clean buildPlugin
```

- `buildPlugin`은 전체 모듈 단위 테스트와 `verifyModuleStructure`, `verifyModuleDependencies`, `verifyNmsVersions`,
  `verifyPluginJar`를 모두 통과한 배포 JAR을 `build/libs/<pluginName>-<pluginVersion>.jar`에 생성합니다.
- 검증에 실패하면 검사를 비활성화하거나 우회하지 말고 원인을 수정합니다.
- 로컬 테스트 서버 실행이 필요하면 `.\gradlew.bat :plugin:runServer` 또는 `.\gradlew.bat :plugin:runServer26_4_1`를 사용합니다. 같은
  `plugin/run/<버전>/` 경로를 쓰는 작업은 동시에 실행하지 않습니다.
- 작업 결과를 보고할 때는 **빌드·단위 테스트로 확인한 항목**과 **실제 서버에서 확인한 항목(또는 미확인 항목)**을 명확히 구분합니다.
