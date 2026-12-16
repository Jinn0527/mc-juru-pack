from pathlib import Path
import numpy as np
from PIL import Image
root=Path(__file__).resolve().parents[1]/Path('resources/assets/juru_luna/textures/space')
root.mkdir(parents=True,exist_ok=True)
N=1024
rng=np.random.default_rng(3516)
noise=rng.uniform(-1,1,(64,64,64)).astype('f')
def field(p,f):
 xyz=[]
 for v in p:
  t=v*f
  i=np.floor(t).astype('i')
  t=t-i.astype('f')
  xyz.append((i%64,(i+1)%64,t*t*(3-2*t)))
 (x,X,a),(y,Y,b),(z,Z,c)=xyz
 def layer(k):return ((1-a)*noise[x,y,k]+a*noise[X,y,k])*(1-b)+((1-a)*noise[x,Y,k]+a*noise[X,Y,k])*b
 return layer(z)*(1-c)+layer(Z)*c
def unit(a):return a/np.linalg.norm(a)
def dot(p,v):return sum(a*b for a,b in zip(p,v))
def add(img,w,c):img+=w[:,:,None]*np.array(c,dtype='f')
v,u=np.mgrid[0:N,0:N].astype('f')
u=(u+.5)*2/N-1;v=(v+.5)*2/N-1;o=np.ones_like(u)
for i,vec in enumerate([(o,v,u),(-o,v,u),(u,o,v),(u,-o,v),(u,v,o),(u,v,-o)]):
 p=[a/np.sqrt(1+u*u+v*v)for a in vec]
 x,y,z=p
 img=np.zeros((N,N,3),dtype='f')+[5,8,23]
 f=sum(field(p,3*2**j)*.57**j for j in range(7))
 l=y*.75+x*.48+z*.21+.23*f
 add(img,np.exp(-4*abs(l))*(.65+.35*f),(24,25,66))
 add(img,np.exp(-9*abs(l-.15))*(.6+.44*f)**2,(78,32,94))
 add(img,np.exp(-14*abs(l+.07))*(.75-.4*f)**2,(8,62,105))
 for count,size in [(2450,1),(90,2)]:
  for j in range(count):
   a,b=rng.integers(5,N-5,2)
   if rng.random()>(1+u[a,b]**2+v[a,b]**2)**-1.5:continue
   tint=np.array([[184,221,255],[255,234,191],[229,238,255]])[j%3]
   img[a:a+size,b:b+size]+=tint*rng.uniform(.24,.69)
 Image.fromarray(img.clip(0,255).astype('uint8')).save(root/f'{i}.png')
 print(i,flush=True)

# Wrap longitude seamlessly. Lighting stays fixed as the surface rotates.
lat,lon=np.mgrid[0:256,0:512]
lat=((lat+.5)/256-.5)*np.pi
lon=(lon+.5)/512*2*np.pi
t=np.sin(lat)
p=[np.cos(lat)*np.sin(lon),t,np.cos(lat)*np.cos(lon)]
for i,(lo,hi) in enumerate([((128,54,41),(255,191,121)),((21,64,171),(115,237,232)),
                            ((79,35,110),(210,127,248)),((58,88,117),(201,224,236)),
                            ((35,102,108),(127,241,182))]):
 f=sum(field(p,j)*amp for j,amp in [(5,.6),(12,.26),(30,.14)])
 w=(np.sin(t*25+f*2)*.29+np.cos(t*64+f*4)*.11+.48+f*.3) if i==0 else np.clip(.23+f*1.7+.36*np.sin(9*t),0,1)
 col=np.array(lo)+(np.array(hi)-lo)*(np.round(w*7)/7)[:,:,None]
 tex=Image.fromarray(col.clip(0,255).astype('uint8'))
 wrap=Image.new('RGB',(1024,256))
 wrap.paste(tex);wrap.paste(tex,(512,0))
 wrap.save(root/f'world{i}.png')
y,x=np.mgrid[-128:128,-512:512]/240
q=np.hypot(x,y*4.4)
m=(q>1.24)&(q<2.09)&((y<0)|(np.hypot(x,y)>1))&((q<1.75)|(q>1.81))
rgb=(.65+.13*np.cos(q*145)+.18*np.cos(q*30))[:,:,None]*np.array([216,176,138])
Image.fromarray(np.dstack([rgb,255*m]).astype('uint8')).save(root/'rings.png')
