# Sinh texture riêng cho từng món trong vatpham.yml + resource pack. Chạy từ thư mục gốc dự án.
import json, os, re, shutil, zipfile
from PIL import Image, ImageDraw
YML="src/main/resources/vatpham.yml"; BASE=910000
TIER=[(170,170,170),(235,235,235),(90,210,90),(70,200,200),(90,120,240),(200,90,220),(230,190,60),(240,130,40),(230,60,60),(255,225,120)]
W,K,BR,GD,PA,RD=(255,255,255,255),(35,25,35,255),(130,85,45,255),(240,195,60,255),(236,218,150,255),(200,40,40,255)

def ve(loai, c):
    im=Image.new("RGBA",(16,16)); d=ImageDraw.Draw(im); c=c+(255,)
    toi=tuple(int(x*.6) for x in c[:3])+(255,)
    E=d.ellipse; R=d.rectangle; P=d.polygon; L=d.line
    def phu(ky):  # lá bùa
        R((4,1,11,14),PA); R((4,1,11,2),c); R((4,13,11,14),c); L(ky,RD)
    def sach(ky):  # sách bí kíp
        R((3,2,12,13),c); R((3,2,4,13),toi); L((5,13,12,13),W); L(ky,W)
    def binh(ky):  # hồ lô đan
        E((5,3,10,7),c); E((3,6,12,14),c); R((7,1,8,3),BR); L(ky,W)
    s={
    # tu tiên
    "linhkhidan": lambda:(E((3,3,12,12),c),E((5,5,10,10),toi),E((6,6,9,9),W)),
    "hoihuyetdan": lambda: binh([(7,9),(7,12),(7,10),(6,10),(9,10)]),
    "cuonglucphu": lambda: phu([(6,4),(9,4),(6,8),(9,11)]),
    "kimcangphu": lambda: phu([(6,5),(9,5),(9,10),(6,10),(6,5)]),
    "thanhanhphu": lambda: phu([(9,3),(6,7),(9,7),(6,12)]),
    "phithanphu": lambda:(P([(2,13),(5,6),(13,2),(11,9),(5,12)],c),L((2,14,12,3),W)),
    "danhandan": lambda:(P([(1,8),(5,4),(10,4),(14,8),(10,11),(5,11)],W),E((5,5,10,10),c),E((7,7,8,8),K)),
    "tihoachau": lambda:(E((3,4,12,13),c),P([(5,5),(8,1),(9,4),(11,3),(10,7)],(255,140,30,255)),E((5,7,7,9),W)),
    "thuytucdan": lambda:(P([(8,1),(12,8),(11,13),(8,14),(5,13),(4,8)],c),L((6,9,6,11),W)),
    "hothephu": lambda:(P([(2,2),(13,2),(12,9),(8,14),(3,9)],c),P([(5,4),(10,4),(10,8),(8,11),(5,8)],PA)),
    "thanhtamdan": lambda:([E(b,c) for b in ((6,1,9,7),(1,6,7,9),(8,6,14,9),(6,8,9,14))],E((6,6,9,9),GD)),
    "tich_coc": lambda:(P([(3,6),(12,6),(14,12),(12,14),(3,14),(1,12)],c),R((5,4,10,5),BR),P([(5,3),(8,1),(10,3)],toi)),
    "phatmoc": lambda: sach([(8,4),(8,11),(8,5),(11,5),(11,7),(8,7)]),
    "khaimach": lambda: sach([(6,6),(9,4),(11,6),(9,4),(9,11)]),
    "linhnong": lambda: sach([(9,11),(9,5),(7,4),(9,7),(11,4)]),
    "tramyeu": lambda: sach([(10,4),(6,9),(7,10),(5,8),(6,9),(5,11)]),
    # hỗ trợ chế tạo
    "khikhi": lambda: sach([(6,4),(11,4),(11,10),(6,10),(6,4)]),
    "tubo": lambda:(P([(3,7),(6,3),(11,4),(13,9),(10,13),(4,12)],c),L([(6,4),(8,7),(7,9),(10,12)],W)),
    "sacben": lambda:(L((4,11,12,3),c,3),L((5,10,12,3),W),L((2,9,7,14),GD,2),L((2,13,4,11),BR,2)),
    "hieusuat": lambda:(L((3,13,11,5),BR,2),P([(4,2),(10,2),(14,6),(14,12),(12,7),(9,4)],c)),
    "baoho": lambda:(P([(2,3),(6,2),(8,4),(10,2),(14,3),(14,7),(12,7),(12,14),(4,14),(4,7),(2,7)],c),L((8,5,8,13),GD)),
    "truongton": lambda:(E((3,3,12,12),outline=c,width=3),E((6,0,9,3),W),E((6,6,9,9),GD)),
    # nguyên liệu
    "linhmoc": lambda:(P([(2,10),(10,2),(14,6),(6,14)],BR),E((1,9,7,15),PA),E((3,11,5,13),BR),L((8,7,11,4),c,2)),
    "huyenthiet": lambda:(P([(1,11),(4,6),(12,6),(15,11),(13,13),(3,13)],(70,70,85,255)),P([(4,6),(12,6),(11,8),(5,8)],c)),
    "linhthach": lambda:(P([(7,1),(10,5),(10,13),(5,13),(5,5)],c),P([(2,8),(5,10),(5,14),(2,13)],toi),P([(13,7),(10,10),(10,14),(13,13)],toi),L((7,3,7,11),W)),
    "yeudan": lambda:(E((2,2,13,13),toi),E((4,4,11,11),c),L([(6,9),(8,6),(10,9)],K),E((5,4,6,5),W)),
    "yeucot": lambda:(L((4,12,12,4),PA,3),[E(b,PA) for b in ((1,10,5,13),(3,12,6,15),(10,1,13,4),(12,3,15,6))],L((7,9,9,7),c,3)),
    "linhdiep": lambda:(P([(2,13),(3,6),(8,2),(14,1),(13,7),(9,12)],c),L((1,14,12,3),toi)),
    "linhto": lambda:(E((3,3,12,12),c),[L(x,W) for x in ((4,6,11,9),(5,11,11,5),(6,3,9,12))],R((2,1,13,2),BR),R((2,13,13,14),BR)),
    "linhthuy": lambda:(R((6,1,9,2),BR),R((7,3,8,5),W),E((3,5,12,14),outline=W),E((4,8,11,13),c)),
    "hoatinh": lambda:(P([(8,0),(11,5),(13,4),(13,10),(10,14),(5,14),(2,10),(4,5),(6,7)],c),P([(8,6),(10,10),(8,13),(6,10)],GD)),
    "phuchi": lambda:(R((5,1,13,12),toi),R((3,3,11,14),PA),R((3,3,11,4),c),R((3,13,11,14),c)),
    }
    s[loai]()
    # viền tối để nổi trên ô túi đồ
    out=im.copy()
    for x in range(16):
        for y in range(16):
            if im.getpixel((x,y))[3]==0 and any(0<=x+a<16 and 0<=y+b<16 and im.getpixel((x+a,y+b))[3] for a,b in ((1,0),(-1,0),(0,1),(0,-1))):
                out.putpixel((x,y),K)
    return out

