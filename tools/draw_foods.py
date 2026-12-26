"""Draws how the foods that can choke are cut or mashed at each age: the whole food crossed out, an arrow, the way it is served.

    python tools/draw_foods.py <folder> [names]          (needs numpy and Pillow; all of them take about a minute)

writes <name>.webp and <name>n.webp (night) there; they go to app/src/main/assets/foods. The names are those of "picture" in
child_foods.json. The owner approved the style on 2026-12-26."""
import sys,math,re,os
import numpy as np
from PIL import Image,ImageDraw,ImageFilter
from concurrent.futures import ProcessPoolExecutor
src=open(os.path.join(os.path.dirname(os.path.abspath(__file__)),'draw_true_sizes.py'),encoding='utf8').read().split("NAMES=(")[0]
OUTDIR=sys.argv[1]; sys.argv0=sys.argv[2:]; sys.argv=['x',OUTDIR]
exec(src)
class Art(Art):
    """The same pencils, working only where there is something to draw: these pictures hold many small things."""
    def lay(s,color,alpha):
        ys=np.flatnonzero(alpha.max(1)>.002); xs=np.flatnonzero(alpha.max(0)>.002)
        if len(ys)==0: return
        q=(slice(ys[0],ys[-1]+1),slice(xs[0],xs[-1]+1)); c=np.array(color,float); al=np.clip(alpha[q],0,1); a0=s.a[q]
        out=al+a0*(1-al); s.rgb[q]=np.where(out[...,None]>1e-4,(c*al[...,None]+s.rgb[q]*(a0*(1-al))[...,None])/np.maximum(out,1e-4)[...,None],s.rgb[q]); s.a[q]=out
    def save(s,name):
        super().save('_'+name)
        for n in ('','n'):
            f=f'{OUT}/size__{name}{n}.webp'; im=Image.open(f).convert('RGBA').resize((760,round(760*H/W)),Image.LANCZOS); os.remove(f)
            im.save(f'{OUT}/{name}{n}.webp',quality=66,alpha_quality=70,method=6)
W,H=880,250
RED=(190,44,52); INK=(44,58,110)
def shade(A,cx,cy,rx,ry):
    old=A.sh; A.shadow(cx,cy,rx,ry); A.sh=np.maximum(old,A.sh)
def solid(A,pts,cx,cy,rx,ry,col,dark,seed,line,angle=52):
    m=A.mask(pts); b=ball(A,cx,cy,rx,ry)
    A.pencil(m,col,b*.6,seed=seed,base=.68,angle=angle); A.pencil(m*np.clip(b*1.6-.5,0,1),dark,b,seed=seed+1,base=.34,angle=angle)
    A.line(pts,color=line,width=1.7); return m
def cross(A,cx,cy,r):
    """Not like this: a red cross, with a little bare paper round it so that it is seen on red food too."""
    lines=[wobble(curve((cx-r,cy-r*k),((cx-r*.3,cy-r*.42*k),(cx+r*.3,cy+r*.22*k),(cx+r,cy+r*k))),.8,i+8) for i,k in enumerate((1,-1))]
    for p in lines: A.line(p,color=(253,250,244),width=15,alpha=.8)
    for i,p in enumerate(lines): A.line(p,color=RED,width=7.5,alpha=.95,seed=i)
def arrow(A,x0,x1,y):
    A.line(wobble(curve((x0,y+4),((x0-30,y-16),(x1+36,y-14),(x1,y))),.4,2),color=INK,width=3.2)
    for d in (-1,1): A.line(curve((x1,y),((x1+5,y+d*4),(x1+12,y+d*10-3),(x1+18,y+d*13-3))),color=INK,width=3.2)
def rot(p,cx,cy,a):
    c,s=math.cos(a),math.sin(a); q=np.asarray(p,float)
    return np.stack([cx+q[:,0]*c-q[:,1]*s,cy+q[:,0]*s+q[:,1]*c],1)
