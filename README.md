# Template · Paper 플러그인 템플릿

**Paper 26.4.1**용 Kotlin 멀티 모듈 프로젝트입니다. 기능별 코드는 `features/`에, 마인크래프트 버전에 따라 달라지는 NMS 코드는 `nms/`에 둡니다. 기본 상태에는 서버 버전을 확인하는
NMS 구현만 있으며, 개별 기능을 추가하기 전에도 서버를 실행할 수 있습니다.

[빠른 시작](#빠른-시작) · [프로젝트 설정](#프로젝트-설정) · [모듈 구조](#모듈-구조) · [기능 추가](#기능-추가) · [NMS 버전 추가](#nms-버전-추가) · [라이브러리 관리](#라이브러리-관리) · [검증과 문제 해결](#검증과-문제-해결)

## 빠른 시작

**JDK 25**를 설치하고 IntelliJ IDEA의 Gradle JVM도 25로 설정하세요. 아래 명령은 프로젝트 루트에서 Windows PowerShell로 실행합니다. Gradle은 저장소에 포함된
Wrapper를 사용합니다.

### 시작 전 최신 버전 확인

템플릿을 처음 내려받아 새 프로젝트를 시작할 때는 **개발을 시작하기 전에 모든 도구와 라이브러리 버전을 확인해 최신 버전으로 먼저 세팅하세요.**

- [Wrapper 설정](gradle/wrapper/gradle-wrapper.properties): Gradle을 최신 안정 버전으로 갱신
- [버전 카탈로그](gradle/libs.versions.toml): Java(Paper 요구 버전), Kotlin, Paper API 및 개발 번들, Shadow, Paperweight, run-task, Resource Factory, Gremlin, JUnit을 최신 버전으로 갱신
- Paper 버전이 변경되었다면 `nms/v<버전>/` 모듈과 [NmsRegistry.kt](nms/src/main/kotlin/dev/blueind/nms/NmsRegistry.kt)도 대상 버전에 맞게 교체한 뒤 `.\gradlew.bat clean buildPlugin` 통과를 확인하고 시작하세요.

### 빌드와 배포

```powershell
.\gradlew.bat clean buildPlugin
```

테스트와 검증을 통과하면 루트의 **`build/libs/Template-0.0.1.jar`**가 생성됩니다. 별도 Paper 서버에 배포할 때는 이 파일 하나를 서버의 `plugins/` 폴더에 넣으세요.

- 첫 빌드에서는 Paperweight가 개발 번들과 서버 소스를 준비합니다. 같은 폴더에서 첫 빌드를 동시에 실행하면 Windows에서 파일 잠금이 발생할 수 있습니다.
- **첫 서버 실행에는 Maven Central 연결이 필요합니다.** Gremlin이 Kotlin 표준 라이브러리와 그 의존성을 내려받아 플러그인 데이터 폴더의 `libraries/`에 저장합니다. 이후에는
  캐시를 재사용합니다.

### 로컬 서버에서 확인하기

```powershell
.\gradlew.bat :plugin:runServer
```

[run-paper](https://github.com/jpenilla/run-task/wiki/Plugins)가 서버를 준비하고 Shadow JAR을 직접 불러옵니다. 로컬 테스트에서는 JAR을 따로 복사할 필요가
없습니다.

1. 첫 실행이 EULA 안내와 함께 종료되면 [Minecraft 이용 약관](https://www.minecraft.net/ko-kr/eula)을 확인하세요. 동의하는 경우에만
   `plugin/run/26.4.1/eula.txt`에 `eula=true`를 설정하고 같은 명령을 다시 실행하세요.
2. 콘솔에서 아래 메시지와 서버 시작 완료 표시인 `Done`을 확인하세요. `plugins`와 `version Template` 명령으로 등록 상태와 버전도 확인할 수 있습니다.
3. 테스트를 마치면 서버 콘솔에서 `stop`을 입력하세요.

```text
[Template] 마인크래프트 26.4.1 서버에서 플러그인을 활성화했습니다.
```

| 실행 작업                 | 대상                          |
|---------------------------|-------------------------------|
| `:plugin:runServer`       | 공통 Paper API의 기준 버전    |
| `:plugin:runServer26_4_1` | `nms/v26.4.1`에 대응하는 서버 |

현재 두 작업은 같은 `plugin/run/26.4.1/` 폴더를 사용하므로 **하나만 실행하세요.**

## 프로젝트 설정

프로젝트 이름을 바꾸려면 [gradle.properties](gradle.properties)의 **`pluginName` 한 곳만** 수정하세요. Gradle을 새로고침하고 다시 빌드하면 루트 프로젝트명,
Paper 플러그인명, 배포 JAR 이름이 함께 바뀝니다.

| 속성            | 기본값             | 용도                                                                             |
|-----------------|--------------------|----------------------------------------------------------------------------------|
| `pluginName`    | `Template`         | 프로젝트와 플러그인 이름. 영문자, 숫자, 밑줄, 하이픈 사용 가능                   |
| `pluginVersion` | `0.0.1`            | 플러그인 버전과 JAR 파일명                                                       |
| `pluginAuthor`  | `BLUEIND`          | 플러그인 작성자                                                                  |
| `pluginGroup`   | `dev.blueind`      | Gradle 모듈 그룹의 접두사                                                        |
| `pluginMain`    | `dev.blueind.Main` | [플러그인 진입점](plugin/src/main/kotlin/dev/blueind/Main.kt)의 전체 클래스 이름 |

패키지까지 변경할 때는 IDE에서 `dev.blueind`를 리팩터링하고 `pluginGroup`,
`pluginMain`, [모듈 생성 경로](gradle/generation.gradle.kts), [JAR 검증 경로](build.gradle.kts)를 함께 수정하세요.

[Resource Factory](https://github.com/jpenilla/resource-factory)가 `paper-plugin.yml`을 생성합니다. 의존 플러그인 등 추가
설정은 [PluginConvention의 configureMetadata](build-logic/src/main/kotlin/buildlogic/Conventions.kt)에서 관리하세요. 빌드 결과는
`plugin/build/resources/main/paper-plugin.yml`에서 확인할 수 있습니다.

### 버전 관리

Gradle 버전은 [Wrapper 설정](gradle/wrapper/gradle-wrapper.properties)에서, 나머지 버전은 [버전 카탈로그](gradle/libs.versions.toml)에서
관리합니다.

| 구분           | 현재 설정                                                                          |
|----------------|------------------------------------------------------------------------------------|
| 빌드 및 테스트 | Gradle 9.9.4 · Java 25 · Kotlin 2.5.0 · JUnit 6.1.3                                |
| Paper 개발     | Paper API 및 개발 번들 `26.4.1.build.+` · paperweight 2.0.0-beta.24 · run-task 3.2.0 |
| 패키징 및 로딩 | Shadow 9.6.1 · Resource Factory 1.5.0 · Gremlin 0.0.9                                |

`26.4.1.build.+`는 26.4.1 계열에서 빌드를 선택하며 알파 빌드도 포함할 수 있습니다. **서버 버전은 정확히 `26.4.1`만 지원합니다.** `26.4.2`처럼 버전 문자열이 달라지면 별도 NMS 구현을
등록해야 합니다.

## 모듈 구조

| 모듈               | 역할                                                                                                     | 직접 의존하는 내부 모듈                   |
|--------------------|----------------------------------------------------------------------------------------------------------|-------------------------------------------|
| `:core`            | Paper와 독립적인 공용 Kotlin 코드                                                                        | 없음                                      |
| `:features:api`    | [Feature](features/api/src/main/kotlin/dev/blueind/features/api/Feature.kt), 실행 환경, 서비스 등록 규격 | 없음                                      |
| `:features`        | 기능 등록, 실행 순서, 서비스와 자원 관리                                                                 | `:features:api`, `:nms:api`, 각 기능 모듈 |
| `:features:<이름>` | 직접 추가하는 기능                                                                                       | `:core`, `:features:api`, 필요한 공개 API |
| `:nms:api`         | 버전에 독립적인 [Nms 인터페이스](nms/api/src/main/kotlin/dev/blueind/nms/api/Nms.kt)                     | 없음                                      |
| `:nms`             | 서버 버전에 맞는 구현체 선택과 종료                                                                      | `:nms:api`, 각 버전 모듈                  |
| `:nms:v26.4.1`     | [서버 버전 조회 구현](nms/v26.4.1/src/main/kotlin/dev/blueind/nms/v26_4_1/NmsV26_4_1.kt)                 | `:core`, `:nms:api`                       |
| `:plugin`          | 플러그인 진입점과 배포 JAR 생성                                                                          | `:features`, `:nms`                       |

[settings.gradle.kts](settings.gradle.kts)가 하위 모듈을
탐색하고 [build-logic](build-logic/src/main/kotlin/buildlogic/Conventions.kt)이 모듈별 빌드 설정과 의존성을 연결합니다. **서버에서 실행할 구현체는 각
레지스트리에 직접 등록합니다.** 새 기능이나 NMS 버전을 추가할 때 `Main`을 수정할 필요는 없습니다.

### 시작과 종료 순서

1. `Main`이 Paper에서 서버 버전을 읽습니다. [NmsManager](nms/src/main/kotlin/dev/blueind/nms/NmsManager.kt)는 일치하는 구현체만 생성하고 NMS가 반환한
   버전과 대조합니다.
2. [FeatureManager](features/src/main/kotlin/dev/blueind/features/FeatureManager.kt)가 기능 ID 중복, 필수 기능 누락, 순환 의존성을 검사합니다.
3. 필요한 기능부터 순서대로 모든 `onLoad`를 호출한 뒤, 같은 순서로 `onEnable`을 호출합니다.
4. 종료 시 역순으로 `onDisable`을 호출하고 서비스 참조를 비운 뒤 NMS를 종료합니다. 초기화가 실패하면 실패한 기능까지 정리하고 원인을 기록한 뒤 플러그인을 비활성화합니다.

## 기능 추가

### 길드 기능 만들기

```powershell
.\gradlew.bat createFeature -PmoduleName=guild
```

생성된 `features/guild/`를 확인하고 Gradle을
새로고침하세요. [FeatureRegistry.kt](features/src/main/kotlin/dev/blueind/features/FeatureRegistry.kt)의 `register` 함수 안에 아래 한
줄을 추가합니다.

```kotlin
manager.register(dev.blueind.features.guild.GuildFeature(context))
```

생성된 `GuildFeature.kt`의 클래스 안에 다음 메서드를 추가하고 서버를 다시 실행하세요. 콘솔에 `길드 기능을 활성화했습니다.`가 표시되면 등록이 완료된 것입니다.

```kotlin
override fun onEnable() {
    context.logger.info("길드 기능을 활성화했습니다.")
}
```

생성자는 의존성을 받는 데 사용하세요. 자원은 `onLoad`나 `onEnable`에서 준비하고 `onDisable`에서 해제합니다. 초기화 도중에도 종료될 수 있으므로 일부 자원만 준비된 상태를 고려하세요.

### 다른 기능이나 NMS 사용하기

상점이 경제 서비스를 사용한다면 **컴파일할 때 필요한 API**와 **서버에서 먼저 활성화할 기능**을 각각 선언합니다.

| 작업 위치                               | 설정                                                                                           |
|-----------------------------------------|------------------------------------------------------------------------------------------------|
| `features/economy/api/build.gradle.kts` | `plugins { id("template.feature-api") }`를 적용하고 이 모듈에 `EconomyService` 인터페이스 정의 |
| `features/shop/build.gradle.kts`        | `dependencies`에 `implementation(project(":features:economy:api"))` 추가                       |
| `ShopFeature`                           | `override val dependencies = setOf("economy")` 선언                                            |
| `EconomyFeature.onEnable`               | `context.services.register(EconomyService::class, service)`로 구현체 등록                      |
| `ShopFeature.onEnable`                  | `context.services.get(EconomyService::class)`로 서비스 조회                                    |

NMS가 필요한 기능에는 `implementation(project(":nms:api"))`를
추가하고 [FeatureRegistry](features/src/main/kotlin/dev/blueind/features/FeatureRegistry.kt)에서 생성자로 `nms`를 전달하세요. 마인크래프트 내부
클래스는 버전별 NMS 모듈에서만 사용합니다.

### 게임 텍스트

**게임에 표시하는 모든 텍스트는 [Adventure Component](https://docs.papermc.io/paper/dev/component-api/introduction/)로 작성하세요.** 채팅,
명령어 응답, 아이템 이름과 설명, 인벤토리 제목, 액션바, 타이틀, 보스바와 공용 메시지 API에 모두 적용합니다.

```kotlin
player.sendMessage(Component.text("저장했습니다."))
```

설정 파일의 MiniMessage 문구는 읽을 때 `Component`로 변환하고, 사용자 입력은 일반 텍스트로 삽입하세요. 문자열을 직접 보내거나 레거시 색상 코드(`§`, `&`)를 사용하지 마세요. 전송 전에도
`toString()`으로 변환하지 않습니다. 콘솔 로그와 예외 메시지는 한국어 문자열로 작성합니다.

## NMS 버전 추가

`<버전>`을 추가할 마인크래프트 버전으로 바꿔 실행하세요. 현재 생성기는 `<버전>.build.+` 형식의 개발 번들을 전제로 합니다. 구버전은 필요한 JDK와 매핑 방식을 먼저 확인하세요.

```powershell
.\gradlew.bat createNms "-PmcVersion=<버전>"
```

1. **다음 Gradle 동기화 전에** 생성기가 출력한 키와 값을 [버전 카탈로그](gradle/libs.versions.toml)의 `[versions]`에 추가하세요.
2. 생성된 `nms/v<버전>/`에서 대상 버전에 맞게 구현하고 [기존 테스트](nms/v26.4.1/src/test/kotlin/dev/blueind/nms/v26_4_1/NmsV26_4_1Test.kt)를 참고해 서버
   버전 조회를 검증하세요.
3. [NmsRegistry.kt](nms/src/main/kotlin/dev/blueind/nms/NmsRegistry.kt)에 생성기가 출력한 등록문을 추가하세요. 기존 버전과 공통 API 기준을 유지하려면
   `paper-api`의 `version.ref`는 그대로 둡니다.
4. `buildPlugin`을 실행하고 새 버전의 서버 작업으로 활성화와 종료를 확인하세요.

| 현재 모듈     | 카탈로그 키     | 등록 문자열 | 서버 실행 작업            |
|---------------|-----------------|-------------|---------------------------|
| `nms/v26.4.1` | `paper-v26-4-1` | `"26.4.1"`  | `:plugin:runServer26_4_1` |

## 라이브러리 관리

[Gremlin](https://github.com/jpenilla/gremlin)은 `runtimeDownload` 목록과 SHA-256 체크섬을 `dependencies.txt`에 기록합니다. 서버에서는 Java
로더가 라이브러리를 연결한 후 Kotlin 진입점 `dev.blueind.Main`을 불러옵니다.

| 라이브러리 제공 방식  | Gradle 설정                                                                                                                                                                                   |
|-----------------------|-----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| 서버에서 제공         | `compileOnly`로 참조합니다. Paper API는 공통 설정에서 처리합니다.                                                                                                                             |
| 배포 JAR에 포함       | 사용하는 모듈에서 `implementation`으로 선언합니다. Shadow가 배포 JAR에 포함합니다.                                                                                                            |
| 서버 시작 시 다운로드 | [plugin/build.gradle.kts](plugin/build.gradle.kts)의 `dependencies`에 `add("runtimeDownload", libs.someLibrary)`를 추가합니다. `libs.someLibrary`는 카탈로그에 등록한 실제 별칭으로 바꾸세요. |

Gremlin으로 내려받는 라이브러리를 개별 기능에서 사용하려면 그 모듈에 `compileOnly`와 필요한 테스트 의존성을 선언하세요. 같은 라이브러리를 `implementation`으로 중복 포함하지 마세요.

## 검증과 문제 해결

`buildPlugin`은 모듈별 테스트와 아래 네 가지 검사를 통과한 JAR을 `build/libs/`에 복사합니다. 테스트 보고서는 각 모듈의 `build/reports/tests/test/index.html`
에서 확인할 수 있습니다.

| 작업                       | 확인 대상                                                                                                    |
|----------------------------|--------------------------------------------------------------------------------------------------------------|
| `verifyModuleStructure`    | 플러그인 이름과 모듈별 빌드 설정                                                                             |
| `verifyModuleDependencies` | 모듈의 직접 의존 방향과 서버 라이브러리 사용 범위                                                            |
| `verifyNmsVersions`        | 공통 API 기준 버전의 모듈 존재 여부와 NMS 등록 목록                                                          |
| `verifyPluginJar`          | 필수 클래스, Paper 메타데이터, Gremlin 로더와 Kotlin 체크섬, 서버 및 Kotlin 표준 라이브러리 클래스 제외 여부 |

| 증상                               | 먼저 확인할 사항                                                                                            |
|------------------------------------|-------------------------------------------------------------------------------------------------------------|
| 새 기능이 빌드되지만 실행되지 않음 | `.\gradlew.bat projects`로 모듈을 확인하고 `FeatureRegistry.register`의 등록문과 필수 기능 ID를 대조하세요. |
| 새 NMS 모듈로 동기화 실패          | 폴더명과 카탈로그 키의 대응 관계(`v26.4.1` → `paper-v26-4-1`)와 개발 번들 버전을 확인하세요.                |
| 서버에서 플러그인 활성화 실패      | `plugin/run/26.4.1/logs/latest.log`에서 지원 버전, Gremlin 다운로드 오류, 기능 초기화 오류를 확인하세요.    |

### 자주 쓰는 명령

| 목적                                | PowerShell 명령                                    |
|-------------------------------------|----------------------------------------------------|
| 등록된 모듈 확인                    | `.\gradlew.bat projects`                           |
| 버전별 서버 작업 확인               | `.\gradlew.bat :plugin:tasks --all`                |
| 서버를 시작하지 않고 실행 순서 확인 | `.\gradlew.bat :plugin:runServer --dry-run`        |
| 의존성 캐시를 갱신하고 다시 빌드    | `.\gradlew.bat buildPlugin --refresh-dependencies` |

이 템플릿으로 플러그인을 개발하는 사용자와 AI 에이전트는 [AGENTS.md](AGENTS.md)에서 아키텍처 규칙과 검증 기준을 확인하세요. 템플릿 원본을 관리하는
작업자는 [UPDATE.md](UPDATE.md)에서 업데이트 절차와 규칙 변경 이력을 확인하세요.
