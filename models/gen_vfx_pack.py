# Tự vẽ texture + model VFX. Chạy từ thư mục gốc dự án: python3 models/gen_vfx_pack.py
import json, os, shutil
import numpy as np
from PIL import Image, ImageDraw, ImageFilter

ROOT="build-vfx"; shutil.rmtree(ROOT,ignore_errors=True)
TEX=ROOT+"/assets/tutienvfx/textures/item"; MOD=ROOT+"/assets/tutienvfx/models/item"
os.makedirs(TEX); os.makedirs(MOD)
rng=np.random.default_rng(7)

def ghi(p,o):
    os.makedirs(os.path.dirname(p),exist_ok=True); json.dump(o,open(p,"w"))
def luoi(n=128):
    a=(np.arange(n)+.5)/n*2-1; x,y=np.meshgrid(a,-a); return x,y
def nhieu(n,k):
    im=Image.fromarray((rng.random((k,k))*255).astype(np.uint8)).resize((n,n),Image.BICUBIC)
    return np.asarray(im,float)/255
def lop(layers,n=128):
    """layers: (alpha 0..1, màu RGB) chồng từ dưới lên."""
    rgb=np.zeros((n,n,3)); al=np.zeros((n,n))
    for a,c in layers:
        a=np.clip(a,0,1); ra=a+al*(1-a); t=np.where(ra>0,a/np.maximum(ra,1e-6),0)[...,None]
        rgb=rgb*(1-t)+np.array(c)*t; al=ra
    return Image.fromarray(np.dstack([rgb,al*255]).astype(np.uint8),"RGBA")
def g(d,w): return np.exp(-(d/w)**2)
def hat_pixel(im):
    """Thêm các cụm pixel nhỏ lấy màu từ chính hiệu ứng, không phủ quầng mờ lớn."""
    src=np.asarray(im.convert("RGBA"))
    ys,xs=np.where(src[:,:,3]>96)
    if len(xs)==0: return im
    layer=Image.new("RGBA",im.size)
    px=layer.load()
    for _ in range(56):
        i=int(rng.integers(len(xs))); x,y=int(xs[i]),int(ys[i])
        base=src[y,x,:3].astype(float)
        hi=np.clip(base*.42+255*.58,0,255).astype(int)
        dim=np.clip(base*.7,0,255).astype(int)
        # Các nhánh 1 px, đôi lúc ghép thành cụm 2 px như mảnh năng lượng.
        dx=int(rng.integers(-4,5)); dy=int(rng.integers(-4,5))
        points=((dx,dy,hi,235),(dx+1,dy,base,210),(dx,dy+1,dim,190))
        for ox,oy,col,alpha in points:
            xx,yy=x+ox,y+oy
            if 0<=xx<im.width and 0<=yy<im.height and rng.random()<.78:
                px[xx,yy]=(*map(int,col),alpha)
        if rng.random()<.34:
            ox=int(rng.integers(-8,9)); oy=int(rng.integers(-8,9))
            xx,yy=x+ox,y+oy
            if 0<=xx<im.width and 0<=yy<im.height:
                px[xx,yy]=(255,255,255,210)
    return Image.alpha_composite(im.convert("RGBA"),layer)
def luu(ten,frames,tg=2):
    if len(frames)==1:
        frames=frames*8
    n=frames[0].width
    s=Image.new("RGBA",(n,n*len(frames)))
    for i,f in enumerate(frames):
        a=np.asarray(f.convert("RGBA"),float)
        yy,xx=np.mgrid[0:n,0:n]
        phase=i*2*np.pi/len(frames)
        sweep=np.sin(phase)*.85+yy/n*.24
        glint=np.exp(-((xx/n*2-1-sweep)/.09)**2)*np.asarray(a[:,:,3]>0)
        rgb=np.clip(a[:,:,:3]*(.88+.12*np.sin(phase+yy/n*np.pi*2)[:,:,None])
                    +glint[:,:,None]*38,0,255)
        shimmer=Image.fromarray(np.dstack([rgb,a[:,:,3]]).astype(np.uint8),"RGBA")
        s.paste(hat_pixel(shimmer),(0,n*i))
    s.save(f"{TEX}/{ten}.png")
    ghi(f"{TEX}/{ten}.png.mcmeta",{"animation":{"frametime":tg,"interpolate":True}})

