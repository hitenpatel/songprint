# songprint

Pure-Kotlin audio fingerprinting, compatible with Shazam's signature format. No API key, no native code, no dependencies.

Feed it ~12 seconds of PCM audio and it produces the same binary signature a Shazam client would generate — which you can then send to the public discovery endpoint to identify the song.

Built for (and battle-tested in) [RadioShake](https://play.google.com/store/apps/details?id=com.radioshake), a free internet-radio app for Android that identifies songs as they play on live radio.

## Usage

```kotlin
import io.github.hitenpatel.songprint.Pcm
import io.github.hitenpatel.songprint.RecognitionClient
import io.github.hitenpatel.songprint.SignatureGenerator

// 1. Get your audio into 16kHz mono 16-bit PCM.
//    Any sample rate / channel count in, 16kHz mono out:
val samples = Pcm.bytesToShorts(pcmBytes)               // 16-bit LE PCM → ShortArray
val mono16k = Pcm.resampleToMono16k(samples, 44100, 2)  // from 44.1kHz stereo

// 2. Generate the signature (pure Kotlin, ~milliseconds for 12s of audio).
val signature = SignatureGenerator().generateSignature(mono16k)

// 3. Optionally, ask the public endpoint what it is.
val json = RecognitionClient().recognise(signature, mono16k.size)
// json is the raw response — the "track" object has "title", "subtitle" (artist),
// "images.coverart", "share.href". Parse with the JSON library you already use.
```

Aim for 10–12 seconds of audio. Shorter samples work but match less reliably.

### Install (JitPack)

```kotlin
repositories {
    maven("https://jitpack.io")
}
dependencies {
    implementation("com.github.hitenpatel:songprint:0.1.0")
}
```

## How the signature format works

Shazam doesn't upload audio — clients upload a compact *constellation map* of spectral peaks:

1. **Spectrogram** — the 16kHz mono input is windowed (Hanning) and run through a 2048-point FFT every 128 samples, giving a magnitude spectrogram with ~8ms time resolution.
2. **Peak spreading** — each frame's magnitudes are smeared across neighbouring frequency bins and *backwards in time* across earlier frames. This builds a rolling "local maximum" surface.
3. **Peak recognition** — a bin becomes a peak only if it beats that surface in both directions: louder than its frequency neighbours *and* louder than the same bin several frames before and after. Peak frequencies are refined to 1/64-bin precision by parabolic interpolation of the log-magnitudes.
4. **Banding** — peaks are bucketed into four frequency bands (250–520, 520–1450, 1450–3500, 3500–5500 Hz). Anything outside is discarded.
5. **Binary encoding** — per band: delta-encoded frame numbers (with an 0xFF escape for gaps ≥255), log-magnitude and corrected bin as little-endian u16s. A 48-byte header (magic `0xcafe2580`, sample count, an embedded CRC32 over everything after byte 8) wraps it up.

The result for 12 seconds of audio is a few KB — robust to noise, EQ and lossy codecs, which is exactly what makes it work on live radio streams.

The format was reverse-engineered by the excellent [SongRec](https://github.com/marin-m/SongRec) project; this library is an independent Kotlin implementation of it, originally written for RadioShake's Kotlin Multiplatform shared module (the core is pure common Kotlin — no `java.io`/`java.nio`/`java.util.zip`).

## Caveats

- The discovery endpoint used by `RecognitionClient` is **unofficial and undocumented**. It has been stable for years (SongRec and many other tools use it), but it can change or disappear at any time. Don't build anything load-bearing on it, be gentle with request rates, and consider it unsuitable for high-volume commercial use.
- `SignatureGenerator` is not thread-safe; use one instance per thread (they're cheap).
- "Shazam" is a trademark of Apple Inc. This project is not affiliated with or endorsed by Apple; the name is used only to describe compatibility.

## Licence

MIT — see [LICENSE](LICENSE).
