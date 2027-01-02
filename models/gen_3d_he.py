# Model 3D cho cổng lửa, cổng tím, tia sét, cầu lửa, cột sáng và các chiêu hệ /he.
# Chạy SAU gen_vfx_pack.py và gen_3d_pack.py: python3 models/gen_3d_he.py <pack đã giải nén> [ảnh xem trước]
import json, math, sys, random
from PIL import Image

PACK = sys.argv[1]
TEX, MOD = PACK + '/assets/tutienvfx/textures/item', PACK + '/assets/tutienvfx/models/item'
rnd = random.Random(23)
PI, TAU = math.pi, math.pi * 2

# tên: (các màu của dải chuyển, có chảy theo thời gian không)
PAL = {
    'lua_do':   ['5A0600', 'A81200', 'E02D00', 'FF4A00'],
    'lua_cam':  ['E84A00', 'FF6A00', 'FF8C00', 'FFAE1A'],
    'lua_vang': ['FFB000', 'FFD21F', 'FFEA5C', 'FFF8C0'],
    'da':       ['140C0B', '241412', '33201B', '462B22'],
    'loi_trang': ['FFFFE8', 'FFFFFF', 'FFFDF0', 'FFFFFF'],
    'loi_vang': ['E09A00', 'FFC400', 'FFE030', 'FFF27A'],
    'loi_xanh': ['1E4FE0', '2F86FF', '55B8FF', 'A5E4FF'],
    'loi_do':   ['70000A', 'B80014', 'FF1830', 'FF6670'],
    'tim':      ['35106E', '5B1FB0', '8A3DF0', 'B57BFF'],
    'tim_sang': ['C99BFF', 'E2C6FF', 'F3E6FF', 'FFFFFF'],
    'may':      ['121A3A', '1B2756', '283874', '394E96'],
    'thanh':    ['FFE08A', 'FFF1B8', 'FFFBE6', 'FFFFFF'],
}


def hexa(h):
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))


def texture(ten):
    mau = [hexa(h) for h in PAL[ten]]
    khung = Image.new('RGBA', (16, 128))
    nen = [[rnd.random() for _ in range(16)] for _ in range(16)]
    for f in range(8):
        for x in range(16):
            for y in range(16):
                # màu chảy dần theo chiều dọc: lửa bốc lên, điện chạy dọc tia
                v = nen[x][(y + f * 2) % 16] * .6 + .4 * (.5 + .5 * math.sin((y + f * 2) * PI / 8 + x * .7))
                khung.putpixel((x, f * 16 + y), mau[min(3, int(v * 4))] + (255,))
    khung.save(f'{TEX}/q_{ten}.png')
    json.dump({'animation': {'frametime': 2, 'interpolate': True}}, open(f'{TEX}/q_{ten}.png.mcmeta', 'w'))


def hop(mat, cx, cy, cz, sx, sy, sz):
    """Hộp theo tâm và kích thước (model 16 đơn vị = 1 ô khi scale 1)."""
    tu = [round(cx - sx / 2, 3), round(cy - sy / 2, 3), round(cz - sz / 2, 3)]
    den = [round(cx + sx / 2, 3), round(cy + sy / 2, 3), round(cz + sz / 2, 3)]
    assert all(-16 <= v <= 32 for v in tu + den), (mat, tu, den)
    uv = [0, 0, round(min(16, max(2, sx * 3)), 2), round(min(16, max(2, sy * 3)), 2)]
    return {'from': tu, 'to': den, 'shade': False,
            'faces': {f: {'uv': uv, 'texture': '#' + mat} for f in ('north', 'south', 'east', 'west', 'up', 'down')}}


def doan(mat, a, b, day, buoc=None):
    """Đoạn thẳng bất kỳ trong không gian, ghép từ các khối nhỏ liền nhau."""
    dai = math.dist(a, b)
    n = max(1, math.ceil(dai / (buoc or day * .75)))
    return [hop(mat, *[a[k] + (b[k] - a[k]) * i / n for k in range(3)], day, day, day) for i in range(n + 1)]


