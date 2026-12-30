# Rồng châu Á: một định nghĩa khối duy nhất -> .bbmodel, ảnh xem trước và DragonParts.java
import json, uuid, math, base64, io
from PIL import Image, ImageDraw
# tên màu: (rgb, block Minecraft)
C = {'jade':((246,244,236),'SMOOTH_QUARTZ'), 'dark':((228,218,188),'BONE_BLOCK'),
     'gold':((245,200,60),'GOLD_BLOCK'), 'red':((245,160,25),'HONEYCOMB_BLOCK'),
     'white':((240,240,230),'QUARTZ_BLOCK'), 'black':((15,15,20),'BLACK_CONCRETE'), 'glow':((255,230,90),'SHROOMLIGHT')}
N, SPACING = 16, 7
bones = []   # (tên, segment, z gốc, [(màu, tâm xyz, kích thước)])
def bone(name, seg, cubes): bones.append((name, seg, seg*SPACING, cubes))
# đầu: hướng -Z
bone('head', 0, [
 ('jade',(0,0,-3),(10,8,9)), ('jade',(0,0,-11),(7,4,8)), ('gold',(0,-2.5,-11),(7,1,8)),
 ('dark',(0,-5,-8),(6,2,11)), ('red',(0,-3.6,-10),(3,.8,8)), ('gold',(0,1.5,-15.5),(5,3,2)),
 *[c for s in (-1,1) for c in [
  ('glow',(s*4.2,2,-6.5),(2,2,2)), ('black',(s*5.1,2,-7),(.6,1.4,1)), ('dark',(s*4,3.8,-6),(3,1.4,4)),
  ('white',(s*2.5,-2.8,-13),(1,2.4,1)),
  ('gold',(s*3,6,1),(1.6,5,1.6)), ('gold',(s*3.8,9,3.5),(1.4,1.4,6)), ('gold',(s*5,10.5,5),(1.2,4,1.2)), ('gold',(s*3,10,0),(1.2,3,1.2)),
  ('gold',(s*5,0,-15),(5,.8,.8)), ('gold',(s*7.5,-1,-12),(.8,.8,7)), ('gold',(s*8.5,-2.5,-7),(.8,.8,5)),
  ('red',(s*6,0,1),(2,7,6)), ('red',(s*7,2,4),(1.5,4,5))]],
 ('red',(0,4.5,2),(3,3,7)), ('white',(0,-7,-3),(3,3,3))])
for i in range(1, N):
    t = i/(N-1); w = 9*(1-t*t*.72); h = 8*(1-t*t*.72)
    cubes = [('jade' if i % 2 else 'dark',(0,0,0),(w,h,SPACING+1.5)),
             ('gold',(0,-h/2,0),(w*.7,1.2,SPACING+1)),
             ('red',(0,h/2+1.2,0),(1.2,3*(1-t*.5),4))]
    if i in (3, 10):
        for s in (-1,1):
            cubes += [('dark',(s*(w/2+1.5),-2,0),(3,4,3)), ('jade',(s*(w/2+3),-6,-1),(2.4,6,2.4)),
                      ('gold',(s*(w/2+3),-9.5,-2),(4,1.6,4)),
                      *[('white',(s*(w/2+3)+d,-10.3,-4.8),(.8,.8,2.4)) for d in (-1.4,0,1.4)],
                      ('red',(s*(w/2+1.5),0,2.5),(1,3,5))]
    bone(f'body{i:02d}', i, cubes)
bone('tail', N, [('red',(0,0,0),(1.5,7,6)), ('red',(0,2,5),(1,4,7)), ('gold',(0,-1,6),(1,3,7)), ('red',(0,1,10),(.8,2,6))])

