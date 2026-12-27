#!/usr/bin/env python3
"""Makes every sound of the game from numbers alone. args: outDir [wavDir] [names]"""
import os, struct, sys, wave
import numpy as np
from multiprocessing import Pool
SR = 32000
def T(s): return np.arange(int(s * SR)) / SR
def noise(n, seed): return np.random.default_rng(seed).standard_normal(n)
def filt(x, lo=None, hi=None, o=4):
    f = np.fft.rfftfreq(len(x), 1 / SR); g = np.ones(len(f))
    if hi: g /= np.sqrt(1 + (f / hi) ** (2 * o))
    if lo: g *= np.sqrt((f / lo) ** (2 * o) / (1 + (f / lo) ** (2 * o)))
    return np.fft.irfft(np.fft.rfft(x) * g, len(x))
def sweep(f): return np.sin(2 * np.pi * np.cumsum(f) / SR)
def drive(x, k): return np.tanh(x * k) / np.tanh(k)
def att(t, a): return np.clip(t / a, 0, 1)
def room(x, amt=.3, sec=1.2, hi=5000, seed=77):
    n = int(sec * SR); ir = noise(n, seed) * np.exp(-np.arange(n) / SR * 5.5 / sec); ir = filt(ir, 150, hi); m = len(x) + n; y = np.fft.irfft(np.fft.rfft(x, m) * np.fft.rfft(ir, m), m)[:len(x)]; return x + y / (np.abs(y).max() + 1e-9) * np.abs(x).max() * amt
def crackle(t, seed, rate, d): g = np.random.default_rng(seed); n = len(t); x = np.zeros(n); k = (g.random(n) < rate / SR * np.exp(-t * d)); x[k] = g.standard_normal(k.sum()) * np.exp(-t[k] * d * .4); return x

# ------------------------------------------------------------------ explosions: they must sound right in both directions
def blow(seed, f0, sec):
    t = T(sec); sub = drive(sweep(f0 * .5 + f0 * 2.6 * np.exp(-t * 16)) * np.exp(-t * 2.6), 2.4); body = filt(noise(len(t), seed), 60, 900) * np.exp(-t * 3.4) * 1.5; crack = filt(noise(len(t), seed + 1), 900, 9000) * np.exp(-t * 26) * .9
    rub = filt(crackle(t, seed + 2, 900, 1.6), 200, 3500) * 9 * att(t, .12); return room(drive(sub * 1.0 + body + crack + rub, 1.3), .35, 1.6, 3000)
def blow1(): return blow(1, 62, 2.6)
def blow2(): return blow(11, 48, 2.8)
def strike(): t = T(2.2); return room(drive(sweep(38 + 60 * np.exp(-t * 10)) * np.exp(-t * 3.2) * 1.2 + filt(noise(len(t), 21), 80, 1400) * np.exp(-t * 4.5) * 1.3 + filt(crackle(t, 22, 1500, 1.8), 250, 5000) * 9, 1.2), .3, 1.2, 3000)
def glass():
    t = T(1.8); x = filt(noise(len(t), 31), 3500, 12000) * np.exp(-t * 14) * .5; g = np.random.default_rng(32)
    for i in range(90): a = int(g.random() ** 1.7 * 1.3 * SR); q = T(.16); f = 2200 + 6500 * g.random(); x[a:a + len(q)] += np.sin(2 * np.pi * f * q) * np.exp(-q * (30 + 60 * g.random())) * .22 * g.random()
    return x
def train():
    t = T(2.4); d = 1.12 - .24 / (1 + np.exp(-(t - 1.25) * 7)); e = np.exp(-((t - 1.2) / .62) ** 2); horn = sum(np.tanh(1.5 * sweep(f * d)) for f in (233, 277, 349)) * .22 * e; rail = filt(noise(len(t), 41), 120, 2600) * (.6 + .4 * np.sign(np.sin(2 * np.pi * 11 * t))) * e; return room(horn + rail * .9 + sweep(55 * d) * e * .5, .35, 1.2, 4000)
