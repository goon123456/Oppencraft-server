import numpy as np, subprocess, sys, os
OUT = sys.argv[1]; os.makedirs(OUT, exist_ok=True)
SR = 44100
def write(name, x):
    x = x / (np.max(np.abs(x)) + 1e-9) * 0.9
    raw = (x * 32767).astype('<i2').tobytes()
    p = subprocess.run(['ffmpeg', '-y', '-loglevel', 'error', '-f', 's16le', '-ar', str(SR), '-ac', '1', '-i', '-', '-c:a', 'libvorbis', '-q:a', '5', os.path.join(OUT, name + '.ogg')], input=raw)
    assert p.returncode == 0
rng = np.random.default_rng(7)
def lowpass(x, a):
    y = np.zeros_like(x); acc = 0.0
    for i in range(len(x)):  # simple one-pole; fine for a few seconds
        acc += a * (x[i] - acc); y[i] = acc
    return y
def lp_fft(x, cutoff):
    X = np.fft.rfft(x); f = np.fft.rfftfreq(len(x), 1 / SR)
    X *= 1 / (1 + (f / cutoff) ** 4)
    return np.fft.irfft(X, len(x))
# --- turboprop drone: 6 s seamless loop (all partials are multiples of 1/6 Hz)
T = 6.0; t = np.arange(int(SR * T)) / SR
x = np.zeros_like(t)
for k, base in enumerate([68.0, 68.5, 67.5, 69.0]):  # 4 engines, slightly out of tune -> beating
    for h, amp in ((1, 1.0), (2, 0.55), (3, 0.35), (4, 0.22), (6, 0.12), (8, 0.06)):
        x += amp * np.sin(2 * np.pi * base * h * t + k)
# turbine whine
x += 0.05 * np.sin(2 * np.pi * 1180 * t) + 0.03 * np.sin(2 * np.pi * 1770.5 * t)
# broadband rumble (circular so it loops)
n = lp_fft(rng.normal(size=len(t)), 300); x += 2.2 * n / np.std(n) * 0.25
x *= 1 + 0.15 * np.sin(2 * np.pi * (1 / 3) * t)
write('plane_engine', lp_fft(x, 2500))
# --- flare burn: crackling hiss, 3 s loop
T = 3.0; t = np.arange(int(SR * T)) / SR
n = rng.normal(size=len(t)); hiss = lp_fft(n, 5000) - lp_fft(n, 600)
crack = np.zeros_like(t); idx = rng.integers(0, len(t), 160); crack[idx] = rng.normal(size=160) * 6
crack = lp_fft(crack, 3000)
write('flare_burn', hiss / np.std(hiss) * 0.4 + crack)
# --- crate beep: short electronic chirp
T = 0.18; t = np.arange(int(SR * T)) / SR
env = np.minimum(1, t / 0.005) * np.exp(-t / 0.06)
write('crate_beep', env * (np.sign(np.sin(2 * np.pi * 1850 * t)) * 0.4 + np.sin(2 * np.pi * 3700 * t) * 0.3))
print('ok')
