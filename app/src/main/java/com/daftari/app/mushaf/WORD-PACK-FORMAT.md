# Mushaf word-coordinate pack — format v1

The mushaf renderer draws a printed page as an image. To answer "which word did the reader
tap", it needs one more thing per page: where every word sits on that image. Those files are
produced outside this module (a coordinate pack), and this document is the contract. The app
reads it with `core/WordPack.kt`; anything this document allows, that reader accepts, and
anything it forbids is rejected with a message naming the page and the word.

Two rules make everything else work:

1. **Coordinates are in pixels of the page image the pack declares**, not in screen pixels and
   not in dp. The renderer decodes the page at whatever size the device needs and converts taps
   back into these coordinates, so a pack stays valid on every screen.
2. **One word is one token of the Quran text the app already ships** (the same tokenisation as
   `quran.db`), so a tap can be matched to a surah/ayah/word without a second source of truth.

---

## 1. Where the files live

A pack is a directory with a manifest:

```
mushaf-pack/
  manifest.json
  images/
    page-0001.jpg
    page-0002.jpg
    ...
  words/
    manifest.json
    page-0001.json
    page-0002.json
    ...
```

`manifest.json` (required, UTF-8, no BOM):

```json
{
  "format": "daftari.mushaf.pack",
  "version": 1,
  "edition": "madinah-1441",
  "pages": 604,
  "images": {
    "dir": "images",
    "variants": [
      { "name": "1x", "width": 1260, "height": 1785, "pattern": "page-%04d.jpg" },
      { "name": "2x", "width": 2520, "height": 3570, "pattern": "page-%04d.jpg" }
    ]
  },
  "words": { "dir": "words", "pattern": "page-%04d.json", "gzip": false }
}
```

| key | required | meaning |
|---|---|---|
| `format` | yes | exactly `daftari.mushaf.pack` |
| `version` | yes | `1`. A pack newer than the app's reader is refused rather than half-read. |
| `edition` | yes | printed edition id, e.g. `madinah-1441`, `madinah-tajweed`. Must match the words files. |
| `pages` | yes | page count, 1-based, normally 604 |
| `images.dir` | yes | directory of page images, relative to the manifest |
| `images.variants[]` | yes | one entry per resolution. `width`/`height` are the native pixel size of that variant; the renderer picks the smallest variant at least as wide as the screen and never upscales. |
| `words.dir` | optional | omit when the pack ships no word data (the page still renders, taps just do nothing) |
| `words.pattern` | optional | default `page-%04d.json` |
| `words.gzip` | optional | default `false`; when true every words file is gzipped and keeps its `.json` name |

`%04d` is the page number, zero-padded to four digits. Any printf integer conversion is
accepted (`%d`, `%03d`).

`words/manifest.json` (optional but recommended; lets a validator check the whole pack before
shipping):

```json
{
  "format": "daftari.mushaf.words.manifest",
  "version": 1,
  "edition": "madinah-1441",
  "pages": 604,
  "page_pattern": "page-%04d.json",
  "gzip": false,
  "source": {
    "mushaf": "madinah-1441 scan, 1260x1785",
    "text": "tanzil-uthmani",
    "segmented": "2026-12-12"
  }
}
```

---

## 2. One page file

`words/page-0001.json`:

```json
{
  "format": "daftari.mushaf.words",
  "version": 1,
  "edition": "madinah-1441",
  "page": 1,
  "image": { "width": 1260, "height": 1785 },
  "space": "image_px",
  "origin": "top_left",
  "lines": [
    { "i": 1, "top": 88, "bottom": 148, "baseline": 140 },
    { "i": 2, "top": 152, "bottom": 212, "baseline": 204 }
  ],
  "words": [
    { "i": 0, "l": 1, "x": 402, "y": 96, "w": 41, "h": 34, "s": 1, "a": 1, "wi": 1, "t": "بِسْمِ" },
    { "i": 1, "l": 1, "x": 356, "y": 96, "w": 38, "h": 34, "s": 1, "a": 1, "wi": 2, "t": "ٱللَّهِ" }
  ],
  "ayahs": [
    { "s": 1, "a": 1, "first": 0, "last": 3 }
  ],
  "marks": [
    { "kind": "sajda", "x": 1180, "y": 640, "w": 32, "h": 32, "value": 1 }
  ]
}
```

### Top-level fields

