import numpy as np, json, os
from PIL import Image
R='/root/work/atmo/src/main/resources/assets/oppencraft_atmosphere/'
for d in ['textures/block','models/block','models/item','blockstates','lang']: os.makedirs(R+d,exist_ok=True)
rng=np.random.default_rng(3)
S=64
def noise(s,scale):
    n=rng.standard_normal((s//scale+2,s//scale+2))
    im=Image.fromarray(((n-n.min())/(n.max()-n.min())*255).astype(np.uint8)).resize((s+scale*2,s+scale*2),Image.BICUBIC)
    return np.array(im,np.float32)[scale:scale+s,scale:scale+s]/255
def fbm(s): return 0.5*noise(s,16)+0.3*noise(s,6)+0.2*noise(s,2)
def paint(base, rust=0.25, grime=0.3):
    img=np.ones((S,S,3),np.float32)*np.array(base,np.float32)
    n=fbm(S); img*= (0.82+0.3*n)[...,None]
    r=noise(S,8); streak=np.zeros((S,S),np.float32)
    for x in rng.integers(0,S,7):
        y0=rng.integers(0,S//2); L=rng.integers(10,40); w=rng.integers(1,3)
        streak[y0:y0+L, x:x+w]=np.linspace(1,0,min(L,S-y0))[:,None]
    rustmask=np.clip((r-0.62)*3,0,1)*rust + streak*rust*1.6
    rustc=np.array([120,62,30],np.float32)*(0.7+0.5*noise(S,3))[...,None]
    img=img*(1-np.clip(rustmask,0,1)[...,None])+rustc*np.clip(rustmask,0,1)[...,None]
    g=np.linspace(0,1,S)[:,None]*grime*noise(S,4)
    img*= (1-0.35*g)[...,None]
    return img
def save(name,img,a=None):
    img=np.clip(img,0,255).astype(np.uint8)
    if a is not None: img=np.dstack([img,a])
    Image.fromarray(img).save(R+f'textures/block/{name}.png')
olive=[132,140,112]
body=paint(olive)
for y in [3,60]:
    body[y]*=0.55; body[y+1]*=1.15
for x in range(4,S,10):
    for y in [7,56]:
        body[y-1:y+2,x-1:x+2]*=1.25; body[y+1,x-1:x+2]*=0.6
body[26:31]=body[26:31]*0.5+np.array([140,40,30])*0.5*(0.8+0.3*noise(S,4)[26:31,:,None])
save('siren_body',body)
gr=paint([120,128,102],rust=0.35)
for x in range(0,S,8):
    gr[6:58,x+1:x+6]=gr[6:58,x+1:x+6]*0.12+np.array([18,18,16])
    gr[6:58,x+1]*=0.5; gr[6:58,x+6:x+7]*=1.3
    gr[6:9,x+1:x+6]*=2.2
gr[0:5]*=0.9; gr[58:]*=0.9; gr[5]*=0.6; gr[58]*=1.2
save('siren_grille',gr)
cap=paint([140,146,118],rust=0.2,grime=0.1)
yy,xx=np.mgrid[0:S,0:S]; rr=np.hypot(xx-S/2+0.5,yy-S/2+0.5)
cap*= (1.15-0.35*(rr/(S/2)).clip(0,1))[...,None]
for ang in np.linspace(0,2*np.pi,12,endpoint=False):
    px=int(S/2+np.cos(ang)*26); py=int(S/2+np.sin(ang)*26)
    cap[py-1:py+2,px-1:px+2]*=1.3
save('siren_cap',cap)
mount=paint([62,64,60],rust=0.45,grime=0.4)
for x in [8,S-10]:
    for y in [8,S-10]:
        mount[y-2:y+2,x-2:x+2]=mount[y-2:y+2,x-2:x+2]*0.5+70
save('siren_mount',mount)
box=paint([88,94,76],rust=0.3)
box[4:60,4]*=0.6; box[4:60,59]*=1.2; box[4,4:60]*=0.6; box[59,4:60]*=1.2
for y in range(14,30):
    for x in range(18,46):
        box[y,x]=[200,170,40] if ((x+y)//4)%2==0 else [30,28,24]
box[14:30,18:46]*= (0.7+0.4*noise(S,3)[14:30,18:46,None])
save('siren_box',box)

face=paint([126,134,106],rust=0.3,grime=0.1)
yy,xx=np.mgrid[0:S,0:S]; cx=cy=S/2-0.5; rr=np.hypot(xx-cx,yy-cy); th=np.arctan2(yy-cy,xx-cx)
slot=(np.cos(th*10)>0.25)&(rr>9)&(rr<27)
face[slot]=face[slot]*0.15+np.array([14,14,12])
face[(rr<9)]*=0.8
face[(rr>27)&(rr<29)]*=0.55
face[(rr>=29)]*=1.1
hub=(rr<5); face[hub]=face[hub]*0.6+np.array([60,62,55])*0.4
save('siren_face',face)
def el(f,t,tex,rot=False,uvside=None,axis='y',origin=(8,8,8)):
    e={"from":f,"to":t,"faces":{}}
    for face in ["north","south","east","west","up","down"]:
        tx=tex
        if isinstance(tex,dict): tx=tex.get(face,tex['side'])
        e["faces"][face]={"texture":"#"+tx}
    if rot: e["rotation"]={"origin":list(origin),"axis":axis,"angle":45}
    return e
els=[]
els.append(el([4,0,4],[12,1.5,12],"mount"))
els.append(el([6.5,1.5,6.5],[9.5,4,9.5],"mount"))
O=(8,10,8)
for r in (False,True):
    els.append(el([3.5,5.5,1.5],[12.5,14.5,14.5],{"side":"body","north":"cap","south":"cap"},r,axis='z',origin=O))
    els.append(el([1.5,3.5,-4],[14.5,16.5,1.5],{"side":"grille","north":"face","south":"mount"},r,axis='z',origin=O))
    els.append(el([1.5,3.5,14.5],[14.5,16.5,20],{"side":"grille","south":"face","north":"mount"},r,axis='z',origin=O))
els.append(el([7,14.5,4],[9,16,12],"mount"))
els.append(el([5.5,4,5],[10.5,5.5,11],"mount"))
for e in els:
    y0,y1=e["from"][1],e["to"][1]
    for face,fd in e["faces"].items():
        if face in ("up","down"):
            fd["uv"]=[max(0,e["from"][0]),max(0,e["from"][2]),min(16,e["to"][0]),min(16,e["to"][2])]
        else:
            a,b=(e["from"][0],e["to"][0]) if face in("north","south") else (e["from"][2],e["to"][2])
            if fd["texture"]=="#face": fd["uv"]=[0,0,16,16]; continue
            fd["uv"]=[max(0,a),max(0,16-y1),min(16,b),min(16,16-y0)]
model={"parent":"block/block","ambientocclusion":False,
       "textures":{"particle":"oppencraft_atmosphere:block/siren_body","body":"oppencraft_atmosphere:block/siren_body",
                   "grille":"oppencraft_atmosphere:block/siren_grille","cap":"oppencraft_atmosphere:block/siren_cap",
                   "mount":"oppencraft_atmosphere:block/siren_mount","box":"oppencraft_atmosphere:block/siren_box","face":"oppencraft_atmosphere:block/siren_face"},
       "elements":els,
       "display":{"gui":{"rotation":[30,225,0],"translation":[0,-1,0],"scale":[0.55,0.55,0.55]},
                  "ground":{"rotation":[0,0,0],"translation":[0,3,0],"scale":[0.4,0.4,0.4]},
                  "thirdperson_righthand":{"rotation":[75,45,0],"translation":[0,2.5,0],"scale":[0.375,0.375,0.375]},
                  "firstperson_righthand":{"rotation":[0,45,0],"translation":[0,0,0],"scale":[0.4,0.4,0.4]}}}
json.dump(model,open(R+'models/block/air_raid_siren.json','w'),indent=1)
json.dump({"parent":"oppencraft_atmosphere:block/air_raid_siren"},open(R+'models/item/air_raid_siren.json','w'))
vs={f"facing={d}":{"model":"oppencraft_atmosphere:block/air_raid_siren","y":y} for d,y in [("north",180),("east",270),("south",0),("west",90)]}
for k in vs:
    if vs[k]["y"]==0: del vs[k]["y"]
json.dump({"variants":vs},open(R+'blockstates/air_raid_siren.json','w'),indent=1)
json.dump({"block.oppencraft_atmosphere.air_raid_siren":"Air Raid Siren",
           "subtitles.oppencraft_atmosphere.air_raid_siren":"Air raid siren wails",
           "subtitles.oppencraft_atmosphere.fallout_rumble":"Fallout storm rumbles"},open(R+'lang/en_us.json','w'),indent=1)
json.dump({"air_raid_siren":{"subtitle":"subtitles.oppencraft_atmosphere.air_raid_siren","sounds":[{"name":"oppencraft_atmosphere:air_raid_siren","stream":True}]},
           "fallout_rumble":{"subtitle":"subtitles.oppencraft_atmosphere.fallout_rumble","sounds":[{"name":"oppencraft_atmosphere:fallout_rumble","stream":True}]}},
          open(R+'sounds.json','w'),indent=1)