def land(): t = T(2.0); return room(drive(sweep(34 + 110 * np.exp(-t * 14)) * np.exp(-t * 3) * 1.6 + filt(noise(len(t), 51), 60, 1100) * np.exp(-t * 6) * 1.5 + filt(crackle(t, 52, 800, 2), 200, 3000) * 7, 1.6), .4, 1.6, 2600)
def geyser(): t = T(2.4); return room(filt(noise(len(t), 61), 90, 2200) * np.exp(-t * 2.2) * (1 - np.exp(-t * 30)) * 1.6 + drive(sweep(40 + 130 * np.clip(t / .5, 0, 1)) * np.exp(-t * 3), 2) + filt(crackle(t, 62, 1200, 1.4), 300, 5000) * 8, .3)
def core():
    t = T(4.5); g = np.clip(t / 2.2, 0, 1) ** 1.4; x = sum(np.sin(2 * np.pi * np.cumsum(f * (1 + .5 * g)) / SR + 2 * np.sin(2 * np.pi * f * .5 * t)) for f in (41, 61.7, 82.5)) * .35; return drive(x * (.35 + g) + filt(noise(len(t), 71), 60, 1500) * (.2 + g) * .8, 1.6) * att(t, .15) * np.clip((4.5 - t) / 1.0, 0, 1)
def mega():
    t = T(4.2); x = drive(sweep(26 + 150 * np.exp(-t * 5)) * np.exp(-t * 1.1), 3.5) * 1.2 + filt(noise(len(t), 81), 40, 1200) * np.exp(-t * 1.7) * 1.6 + filt(noise(len(t), 82), 800, 12000) * np.exp(-t * 9) + filt(crackle(t, 83, 2500, .9), 200, 6000) * 8; return room(x, .5, 2.6, 3500)
def teeth():      # crystal that grates as it moves, and locks
    t = T(1.1); x = np.zeros(len(t)); g = np.random.default_rng(201)
    for i in range(46): a = int((i / 46) ** 1.3 * .55 * SR); q = T(.30)[:len(x) - a]; f = 900 * 2 ** (g.integers(0, 5) * 3 / 12) * (1 + .5 * i / 46); x[a:a + len(q)] += np.sin(2 * np.pi * f * q + 1.5 * np.sin(2 * np.pi * f * 1.41 * q)) * np.exp(-q * 22) * (.3 + .5 * i / 46)
    return room(x * .5 + drive(sweep(70 + 90 * np.exp(-np.maximum(t - .5, 0) * 20)) * np.exp(-np.maximum(t - .5, 0) * 9) * (t > .5), 2) * .9, .4, 1.2, 8000)
def fan(): t = T(3.2); w = (.5 + .5 * np.sin(2 * np.pi * np.cumsum(3.2 + .6 * t) / SR)) ** 3; return room(filt(noise(len(t), 211), 70, 1100) * w * 1.6 + drive(sweep(46 + 10 * w), 2) * w * .7 + np.sin(2 * np.pi * 311 * t) * w * .10, .35, 1.4, 2600) * att(t, .1) * np.clip((3.2 - t) / .8, 0, 1)
def void():      # a breath that sinks
    t = T(4.0); f = 96 * np.exp(-t * .22); x = sum(np.sin(2 * np.pi * np.cumsum(f * k) / SR + 1.8 * np.sin(2 * np.pi * np.cumsum(f * k * .501) / SR)) / (1 + i) for i, k in enumerate((1, 1.189, 1.498, 2.02))) * .5; return room(x * (.6 + .4 * np.sin(2 * np.pi * 2.6 * t)), .5, 2.0, 2600) * att(t, .2) * np.clip((4 - t) / 1.2, 0, 1)
# ------------------------------------------------------------------ yours
def graze(seed, hard):
    t = T(.75); e = np.exp(-((t - .13) / .085) ** 2); w = filt(noise(len(t), seed), 500, 6000) * e * 1.3; f = 1300 - 900 * att(t, .3); tone = sweep(f) * e * .3; ring = sum(np.sin(2 * np.pi * 1174.7 * k * t) * a for k, a in ((1, .5), (1.5, .35), (2, .3), (3.01, .15))) * np.exp(-np.maximum(t - .12, 0) * 8) * (t > .12); thump = sweep(60 + 120 * np.exp(-t * 25)) * np.exp(-np.maximum(t - .1, 0) * 12) * (t > .1); return room(w + tone + ring * hard + thump * hard * .8, .35, .9, 7000)
