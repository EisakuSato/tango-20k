"""Build a frequency-ranked English vocabulary list with CEFR levels and Japanese glosses.

Sources: wordfreq (frequency), lemminflect (lemmatization), CEFR-J 1.5 + Octanove C1/C2 (levels),
EJDict (Japanese glosses, CC0).
"""
import csv, glob, re, sqlite3, sys, os
from collections import defaultdict
from wordfreq import top_n_list, word_frequency
from lemminflect import getAllLemmas

DL = sys.argv[1]
OUT = sys.argv[2]
N_LEMMAS = 20000

# ---- EJDict ----
ej = {}          # lowercase headword -> gloss (exact-lowercase headwords preferred)
ej_any = {}
for f in sorted(glob.glob(f"{DL}/EJDict/src/*.txt")):
    for line in open(f, encoding="utf-8"):
        if "\t" not in line:
            continue
        heads, gloss = line.rstrip("\n").split("\t", 1)
        for h in heads.split(","):
            h = h.strip()
            if not h:
                continue
            if h == h.lower():
                ej.setdefault(h, gloss)
            ej_any.setdefault(h.lower(), gloss)

# ---- CEFR-J / Octanove ----
order = {"A1": 1, "A2": 2, "B1": 3, "B2": 4, "C1": 5, "C2": 6}
cefr, cefr_pos, cefr_alias = {}, defaultdict(set), {}
for fn in ["cefrj-vocabulary-profile-1.5.csv", "octanove-vocabulary-profile-c1c2-1.0.csv"]:
    for r in csv.DictReader(open(f"{DL}/olp-en-cefrj/{fn}", encoding="utf-8")):
        lvl = r["CEFR"].strip()
        if lvl not in order:
            continue
        variants = [h.strip().lower() for h in r["headword"].split("/") if h.strip()]
        if not variants:
            continue
        main = variants[0]
        if " " in main:
            continue
        for v in variants[1:]:
            if v != main and v.replace(".", "") != main.replace(".", ""):
                cefr_alias.setdefault(v, main)
        for h in [main]:
            if h not in cefr or order[lvl] < order[cefr[h]]:
                cefr[h] = lvl
            cefr_pos[h].add(r["pos"].strip())

def known(w):
    return w in ej or w in cefr or w == "i"

NAMES = set()
for fn in ("male.txt", "female.txt"):
    for line in open(f"{DL}/names/names/{fn}", encoding="utf-8"):
        line = line.strip()
        if line and not line.startswith("#"):
            NAMES.add(line.lower())
VULGAR = {"shit","fuck","ass","bitch","dick","piss","damn","crap","bastard","cunt","whore","slut",
          "cock","pussy","motherfucker","asshole","bullshit","dumbass","goddamn","prick","twat","wanker"}

def lemma_of(w):
    lem = getAllLemmas(w)
    if not lem:
        return w
    if w in cefr_alias and w not in cefr:
        return cefr_alias[w]
    if w in cefr:
        own = any(w in ls for ls in lem.values())
        if not own or w in ("doing", "having", "being"):
            for pos in ("AUX", "VERB", "NOUN"):
                for l in lem.get(pos, ()):
                    if l != w and l in cefr:
                        return l
        return w
    if w.endswith("ing") and "VERB" in lem and w not in lem["VERB"] and "NOUN" in lem and w in lem["NOUN"] and w in ej:
        pass  # e.g. building/meeting with its own entry -> fall through to verb unless listed in CEFR
    for pos in ("VERB", "AUX", "NOUN"):
        for l in lem.get(pos, ()):
            if l != w and known(l):
                return l
    for pos, ls in lem.items():
        if w in ls:
            return w
    for pos in ("VERB", "AUX", "NOUN", "ADJ", "ADV"):
        for l in lem.get(pos, ()):
            if known(l):
                return l
    return next(iter(lem.values()))[0]