def ghi(p, obj):
    os.makedirs(os.path.dirname(p),exist_ok=True); json.dump(obj,open(p,"w"),indent=1)

txt=open(YML,encoding="utf-8").read()
ids=re.findall(r"^  (\w+):$",txt,re.M)
root="build-pack"; shutil.rmtree(root,ignore_errors=True)
os.makedirs(root+"/assets/tutien/textures/item")
for i in ids:
    loai,t=i.rsplit("_",1)
    ve(loai,TIER[int(t)-1]).save(f"{root}/assets/tutien/textures/item/{i}.png")
    ghi(f"{root}/assets/tutien/models/item/{i}.json",{"parent":"minecraft:item/generated","textures":{"layer0":f"tutien:item/{i}"}})
so={i:BASE+n+1 for n,i in enumerate(ids)}; het=BASE+len(ids)+1
# Dòng máu: vật phẩm Băng Tâm + biểu tượng bông tuyết trên thanh tiến trình
def bong(n):
    im=Image.new("RGBA",(n,n)); d=ImageDraw.Draw(im); a,m,b=0,n//2,n-1; c=(140,220,255,255)
    for l in ((m,a,m,b),(a,m,b,m),(1,1,b-1,b-1),(1,b-1,b-1,1)): d.line(l,fill=c)
    d.point((m,m),fill=(255,255,255,255)); return im
