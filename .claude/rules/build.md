---
paths:
  - "build.gradle.kts"
  - "settings.gradle.kts"
  - "gradle.properties"
  - "gradle/**"
  - ".github/**"
  - "CHANGELOG.md"
  - "README.md"
---

# ビルド設定・テンプレート由来の設定

## 変更不要（テンプレート commit `5758a96` で整備済み）

- `maven-publish`、`java-test-fixtures`
- `omegat { version = "6.1.1" }`、`org.omegat.gradle` 2.0.0-rc2
- spotless 8.12.0（palantirJavaFormat、`src/*/java/**/*.java` が対象）
- Gradle 8.14.x ラッパー
- `.github/workflows/gradle-build.yml`（pull_request / push、temurin 17）
- `configurations.testFixturesImplementation { extendsFrom(configurations["omegat"]) }`
  （gradle-omegat-plugin は OmegaT 本体を `implementation` / `testImplementation` / `omegat` にしか入れないため、
  testFixtures から本体が見えるようにする設定。消さないこと）

ローカルで JDK 17 が見つからずにビルドが失敗した場合は、設定を変えずにその旨を報告する。

## 依存の版

- `commons-io` 2.19.0 と `commons-lang3` 3.20.0 は OmegaT 6.1.1 同梱の版と同じ。
  プラグイン jar には同梱されず、実行時は本体の版が使われる。
- **OmegaT 6.1.1 にない API や版を使わないこと。** 新しいライブラリが必要なら `packIntoJar` に入れ、理由を報告する。
- `slf4j-api` は本体が持っているので、プラグイン jar に入れる必要はない。

## このプロジェクト用に直すもの（初期整備）

- `omegat { pluginClass = "tokyo.northside.omegat.filters.sphinxpo.SphinxPoFilterPlugin" }`
- `settings.gradle.kts` の `rootProject.name`
- `gradle.properties` の `plugin.name` / `plugin.link` / `plugin.author` / `plugin.description`
- DokuWiki のサンプル（`src/main/java/org/omegat/filters2/text/dokuwiki/`、`src/test` のテストとテストデータ）を削除する。testFixtures は残す。
- `CHANGELOG.md` のリンクをこのリポジトリに直す。
- 生成 jar の MANIFEST.MF に `OmegaT-Plugins` / `Plugin-Name` / `Plugin-Version` / `Plugin-Category` が入ることを確認する。

## README に書くこと

- インストール方法（`plugins/` に jar を置く）
- OmegaT のプロジェクトのファイルフィルター設定で内蔵「PO ファイル」を無効にし、本フィルターを有効にする手順
- 対応する OmegaT のバージョン（6.1.1 以降）
