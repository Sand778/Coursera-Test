#!/usr/bin/env python3
"""Genera el mapa del mundo (provincias, relieve, color) a partir de datos de dominio publico.
Uso: build_map.py <dir_tiles_terrarium_z5> <node_modules>
"""
import sys, json, math, os
import numpy as np
from PIL import Image, ImageDraw
from scipy import ndimage as ndi
from scipy.sparse import coo_matrix
from scipy.sparse.csgraph import dijkstra
Image.MAX_IMAGE_PIXELS=None
TILES, NM = sys.argv[1], sys.argv[2]
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'assets', 'map')
LON0=-169.0; LATN=77.5; LATS=-56.5
mil=lambda lat: 1.25*np.log(np.tan(np.pi/4+0.4*np.radians(lat)))
YN,YS=mil(LATN),mil(LATS)
W=4096; H=int(round(W*(YN-YS)/(2*np.pi)/4))*4
print('mapa',W,H)
def ll2px(lon,lat,w=W,h=H):
    x=((lon-LON0)%360)/360*w; y=(YN-mil(lat))/(YN-YS)*h
    return x,y
def rowlat(h):
    y=YN-(np.arange(h)+.5)/h*(YN-YS)
    return np.degrees((np.arctan(np.exp(y/1.25))-np.pi/4)/0.4)
def collon(w): return LON0+(np.arange(w)+.5)/w*360

# ---- elevacion ----
def elevation(w,h):
    cache=f'{TILES}/../elev_{w}.npy'
    if os.path.exists(cache): return np.load(cache)
    e=_elevation(w,h); np.save(cache,e); return e
def _elevation(w,h):
    N=32*256
    merc=np.zeros((N,N),np.float32)
    for x in range(32):
        for y in range(32):
            a=np.asarray(Image.open(f'{TILES}/{x}_{y}.png').convert('RGB')).astype(np.float32)
            merc[y*256:(y+1)*256,x*256:(x+1)*256]=a[...,0]*256+a[...,1]+a[...,2]/256-32768
    lat=np.radians(rowlat(h)); my=(1-np.log(np.tan(lat)+1/np.cos(lat))/np.pi)/2*N-.5
    mx=(((collon(w)+180)%360)/360*N-.5)
    m=np.concatenate([merc,merc[:,:2]],1)
    yy,xx=np.meshgrid(my,mx,indexing='ij')
    return ndi.map_coordinates(m,[yy,xx],order=1,mode='nearest').astype(np.float32)
# ---- tierra ----
def topo_polys(path,obj):
    t=json.load(open(path)); s,tr=t['transform']['scale'],t['transform']['translate']
    arcs=[]
    for a in t['arcs']:
        p=np.cumsum(np.array(a,dtype=float),0); arcs.append(p*s+tr)
    def ring(r):
        pts=[]
        for i in r:
            a=arcs[i] if i>=0 else arcs[~i][::-1]
            pts.extend(a[1:] if pts else a)
        p=np.array(pts); d=np.diff(p[:,0]); p[1:,0]-=360*np.cumsum(np.round(d/360)); return p
    out=[]
    def geo(g):
        if g['type']=='GeometryCollection':
            for q in g['geometries']: geo(q)
        elif g['type']=='Polygon': out.append([ring(r) for r in g['arcs']])
        elif g['type']=='MultiPolygon':
            for p in g['arcs']: out.append([ring(r) for r in p])
    geo(t['objects'][obj]); return out
def landmask(w,h,ss=2):
    im=Image.new('L',(w*ss,h*ss),0); d=ImageDraw.Draw(im)
    for poly in topo_polys(f'{NM}/world-atlas/land-10m.json','land'):
        for k,r in enumerate(poly):
            la=np.clip(r[:,1],-85,85)
            for off in (-360,0,360,720):
                x=(r[:,0]+off-LON0)/360*w*ss; y=(YN-mil(la))/(YN-YS)*h*ss
                if x.max()<0 or x.min()>w*ss: continue
                d.polygon(list(zip(x,y)),fill=255 if k==0 else 0)
    return np.asarray(im.resize((w,h),Image.BOX))>127