# ---------- hình phẳng ----------
def luoi_liem(ten,loi,ria,quang,day):
    fr=[]
    for f in range(4):
        x,y=luoi()
        ngoai=np.hypot(x,y+.35)-1.05                    # cung lồi về phía trước (+y)
        trong=np.hypot(x,y+.35+day)-1.05
        than=np.clip(-ngoai*18,0,1)*np.clip(trong*18,0,1)
        mo=np.clip(1.15-np.abs(x)**3,0,1)*np.clip((y+.45)*3,0,1)   # hai đầu nhọn
        nh=nhieu(128,24)
        vet=g(np.sin((np.hypot(x,y+.35+day*.5))*38+f*1.6),.35)*than*nh
        fr.append(lop([(g(ngoai,.09)*mo*.48*(.7+nh*.6),quang),(than*mo,loi),(vet*mo*.8,quang),
                       (g(ngoai,.035)*mo,ria),(g(trong,.025)*than.clip(0,1)*mo+g(trong,.02)*mo*(ngoai<0),ria)]))
    luu(ten,fr,1)
luoi_liem("cat_the_gioi",(6,0,10),(255,250,255),(210,20,90),.34)
luoi_liem("cat_nho",(235,245,255),(255,255,255),(130,70,255),.14)
luoi_liem("vet_bang",(70,160,240),(240,255,255),(120,220,255),.40)

def vong(ten,loi,quang):
    x,y=luoi(); r=np.hypot(x,y); a=np.arctan2(y,x); nh=nhieu(128,32)
    tia=g(np.sin(a*36+nh*6),.25)*g(r-.72,.13)
    vach=(g(np.sin(a*24),.09)*g(r-.84,.018))+(g(np.sin(a*12),.08)*g(r-.66,.014))
    runes=g(np.sin(a*18+r*90),.14)*g(r-.78,.025)
    luu(ten,[lop([(g(r-.8,.09)*.28,quang),(tia*.45,quang),(vach*.72,quang),
                  (runes*.8,loi),(g(r-.84,.014),loi),(g(r-.68,.009)*.65,loi)])])
vong("vong_trang",(255,255,255),(255,190,80)); vong("vong_bang",(245,255,255),(60,170,255)); vong("vong_ko",(240,220,255),(130,40,230))

def chop(ten,loi,quang):
    x,y=luoi(); r=np.hypot(x,y); a=np.arctan2(y,x); sao=0
    for n,l,w in ((4,.98,.035),(12,.7,.09)):
        d=np.abs(np.sin(a*n/2+(n>4)*.4))*r
        sao=sao+g(d,w*np.clip(1-r/l,0,1)+1e-3)*np.clip(1-r/l,0,1)**.4
    luu(ten,[lop([(g(r,.42)*.8,quang),(sao,quang),(sao**2,loi),(g(r,.17),loi)])])
chop("chop_vang",(255,255,245),(255,150,40)); chop("chop_bang",(255,255,255),(80,190,255)); chop("chop_ko",(255,255,255),(160,60,255))

def nut(ten,mau,quang):
    im=Image.new("L",(128,128)); d=ImageDraw.Draw(im)
    for i in range(11):
        a=i*2*np.pi/11+rng.uniform(-.2,.2); p=np.array([64.,64.]); w=5
        for s in range(7):
            a+=rng.uniform(-.55,.55); q=p+np.array([np.cos(a),np.sin(a)])*rng.uniform(6,11)
            d.line([*p,*q],fill=255,width=max(1,w))
            if s in(2,4): d.line([*q,*(q+np.array([np.cos(a+1),np.sin(a+1)])*10)],fill=200,width=1)
            p=q; w-=1 if s%2 else 0
    m=np.asarray(im,float)/255
    sang=np.asarray(im.filter(ImageFilter.GaussianBlur(4)),float)/255
    luu(ten,[lop([(sang*2.2,quang),(m,(15,5,5)),(np.asarray(im.filter(ImageFilter.MinFilter(3)),float)/255,mau)])])
