# Model 3D pixel (khối kiểu vanilla) cho Băng và Adrenaline + icon rank.
# Chạy: python3 models/gen_3d_pack.py <thư mục resource pack đã giải nén>
import json, math, os, sys, random
from PIL import Image, ImageDraw
PACK = sys.argv[1]
TEX, MOD = PACK+'/assets/tutienvfx/textures/item', PACK+'/assets/tutienvfx/models/item'
rnd = random.Random(11)
# ---------- texture 16x16: viền tối, đốm sáng tối kiểu khối vanilla ----------
def hexa(h): return tuple(int(h[i:i+2],16) for i in (0,2,4))
PAL = {'ice':('8FD3FF','B9E6FF','6FBBF2'), 'deep':('3B78D8','4F93EA','2B5CB4'), 'frost':('E8FAFF','FFFFFF','C4ECFF'),
       'navy':('14285A','1F3A78','0C1A40'), 'blood':('C1121F','E5383B','8B0A14'), 'dark':('2A0509','45090F','120103'),
       'hot':('FF6B4A','FFB38A','E8372B'), 'gold':('F5B82E','FFE27A','C98612'), 'white':('F4F4F4','FFFFFF','D8D8E4')}
def texture(name):
    base, hi, lo = map(hexa, PAL[name])
    mix = lambda a,b,t: tuple(int(a[i]+(b[i]-a[i])*t) for i in range(3))
    tones = [mix(lo,(0,0,0),.22), lo, mix(lo,base,.5), base, mix(base,hi,.55), hi]
    g = [[3]*16 for _ in range(16)]
    for _ in range(26):   # mảng 2-4 pixel như khối băng / khối đá vanilla
        x,y = rnd.randrange(16), rnd.randrange(16); v = rnd.choice((2,2,3,4,1))
        for i in range(rnd.randint(2,4)): g[(y+i//3)%16][(x+i)%16] = v
    for _ in range(5):    # vệt nứt chéo sáng, có bóng ngay dưới
        x,y = rnd.randrange(16), rnd.randrange(16)
        for i in range(rnd.randint(3,7)):
            g[(y+i)%16][(x-i)%16] = 5 if i%3 else 4
            g[(y+i+1)%16][(x-i)%16] = 1
    frames = Image.new('RGBA',(16,128))
    for f in range(8):
        for x in range(16):
            for y in range(16):
                v = g[y][x]
                if (x+y-f*4) % 32 in (0,1): v = min(5, v+1)   # ánh quét một bậc
                frames.putpixel((x,f*16+y), tones[v]+(255,))
    frames.save(f'{TEX}/p_{name}.png')
    json.dump({'animation':{'frametime':3,'interpolate':False}},open(f'{TEX}/p_{name}.png.mcmeta','w'))
for n in PAL: texture(n)
# ---------- model ----------
MODELS = {}
def box(mat, x0,y0,z0, x1,y1,z1, rot=None):
    w,h,d = x1-x0, y1-y0, z1-z0; c = lambda v: round(min(16,max(1,v)),2)
    uv = {'north':(w,h),'south':(w,h),'east':(d,h),'west':(d,h),'up':(w,d),'down':(w,d)}
    e = {'from':[round(x0,2),round(y0,2),round(z0,2)],'to':[round(x1,2),round(y1,2),round(z1,2)],'shade':True,
         'faces':{f:{'uv':[0,0,c(a),c(b)],'texture':'#'+mat} for f,(a,b) in uv.items()}}
    if rot: e['rotation'] = {'axis':rot[0],'angle':rot[1],'origin':list(rot[2])}
    return e
def cube(mat, cx,cy,cz, sx,sy,sz, rot=None): return box(mat,cx-sx/2,cy-sy/2,cz-sz/2,cx+sx/2,cy+sy/2,cz+sz/2,rot)

def spear():
    e=[box('navy',7,-13,7,9,12,9)]
    for i,y in enumerate(range(-11,9,3)):   # quấn cán xoắn so le
        e.append(box('deep' if i%2 else 'frost',6.6,y,6.6,9.4,y+1,9.4,('y',45 if i%2 else 0,(8,8,8))))
    e+=[cube('navy',8,-13.5,8,4,1.4,4), cube('ice',8,-14.6,8,2.6,2.6,2.6,('y',45,(8,-14.6,8))), box('frost',7.5,-16,7.5,8.5,-15.5,8.5)]
    # chắn tay: cánh băng bậc thang
    e+=[cube('navy',8,12.5,8,7,2,4), cube('frost',8,12.5,8,2.4,2.4,4.6)]
    for s in (-1,1):
        for dx,y,w,h,m in ((4,13.5,2,3,'deep'),(5.6,15,2,4,'deep'),(7,17,1.6,4,'ice'),(8,19.5,1,3,'frost')):
            e.append(cube(m,8+s*dx,y,8,w,h,1.8))
        e.append(cube('ice',8,14,8+s*3,1.6,3,1.6))
    # lưỡi: từng lát 1px, tiết diện hình thoi, có sống và cánh vuông góc
    prof=[2,3,4,5,5.5,6,5.5,5,5,4.5,4,3.5,3,2.5,2,1.5,1,.5]
    for i,h in enumerate(prof):
        y=13.5+i; 
        e.append(box('ice',8-h,y,7.4,8+h,y+1,8.6))
        e.append(box('deep' if i%4<2 else 'ice',8-h*.55,y,6.9,8+h*.55,y+1,9.1))
        e.append(box('frost',7.6,y,6.5,8.4,y+1,9.5))
        if h>1: 
            for s in (-1,1): e.append(box('frost',8+s*h-.5,y,7.5,8+s*h+.5,y+1,8.5))
    e.append(box('frost',7.8,31.4,7.8,8.2,32,8.2))
    for x,y,z,k in ((2.5,24,9,1.4),(13.5,27,7,1.1),(3,6,6,1),(12.5,0,10,.9)):   # mảnh bay quanh
        e.append(cube('frost',x,y,z,k,k*2,k,('z',22.5,(x,y,z))))
    return e
def prism(e,mat,cx,y,cz,w,h,rot=None):
    e.append(cube(mat,cx,y+h/2,cz,w,h,w,rot))
    if rot is None: e.append(cube(mat,cx,y+h/2,cz,w*.92,h*.93,w*.92,('y',45,(cx,y+h/2,cz))))
def spike(lean):
    e=[]; x,z=8.0,8.0; y=-8
    for i,(w,h) in enumerate(((11,6),(9.5,5),(8.2,5),(7,5),(5.8,4),(4.6,4),(3.4,3),(2.4,3),(1.5,2),(.8,2))):
        prism(e,'deep' if i<2 else 'ice',x,y,z,w,h)
        e.append(box('frost',x-w/2-.25,y,z-w/2-.25,x-w/2+.7,y+h,z-w/2+.7))          # cạnh bắt sáng
        e.append(box('navy' if i<3 else 'deep',x+w/2-.6,y,z+w/2-.6,x+w/2+.15,y+h*.8,z+w/2+.15))
        y+=h-.6; x+=lean*.55; z+=lean*.3
    for ang,axis,cx,cz,h,w in ((22.5,'z',2,9,15,3.6),(-22.5,'z',14,6,12,3.2),(22.5,'x',9,14,11,3),(-22.5,'x',6,2,9,2.6)):   # tinh thể con chĩa ra
        o=(cx,-7,cz)
        for k,(ww,hh) in enumerate(((w,h*.65),(w*.6,h*.25),(w*.25,h*.14))):
            base=-8+sum((h*.65,h*.25,h*.14)[:k])
            e.append(cube('frost' if k==2 else 'ice',cx,base+hh/2,cz,ww,hh,ww,(axis,ang,o)))
    for i in range(12):   # đá băng vụn quanh chân
        a=i*math.pi/6; r=8+(i%3); k=2+(i*7%3)
        e.append(cube(('deep','ice','frost')[i%3],8+math.cos(a)*r,-8+k/2,8+math.sin(a)*r,k,k,k,('y',45 if i%2 else 0,(8+math.cos(a)*r,-8,8+math.sin(a)*r))))
    return e
def shield():
    e=[]; half=[1,2,3,4,5,6,6.5,7,7.5,8,8.5,9,9,9.5,9.5,9.5,10,10,10,10,10,10,9.5,9,7.5,5,2]
    for i,w in enumerate(half):
        y=-6+i
        e.append(box('ice',8-w,y,7.4,8+w,y+1,8.8))
        if w>2.5: e.append(box('deep',8-w+2,y,8.8,8+w-2,y+1,9.4))
        for s in (-1,1): e.append(cube('navy',8+s*w,y+.5,8.2,1.4,1.05,2.6))
    e+=[box('navy',6,20.5,6.9,10,22,9.5), box('navy',0,19.5,6.9,3,21,9.5), box('navy',13,19.5,6.9,16,21,9.5)]
    # hoa tuyết nổi 6 cánh
    for i in range(11):
        d=i-5
        e.append(box('frost',7.5,10+d*1.25-.6,9.4,8.5,10+d*1.25+.6,10.2))
        e.append(box('frost',8+d*1.1-.6,10+d*.65-.6,9.4,8+d*1.1+.6,10+d*.65+.6,10.2))
        e.append(box('frost',8+d*1.1-.6,10-d*.65-.6,9.4,8+d*1.1+.6,10-d*.65+.6,10.2))
    for s in (-1,1):
        for x,y in ((0,4.5),(4,2.4)):
            e.append(cube('frost',8+s*x,10+s*y,10,1.6,1.6,.8))
    e+=[cube('navy',8,10,10.2,4.4,4.4,1.2,('z',45,(8,10,10.2))), cube('deep',8,10,10.9,3,3,1,('z',45,(8,10,10.9))), box('frost',7,10.2,11.2,8.2,11.4,11.8)]
    for x,y,h in ((8,-9,4),(5,-6,3),(11,-6,3),(1,22,3),(15,22,3),(8,23,4)):   # gai viền
        e.append(cube('ice',x,y,8,1.4,h,1.4))
    return e
def shard():
    e=[]
    for w,y,h in ((1.6,0,2),(3,2,2),(4.4,4,5),(3.4,9,3),(2,12,2),(.9,14,2)):
        e.append(box('ice',8-w/2,y,8-w/3,8+w/2,y+h,8+w/3))
        e.append(box('frost',8-w/2-.15,y,8-w/3-.15,8-w/2+.6,y+h,8-w/3+.6))
    e+=[cube('deep',10.5,6,8,1.6,6,1.6,('z',-22.5,(10.5,4,8))), cube('frost',5.4,7,8,1.2,4,1.2,('z',22.5,(5.4,5,8)))]
    return e
def clock():
    e=[]
    for i in range(32):   # vành khối + mặt số
        a=i*math.pi/16; e.append(cube('deep' if i%2 else 'navy',8+math.sin(a)*19,8+math.cos(a)*19,8,4,4,3))
    for i in range(12):
        a=i*math.pi/6; big=i%3==0
        e.append(cube('frost',8+math.sin(a)*14,8+math.cos(a)*14,9,2.4 if big else 1.4,2.4 if big else 1.4,1))
    e+=[box('frost',7,8,9,9,20,10), box('frost',8,7,9.2,18,9,10.2), box('ice',6,6,9,10,10,11)]
    return e
def snow():
    e=[cube('frost',8,8,8,4,4,4)]
    for ax in range(3):
        for s in (-1,1):
            for k in (3.5,5.5,7.5):
                p=[8,8,8]; p[ax]+=s*k; e.append(cube('frost' if k<7 else 'ice',*p,2,2,2))
            for o in (-1,1):
                p=[8,8,8]; p[ax]+=s*5.5; p[(ax+1)%3]+=o*2; e.append(cube('ice',*p,1.4,1.4,1.4))
    return e
HEART=['.XX...XX.','XWWX.XXXX','XWXXXXXXX','XXXXXXXXX','.XXXXXXX.','..XXXXX..','...XXX...','....X....']
def heart():
    e=[]
    for r,row in enumerate(HEART):
        for c,ch in enumerate(row):
            if ch=='.': continue
            edge = any(not(0<=r+a<len(HEART) and 0<=c+b<9) or HEART[r+a][c+b]=='.' for a,b in ((1,0),(-1,0),(0,1),(0,-1)))
            t = 2 if edge else 4
            e.append(box('hot' if ch=='W' else 'dark' if edge else 'blood', -1+c*2, 14-r*2, 8-t/2, 1+c*2, 16-r*2, 8+t/2))
    return e
def bolt():
    e=[]; xs=[8,10,12,9,6,8,11,8,5,7,9,8]
    for i,x in enumerate(xs):
        y=-16+i*4; e+=[box('blood',x-1.5,y,6.5,x+1.5,min(32,y+4.6),9.5), box('hot',x-.6,y,6,x+.6,min(32,y+4.6),10)]
        nx = xs[i+1] if i+1<len(xs) else x
        e.append(box('dark',min(x,nx)-1,y+3.4,7,max(x,nx)+1,min(32,y+5),9))
    return e
def ring(m1,m2):
    e=[]
    for i in range(48):
        a=i*math.pi/24; r=22 if i%2 else 21
        e.append(cube(m1 if i%2 else m2,8+math.cos(a)*r,8+math.sin(a)*r,8,3,3,2 if i%2 else 3.5))
    return e
def gore():
    e=[]
    for cx,cy,cz,k in ((8,8,8,1.0),(13,5,9,.55),(4,11,7,.45),(10,13,10,.35)):   # giọt máu: tròn dưới, nhọn trên
        for w,dy,h in ((3,-3,1),(5,-2,1),(6,-1,3),(5,2,1),(3,3,1),(2,4,1),(1,5,2)):
            e.append(box('blood' if dy>-2 else 'dark',cx-w*k/2,cy+dy*k,cz-w*k/2,cx+w*k/2,cy+(dy+h)*k,cz+w*k/2))
        e.append(cube('hot',cx-1.6*k,cy+.4*k,cz+3*k,1.2*k,1.6*k,.5*k))
    return e
def crack():
    e=[]
    for k in range(9):
        a=k*2*math.pi/9; x,z=8.0,8.0
        for s in range(8):
            a+=rnd.uniform(-.5,.5); x+=math.cos(a)*2.6; z+=math.sin(a)*2.6
            if not(-15<x<31 and -15<z<31): break
            w=max(.8,3-s*.4); e+=[cube('dark',x,8,z,w+1,.4,w+1), cube('hot' if s<4 else 'blood',x,8.25,z,w,.4,w)]
    return e
def seal():   # trận đồ pixel nằm ngang (mặt phẳng XY, xoay nằm bằng Hinh.nam)
    e=[]
    for r,n,m,s in ((22,56,'blood',2.2),(18,44,'dark',1.8),(9,24,'hot',1.8)):
        for i in range(n):
            a=i*2*math.pi/n; e.append(cube(m,8+math.cos(a)*r,8+math.sin(a)*r,8,s,s,.4))
    for i in range(5):
        a=i*2*math.pi/5; b=(i+2)*2*math.pi/5
        for k in range(14):
            f=k/14; e.append(cube('blood',8+(math.cos(a)*(1-f)+math.cos(b)*f)*18,8+(math.sin(a)*(1-f)+math.sin(b)*f)*18,8,1.6,1.6,.4))
        e.append(cube('gold',8+math.cos(a)*21,8+math.sin(a)*21,8.2,3,3,.6))
    return e
def fist():
    e=[box('blood',2,-2,4,14,9,11), box('dark',2.6,-1,3.4,13.4,8,4)]
    e+=[box('dark',3,-14,5,13,-2,11)]
    for y in (-11,-8): e.append(box('blood',2.7,y,4.7,13.3,y+1.4,11.3))
    e+=[box('gold',2.4,-4,4.3,13.6,-2,11.7), box('navy',6,-3.8,11.7,10,-2.2,12.4), cube('hot',8,-3,12.5,1.4,1.4,.6,('z',45,(8,-3,12.5)))]
    for x in (2,5.1,8.2,11.3):   # 4 ngón gập: 3 đốt, khớp sáng
        e+=[box('blood',x,8,8,x+2.7,12.5,12.5), box('blood',x+.1,3.5,11,x+2.6,8,13.5), box('dark',x+.25,2,9.5,x+2.45,4,12.5),
            box('hot',x+.3,11.6,9,x+2.4,13.4,12), box('gold',x+.75,13,9.8,x+1.95,14.4,11.2), box('dark',x+2.7,4,11,x+3,12,12.6)]
    e+=[box('blood',14,0,7,17,7,12), box('blood',10,1,12,15,4.4,15), box('hot',9,1.6,12.6,10.4,3.8,14.4), box('dark',14,-1,7,16.6,0,11)]
    for x,y0,y1 in ((4,-13,-5),(8,-9,-2),(11,-14,-7)):   # gân máu phát sáng
        e+=[box('hot',x,y0,11,x+.8,y1,11.4), box('hot',x+.8,y1-1,11,x+2,y1,11.4)]
    return e

NEW = [('thuong3d',spear()), ('gai3d_a',spike(.8)), ('gai3d_b',spike(-1.1)), ('khien3d',shield()), ('manh3d',shard()),
       ('dongho3d',clock()), ('tuyet3d',snow()), ('tim3d',heart()), ('set3d',bolt()), ('vong3d',ring('white','gold')),
       ('mau3d',gore()), ('nut3d',crack()), ('tran3d',seal()), ('nam3d',fist())]
FIRST = 940040
# Đưa về cùng cỡ với texture phẳng cũ (rộng 16px = 1 lần scale) để code dùng nguyên số scale
def thu(els, k):
    for e in els:
        for key in ('from','to'): e[key] = [round(8+(v-8)*k,3) for v in e[key]]
    return els
NEW = [(n, thu(e, {'tran3d':.36,'vong3d':.34,'set3d':1/3,'nut3d':.4}[n]) if n in ('tran3d','vong3d','set3d','nut3d') else e) for n,e in NEW]
for name, els in NEW:
    mats = sorted({f['texture'][1:] for e in els for f in e['faces'].values()})
    for e in els: assert all(-16 <= v <= 32 for v in e['from']+e['to']), (name, e)
    json.dump({'textures':{**{m:f'tutienvfx:item/p_{m}' for m in mats},'particle':f'tutienvfx:item/p_{mats[0]}'},'elements':els},
              open(f'{MOD}/{name}.json','w'))
# gắn vào flint.json (cả định dạng cũ và 1.21.4+), giữ thứ tự tăng dần
ids = {FIRST+i:f'tutienvfx:item/{n}' for i,(n,_) in enumerate(NEW)}
p = PACK+'/assets/minecraft/models/item/flint.json'; j = json.load(open(p))
o = {x['predicate']['custom_model_data']:x['model'] for x in j['overrides']}; o.update(ids)
j['overrides'] = [{'predicate':{'custom_model_data':k},'model':o[k]} for k in sorted(o)]; json.dump(j,open(p,'w'))
p = PACK+'/assets/minecraft/items/flint.json'; j = json.load(open(p))
o = {x['threshold']:x['model'] for x in j['model']['entries']}
o.update({k:{'type':'minecraft:model','model':v} for k,v in ids.items()})
j['model']['entries'] = [{'threshold':k,'model':o[k]} for k in sorted(o)]; json.dump(j,open(p,'w'))