# ---------- bbmodel ----------
uid = lambda: str(uuid.uuid4())
names = list(C); tex = Image.new('RGBA',(16*len(names),16))
for k,n in enumerate(names):
    r,g,b = C[n][0]
    for x in range(16):
        for y in range(16):
            f = 1.0 if n in ('black','glow') else (.82 if (x+(y//4)*2) % 4 == 0 or y % 4 == 3 else 1.0)  # vảy
            tex.putpixel((k*16+x,y),(int(r*f),int(g*f),int(b*f),255))
buf = io.BytesIO(); tex.save(buf,'PNG'); tex.save('an_rong.png')
elements, outliner, animators = [], [], {}
for name, seg, z0, cubes in bones:
    kids = []
    for j,(col,(x,y,z),(sx,sy,sz)) in enumerate(cubes):
        k = names.index(col); u = uid(); kids.append(u)
        elements.append({'name':f'{name}_{j}','uuid':u,'type':'cube','box_uv':False,'origin':[0,24,z0],
          'from':[x-sx/2,24+y-sy/2,z0+z-sz/2],'to':[x+sx/2,24+y+sy/2,z0+z+sz/2],
          'faces':{f:{'uv':[k*16,0,k*16+16,16],'texture':0} for f in ('north','east','south','west','up','down')}})
    b = uid()
    outliner.append({'name':name,'uuid':b,'origin':[0,24,z0],'rotation':[0,0,0],'isOpen':False,'children':kids})
    frames = []
    for s in range(17):
        time = s*0.25; ph = 2*math.pi*(time/4.0) - seg*0.55; amp = 1 if seg else .35
        kf = lambda ch,x,y,z: {'channel':ch,'uuid':uid(),'time':time,'interpolation':'linear',
                               'data_points':[{'x':round(x,3),'y':round(y,3),'z':round(z,3)}]}
        frames.append(kf('position', math.sin(ph)*5*amp, math.cos(ph)*3*amp, 0))
        frames.append(kf('rotation', math.sin(ph)*8*amp, -math.cos(ph)*16*amp, 0))
    animators[b] = {'name':name,'type':'bone','keyframes':frames}
model = {'meta':{'format_version':'4.10','model_format':'free','box_uv':False},'name':'an_rong',
  'resolution':{'width':16*len(names),'height':16},'elements':elements,'outliner':outliner,
  'textures':[{'name':'an_rong.png','id':'0','uuid':uid(),'width':16*len(names),'height':16,'uv_width':16*len(names),'uv_height':16,
     'source':'data:image/png;base64,'+base64.b64encode(buf.getvalue()).decode()}],
  'animations':[{'uuid':uid(),'name':n,'loop':'loop','length':4.0,'animators':animators} for n in ('idle','walk')]}
json.dump(model, open('an_rong.bbmodel','w'))

# ---------- Java (quay 180 độ vì trong game yaw 0 nhìn về +Z) ----------
rows = []
for name, seg, z0, cubes in bones:
    for col,(x,y,z),(sx,sy,sz) in cubes:
        rows.append('        {%d, Material.%s, %.2ff, %.2ff, %.2ff, %.2ff, %.2ff, %.2ff},' % (seg,C[col][1],-x,y,-z,sx,sy,sz))
open('DragonParts.java','w').write('''package com.tutien.an;

import org.bukkit.Material;

/** Sinh từ model rồng: {đốt, block, x, y, z, rộng, cao, dài} tính bằng pixel (16 = 1 block). */
final class DragonParts {
    private DragonParts() {}
    static final int SEGMENTS = %d;
    static final float SPACING = %df;
    static final Object[][] PARTS = {
%s
    };
}
''' % (N+1, SPACING, '\n'.join(rows)))

# ---------- ảnh xem trước ----------
def render(img, yaw, pitch, scale, ox, oy):
    d = ImageDraw.Draw(img); quads = []
    ca,sa,cb,sb = math.cos(yaw),math.sin(yaw),math.cos(pitch),math.sin(pitch)
    def proj(p):
        x,y,z = p; x,z = x*ca - z*sa, x*sa + z*ca; y,z = y*cb - z*sb, y*sb + z*cb
        return (ox + x*scale, oy - y*scale), z
    for name, seg, z0, cubes in bones:
        ph = -seg*0.55; amp = 1 if seg else .35; dx, dy = math.sin(ph)*5*amp, math.cos(ph)*3*amp
        for col,(x,y,z),(sx,sy,sz) in cubes:
            v = [(x+dx+i*sx/2, y+dy+j*sy/2, z0+z+k*sz/2 - N*SPACING/2) for i in (-1,1) for j in (-1,1) for k in (-1,1)]
            for idx,sh in (((0,1,3,2),.7),((4,6,7,5),.85),((0,4,5,1),.5),((2,3,7,6),1.1),((0,2,6,4),.9),((1,5,7,3),.75)):
                pr = [proj(v[i]) for i in idx]
                quads.append((sum(p[1] for p in pr)/4, [p[0] for p in pr], tuple(min(255,int(c*sh)) for c in C[col][0])))
    for _,pts,col in sorted(quads, key=lambda q: -q[0]): d.polygon(pts, fill=col)
img = Image.new('RGB',(1400,1100),(32,36,48))
render(img, math.radians(65), math.radians(-18), 7.2, 700, 270)
render(img, math.radians(28), math.radians(-12), 8.5, 700, 780)
img.save('rong_preview.png')
print(len(elements), 'khối')