def graze0(): return graze(101, 1.0)
def graze1(): return graze(102, .45)
def graze2(): return graze(103, .08)
def ting(): t = T(.6); return room(np.sin(2 * np.pi * 587.33 * t) * np.exp(-t * 9) + .5 * np.sin(2 * np.pi * 587.33 * 2.76 * t) * np.exp(-t * 18) + .3 * np.sin(2 * np.pi * 587.33 * 5.4 * t) * np.exp(-t * 30), .3, .8)
def hold(): t = T(.42); return filt(noise(len(t), 111), 600, 7000) * (t / .42) ** 2.5 * .8 + sweep(160 + 900 * (t / .42) ** 2) * (t / .42) ** 1.5 * .5
def release(): t = T(.7); return room(drive(sweep(44 + 190 * np.exp(-t * 26)) * np.exp(-t * 7), 2.2) + filt(noise(len(t), 112), 300, 5000) * np.exp(-t * 30) * .7, .3, .8)
def dry(): t = T(.5); return drive(np.sign(np.sin(2 * np.pi * 92 * t)) * np.exp(-t * 9) * .7 + filt(noise(len(t), 113), 200, 1500) * np.exp(-t * 20), 1.5)
def low(): t = T(.3); return np.sin(2 * np.pi * 740 * t) * np.exp(-t * 12) * .8 + np.sin(2 * np.pi * 740 * (t - .11)) * np.exp(-(t - .11) * 14) * (t > .11) * .8
def die(): t = T(2.6); return room(drive(sweep(30 + 260 * np.exp(-t * 7)) * np.exp(-t * 1.9) * 1.5 + filt(noise(len(t), 121), 80, 3500) * np.exp(-t * 4) * 1.5, 2) + sweep(900 * np.exp(-t * 2.2) + 40) * np.exp(-t * 2.4) * .3, .5, 2.0, 4000)
def tap(): t = T(.09); return filt(noise(len(t), 131), 900, 6000) * np.exp(-t * 90) + np.sin(2 * np.pi * 330 * t) * np.exp(-t * 60)
def go(): t = T(1.3); q = np.clip(t / .8, 0, 1); return room(filt(noise(len(t), 132), 300, 8000) * q ** 3 * (t < .8) + drive(sweep(40 + 200 * np.exp(-np.maximum(t - .8, 0) * 18)) * np.exp(-np.maximum(t - .8, 0) * 6) * (t > .8), 2) * 1.2, .4, 1.2)
def wide(): t = T(.35); return filt(noise(len(t), 133), 200, 1200) * np.exp(-((t - .12) / .07) ** 2)
def over():      # everything lets go at once, and an engine opens up
    t = T(4.3); q = np.clip(t / .35, 0, 1); f = 73.4 * (1 + 1.0 * np.clip(t / 3.6, 0, 1)); saw = sum(np.sin(2 * np.pi * np.cumsum(f * k) / SR) / k for k in range(1, 9)); hit = drive(sweep(30 + 240 * np.exp(-t * 9)) * np.exp(-t * 2.4), 3) * 1.3; lead = np.zeros(len(t))
    for i in range(27): a = int(i * .15 * SR); u = T(.22)[:len(lead) - a]; fr = 293.66 * 2 ** ((0, 7, 12, 15, 12, 19, 24)[i % 7] / 12); lead[a:a + len(u)] += np.tanh(2 * np.sin(2 * np.pi * fr * u)) * np.exp(-u * 11) * .34
    return room(drive(filt(saw * .5, None, 1600), 1.8) * .55 * q + hit + lead + filt(noise(len(t), 221), 1500, 9000) * .14 * (.5 + .5 * np.sin(2 * np.pi * 13.3 * t)), .3, 1.4, 7000) * np.clip((4.3 - t) / .35, 0, 1)
def smash(): t = T(1.5); return room(drive(sweep(40 + 200 * np.exp(-t * 20)) * np.exp(-t * 5), 3) * 1.2 + filt(noise(len(t), 231), 100, 5000) * np.exp(-t * 9) * 1.3 + filt(crackle(t, 232, 2600, 2.4), 400, 9000) * 10, .4, 1.2, 6000)
def full(): t = T(1.0); return room(sum(np.sin(2 * np.pi * 293.66 * 2 ** (k / 12) * t) * np.exp(-np.maximum(t - i * .09, 0) * 5) * (t > i * .09) for i, k in enumerate((12, 19, 24, 31))) * .4, .5, 1.4, 8000)
def ahead(): t = T(1.6); return room(np.tanh(2.5 * sweep(110 - 26 * np.clip(t / 1.2, 0, 1))) * np.exp(-((t - .45) / .42) ** 2) * .9 + filt(noise(len(t), 241), 80, 700) * np.exp(-t * 3) * .7, .5, 1.8, 2200)
def best():
    x = np.zeros(int(2.0 * SR))
    for i, s in enumerate((0, 7, 12, 15, 19, 24)): a = int(i * .075 * SR); q = T(1.4)[:len(x) - a]; f = 293.66 * 2 ** (s / 12); x[a:a + len(q)] += (np.sin(2 * np.pi * f * q) + .5 * np.sign(np.sin(2 * np.pi * f * q)) * .3) * np.exp(-q * 3.2)
    return room(filt(x, None, 6000), .5, 1.6)