def cong(ngoai, giua, trong):
    """Cổng tròn trong mặt XY: vành dày, lưỡi lửa tỏa ra, xoáy năng lượng ở giữa."""
    e = []
    n = 40
    for i in range(n):  # vành chính hai lớp
        a = TAU * i / n
        c, s = math.cos(a), math.sin(a)
        e.append(hop(ngoai, 8 + c * 5.5, 8 + s * 5.5, 8, 1.15, 1.15, 2.4 if i % 2 else 1.8))
        e.append(hop(giua, 8 + c * 4.75, 8 + s * 4.75, 8, .75, .75, 3.0 if i % 4 == 0 else 2.0))
    for i in range(20):  # lưỡi lửa cuốn cùng một chiều
        a = TAU * i / 20
        dai = 2.2 if i % 2 == 0 else 1.35
        z = 8 + (.9 if i % 4 == 0 else -.9 if i % 4 == 2 else 0)
        for k, (mat, day) in enumerate(((ngoai, 1.1), (giua, .85), (trong, .55), (trong, .3))):
            r = 5.9 + dai * k / 3.2
            g = a + k * .11
            if r + day / 2 <= 8:
                e.append(hop(mat, 8 + math.cos(g) * r, 8 + math.sin(g) * r, z, day, day, day))
    for nhanh in range(5):  # xoáy hút vào tâm, lõm sâu dần
        for k in range(11):
            t = k / 11
            a = TAU * nhanh / 5 + t * 2.6
            r = 4.2 * (1 - t) + .5
            day = .95 * (1 - t) + .35
            e.append(hop(trong if t < .25 else giua if t < .65 else ngoai,
                         8 + math.cos(a) * r, 8 + math.sin(a) * r, 8 - t * 1.6, day, day, .6))
    for i in range(16):  # tàn lửa bay trước sau
        a, r = rnd.uniform(0, TAU), rnd.uniform(3, 7.6)
        e.append(hop(trong, 8 + math.cos(a) * r, 8 + math.sin(a) * r, 8 + rnd.choice((-1, 1)) * rnd.uniform(1.8, 3.4),
                     .4, .4, .4))
    return e


def set_(mau, vien):
    """Tia sét dọc trục Y: lõi trắng, áo màu, gãy khúc cả ba chiều, có nhánh."""
    moc = [(8, 0, 8), (10.6, 2.4, 7), (6.6, 4.4, 9.4), (9.6, 7.2, 10), (5.6, 9, 7.2), (10, 11.8, 6.4),
           (7, 13.8, 9), (8, 16, 8)]
    e = []
    for a, b in zip(moc, moc[1:]):
        e += doan('loi_trang', a, b, .8, .55)
        for lech in ((.7, 0, 0), (-.7, 0, 0), (0, 0, .7), (0, 0, -.7)):  # áo điện lệch bốn phía, hở lõi
            p = [a[k] + lech[k] for k in range(3)]
            q = [b[k] + lech[k] for k in range(3)]
            e += doan(mau if lech[0] else vien, p, q, .42, 1.15)
    for goc, d1, d2 in ((1, (3.2, 1.6, -1.2), (4.2, 3.8, -.4)), (3, (2.8, 1.0, 2.2), (4.6, .2, 3.4)),
                        (4, (-2.8, 1.4, -1.6), (-4.2, 3.6, -1)), (2, (-2.6, .8, 2.4), (-4, -.4, 3.8))):
        a = moc[goc]
        p = [max(.3, min(15.7, a[k] + d1[k])) for k in range(3)]
        q = [max(.3, min(15.7, a[k] + d2[k])) for k in range(3)]
        e += doan(mau, a, p, .6, .6) + doan(vien, p, q, .36, .55)
    return e


def cau_khoi(mat, tam, r, buoc, day, loc=lambda x, y, z: True):
    e = []
    n = int(r / buoc) + 1
    for i in range(-n, n + 1):
        for j in range(-n, n + 1):
            for k in range(-n, n + 1):
                d = math.sqrt(i * i + j * j + k * k) * buoc
                if r - buoc * .9 < d <= r and loc(i, j, k):
                    e.append(hop(mat, tam[0] + i * buoc, tam[1] + j * buoc, tam[2] + k * buoc, day, day, day))
    return e


