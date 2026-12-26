#!/usr/bin/env python3
"""First evidence-based classifier for the real Garden scan: dense per-crop XZ regions, ignoring decorative crops."""
import sys, os, collections
from PIL import Image, ImageDraw
src,out=sys.argv[1],sys.argv[2]; os.makedirs(out,exist_ok=True)
CROPS={"minecraft:wheat":(242,201,76),"minecraft:carrots":(242,153,74),"minecraft:potatoes":(214,168,95),"minecraft:nether_wart":(142,42,60),
       "minecraft:sugar_cane":(0,200,120),"minecraft:sunflower":(255,225,0),"minecraft:red_mushroom":(220,50,50),
       "minecraft:brown_mushroom":(160,110,70),"minecraft:cactus":(40,160,80),"minecraft:melon":(80,200,80),
       "minecraft:melon_stem":(80,200,80),"minecraft:pumpkin":(255,140,0),"minecraft:pumpkin_stem":(255,140,0),
       "minecraft:cocoa":(150,80,40)}
rows=[]; pos=collections.defaultdict(set)
for line in open(src,encoding='utf8'):
    x,y,z,b=line.rstrip('\n').split('\t'); x=int(x);y=int(y);z=int(z);rows.append((x,y,z,b))
    if b in CROPS:pos[b].add((x,z))
regions=[]
for crop,cells in pos.items():
    unseen=set(cells)
    while unseen:
        seed=unseen.pop(); stack=[seed]; comp=[seed]
        while stack:
            x,z=stack.pop()
            for dx in range(-3,4):
                for dz in range(-3,4):
                    q=(x+dx,z+dz)
                    if q in unseen: unseen.remove(q);stack.append(q);comp.append(q)
        if len(comp)<100:continue
        xs=[p[0] for p in comp];zs=[p[1] for p in comp]
        regions.append({"crop":crop,"minX":min(xs),"maxX":max(xs),"minZ":min(zs),"maxZ":max(zs),"cropColumns":len(comp),"estimate":True})
S=2;W=1000;H=1000;OX=OY=30
im=Image.new('RGB',(W,H),(15,15,20));d=ImageDraw.Draw(im)
for n in range(0,481,50): d.text((OX+n*S,OY-18),str(n),fill='white');d.line([OX+n*S,OY,OX+n*S,OY+960],fill=(60,60,60));d.text((OX-26,OY+n*S),str(n),fill='white');d.line([OX,OY+n*S,OX+960,OY+n*S],fill=(60,60,60))
for (x,z),_ in [(p,0) for p in set().union(*pos.values())]: pass
for crop,cells in pos.items():
    for x,z in cells:
        # tiny crop presence marks; boxes carry classification
        d.rectangle([OX+x*S,OY+z*S,OX+x*S+1,OY+z*S+1],fill=CROPS[crop])
for i,r in enumerate(sorted(regions,key=lambda r:(r['minZ'],r['minX'],r['crop']))):
    r['id']=f"guess-{i+1}"; c=CROPS[r['crop']];x1=OX+r['minX']*S;z1=OY+r['minZ']*S;x2=OX+(r['maxX']+1)*S-1;z2=OY+(r['maxZ']+1)*S-1
    d.rectangle([x1-2,z1-2,x2+2,z2+2],outline=(255,255,255),width=3); d.rectangle([x1-1,z1-1,x2+1,z2+1],outline=c,width=3)
    d.rectangle([x1,z1-18,x1+190,z1-1],fill=(0,0,0));d.text((x1+2,z1-15),f"{r['id']} {r['crop'].split(':')[1]} cols={r['cropColumns']}",fill=c)
im.save(os.path.join(out,'farm-guesses.png'))
with open(os.path.join(out,'farm-guesses.txt'),'w') as f:
    f.write("Dense crop clusters in GroveManDan-gardenscan (gap tolerance 3 XZ cells; clusters<100 crop columns ignored as decorative)\n")
    for r in regions:
        f.write(f"{r['id']}: {r['crop']} bounds x={r['minX']}..{r['maxX']} z={r['minZ']}..{r['maxZ']} footprint={r['maxX']-r['minX']+1}x{r['maxZ']-r['minZ']+1} cropColumns={r['cropColumns']}\n")
        inside=[b for x,y,z,b in rows if r['minX']<=x<=r['maxX'] and r['minZ']<=z<=r['maxZ']]
        cnt=collections.Counter(inside); f.write("  palette top: "+", ".join(f"{k}={v}" for k,v in cnt.most_common(18))+"\n")
        ys=collections.defaultdict(int)
        for x,y,z,b in rows:
            if r['minX']<=x<=r['maxX'] and r['minZ']<=z<=r['maxZ']: ys[y]+=1
        f.write("  y counts: "+", ".join(f"{y}:{n}" for y,n in sorted(ys.items()))+"\n")
print(f"regions={len(regions)}")
for r in regions:print(r)