| field | required | meaning |
|---|---|---|
| `format` | yes | exactly `daftari.mushaf.words` |
| `version` | yes | `1` |
| `page` | yes | page number, 1-based; must equal the page the file was requested for |
| `edition` | yes | must equal the manifest's edition |
| `image.width`, `image.height` | yes | native pixel size of the page image these coordinates belong to |
| `space` | yes | exactly `image_px` (reserved: a future `pdf_pt` would be another value) |
| `origin` | yes | exactly `top_left`: x grows to the right, y grows down |
| `lines[]` | recommended | printed text lines; without them, line-level selection and the tap radius fall back to word heights |
| `words[]` | yes | every word on the page, in reading order |
| `ayahs[]` | optional | word index ranges per ayah, for ayah selection |
| `marks[]` | optional | tappable margin marks (sajda, hizb, juz, rub, surah header) |

### `words[]` — one entry per word

| field | required | meaning |
|---|---|---|
| `i` | yes | 0-based index, **must equal the array position** |
| `l` | yes | 1-based line number, matching a `lines[].i` |
| `x`, `y` | yes | top-left corner of the word's ink box, in image pixels |
| `w`, `h` | yes | size of the ink box, in image pixels; both > 0 |
| `s` | yes | surah number, 1..114 |
| `a` | yes | ayah number inside the surah, from 1 |
| `wi` | yes | 1-based word index inside the ayah |
| `t` | optional | the word's Uthmani text, exactly as the app's `quran.db` has it (the app may verify it and refuse a mismatch) |

The box is the **ink box**: the tight rectangle around the glyphs, harakat included. It is not
the advance box and it does not include the space after the word. Gaps are expected: the
renderer resolves a tap in a gap to the nearest word on the page, and a tap further away than
about 0.6 of a line height resolves to nothing.

### `lines[]`

| field | required | meaning |
|---|---|---|
| `i` | yes | 1-based line number |
| `top`, `bottom` | yes | vertical band of the line's text, image pixels |
| `baseline` | recommended | baseline y of the line, image pixels |

### `ayahs[]`

| field | required | meaning |
|---|---|---|
| `s`, `a` | yes | surah and ayah |
| `first`, `last` | yes | inclusive indices into `words[]`, covering the ayah's words on this page |

An ayah that continues onto the next page gets one entry per page, each covering the words
present on that page.

### `marks[]`

| field | required | meaning |
|---|---|---|
| `kind` | yes | `sajda`, `rub`, `hizb`, `juz`, `surah_header`, `manzil` |
| `x`, `y`, `w`, `h` | yes | box in image pixels |
| `value` | optional | the number the mark carries (juz 7, hizb 13, surah 18 …) |

---

## 3. Rules the reader enforces

Rejected (the page is reported as failed; the previous page stays on screen):

- `format`, `version`, `space` or `origin` not exactly as above;
- `page` different from the requested page;
- missing or non-positive `image.width`/`image.height`;
- empty `words`;
- `i` not equal to the array position;
- a word with `w <= 0` or `h <= 0`;
- a word box outside the declared image (any negative coordinate, or `x + w > width`,
  `y + h > height`);
- duplicate JSON keys, trailing content, raw control characters in strings.

Warned about, not rejected (`WordPack.warnings()`; the page still renders):

- no `lines` array;
- words referencing a line that `lines[]` does not declare;
- words with `s` or `a` equal to 0;
- reading order broken: lines not ascending, or two words on one line whose `x` increases
  (Arabic reads right to left, so inside a line `x` must strictly decrease);
- two words on a line overlapping by more than 20% of the smaller box (usually a segmentation
  bug);
- only some words carrying `t`.

---

## 4. How the renderer uses it

- **Hit-test**: the tap point is converted from view pixels to image pixels through the same
  transform that draws the page, then scaled by `declared_width / decoded_bitmap_width` when the
  page was decoded at a smaller sample size. Exact containment wins; otherwise the nearest word
  within `max(6px, 0.6 × median line height)` is returned, marked as inexact.
- **Selection**: `ayahs[]` gives ayah ranges for a long press; `marks[]` gives the margin marks.
- **Cost**: one page's geometry is about 220 words ≈ 14 KB in memory, parsed on the decode
  thread in single-digit milliseconds. It is cached with the page and dropped with it.

---

## 5. Producing a pack

Order of work that matches the reader:

1. Fix the edition and the page images. Record each image's exact pixel size; every coordinate
   below is in those pixels.
2. For each page, take the line boxes from the printed page (the mushaf's own ruling is the
   source of truth: 15 lines for the Madinah print).
3. Within each line, segment words right to left. Do not merge a word with the following space;
   do not split a word at a harakat or at a joined letter.
4. Match each word, in order, to the token stream for that page from the Quran text the app
   ships, and take `s`, `a`, `wi` from it. If the counts disagree, the page is not shippable:
   fix the segmentation, never renumber the text.
5. Write `t` from the same token stream (not from OCR) so the app's optional verification is
   meaningful.
6. Run the validator over every page before shipping. A pack with warnings is usable; a pack
   with an error fails one page at a time, which is worse than failing at build time.