# Vật phẩm Dòng Máu Băng Giá
VIEN,DAM,XANH,NHAT,TRANG=(12,28,70,255),(35,95,190,255),(70,175,240,255),(165,230,255,255),(255,255,255,255)
def dm(ten,ve_):
    im=Image.new("RGBA",(16,16)); ve_(ImageDraw.Draw(im))
    out=im.copy()
    for x in range(16):
        for y in range(16):
            if im.getpixel((x,y))[3]==0 and any(0<=x+a<16 and 0<=y+b<16 and im.getpixel((x+a,y+b))[3] for a,b in ((1,0),(-1,0),(0,1),(0,-1))):
                out.putpixel((x,y),VIEN)
    out.save(f"{root}/assets/tutien/textures/item/{ten}.png")
    ghi(f"{root}/assets/tutien/models/item/{ten}.json",{"parent":"minecraft:item/generated","textures":{"layer0":f"tutien:item/{ten}"}})
def tam(d):  # Băng Tâm: tinh thể
    d.polygon([(7,1),(8,1),(12,6),(8,14),(7,14),(3,6)],fill=XANH)
    d.polygon([(7,1),(3,6),(7,14)],fill=NHAT); d.polygon([(8,6),(12,6),(8,14)],fill=DAM)
    d.line([(4,6),(11,6)],fill=TRANG); d.point([(7,3),(6,4),(13,2),(2,12)],fill=TRANG)
def tien(d):  # Băng Tiễn: mũi tên băng
    d.line([(2,13),(10,5)],fill=XANH,width=2)
    d.polygon([(14,1),(13,8),(10,5),(7,2)],fill=NHAT); d.line([(13,2),(10,5)],fill=TRANG)
    d.line([(1,11),(4,11),(4,14)],fill=DAM); d.line([(2,9),(6,9),(6,13)],fill=NHAT)
def ha(d):  # Kỷ Băng Hà: gai băng trồi lên
    d.polygon([(1,14),(3,6),(6,14)],fill=XANH); d.polygon([(10,14),(13,4),(15,14)],fill=DAM)
    d.polygon([(4,14),(8,1),(12,14)],fill=NHAT); d.line([(8,3),(8,12)],fill=TRANG)
    d.line([(1,14),(14,14)],fill=DAM)
def tim(d):  # Trái Tim Băng
    d.ellipse((1,2,8,9),fill=XANH); d.ellipse((7,2,14,9),fill=XANH)
    d.polygon([(1,7),(14,7),(8,14),(7,14)],fill=XANH)
    d.polygon([(8,7),(13,7),(8,13)],fill=DAM); d.line([(3,4),(4,3)],fill=TRANG,width=2)
    d.line([(8,5),(6,8),(9,9),(7,12)],fill=NHAT)
def khien(d):  # Phản Xạ: khiên băng
    d.polygon([(2,2),(13,2),(12,9),(8,14),(7,14),(3,9)],fill=DAM)
    d.polygon([(4,4),(11,4),(10,8),(8,11),(7,11),(5,8)],fill=XANH)
    d.line([(7,4),(7,10)],fill=TRANG); d.line([(5,6),(10,6)],fill=TRANG); d.point([(5,4),(10,8)],fill=NHAT)
