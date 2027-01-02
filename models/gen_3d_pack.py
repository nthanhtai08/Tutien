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
    base, hi, lo = map(hexa, PAL[name]); im = Image.new('RGBA',(16,16))
    for x in range(16):
        for y in range(16):
            r = rnd.random(); c = hi if r > .82 or (x+y) % 11 == 0 else lo if r < .18 or x == 15 or y == 15 else base
            im.putpixel((x,y), c+(255,))
    frames = Image.new('RGBA',(16,128))
    for frame in range(8):
        tile = Image.new('RGBA',(16,16))
        for x in range(16):
            for y in range(16):
                r,g,b,a = im.getpixel((x,y))
                phase = (x+y+frame*4) % 24
                glint = max(0, 1-abs(phase-12)/5)
                pulse = .78 + .12*(.5+.5*math.sin(frame*math.pi/4+(x-y)*.35))
                shine = pulse + glint*.32
                tile.putpixel((x,y),(min(255,int(r*shine)),min(255,int(g*shine)),min(255,int(b*shine)),a))
        frames.paste(tile,(0,frame*16))
    frames.save(f'{TEX}/p_{name}.png')
    json.dump({'animation':{'frametime':2,'interpolate':True}},open(f'{TEX}/p_{name}.png.mcmeta','w'))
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
    e=[box('navy',7,-14,7,9,14,9)]
    for y in range(-10,12,4): e.append(box('frost',6.6,y,6.6,9.4,y+1,9.4))
    e+=[box('deep',6,-16,6,10,-13,10), box('ice',7,-16,7,9,-15,9), box('deep',5,13,6,11,15,10), box('frost',6,14,5.5,10,16,10.5)]
    for y,w,t in ((15,5,3),(17,8,3),(19,9,2.6),(21,7,2.4),(23,6,2),(25,4,1.8),(27,3,1.4),(29,2,1.2),(31,1,1)):   # lưỡi hình lá
        e.append(box('ice',8-w/2,y,8-t/2,8+w/2,min(32,y+2),8+t/2))
        e.append(box('frost',7.6,y,8-t/2-.25,8.4,min(32,y+2),8+t/2+.25))                                     # sống lưỡi
    for s in (-1,1):   # hai ngạnh
        for i,(dx,y,h) in enumerate(((4,14,3),(6,15,4),(7.5,17,5))):
            e.append(cube('deep' if i<2 else 'ice',8+s*dx,y+h/2,8,2,h,2))
        e.append(cube('frost',8+s*7.5,23,8,1,2,1))
    return e
def spike(lean):
    e=[]; x,z=8.0,8.0; y=-8
    for i,(w,h) in enumerate(((12,8),(10,7),(8,7),(6,7),(4,6),(2,5))):
        e.append(cube('deep' if i<1 else 'ice',x,y+h/2,z,w,h,w))
        e.append(cube('frost',x-w/2+.4,y+h/2+1,z-w/2+.4,1.4,h*.8,1.4))
        y+=h-1; x+=lean; z+=lean*.5
    for dx,dz,h,w in ((-7,2,13,4),(6,-4,10,3.6),(3,7,8,3)):   # gai con quanh gốc
        e+=[cube('ice',8+dx,-8+h*.35,8+dz,w,h*.7,w), cube('frost',8+dx,-8+h*.85,8+dz,w*.5,h*.3,w*.5), cube('deep',8+dx,-7,8+dz,w+1.4,2,w+1.4)]
    return e
def shield():
    e=[]; rows=((-6,4),(-3,8),(0,12),(3,14),(6,16),(9,18),(12,18),(15,18),(18,16))
    for y,w in rows:
        e.append(box('ice',8-w/2,y,7,8+w/2,y+3,9))                                    # mặt khiên
        for s in (-1,1): e.append(cube('navy',8+s*(w/2+.5),y+1.5,8,2,3,3))             # viền hai bên
    e+=[box('navy',6,-8,6.5,10,-6,9.5), box('navy',-1,21,6.5,17,23,9.5)]
    e+=[box('frost',7,-3,9,9,19,10), box('frost',1,10,9,15,12,10)]                     # gân chữ thập
    for sx,sy in ((-1,1),(1,1),(-1,-1),(1,-1)):                                        # hoa tuyết
        for k in (2,3.4): e.append(cube('frost',8+sx*k,11+sy*k,9.5,1.4,1.4,1))
    e+=[box('deep',5.5,8.5,9,10.5,13.5,11), box('frost',6.5,9.5,11,9.5,12.5,12)]       # núm giữa
    return e
