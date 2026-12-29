#!/usr/bin/env python3
"""
Generate lightweight, seamless-looping, horror-inspired tactical score stems
and micro-stingers for Armax (Made by promyth 74) using pure Python DSP + ffmpeg.

Outputs compact Vorbis .ogg files into app/src/main/assets/audio/score_stems/.
"""
import math
import os
import random
import struct
import subprocess
import tempfile
import wave

SAMPLE_RATE = 22050
OUT_DIR = "app/src/main/assets/audio/score_stems"
random.seed(74)


def clamp(v: float) -> float:
    return max(-1.0, min(1.0, v))


def write_ogg(samples, path: str, bitrate: str = "48k", channels: int = 1):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with tempfile.NamedTemporaryFile(suffix=".wav", delete=False) as tf:
        wav_path = tf.name
    try:
        with wave.open(wav_path, "wb") as wf:
            wf.setnchannels(channels)
            wf.setsampwidth(2)
            wf.setframerate(SAMPLE_RATE)
            if channels == 1:
                raw = struct.pack(f"<{len(samples)}h", *(int(clamp(s) * 32767) for s in samples))
            else:
                flat = []
                for l, r in samples:
                    flat.append(int(clamp(l) * 32767))
                    flat.append(int(clamp(r) * 32767))
                raw = struct.pack(f"<{len(flat)}h", *flat)
            wf.writeframes(raw)
        subprocess.run(
            [
                "ffmpeg", "-y", "-loglevel", "error",
                "-i", wav_path,
                "-c:a", "libvorbis", "-b:a", bitrate,
                "-ac", str(channels), "-ar", str(SAMPLE_RATE),
                path,
            ],
            check=True,
        )
    finally:
        if os.path.exists(wav_path):
            os.remove(wav_path)
    kb = os.path.getsize(path) / 1024.0
    print(f"Generated {path} ({kb:.1f} KB)")