def quarter(A,cx,cy,L,T,a,skin,skind,flesh,fleshd,line,seed,pit=None):
    """A quarter cut lengthwise: two flat faces meeting at a ridge, the skin seen under the lower one."""
    back=curve((-L,0),((-L*.72,-T*.95),(L*.72,-T*.95),(L,0))); ridge=curve((L,0),((L*.5,-T*.12),(-L*.5,-T*.12),(-L,0)))
    f1=np.concatenate([back,ridge]); low=curve((L,0),((L*.72,T*.62),(-L*.72,T*.62),(-L,0))); f2=np.concatenate([ridge[::-1],low])
    under=curve((-L,0),((-L*.74,T*1.18),(L*.74,T*1.18),(L,0))); sk=np.concatenate([low,under])
    shade(A,cx+3,cy+T*.92,L*.95,T*.34)
    for pts,col,b,s in ((f1,flesh,.62,1),(f2,fleshd,.70,3),(sk,skin,.80,5)):
        A.pencil(A.mask(rot(pts,cx,cy,a)),col,np.zeros((A.H,A.W)),seed=seed+s,base=b)
    A.pencil(A.mask(rot(sk,cx,cy,a)),skind,np.zeros((A.H,A.W)),seed=seed+2,base=.12)
    if pit is not None: pit(A,lambda p:rot(p,cx,cy,a))
    A.line(rot(back,cx,cy,a),color=skind,width=2.6); A.line(rot(under,cx,cy,a),color=line,width=1.8)
    A.line(rot(ridge,cx,cy,a),color=line,width=1.1,alpha=.55); A.line(rot(low,cx,cy,a),color=skind,width=1.3,alpha=.7)
def whole_grapes(A):
    cx,cy,rx,ry=728,126,88,62
    shade(A,cx+3,cy+ry*.97,rx*.8,ry*.2)
    pts=wobble(ellipse(cx,cy,rx,ry,p=2.1),.5,4); m=solid(A,pts,cx,cy,rx,ry,(140,74,122),(78,34,76),2,(64,34,62))
    x,y=A.grid(); A.lay((250,232,244),m*np.clip(1-(((x-cx+rx*.42)/(rx*.2))**2+((y-cy+ry*.46)/(ry*.16))**2),0,1)*.7)
    A.line(curve((cx+rx-2,cy),((cx+rx+8,cy-2),(cx+rx+14,cy-8),(cx+rx+20,cy-16))),color=(112,122,62),width=5)
    cross(A,cx,cy,52); arrow(A,604,528,128)

def whole_dates(A):
    cx,cy,rx,ry=722,126,108,50
    shade(A,cx+3,cy+ry*.98,rx*.84,ry*.22)
    pts=wobble(ellipse(cx,cy,rx,ry,p=2.35),1.1,4); solid(A,pts,cx,cy,rx,ry,(156,84,42),(88,44,22),2,(70,38,22),angle=14)
    for u,v,w,k in ((-.7,-.42,.3,.06),(-.4,.1,.62,-.05),(-.6,.5,.2,.05),(.1,-.6,.72,.08)):
        A.line(curve((cx+u*rx,cy+v*ry),((cx+(u+.3)*rx,cy+(v+k)*ry),(cx+(w-.2)*rx,cy+(v+k)*ry),(cx+w*rx,cy+(v+k*.2)*ry))),color=(84,42,22),width=1.8,alpha=.6,taper=True)
    cross(A,cx,cy,50); arrow(A,586,520,128)

def stone(A):
    """The stone, taken out."""
    p=wobble(ellipse(424,196,46,13,p=1.8),.3,6); shade(A,426,208,42,7); solid(A,p,424,196,46,13,(196,160,112),(134,98,60),6,(92,66,40)); A.line(curve((386,196),((405,193),(440,199),(462,196))),color=(100,70,42),width=1.6,alpha=.8)
def date_strips(A):
    for i,(a,b,r) in enumerate(((410,80,-.06),(190,54,.05),(200,122,-.04),(180,192,.05))):
        L,T=94,15; q=ellipse(0,0,L,T,p=3.0)
        pts=rot(wobble(q,1.6,i),a,b,r); shade(A,a+3,b+T*.95,L*.9,T*.42); solid(A,pts,a,b,L,T*1.5,(198,122,62),(136,72,34),10+3*i,(84,46,26),angle=12)
        A.line(rot(curve((-L*.7,2),((-L*.3,-3),(L*.3,5),(L*.7,1))),a,b,r),color=(236,190,130),width=3,alpha=.7)
