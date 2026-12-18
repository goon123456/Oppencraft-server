import numpy as np, subprocess, wave
SR=44100
def save(name, x):
    x=x/np.max(np.abs(x))*0.9
    w=wave.open(f'/tmp/{name}.wav','wb'); w.setnchannels(1); w.setsampwidth(2); w.setframerate(SR)
    w.writeframes((x*32767).astype(np.int16).tobytes()); w.close()
    out=f'/root/work/atmo/src/main/resources/assets/oppencraft_atmosphere/sounds/{name}.ogg'
    subprocess.run(['ffmpeg','-y','-loglevel','error','-i',f'/tmp/{name}.wav','-c:a','libvorbis','-q:a','4',out],check=True)
import os; os.makedirs('/root/work/atmo/src/main/resources/assets/oppencraft_atmosphere/sounds',exist_ok=True)
rng=np.random.default_rng(1)
T=30; t=np.arange(T*SR)/SR
keys=[(0,70),(6,440),(11,450),(15,270),(20,445),(24,440),(30,55)]
kt=[k[0] for k in keys]; kf=[k[1] for k in keys]
f=np.interp(t,kt,kf)
k=int(0.6*SR); f=np.convolve(np.pad(f,(k,k),mode='edge'),np.ones(k)/k,mode='same')[k:-k]
f*=1+0.006*np.sin(2*np.pi*0.7*t)
ph=2*np.pi*np.cumsum(f)/SR
x=np.zeros_like(t)
for h,amp in [(1,1),(2,.45),(3,.30),(4,.12),(5,.08),(6,.04)]:
    x+=amp*np.sin(h*ph)
x=np.tanh(1.6*x)
x+=0.03*rng.standard_normal(len(t))
env=np.clip(t/2.0,0,1)*np.clip((T-t)/5.0,0,1)
env*=0.35+0.65*np.clip((f-60)/380,0,1)
x*=env
from numpy.fft import rfft, irfft
X=rfft(x); fr=np.fft.rfftfreq(len(x),1/SR); X*=1/(1+(fr/3500)**2); x=irfft(X,len(x))
y=x.copy()
for d,g in [(0.23,.35),(0.51,.22),(0.87,.12),(1.3,.06)]:
    n=int(d*SR); y[n:]+=g*x[:-n]
save('air_raid_siren',y)
T=12; n=T*SR
w=rng.standard_normal(n+SR)
b=np.cumsum(w); b-=np.convolve(b,np.ones(4000)/4000,mode='same')
X=rfft(b); fr=np.fft.rfftfreq(len(b),1/SR); X*=1/(1+(fr/180)**4); b=irfft(X,len(b))
hiss=rng.standard_normal(n+SR); H=rfft(hiss); H*=np.exp(-((fr-900)/700)**2); hiss=irfft(H,len(hiss))
b=b/np.std(b)+0.25*hiss/np.std(hiss)
tt=np.arange(n+SR)/SR
b*=0.75+0.25*np.sin(2*np.pi*tt/6)
xf=SR; out=b[:n].copy(); fade=np.linspace(0,1,xf)
out[:xf]=b[:xf]*fade+b[n:n+xf]*(1-fade)
save('fallout_rumble',out)
