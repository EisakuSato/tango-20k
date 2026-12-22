# 英単語帳（Tango）

頻度の高い英単語から順に覚えていく、Android 用の英単語帳アプリです。
英語の出現頻度で並べた上位20,000語を、書籍の単語帳のように一覧で表示します。
完全にオフラインで動作し、インターネット接続は使いません。

## 機能

- **頻度順の一覧**：rank（頻度順位）の小さい語から順に、左に英単語と発音記号、右に日本語訳を並べます。画面をスクロールして進めます。
- **セクション**：100語ごとにセクションを分けます（Section 1 = 1〜100位）。セクションの見出しはスクロール中も画面上端に残ります。
- **理解済みのチェック**：単語ごとにチェックできます。セクションの見出しをチェックすると、そのセクションの全単語を理解済みにします。
- **フィルター**：「全単語」「理解済みを除く」「理解済み」で絞り込めます。
- **進み具合**：理解済みの語数と、カバー率（理解済みの語で英文の延べ語数の何%をカバーするか）を表示します。
- **発音**：単語をタップすると、端末の TextToSpeech（英語・US）で読み上げます。
- **詳細**：単語を長押しすると、訳の全文と活用形を表示します。
- **ジャンプ**：セクション番号を指定して移動できます。前回のスクロール位置は次回起動時に復元します。
- **設定**：卑語の表示（初期設定は非表示）、訳の表示（簡潔／全文）、読み上げ速度、学習記録の書き出し・読み込み・リセット、ライセンス・出典。

### 学習記録の引き継ぎ

理解済みの単語を別の端末に移す方法は2つあります。

- **ファイルで移す**：設定画面の「学習記録を書き出す」で JSON ファイルを保存し、別の端末の「学習記録を読み込む」で開きます。
  保存先と読み込み元は端末のファイル選択画面で選ぶので、端末内のほか Google ドライブなども使えます（アプリ自体は通信しません）。
  読み込むときは次のどちらかを選びます。
  - **統合**：今の記録に追加します。両方で理解済みの語は、早いほうの日時を残します。
  - **置き換え**：今の記録を消して、ファイルの内容にします。片方の端末でチェックを外した語も反映したいときに使います。

  単語帳にない語は読み込まず、その語数を表示します。
- **Android のバックアップ**：`progress.db` と設定は Android の自動バックアップと端末間のデータ移行の対象です。
  機種変更の初期設定で移行するか、同じ Google アカウントでアプリを入れ直すと復元されます。

ファイルの形式（[ProgressBackup.kt](app/src/main/java/com/tango/app/data/ProgressBackup.kt)）：

```json
{"app":"tango","format":1,"exported_at":1766200000000,
 "learned":[{"lemma":"the","learned_at":1765000000000}]}
```

`exported_at` と `learned_at` は UNIX 時間（ミリ秒）です。`format` がアプリの対応より新しいファイルは読み込みません。

### カバー率の計算

理解済みの語は飛び飛びになるので、各語の寄与分を合計します。

```
その語の寄与分 = coverage_pct(その語) − coverage_pct(1つ上の順位の語)
カバー率       = 理解済みの語の寄与分の合計
```

1位からN位まで途切れずに理解済みなら、N位の語の `coverage_pct` と一致します。
データの性質上、最大値は約88.3%です（[data/README.md](data/README.md) を参照）。

### 訳の簡潔表示

日本語訳は EJDict の全訳なので長い語もあります。簡潔表示では次のように整えます（[Gloss.kt](app/src/main/java/com/tango/app/ui/Gloss.kt)）。

- 主な訳を最大3つまで表示し、品詞（［名］［動］など）でまとめます。
- 《…》の用法注記と、英語だけの（…）を取り除きます。
- 【…】の発音記号は英単語の下に移します。
- 『…』で示された重要な訳を太字にします。

## 動作環境