def whole_carrot(A):
    cx,cy=724,132
    body_=wobble(curve((cx+92,cy-6),((cx+92,cy-40),(cx+60,cy-42),(cx+30,cy-34)),((cx-30,cy-22),(cx-90,cy-6),(cx-122,cy+6)),((cx-90,cy+14),(cx-20,cy+32),(cx+34,cy+34)),((cx+66,cy+36),(cx+92,cy+26),(cx+92,cy-6))),.5,3)
    shade(A,cx,cy+36,100,10)
    for i,(dx,dy) in enumerate(((46,-54),(58,-26),(56,2),(36,-68))):
        A.line(curve((cx+90,cy-6),((cx+100,cy-10+dy*.2),(cx+90+dx*.6,cy+dy*.6),(cx+90+dx*.95,cy+dy))),color=(92,132,62),width=6-i*.6,seed=i,alpha=.9)
    solid(A,body_,cx,cy-6,130,60,(232,126,44),(182,78,22),2,(140,66,28),angle=70)
    for u in (-70,-34,2,40,66): A.line(curve((cx+u,cy-22+abs(u-60)*.08),((cx+u+4,cy-14),(cx+u+5,cy-8),(cx+u+3,cy-3))),color=(150,66,20),width=1.8,alpha=.65)
    cross(A,cx-8,cy,48); arrow(A,586,520,128)

def sticks(A,places,L):
    """Cooked carrot: fingers, or cubes when they are short."""
    for i,(a,b,r) in enumerate(places):
        T,D=15,11
        top=rot([(-L,-T),(L,-T),(L+D,-T-D),(-L+D,-T-D)],a,b,r); front=rot(wobble(np.concatenate([np.stack([np.linspace(-L,L,30),np.full(30,-T)],1),np.stack([np.full(8,L),np.linspace(-T,T,8)],1),np.stack([np.linspace(L,-L,30),np.full(30,T)],1),np.stack([np.full(8,-L),np.linspace(T,-T,8)],1)]),.6,i),a,b,r)
        end=rot([(L,-T),(L+D,-T-D),(L+D,T-D),(L,T)],a,b,r); shade(A,a+6,b+T+1,L*1.02,8); z=np.zeros((A.H,A.W))
        A.pencil(A.mask(top),(250,176,96),z,seed=4*i+2,base=.66); A.pencil(A.mask(front),(240,146,62),z,seed=4*i+3,base=.72); A.pencil(A.mask(end),(206,104,34),z,seed=4*i+4,base=.74)
        for q in (top,end): A.line(np.concatenate([q,q[:1]]),color=(140,72,30),width=1.4,alpha=.8)
        A.line(np.concatenate([front,front[:1]]),color=(140,72,30),width=1.6)
def whole_apple(A):
    cx,cy,rx,ry=728,136,82,78
    pts=wobble(curve((cx,cy-ry*.80),((cx+rx*.3,cy-ry*1.08),(cx+rx,cy-ry*1.0),(cx+rx,cy-ry*.05)),((cx+rx,cy+ry*.6),(cx+rx*.5,cy+ry*1.12),(cx,cy+ry*.92)),((cx-rx*.5,cy+ry*1.12),(cx-rx,cy+ry*.6),(cx-rx,cy-ry*.05)),((cx-rx,cy-ry*1.0),(cx-rx*.3,cy-ry*1.08),(cx,cy-ry*.80))),.5,3)
    shade(A,cx+3,cy+ry*1.0,rx*.8,11); m=solid(A,pts,cx,cy,rx,ry,(168,192,84),(104,136,48),2,(74,92,40))
    x,y=A.grid(); A.lay((255,226,206),m*np.clip(1-(((x-cx+rx*.46)/(rx*.17))**2+((y-cy+ry*.4)/(ry*.24))**2),0,1)*.75)
    A.line(curve((cx,cy-ry*.72),((cx+2,cy-ry*.95),(cx+8,cy-ry*1.2),(cx+16,cy-ry*1.36))),color=(104,76,46),width=5.5)
    cross(A,cx,cy,54); arrow(A,604,528,128)