def apply_loop_crossfade(buf, fade_sec: float = 1.0):
    """Equal-power wrap crossfade so loop points are 100% click-free."""
    n = len(buf)
    f = min(int(fade_sec * SAMPLE_RATE), n // 4)
    out = list(buf)
    for i in range(f):
        t = i / f
        a = math.cos(t * math.pi * 0.5)
        b = math.sin(t * math.pi * 0.5)
        out[i] = buf[i] * b + buf[n - f + i] * a
    return out[: n - f]


def lowpass_one_pole(samples, cutoff_hz: float):
    rc = 1.0 / (2.0 * math.pi * cutoff_hz)
    dt = 1.0 / SAMPLE_RATE
    alpha = dt / (rc + dt)
    out = [0.0] * len(samples)
    y = 0.0
    for i, x in enumerate(samples):
        y += alpha * (x - y)
        out[i] = y
    return out


def gen_lobby_pulse():
    """Dark atmospheric tactical bassline / Phonk-inspired subtle pulse (D minor)."""
    dur = 17.0  # crossfaded to 16.0s
    n = int(dur * SAMPLE_RATE)
    bpm = 105.0
    beat_sec = 60.0 / bpm
    bass_notes = [36.71, 36.71, 43.65, 36.71, 49.00, 43.65, 32.70, 36.71]  # D1, F1, G1, C1
    pad_notes = [146.83, 174.61, 220.00]  # D3, F3, A3
    buf = [0.0] * n
    for i in range(n):
        t = i / SAMPLE_RATE
        step = int(t / (beat_sec * 2.0)) % len(bass_notes)
        f0 = bass_notes[step]
        local_beat = (t % beat_sec) / beat_sec
        # Deep warm Phonk-style pulsing sub bass
        bass_env = 0.55 + 0.45 * math.exp(-local_beat * 4.2)
        bass = (
            math.sin(2 * math.pi * f0 * t) * 0.42
            + math.sin(2 * math.pi * f0 * 2.0 * t) * 0.16
            + math.sin(2 * math.pi * f0 * 3.0 * t) * 0.05
        ) * bass_env
        # Subtle muted kick on beats 0 and 2
        kick = 0.0
        beat_idx = int(t / beat_sec) % 4
        if beat_idx in (0, 2) or (beat_idx == 3 and (t % beat_sec) > beat_sec * 0.5):
            kt = (t % (beat_sec * 0.5)) if beat_idx == 3 else (t % beat_sec)
            if kt < 0.22:
                kf = 110.0 * math.exp(-kt * 20.0) + 42.0
                kick = math.sin(2 * math.pi * kf * kt) * math.exp(-kt * 14.0) * 0.34
        # Dark moody atmospheric pad with slow LFO
        lfo = 0.65 + 0.35 * math.sin(2 * math.pi * 0.125 * t)
        pad = sum(
            math.sin(2 * math.pi * (pn * (1.0 + 0.003 * idx)) * t)
            for idx, pn in enumerate(pad_notes)
        ) * 0.075 * lfo
        # Subtle metallic cowbell shimmer (very low, classy)
        hat = 0.0
        ht = t % (beat_sec * 0.5)
        if ht < 0.03:
            hat = (random.random() * 2.0 - 1.0) * math.exp(-ht * 120.0) * 0.03
        buf[i] = math.tanh((bass + kick + pad + hat) * 1.15) * 0.62
    buf = lowpass_one_pole(buf, 1800.0)
    return apply_loop_crossfade(buf, 1.0)


def gen_stealth_drone():
    """Horror-style sparse low sub-bass drone + distant metallic wind/echoes."""
    dur = 17.0
    n = int(dur * SAMPLE_RATE)
    noise = [random.random() * 2.0 - 1.0 for _ in range(n)]
    wind_lo = lowpass_one_pole(noise, 340.0)
    buf = [0.0] * n
    for i in range(n):
        t = i / SAMPLE_RATE
        drift = 0.55 + 0.45 * math.sin(2 * math.pi * 0.09 * t)
        # Beating sub-bass pair (D1 = 36.7Hz + slight detune)
        sub = (
            math.sin(2 * math.pi * 36.71 * t) * 0.38
            + math.sin(2 * math.pi * 37.08 * t) * 0.28
            + math.sin(2 * math.pi * 55.0 * t) * 0.12 * (0.5 + 0.5 * math.sin(2 * math.pi * 0.16 * t))
        )
        # Distant hollow metallic harmonic resonance
        metal_env = max(0.0, math.sin(2 * math.pi * 0.11 * t - 0.8)) ** 3
        metal = (
            math.sin(2 * math.pi * 233.08 * t) * 0.05
            + math.sin(2 * math.pi * 311.13 * t) * 0.04
        ) * metal_env
        wind = wind_lo[i] * 0.32 * drift
        buf[i] = math.tanh((sub + metal + wind) * 1.0) * 0.68
    return apply_loop_crossfade(buf, 1.0)


def gen_tension_riser():
    """Bowed metallic horror riser (dissonant tritone D/G#) + ominous pulsing ostinato."""
    dur = 13.0
    n = int(dur * SAMPLE_RATE)
    noise = lowpass_one_pole([random.random() * 2.0 - 1.0 for _ in range(n)], 900.0)
    buf = [0.0] * n
    for i in range(n):
        t = i / SAMPLE_RATE
        cycle = (t % 12.0) / 12.0
        # Rising pitch tritone bowed texture
        f1 = 146.83 * (1.0 + 0.06 * cycle)
        f2 = 207.65 * (1.0 + 0.09 * cycle)  # G#3 tritone dread
        bow_env = 0.35 + 0.65 * math.sin(math.pi * cycle)
        bow = (
            math.sin(2 * math.pi * f1 * t + 0.4 * math.sin(2 * math.pi * 3.1 * t)) * 0.18
            + math.sin(2 * math.pi * f2 * t + 0.5 * math.sin(2 * math.pi * 2.7 * t)) * 0.14
            + math.sin(2 * math.pi * f2 * 2.01 * t) * 0.06
        ) * bow_env
        # Ominous pulsing 8th-note synth ostinato (120 BPM)
        pt = t % 0.25
        pulse_env = math.exp(-pt * 14.0)
        ost = (
            math.sin(2 * math.pi * 73.42 * t) * 0.32
            + math.sin(2 * math.pi * 146.83 * t) * 0.14
        ) * pulse_env
        scrape = noise[i] * 0.16 * bow_env
        buf[i] = math.tanh((bow + ost + scrape) * 1.25) * 0.70
    buf = lowpass_one_pole(buf, 2200.0)
    return apply_loop_crossfade(buf, 1.0)


def gen_combat_drive():
    """High-adrenaline driving tactical percussion & combat bass (140 BPM)."""
    dur = 13.0
    n = int(dur * SAMPLE_RATE)
    bpm = 140.0
    beat_sec = 60.0 / bpm
    bass_seq = [36.71, 36.71, 43.65, 36.71, 49.00, 46.25, 43.65, 32.70]
    buf = [0.0] * n
    for i in range(n):
        t = i / SAMPLE_RATE
        step16 = int(t / (beat_sec * 0.25))
        step_beat = int(t / beat_sec) % 4
        lt_16 = t % (beat_sec * 0.25)
        lt_b = t % beat_sec

        # Driving sub bass 16ths
        f0 = bass_seq[(step16 // 4) % len(bass_seq)]
        b_env = math.exp(-lt_16 * 15.0)
        bass = (
            math.sin(2 * math.pi * f0 * t) * 0.40
            + math.sin(2 * math.pi * f0 * 2.0 * t) * 0.22
            + math.sin(2 * math.pi * f0 * 3.0 * t) * 0.08
        ) * (0.4 + 0.6 * b_env)

        # Punchy kick on every beat + syncopated double hit
        kick = 0.0
        if lt_b < 0.18:
            kf = 145.0 * math.exp(-lt_b * 26.0) + 46.0
            kick = math.sin(2 * math.pi * kf * lt_b) * math.exp(-lt_b * 16.0) * 0.55

        # Crisp snare/clap on beats 1 and 3
        snare = 0.0
        if step_beat in (1, 3) and lt_b < 0.16:
            snare_n = (random.random() * 2.0 - 1.0) * math.exp(-lt_b * 28.0) * 0.34
            snare_t = math.sin(2 * math.pi * 185.0 * lt_b) * math.exp(-lt_b * 34.0) * 0.20
            snare = snare_n + snare_t

        # Tight hat on off-beat 8ths
        hat = 0.0
        lt_8 = t % (beat_sec * 0.5)
        if lt_8 < 0.035:
            hat = (random.random() * 2.0 - 1.0) * math.exp(-lt_8 * 100.0) * 0.10

        # Aggressive low brass accent every bar
        bar_t = t % (beat_sec * 4.0)
        brass = 0.0
        if bar_t < 0.55:
            benv = math.exp(-bar_t * 3.8)
            brass = (
                math.sin(2 * math.pi * 146.83 * t) * 0.12
                + math.sin(2 * math.pi * 220.0 * t) * 0.09
                + math.sin(2 * math.pi * 155.56 * t) * 0.07  # tense minor 2nd
            ) * benv

        buf[i] = math.tanh((bass + kick + snare + hat + brass) * 1.25) * 0.72
    return apply_loop_crossfade(buf, 1.0)


def gen_panic_clutch():
    """Survival-horror climax: muffled low atmosphere + anxious pulsing strings + sub throb."""
    dur = 11.0
    n = int(dur * SAMPLE_RATE)
    noise = lowpass_one_pole([random.random() * 2.0 - 1.0 for _ in range(n)], 500.0)
    buf = [0.0] * n
    for i in range(n):
        t = i / SAMPLE_RATE
        # Anxious fast 16th string tremolo (D minor / flat-9 tension)
        trem = 0.45 + 0.55 * (0.5 + 0.5 * math.sin(2 * math.pi * 9.5 * t))
        strings = (
            math.sin(2 * math.pi * 293.66 * t) * 0.14
            + math.sin(2 * math.pi * 311.13 * t) * 0.12  # D#4 semitone panic!
            + math.sin(2 * math.pi * 440.00 * t) * 0.08
        ) * trem
        # Heavy oppressive sub throb
        throb_env = 0.5 + 0.5 * math.sin(2 * math.pi * 1.45 * t)
        sub = (
            math.sin(2 * math.pi * 41.20 * t) * 0.45
            + math.sin(2 * math.pi * 38.89 * t) * 0.25
        ) * throb_env
        buf[i] = math.tanh((strings + sub + noise[i] * 0.18) * 1.2) * 0.70
    buf = lowpass_one_pole(buf, 1450.0)
    return apply_loop_crossfade(buf, 1.0)


def gen_heartbeat_lubdub():
    """Deep visceral spatial lub-dub heartbeat sample (~0.85s)."""
    dur = 0.85
    n = int(dur * SAMPLE_RATE)
    buf = [0.0] * n
    for i in range(n):
        t = i / SAMPLE_RATE
        lub = 0.0
        if t < 0.24:
            f = 68.0 * math.exp(-t * 9.0) + 34.0
            lub = math.sin(2 * math.pi * f * t) * math.exp(-t * 14.0) * math.sin(min(1.0, t / 0.015) * math.pi * 0.5) * 0.95
        dub = 0.0
        if 0.22 <= t < 0.52:
            dt = t - 0.22
            f = 58.0 * math.exp(-dt * 10.0) + 30.0
            dub = math.sin(2 * math.pi * f * dt) * math.exp(-dt * 18.0) * math.sin(min(1.0, dt / 0.015) * math.pi * 0.5) * 0.72
        buf[i] = math.tanh((lub + dub) * 1.2) * 0.88
    return lowpass_one_pole(buf, 190.0)


def gen_zone_siren():
    """Eerie distant horror acoustic horn / siren for BR Safe Zone Shrinking (~3.2s)."""
    dur = 3.2
    n = int(dur * SAMPLE_RATE)
    buf = [0.0] * n
    for i in range(n):
        t = i / SAMPLE_RATE
        env = math.sin(math.pi * (t / dur)) ** 0.7
        pitch = 1.0 + 0.08 * math.sin(2 * math.pi * 0.35 * t)
        s = (
            math.sin(2 * math.pi * 196.0 * pitch * t) * 0.42
            + math.sin(2 * math.pi * 207.65 * pitch * t) * 0.28
            + math.sin(2 * math.pi * 392.0 * pitch * t) * 0.14
            + math.sin(2 * math.pi * 98.0 * pitch * t) * 0.22
        )
        buf[i] = math.tanh(s * env * 1.2) * 0.70
    return lowpass_one_pole(buf, 1200.0)


def gen_tinnitus_breath():
    """High-pitched ringing tinnitus + low muffled pulse for heavy hit / panic (~1.8s)."""
    dur = 1.8
    n = int(dur * SAMPLE_RATE)
    buf = [0.0] * n
    for i in range(n):
        t = i / SAMPLE_RATE
        ring_env = math.exp(-t * 1.6) * min(1.0, t / 0.04)
        ring = math.sin(2 * math.pi * 3850.0 * t) * 0.16 * ring_env
        breath_env = math.sin(math.pi * (t / dur)) ** 1.5
        breath = (random.random() * 2.0 - 1.0) * 0.18 * breath_env
        sub = math.sin(2 * math.pi * 55.0 * t) * 0.30 * math.exp(-t * 3.2)
        buf[i] = clamp(ring + breath + sub) * 0.78
    return buf


def gen_elim_subdrop():
    """Dramatic low cinematic sub-drop for Eliminated / DBNO Knocked (~1.5s)."""
    dur = 1.5
    n = int(dur * SAMPLE_RATE)
    buf = [0.0] * n
    phase = 0.0
    for i in range(n):
        t = i / SAMPLE_RATE
        freq = 125.0 * math.exp(-t * 2.6) + 28.0
        phase += 2 * math.pi * freq / SAMPLE_RATE
        env = math.exp(-t * 1.8) * min(1.0, t / 0.015)
        grit = math.sin(phase * 2.0) * 0.18 * math.exp(-t * 4.5)
        buf[i] = math.tanh((math.sin(phase) * 0.85 + grit) * env * 1.35) * 0.88
    return buf


def gen_defeat_stinger():
    """Somber dark descending minor drone brass stinger for Defeat (~2.5s)."""
    dur = 2.5
    n = int(dur * SAMPLE_RATE)
    buf = [0.0] * n
    for i in range(n):
        t = i / SAMPLE_RATE
        env = min(1.0, t / 0.06) * math.exp(-t * 1.15)
        drop = 1.0 - 0.12 * (t / dur)
        s = (
            math.sin(2 * math.pi * 146.83 * drop * t) * 0.36
            + math.sin(2 * math.pi * 174.61 * drop * t) * 0.24
            + math.sin(2 * math.pi * 207.65 * drop * t) * 0.20
            + math.sin(2 * math.pi * 73.42 * drop * t) * 0.35
        )
        buf[i] = math.tanh(s * env * 1.2) * 0.78
    return lowpass_one_pole(buf, 1100.0)


def main():
    os.makedirs(OUT_DIR, exist_ok=True)
    write_ogg(gen_lobby_pulse(), f"{OUT_DIR}/stem_lobby_pulse.ogg", "48k")
    write_ogg(gen_stealth_drone(), f"{OUT_DIR}/stem_stealth_drone.ogg", "40k")
    write_ogg(gen_tension_riser(), f"{OUT_DIR}/stem_tension_riser.ogg", "48k")
    write_ogg(gen_combat_drive(), f"{OUT_DIR}/stem_combat_drive.ogg", "56k")
    write_ogg(gen_panic_clutch(), f"{OUT_DIR}/stem_panic_clutch.ogg", "48k")
    write_ogg(gen_heartbeat_lubdub(), f"{OUT_DIR}/sfx_heartbeat_lubdub.ogg", "40k")
    write_ogg(gen_zone_siren(), f"{OUT_DIR}/sfx_zone_siren.ogg", "40k")
    write_ogg(gen_tinnitus_breath(), f"{OUT_DIR}/sfx_tinnitus_breath.ogg", "40k")
    write_ogg(gen_elim_subdrop(), f"{OUT_DIR}/sfx_elim_subdrop.ogg", "40k")
    write_ogg(gen_defeat_stinger(), f"{OUT_DIR}/sfx_stinger_defeat.ogg", "40k")


if __name__ == "__main__":
    main()