elev=elevation(W,H); land=landmask(W,H)
# quita islotes diminutos
lab,n=ndi.label(land); sz=ndi.sum(land,lab,range(n+1)); land&=(sz[lab]>14)
lat=rowlat(H); kmx=(360/W*111.32*np.cos(np.radians(lat)))[:,None]*np.ones((1,W))
dlat=np.gradient(-lat); kmy=(dlat*110.57)[:,None]*np.ones((1,W))
pxarea=kmx*kmy

# ---- color base: Blue Marble con mares rellenados ----
bm=Image.open(f'{NM}/three-globe/example/img/earth-blue-marble.jpg').convert('RGB'); b=np.asarray(bm).astype(np.float32)
ylat=(90-rowlat(H))/180*b.shape[0]-.5; xlon=((collon(W)+180)%360)/360*b.shape[1]-.5
yy,xx=np.meshgrid(ylat,xlon,indexing='ij')
col=np.stack([ndi.map_coordinates(b[...,c],[yy,xx],order=1,mode='grid-wrap') for c in range(3)],-1)
blue=(col[...,2]>col[...,0]*1.25)&(col[...,2]>col[...,1]*1.08)&(col.sum(-1)<300)
ok=ndi.binary_erosion(land,iterations=2)&~blue
_,ii=ndi.distance_transform_edt(~ok,return_indices=True); col=col[ii[0],ii[1]]

def texturas():
    # ---- texturas ----
    hh=np.where(land,np.maximum(elev,4),np.minimum(elev,-10)); hh=np.where(land,ndi.gaussian_filter(hh,.8),hh)
    hh.astype(np.float16).tofile(f'{OUT}/height.bin')
    W8,H8=W*2,H*2
    e8=elevation(W8,H8); land8=np.repeat(np.repeat(land,2,0),2,1); e8=np.where(land8,np.maximum(e8,0),0)
    e8=ndi.gaussian_filter(e8,.7); gy,gx=np.gradient(e8); k=1/420.; nx,ny=-gx*k,-gy*k; nz=1/np.sqrt(nx*nx+ny*ny+1)
    Image.fromarray(np.stack([(nx*nz*.5+.5)*255,(ny*nz*.5+.5)*255,nz*255],-1).astype(np.uint8)).save(f'{OUT}/normal.png')
    # color: iluminado por relieve suave + saturado
    c=col/255.; g=c.mean(-1,keepdims=True); c=np.clip(g+(c-g)*1.35,0,1)**.78
    c=np.stack([ndi.gaussian_filter(c[...,q],.8) for q in range(3)],-1)
    Image.fromarray((np.clip(c,0,1)*255).astype(np.uint8)).save(f'{OUT}/albedo.jpg',quality=93)
    return c
pidf=os.fork()
if pidf==0:
    texturas(); os._exit(0)