def apple_slices(A,thick,flesh):
    for i,(a,b,r) in enumerate(((430,70,-.12),(420,132,.02),(430,194,.12))):
        L,T=76,thick; back=curve((-L,0),((-L*.8,-T*1.25),(L*.8,-T*1.25),(L,0))); low=curve((L,0),((L*.45,-T*.28),(-L*.45,-T*.28),(-L,0)))
        q=np.concatenate([back,low]); shade(A,a+3,b+3,L*.9,8); z=np.zeros((A.H,A.W)); A.pencil(A.mask(rot(q,a,b,r)),flesh,z,seed=5*i+2,base=.74)
        A.line(rot(back,a,b,r),color=(128,160,62),width=5.5,alpha=.9); A.line(rot(low,a,b,r),color=(130,104,70),width=1.6)
def grated(A,c1,c2,edge):
    """A soft heap of shreds."""
    g=np.random.default_rng(3); shade(A,170,196,130,16); heap=[]
    for k in range(150):
        u=g.uniform(-1,1); hh=(1-u*u)**.8*96; heap.append((170+u*118,196-g.uniform(0,1)**1.1*hh))
    heap.sort(key=lambda p:p[1])
    for k,(a,b) in enumerate(heap):
        an=g.uniform(-.9,.9); L=g.uniform(13,22); c=c1 if g.random()>.22 else c2
        p=rot(curve((-L,0),((-L*.4,-5),(L*.4,5),(L,0))),a,b,an); A.line(p,color=edge,width=7.4,alpha=.55,seed=k); A.line(p,color=c,width=5,alpha=1,seed=k)

def plate(A,cx,cy,rx):
    ry=rx*.36; shade(A,cx+3,cy+ry*.55,rx*1.0,ry*.75); z=np.zeros((A.H,A.W)); rim=wobble(ellipse(cx,cy,rx,ry),.5,8); A.pencil(A.mask(rim),(238,240,244),z,seed=2,base=.7)
    A.line(rim,color=(92,98,116),width=1.6); A.line(wobble(ellipse(cx,cy-2,rx*.78,ry*.72),.4,9),color=(128,134,150),width=1.1,alpha=.6)
def mash(A,cx,col,dark,cy=176,rx=122,high=62,bits=None,seed=5):
    """Mashed food on a plate: a soft heap with the marks of the fork; [bits] = soft lumps of this colour."""
    plate(A,cx,cy,rx); r=rx*.72; base=cy+rx*.09
    pts=wobble(curve((cx-r,base),((cx-r*1.02,base-high*.5),(cx-r*.62,base-high*.92),(cx-r*.18,base-high)),((cx+r*.2,base-high*1.12),(cx+r*.98,base-high*.7),(cx+r,base)),((cx+r*.7,base+rx*.2),(cx-r*.7,base+rx*.2),(cx-r,base))),2.0,seed)
    m=solid(A,pts,cx,base-high*.4,r,high*.8,col,dark,seed+2,dark)
    for k in range(4):
        y=base-high*.72+k*high*.2; w=r*(.34+.14*k)
        A.line(wobble(curve((cx-w-8,y+5),((cx-w*.4,y-8),(cx+w*.3,y+9),(cx+w,y-2))),.6,k),color=dark,width=2.2,alpha=.5,seed=k)
    if bits:
        g=np.random.default_rng(seed)
        for k in range(9): a,b=cx+g.uniform(-.62,.62)*r,base-g.uniform(.05,.62)*high; q=ellipse(a,b,g.uniform(6,10),g.uniform(4,6),24,g.uniform(0,3)); A.lay(bits,A.mask(q)*.8); A.line(q,color=dark,width=1,alpha=.6)
def balls(A,spots,r,col,dark,line,oval=1.0):
    for i,(a,b) in enumerate(spots):
        shade(A,a+2,b+r*.95,r*.85*oval,r*.24); pts=wobble(ellipse(a,b,r*oval,r),.5,i+3); m=solid(A,pts,a,b,r*oval,r,col,dark,i*3+2,line)
        x,y=A.grid(); A.lay((255,252,232),m*np.clip(1-(((x-a+r*.38*oval)/(r*.24))**2+((y-b+r*.42)/(r*.18))**2),0,1)*.7)