def rewind():      # a loop: glass, breath and a rising beat, all backwards
    n = int(1.5 * SR); t = np.arange(n) / SR; x = np.zeros(n)
    for k in range(6): e = ((t * 4 + k / 6) % 1) ** 3; f = round(293.66 * (1 + k * .5) * 1.5) / 1.5; x += np.sin(2 * np.pi * f * t) * e * .22
    s = np.fft.rfft(noise(n, 141)); fr = np.fft.rfftfreq(n, 1 / SR); s *= (fr > 1200) * (fr < 7000); y = np.fft.irfft(s, n); y /= np.abs(y).max(); return x + y * ((t * 8) % 1) ** 2 * .5

# ------------------------------------------------------------------ music: 160 beats a minute, eight bars, four layers on top of each other
BPM = 160; BEAT = 60 / BPM; LEN = int(round(32 * BEAT * SR)); D = 36.708
def loop(parts):      # parts: (seconds, sound). What rings past the end comes in again at the start
    x = np.zeros(LEN)
    for at, s in parts:
        a = int(round(at * SR)); i = (a + np.arange(len(s))) % LEN; np.add.at(x, i, s)
    return x
CH = [0, 0, -4, -4, 3, 3, -2, 1]          # D D Bb Bb F F C Eb
def m0():
    parts = []
    for b in range(8):
        r = D * 2 ** (CH[b] / 12); t = T(BEAT * 4.6); e = att(t, .25) * np.clip((BEAT * 4.6 - t) / .5, 0, 1); x = np.zeros(len(t))
        for iv in (12, 19, 24, 27, 34): f = r * 2 ** (iv / 12); x += sum(((t * f * (1 + d)) % 1 - .5) for d in (-.004, 0, .005)) * .10
        parts.append((b * 4 * BEAT, filt(x, 120, 900 + 250 * (b % 4)) * e)); parts.append((b * 4 * BEAT, np.sin(2 * np.pi * r * 2 * t) * e * .30))
    for i in range(64): t = T(.12); parts.append((i * BEAT / 2, np.sin(2 * np.pi * 1174.66 * 2 ** ((0, 3, 7, 10, 7, 3)[i % 6] / 12) * t) * np.exp(-t * 40) * .05))
    return loop(parts)
def kick(): t = T(.34); return drive(sweep(46 + 240 * np.exp(-t * 38)) * np.exp(-t * 11), 2.2)
def snare(s=1): t = T(.30); return filt(noise(len(t), 150 + s), 900, 9000) * np.exp(-t * 19) * .8 + sweep(190 + 80 * np.exp(-t * 40)) * np.exp(-t * 22) * .8
def hat(d): t = T(.09); return filt(noise(len(t), 160), 6500, None) * np.exp(-t * d) * .35
def m1():
    parts = []; K = kick(); S = room(snare(), .25, .5); g = np.random.default_rng(9)
    for b in range(8):
        o = b * 4 * BEAT; parts += [(o, K), (o + 2.5 * BEAT, K * .9), (o + BEAT, S), (o + 3 * BEAT, S)]
        if b % 2: parts += [(o + 1.75 * BEAT, S * .28), (o + 2.25 * BEAT, S * .22)]
        if b % 4 == 3: parts += [(o + (3.25 + .25 * k) * BEAT, S * (.35 + .15 * k)) for k in range(3)]
        for i in range(16): parts.append((o + i * BEAT / 4 + (.006 if i % 2 else 0), hat(30 if i % 4 == 2 else 75) * (1.0 if i % 2 == 0 else .55) * (.8 + .4 * g.random())))
    return loop(parts)
def m2():       # a bass that growls between the drums
    parts = []; R = (0, 0, 0, 12, 0, 0, 10, 0); W = (0, 1.5, 2, 2.75, 3.5)
    for b in range(8):
        f = D * 2 ** (CH[b] / 12) * 2
        for j, w in enumerate(W): d = (1.4, .45, .7, .7, .5)[j] * BEAT; t = T(d); q = f * 2 ** (R[(b + j) % 8] / 12); x = sum(((t * q * (1 + k)) % 1 - .5) for k in (-.012, .0, .013)); wob = 500 + 1500 * (.5 + .5 * np.sin(2 * np.pi * (1 / BEAT) * (1 + b % 3) * t)); a = filt(x, 60, 420); c = filt(x, 300, 2600); parts.append(((b * 4 + w) * BEAT, drive(a + c * (wob / 2000), 2.2) * att(t, .006) * np.clip((d - t) / .03, 0, 1) * .55)); parts.append(((b * 4 + w) * BEAT, np.sin(2 * np.pi * q * t) * att(t, .006) * np.clip((d - t) / .03, 0, 1) * .5))
    return loop(parts)