def shard():
    return [box('ice',6,3,6,10,12,10), box('frost',7,12,7,9,16,9), box('deep',7,0,7,9,3,9),
            box('ice',9,4,7,11,9,9), box('frost',5,5,7.5,6,11,8.5)]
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
    return [box('blood',6,4,6,10,10,10), box('hot',7,10,7,9,14,9), box('dark',7,1,7,9,4,9), box('blood',10,6,7,12,9,9)]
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
    e=[box('blood',2,-2,4,14,9,12), box('dark',3,-14,5,13,-2,11), box('gold',2.5,-4,4.5,13.5,-2,11.5)]
    for x in (2,5.1,8.2,11.3):
        e+=[box('hot',x,9,4,x+2.7,13,9), box('blood',x,8,9,x+2.7,12,13), box('dark',x+.2,5,12,x+2.5,8,14), box('gold',x+.5,13,5,x+2.2,14,8)]
    e+=[box('blood',14,1,8,17,8,12), box('hot',11,3,12,15,6,15)]
    for x in (4,8,11): e.append(box('hot',x,-12,11,x+1,3,12.2))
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
# ---------- icon rank: ký tự \ue101.. ----------
ICONS = [('owner','gold',['.........','X...X...X','XX.XXX.XX','XXXXXXXXX','XWXXWXXWX','XXXXXXXXX','.........']),
         ('admin','blood',['XXXXXXXXX','XXXWWWXXX','XXWXXXWXX','XXWWWWWXX','.XWXXXWX.','..XXXXX..','....X....']),
         ('mod','deep',['......XX.','.....XWX.','X...XWX..','XX.XWX...','.XXWX....','..XX.....','.XX.XX...']),
         ('vip','ice',['..XXXXX..','.XWWXXXX.','XWXXXXXXX','.XXXXXXX.','..XXXXX..','...XXX...','....X....'])]
font = PACK+'/assets/minecraft/font/default.json'; f = json.load(open(font))
os.makedirs(PACK+'/assets/tutien/textures/font', exist_ok=True)
for i,(name,col,art) in enumerate(ICONS):
    im = Image.new('RGBA',(9,9)); base = hexa(PAL[col][0])
    for y,row in enumerate(art):
        for x,ch in enumerate(row):
            if ch != '.': im.putpixel((x,y+1), (255,255,255,255) if ch=='W' else base+(255,))
    im.save(f'{PACK}/assets/tutien/textures/font/rank_{name}.png')
    char = chr(0xE101+i)
    f['providers'] = [pr for pr in f['providers'] if char not in pr.get('chars',[])]
    f['providers'].append({'type':'bitmap','file':f'tutien:font/rank_{name}.png','ascent':8,'height':9,'chars':[char]})
json.dump(f, open(font,'w'))
print('model mới', FIRST, '->', FIRST+len(NEW)-1)
# ---------- ảnh xem trước ----------
if len(sys.argv) > 2:
    def render(d, els, ox, oy, sc):
        quads=[]; ca,sa,cb,sb=math.cos(.6),math.sin(.6),math.cos(.35),math.sin(.35)
        for e in els:
            lo,hi=e['from'],e['to']
            for face,ax,val,sh in (('south',2,1,.95),('east',0,1,.72),('up',1,1,1.12),('west',0,0,.72)):
                u,v=[k for k in (0,1,2) if k!=ax]; col=hexa(PAL[e['faces'][face]['texture'][1:]][0])
                P=[]
                for a,b in ((0,0),(1,0),(1,1),(0,1)):
                    q=[0,0,0]; q[ax]=hi[ax] if val else lo[ax]; q[u]=hi[u] if a else lo[u]; q[v]=hi[v] if b else lo[v]
                    x,y,z=q[0]-8,q[1]-8,q[2]-8; x,z=x*ca-z*sa, x*sa+z*ca; y,z=y*cb-z*sb, y*sb+z*cb
                    P.append(((ox+x*sc,oy-y*sc),z))
                quads.append((sum(p[1] for p in P)/4,[p[0] for p in P],tuple(min(255,int(c*sh)) for c in col)))
        for _,pts,c in sorted(quads,key=lambda q:q[0]): d.polygon(pts,fill=c,outline=tuple(int(k*.7) for k in c))
    sheet=Image.new('RGB',(1750,1200),(38,42,54)); d=ImageDraw.Draw(sheet)
    for i,(n,els) in enumerate(NEW):
        if n in ('tran3d','nut3d'):   # dựng mặt trên cho dễ nhìn
            els=[dict(e,**{'from':[e['from'][0],e['from'][2],e['from'][1]],'to':[e['to'][0],e['to'][2],e['to'][1]]}) for e in els] if n=='tran3d' else els
        cx,cy=175+(i%5)*350, 200+(i//5)*400
        render(d,els,cx,cy,5.5); d.text((cx-30,cy+180),n,fill=(230,230,230))
    sheet.save(sys.argv[2])