# ---- provincias por coste de viaje (cordilleras = fronteras naturales) ----
S=2; h2,w2=H//S,W//S
def red(a): return a.reshape(h2,S,w2,S).mean((1,3))
e2=red(np.maximum(elev,0)); l2=red(land.astype(np.float32))>.5
kx2,ky2=red(kmx)*S,red(kmy)*S
rng=np.random.default_rng(7)
noise=sum(ndi.zoom(rng.random((h2//f+3,w2//f+3)),f,order=3)[:h2,:w2]*a for f,a in((32,.5),(12,.35),(5,.25)))
noise=.6+1.1*(noise-noise.min())/(noise.max()-noise.min())
idx=np.arange(h2*w2).reshape(h2,w2); R=[];C=[];V=[]
for dy,dx in((0,1),(1,0),(1,1),(1,-1)):
    ys=slice(0,h2-dy); a_x=slice(max(0,-dx),w2-max(0,dx)); b_x=slice(max(0,dx),w2-max(0,-dx))
    A=(ys,a_x); B=(slice(dy,h2),b_x)
    dist=np.hypot(kx2[A]*dx,ky2[A]*dy)
    slope=np.abs(e2[A]-e2[B])/dist
    sea=(~l2[A])|(~l2[B])
    c=dist*(1+slope*.09)*(noise[A]+noise[B])/2*np.where(sea,6,1)
    R.append(idx[A].ravel());C.append(idx[B].ravel());V.append(c.ravel())
R,C,V=map(np.concatenate,(R,C,V))
G=coo_matrix((V,(R,C)),shape=(h2*w2,)*2).tocsr()
prov=[]
for ln in open(os.path.join(os.path.dirname(os.path.abspath(__file__)),'provinces.txt'),encoding='utf8'):
    if ln.startswith('#') or not ln.strip(): continue
    a=ln.strip().split(';'); prov.append(dict(es=a[0],en=a[1],lat=float(a[2]),lon=float(a[3]),cul=a[4]))
lidx=ndi.distance_transform_edt(~l2,return_distances=False,return_indices=True)
seeds=[]
for p in prov:
    x,y=ll2px(p['lon'],p['lat'],w2,h2); y,x=int(y),int(x); y,x=lidx[0][y,x],lidx[1][y,x]; seeds.append(int(idx[y,x]))
assert len(set(seeds))==len(seeds)
print('dijkstra...'); _,_,src=dijkstra(G,directed=False,indices=seeds,min_only=True,return_predecessors=True)
s2i={s:i+1 for i,s in enumerate(seeds)}
lut=np.zeros(h2*w2+1,np.uint8)
for s,i in s2i.items(): lut[s]=i
pid2=lut[src].reshape(h2,w2)
# escala x2 suavizando escalones (filtro de moda por votos gaussianos)
pid=np.repeat(np.repeat(pid2,S,0),S,1)
best=np.zeros((H,W),np.float32); res=pid.copy()
for i in range(1,len(prov)+1):
    ys,xs=np.where(pid==i)
    if len(ys)==0: print('VACIA',prov[i-1]); continue
    y0,y1,x0,x1=max(ys.min()-6,0),ys.max()+7,max(xs.min()-6,0),xs.max()+7
    g=ndi.gaussian_filter((pid[y0:y1,x0:x1]==i).astype(np.float32),2.2)
    b=best[y0:y1,x0:x1]; m=g>b; b[m]=g[m]; res[y0:y1,x0:x1][m]=i
pid=res
# ---- vecina mas cercana, distancia a frontera y a costa ----
full=pid.copy(); pid=np.where(land,pid,0).astype(np.uint8)
nb=np.zeros_like(pid); dist=np.full((H,W),99.,np.float32)
pad=26
for i in range(1,len(prov)+1):
    ys,xs=np.where(full==i)
    y0,y1,x0,x1=max(ys.min()-pad,0),min(ys.max()+pad+1,H),max(xs.min()-pad,0),min(xs.max()+pad+1,W)
    sub=full[y0:y1,x0:x1]; me=sub==i
    if me.all(): continue
    d,ix=ndi.distance_transform_edt(me,return_indices=True)
    q=sub[ix[0],ix[1]]
    dist[y0:y1,x0:x1][me]=d[me]; nb[y0:y1,x0:x1][me]=q[me]
cd=ndi.distance_transform_edt(land)-ndi.distance_transform_edt(~land)
tex=np.stack([full,nb,np.clip((dist-.5)*10,0,255).astype(np.uint8),np.clip(128+(cd-np.sign(cd)*.5)*4,0,255).astype(np.uint8)],-1)
Image.fromarray(tex,'RGBA').save(f'{OUT}/provinces.png',optimize=True)

# ---- adyacencias terrestres ----
adj=[set() for _ in range(len(prov)+1)]
cnt={}
for A,B in((pid[:,:-1],pid[:,1:]),(pid[:-1],pid[1:])):
    m=(A!=B)&(A>0)&(B>0); k,c=np.unique(np.minimum(A[m],B[m]).astype(np.int32)*256+np.maximum(A[m],B[m]),return_counts=True)
    for a,b in zip(k,c): cnt[int(a)]=cnt.get(int(a),0)+int(b)
for k,c in cnt.items():
    if c>=4: adj[k//256].add(k%256); adj[k%256].add(k//256)

# ---- propiedades ----
hs=np.maximum(elev,0); gy,gx=np.gradient(hs); slope=np.hypot(gx/kmx,gy/kmy)
nseed=len(prov); out=[]
port={}
near=ndi.binary_dilation(land,iterations=2)&~land
ocean,_=ndi.label(~land); bc=np.bincount(ocean.ravel()); bc[0]=0
cx_,cy_=ll2px(51,41.5); bc[ocean[int(cy_),int(cx_)]]=0   # el Caspio no conecta con el oceano
water=(bc>=400)[ocean]
coast=ndi.binary_dilation(water,iterations=1)&land
for i,p in enumerate(prov,1):
    m=pid==i; ys,xs=np.where(m); area=float(pxarea[m].sum())
    sx,sy=ll2px(p['lon'],p['lat'])
    # centro: punto mas interior ponderado por cercania a la semilla
    y0,y1,x0,x1=ys.min(),ys.max()+1,xs.min(),xs.max()+1
    d=ndi.distance_transform_edt(np.pad(m[y0:y1,x0:x1],1))[1:-1,1:-1]
    gyy,gxx=np.mgrid[y0:y1,x0:x1]
    sc=np.minimum(d,14)-np.hypot(gyy-sy,gxx-sx)*.12-slope[y0:y1,x0:x1]*.03; sc[~m[y0:y1,x0:x1]]=-1e9
    cy,cx=np.unravel_index(np.argmax(sc),sc.shape); cy+=y0; cx+=x0
    c=col[m].mean(0); el=float(hs[m].mean()); sl=float(slope[m].mean()); la=float(rowlat(H)[int(ys.mean())])
    cp=coast&m; P=None
    if cp.sum()>=5:
        yy2,xx2=np.where(cp); k=np.argmin(np.hypot(yy2-cy,xx2-cx)); P=[int(xx2[k]),int(yy2[k])]
    out.append(dict(id=i,es=p['es'],en=p['en'],cul=p['cul'],lat=round(p['lat'],1),lon=round(p['lon'],1),x=int(cx),y=int(cy),area=int(area),elev=int(el),slope=round(sl,1),rgb=[int(v) for v in c],mlat=round(la,1),port=P,adj=sorted(adj[i])))
# terreno
for o in out:
    r,g,bb=o['rgb']; br=(r+g+bb)/3; a=abs(o['lat'])
    if o['elev']>2600 or o['slope']>34: t='mountain'
    elif a>64.5 or br>150 and a>55: t='tundra'
    elif br>118 and r>g+14 and a<48: t='desert'
    elif a<24 and br<62 and g>=r-4: t='jungle'
    elif o['slope']>18: t='hills'
    elif br<62: t='forest'
    elif r>g+10: t='steppe'
    else: t='plains'
    o['ter']=t
# ---- enlaces maritimos ----
S3=4; h3,w3=H//S3,W//S3
sea=water.reshape(h3,S3,w3,S3).mean((1,3))>.45
# estrechos navegables mas finos que la rejilla
for line in ([(36,-7),(35.9,-3.5)],[(39,25),(40.4,27),(40.8,28.4),(41.8,29.6)],[(57.8,10.6),(56,11),(54.5,11.4),(54.9,14)],
             [(14,42.4),(12.3,43.6),(12.2,46)],[(26.4,54.5),(26.5,56.6),(25,57.6)],[(6,97.5),(3,100.4),(1.2,103.6),(1.4,105.5)],
             [(-56.2,-78),(-56.2,-60)],[(50.6,-1),(51.2,1.7),(53,3)],[(-10.4,140),(-10.4,144)],[(65.8,-168.5),(65.8,-167.5)]):
    for (a0,o0),(a1,o1) in zip(line,line[1:]):
        for t_ in np.linspace(0,1,60):
            x_,y_=ll2px(o0+(o1-o0)*t_,a0+(a1-a0)*t_,w3,h3); sea[min(int(y_),h3-1),int(x_)]=True
kx3=kmx.reshape(h3,S3,w3,S3).mean((1,3))*S3; ky3=kmy.reshape(h3,S3,w3,S3).mean((1,3))*S3
cst=ndi.distance_transform_edt(sea); pen=np.where(cst<2,1.35,1.)
id3=np.arange(h3*w3).reshape(h3,w3); R=[];C=[];V=[]
for dy,dx in((0,1),(1,0),(1,1),(1,-1)):
    A=(slice(0,h3-dy),slice(max(0,-dx),w3-max(0,dx))); B=(slice(dy,h3),slice(max(0,dx),w3-max(0,-dx)))
    m=sea[A]&sea[B]; d=np.hypot(kx3[A]*dx,ky3[A]*dy)*pen[A]
    R.append(id3[A][m]);C.append(id3[B][m]);V.append(d[m])
# continuidad por el borde (Pacifico)
m=sea[:,-1]&sea[:,0]; R.append(id3[:,-1][m]);C.append(id3[:,0][m]);V.append(kx3[:,0][m])
R,C,V=map(np.concatenate,(R,C,V)); G3=coo_matrix((V,(R,C)),shape=(h3*w3,)*2).tocsr()
_,six=ndi.distance_transform_edt(~sea,return_indices=True)
cos=[o for o in out if o['port']]; node={}
for o in cos:
    x,y=o['port'][0]//S3,o['port'][1]//S3; node[o['id']]=int(id3[six[0][y,x],six[1][y,x]])
keys=[o['id'] for o in cos]; D,Pm=dijkstra(G3,directed=False,indices=[node[k] for k in keys],return_predecessors=True)
links={}
for ai,a in enumerate(keys):
    ds=[(float(D[ai,node[b]]),b) for b in keys if b!=a and np.isfinite(D[ai,node[b]])]; ds.sort()
    for d,bb in ds[:7]: links[(min(a,bb),max(a,bb))]=d
    # enlaces oceanicos: el mas cercano de cada "sector" para poder cruzar oceanos
    A=out[a-1]; sect={}
    for d,bb in ds:
        if d<900: continue
        B=out[bb-1]; dl=((B['lon']-A['lon']+180)%360)-180; s=int((math.atan2(B['lat']-A['lat'],dl)+math.pi)/(math.pi/3))
        if s not in sect: sect[s]=1; links[(min(a,bb),max(a,bb))]=d
ki={k:i for i,k in enumerate(keys)}
def simp(pts,eps):
    if len(pts)<3: return pts
    a,b=np.array(pts[0],float),np.array(pts[-1],float); p=np.array(pts,float); v=b-a; L=np.hypot(*v)
    d=np.abs(v[0]*(p[:,1]-a[1])-v[1]*(p[:,0]-a[0]))/L if L>0 else np.hypot(*(p-a).T)
    k=int(d.argmax())
    if d[k]<eps: return [pts[0],pts[-1]]
    return simp(pts[:k+1],eps)[:-1]+simp(pts[k:],eps)
L=[]
for (a,bb),d in sorted(links.items()):
    if d>9000: continue
    n=node[bb]; path=[]
    while n!=-9999 and n>=0: path.append((n%w3*S3+S3//2,n//w3*S3+S3//2)); n=Pm[ki[a],n]
    path=path[::-1]
    # corta el cruce del borde
    if any(abs(path[i+1][0]-path[i][0])>W/2 for i in range(len(path)-1)):
        for i in range(len(path)-1):
            if path[i+1][0]-path[i][0]>W/2: path[i+1:]=[(x-W,y) for x,y in path[i+1:]]
            elif path[i][0]-path[i+1][0]>W/2: path[i+1:]=[(x+W,y) for x,y in path[i+1:]]
    p=simp(path,1.6); L.append([a,bb,int(d),[int(v) for q in p for v in q]])
print('enlaces maritimos',len(L),'costeras',len(keys))
json.dump(dict(w=W,h=H,lon0=LON0,latn=LATN,lats=LATS,provinces=out,sea=L),open(f'{OUT}/world.json','w',encoding='utf8'),ensure_ascii=False,separators=(',',':'))

t={}
for o in out: t[o['ter']]=t.get(o['ter'],0)+1
print(t); print('areas',sorted((o['area'],o['es']) for o in out)[:8],sorted((o['area'],o['es']) for o in out)[-5:])
print('sin vecinos ni mar',[o['es'] for o in out if not o['adj'] and not o['port']])
# vista previa
pal=np.random.default_rng(3).integers(60,235,(256,3)); os.waitpid(pidf,0); c=np.asarray(Image.open(f'{OUT}/albedo.jpg')).astype(np.float32)/255
pv=(c*255*.45+pal[pid]*.55); pv[~land]=(28,52,78)
bd=(dist<1.2)&land; pv[bd]=pv[bd]*.35; Image.fromarray(pv.astype(np.uint8)).save(os.environ.get('PREVIEW','/tmp/preview.png'))