def m3():       # the alarm that turns into a tune
    parts = []; N = (0, 7, 12, 15, 12, 7, 19, 15)
    for b in range(8):
        r = D * 8 * 2 ** (CH[b] / 12)
        for i in range(16):
            if (i * 5 + b) % 8 in (3, 6): continue
            t = T(.30); f = r * 2 ** (N[(i * 3 + b) % 8] / 12); x = np.sign(np.sin(2 * np.pi * f * t)) * .3 + ((t * f * 1.006) % 1 - .5) * .5; parts.append(((b * 4 + i / 4) * BEAT, filt(x, 250, 3800) * np.exp(-t * 13) * att(t, .003) * (1 if i % 4 == 0 else .7)))
    x = loop(parts); d = int(BEAT * .75 * SR); return x + np.roll(x, d) * .38 + np.roll(x, 2 * d) * .16

LOOPS = ('m0', 'm1', 'm2', 'm3', 'rewind')
NAMES = LOOPS + ('blow1', 'blow2', 'strike', 'glass', 'train', 'land', 'geyser', 'core', 'mega', 'teeth', 'fan', 'void', 'over', 'smash', 'full', 'ahead', 'graze0', 'graze1', 'graze2', 'ting', 'hold', 'release', 'dry', 'low', 'die', 'tap', 'go', 'best', 'wide')
STEP = [7,8,9,10,11,12,13,14,16,17,19,21,23,25,28,31,34,37,41,45,50,55,60,66,73,80,88,97,107,118,130,143,157,173,190,209,230,253,279,307,337,371,408,449,494,544,598,658,724,796,876,963,1060,1166,1282,1411,1552,1707,1878,2066,2272,2499,2749,3024,3327,3660,4026,4428,4871,5358,5894,6484,7132,7845,8630,9493,10442,11487,12635,13899,15289,16818,18500,20350,22385,24623,27086,29794,32767]
IDX = [-1, -1, -1, -1, 2, 4, 6, 8]
def adpcm(ch):
    p = 0; ix = 0; out = bytearray(len(ch))
    for i, s in enumerate(ch):
        st = STEP[ix]; d = s - p; c = 0
        if d < 0: c = 8; d = -d
        v = st >> 3
        if d >= st: c |= 4; d -= st; v += st
        if d >= st >> 1: c |= 2; d -= st >> 1; v += st >> 1
        if d >= st >> 2: c |= 1; v += st >> 2
        p = p - v if c & 8 else p + v; p = 32767 if p > 32767 else -32768 if p < -32768 else p; ix += IDX[c & 7]; ix = 0 if ix < 0 else 88 if ix > 88 else ix; out[i] = c
    return out
def job(a):
    name, out, wav = a; x = globals()[name](); x = np.tanh(x / (np.sqrt((x ** 2).mean()) * (3.2 if name in LOOPS else 5.0))); x = x / np.abs(x).max() * .88
    if name not in LOOPS: f = int(.03 * SR); x[-f:] *= np.linspace(1, 0, f); loud = np.nonzero(np.abs(x) > .002)[0]; x = x[:min(len(x), loud[-1] + 200)]; x[-150:] *= np.linspace(1, 0, 150); x[:24] *= np.linspace(0, 1, 24)
    pcm = (np.clip(x, -1, 1) * 32000).astype(int).tolist(); pcm += [0] * (len(pcm) % 2)
    with open(os.path.join(out, name + '.sra'), 'wb') as h: h.write(struct.pack('<4sIII', b'SRA1', 1, SR, len(pcm))); n = np.frombuffer(bytes(adpcm(pcm)), np.uint8); h.write((n[0::2] | (n[1::2] << 4)).tobytes())
    if wav:
        with wave.open(os.path.join(wav, name + '.wav'), 'wb') as w: w.setnchannels(1); w.setsampwidth(2); w.setframerate(SR); w.writeframes(np.array(pcm, np.int16).tobytes())
    return name, len(pcm) / SR, float(np.sqrt((x ** 2).mean()))
if __name__ == '__main__':
    out = sys.argv[1]; wav = sys.argv[2] if len(sys.argv) > 2 else None; os.makedirs(out, exist_ok=True)
    if wav: os.makedirs(wav, exist_ok=True)
    with Pool(4) as p:
        for r in p.imap_unordered(job, [(n, out, wav) for n in (sys.argv[3].split(',') if len(sys.argv) > 3 else NAMES)]): print('%-8s %.2fs rms %.3f' % r)