def pressed(A,spots,r,col,dark,line):
    """Each one flattened with a fork: wide and low, burst at the edge, with the marks of the teeth."""
    for i,(a,b) in enumerate(spots):
        shade(A,a+2,b+r*.72,r*1.15,r*.3); pts=wobble(ellipse(a,b,r*1.22,r*.80,120,.08*(-1)**i),3.0,i+20); solid(A,pts,a,b,r*1.22,r,col,dark,i*3+2,line)
        for k in (-.54,-.18,.18,.54): A.line([(a+k*r,b-r*.42),(a+k*r+1,b),(a+k*r,b+r*.42)],color=dark,width=3.4,alpha=.75,seed=i)
def halves(A,spots,r,skin,flesh,line):
    for i,(a,b) in enumerate(spots):
        shade(A,a+2,b+r*.7,r*.95,r*.25); under=np.concatenate([curve((a-r,b),((a-r*.95,b+r*1.05),(a+r*.95,b+r*1.05),(a+r,b)))]); z=np.zeros((A.H,A.W)); face=wobble(ellipse(a,b,r,r*.4),.4,i)
        A.pencil(A.mask(under),skin,z,seed=i+2,base=.8); A.line(under,color=line,width=1.7); A.pencil(A.mask(face),flesh,z,seed=i+3,base=.8); A.line(face,color=line,width=1.5)
        A.line([(a-r*.7,b),(a+r*.7,b)],color=line,width=1,alpha=.4)

GRAPE=((140,74,122),(98,46,92),(214,224,164),(190,204,136),(70,60,70)); FOUR=((395,72,-.10),(170,66,.09),(385,182,.07),(160,184,-.08))
DATE=((156,84,42),(88,44,22)); ORANGE=((240,146,62),(168,84,30)); GREEN=((142,182,84),(84,122,48)); BEIGE=((230,202,142),(160,124,72))
def quarters(A,c,L=92,T=44):
    for i,(a,b,r) in enumerate(FOUR): quarter(A,a,b,L,T,r,*c,10*i+2)
def grapes_mashed():
    A=Art(W,H); whole_grapes(A)
    # the same quarters, pressed a little: lower, with the marks of the fork
    quarters(A,GRAPE,96,30)
    for i,(a,b,r) in enumerate(FOUR):
        for k in (-34,-6,22,48): A.line(curve((a+k-4,b-12),((a+k-2,b-5),(a+k+2,b+5),(a+k+4,b+12))),color=(120,136,72),width=2.2,alpha=.7,seed=i)
    return A
def grapes_quarters(): A=Art(W,H); whole_grapes(A); quarters(A,GRAPE); return A
def dates_paste(): A=Art(W,H); whole_dates(A); stone(A); mash(A,200,*DATE,high=66); return A
def dates_strips(): A=Art(W,H); whole_dates(A); stone(A); date_strips(A); return A
def dates_pieces():
    A=Art(W,H); whole_dates(A); stone(A); g=np.random.default_rng(4)
    for i,(a,b) in enumerate(((90,66),(168,58),(250,70),(330,60),(420,82),(112,128),(196,122),(282,130),(362,134),(86,190),(166,186),(248,194),(326,196))):
        q=wobble(ellipse(a,b,24,16,60,g.uniform(-.5,.5),p=3.2),1.4,i); shade(A,a+2,b+15,22,6); solid(A,q,a,b,24,18,(198,122,62),(136,72,34),3*i+2,(84,46,26))
        A.line(curve((a-13,b+1),((a-5,b-4),(a+4,b+4),(a+13,b))),color=(236,190,130),width=2.6,alpha=.7)
    return A
def whole_olive(A):
    cx,cy,rx,ry=728,128,86,58; shade(A,cx+3,cy+ry*.97,rx*.8,ry*.2); pts=wobble(ellipse(cx,cy,rx,ry,p=2.12),.5,4); m=solid(A,pts,cx,cy,rx,ry,(150,160,70),(84,98,38),2,(66,72,44))
    x,y=A.grid(); A.lay((248,248,214),m*np.clip(1-(((x-cx+rx*.42)/(rx*.2))**2+((y-cy+ry*.46)/(ry*.15))**2),0,1)*.75); A.lay((78,70,36),A.mask(ellipse(cx+rx*.9,cy,4,7))*.8)
    cross(A,cx,cy,50); arrow(A,604,528,128)