word_re = re.compile(r"^[a-z]+(-[a-z]+)?$")
freq = defaultdict(float)
forms = defaultdict(list)
for w in top_n_list("en", 200000, wordlist="large"):
    if not word_re.match(w):
        continue
    if len(w) == 1 and w not in ("a", "i"):
        continue
    l = lemma_of(w)
    if not known(l):
        continue
    if l not in cefr and (l in NAMES or len(l) <= 2):
        continue
    f = word_frequency(w, "en", wordlist="large")
    freq[l] += f
    if w != l:
        forms[l].append(w)

MANUAL = {"a": "《冠》【ə; 強 éi】(不特定の)一つの,ある / 《冠》…につき(per)",
          "an": "《冠》【ən; 強 ǽn】(母音の前で)一つの,ある(aの異形)"}
import json
EXTRA = json.load(open(os.path.join(os.path.dirname(__file__), "ja_extra.json"), encoding="utf-8")) if os.path.exists(os.path.join(os.path.dirname(__file__), "ja_extra.json")) else {}

def gloss_of(l):
    if l in MANUAL:
        return MANUAL[l], "manual"
    g = ej.get(l) or ej_any.get(l)
    if g:
        return g, "ejdict"
    cands = []
    if l.endswith("ise"): cands.append((l[:-3] + "ize", ""))
    if l.endswith("ly"):
        b = l[:-2]
        cands += [(b, "の副詞形"), (b[:-1] + "y", "の副詞形") if b.endswith("i") else (b, "の副詞形"), (b + "le", "の副詞形")]
    if l.endswith("ness"): cands.append((l[:-4], "の名詞形"))
    for b, suffix in cands:
        g = ej.get(b) or ej_any.get(b)
        if g:
            return (f"〔{b}{suffix}〕" if suffix else "") + g, "ejdict_derived"
    lem = getAllLemmas(l)
    for pos, label in (("VERB", "の変化形"), ("NOUN", "の複数形")):
        for b in lem.get(pos, ()):
            if b != l:
                g = ej.get(b) or ej_any.get(b)
                if g:
                    return f"〔{b}{label}〕" + g, "ejdict_derived"
    if l in EXTRA:
        return EXTRA[l], "claude"
    return "", ""

ranked = sorted(freq.items(), key=lambda kv: -kv[1])[:N_LEMMAS]
import math
rows, cum = [], 0.0
for i, (l, f) in enumerate(ranked, 1):
    cum += f
    gloss, src = gloss_of(l)
    rows.append({
        "rank": i,
        "lemma": "I" if l == "i" else l,
        "zipf": round(math.log10(f * 1e9), 2),
        "band_k": (i - 1) // 1000 + 1,
        "coverage_pct": round(cum * 100, 2),
        "cefr": cefr.get(l, ""),
        "pos_cefrj": ";".join(sorted(cefr_pos.get(l, []))),
        "forms": ";".join(forms[l][:8]),
        "ja": gloss,
        "ja_source": src,
        "tag": "vulgar" if l in VULGAR else "",
    })

os.makedirs(OUT, exist_ok=True)
cols = list(rows[0].keys())
with open(f"{OUT}/vocab_freq_20k.csv", "w", encoding="utf-8", newline="") as fh:
    w = csv.DictWriter(fh, fieldnames=cols)
    w.writeheader()
    w.writerows(rows)

db = f"{OUT}/vocab_freq_20k.sqlite"
if os.path.exists(db):
    os.remove(db)
con = sqlite3.connect(db)
con.execute("""CREATE TABLE words (rank INTEGER PRIMARY KEY, lemma TEXT UNIQUE, zipf REAL,
 band_k INTEGER, coverage_pct REAL, cefr TEXT, pos_cefrj TEXT, forms TEXT, ja TEXT, ja_source TEXT, tag TEXT)""")
con.executemany("INSERT INTO words VALUES (:rank,:lemma,:zipf,:band_k,:coverage_pct,:cefr,:pos_cefrj,:forms,:ja,:ja_source,:tag)", rows)
con.execute("CREATE INDEX idx_band ON words(band_k)")
con.commit(); con.close()
print("rows", len(rows), "no_ja", sum(1 for r in rows if not r["ja"]))
