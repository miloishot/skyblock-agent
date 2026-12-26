#!/usr/bin/env python3
"""Classify the 480x480 GroveManDan scan as 6x6 Garden plots (80x80 each); report crops/debris/glass per plot."""
import sys, os, collections, csv
from PIL import Image, ImageDraw
tsv,out=sys.argv[1],sys.argv[2]; os.makedirs(out,exist_ok=True)
CROPS={'minecraft:wheat','minecraft:carrots','minecraft:potatoes','minecraft:nether_wart','minecraft:sugar_cane','minecraft:sunflower','minecraft:red_mushroom','minecraft:brown_mushroom','minecraft:melon','minecraft:melon_stem','minecraft:pumpkin','minecraft:pumpkin_stem','minecraft:cocoa','minecraft:cactus'}
DEBRIS={'minecraft:oak_leaves','minecraft:birch_leaves','minecraft:jungle_leaves','minecraft:spruce_leaves','minecraft:oak_wood','minecraft:birch_wood','minecraft:spruce_wood','minecraft:jungle_wood','minecraft:oak_log','minecraft:birch_log','minecraft:spruce_log','minecraft:short_grass','minecraft:tall_grass','minecraft:fern','minecraft:large_fern','minecraft:dandelion','minecraft:poppy','minecraft:allium','minecraft:azure_bluet','minecraft:blue_orchid','minecraft:rose_bush','minecraft:peony','minecraft:lilac','minecraft:oxeye_daisy','minecraft:cornflower','minecraft:lily_of_the_valley','minecraft:red_mushroom_block','minecraft:brown_mushroom_block'}
STRUCT={'minecraft:dirt','minecraft:coarse_dirt','minecraft:soul_sand','minecraft:farmland','minecraft:water','minecraft:glass','minecraft:quartz_block','minecraft:quartz_stairs','minecraft:quartz_slab','minecraft:stone','minecraft:stone_bricks','minecraft:oak_button','minecraft:oak_trapdoor','minecraft:ladder','minecraft:oak_fence_gate'}
N=5;P=96; IDS=[
 ["north_west_far","north_outer_west","north_far","north_outer_east","north_east_far"],
 ["west_outer_north","north_west","north","north_east","east_outer_north"],
 ["west_far","west","central","east","east_far"],
 ["west_outer_south","south_west","south","south_east","east_outer_south"],
 ["south_west_far","south_outer_west","south_far","south_outer_east","south_east_far"]]
stats=[[collections.Counter() for _ in range(N)] for _ in range(N)]
for line in open(tsv,encoding='utf8'):
    x,y,z,b=line.rstrip('\n').split('\t');x=int(x);y=int(y);z=int(z); stats[z//P][x//P][b]+=1
rows=[]; im=Image.new('RGB',(N*120+40,N*120+70),(15,15,20));d=ImageDraw.Draw(im)
for gz in range(N):
    for gx in range(N):
        c=stats[gz][gx]; total=sum(c.values()); crop=sum(v for k,v in c.items() if k in CROPS); debris=sum(v for k,v in c.items() if k in DEBRIS); glass=c.get('minecraft:glass',0); struct=sum(v for k,v in c.items() if k in STRUCT)
        if crop>=100: kind='farm/greenhouse crop' if glass>=500 else 'crop farm'
        elif glass>=500: kind='greenhouse structure'
        elif debris>=400 and debris>struct: kind='uncleared/decorated'
        elif total>=300: kind='built/other'
        else: kind='empty/cleared'
        rows.append(dict(plot=IDS[gz][gx],x0=gx*P,z0=gz*P,world_x0=gx*P-240,world_z0=gz*P-240,kind=kind,total=total,crop=crop,debris=debris,glass=glass,structure=struct,top=str(c.most_common(3))))
        col=(30,140,70) if kind.startswith('crop') or kind.startswith('farm') else (50,150,220) if kind.startswith('greenhouse') else (180,90,40) if kind.startswith('uncleared') else (110,110,115) if kind.startswith('built') else (35,35,40)
        x0=20+gx*120;y0=45+gz*120;d.rectangle([x0,y0,x0+112,y0+112],fill=col,outline=(230,230,230));d.text((x0+5,y0+6),IDS[gz][gx][:17],fill='white');d.text((x0+5,y0+24),kind.replace(' ','\n' if len(kind)>16 else ' '),fill='white');d.text((x0+5,y0+70),f'crop {crop}',fill='white');d.text((x0+5,y0+84),f'debris {debris}',fill='white');d.text((x0+5,y0+98),f'glass {glass}',fill='white')
im.save(os.path.join(out,'plot-grid.png'))
with open(os.path.join(out,'plot-grid.csv'),'w',newline='') as f:
    w=csv.DictWriter(f,fieldnames=rows[0].keys());w.writeheader();w.writerows(rows)
for r in rows:print(r)