def olives_quarters():
    A=Art(W,H); whole_olive(A)
    def hollow(A,at): # where the stone was
        q=at(curve((-40,-3),((-24,-13),(24,-13),(40,-3)),((24,10),(-24,10),(-40,-3)))); A.lay((150,146,84),A.mask(q)*.8); A.line(q,color=(96,98,52),width=1.2,alpha=.7)
    for i,(a,b,r) in enumerate(((402,62,-.10),(214,58,.09),(116,170,-.08))): quarter(A,a,b,78,38,r,(150,160,70),(96,108,44),(222,220,160),(204,204,138),(66,72,44),10*i+2,hollow)
    quarter(A,292,166,78,38,.06,(150,160,70),(96,108,44),(222,220,160),(204,204,138),(66,72,44),42,hollow)
    stone(A); return A
FLESH=(246,232,184); SHRED=((248,234,188),(196,206,128),(150,122,80))
def apple_mash(): A=Art(W,H); whole_apple(A); mash(A,420,(236,214,144),(168,134,72),rx=98,high=52); grated(A,*SHRED); return A
def apple_cooked(): A=Art(W,H); whole_apple(A); apple_slices(A,44,(236,208,136)); grated(A,*SHRED); return A
def apple_thin(): A=Art(W,H); whole_apple(A); apple_slices(A,30,FLESH); grated(A,*SHRED); return A
def carrot_soft(): A=Art(W,H); whole_carrot(A); sticks(A,((400,70,-.05),(410,132,.06),(396,194,-.03)),84); mash(A,162,*ORANGE); return A
CUBES=tuple((x+(24 if j%2 else 0),62+j*60,(-1)**(i+j)*.06) for j in range(3) for i,x in enumerate((90,176,262,348,434)))
def carrot_cubes(): A=Art(W,H); whole_carrot(A); sticks(A,CUBES,17); return A
def carrot_grated(): A=Art(W,H); whole_carrot(A); sticks(A,((372,76,.05),(446,84,-.05),(362,138,-.06),(436,146,.05),(376,200,.04),(450,206,-.04)),17); grated(A,(244,156,76),(228,126,50),(160,80,32)); return A
def small_tomato(A):
    cx,cy,r=728,134,66; shade(A,cx+3,cy+r*.97,r*.8,r*.2); pts=wobble(ellipse(cx,cy,r,r*.96),.5,4); m=solid(A,pts,cx,cy,r,r,(228,92,62),(158,38,36),2,(116,38,34))
    x,y=A.grid(); A.lay((255,236,222),m*np.clip(1-(((x-cx+r*.42)/(r*.2))**2+((y-cy+r*.42)/(r*.18))**2),0,1)*.75)
    for k,t in enumerate((-2.7,-2.1,-1.5,-.95,-.4)): A.line(curve((cx,cy-r*.84),((cx+math.cos(t)*12,cy-r*.84+math.sin(t)*6),(cx+math.cos(t)*24,cy-r*.8+math.sin(t)*10),(cx+math.cos(t)*36,cy-r*.72+math.sin(t)*12))),color=(92,132,62),width=6,seed=k,taper=True)
    cross(A,cx,cy+2,48); arrow(A,604,528,128)
def tomato_soft():
    A=Art(W,H); small_tomato(A); z=np.zeros((A.H,A.W))
    for i,(a,b) in enumerate(((430,78),(384,150),(456,198))): # slices of a large one, without the skin
        q=wobble(ellipse(a,b,66,34),1,i); shade(A,a+3,b+27,62,12); A.pencil(A.mask(q),(232,112,84),z,seed=3*i+2,base=.76); A.line(q,color=(168,64,48),width=1.7)
        for k in range(5): t=k*2*math.pi/5+.3; p=ellipse(a+math.cos(t)*36,b+math.sin(t)*18,13,7,30,t*.5); A.lay((246,186,120),A.mask(p)*.8); A.line(p,color=(190,92,58),width=1.1,alpha=.7)
    mash(A,172,(214,84,54),(146,42,32),high=44); return A
