# VpnRunner — заметки для агентов

Десктоп на Kotlin + Compose Desktop (macOS, Windows): одной кнопкой Run — рабочий Cisco (openconnect) + VPN по подписке (sing-box) с раздельным туннелированием; режим «из-за рубежа» — сначала российский VPN, Cisco через него, kill switch.

**Сначала прочитай [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md)** (оглавление всей документации — [docs/README.md](docs/README.md); поля настроек и файлы — [docs/SETTINGS.md](docs/SETTINGS.md); ошибки — [docs/TROUBLESHOOTING.md](docs/TROUBLESHOOTING.md)) — там каждая вкладка, потоки Run/Stop, файлы-сигналы супервизора, kill switch и грабли. Пользовательская сторона — [README.md](README.md).

## Где что
- `core/` — без ОС и UI: настройки (`Models.kt`), генератор конфигов sing-box (`SingBoxConfig.kt`), режим из-за рубежа (`Abroad.kt`), подписки, TOTP, рабочее время.
- `platform/` — `VpnController` (оркестрация), `Backends.kt` (macOS: супервизор от root + pf; Windows: дочерние процессы), `CiscoWrapper` (обёртка vpnc-script).
- `ui/` — `AppState` (состояние и действия), `Screens.kt` (вкладки), `BrowserTab.kt`.

## Правила
- При каждом изменении кода (а также перед каждым коммитом и сборкой установщика) повышать `appVersion` в `gradle.properties` и включать это изменение в тот же коммит.
- Весь текст интерфейса, журналов, ошибок и комментариев — **по-русски**, простым языком для пользователя; комментарии объясняют «почему».
- Новое поле настроек: data class + `AppSettings.load` (с умолчанием) + `save`.
- Скрипты (супервизор, обёртка, pf) генерируются из Kotlin-строк: `\$` и `\"`, пути через `Platform.shQuote`.
- В KDoc не писать `/*` (например `com.apple/*`) — вложенный комментарий ломает компиляцию.
- Не отдавать DNS системы ни vpnc-script, ни Cisco: DNS Cisco — только для рабочих доменов. Не включать `strict_route`. Из-за рубежа openconnect — только `--proxy` + `--no-dtls`.
- `/etc/pf.conf` не менять — kill switch живёт в якоре `com.apple/250.VpnRunner`.
- У пользователя может работать VpnRunner: не трогать `~/Library/Application Support/VpnRunner/run/`, тестовые sing-box — в scratch-папке.
- Перед **каждым** действием оценивать его безопасность для приложения, работающего VPN, настроек, секретов, пользовательских данных, сети и возможности восстановления. Не выполнять действие, если оно может незаметно сломать приложение, оставить пользователя без сети, раскрыть секреты или повредить данные. Если полностью безопасный путь неочевиден, сначала предложить пользователю варианты решения с рисками, последствиями и способом отката; рискованный вариант выполнять только после явного выбора пользователя.
- Перед **каждым** изменением отдельно подумать, не сломает ли оно обычную сборку и создание установщика: учитывать текущие версии JDK, Gradle, Kotlin, Compose Desktop, `jlink`/`jpackage`, целевую ОС и архитектуру. Изменения зависимостей, Gradle-конфигурации, модулей JDK, ресурсов, иконок и точки входа обязательно оценивать также через `packageDmg`, а не только через `compileKotlin`.
- На этом Mac JBR 17 с JCEF (`jbrsdk_jcef-17.0.14-osx-aarch64-b1367.22`) не подходит для `packageDmg`: его `jlink` падает из-за несовпадающего хеша `jdk.jpackage`. Пока встроенный браузер отключён, проверенный способ собрать DMG — запустить Gradle и упаковку на установленном обычном JDK 19:
  ```sh
  JAVA_HOME=/Users/uptop/Library/Java/JavaVirtualMachines/openjdk-19.0.1/Contents/Home \
  ./gradlew packageDmg \
  -Pjbr.jcef.home=/Users/uptop/Library/Java/JavaVirtualMachines/openjdk-19.0.1/Contents/Home
  ```
- Не считать изменение готовым, если есть обоснованный риск для упаковки, но не проверено хотя бы `createRuntimeImage` или, для изменений сборки и дистрибутива, полный `packageDmg`. Если проверка невозможна, явно сообщить об этом пользователю.

## Проверка (тестов нет)
```sh
./gradlew compileKotlin
sing-box check -c <сгенерированный config.json>
sh -n <сгенерированный supervisor.sh>
pfctl -nf <killswitch.conf>
```
Как сгенерировать конфиги/скрипты без запуска VPN — ARCHITECTURE.md §8. После изменения поведения обнови README (для пользователя), ARCHITECTURE.md, SETTINGS.md и TROUBLESHOOTING.md.