def thien_thach():
    """Đá nham thạch nứt lửa, đuôi lửa kéo theo trục +Y."""
    t = (8, 5, 8)
    e = cau_khoi('da', t, 4.2, 1.4, 1.75, lambda i, j, k: (i * 7 + j * 3 + k * 5) % 5 != 0)
    e += cau_khoi('lua_cam', t, 4.0, 1.4, 1.4, lambda i, j, k: (i * 7 + j * 3 + k * 5) % 5 == 0)
    e.append(hop('lua_vang', *t, 4, 4, 4))
    for i in range(11):  # các dải lửa xoắn phía sau
        a = TAU * i / 11
        dai = rnd.uniform(7, 12)
        for s in range(9):
            f = s / 8
            r = 3.6 * (1 - f) + .4
            day = 1.7 * (1 - f) + .35
            mat = 'lua_vang' if f < .2 and i % 2 else 'lua_cam' if f < .55 else 'lua_do'
            e.append(hop(mat, 8 + math.cos(a + f * 2.2) * r, 6.5 + f * dai, 8 + math.sin(a + f * 2.2) * r, day, day, day))
    return e


def cot(loi, ao):
    e = [hop('loi_trang', 8, 8, 8, 1.6, 16, 1.6)]
    for i in range(4):  # bốn dải xoắn quanh lõi
        for s in range(30):
            a = TAU * i / 4 + s * .42
            e.append(hop(ao if s % 3 else loi, 8 + math.cos(a) * 2.6, .4 + s * .52, 8 + math.sin(a) * 2.6, .75, .75, .75))
    for y in (1.5, 8, 14.5):
        for i in range(20):
            a = TAU * i / 20
            e.append(hop(loi, 8 + math.cos(a) * 4.2, y, 8 + math.sin(a) * 4.2, .9, .45, .9))
    return e


def may_loi():
    """Đám mây sấm đặc bằng khối, gân điện bên trong (thay cho khói)."""
    e = []
    for cx, cy, cz, r in ((8, 8, 8, 4.4), (3.6, 7.4, 7, 3), (12.6, 7.6, 9, 3.2), (8.5, 8.2, 12.6, 2.9),
                          (7, 7.8, 3.4, 2.8), (9.5, 10.5, 7, 2.8)):
        e += cau_khoi('may', (cx, cy, cz), r, 1.35, 1.6, lambda i, j, k: j * 1.35 < r * .65)
    for _ in range(7):
        x, z = rnd.uniform(3, 13), rnd.uniform(3, 13)
        p = (x, 5, z)
        q = (x + rnd.uniform(-2, 2), 3.2, z + rnd.uniform(-2, 2))
        s = (q[0] + rnd.uniform(-2, 2), 1.4, q[2] + rnd.uniform(-2, 2))
        e += doan('loi_xanh', p, q, .45) + doan('loi_trang', q, s, .3)
    return e


def dan_tim():
    """Đạn phép: tinh thể nhọn hai đầu dọc trục Y, mảnh vỡ xoay quanh."""
    e = []
    for y, w in ((1, .8), (2.6, 1.8), (4.4, 2.8), (6.2, 3.8), (8, 4.6), (9.8, 3.8), (11.6, 2.8), (13.4, 1.8), (15, .8)):
        e.append(hop('tim', 8, y, 8, w, 1.9, w))
        e.append(hop('tim_sang', 8, y, 8, w * .45, 1.95, w + .25))
    for i in range(8):
        a = TAU * i / 8
        e.append(hop('tim_sang' if i % 2 else 'tim', 8 + math.cos(a) * 5, 8 + math.sin(a * 2) * 2.4,
                     8 + math.sin(a) * 5, 1.1, 2, 1.1))
    return e


def canh():
    """Một cánh thiên thần: gốc ở tâm model, xòe về +X. Cánh còn lại là bản quay 180°."""
    e = []
    xuong = [(8, 8, 8), (12, 12, 8), (17, 14.5, 8), (23, 13, 8), (28, 9, 8)]
    for a, b in zip(xuong, xuong[1:]):
        e += doan('thanh', a, b, 1.6, 1.0)
    for i in range(10):  # lông vũ tách rời, dài dần ra giữa cánh, viền vàng ở ngọn
        f = i / 9
        x = 9 + f * 19
        y = 8.6 + 5.6 * math.sin(f * PI * .82 + .15)
        dai = 6 + 10 * math.sin(f * PI * .72 + .28)
        ngon = (min(30.5, x + .5 + f * 6), y - dai, 8.6)
        e += doan('loi_trang' if i % 2 else 'thanh', (x, y, 8), ngon, .95, .7)
        e += doan('loi_vang', ngon, (min(31, ngon[0] + .4 + f), ngon[1] - 1.8, 8.6), .65, .5)
        e += doan('loi_vang', (x + .9, y, 7.2), (x + 1.5, y - dai * .3, 7.2), .7, .65)
    return e


