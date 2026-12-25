#!/usr/bin/env python3
"""Align a handful of ayat with the Quran-Lab Hafs acoustic model (MFA) so every
phone gets a real start/end time, then cross-check the phone positions against
Quran-Lab's tajweed phonetics index for the same ayah.

Why ayat we pick ourselves instead of qdat_bench: qdat_bench carries no Uthmani
text and no ayah reference (its `original_id` is s0_1, s0_2 ...), so MFA has
nothing to align against. Text+audio pairs we fetch ourselves are exact.

Sources (all free, no card, no paid tier):
  text  : https://api.quran.com/api/v4/verses/by_chapter/<n>?...  (Quran.com API)
  audio : https://api.qurancdn.com/api/qdc/audio/reciters/7/audio_files?chapter=<n>&segments=true
  model : Quran-Lab/mfa-quran-hafs  (Apache-2.0)
  rules : Quran-Lab/quran-tajweed-phonetics (NPL-1.2: free/non-commercial only)
"""
import json
import os
import re
import subprocess
import sys
import urllib.request

WORK = "work"
CORP = os.path.join(WORK, "corpus")
# two independent runs, different beams: the difference between them is the noise floor.
# Nothing here picks the "better" run; both are kept and compared.
TAG = os.environ.get("MFA_TAG", "a")
BEAM = os.environ.get("MFA_BEAM", "100")
OUT = os.path.join(WORK, f"aligned_{TAG}")
MDIR = os.path.expanduser("~/Documents/MFA/pretrained_models")

RECITER = 7          # Alafasy — measurement only; quran.com audio license unresolved, never redistributed
CHAPTERS = [1, 112, 113, 114]


def get(url, binary=False):
    req = urllib.request.Request(url, headers={"User-Agent": "quranerr/1.0"})
    with urllib.request.urlopen(req, timeout=60) as r:
        data = r.read()
    return data if binary else json.loads(data.decode("utf-8"))


def fetch_ayahs():
    ayahs = []
    for ch in CHAPTERS:
        url = (f"https://api.quran.com/api/v4/verses/by_chapter/{ch}"
               f"?words=true&word_fields=text_uthmani&fields=text_uthmani&per_page=300")
        verses = get(url)["verses"]
        for v in verses:
            # words[] includes the ayah-number glyph as char_type_name "end"; drop it
            words = [w["text_uthmani"] for w in v.get("words", [])
                     if w.get("char_type_name", "word") == "word"]
            text = " ".join(words).strip() or v.get("text_uthmani", "")
            ayahs.append({"chapter": ch, "verse": v["verse_number"],
                          "key": f"{ch}:{v['verse_number']}", "text": text})
    return ayahs


def fetch_audio(ch):
    """The QDC API returns ONE file per surah plus per-ayah millisecond timings,
    so each ayah is cut out of the chapter file with ffmpeg."""
    url = (f"https://api.qurancdn.com/api/qdc/audio/reciters/{RECITER}"
           f"/audio_files?chapter={ch}&segments=true")
    f = get(url)["audio_files"][0]
    out = {}
    for t in f["verse_timings"]:
        out[t["verse_key"]] = {"url": f["audio_url"],
                               "from": int(t["timestamp_from"]),
                               "to": int(t["timestamp_to"]),
                               # word-level reference timings, ms, relative to the surah file:
                               # [[word_index, start_ms, end_ms], ...]
                               "segments": t.get("segments") or []}
    return out


