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
 # Continuous 3-D noise across cube edges. Dust absorbs starlight in the ridge.
 f=sum(field(p,3*2**j)*.61**j for j in range(8))
 g=sum(field([z,y,x],5*2**j)*.58**j for j in range(7))
 l=y*.74+x*.32+z*.12+.19*f
 density=np.exp(-4.4*abs(l))*(.68+.52*g)
 add(img,density,(30,46,103))
 add(img,np.exp(-8*abs(l+.07))*(.71-.58*f)**2,(19,69,116))
 red=np.exp(-6*abs(l-.18))*(.88+.65*f)**2*(.7+.55*np.sin(6*x+z))
 add(img,red,(145,45,58))
 edge=l-.135+.13*g
 add(img,np.exp(-48*abs(edge))*red,(109,61,33))
 dust=np.clip(1.35-14*abs(edge+.058)+.65*f,0,1)*np.clip(red*2,0,1)
 img*=1-.88*dust[:,:,None]
 def plane(center,tilt):
  d=unit(np.array(center))
  east=unit(np.cross([0,1,0],d));north=np.cross(d,east)
  a=dot(p,east);b=dot(p,north)
  return (a*np.cos(tilt)+b*np.sin(tilt),b*np.cos(tilt)-a*np.sin(tilt),dot(p,d)>.0)
 for center,tilt,size in [((-.34,.255,1),-.43,.31),((-.57,.52,-1),.56,.17),((1,.46,-.41),.2,.18)]:
  a,b,front=plane(center,tilt)
  r=np.hypot(a,b*2.8)/size
  arm=np.cos(2*np.arctan2(2.8*b,a)+9*np.log(.11+r)+f*.8)
  add(img,front*np.exp(-3*r)*(1.1+arm*.91)*(1+.55*g),(108,166,252))
  add(img,front*np.exp(-10*r),(425,309,188))
 for count,size in [(3300,1),(145,2),(18,3)]:
  for j in range(count):
   a,b=rng.integers(10,N-10,2)
   if rng.random()>(1+u[a,b]**2+v[a,b]**2)**-1.5:continue
   tint=np.array([[184,221,255],[255,234,191],[229,238,255]])[j%3]
   img[a:a+size,b:b+size]+=tint*rng.uniform(.35,.99)
   if size==3:
    yy,xx=np.mgrid[-8:9,-8:9]
    add(img[a-7:a+10,b-7:b+10],np.exp(-.45*np.hypot(xx,yy)),tint)
 # Lensed disk, upper and lower arcs and a central shadow.
 if i==2:
  a,b,front=plane((-.54,1,.54),.16)
  a=a/.096;b=b/.096
  r=np.hypot(a,b)
  ring=np.exp(-9*abs(r-1))*(.8+.25*np.cos(r*97+g*5))
  img*=np.clip((r-.96)*5,0,1)[:,:,None]
  add(img,ring*(1+.38*b),(295,91,29))
  k=np.hypot(a,(b+.095)*7)
  disk=np.exp(-abs(k-1.12)*1.27)*(.8+.18*np.sin(k*81+g*10))
  disk*=np.where((r<1)&(b>-.045),.02,1)*np.clip(1-.38*a,.3,1.7)
  add(img,disk,(510,203,58))
  add(img,np.exp(-22*abs(b+.1))*np.exp(-abs(a)*.6),(245,232,195))
 Image.fromarray(img.clip(0,255).astype('uint8')).save(root/f'{i}.png')
 print(i,flush=True)
# Equirectangular surfaces, wrapped twice for seamless axial rotation.
import json
from PIL import ImageDraw
# Public domain Natural Earth 1:110m land, naturalearthdata.com
rng=np.random.default_rng(903)
coast=Image.new('L',(512,256))
brush=ImageDraw.Draw(coast)
for item in json.loads(Path(__file__).with_name('land.geojson').read_text(encoding='utf8'))['features']:
 for k,loop in enumerate(item['geometry']['coordinates']):
  brush.polygon([((180-x)*512/360,(90+y)*256/180) for x,y in loop],fill=255 if k==0 else 0)
lat,lon=np.mgrid[0:256,0:512]
lat=((lat+.5)/256-.5)*np.pi
lon=((lon+.5)/512-.5)*2*np.pi
t=np.sin(lat)
p=[np.cos(lat)*np.sin(lon),t,np.cos(lat)*np.cos(lon)]
f=sum(field(p,j)*amp for j,amp in [(5,.57),(12,.24),(30,.13),(63,.09),(126,.07)])
g=sum(field(p,j)*amp for j,amp in [(7,.58),(23,.27),(50,.16),(85,.11)])
def mix(lo,hi,w):
 return np.array(lo)+(np.array(hi)-np.array(lo))*np.clip(w,0,1)[:,:,None]
for i in range(10):
 if i in (1,9):
  col=mix([46,38,34] if i==1 else [48,52,62],[207,199,181] if i==1 else [227,228,221],.57+.91*f+.28*g)
  for j in range(170):
   v=unit(rng.normal(size=3))
   r=np.sqrt(np.maximum(0,2-2*dot(p,v)))/rng.uniform(.016,.083)
   col*= (1+.24*np.exp(-90*(r-1)**2)-.24*np.exp(-3*r*r))[:,:,None]
 elif i==0:
  col=mix([237,63,4],[255,237,123],.64+g+.18*field(p,110))
 elif i==3:
  col=mix([8,33,109],[34,162,206],.35+.72*f)
  land=mix([30,99,62],[214,176,105],.45+g+.35*np.cos(13*t))
  col=np.where((np.asarray(coast)>0)[:,:,None],land,col)
  col=mix(col,[248,253,255],np.maximum((abs(t)-.9+.055*g)*20,(field(p,14)+.6*f+.15*np.sin(27*t+5*g)-.14)*1.5))
 elif i==4:
  col=mix([112,40,24],[247,151,87],.58+f+.26*g)
  col[abs(t)>.979]=[249,212,181]
 else:
  lo,hi,freq={2:([170,87,26],[255,235,156],14),5:([137,66,43],[255,239,205],27),6:([159,115,73],[255,237,181],31),7:([76,184,191],[188,242,235],18),8:([20,42,144],[78,162,255],17)}[i]
  q=t+.038*f+.015*g
  w=.55+.22*np.sin(q*freq)+.12*np.cos(q*55)+.12*np.cos(q*106)+.21*f+.13*g
  if i==5:
   r=np.hypot((lon-.21)*.49,t+.36)+.025*g
   w+=.23*np.sin(15*t)+.13*np.cos(100*r)*np.exp(-5*r)
  col=mix(lo,hi,w)
  if i==5:col=mix(col,[184,69,32],(.153-r)*38)
  if i==8:col=mix(col,[211,245,254],(g-.39)*2.3)
 tex=Image.fromarray(col.clip(0,255).astype('uint8'))
 wrap=Image.new('RGB',(1024,256))
 wrap.paste(tex);wrap.paste(tex,(512,0))
 wrap.save(root/f'world{i}.png')
y,x=np.mgrid[-128:128,-512:512]/240
q=np.hypot(x,y*4.4)
m=(q>1.24)&(q<2.09)&((y<0)|(np.hypot(x,y)>1))&((q<1.75)|(q>1.81))
rgb=(.65+.13*np.cos(q*145)+.18*np.cos(q*30))[:,:,None]*np.array([216,176,138])
Image.fromarray(np.dstack([rgb,255*m]).astype('uint8')).save(root/'rings.png')
