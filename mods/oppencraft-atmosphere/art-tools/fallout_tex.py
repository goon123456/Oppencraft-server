from PIL import Image
import numpy as np
from scipy import ndimage
src='/root/work/atmo/src/main/resources/assets/oppencraft_atmosphere/textures/environment/ash.png'
a=np.array(Image.open(src)).astype(np.float32)
lum=a[...,:3].mean(-1)/146.0
lab,n=ndimage.label(a[...,3]>0)
rng=np.random.default_rng(7)
cols=np.array([[150,178,58],[196,192,72],[120,150,48],[175,200,80]],np.float32)
pick=cols[rng.integers(0,4,n+1)]
out=np.zeros_like(a)
c=pick[lab]*np.clip(lum,0.6,1.2)[...,None]
out[...,:3]=np.clip(c,0,255)
out[...,3]=a[...,3]
Image.fromarray(out.astype(np.uint8)).save('/root/work/atmo/src/main/resources/assets/oppencraft_atmosphere/textures/environment/fallout.png')
print(n)