def khoi(d):  # Khối băng luyện máu
    d.polygon([(8,1),(14,4),(8,7),(1,4)],fill=NHAT); d.polygon([(1,4),(8,7),(8,14),(1,11)],fill=XANH)
    d.polygon([(14,4),(8,7),(8,14),(14,11)],fill=DAM)
    d.line([(3,7),(6,10)],fill=TRANG); d.line([(10,11),(12,8)],fill=NHAT); d.point([(6,3),(9,4)],fill=TRANG)
for ten,f in (("bang_tam",tam),("dm_chieu1",tien),("dm_chieu2",ha),("dm_chieu3",tim),("dm_chieu4",khien),("dm_khoi_luyen",khoi)): dm(ten,f)
def tia(d):  # Adrenaline: tim đỏ và tia sét
    do_=(215,40,55,255)
    d.ellipse((1,2,8,9),fill=do_); d.ellipse((7,2,14,9),fill=do_); d.polygon([(1,7),(14,7),(8,14),(7,14)],fill=do_)
    d.polygon([(9,1),(4,9),(7,9),(6,15),(12,6),(9,6),(11,1)],fill=(255,225,60,255))
dm("dm_adrenaline",tia)
DO_,DOD,VG,TR=(215,40,55,255),(120,10,25,255),(255,205,60,255),(255,245,235,255)
def a1(d):  # Thức Tỉnh: vương miện lửa đỏ
    d.polygon([(2,13),(1,4),(5,8),(8,1),(11,8),(14,4),(13,13)],fill=DO_); d.polygon([(4,12),(8,5),(11,12)],fill=VG); d.line([(3,14),(12,14)],fill=DOD,width=2)
def a2(d):  # Nhịp Tim: tim và đường điện tim
    d.ellipse((1,2,8,9),fill=DO_); d.ellipse((7,2,14,9),fill=DO_); d.polygon([(1,7),(14,7),(8,14),(7,14)],fill=DO_)
    d.line([(1,8),(5,8),(6,4),(9,12),(10,8),(14,8)],fill=TR)
def a3(d):  # Cú Đấm Nghiêm Túc
    d.rectangle((3,5,12,12),fill=VG); d.rectangle((3,3,11,6),fill=(255,230,150,255))
    for x in (5,7,9): d.line([(x,3),(x,6)],fill=DOD)
    d.rectangle((5,13,11,14),fill=DO_); d.line([(1,1),(2,3)],fill=TR); d.line([(14,1),(13,3)],fill=TR); d.line([(15,7),(13,7)],fill=TR)
def a4(d):  # Kẻ Săn Mồi: ba vết cào và mắt đỏ
    d.ellipse((1,1,14,14),fill=(35,5,20,255))
    for k in (0,4,8): d.line([(2+k,12),(6+k,3)],fill=DO_,width=2)
    d.point([(4,4),(11,11)],fill=VG)
def khoi_mau(d):
    d.polygon([(8,1),(14,4),(8,7),(1,4)],fill=(230,70,70,255)); d.polygon([(1,4),(8,7),(8,14),(1,11)],fill=DO_)
    d.polygon([(14,4),(8,7),(8,14),(14,11)],fill=DOD); d.line([(3,7),(6,10)],fill=TR); d.line([(10,11),(12,8)],fill=VG)
