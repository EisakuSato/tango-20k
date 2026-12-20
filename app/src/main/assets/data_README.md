# 頻度順英単語データセット（上位20,000語）

一般的な英語での出現頻度を見出し語（レンマ）単位で集計し、高頻度の語から順に並べたものです。
活用形（is/was/were → be、children → child など）は見出し語にまとめています。

## ファイル
- `vocab_freq_20k.csv` … UTF-8、20,000行
- `vocab_freq_20k.sqlite` … 同じ内容のテーブル `words`（`band_k` にインデックス付き）

## 列
| 列 | 内容 |
|---|---|
| rank | 頻度順位（1が最頻出） |
| lemma | 見出し語 |
| zipf | Zipf頻度（log10(10億語あたりの出現数)。6以上は超頻出、3前後は低頻度） |
| band_k | 1000語ごとの帯（1〜20） |
| coverage_pct | 1位からこの語までで、英文の延べ語数の何%をカバーするか（目安） |
| cefr | CEFRレベル（A1〜B2はCEFR-J、C1/C2はOctanove）。空欄はどちらのリストにもない語 |
| pos_cefrj | CEFR-J上の品詞 |
| forms | まとめた活用形（最大8個） |
| ja | 日本語訳 |
| ja_source | 訳の出所：ejdict / ejdict_derived（派生語。基になる語の訳を〔〕付きで表示）/ claude（EJDictにない新語などをClaudeが補ったもの、125語）/ manual |
| tag | vulgar＝卑語（18語）。アプリ側で除外するかどうか選べます |

## 注意
- 頻度は書き言葉と話し言葉が混ざったwordfreqの値です（字幕・Wikipedia・ニュース・Web・SNSなど）。
- coverage_pctが約88%で頭打ちになるのは、固有名詞・数字・略語を除外したためです。値は相対的な目安として使ってください。
- 英検1級の目安は約1万〜1.5万語なので、band_k 10〜15あたりまで進めばおおむね届きます（ただし公式な対応関係ではありません）。
- 見出し語へのまとめ方は機械的なので、一部不自然な箇所があります（例：bornはbearの活用形として扱われる）。
- 人名（NLTK names）と一致する語は、CEFR-Jに載っていない限り除外しています。そのため、jack・nickのような一般語も一部抜けています。

## 出典とライセンス
- 頻度：wordfreq（Robyn Speer）— データはCC BY-SA 4.0。SUBTLEX（Brysbaert et al.）、OpenSubtitles 2018などを含む
- 見出し語へのまとめ：lemminflect
- CEFRレベル：The CEFR-J Wordlist Version 1.5. Compiled by Yukio Tono, Tokyo University of Foreign Studies.（出典を明記すれば商用利用可）／Octanove Vocabulary Profile C1/C2（CC BY-SA 4.0）
- 日本語訳：EJDict（CC0）
- 人名フィルタ：NLTK names corpus

wordfreqとOctanoveのデータがCC BY-SAなので、このデータセットもCC BY-SA 4.0の扱いになります。アプリにこのデータを同梱して配布する場合は、上記の出典を表示し、データ部分を同じライセンスで提供する必要があります（アプリのコード自体には及びません）。