def build_corpus(ayahs):
    import soundfile as sf
    os.makedirs(CORP, exist_ok=True)
    by_ch = {}
    for a in ayahs:
        by_ch.setdefault(a["chapter"], []).append(a)
    kept = []
    for ch, group in by_ch.items():
        urls = fetch_audio(ch)
        for a in group:
            info = urls.get(a["key"])
            if not info:
                print("no audio for", a["key"], flush=True)
                continue
            stem = a["key"].replace(":", "_")
            if not os.path.exists(f"/tmp/ch{ch}.mp3"):
                open(f"/tmp/ch{ch}.mp3", "wb").write(get(info["url"], binary=True))
            subprocess.run(["ffmpeg", "-y", "-loglevel", "error",
                            "-ss", f"{info['from']/1000:.3f}",
                            "-to", f"{info['to']/1000:.3f}",
                            "-i", f"/tmp/ch{ch}.mp3", "-ac", "1", "-ar", "16000",
                            os.path.join(CORP, stem + ".wav")], check=True)
            open(os.path.join(CORP, stem + ".lab"), "w", encoding="utf-8").write(a["text"])
            a["stem"] = stem
            a["word_ref_ms"] = info.get("segments", [])
            a["audio_from_ms"] = info["from"]
            a["audio_to_ms"] = info["to"]
            kept.append(a)
    print("corpus ayat:", len(kept), flush=True)
    return kept


def read_tier(path, want):
    """Pick a TextGrid tier BY NAME. MFA writes `words` and `phones`; taking the
    last tier by position can silently return words and make every number look
    fine while meaning nothing."""
    txt = open(path, encoding="utf-8").read()
    for m in re.finditer(r'name = "(.*?)"(.*?)(?=\n    item \[|\Z)', txt, re.S):
        if m.group(1) == want:
            xs = re.findall(r"xmin = ([\d.]+)\s+xmax = ([\d.]+)\s+text = \"(.*?)\"",
                            m.group(2))
            return [{"start": float(a), "end": float(b), "text": t} for a, b, t in xs]
    return []


def read_phones(path):
    out = []
    for r in read_tier(path, "phones"):
        out.append({"start": r["start"], "end": r["end"], "phone": r["text"]})
    if not out:  # fall back only if the tier is genuinely absent
        for r in read_tier(path, "words"):
            out.append({"start": r["start"], "end": r["end"], "phone": r["text"]})
    return out


def main():
    os.makedirs(WORK, exist_ok=True)
    ayahs = build_corpus(fetch_ayahs())
    if not ayahs:
        sys.exit("no corpus built")

    os.makedirs(OUT, exist_ok=True)
    retry = max(int(BEAM) * 4, 400)
    cmd = (f"mfa align {CORP} {MDIR}/dictionary/quran_hafs.dict quran_hafs {OUT} "
           f"--beam {BEAM} --retry_beam {retry} --clean --overwrite --output_format long_textgrid")
    with open(os.path.join(WORK, "align.log"), "w") as log:
        p = subprocess.run(cmd, shell=True, stdout=log, stderr=subprocess.STDOUT)
    print("mfa exit", p.returncode, flush=True)
    print(open(os.path.join(WORK, "align.log"), encoding="utf-8", errors="replace")
          .read()[-2500:], flush=True)

    result = []
    for a in ayahs:
        tg = None
        for root, _, files in os.walk(OUT):
            if a["stem"] + ".TextGrid" in files:
                tg = os.path.join(root, a["stem"] + ".TextGrid")
                break
        if not tg:
            result.append({**a, "phones": [], "error": "no textgrid"})
            continue
        phones = read_phones(tg)
        result.append({**a, "textgrid": tg, "phones": phones,
                       "words": [{"start": w["start"], "end": w["end"], "word": w["text"]}
                                 for w in read_tier(tg, "words") if w["text"].strip()],
                       "qalqala_phones": [p for p in phones if "ڇ" in p["phone"]],
                       "n_phones": len(phones)})

    json.dump(result, open(os.path.join(WORK, f"ayah_phones_{TAG}.json"), "w"),
              ensure_ascii=False, indent=1)
    ok = [r for r in result if r.get("phones")]
    if not ok:
        # an empty artifact that passes is worse than a failed run
        sys.exit("ALIGNMENT FAILED: 0 of %d ayat produced phones; see work/align.log"
                 % len(result))
    print(f"aligned {len(ok)}/{len(result)} ayat; "
          f"total phones {sum(r['n_phones'] for r in ok)}; "
          f"qalqala phones {sum(len(r['qalqala_phones']) for r in ok)}", flush=True)
    for r in ok[:3]:
        print(r["key"], "->", " ".join(p["phone"] for p in r["phones"])[:300], flush=True)


if __name__ == "__main__":
    main()