for ten,f in (("ad_chieu1",a1),("ad_chieu2",a2),("ad_chieu3",a3),("ad_chieu4",a4),("ad_khoi_luyen",khoi_mau)): dm(ten,f)
an=Image.new("RGBA",(16,16)); ad=ImageDraw.Draw(an)
ad.polygon([(5,1),(10,1),(11,3),(10,14),(5,14),(4,3)],fill=(226,207,151,255),outline=(63,40,28,255))
ad.line([(6,4),(9,4),(7,6),(9,8),(6,10),(9,12)],fill=(174,35,43,255),width=1)
ad.line([(4,3),(11,3)],fill=(191,47,44,255),width=1)
an.save(root+"/assets/tutien/textures/item/an_phu.png")
ghi(root+"/assets/tutien/models/item/an_phu.json",{"parent":"minecraft:item/generated","textures":{"layer0":"tutien:item/an_phu"}})
os.makedirs(root+"/assets/tutien/textures/font")
bong(9).save(root+"/assets/tutien/textures/font/bang.png")
ghi(root+"/assets/minecraft/font/default.json",{"providers":[{"type":"bitmap","file":"tutien:font/bang.png","ascent":8,"height":9,"chars":["\ue000"]}]})
so["bang_tam"]=920001
# 1.21.1 - 1.21.3
m=lambda x:{"type":"minecraft:model","model":x}
# 5 hệ (/he). Thứ tự phải khớp enum He trong NguyenTo.java.
# (tên, vật liệu, parent gốc của Minecraft, màu)
HE=[("hoa","blaze_rod","minecraft:item/handheld",(255,92,28,255)),
    ("dien","lightning_rod","minecraft:block/lightning_rod",(255,225,48,255)),
    ("thien","feather","minecraft:item/generated",(235,245,255,255)),
    ("phong","phantom_membrane","minecraft:item/generated",(85,220,150,255)),
    ("cong","amethyst_shard","minecraft:item/generated",(190,90,255,255))]

def ve_he(ten, mau):
    im=Image.new("RGBA",(16,16)); d=ImageDraw.Draw(im)
    toi=tuple(int(c*.48) for c in mau[:3])+(255,)
    sang=tuple(min(255,int(c*1.25)) for c in mau[:3])+(255,)
    if ten=="hoa":
        d.polygon([(8,1),(10,5),(13,6),(11,9),(12,13),(8,15),(4,13),(4,9),(6,7)],fill=toi)
        d.polygon([(8,3),(9,7),(11,8),(10,11),(11,13),(7,13),(6,11),(7,8)],fill=mau)
        d.polygon([(8,6),(9,9),(8,12),(7,10)],fill=sang)
    elif ten=="dien":
        d.polygon([(9,1),(4,9),(7,9),(5,15),(12,6),(9,6)],fill=toi)
        d.polygon([(9,2),(5,8),(8,8),(6,13),(11,6),(8,6)],fill=mau)
        d.point((8,4),fill=sang); d.point((7,10),fill=sang)
    elif ten=="thien":
        d.polygon([(8,1),(13,6),(10,8),(13,12),(8,15),(3,12),(6,8),(3,6)],fill=toi)
        d.polygon([(8,2),(11,6),(9,8),(11,11),(8,13),(5,11),(7,8),(5,6)],fill=mau)
        d.line([(8,3),(8,13)],fill=sang); d.point((8,6),fill=sang)
    elif ten=="phong":
        d.polygon([(2,5),(8,7),(14,3),(12,8),(15,11),(8,9),(3,14),(5,9)],fill=toi)
        d.polygon([(3,5),(8,7),(13,4),(11,8),(13,10),(8,9),(4,12),(6,8)],fill=mau)
        d.line([(5,6),(9,7),(12,5)],fill=sang)
    else:
        d.polygon([(8,1),(12,4),(14,8),(11,12),(8,15),(5,12),(2,8),(4,4)],fill=toi)
        d.polygon([(8,2),(11,5),(12,8),(10,11),(8,13),(6,11),(4,8),(5,5)],fill=mau)
        d.polygon([(8,4),(10,7),(8,11),(6,7)],fill=sang)
    return im

