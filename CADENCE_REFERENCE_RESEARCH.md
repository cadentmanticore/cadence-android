# Reference research

Depth: web search summaries only. Source code, issue trackers and apps were **not** studied, so this is a feature comparison, not an architectural review.

| Project | Repository | Licence | Notable features (as published) |
|---|---|---|---|
| Metrolist | github.com/MetrolistGroup/Metrolist (others found are forks) | GPL-3.0 | YouTube Music client; background play, downloads, synced and word-by-word lyrics, shared listening, recognition (Shazam), widgets, many player styles |
| ArchiveTune | github.com/rukamori/ArchiveTune, site archivetune.miuka.moe (forks exist) | GPL-3.0; name and logo excluded | YouTube Music plus local files; word-level lyrics, recognition, player styles, crossfade, loudness normalisation, statistics |

Both rely on unofficial YouTube Music access; Metrolist's own README warns it may break YouTube's terms. Cadence does not follow that approach.

**Reuse:** nothing was copied. Copying GPL-3.0 code would require releasing Cadence under GPL-3.0 with source and notices.

**Ideas taken:** word-level lyric highlighting (only with real timestamps), recognition, shared listening.
**Not reviewed:** their widget, notification and background-playback implementations, and reported bugs.

## Other sources
- AudD API: docs.audd.io (endpoint, multipart fields, error codes; public `test` token limited to 10 requests a day).
