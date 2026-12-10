import numpy as np
from PIL import Image
W1,H,G=1080,2340,90
W=3*W1+2*G
x=np.arange(W)[None,:].astype(float); y=np.arange(H)[:,None].astype(float)
stops=[(0.0,(255,138,40)),(0.22,(255,160,70)),(0.33,(255,205,160)),(0.39,(160,205,255)),(0.5,(45,125,255)),(0.78,(40,200,120)),(1.0,(30,185,105))]
t=(x/(W-1))[0]
col=np.zeros((W,3))
for i in range(len(stops)-1):
    a,ca=stops[i];b,cb=stops[i+1]
    m=(t>=a)&(t<=b); u=((t[m]-a)/(b-a)); u=u*u*(3-2*u)
    col[m]=np.array(ca)*(1-u[:,None])+np.array(cb)*u[:,None]
img=np.repeat(col[None,:,:],H,axis=0)
# light vertical glow
v=(y/H)
img=img*(0.82+0.18*np.cos(np.pi*(v-0.35))[...,None]**2)+255*0.10*(1-v)[...,None]
img=np.broadcast_to(img,(H,W,3)).copy()
rng=np.random.default_rng(7)
for k in range(9):
    base=H*(0.12+0.09*k)
    A=110+60*rng.random(); lam=W*(0.55+0.5*rng.random()); ph=rng.random()*6.28
    yc=base+A*np.sin(2*np.pi*x/lam+ph)+40*np.sin(2*np.pi*x/(lam*0.37)+ph*1.7)
    width=14+30*rng.random()
    d=np.abs(y-yc)
    band=np.exp(-(d/width)**2)
    glow=np.exp(-(d/(width*5))**2)*0.35
    a=(0.55*band+glow*0.5)[...,None]
    tint=np.array([255,255,255]) if k%3 else np.array([225,240,255])
    img=img*(1-a)+tint*a
# fine sparkle dots
img=np.clip(img,0,255).astype(np.uint8)
full=Image.fromarray(img)
full.save('/home/claude/2026-12-09-blue-phonewall/phonewall-v1-panorama.png',optimize=True)
for i,name in enumerate(['orange','blue','green']):
    x0=i*(W1+G)
    full.crop((x0,0,x0+W1,H)).save(f'/home/claude/2026-12-09-blue-phonewall/phonewall-v1-{name}.png',optimize=True)