def vong(mau, sang):
    e = []
    for i in range(44):
        a = TAU * i / 44
        c, s = math.cos(a), math.sin(a)
        e.append(hop(mau, 8 + c * 6.3, 8 + s * 6.3, 8, 1.15, 1.15, .9))
        if i % 2 == 0:
            e.append(hop(sang, 8 + c * 5.5, 8 + s * 5.5, 8, .6, .6, 1.4))
        if i % 4 == 0:
            e += doan(mau, (8 + c * 6.8, 8 + s * 6.8, 8),
                      (8 + math.cos(a + .18) * 7.7, 8 + math.sin(a + .18) * 7.7, 8), .55, .45)
    return e


# tên model -> khối. Tên trùng model phẳng cũ thì mọi chiêu đang dùng tự đổi sang 3D.
THAY = {
    'cong_do': cong('lua_do', 'lua_cam', 'lua_vang'),
    'cong_tim': cong('tim', 'loi_xanh', 'tim_sang'),
    'set_vang': set_('loi_vang', 'loi_vang'),
    'set_xanh': set_('loi_xanh', 'loi_xanh'),
    'set_do': set_('loi_do', 'loi_do'),
    'cau_lua': thien_thach(),
    'cot_sang': cot('loi_vang', 'thanh'),
}
# model mới, đúng thứ tự với Hinh.MAY_LOI.. VONG_LOI
MOI = [('may_loi', may_loi()), ('dan_tim', dan_tim()), ('canh3d', canh()),
       ('vong_lua', vong('lua_cam', 'lua_vang')), ('vong_loi', vong('loi_xanh', 'loi_trang'))]
FIRST = 940054

for ten in PAL:
    texture(ten)
for ten, els in list(THAY.items()) + MOI:
    mats = sorted({f['texture'][1:] for e in els for f in e['faces'].values()})
    json.dump({'textures': {**{m: f'tutienvfx:item/q_{m}' for m in mats}, 'particle': f'tutienvfx:item/q_{mats[-1]}'},
               'elements': els}, open(f'{MOD}/{ten}.json', 'w'), separators=(',', ':'))



