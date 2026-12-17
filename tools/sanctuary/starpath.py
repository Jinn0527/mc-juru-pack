"""Generate a seamless celestial sphere for the Starpath sand ceremony."""
from pathlib import Path
import numpy as np
from PIL import Image
rng=np.random.default_rng(2027)
w,h=4096,2048
sky=np.zeros((h,w,3),np.float32)
a=np.arange(w,dtype=np.float32)*2*np.pi/w
grid=rng.random((64,64,64),dtype=np.float32)
def noise(x,y,z):
    coords=[]
    for q in (x,y,z):
        k=np.floor(q).astype(np.int32)
        f=q-k
        f=f*f*(3-2*f)
        coords.append([(k%64,1-f),((k+1)%64,f)])
    return sum(grid[i,j,k]*u*v*t for i,u in coords[0] for j,v in coords[1] for k,t in coords[2])
for r in range(0,h,64):
    b=((np.arange(r,r+64,dtype=np.float32)[:,None]+.5)/h-.5)*np.pi
    x,y,z=np.cos(b)*np.sin(a),np.sin(b),np.cos(b)*np.cos(a)
    n=sum((noise(x*2**i,y*2**i,z*2**i)-.5)*.57**(i-2) for i in range(2,11))
    d=y-.45*x+.26*z+.29*n
    mist=np.exp(-4*d*d)*(n+.55)**2
    dust=np.exp(-22*d*d)*np.maximum(0,.55+n)**2
    sky[r:r+64]=[4,6,18]+mist[...,None]*[29,22,54]+dust[...,None]*[54,33,9]+np.maximum(0,-n[...,None])*[8,11,26]
def glow(x,y,s,c,gem=False):
    r=int(s*(12 if gem else 3))+1
    xx=np.arange(-r,r+1); yy=xx[:,None]
    d=xx*xx+yy*yy
    k=np.exp(-d/s**2)
    if gem:
        k+=.35*np.exp(-d/(s*4)**2)+.95*np.exp(-np.minimum(abs(xx),abs(yy))*2/s-d/(s*6)**2)
    if r<=y<h-r: sky[y-r:y+r+1,(x+xx)%w]+=k[...,None]*c
for _ in range(15500):
    x=int(rng.random()*w); y=int(h*np.arccos(rng.uniform(-1,1))/np.pi)
    p=rng.random()**4
    glow(x,y,.55+p*.72,np.array(([255,207,136],[177,205,255],[255,248,215])[_%3])*(.18+.72*p))
# Hand-drawn motifs in a local tangent plane: hourglass, crown, swan, kite and arc.
shapes=[
[(-68,-82),(68,-82),(32,-34),(0,0),(-48,40),(-68,82),(68,82),(49,38),(0,0),(-40,-38),(-68,-82)],
[(-120,-45),(-85,39),(70,57),(119,-33),(37,5),(5,-70),(-47,-16),(-120,-45)],
[(-132,25),(-67,-19),(0,0),(64,-44),(136,-37),(64,-44),(0,0),(-23,-66),(0,0),(35,95)],
[(-76,0),(0,-74),(49,-3),(-24,69),(-76,0),(-24,69),(18,104),(100,120)],
[(-145,58),(-102,-11),(-32,-29),(22,-73),(103,-48),(145,17),(83,27),(22,-73)]]
# The original 24 figures keep their vertices, order and glow. Add one upright hourglass
# at 64.5 degrees above the crown and swan, projected from a tangent plane.
for i in range(25):
    if i<24:
        x0=238+i%8*512+(i//8%2)*170
        y0=(492,985,1545)[i//8]+rng.integers(-130,130)
        theta=rng.uniform(-.65,.65)
        c,s=np.cos(theta),np.sin(theta)
        points=[(int(x0+(x*c-y*s)/np.sin(y0*np.pi/h)),int(y0+x*s+y*c)) for x,y in shapes[i%5]]
    else:
        az,el=1006*2*np.pi/w,(.5-290/h)*np.pi
        points=[]
        for x,y in shapes[0]:
            east,up=x*np.pi/h,-y*np.pi/h
            forward=np.cos(el)-up*np.sin(el)
            lon=az+np.arctan2(east,forward)
            lat=np.arctan2(np.sin(el)+up*np.cos(el),np.hypot(east,forward))
            points.append((round(lon*w/(2*np.pi)),round((.5-lat/np.pi)*h)))
    for (x,y),(u,v) in set(zip(points,points[1:])):
        count=max(abs(u-x),abs(v-y))
        for t in range(count):
            X=x+(u-x)*t/count;Y=y+(v-y)*t/count
            for j in range(-2,3):
                for k in range(-2,3):
                    sky[int(Y)+j,(int(X)+k)%w]+=np.array([99,66,27])*np.exp(-((int(X)+k-X)**2+(int(Y)+j-Y)**2)*1.25)
    for x,y in sorted(set(points)):
        glow(x,y,rng.uniform(1.8,4),np.array([255,186,76]))
        glow(x,y,2.6,np.array([244,167,57]),True)
out=Path(__file__).resolve().parents[2]/'client-mod/src/main/resources/assets/jurumarble_ui/textures/sanctuary'
out.mkdir(parents=True,exist_ok=True)
Image.fromarray(np.clip(sky,0,255).astype('uint8')).save(out/'starpath.png')