for n,(ten,vat,goc,mau) in enumerate(HE):
    cmd=930001+n
    ve_he(ten,mau).save(f"{root}/assets/tutien/textures/item/he_{ten}.png")
    ghi(f"{root}/assets/tutien/models/item/he_{ten}.json",{"parent":"minecraft:item/handheld" if ten=="hoa" else "minecraft:item/generated","textures":{"layer0":f"tutien:item/he_{ten}"}})
    cu={"parent":goc}
    if not goc.startswith("minecraft:block/"): cu["textures"]={"layer0":f"minecraft:item/{vat}"}
    cu["overrides"]=[{"predicate":{"custom_model_data":cmd},"model":f"tutien:item/he_{ten}"},
                     {"predicate":{"custom_model_data":cmd+1},"model":f"minecraft:item/{vat}_goc"}]
    ghi(f"{root}/assets/minecraft/models/item/{vat}.json",cu)
    # bản sao model gốc, tránh override tự trỏ vào chính nó
    ghi(f"{root}/assets/minecraft/models/item/{vat}_goc.json",{k:v for k,v in cu.items() if k!="overrides"})
    # 1.21.4+: model gốc phải không có override nên trỏ sang bản _goc
    goc_moi=m(f"minecraft:item/{vat}_goc")
    ghi(f"{root}/assets/minecraft/items/{vat}.json",{"model":{"type":"minecraft:range_dispatch","property":"minecraft:custom_model_data","fallback":goc_moi,
      "entries":[{"threshold":cmd,"model":m(f"tutien:item/he_{ten}")},{"threshold":cmd+1,"model":goc_moi}]}})
muc=[(so[i],f"tutien:item/{i}") for i in ids]+[(het,"minecraft:item/paper"),(920001,"tutien:item/bang_tam"),(920002,"minecraft:item/paper"),(920010,"tutien:item/an_phu")]+[(920011+k,f"tutien:item/dm_chieu{k+1}") for k in range(4)]+[(920015,"minecraft:item/paper"),(920030,"tutien:item/dm_adrenaline"),(920031,"minecraft:item/paper")]+[(920032+k,f"tutien:item/ad_chieu{k+1}") for k in range(4)]+[(920036,"minecraft:item/paper")]
ghi(root+"/assets/minecraft/models/item/paper.json",{"parent":"minecraft:item/generated","textures":{"layer0":"minecraft:item/paper"},
  "overrides":[{"predicate":{"custom_model_data":n},"model":x} for n,x in muc]})
# 1.21.4+
ghi(root+"/assets/minecraft/items/paper.json",{"model":{"type":"minecraft:range_dispatch","property":"minecraft:custom_model_data","fallback":m("minecraft:item/paper"),
  "entries":[{"threshold":n,"model":m(x)} for n,x in muc]}})
# Mảnh nguyên tố (CustomModelData 930101-930105) trên prismarine_shard
MAU=[(255,110,30),(255,230,50),(240,245,255),(140,165,255),(220,90,240)]
goc={"parent":"minecraft:item/generated","textures":{"layer0":"minecraft:item/prismarine_shard"}}
ov=[];en=[]
for n,((ten,_,_,_),c) in enumerate(zip(HE,MAU)):
    im=Image.new("RGBA",(16,16)); d=ImageDraw.Draw(im)
    d.polygon([(9,1),(13,6),(8,14),(3,11),(5,5)],fill=c+(255,),outline=(35,25,35,255))
    d.line([(9,3),(6,10)],fill=(255,255,255,255))
    im.save(f"{root}/assets/tutien/textures/item/manh_{ten}.png")
    ghi(f"{root}/assets/tutien/models/item/manh_{ten}.json",{"parent":"minecraft:item/generated","textures":{"layer0":f"tutien:item/manh_{ten}"}})
    ov.append({"predicate":{"custom_model_data":930101+n},"model":f"tutien:item/manh_{ten}"})
    en.append({"threshold":930101+n,"model":m(f"tutien:item/manh_{ten}")})