nut("nut_do",(255,190,60),(255,60,20)); nut("nut_ko",(220,180,255),(110,20,200))

def tuyet(ten):
    fr=[]
    for f in range(6):
        im=Image.new("L",(128,128)); d=ImageDraw.Draw(im)
        for i in range(6):
            a=i*np.pi/3+f*np.pi/18; u=np.array([np.cos(a),np.sin(a)]); c=np.array([64,64])
            d.line([*c,*(c+u*56)],fill=255,width=4)
            for k,l in ((20,14),(34,18),(47,9)):
                for s in(-1,1):
                    b=a+s*.9; q=c+u*k; d.line([*q,*(q+np.array([np.cos(b),np.sin(b)])*l)],fill=255,width=2)
        d.regular_polygon((64,64,13),6,outline=255,width=2)
        m=np.asarray(im,float)/255; s=np.asarray(im.filter(ImageFilter.GaussianBlur(5)),float)/255
        fr.append(lop([(s*1.8,(60,170,255)),(m,(225,250,255))]))
    luu(ten,fr,2)
tuyet("bong_tuyet")

def khung():  # lớp băng "đóng khung hình": viền tinh thể, vết rạn, vạch kim đồng hồ
    fr=[]
    for f in range(4):
        x,y=luoi(); bx=np.maximum(np.abs(x),np.abs(y)); r=np.hypot(x,y); a=np.arctan2(y,x)
        nh=nhieu(128,18); ria=np.clip((bx-.62+(nh-.5)*.35)*4,0,1)
        vach=g(np.sin(a*6),.12)*((r>.34)&(r<.46))
        quet=g((x+y)-(-2+f*1.33),.12)
        fr.append(lop([(ria*.55,(140,210,255)),(g(bx-.94,.025),(240,255,255)),(ria*g(np.sin(nh*30),.18),(255,255,255)),
                       (g(r-.48,.014)+vach,(230,250,255)),(quet*.35,(255,255,255))]))
    luu("khung_bang",fr,3)
khung()

def la_chan():
    fr=[]
    for f in range(6):
        x,y=luoi(); q=np.abs(x); h=np.maximum(q*.866+np.abs(y)*.5,np.abs(y))  # lục giác
        r=np.hypot(x,y); trong=(h<.9)
        fr.append(lop([(trong*(.12+.35*h**3),(120,60,255)),(trong*g(np.sin(r*16-f*np.pi/3),.3)*.35,(180,140,255)),
                       (g(h-.9,.03),(235,220,255)),(g(h-.68,.01)*.8,(190,150,255))]))
    luu("tam_chan",fr,2)
la_chan()

