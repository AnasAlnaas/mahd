"""Draws the coloured-pencil pictures of the things a baby is compared with in weeks 4-12 (needs numpy and Pillow).

    python draw_true_sizes.py <folder> fig_seed sesame lentil mulberry cherry olive date strawberry lemon

writes size_<name>.webp and size_<name>n.webp (night) there; they go to app/src/main/res/drawable-nodpi. The body of each fills the picture's
width exactly from x=PAD to x=W-PAD, so the app can show it at the baby's true length."""
import numpy as np, math, os, sys
from PIL import Image, ImageDraw, ImageFilter, ImageChops
OUT=sys.argv[1]; SS=2
rng=np.random.default_rng(7)

def bez(p0,p1,p2,p3,n=40):
    t=np.linspace(0,1,n)[:,None]; p0,p1,p2,p3=map(np.array,(p0,p1,p2,p3))
    return (1-t)**3*p0+3*(1-t)**2*t*p1+3*(1-t)*t*t*p2+t**3*p3
def curve(start,*segs):
    pts=[]; p=start
    for a,b,c in segs: pts.append(bez(p,a,b,c)); p=c
    return np.concatenate(pts)
def wobble(pts,amt,seed):
    r=np.random.default_rng(seed); n=len(pts); k=max(4,n//14)
    d=np.interp(np.arange(n),np.linspace(0,n-1,k),r.normal(0,amt,k)); d2=np.interp(np.arange(n),np.linspace(0,n-1,k),r.normal(0,amt,k))
    return pts+np.stack([d,d2],1)

class Art:
    def __init__(s,w,h): s.w,s.h=w,h; s.W,s.H=w*SS,h*SS; s.rgb=np.zeros((s.H,s.W,3),float); s.a=np.zeros((s.H,s.W),float); s.sh=np.zeros((s.H,s.W),float)
    def mask(s,pts,blur=0.6):
        m=Image.new('L',(s.W,s.H),0); ImageDraw.Draw(m).polygon([tuple(p*SS) for p in np.asarray(pts,float)],fill=255)
        return np.asarray(m.filter(ImageFilter.GaussianBlur(blur*SS)),float)/255
    def masks(s,shapes,blur=0.6):
        m=Image.new('L',(s.W,s.H),0); d=ImageDraw.Draw(m)
        for pts in shapes: d.polygon([tuple(p*SS) for p in np.asarray(pts,float)],fill=255)
        return np.asarray(m.filter(ImageFilter.GaussianBlur(blur*SS)),float)/255
    def grid(s):
        y,x=np.mgrid[0:s.H,0:s.W]; return x/SS,y/SS
    def strokes(s,angle,seed,scale=1.0):
        k=(angle,seed%2,scale)
        if not hasattr(s,'memo'): s.memo={}
        if k not in s.memo: s.memo[k]=s.strokes0(angle,seed%2+1,scale)
        return s.memo[k]
    def strokes0(s,angle,seed,scale=1.0):
        """Pencil strokes along [angle]: noise smeared in one direction, with the paper's tooth on top."""
        r=np.random.default_rng(seed); d=int(math.hypot(s.W,s.H))+8
        n=r.random((d,d),dtype='float32'); 
        im=Image.fromarray((n*255).astype('uint8')).resize((d,d))
        a=np.asarray(im,float)
        L=max(9,int(34*SS*scale)); k=np.ones(L)/L
        c=np.cumsum(np.pad(a,((0,0),(L,0)),mode='wrap'),1); a=(c[:,L:]-c[:,:-L])/L
        w=max(1,int(1.0*SS*scale)); c=np.cumsum(np.pad(a,((w,0),(0,0)),mode='wrap'),0); a=(c[w:]-c[:-w])/w
        a=(a-a.mean())/a.std()
        im=Image.fromarray(a.astype('float32'),'F').rotate(angle,Image.BILINEAR)
        ox,oy=(d-s.W)//2,(d-s.H)//2; a=np.asarray(im)[oy:oy+s.H,ox:ox+s.W]
        tooth=np.asarray(Image.fromarray((r.random((s.H//2+1,s.W//2+1))*255).astype('uint8')).resize((s.W,s.H),Image.BILINEAR),float)/255
        return a,(tooth-.5)*2
    def lay(s,color,alpha):
        """One layer of colour over what is there."""
        c=np.array(color,float); al=np.clip(alpha,0,1); out=al+s.a*(1-al)
        s.rgb=np.where(out[...,None]>1e-4,(c*al[...,None]+s.rgb*(s.a*(1-al))[...,None])/np.maximum(out,1e-4)[...,None],s.rgb); s.a=out
    def pencil(s,mask,color,dark,angle=52,seed=1,base=.62,gain=.20,scale=1.0):
        """[dark] 0..1 = how hard the pencil is pressed."""
        a,t=s.strokes(angle,seed,scale); v=base+dark*.42+a*gain*.55+t*.16
        s.lay(color,mask*np.clip(v,.12,.97))
    def line(s,pts,color=(58,58,66),width=1.5,alpha=.85,seed=3,taper=False):
        r=np.random.default_rng(seed); m=Image.new('L',(s.W,s.H),0); d=ImageDraw.Draw(m); pts=np.asarray(pts,float)*SS; n=len(pts)
        for i in range(n-1):
            k=1-.75*i/n if taper else 1
            w=max(1,width*SS*k*(.75+.5*r.random())); d.line([tuple(pts[i]),tuple(pts[i+1])],fill=int(255*(.72+.28*r.random())),width=int(round(w)))
            d.ellipse([pts[i][0]-w/2,pts[i][1]-w/2,pts[i][0]+w/2,pts[i][1]+w/2],fill=int(255*(.72+.28*r.random())))
        s.lay(color,np.asarray(m.filter(ImageFilter.GaussianBlur(.45*SS)),float)/255*alpha)
    def shadow(s,cx,cy,rx,ry):
        x,y=s.grid(); q=((x-cx)/rx)**2+((y-cy)/ry)**2; a,t=s.strokes(8,99,1)
        s.sh=np.clip(1-q,0,1)**.8*np.clip(.30+a*.12+t*.05,0,.6)
    def save(s,name):
        def out(rgb,al):
            im=Image.fromarray(np.dstack([np.clip(rgb,0,255),al*255]).astype('uint8'),'RGBA')
            return im.resize((s.w,s.h),Image.LANCZOS)
        def under(rgb,al,col): # the shadow lies under the drawing
            o=al+s.sh*(1-al); return (rgb*al[...,None]+np.array(col,float)*(s.sh*(1-al))[...,None])/np.maximum(o,1e-4)[...,None],o
        # By night the drawing looks as it does on white paper, a little dimmed: on dark paper the light side would turn dark.
        a=s.a[...,None]; solid=np.clip(s.a*1.0/.45,0,1); seen=s.rgb*a+np.array([246,240,226.])*(1-a)
        page=s.rgb*a+np.array([250,249,245.])*(1-a)
        out(*under(np.where(a>.02,page,s.rgb),solid,(120,122,134))).save(f'{OUT}/size_{name}.webp',quality=80,method=5)
        out(*under(np.where(s.a[...,None]>.02,seen,s.rgb)*.90,solid,(8,10,14))).save(f'{OUT}/size_{name}n.webp',quality=74,method=5)

def ellipse(cx,cy,rx,ry,n=160,rot=0,p=2.0):
    t=np.linspace(0,2*np.pi,n); x=np.sign(np.cos(t))*np.abs(np.cos(t))**(2/p)*rx; y=np.sign(np.sin(t))*np.abs(np.sin(t))**(2/p)*ry
    c,s_=math.cos(rot),math.sin(rot); return np.stack([cx+x*c-y*s_,cy+x*s_+y*c],1)
def ball(A,cx,cy,rx,ry,lx=-.35,ly=-.45):
    """Dark away from the light (top left)."""
    x,y=A.grid(); u,v=(x-cx)/rx,(y-cy)/ry; d=np.sqrt((u-lx)**2+(v-ly)**2); return np.clip((d-.35)/1.15,0,1)

P=14 # room around the body, in px of the final picture
def body(w,ratio,extra_top=0,extra_bottom=10):
    h=int(w*ratio); return w+2*P,h+2*P+extra_top+extra_bottom,P+w/2,P+extra_top+h/2,w/2,h/2

def seed_small(name,w,ratio,col,dark,pts_fn,marks=None):
    W,H,cx,cy,rx,ry=body(w,ratio,0,4); A=Art(W,H); A.shadow(cx+4,cy+ry*.92,rx*.92,ry*.26)
    pts=wobble(pts_fn(cx,cy,rx,ry),.35,5); m=A.mask(pts); b=ball(A,cx,cy,rx,ry)
    A.pencil(m,col,b*.4,seed=2); A.pencil(m*np.clip(b*1.5-.35,0,1),dark,b,seed=4,base=.25)
    if marks: marks(A,cx,cy,rx,ry)
    A.line(pts,width=2.2); return A.save(name)

def drop(cx,cy,rx,ry): # a seed: round at the left, pointed at the right
    return curve((cx+rx,cy),((cx+rx*.55,cy-ry*.45),(cx+rx*.1,cy-ry),(cx-rx*.35,cy-ry)),((cx-rx*.85,cy-ry),(cx-rx,cy-ry*.45),(cx-rx,cy)),((cx-rx,cy+ry*.5),(cx-rx*.8,cy+ry),(cx-rx*.3,cy+ry)),((cx+rx*.1,cy+ry),(cx+rx*.6,cy+ry*.4),(cx+rx,cy)))

def fig_seed(): return seed_small('fig_seed',90,.72,(214,170,92),(150,104,44),lambda cx,cy,rx,ry:ellipse(cx,cy,rx,ry))
def sesame(): return seed_small('sesame',120,.58,(236,212,160),(176,138,78),drop)
def lentil():
    def marks(A,cx,cy,rx,ry): A.line(ellipse(cx,cy+ry*.02,rx*.80,ry*.72)[18:62],color=(120,74,34),width=1.4,alpha=.5)
    return seed_small('lentil',200,.62,(206,128,66),(132,72,36),lambda cx,cy,rx,ry:ellipse(cx,cy,rx,ry,p=2.15),marks)

def mulberry():
    W,H,cx,cy,rx,ry=body(300,.66,0,8); A=Art(W,H); A.shadow(cx+4,cy+ry*.96,rx*.86,ry*.2)
    drupes=[]; 
    for i,u in enumerate(np.linspace(-.86,.80,8)):
        r=math.sqrt(max(.05,1-(abs(u+.05))**2.4)); n=max(2,int(round(5*r)))
        for j in range(n): drupes.append((cx+u*rx,cy+((j+.5+(i%2)*.18-.09)/n*2-1)*ry*r*.84,rx*.165,ry*.235))
    rng.shuffle(drupes)
    x,y=A.grid(); big=ball(A,cx,cy,rx,ry)
    outer=ellipse(cx,cy,rx*.93,ry*.92); A.pencil(A.mask(outer),(92,38,84),big,seed=2)
    for i,(a,b,c,d) in enumerate(drupes):
        a=min(max(a,cx-rx+c),cx+rx-c); p=wobble(ellipse(a,b,c,d,60),.5,i); m=A.mask(p); s=ball(A,a,b,c,d,-.4,-.5)
        A.pencil(m,(138,58,112),s*.5+big*.4,seed=10+i,base=.6); A.pencil(m*np.clip(s*1.6-.5,0,1),(66,24,64),s,seed=40+i,base=.35)
        A.lay((244,222,236),m*np.clip(1-(((x-a+c*.35)/(c*.26))**2+((y-b+d*.42)/(d*.2))**2),0,1)*.75)
        A.line(p,color=(62,34,58),width=1.1,alpha=.7,seed=i)
    A.line(curve((cx+rx*.97,cy-2),((cx+rx+4,cy-4),(cx+rx+8,cy-9),(cx+rx+11,cy-13))),color=(86,120,58),width=3.6)
    return A.save('mulberry')

def cherry():
    W,H,cx,cy,rx,ry=body(360,.93,170,10); A=Art(W,H); A.shadow(cx+4,cy+ry*.98,rx*.72,ry*.11)
    pts=wobble(curve((cx,cy-ry*.86),((cx+rx*.30,cy-ry*1.10),(cx+rx,cy-ry*.95),(cx+rx,cy-ry*.05)),((cx+rx,cy+ry*.62),(cx+rx*.5,cy+ry),(cx,cy+ry)),((cx-rx*.5,cy+ry),(cx-rx,cy+ry*.62),(cx-rx,cy-ry*.05)),((cx-rx,cy-ry*.95),(cx-rx*.30,cy-ry*1.10),(cx,cy-ry*.86))),.5,3)
    m=A.mask(pts); b=ball(A,cx,cy,rx,ry); A.pencil(m,(204,52,62),b*.6,seed=2,base=.66); A.pencil(m*np.clip(b*1.7-.6,0,1),(120,22,44),b,seed=4,base=.35)
    x,y=A.grid(); A.lay((255,232,228),m*np.clip(1-(((x-cx+rx*.46)/(rx*.17))**2+((y-cy+ry*.36)/(ry*.24))**2),0,1)*.8)
    A.line(curve((cx-rx*.30,cy-ry*.80),((cx-rx*.12,cy-ry*.66),(cx+rx*.12,cy-ry*.66),(cx+rx*.30,cy-ry*.82))),color=(108,20,40),width=2,alpha=.7)
    A.line(pts,color=(78,30,42),width=1.7); A.line(curve((cx,cy-ry*.74),((cx+6,cy-ry*1.2),(cx+30,cy-ry*1.6),(cx+66,cy-ry*1.92))),color=(104,128,58),width=6); A.line(curve((cx,cy-ry*.74),((cx+6,cy-ry*1.2),(cx+30,cy-ry*1.6),(cx+66,cy-ry*1.92))),color=(66,84,40),width=1.6,alpha=.6)
    return A.save('cherry')

def olive():
    W,H,cx,cy,rx,ry=body(400,.70,0,10); A=Art(W,H); A.shadow(cx+4,cy+ry*.97,rx*.8,ry*.17)
    pts=wobble(ellipse(cx,cy,rx,ry,p=2.12),.5,4); m=A.mask(pts); b=ball(A,cx,cy,rx,ry)
    A.pencil(m,(150,160,70),b*.6,seed=2,base=.66); A.pencil(m*np.clip(b*1.6-.5,0,1),(84,98,38),b,seed=4,base=.32)
    x,y=A.grid(); A.lay((248,248,214),m*np.clip(1-(((x-cx+rx*.42)/(rx*.2))**2+((y-cy+ry*.46)/(ry*.15))**2),0,1)*.75)
    A.lay((78,70,36),A.mask(ellipse(cx+rx*.90,cy,rx*.035,ry*.10))*.75); A.line(pts,color=(66,72,44),width=1.7)
    return A.save('olive')

def date():
    W,H,cx,cy,rx,ry=body(500,.44,0,10); A=Art(W,H); A.shadow(cx+4,cy+ry*.98,rx*.86,ry*.2)
    pts=wobble(curve((cx+rx,cy),((cx+rx,cy-ry*.62),(cx+rx*.80,cy-ry),(cx+rx*.34,cy-ry)),((cx-rx*.30,cy-ry),(cx-rx,cy-ry*.92),(cx-rx,cy+ry*.06)),((cx-rx,cy+ry*.86),(cx-rx*.30,cy+ry),(cx+rx*.30,cy+ry)),((cx+rx*.80,cy+ry),(cx+rx,cy+ry*.62),(cx+rx,cy))),1.3,4); m=A.mask(pts); b=ball(A,cx,cy,rx,ry)
    A.pencil(m,(150,78,38),b*.7,seed=2,base=.74); A.pencil(m*np.clip(b*1.6-.45,0,1),(88,44,22),b,seed=4,base=.36)
    x,y=A.grid(); A.lay((246,214,160),m*np.clip(1-(((x-cx+rx*.30)/(rx*.34))**2+((y-cy+ry*.50)/(ry*.13))**2),0,1)*.62)
    folds=[(-.62,-.50,.52,.05),(-.30,-.84,.62,.10),(.02,-.78,.10,.08),(-.02,.24,.80,.06),(.30,-.88,.70,-.06),(.58,-.70,.02,-.08),(.62,.16,.72,-.10)]
    for i,(o,x0,x1,bow) in enumerate(folds): # the skin's wrinkles, each with a light edge
        k=x1-x0; f=wobble(curve((cx+rx*x0,cy+ry*(o+bow)),((cx+rx*(x0+k*.3),cy+ry*(o-bow)),(cx+rx*(x0+k*.7),cy+ry*(o-bow*.6)),(cx+rx*x1,cy+ry*(o+bow*.5)))),1.6,i)
        A.line(f+[0,4],color=(222,160,100),width=2.4,alpha=.40,seed=i+20); A.line(f,color=(70,32,18),width=2.2,alpha=.62,seed=i,taper=True)
    cap=wobble(ellipse(cx+rx*.955,cy-ry*.02,rx*.045,ry*.20),.8,8)
    A.pencil(A.mask(cap),(196,146,84),.2*np.ones_like(m),seed=6,base=.8); A.line(cap,color=(110,72,34),width=1.4); A.line(pts,color=(70,40,26),width=1.7)
    return A.save('date')

def strawberry():
    W,H,cx,cy,rx,ry=body(560,.80,0,10); A=Art(W,H); A.shadow(cx,cy+ry*.98,rx*.72,ry*.12)
    # lies on its side: the leaves at the right, the point at the left
    pts=wobble(curve((cx+rx*.80,cy-ry*.55),((cx+rx*.55,cy-ry*1.02),(cx+rx*.05,cy-ry*1.02),(cx-rx*.35,cy-ry*.66)),((cx-rx*.72,cy-ry*.36),(cx-rx,cy-ry*.18),(cx-rx,cy+ry*.04)),((cx-rx,cy+ry*.26),(cx-rx*.70,cy+ry*.44),(cx-rx*.35,cy+ry*.72)),((cx+rx*.05,cy+ry*1.03),(cx+rx*.55,cy+ry*1.02),(cx+rx*.80,cy+ry*.55)),((cx+rx*.96,cy+ry*.25),(cx+rx*.96,cy-ry*.25),(cx+rx*.80,cy-ry*.55))),.6,4)
    m=A.mask(pts); b=ball(A,cx,cy,rx,ry); A.pencil(m,(216,60,58),b*.6,seed=2,base=.66); A.pencil(m*np.clip(b*1.6-.55,0,1),(140,26,40),b,seed=4,base=.32)
    from itertools import product
    x,y=A.grid(); A.lay((255,226,218),m*np.clip(1-(((x-cx+rx*.05)/(rx*.30))**2+((y-cy+ry*.56)/(ry*.11))**2),0,1)*.5)
    im=Image.fromarray((m*255).astype('uint8'))
    dots=[]
    for i,j in product(range(-8,8),range(-5,6)):
        a=cx+(i+.5*(j%2))*rx*.155+rng.normal(0,4.5); c=cy+j*ry*.20+rng.normal(0,4)
        if a>cx+rx*.68: continue
        ok=all(0<=int((c+q)*SS)<A.H and 0<=int((a+p)*SS)<A.W and m[int((c+q)*SS),int((a+p)*SS)]>.9 for p,q in((-17,0),(17,0),(0,-13),(0,13)))
        if ok:
            dots.append((a,c))
    A.lay((120,24,34),A.masks([ellipse(a+1.4,c+1.4,7,4.4,24) for a,c in dots],.8)*.55); A.lay((246,208,112),A.masks([ellipse(a,c,5.6,3.2,24) for a,c in dots],.4)*.95)
    A.line(pts,color=(98,34,38),width=1.8)
    for k,ang in enumerate(np.linspace(-1.35,1.35,6)): # the leaves, falling back from the stalk
        s0=np.array([cx+rx*.86,cy+ry*.05*(k-2.5)]); d=np.array([-math.cos(ang)*rx*.40,math.sin(ang)*ry*.60]); n=np.array([-d[1],d[0]])*.24; q=s0+d
        leaf=np.concatenate([bez(s0,s0+d*.3+n,s0+d*.7+n,q),bez(q,s0+d*.7-n,s0+d*.3-n,s0)]); mm=A.mask(leaf); A.lay((214,224,186),mm)
        A.pencil(mm,(98,142,66),.25*np.ones_like(m)+.25*(k%2),seed=20+k,base=.74); A.line(leaf,color=(50,78,38),width=1.4,seed=k); A.line(np.linspace(s0,q*.9+s0*.1,12),color=(56,86,42),width=1,alpha=.5)
    A.line(curve((cx+rx*.86,cy),((cx+rx*.92,cy-2),(cx+rx*.96,cy-6),(cx+rx*.995,cy-14))),color=(92,128,58),width=6)
    return A.save('strawberry')

def lemon():
    W,H,cx,cy,rx,ry=body(680,.72,0,12); A=Art(W,H); A.shadow(cx,cy+ry*.98,rx*.70,ry*.13)
    pts=wobble(curve((cx+rx,cy-ry*.06),((cx+rx*.92,cy-ry*.22),(cx+rx*.84,cy-ry*.26),(cx+rx*.72,cy-ry*.52)),((cx+rx*.46,cy-ry*.94),(cx+rx*.16,cy-ry),(cx-rx*.05,cy-ry)),((cx-rx*.42,cy-ry),(cx-rx*.70,cy-ry*.74),(cx-rx*.82,cy-ry*.34)),((cx-rx*.88,cy-ry*.18),(cx-rx,cy-ry*.16),(cx-rx,cy+ry*.02)),((cx-rx,cy+ry*.18),(cx-rx*.88,cy+ry*.20),(cx-rx*.80,cy+ry*.38)),((cx-rx*.64,cy+ry*.80),(cx-rx*.34,cy+ry),(cx+rx*.02,cy+ry)),((cx+rx*.38,cy+ry),(cx+rx*.62,cy+ry*.74),(cx+rx*.76,cy+ry*.36)),((cx+rx*.86,cy+ry*.12),(cx+rx*.95,cy+ry*.10),(cx+rx,cy-ry*.06))),.7,4)
    m=A.mask(pts); b=ball(A,cx,cy,rx*.95,ry); A.pencil(m,(240,204,70),b*.5,seed=2,base=.72); A.pencil(m*np.clip(b*1.6-.6,0,1),(196,142,34),b,seed=4,base=.26)
    A.pencil(m*np.clip(b*2-1.35,0,1),(142,140,52),b,seed=5,base=.2)
    x,y=A.grid(); A.lay((255,250,222),m*np.clip(1-(((x-cx+rx*.30)/(rx*.24))**2+((y-cy+ry*.48)/(ry*.15))**2),0,1)*.75)
    r=np.random.default_rng(12)
    pores=[]
    for _ in range(90): # the peel's pores
        a,c=cx+r.uniform(-.72,.72)*rx,cy+r.uniform(-.82,.86)*ry
        if ((a-cx)/(rx*.8))**2+((c-cy)/(ry*.88))**2<1: pores.append(ellipse(a,c,2.2,1.8,12))
    A.lay((180,134,34),A.masks(pores,.5)*.45)
    A.lay((112,122,52),A.mask(ellipse(cx+rx*.955,cy-ry*.05,rx*.03,ry*.07))*.85); A.line(pts,color=(112,86,34),width=1.8)
    return A.save('lemon')


NAMES=('fig_seed','sesame','lentil','mulberry','cherry','olive','date','strawberry','lemon')
if sys.argv[2]!='sheet': # "sheet <file>" = all of them on one picture, to look at
    for n in sys.argv[2:]: globals()[n]()
    sys.exit()
arts=[Image.open(f'{OUT}/size_{n}.webp') for n in NAMES]
S=Image.new('RGB',(1560,1500),(250,249,245)); x=y=10; rh=0
for a in arts:
    if x+a.width>1540: x=10; y+=rh+14; rh=0
    S.paste(a,(x,y),a); x+=a.width+20; rh=max(rh,a.height)
N=Image.new('RGB',(1560,520),(38,45,56)); x=10
for n in ('cherry','date','olive','strawberry'):
    i=Image.open(f'{OUT}/size_{n}n.webp'); i=i.resize((i.width*2//3,i.height*2//3)); N.paste(i,(x,10),i); x+=i.width+16
S=S.crop((0,0,1560,y+rh+10)); T=Image.new('RGB',(1560,S.height+420)); T.paste(S,(0,0)); T.paste(N,(0,S.height)); T.save(sys.argv[3])
