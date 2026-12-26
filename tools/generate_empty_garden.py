#!/usr/bin/env python3
"""Generate an empty Garden test template from the authoritative Swofty Garden plot config (5x5 plots, 96x96).
Scan-local coordinates 0..479 correspond to Garden world coords -240..239 (offset +240).
Outputs a Sponge v2 .schem of a 480x1x480 Bedrock floor, plot metadata and a labeled grid preview.
"""
import sys, os, gzip, struct, json, csv
from PIL import Image, ImageDraw, ImageFont
OUT=sys.argv[1]; os.makedirs(OUT,exist_ok=True)
W=L=480; N=5; P=96; OFFSET=240
IDS=[["north_west_far","north_outer_west","north_far","north_outer_east","north_east_far"],
     ["west_outer_north","north_west","north","north_east","east_outer_north"],
     ["west_far","west","central","east","east_far"],
     ["west_outer_south","south_west","south","south_east","east_outer_south"],
     ["south_west_far","south_outer_west","south_far","south_outer_east","south_east_far"]]
rows=[]
for r in range(N):
    for c in range(N):
        rows.append(dict(plot=IDS[r][c],col=c,row=r,local_min_x=c*P,local_max_x=c*P+P-1,local_min_z=r*P,local_max_z=r*P+P-1,world_min_x=c*P-OFFSET,world_max_x=c*P-OFFSET+P-1,world_min_z=r*P-OFFSET,world_max_z=r*P-OFFSET+P-1,size=96))
with open(os.path.join(OUT,'garden-plots-96.csv'),'w',newline='') as f:
    w=csv.DictWriter(f,fieldnames=rows[0].keys());w.writeheader();w.writerows(rows)
json.dump({'source':'Swofty-Developments/HypixelRecreation refs/upstream/master configuration/skyblock/garden/plots.yml at05609c1b','plot_size':96,'world_bounds':{'min_x':-240,'max_x':239,'min_z':-240,'max_z':239},'scan_local_offset':{'x':240,'z':240},'template':{'width':480,'height':1,'length':480,'block':'minecraft:bedrock'},'plots':rows},open(os.path.join(OUT,'garden-plots-96.json'),'w'),indent=2)
# Sponge v2 NBT: 480x1x480, all Bedrock. Palette air0/bedrock1, every varint=1.
def s(v):
    b=v.encode('utf8');return struct.pack('>H',len(b))+b
def named(t,n,p):return bytes([t])+s(n)+p
def i(v):return struct.pack('>i',v)
root=b'\x0a'+s('')+named(10,'Schematic',b'')+named(3,'Width',i(W))+named(3,'Height',i(1))+named(3,'Length',i(L))
pal=named(3,'minecraft:air',i(0))+named(3,'minecraft:bedrock',i(1))+b'\x00'
data=bytes([1])*(W*L)
root+=named(10,'Palette',pal)+named(7,'BlockData',i(len(data))+data)+b'\x00\x00'
schem=os.path.join(OUT,'empty-garden-bedrock-480x1x480.schem')
open(schem,'wb').write(gzip.compress(root,compresslevel=9))
print('schem',schem,'compressed',os.path.getsize(schem),'bedrock',len(data))
# Preview: 2px per block, world coords + local coords, authoritative plot ids.
S=2; M=105; sz=W*S; im=Image.new('RGB',(sz+2*M,sz+2*M),(16,17,22)); d=ImageDraw.Draw(im)
for r in range(N):
    for c in range(N):
        x0=M+c*P*S;z0=M+r*P*S; shade=(52,57,66) if (r+c)%2==0 else (43,47,55)
        d.rectangle([x0,z0,x0+P*S-1,z0+P*S-1],fill=shade,outline=(125,135,150),width=2)
        pid=IDS[r][c]; d.text((x0+8,z0+8),pid,fill=(235,235,235)); d.text((x0+8,z0+24),f"local x{c*P}..{c*P+95} z{r*P}..{r*P+95}",fill=(155,210,255)); d.text((x0+8,z0+38),f"world x{c*P-OFFSET}..{c*P-OFFSET+95} z{r*P-OFFSET}..{r*P-OFFSET+95}",fill=(150,160,175))
# extracted wheat farm footprint marker inside south plot
wx=-47-OFFSET if False else 193; wz=289
d.rectangle([M+wx*S,M+wz*S,M+(wx+94)*S-1,M+(wz+93)*S-1],outline=(255,215,70),width=3)
d.text((M+wx*S+10,M+wz*S+20),"south: extracted wheat farm 94x93",fill=(255,235,120))
d.text((M,40),"EMPTY GARDEN TEMPLATE — 5x5 plots of 96x96 = 480x480; Bedrock floor only, all plots cleared",fill=(255,255,255))
d.text((M,64),"local 0..479 = Garden world -240..239 (local + 240). Plot IDs/bounds from Swofty upstream Garden plots.yml.",fill=(170,200,220))
for k in range(0,481,96):
    p=M+k*S; d.line([p,M,p,M+sz],fill=(240,190,80),width=2); d.line([M,p,M+sz,p],fill=(240,190,80),width=2)
    d.text((p+2,M-22),str(k),fill=(255,220,130)); d.text((M-46,p+2),str(k),fill=(255,220,130))
im.save(os.path.join(OUT,'empty-garden-plot-grid.png'))
print('plots',len(rows),'preview',im.size)