# ---------- vũ khí băng (vẽ lớn 4x rồi thu nhỏ cho nét) ----------
def vu_khi(ten,ve):
    S=1024; im=Image.new("RGBA",(S,S)); ve(ImageDraw.Draw(im),S//2)
    sang=im.getchannel("A").filter(ImageFilter.GaussianBlur(18))
    q=Image.new("RGBA",(S,S),(70,180,255,0)); q.putalpha(sang.point(lambda v:min(255,int(v*.9))))
    base=Image.alpha_composite(q,im).resize((256,256),Image.LANCZOS)
    luu(ten,[base],1)
V,D,X,N,T=(10,35,90,255),(30,90,185,255),(70,170,240,255),(170,232,255,255),(255,255,255,255)
def kiem(d,m):
    d.polygon([(m,10),(m+105,170),(m+88,700),(m-88,700),(m-105,170)],fill=X,outline=V,width=10)
    d.polygon([(m,10),(m-105,170),(m-88,700),(m,700)],fill=N)
    d.polygon([(m,60),(m+30,190),(m+20,680),(m-20,680),(m-30,190)],fill=D)
    for y in range(220,650,85):   # cổ tự
        d.line([(m-16,y),(m+14,y+25),(m-14,y+45),(m+16,y+65)],fill=T,width=7)
    for s in(-1,1):
        d.line([(m,18),(m+s*96,172),(m+s*80,690)],fill=T,width=9)
        d.polygon([(m,690),(m+s*270,640),(m+s*200,715),(m+s*290,775),(m+s*130,760),(m,800)],fill=D,outline=V,width=8)
        d.polygon([(m+s*40,715),(m+s*230,668),(m+s*140,735)],fill=N)
    d.polygon([(m,690),(m+52,745),(m,800),(m-52,745)],fill=T,outline=D,width=8)
    d.rectangle([m-32,795,m+32,945],fill=V)
    for y in range(805,940,30): d.line([(m-32,y+22),(m+32,y)],fill=X,width=9)
    d.polygon([(m,930),(m+62,970),(m,1015),(m-62,970)],fill=X,outline=V,width=8)
def thuong(d,m):
    d.rectangle([m-16,300,m+16,990],fill=D,outline=V,width=5); d.line([(m-6,310),(m-6,980)],fill=N,width=7)
    for y in range(420,930,70): d.line([(m-18,y),(m+18,y+40)],fill=T,width=9)
    d.polygon([(m,6),(m+78,190),(m+30,330),(m-30,330),(m-78,190)],fill=X,outline=V,width=9)
    d.polygon([(m,6),(m-78,190),(m-30,330),(m,330)],fill=N); d.line([(m,25),(m,320)],fill=T,width=9)
    for s in(-1,1):
        d.polygon([(m+s*20,300),(m+s*135,200),(m+s*105,300),(m+s*150,360),(m+s*25,385)],fill=X,outline=V,width=7)
        d.line([(m+s*24,315),(m+s*122,222)],fill=T,width=7)
    d.polygon([(m,945),(m+38,985),(m,1020),(m-38,985)],fill=N,outline=V,width=6)
vu_khi("kiem_bang",kiem); vu_khi("thuong_bang",thuong)

# ---------- texture khối cho bàn tay ----------
def da(ten,nen,vien,mach):
    x,y=luoi(64); n1=nhieu(64,8); n2=nhieu(64,16)
    e=np.maximum(np.abs(x),np.abs(y))
    sao=(rng.random((64,64))>.985)*1.0
    luu(ten,[lop([(np.ones((64,64)),nen),(n1*.6,vien),(g(n2-.5,.035),mach),
                  (sao,(255,255,255)),(np.clip((e-.82)*6,0,1),mach)],64)])
da("da_ko",(20,5,50),(90,30,170),(205,150,255))
da("da_dam",(150,20,15),(255,120,30),(255,235,170))


# ---------- đợt 2: trận đồ, tia sét, cầu lửa, cổng xoáy, cánh, tim, cột sáng ----------
def tran_do(ten,mau,quang,canh):
    S=1024; im=Image.new("L",(S,S)); d=ImageDraw.Draw(im); m=S/2
    P=lambda a,r:(m+np.cos(a)*r,m+np.sin(a)*r)
    for r,w in ((495,12),(455,5),(330,8),(150,8)): d.ellipse([m-r,m-r,m+r,m+r],outline=255,width=w)
    for i in range(canh): d.line([P(i*2*np.pi/canh,455),P((i+canh//2-1)*2*np.pi/canh,455)],fill=255,width=7)
    for i in range(36):   # cổ tự giữa hai vành
        a=i*np.pi/18; pts=[P(a+rng.uniform(-.05,.05),rng.uniform(462,488)) for _ in range(4)]; d.line(pts,fill=255,width=5)
    for i in range(canh):
        x,y=P(i*2*np.pi/canh,330); d.ellipse([x-34,y-34,x+34,y+34],outline=255,width=6); d.ellipse([x-9,y-9,x+9,y+9],fill=255)
    im=im.resize((256,256),Image.LANCZOS); a=np.asarray(im,float)/255
    sh=np.asarray(im.filter(ImageFilter.GaussianBlur(6)),float)/255
    luu(ten,[lop([(sh*2,quang),(a,mau)],256)])
def set_(ten,quang):
    fr=[]
    for f in range(4):
        im=Image.new("L",(256,256)); d=ImageDraw.Draw(im); pts=[(128,0)]
        for i in range(1,12): pts.append((128+rng.uniform(-30,30),i*256/12))
        pts.append((128,256)); d.line(pts,fill=255,width=4)
        d.line(pts,fill=255,width=1)
        for x,y in pts[2:10:2]:
            s=rng.choice((-1,1)); d.line([(x,y),(x+s*24,y+12),(x+s*33,y+31),(x+s*49,y+39)],fill=220,width=2)
        a=np.asarray(im,float)/255; sh=np.asarray(im.filter(ImageFilter.GaussianBlur(4)),float)/255
        fr.append(lop([(sh*.8,quang),(a*.55,quang),(a,(255,255,255))],256))
    luu(ten,fr,1)
def cau_lua(ten):
    fr=[]
    for f in range(6):
        x,y=luoi(); r=np.hypot(x,y); a=np.arctan2(y,x); nh=nhieu(128,14)
        xoay=np.sin(a*4.5+r*13-f*.85)*.055+np.sin(a*9-r*17+f*.55)*.025
        vong=g(r-(.48+xoay),.035)
        soi=g(np.sin(a*7+r*21-f*.8),.2)*g(r-(.34+xoay*.8),.085)
        canh=g(np.sin(a*11-r*18+f),.16)*g(r-(.62+xoay),.09)
        hot=g(r,.105)
        hat=g(np.sin(a*17+f+r*30),.13)*g(r-.72,.11)
        fr.append(lop([(canh*.35,(190,24,5)),(vong*.55,(255,65,8)),
                       (soi*.55,(255,115,18)),(hat*.45,(255,190,45)),
                       (vong**3*.8,(255,195,55)),(hot*.72,(255,235,170)),
                       (g(r,.045)*.55,(255,255,245))]))
    luu(ten,fr,1)
def cong_xoay(ten,mau,quang):
    fr=[]
    for f in range(8):
        x,y=luoi(); r=np.hypot(x,y); a=np.arctan2(y,x)
        xoan=g(np.sin(a*2.2+r*11-f*np.pi/4),.22)*np.clip((.91-r)*7,0,1)
        vach=g(np.sin(a*18+r*22-f*.35),.2)*g(r-.76,.11)
        loi=g(np.sin(a*2+r*7-f*np.pi/4),.16)*g(r-.42,.035)
        tam=g(r-.2,.018)*(0.55+0.45*np.sin(a*5-f))
        fr.append(lop([(xoan*.42,quang),(vach*.65,quang),(g(r-.88,.018),mau),
                       (xoan**3*.72,mau),(loi*.8,mau),(tam*.7,mau)]))
    luu(ten,fr,1)
def canh_(ten,mau,quang):
    S=1024; im=Image.new("L",(S,S)); d=ImageDraw.Draw(im)
    for s in(-1,1):
        for i in range(11):
            goc=np.array([512+s*(30+i*26),520-np.sin(i/10*np.pi*.8)*250]); a=np.pi/2-s*(.15+i*.13); l=200+i*13
            u=np.array([np.cos(a),np.sin(a)]); n=np.array([-u[1],u[0]])*34
            d.polygon([tuple(goc),tuple(goc+u*l*.45+n),tuple(goc+u*l),tuple(goc+u*l*.45-n)],fill=150+i*9,outline=255)
    im=im.resize((256,256),Image.LANCZOS); a=np.asarray(im,float)/255
    sh=np.asarray(im.filter(ImageFilter.GaussianBlur(7)),float)/255
    luu(ten,[lop([(sh*1.6,quang),(a,mau)],256)])
def tim_(ten):
    x,y=luoi(); X=x*1.25; Y=y*1.25+.1; h=(X*X+Y*Y-1)**3-X*X*Y**3
    trong=np.clip(-h*25,0,1)
    luu(ten,[lop([(g(np.hypot(x,y),.85)*.4,(255,30,40)),(trong,(190,0,25)),(trong*g(np.hypot(x+.28,y-.25),.22),(255,150,150)),(np.clip(trong-np.asarray(Image.fromarray((trong*255).astype(np.uint8)).filter(ImageFilter.MinFilter(5)),float)/255,0,1),(255,220,220))])])
def cot(ten,quang):
    x,y=luoi(); nh=np.asarray(Image.fromarray((rng.random((1,32))*255).astype(np.uint8)).resize((128,128),Image.BICUBIC),float)/255
    mo=np.clip((1-np.abs(y))*3,0,1)
    soi=0
    for i in range(7):
        lech=np.sin(y*18+i*2.1)*(.025+i*.009)
        soi+=g(x-lech,.009+i%3*.004)*mo*(.35+nh*.9)
    diem=g(np.sin(y*34+nh*18),.13)*g(x,.26)*mo
    luu(ten,[lop([(soi*.55,quang),(diem*.45,quang),(g(x,.018)*mo*.55,(255,220,110)),
                  (g(x,.006)*mo,(255,255,240))])])
def phu_van(ten):
    x,y=luoi(); r=np.hypot(x,y); a=np.arctan2(y,x); fr=[]
    for f in range(8):
        q=a+f*np.pi/32
        vien=g(np.sin(q*8),.035)*np.clip((.9-r)*12,0,1)*((r>.42)&(r<.88))
        van=g(np.sin(q*20+r*95-f*.9),.16)*g(r-.65,.12)
        ngoc=g(np.sin(q*8+np.pi/8),.045)*g(r-.43,.025)
        ranh=g(np.sin(q*16-r*44+f*.4),.15)*g(r-.25,.04)
        tia=g(np.sin(q*8+f*.3),.06)*g(r-.18,.13)
        fr.append(lop([(g(r-.9,.015),(255,210,90)),(vien*.55,(180,80,255)),
                       (van*.65,(190,110,255)),(ngoc,(255,225,140)),
                       (ranh*.8,(120,45,230)),(tia*.65,(255,240,190)),
                       (g(r-.12,.015),(255,255,245))]))
    luu(ten,fr,1)
def vuot_sang(ten,mau,quang):
    x,y=luoi(); fr=[]
    for f in range(8):
        X=x*np.cos(.24)-y*np.sin(.24); Y=x*np.sin(.24)+y*np.cos(.24)
        vet=0; loi=0
        for i,offset in enumerate((-.24,0,.24)):
            curve=offset+X*.22+np.sin(X*4+f*.55+i*.8)*.025
            width=.018 if i==1 else .014
            shape=g(Y-curve,width)*np.clip((.9-np.abs(X-offset*.4))*5,0,1)
            glint=g(np.sin(X*24-f*.85+i),.16)*shape
            vet=np.maximum(vet,shape)
            loi=np.maximum(loi,glint)
        fr.append(lop([(vet*.22,quang),(loi*.7,mau),
                       (g(np.sin(X*24+f*.8),.12)*vet*.6,(255,255,245))]))
    luu(ten,fr,1)
def nguyet_thuc(ten,mau,quang):
    x,y=luoi(); r=np.hypot(x,y); a=np.arctan2(y,x); fr=[]
    for f in range(8):
        pha=f*np.pi/16
        crescent=g(r-.58,.035)*np.clip((np.cos(a-pha)+.2)*2.5,0,1)
        shards=g(np.sin(a*18+pha*4+r*42),.18)*g(r-.76,.12)
        inner=np.clip((.43-r)*30,0,1)
        corona=g(r-.64,.1)*(.35+.25*np.sin(a*9-pha*6))
        fr.append(lop([(corona*.35,quang),(shards*.55,quang),(crescent,mau),
                       (g(r-.59,.012)*np.clip((np.cos(a-pha)+.1)*3,0,1),(255,245,210)),
                       (inner*.72,(12,5,28)),(g(r,.1)*.35,mau)]))
    luu(ten,fr,1)
def sao_bang(ten,mau,quang):
    x,y=luoi(); fr=[]
    for f in range(8):
        vet=0; dau=0
        for i in range(11):
            along=(x+y*.72)+i*.19
            phase=(f/8+i*.137)%1
            center=-1.05+phase*2.1
            streak=g(along-center,.014+i%3*.004)*g((x-y*.72)-.18,.13+i%4*.015)
            tail=g(along-(center-.07),.085)*g((x-y*.72)-.18,.11+i%4*.015)
            vet=np.maximum(vet,tail)
            dau=np.maximum(dau,streak)
        sparkle=g(np.sin(x*45+y*27+f*1.1),.13)*g(np.sin(y*31-x*17-f*.7),.12)
        fr.append(lop([(vet*.5,quang),(sparkle*.6,quang),(dau,mau),
                       (g(x+y*.72,.008)*dau,(255,255,245))]))
    luu(ten,fr,1)
tran_do("tran_do",(255,190,190),(230,10,40),7); tran_do("tran_bang",(225,250,255),(40,150,255),6); tran_do("tran_vang",(255,250,220),(255,180,30),8)
set_("set_do",(235,0,30)); set_("set_vang",(255,210,20)); set_("set_xanh",(90,110,255))
cau_lua("cau_lua")
cong_xoay("cong_tim",(240,200,255),(170,40,255)); cong_xoay("cong_do",(255,180,180),(220,10,35))
canh_("canh_vang",(255,250,225),(255,190,40)); tim_("trai_tim"); cot("cot_sang",(255,200,60))
phu_van("phu_van")
vuot_sang("vuot_sang",(245,225,255),(125,30,255))
nguyet_thuc("nguyet_thuc",(255,210,120),(145,60,255))
sao_bang("sao_bang",(220,245,255),(80,160,255))
MOI=["tran_do","tran_bang","tran_vang","set_do","set_vang","set_xanh","cau_lua","cong_tim","cong_do","canh_vang","trai_tim","cot_sang",
     "phu_van","vuot_sang","nguyet_thuc","sao_bang"]

# ---------- model ----------
def mat(uv=(0,0,16,16)): return {"uv":list(uv),"texture":"#t"}
def phang(huong):  # tấm 2 mặt
    if huong=="dung": return {"from":[0,0,8],"to":[16,16,8],"shade":False,"faces":{"north":mat(),"south":mat()}}
    if huong=="ngang": return {"from":[8,0,0],"to":[8,16,16],"shade":False,"faces":{"east":mat(),"west":mat()}}
    return {"from":[0,8,0],"to":[16,8,16],"shade":False,"faces":{"up":mat(),"down":mat()}}
def khoi(a,b): return {"from":a,"to":b,"shade":True,"faces":{k:mat() for k in ("north","south","east","west","up","down")}}
def model(ten,tex,els): ghi(f"{MOD}/{ten}.json",{"textures":{"t":f"tutienvfx:item/{tex}","particle":f"tutienvfx:item/{tex}"},"elements":els})

def tay_mo():
    e=[khoi([3,0,6],[13,9,10]),khoi([4,-6,6.5],[12,0,9.5])]
    for i,(x,h) in enumerate(((3,6),(5.6,7.5),(8.2,8),(10.8,6.5))):
        e+=[khoi([x,9.3,6.5],[x+2.2,9.3+h*.55,9.5]),khoi([x+.2,9.5+h*.55,6.8],[x+2,9.3+h,9.2])]
    return e+[khoi([13,2,6.5],[15.5,7,9.5]),khoi([14,7.2,6.8],[16,11,9.2])]
def tay_nam():
    e=[khoi([3,0,5],[13,9,11]),khoi([4,-6,6],[12,0,10])]
    for x in (3,5.6,8.2,10.8):
        e+=[khoi([x,9,6],[x+2.3,12.5,11.5]),khoi([x+.1,6,11],[x+2.2,11,13])]
    return e+[khoi([12,3,10.5],[15,6,13.5]),khoi([7,3.5,12],[12,6,14])]

ds=[]  # thứ tự = custom model data 940001.. (khớp Hinh.java)
def them(ten): ds.append(ten)
for t in ("cat_the_gioi","cat_nho","vet_bang","vong_trang","vong_bang","vong_ko","chop_vang","chop_bang","chop_ko",
          "bong_tuyet","khung_bang","tam_chan"):
    model(t,t,[phang("dung")]); them(t)
for t in ("nut_do","nut_ko"): model(t,t,[phang("nam")]); them(t)
for t in ("kiem_bang","thuong_bang"): model(t,t,[phang("dung"),phang("ngang")]); them(t)
for ten,tex,els in (("tay_mo","da_ko",tay_mo()),("tay_nam","da_ko",tay_nam()),("nam_dam","da_dam",tay_nam())):
    model(ten,tex,els); them(ten)
for t in MOI:   # 940020.. theo đúng thứ tự MOI
    model(t,t,[phang("dung"),phang("ngang")] if t.startswith("set_") or t=="cot_sang" else [phang("dung")]); them(t)

# biểu tượng chiêu: thu nhỏ chính texture của chiêu
icons=[("kg1","cat_the_gioi"),("kg2","da_ko"),("kg3","tam_chan"),("kg4","cat_nho"),
       ("bg1","kiem_bang"),("bg2","khung_bang"),("bg3","thuong_bang"),("bg4","bong_tuyet")]
for ten,src in icons:
    im=Image.open(f"{TEX}/{src}.png"); im=im.crop((0,0,im.width,im.width))
    if src in("kiem_bang","thuong_bang"): im=im.rotate(-45,Image.BICUBIC)
    im.resize((32,32),Image.LANCZOS).save(f"{TEX}/icon_{ten}.png")
    ghi(f"{MOD}/icon_{ten}.json",{"parent":"minecraft:item/generated","textures":{"layer0":f"tutienvfx:item/icon_{ten}"}})

# Dùng đá lửa (flint) làm vật phẩm nền để không đè lên paper.json của pack TuTien
muc=[(940001+i,f"tutienvfx:item/{t}") for i,t in enumerate(ds)]+[(940101+i,f"tutienvfx:item/icon_{t}") for i,(t,_) in enumerate(icons) if not t.startswith("kg")]
goc={"parent":"minecraft:item/generated","textures":{"layer0":"minecraft:item/flint"}}
ghi(ROOT+"/assets/minecraft/models/item/flint.json",{**goc,"overrides":[{"predicate":{"custom_model_data":n},"model":m} for n,m in muc]})
ghi(ROOT+"/assets/minecraft/models/item/flint_goc.json",goc)
M=lambda m:{"type":"minecraft:model","model":m}
ghi(ROOT+"/assets/minecraft/items/flint.json",{"model":{"type":"minecraft:range_dispatch","property":"minecraft:custom_model_data",
    "fallback":M("minecraft:item/flint_goc"),"entries":[{"threshold":n,"model":M(m)} for n,m in muc]+[{"threshold":940200,"model":M("minecraft:item/flint_goc")}]}})
ghi(ROOT+"/pack.mcmeta",{"pack":{"pack_format":46,"supported_formats":[34,99],"min_format":34,"max_format":99,"description":"TuTien VFX - tự vẽ"}})
shutil.make_archive("TuTien-VFX-pack","zip",ROOT)

# ảnh xem trước
names=["cat_the_gioi","cat_nho","vet_bang","vong_trang","vong_bang","chop_vang","chop_bang","nut_do",
       "nut_ko","bong_tuyet","khung_bang","tam_chan","phu_van","vuot_sang","nguyet_thuc","sao_bang"]
sheet=Image.new("RGBA",(4*270,((len(names)+3)//4)*270),(45,48,58,255))
for i,n in enumerate(names):
    im=Image.open(f"{TEX}/{n}.png"); im=im.crop((0,0,im.width,im.width)).resize((256,256),Image.LANCZOS)
    sheet.alpha_composite(im,(i%4*270+7,i//4*270+7))
sheet.save("xem_truoc_texture.png")
print(len(ds),ds)
