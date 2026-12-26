# Tablio

スマホ上で複数サイト（`Google` / `LivePocket` 等）を片手操作・0msで瞬時に切り替えられる、`expo/exact`（Contract + TypeScript + ネイティブ WebView モジュール）実装の iOS / Android アプリです。

## 主な特徴

- **トップレベル ネイティブ WebView デッキ（`local/tab-deck`）**:
  - iOS (`WKWebView`) / Android (`android.webkit.WebView`) で各タブのインスタンスを破棄せず保持するため、`X-Frame-Options: SAMEORIGIN` のサイト（`https://livepocket.jp/` 等）もログイン状態を保ったまま **0ms で瞬時切り替え**可能
- **ローカル永続化（`persist`）**: 登録したサイト一覧・並び順・最後に開いていたタブを端末内に自動保存
- **設定画面からの即時切り替え**: サイト管理シート内の一覧からサイトをタップするだけで、即座にそのサイトへ切り替えてシートを閉じる
- **`mise` によるツールチェーン統一**: `mise.toml` で Rust `1.100.1` / Bun `1.4.5` / JDK `21` / Kotlin `2.4.21` を一元管理

## ディレクトリ構成

- `app.json` — アプリ設定・ターゲット構成（iOS / Android）
- `app.contract` — Exact 宣言的 UI・状態管理・永続化
- `app.ts` — URL 正規化・安全性バリデーションロジック
- `app.test.contract` — 決定論的 UI テスト
- `modules/tab-deck/` — iOS (`WKWebView`) / Android (`WebView`) マルチ WebView デッキ実装

## 開発・検証コマンド

```bash
mise install
exact check ios
exact check android
exact module inspect ios
exact module inspect android
exact test
exact verify
```

### Android エミュレータでのビルド・起動

```bash
exact build android --profile app-drop
adb install -r .exact/build/android/app.apk
adb shell am start -n com.r0227n.tablio/exact.android.ExactActivity
```

### iOS シミュレータでのスタンドアロンビルド・起動

隣接する `../exact` クローンからスタンドアロン `.app` をリンクして起動します。

```bash
cd ../exact
cargo run --locked -p exact-apple-tool -- build simulator core --manifest-id --app ../tablio/app.contract
xcrun simctl install booted target/skelios/simulator-tablio-core-release/Tablio.app
xcrun simctl launch booted com.r0227n.tablio
```