def tomato_quarters(): A=Art(W,H); small_tomato(A); quarters(A,((228,92,62),(170,48,40),(244,170,120),(236,142,98),(116,38,34)),80,46); return A
def whole_peas(A): balls(A,((694,104),(764,112),(724,162)),32,(150,192,88),(86,128,48),(66,96,42)); cross(A,728,130,56); arrow(A,604,528,128)
def peas_mash(): A=Art(W,H); whole_peas(A); mash(A,300,*GREEN,rx=140,high=70,bits=(168,204,112)); return A
SPOTS=((110,66),(240,60),(370,70),(480,76),(170,130),(306,134),(430,140),(110,194),(244,200),(376,206))
def peas_pressed(): A=Art(W,H); whole_peas(A); pressed(A,[(a*.96+4,b) for a,b in SPOTS],30,*GREEN,(66,96,42)); return A
def whole_chickpeas(A):
    balls(A,((694,104),(766,112),(724,164)),34,(228,196,132),(164,122,68),(112,82,48),1.05)
    for a,b in ((694,104),(766,112),(724,164)): A.line(curve((a+6,b-4),((a+12,b+2),(a+12,b+12),(a+6,b+20))),color=(140,102,58),width=2,alpha=.7)
    cross(A,730,132,58); arrow(A,604,528,128)
def chickpeas_mash(): A=Art(W,H); whole_chickpeas(A); mash(A,300,*BEIGE,rx=140,high=60); return A
def chickpeas_pressed(): A=Art(W,H); whole_chickpeas(A); pressed(A,[(a*.96+4,b) for a,b in SPOTS],31,*BEIGE,(112,82,48)); return A
def chickpeas_halves(): A=Art(W,H); whole_chickpeas(A); pressed(A,((330,64),(424,124),(330,188)),31,*BEIGE,(112,82,48)); halves(A,((90,62),(190,70),(130,126),(234,130),(90,186),(192,192)),34,(222,188,122),(246,226,172),(112,82,48)); return A
def whole_peanuts(A):
    for i,(cx,cy,a) in enumerate(((708,96,-.25),(752,168,.2))):
        q=curve((-66,0),((-66,-34),(-28,-36),(-6,-20)),((16,-30),(62,-34),(64,0)),((62,34),(16,30),(-6,20)),((-28,36),(-66,34),(-66,0))); p=rot(wobble(q,.8,i),cx,cy,a); shade(A,cx+2,cy+32,58,9); solid(A,p,cx,cy,66,34,(222,178,112),(156,108,58),4*i+2,(108,74,42))
        for u in (-46,-28,-8,14,34,50): A.line(rot(curve((u,-18),((u+4,-8),(u+4,8),(u,18))),cx,cy,a),color=(146,100,56),width=1.5,alpha=.6)
    cross(A,730,132,62); arrow(A,604,528,128)
def puddle(A,cx,cy,rx,col,dark):
    q=wobble(ellipse(cx,cy,rx,rx*.24),2,6); A.pencil(A.mask(q),col,np.zeros((A.H,A.W)),seed=3,base=.8); A.line(q,color=dark,width=1.6)
    A.line(wobble(curve((cx-rx*.6,cy+2),((cx-rx*.2,cy-rx*.16),(cx+rx*.3,cy+rx*.16),(cx+rx*.62,cy-3))),.6,3),color=dark,width=2.2,alpha=.5); A.line(curve((cx-rx*.5,cy-rx*.1),((cx-rx*.3,cy-rx*.16),(cx-rx*.1,cy-rx*.17),(cx+rx*.1,cy-rx*.16))),color=(255,240,206),width=4,alpha=.75)
def peanut_thin():
    A=Art(W,H); whole_peanuts(A); cx,cy=300,92; z=np.zeros((A.H,A.W)); shade(A,cx+4,206,110,14) # a bowl of thinned smooth butter
    b=wobble(curve((cx-150,cy),((cx-140,cy+88),(cx-70,cy+112),(cx,cy+112)),((cx+70,cy+112),(cx+140,cy+88),(cx+150,cy))),.5,3); solid(A,np.concatenate([b,[(cx-150,cy)]]),cx,cy+40,150,100,(214,222,236),(146,160,188),4,(82,92,118))
    rim=wobble(ellipse(cx,cy,150,42),.5,4); A.pencil(A.mask(rim),(236,240,246),z,seed=3,base=.8); A.line(rim,color=(82,92,118),width=1.8); puddle(A,cx,cy+4,126,(214,160,92),(142,92,46)); return A