ov.append({"predicate":{"custom_model_data":930106},"model":"minecraft:item/prismarine_shard_goc"})
ghi(root+"/assets/minecraft/models/item/prismarine_shard_goc.json",goc)
ghi(root+"/assets/minecraft/models/item/prismarine_shard.json",{**goc,"overrides":ov})
en.append({"threshold":930106,"model":m("minecraft:item/prismarine_shard_goc")})
ghi(root+"/assets/minecraft/items/prismarine_shard.json",{"model":{"type":"minecraft:range_dispatch","property":"minecraft:custom_model_data","fallback":m("minecraft:item/prismarine_shard_goc"),"entries":en}})
# Công cụ luyện máu trên packed_ice (CustomModelData 920020)
pg={"parent":"minecraft:block/packed_ice"}
ghi(root+"/assets/minecraft/models/item/packed_ice.json",{**pg,"overrides":[{"predicate":{"custom_model_data":920020},"model":"tutien:item/dm_khoi_luyen"},{"predicate":{"custom_model_data":920021},"model":"minecraft:item/packed_ice_goc"}]})
ghi(root+"/assets/minecraft/models/item/packed_ice_goc.json",pg)
ghi(root+"/assets/minecraft/items/packed_ice.json",{"model":{"type":"minecraft:range_dispatch","property":"minecraft:custom_model_data","fallback":m("minecraft:item/packed_ice_goc"),
  "entries":[{"threshold":920020,"model":m("tutien:item/dm_khoi_luyen")},{"threshold":920021,"model":m("minecraft:item/packed_ice_goc")}]}})
# Khối Huyết Luyện trên nether_wart_block (CustomModelData 920040)
nw={"parent":"minecraft:block/nether_wart_block"}
ghi(root+"/assets/minecraft/models/item/nether_wart_block.json",{**nw,"overrides":[{"predicate":{"custom_model_data":920040},"model":"tutien:item/ad_khoi_luyen"},{"predicate":{"custom_model_data":920041},"model":"minecraft:item/nether_wart_block_goc"}]})
ghi(root+"/assets/minecraft/models/item/nether_wart_block_goc.json",nw)
ghi(root+"/assets/minecraft/items/nether_wart_block.json",{"model":{"type":"minecraft:range_dispatch","property":"minecraft:custom_model_data","fallback":m("minecraft:item/nether_wart_block_goc"),
  "entries":[{"threshold":920040,"model":m("tutien:item/ad_khoi_luyen")},{"threshold":920041,"model":m("minecraft:item/nether_wart_block_goc")}]}})
def loi_(d):  # Cửu Thiên Thần Lôi (thay icon gió)
    d.ellipse((1,1,14,14),fill=(40,45,110,255))
    d.polygon([(10,1),(4,8),(7,8),(5,15),(12,6),(9,6),(12,1)],fill=(245,250,255,255))
    d.line([(2,10),(4,12)],fill=(140,165,255,255)); d.line([(12,10),(14,8)],fill=(140,165,255,255))
dm("he_phong",loi_)
ghi(root+"/pack.mcmeta",{"pack":{"description":"TuTien - do custom","pack_format":34,"supported_formats":[34,99],"min_format":34,"max_format":99}})
with zipfile.ZipFile("TuTien-resourcepack.zip","w",zipfile.ZIP_DEFLATED) as z:
    for d,_,fs in os.walk(root):
        for f in fs: z.write(os.path.join(d,f),os.path.relpath(os.path.join(d,f),root))
# gắn số model vào vatpham.yml
txt=re.sub(r"\n    model: \d+","",txt)
def gan(k):
    return f"  {k[1]}:\n{k[2]}    vat-lieu: PAPER\n    model: {so[k[1]]}\n"
txt=re.sub(r"^  (\w+):\n(    ten: .*\n)    vat-lieu: \w+\n",gan,txt,flags=re.M)
open(YML,"w",encoding="utf-8").write(txt)
# ảnh xem trước: mỗi hàng 1 dòng vật phẩm, 10 phẩm
rows=len(ids)//10; half=(rows+1)//2
pv=Image.new("RGBA",(2*10*36+24,half*36),(55,55,60,255))
for n,i in enumerate(ids):
    r,col=divmod(n,10)
    ic=Image.open(f"{root}/assets/tutien/textures/item/{i}.png").resize((32,32),Image.NEAREST)
    pv.alpha_composite(ic,((r//half)*384+col*36+2,(r%half)*36+2))
pv.save("/tmp/preview.png"); shutil.rmtree(root)
print(len(ids))