| 項目 | 値 |
|---|---|
| 対応 Android | 8.0（API 26）以上 |
| compileSdk / targetSdk | 36 / 36 |
| 言語・UI | Kotlin、Jetpack Compose（Material 3） |
| ビルド | Gradle 9.5.0、Android Gradle Plugin 9.3.1 |
| JDK | 25（Android Studio に同梱の JDK で可） |

発音には、端末に英語の音声データが入っている必要があります。
入っていない場合は、アプリの設定画面から端末の音声読み上げ設定を開いてダウンロードしてください。

## ビルドと実行

Android Studio でこのフォルダを開き、実機かエミュレーターで実行します。

コマンドでビルドする場合：

```sh
./gradlew assembleDebug        # デバッグ版 APK → app/build/outputs/apk/debug/
./gradlew testDebugUnitTest    # 単体テスト
```

`local.properties` に Android SDK の場所（`sdk.dir`）が必要です。Android Studio で開くと自動で作られます。

> ライブラリは compileSdk 36 で動く版に固定しています（Compose BOM 2025.12.00 など）。
> 最新版は compileSdk 37.1 を要求するので、上げる場合は先に SDK Manager で Android 37.1 を入れてください。

## データの構成

| ファイル | 内容 |
|---|---|
| `data/vocab_freq_20k.sqlite`、`.csv` | 元データ（頻度順英単語データセット）。列の説明は [data/README.md](data/README.md) |
| `app/src/main/assets/vocab.db` | アプリに同梱する単語DB。元データから `cefr` と `pos_cefrj` の列を削除したもの |
| `app/src/main/assets/data_README.md` | data/README.md の複製。ライセンス・出典画面で表示します |

アプリ内では、データベースを2つに分けています。

- **単語DB（vocab.db）**：初回起動時に APK から端末にコピーし、以後は読み取り専用で開きます。アプリから書き込むことはありません。
- **学習記録DB（progress.db）**：理解済みの単語を保存します。キーは順位ではなく見出し語（lemma）なので、単語データを作り直して順位が変わっても記録はずれません。

### 単語データを更新するとき

1. `data/` のファイルを差し替えます。
2. プロジェクトのルートでアセットを作り直します。

   ```sh
   SQLITE=/path/to/sqlite3 sh tools/prepare_assets.sh
   ```

   `sqlite3` は Android SDK の `platform-tools` に入っています。
3. [VocabDatabase.kt](app/src/main/java/com/tango/app/data/VocabDatabase.kt) の `VOCAB_ASSET_VERSION` を1つ上げます。
   インストール済みのアプリは次回起動時に単語DBを入れ替えます。学習記録はそのまま残ります。

## ソースの構成

```
app/src/main/java/com/tango/app/
  MainActivity.kt          画面の切り替えとテーマ
  TangoApp.kt              Application（Repository を保持）
  data/
    VocabDatabase.kt       同梱単語DBの読み込み（読み取り専用）
    ProgressDatabase.kt    学習記録DB
    ProgressBackup.kt      学習記録ファイルの形式（書き出し・読み込み）
    SettingsStore.kt       設定（DataStore）
    Repository.kt          上記をまとめる窓口
    Word.kt                単語のデータクラス
  tts/Speaker.kt           TextToSpeech による発音
  ui/
    MainViewModel.kt       フィルター・セクション・進み具合の計算
    WordListScreen.kt      単語帳画面
    SettingsScreen.kt      設定画面
    LicenseScreen.kt       ライセンス・出典画面
    Gloss.kt               日本語訳の整形
tools/
  make_vocab_db.sql        元データから vocab.db を作る SQL
  prepare_assets.sh        アセットを作り直すスクリプト
```

## ライセンス・出典

単語データ（`data/` と `app/src/main/assets/` の単語DB）は **CC BY-SA 4.0** です。
頻度データに wordfreq、日本語訳に EJDict などを使っています。出典の詳細は [data/README.md](data/README.md) を参照してください。
アプリを配布する場合は、出典を表示し、データ部分を同じライセンスで提供する必要があります（アプリ内の「ライセンス・出典」画面に表示しています）。

アプリのソースコードのライセンスは未定です。
