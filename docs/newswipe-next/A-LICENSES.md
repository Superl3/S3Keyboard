# A — Korean language data and source provenance

## Pinned reference and attribution

Reference: https://github.com/TechTree-Alt/NewSwipe/tree/0ce7030ea4baa639dc837f86e16611e10838bf43 (verified local reference HEAD).
- NewSwipe code and authored supplemental lists: Apache License 2.0, Copyright 2026 Alternative. Full license copied to `app/src/main/assets/newswipe-ko/APACHE-2.0.txt`. `KoreanKnownWords.java` adapts upstream `suggest/KnownWords.java`; package/class renamed and allocation bound tightened to 1 MiB. No other upstream Java class copied.
- `dict_ko.bin`: Leipzig Corpora Collection (Korean news 2022, web 2020, web 2015, 1M sentences each), CC BY 4.0; NSMC ratings_train.txt, Lucy Park, CC0 1.0; upstream supplemental colloquial, inflected and phrase lists, Apache 2.0. D. Goldhahn, T. Eckart and U. Quasthoff, *Building Large Monolingual Dictionaries at the Leipzig Corpora Collection: From 100 to 200 Languages*, LREC 2012. https://wortschatz.uni-leipzig.de/ ; https://creativecommons.org/licenses/by/4.0/ ; https://github.com/e9t/nsmc ; https://creativecommons.org/publicdomain/zero/1.0/ .
- `dict_ko_known.bin`: upstream NSK2 fingerprint filter, built from attested forms; upstream BUILDING.md documents recovery of the old bloom-filter words from corpora and lists, and build_known_words.py documents Leipzig-only frequency selection and the recovered words mode. No word strings can be read from the filter. Bundled with the same attribution; copied after transport decompression only. The reference notes describe the previous/base data at different revisions; use the pinned asset/hash, not an assumed word count.
- `dict/packs/ko-standard.zip`: CC BY 4.0, includes additional forms derived by Kiwi/kiwipiepy 0.24.0 (Copyright 2017-2026 Minchul Lee and Kiwi contributors, Apache 2.0; https://github.com/bab2min/Kiwi) and open-korean-text (Copyright 2014 Twitter, Inc., Apache 2.0; https://github.com/open-korean-text/open-korean-text). Original pack attribution copied as UPSTREAM-KO-PACK-LICENSE.txt. S3 selects and reindexes 30,000 base / 60,000 optional context pairs, and caps the optional vocabulary at 80,000, retaining scores; no corpus sentences are included.
- `NOTICE.txt` in both bundled assets and optional ZIP provides source, transformations, copyright and license URLs. Modified derived frequency/context data is distributed under CC BY 4.0, with Apache 2.0 notices for upstream authored components. The optional pack includes its source manifest and license notices.
- NewSwipe LICENSE-LAYOUT.md (CC BY-NC 4.0) is explicitly excluded: no upstream layouts, swipe maps, design assets, fonts or emoji files imported. Proximity is from S3Keyboard's own factory rows. No network or new user-text data storage.

M owns any shared root THIRD_PARTY_NOTICES or UI open-source disclosure integration. A has placed the notices in both distributed data locations and requests that M expose them via the final app's license screen. No shared file modified.

## Reproduce data (Python 3, no downloads needed)

From S3Keyboard root, `NEW` is a checkout at the pinned NewSwipe commit:

```powershell
python tools/newswipe-ko/build_dictionary.py "$NEW/app/src/main/assets/dict_ko.bin" app/src/main/assets/newswipe-ko/base.s3k.gz --context-source "$NEW/dict/packs/ko-standard.zip" --context-output app/src/main/assets/newswipe-ko/context.s3c.gz --known-source "$NEW/app/src/main/assets/dict_ko_known.bin" --known-output app/src/main/assets/newswipe-ko/known.bin
python tools/newswipe-ko/build_dictionary.py "$NEW/dict/packs/ko-standard.zip" out-ko/base.s3k.gz --limit 80000 --context-source "$NEW/dict/packs/ko-standard.zip" --context-output out-ko/context.s3c.gz --max-pairs 60000 --known-output out-ko/known.bin
python tools/newswipe-ko/package_optional.py out-ko tools/newswipe-ko/packs/ko-standard-s3k.zip
```

Inputs SHA256:
- base dict_ko.bin: 09da26a6c84be2749d77db0dd6a8a5ff868921455ed0af650ce4eb41fd026094
- ko-standard.zip: 5e16357d602409354ff199f24800f1e0b271f3c54702f7fc6a5916de63410252

Outputs:
| Data | bytes | SHA256 |
|---|---:|---|
| base.s3k.gz | 203973 | e2b604a354838948847538becded3af7adb593a27522ac1fef83d6d476c5042b |
| context.s3c.gz | 131672 | d96fd43bb49f573eb90857109bae1d16f4c8589d69f33efe8940761bce61f6c7 |
| known.bin | 573467 | 0f014696601e3f1d7614ba30a5a572c0b7eacad31033c63e8bef8dcfd576fa21 |
| optional base | 336293 | 7dd74ba731a96553fbddfa2e54c9bb71792c07c9d08ecc80b75af217fffed08c |
| optional context | 260647 | 934571633c7e8ff89753b83b261552792b887028d1d5ce0a46501b18febcbfe0 |
| optional known | 605747 | 5ca591d156cb34d05c3b03d140f70add3e73db1176285c2f844c6f635972e808 |

The generators support the observed NSD1/NSD2 dictionary formats and NSN1 standard-pack context; S3 uses S3K1 and S3C1 at runtime, not the upstream reader. S3C1 embeds a dictionary fingerprint (non-cryptographic compatibility check, not a signature); the ZIP manifest records SHA256 for offline provenance. Optional pack import must use a staged app-private immutable file and honor notices. No archive extraction or runtime network.