def noi_khoi(ten, o=32):
    """Biến một ảnh hiệu ứng phẳng thành phù điêu khối: phần sáng dày hơn, màu và hoạt ảnh giữ nguyên."""
    f = f'{MOD}/{ten}.json'
    j = json.load(open(f))
    if 't' not in j.get('textures', {}):
        return 0
    els = j['elements']
    ngang = els[0]['from'][1] == els[0]['to'][1] == 8      # tấm nằm (vết nứt)
    if len(els) > 2 or not (ngang or els[0]['from'][2] == els[0]['to'][2] == 8):
        return 0                                           # đã là model khối
    im = Image.open(f"{PACK}/assets/tutienvfx/textures/item/{j['textures']['t'].split('/')[-1]}.png").convert('RGBA')
    w = im.width
    khung = [im.crop((0, i * w, w, (i + 1) * w)).resize((o, o), Image.BOX) for i in range(im.height // w)]
    muc = []
    for y in range(o):
        hang = []
        for x in range(o):
            px = max((k.getpixel((x, y)) for k in khung), key=lambda c: c[3])
            if px[3] < 70:
                hang.append(0)
                continue
            sang = (max(px[:3]) / 255) * (px[3] / 255)
            hang.append(3 if sang > .8 else 2 if sang > .5 else 1)
        muc.append(hang)
    day = {1: .3, 2: .75, 3: 1.35}
    k = 16 / o
    moi = []
    for y in range(o):
        x = 0
        while x < o:
            m = muc[y][x]
            if not m:
                x += 1
                continue
            x2 = x
            while x2 + 1 < o and muc[y][x2 + 1] == m:
                x2 += 1
            x0, x1, v0, v1 = x * k, (x2 + 1) * k, y * k, (y + 1) * k
            d = day[m]
            dung, lat = [x0, v0, x1, v1], [x1, v0, x0, v1]
            if ngang:
                tu, den = [x0, 8, v0], [x1, 8 + d * 1.3, v1]
                uv = {'up': dung, 'down': [x0, v1, x1, v0], 'north': dung, 'south': dung, 'east': dung, 'west': dung}
            else:
                tu, den = [x0, 16 - v1, 8 - d], [x1, 16 - v0, 8 + d]
                uv = {'south': dung, 'north': lat, 'east': dung, 'west': dung, 'up': dung, 'down': dung}
            moi.append({'from': tu, 'to': den, 'shade': True,
                        'faces': {n: {'uv': u, 'texture': '#t'} for n, u in uv.items()}})
            x = x2 + 1
    j['elements'] = moi
    json.dump(j, open(f, 'w'), separators=(',', ':'))
    return len(moi)


import glob, os
NOI = {os.path.basename(f)[:-5]: noi_khoi(os.path.basename(f)[:-5]) for f in sorted(glob.glob(f'{MOD}/*.json'))
       if os.path.basename(f)[:-5] not in THAY and not os.path.basename(f).startswith('icon_')}
NOI = {k: v for k, v in NOI.items() if v}
print('dựng khối từ ảnh phẳng:', len(NOI), 'model, nhiều nhất', max(NOI.values(), default=0), 'khối')

ids = {FIRST + i: f'tutienvfx:item/{n}' for i, (n, _) in enumerate(MOI)}
p = PACK + '/assets/minecraft/models/item/flint.json'
j = json.load(open(p))
o = {x['predicate']['custom_model_data']: x['model'] for x in j['overrides']}
o.update(ids)
j['overrides'] = [{'predicate': {'custom_model_data': k}, 'model': o[k]} for k in sorted(o)]
json.dump(j, open(p, 'w'), indent=1)
p = PACK + '/assets/minecraft/items/flint.json'
j = json.load(open(p))
o = {x['threshold']: x['model'] for x in j['model']['entries']}
o.update({k: {'type': 'minecraft:model', 'model': v} for k, v in ids.items()})
j['model']['entries'] = [{'threshold': k, 'model': o[k]} for k in sorted(o)]
json.dump(j, open(p, 'w'), indent=1)
print('3D:', len(THAY), 'thay,', len(MOI), 'mới;', sum(len(e) for e in list(THAY.values()) + [m[1] for m in MOI]), 'khối')

if len(sys.argv) > 2:  # ảnh xem trước
    from PIL import ImageDraw
    tat = list(THAY.items()) + MOI
    sheet = Image.new('RGB', (1600, 1200), (34, 38, 52))
    d = ImageDraw.Draw(sheet)
    for n, (ten, els) in enumerate(tat):
        ox, oy = 200 + n % 4 * 400, 200 + n // 4 * 400
        k = 11 if ten == 'canh3d' else 19
        dx = 9 if ten == 'canh3d' else 0
        ca, sa, cb, sb = math.cos(.5), math.sin(.5), math.cos(.3), math.sin(.3)
        quads = []
        for e in els:
            lo, hi = e['from'], e['to']
            mau = PAL[e['faces']['up']['texture'][1:]]
            for ax, val, sh, ci in ((2, 1, 1.0, 2), (0, 1, .8, 1), (1, 1, 1.1, 3)):
                u, v = [a for a in range(3) if a != ax]
                pts, zs = [], 0
                for a, b in ((0, 0), (1, 0), (1, 1), (0, 1)):
                    q = [0, 0, 0]
                    q[ax] = hi[ax] if val else lo[ax]
                    q[u] = hi[u] if a else lo[u]
                    q[v] = hi[v] if b else lo[v]
                    x, y, z = q[0] - 8 - dx, q[1] - 8, q[2] - 8
                    x, z = x * ca - z * sa, x * sa + z * ca
                    y, z = y * cb - z * sb, y * sb + z * cb
                    pts.append((ox + x * k, oy - y * k))
                    zs += z
                quads.append((zs, pts, tuple(min(255, int(c * sh)) for c in hexa(mau[ci]))))
        for _, pts, c in sorted(quads, key=lambda q: q[0]):
            d.polygon(pts, fill=c)
        d.text((ox - 30, oy + 180), ten, fill=(240, 240, 240))
    sheet.save(sys.argv[2])