def peanut_bread():
    A=Art(W,H); whole_peanuts(A); cx,cy=300,124; z=np.zeros((A.H,A.W)); shade(A,cx+4,cy+76,170,16)
    top=curve((-160,-30),((-176,-74),(-90,-82),(0,-74)),((90,-82),(176,-74),(160,-30)),((152,0),(152,30),(156,62)),((60,72),(-60,72),(-156,62)),((-152,30),(-152,0),(-160,-30)))
    crust=rot(wobble(top,.8,3),cx,cy+8,0); solid(A,crust,cx,cy+8,170,84,(190,124,66),(126,74,36),2,(96,58,32)); face=rot(wobble(top*np.array([.95,.93]),.8,4),cx,cy-2,0); A.pencil(A.mask(face),(248,232,196),z,seed=4,base=.84); A.line(face,color=(170,120,72),width=1.3,alpha=.8)
    sp=rot(wobble(top*np.array([.80,.72]),3,5),cx,cy-2,0); A.pencil(A.mask(sp),(222,176,112),z,seed=5,base=.62); A.line(sp,color=(170,116,62),width=1.3,alpha=.7)
    for k in range(4): A.line(wobble(curve((cx-104,cy-38+k*22),((cx-40,cy-50+k*22),(cx+36,cy-24+k*22),(cx+104,cy-40+k*22))),.6,k),color=(176,120,66),width=2,alpha=.45)
    return A
def whole_nuts(A):
    q=curve((-70,0),((-60,-34),(10,-44),(62,-8)),((68,-2),(68,4),(62,10)),((10,44),(-60,34),(-70,0)))
    for i,(cx,cy,a) in enumerate(((704,92,-.2),(756,168,.24))):
        p=rot(wobble(q,.6,i),cx,cy,a); shade(A,cx+2,cy+34,56,9); solid(A,p,cx,cy,68,38,(176,104,56),(110,58,30),4*i+2,(82,46,28),angle=10)
        for v in (-18,-6,6,18): A.line(rot(curve((-56,v*.7),((-20,v*1.2),(20,v*1.1),(52,v*.3))),cx,cy,a),color=(104,56,30),width=1.4,alpha=.55)
    cross(A,730,130,62); arrow(A,604,528,128)
def almonds_ground():
    A=Art(W,H); whole_nuts(A); cx=300; plate(A,cx,184,150); g=np.random.default_rng(2)
    p=wobble(curve((cx-112,192),((cx-70,176),(cx-34,96),(cx,92)),((cx+34,94),(cx+72,176),(cx+112,192)),((cx+60,214),(cx-60,214),(cx-112,192))),2.4,4); m=solid(A,p,cx,150,110,70,(232,206,160),(176,136,88),2,(146,108,68))
    x,y=A.grid(); dots=[ellipse(cx+u*100,204-v*100,2.2,1.8,10) for u,v in zip(g.uniform(-1,1,420),g.uniform(0,1,420)) if v<(1-abs(u))**.8]
    A.lay((150,98,56),A.masks(dots,.4)*.75); A.lay((150,98,56),A.masks([ellipse(cx+u*132,198+v*18,2,1.6,10) for u,v in zip(g.uniform(-1,1,40),g.uniform(-1,1,40))],.4)*.7); return A

NAMES=('dates_paste','dates_strips','dates_pieces','olives_quarters','apple_mash','apple_cooked','apple_thin','grapes_mashed','grapes_quarters','carrot_soft','carrot_cubes','carrot_grated','tomato_soft','tomato_quarters','peas_mash','peas_pressed','chickpeas_mash','chickpeas_pressed','chickpeas_halves','peanut_thin','peanut_bread','almonds_ground')
def make(n): globals()[n]().save(n)
if __name__=='__main__':
    with ProcessPoolExecutor(6) as pool: list(pool.map(make,sys.argv0 or NAMES))
