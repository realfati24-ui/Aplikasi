# Port Python dari logika Kotlin (Keyframe.kt, Transform.kt, Project.split) untuk verifikasi aljabar. BUKAN eksekusi Kotlin.
import math, random
def bez(a,b,s): u=1-s; return 3*a*u*u*s+3*b*u*s*s+s**3
def dbez(a,b,s): u=1-s; return 3*a*u*u+6*(b-a)*u*s+3*(1-b)*s*s
def cubic(x1,y1,x2,y2,t):
    if t<=0: return 0.0
    if t>=1: return 1.0
    s=t
    for _ in range(8):
        x=bez(x1,x2,s)-t
        if abs(x)<1e-5: return bez(y1,y2,s)
        d=dbez(x1,x2,s)
        if abs(d)<1e-6: break
        s-=x/d
    lo,hi,s=0.0,1.0,t
    for _ in range(24):
        x=bez(x1,x2,s)
        if abs(x-t)<1e-5: return bez(y1,y2,s)
        if x<t: lo=s
        else: hi=s
        s=(lo+hi)/2
    return bez(y1,y2,s)
class K:
    def __init__(s,t,v,kind='BEZIER',c=(0.42,0,0.58,1)): s.t,s.v,s.kind,s.c=t,v,kind,c
class A:
    def __init__(s,base=0.0): s.base=base; s.keys=[]
    def value(s,t):
        k=s.keys
        if not k: return s.base
        if t<=k[0].t: return k[0].v
        if t>=k[-1].t: return k[-1].v
        lo,hi=0,len(k)-1
        while hi-lo>1:
            m=(lo+hi)//2
            if k[m].t<=t: lo=m
            else: hi=m
        a,b=k[lo],k[hi]; sp=b.t-a.t; tt=(t-a.t)/sp
        if a.kind=='HOLD': return a.v
        e=tt if a.kind=='LINEAR' else cubic(*a.c,tt)
        return a.v+(b.v-a.v)*e
    def set(s,t,v):
        for i,x in enumerate(s.keys):
            if abs(x.t-t)<=1: x.v=v; return
        s.keys.append(K(t,v)); s.keys.sort(key=lambda x:x.t)
    def shift(s,d):
        for x in s.keys: x.t=max(0,x.t+d)
def clip_matrix(st,bw,bh,cw,ch):
    px,py,sx,sy,rot,_=st
    a=-math.radians(rot); c,sn=math.cos(a),math.sin(a); w,h=bw*sx,bh*sy; hx,hy=cw/2,ch/2
    return (w*c/hx,w*sn/hy,-h*sn/hx,h*c/hy,px/hx,-py/hy)  # a11,a21,a12,a22,tx,ty
def corners(st,bw,bh):
    px,py,sx,sy,rot,_=st; r=math.radians(rot); c,sn=math.cos(r),math.sin(r); hw,hh=bw*sx/2,bh*sy/2
    return [(x*c-y*sn+px, x*sn+y*c+py) for x,y in [(-hw,-hh),(hw,-hh),(hw,hh),(-hw,hh)]]
def hit(st,bw,bh,x,y):
    px,py,sx,sy,rot,_=st; r=-math.radians(rot); c,sn=math.cos(r),math.sin(r)
    dx,dy=x-px,y-py; lx,ly=dx*c-dy*sn,dx*sn+dy*c
    return abs(lx)<=abs(bw*sx)/2 and abs(ly)<=abs(bh*sy)/2
fails=0
def check(name,ok):
    global fails
    print(('PASS ' if ok else 'FAIL ')+name); fails+= (not ok)
# 1) keyframe
a=A(5); check('tanpa key = base',a.value(123)==5)
a.set(1000,0); check('1 key = konstan',a.value(0)==0 and a.value(9999)==0)
a.set(2000,100); a.keys[0].kind='LINEAR'
check('linear tengah',abs(a.value(1500)-50)<1e-6)
check('clamp sebelum/sesudah',a.value(0)==0 and a.value(5000)==100)
a.keys[0].kind='HOLD'; check('hold',a.value(1999)==0 and a.value(2000)==100)
a.keys[0].kind='BEZIER'; a.keys[0].c=(0.42,0,0.58,1)
check('bezier ease simetris',abs(a.value(1500)-50)<1e-3)
vals=[a.value(1000+i*10) for i in range(101)]
check('bezier ease monoton',all(vals[i]<=vals[i+1]+1e-6 for i in range(100)))
a.keys[0].c=(0.34,1.56,0.64,1); mx=max(a.value(1000+i*10) for i in range(101)); check('overshoot > nilai akhir',mx>100)
a.set(1000,7); check('set di waktu sama = ganti nilai, jumlah key tetap 2',len(a.keys)==2 and a.keys[0].v==7)
a.set(1500,3); check('key terurut',[k.t for k in a.keys]==[1000,1500,2000])
a.shift(500); check('shift semua',[k.t for k in a.keys]==[1500,2000,2500])
# 2) transform: GL matrix vs corners vs hit (acak)
random.seed(1); bad=0
for _ in range(2000):
    st=(random.uniform(-500,500),random.uniform(-900,900),random.uniform(.2,3),random.uniform(.2,3),random.uniform(-360,360),1)
    bw,bh=random.randint(50,900),random.randint(50,900); cw,ch=1080,1920
    a11,a21,a12,a22,tx,ty=clip_matrix(st,bw,bh,cw,ch); cs=corners(st,bw,bh)
    # sudut kiri-atas layar = (u,v)=(-.5,+.5) (v ke atas)
    for (u,v),(cx,cy) in zip([(-.5,.5),(.5,.5),(.5,-.5),(-.5,-.5)],cs):
        X=a11*u+a12*v+tx; Y=a21*u+a22*v+ty            # clip
        gx=X*cw/2; gy=-Y*ch/2                            # kembali ke kanvas piksel, Y ke bawah
        if abs(gx-cx)>1e-2 or abs(gy-cy)>1e-2: bad+=1
check('matriks GL == sudut overlay UI (2000 acak)',bad==0)
st=(100,-50,1.5,1.0,30,1); cs=corners(st,200,100); cx=sum(p[0] for p in cs)/4; cy=sum(p[1] for p in cs)/4
check('hit di pusat',hit(st,200,100,cx,cy) and not hit(st,200,100,cx+400,cy))
mis=0
for _ in range(2000):
    st=(random.uniform(-300,300),random.uniform(-300,300),random.uniform(.5,2),random.uniform(.5,2),random.uniform(-180,180),1)
    cs=corners(st,300,200); ccx=sum(p[0] for p in cs)/4; ccy=sum(p[1] for p in cs)/4
    # titik interior (0.9 ke arah tiap sudut) harus hit; titik 1.1 ke luar harus miss
    for p in cs:
        ix,iy=ccx+(p[0]-ccx)*.9,ccy+(p[1]-ccy)*.9; ox,oy=ccx+(p[0]-ccx)*1.1,ccy+(p[1]-ccy)*1.1
        if not hit(st,300,200,ix,iy) or hit(st,300,200,ox,oy): mis+=1
check('hit-test dalam/luar dengan rotasi (8000 titik)',mis==0)
print('GAGAL:',fails)
