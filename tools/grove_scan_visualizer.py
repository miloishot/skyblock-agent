#!/usr/bin/env python3
"""Render TSV block export into per-Y visual maps and crop-type overlays (no game/commands involved)."""
import sys, os, collections
from PIL import Image, ImageDraw

src, out = sys.argv[1], sys.argv[2]
os.makedirs(out, exist_ok=True)
CROPS = {"minecraft:wheat": (242,201,76), "minecraft:carrots": (242,153,74), "minecraft:potatoes": (214,168,95), "minecraft:nether_wart": (142,42,60)}
COLORS = {"minecraft:water": (47,128,237), "minecraft:soul_sand": (107,79,58), "minecraft:dirt": (139,90,43),
          "minecraft:coarse_dirt": (160,120,78), "minecraft:farmland": (92,122,59), "minecraft:grass_block": (76,175,80),
          "minecraft:podzol": (122,82,48), "minecraft:oak_trapdoor": (0,188,212), "minecraft:iron_trapdoor": (0,150,180),
          "minecraft:quartz_block": (238,238,238), "minecraft:quartz_slab": (210,210,210), "minecraft:quartz_stairs": (190,190,190),
          "minecraft:stone": (140,140,140), "minecraft:stone_bricks": (160,150,140), "minecraft:oak_planks": (156,107,60)}
BLOCKS=[]
maxx=maxz=maxy=0
layers=collections.defaultdict(list)
with open(src,encoding='utf8') as f:
    for line in f:
        x,y,z,b=line.rstrip('\n').split('\t'); x=int(x);y=int(y);z=int(z); BLOCKS.append((x,y,z,b)); layers[y].append((x,z,b)); maxx=max(maxx,x);maxz=max(maxz,z);maxy=max(maxy,y)
S=2; W=(maxx+1)*S+40; H=(maxz+1)*S+40; OX=OY=30
def color(b):
    if b in CROPS:return CROPS[b]
    if b in COLORS:return COLORS[b]
    if 'leaves' in b:return (46,125,50)
    if 'flower' in b or 'tulip' in b or b.endswith('allium') or b.endswith('dandelion'):return (233,30,99)
    if 'wood' in b or 'log' in b:return (121,85,72)
    if 'quartz' in b:return (200,200,200)
    if 'cobblestone' in b or 'andesite' in b or 'diorite' in b:return (120,120,110)
    return (90,90,90)
def base(canvas):
    d=ImageDraw.Draw(canvas); d.rectangle([OX,OY,OX+(maxx+1)*S-1,OY+(maxz+1)*S-1],outline=(70,70,70))
    for n in range(0,maxx+1,50): d.text((OX+n*S,OY-18),str(n),fill=(255,255,255));d.line([OX+n*S,OY,OX+n*S,OY+(maxz+1)*S],fill=(60,60,60))
    for n in range(0,maxz+1,50): d.text((OX-26,OY+n*S),str(n),fill=(255,255,255));d.line([OX,OY+n*S,OX+(maxx+1)*S,OY+n*S],fill=(60,60,60))
    return d
for y in range(maxy+1):
    im=Image.new('RGB',(W,H),(15,15,20));d=base(im)
    for x,z,b in layers.get(y,[]):
        d.rectangle([OX+x*S,OY+z*S,OX+x*S+S-1,OY+z*S+S-1],fill=color(b))
    im.save(os.path.join(out,f'layer-{y:02d}.png'))
presence=collections.defaultdict(set)
for x,y,z,b in BLOCKS:
    if b in CROPS: presence[(x,z)].add(b)
im=Image.new('RGB',(W,H),(15,15,20));d=base(im);order=list(CROPS)
for (x,z),types in presence.items():
    for i,t in enumerate(order):
        if t in types:
            dx=(i%2)*S//2; dz=(i//2)*S//2; d.rectangle([OX+x*S+dx,OY+z*S+dz,OX+x*S+dx+S//2-1,OY+z*S+dz+S//2-1],fill=CROPS[t])
im.save(os.path.join(out,'crops-by-type.png'))
for t,c in CROPS.items():
    im=Image.new('RGB',(W,H),(15,15,20));d=base(im)
    for (x,z),types in presence.items():
        if t in types: d.rectangle([OX+x*S,OY+z*S,OX+x*S+S-1,OY+z*S+S-1],fill=c)
    im.save(os.path.join(out,t.split(':')[1]+'.png'))
html=['<!doctype html><meta charset="utf-8"><title>GroveManDan scan visualizer</title><style>body{background:#111;color:#eee;font:14px sans-serif;margin:16px}img{image-rendering:pixelated;max-width:100%;border:1px solid #444}label{margin-right:16px}.legend span{display:inline-block;padding:2px 8px;margin:2px;border-radius:3px}</style>',
      '<h1>GroveManDan Garden scan — visual layer analyzer</h1><p>Whole scan 480×31×480. Each block is 2 screen pixels. Colored cells are decoded from the actual .litematic; zones are <b>not yet classified as farms</b>.</p>',
      '<div class="legend"><span style="background:#f2c94c;color:#000">Wheat</span><span style="background:#f2994a;color:#000">Carrots</span><span style="background:#d6a85f;color:#000">Potatoes</span><span style="background:#8e2a3c">Nether Wart</span><span style="background:#2f80ed">Water</span><span style="background:#6b4f3a">Soul Sand</span><span style="background:#8b5a2b">Dirt</span><span style="background:#5c7a3b">Farmland</span><span style="background:#00bcd4;color:#000">Trapdoor</span><span style="background:#eee;color:#000">Quartz/permanent</span></div>',
      '<p><label>Layer <select id="layer"></select></label> X/Y/Z: '+str(maxx+1)+' × '+str(maxy+1)+' × '+str(maxz+1)+'</p><img id="view" src="layer-00.png">',
      '<h2>First farm guesses (dense crop regions, decorative clusters ignored)</h2><p>White boxes with crop-colored outlines are the current classifier output. These are evidence-based candidate farm regions, still to be reviewed against the video before treating any as final. Details: <a href="farm-guesses.txt">farm-guesses.txt</a>.</p><img src="farm-guesses.png">',
      '<h2>Crop-type overlays (all Y combined)</h2><p>Each column cell is divided into four quadrants: top-left Wheat, top-right Carrots, bottom-left Potatoes, bottom-right Nether Wart. Color means that crop exists at some height in that column. Adjacent same-color/different-crop regions are candidates for shared-layout farms; the renderer shows evidence, not a final guess.</p><img src="crops-by-type.png">',
      '<p><a href="wheat.png">wheat</a> · <a href="carrots.png">carrots</a> · <a href="potatoes.png">potatoes</a> · <a href="nether_wart.png">nether wart</a></p>',
      '<script>const L=document.getElementById("layer");for(let y=0;y<=MAXY;y++){let o=document.createElement("option");o.value=o.textContent=String(y).padStart(2,"0");L.appendChild(o)}L.value="00";L.onchange=()=>document.getElementById("view").src="layer-"+L.value+".png";</script>'.replace('MAXY',str(maxy))]
open(os.path.join(out,'index.html'),'w',encoding='utf8').write('\n'.join(html))
print('blocks',len(BLOCKS),'layers',maxy+1,'crop columns',len(presence),'out',out)
