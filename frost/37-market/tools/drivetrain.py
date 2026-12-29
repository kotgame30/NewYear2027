"""Recreate just the four original motor and horn effects with NumPy and soundfile.
The PCM comes from periodic signals and deterministic noise. No recording is imported.
Ogg page serials can vary. The game and the Java build use the shipped files directly.
"""
from pathlib import Path
import numpy as np
import soundfile as sf

root=Path(__file__).resolve().parents[1]/'resources/assets/frostmarket'
out=root/'sounds/drivetrain'
out.mkdir(parents=True,exist_ok=True)
rate=44100
span=4
n=rate*span
t=np.arange(n)/rate
hz=np.fft.rfftfreq(n,1/rate)
rng=np.random.default_rng(26)
def grain(lo,hi):
 noise=np.fft.rfft(rng.standard_normal(n))
 env=(1-np.exp(-(hz/lo)**4))*np.exp(-(hz/hi)**2)
 raw=np.fft.irfft(env*noise)
 return raw/raw.std()
def block(rps):
 # V8 firing pairs over two crankshaft revolutions; alternating muffled banks
 a=2*np.pi*t
 phase=rps*t/2+.011*np.sin(.75*a)+.0027*np.sin(2*a+.5)+.003*np.cos(1.25*a)
 pulse=np.zeros(n)
 for i,(level,timing) in enumerate(zip([1,.76,1.1,.61,.92,.52,.86,.54],[0,.02,-.04,.025,0,-.015,.026,.008])):
  lift=np.mod(phase*8-i-timing,8)
  pulse+=level*(np.exp(-lift*5)-np.exp(-lift*40))*(1+.024*np.sin(.5*a+i))
 pulse-=pulse.mean()
 source=np.fft.rfft(pulse)
 resonance=sum(amp/(1+((hz-freq)/wide)**2) for amp,freq,wide in [(1.2,63,29),(.75,112,29),(.63,166,35),(.55,231,45),(.32,370,60),(.3,610,91),(.2,1060,147)])
 bass=np.fft.irfft(source*resonance*(1-np.exp(-(hz/28)**3)))
 rumble=.19*grain(38,149)+.073*grain(122,631)+.02*grain(530,2315)
 return np.tanh(bass/bass.std()*.82+rumble*(1+.47*pulse))
def write(name,x):
 x=x-x.mean()
 sf.write(out/(name+'.ogg'),x/(abs(x).max()+.00001)*.69,rate,format='OGG',subtype='VORBIS')
write('idle',block(12.5))
write('load',block(26))
snow=grain(144,460)+.73*grain(390,3380)+.16*grain(1700,7400)
write('track',np.tanh(.37*snow*(1+.27*grain(3,18)+.16*grain(10,36))))

t=np.arange(25400)/44100
rng=np.random.default_rng(625)
x=0
for f0,dur,lag in [(402,.294,.009),(497,.278,.016)]:
 u=np.maximum(t-lag,0)
 phi=2*np.pi*f0*(u-.0012*(1-np.exp(-u/.011))-.047*np.maximum(u-dur,0))
 envelope=(1-np.exp(-u/.006))*np.exp(-np.maximum(u-dur,0)/.023)
 source=np.sin(phi)+.39*np.sin(2*phi+.3)+.49*np.sin(3*phi)+.22*np.sin(4*phi+.9)+.15*np.sin(5*phi+.4)
 x+=np.tanh(source*.84)*envelope
x+=rng.normal(0,.044,len(t))*(np.exp(-t*150)+np.exp(-abs(t-.301)*170))
x+=.14*np.roll(x,1356)+.06*np.roll(x,3409)
sf.write(root/'sounds/drivetrain/horn.ogg',x*.51/max(abs(x)),44100)
