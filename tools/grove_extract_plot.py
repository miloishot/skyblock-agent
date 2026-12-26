#!/usr/bin/env python3
"""Extract one exact farm rectangle from full-state TSV into a gzip Sponge v2 .schem (no coordinate guessing)."""
import sys, gzip, struct, collections
src,out,label=sys.argv[1],sys.argv[2],sys.argv[3]
minx,maxx,miny,maxy,minz,maxz=map(int,sys.argv[4:10])
w=maxx-minx+1; h=maxy-miny+1; l=maxz-minz+1; vol=w*h*l
palette={'minecraft:air':0}; ids=[]; blocks={}; counts=collections.Counter()
for line in open(src,encoding='utf8'):
    x,y,z,b=line.rstrip('\n').split('\t',3); x=int(x);y=int(y);z=int(z)
    if minx<=x<=maxx and miny<=y<=maxy and minz<=z<=maxz:
        if b not in palette: palette[b]=len(palette)
        ids.append((x,z,y,palette[b])); counts[b]+=1
data=bytearray()
idmap={(x,z,y):i for x,z,y,i in ids}
for y in range(h):
    for z in range(l):
        for x in range(w):
            val=idmap.get((x+minx,z+minz,y+miny),0)
            while val>=0x80:
                data.append((val&0x7f)|0x80); val>>=7
            data.append(val)
def s(v):
    b=v.encode('utf8'); return struct.pack('>H',len(b))+b
def tag(t,n): return bytes([t])+s(n)
def named(t,n,p): return tag(t,n)+p
def i(v): return struct.pack('>i',v)
def string_payload(v): return s(v)
root=bytearray(b'\x0a'+s(''))
root+=named(10,'Schematic',b'')
root+=named(3,'Width',i(w))+named(3,'Height',i(h))+named(3,'Length',i(l))
pal=b''.join(named(3,k,i(v)) for k,v in palette.items())+b'\x00'
root+=named(10,'Palette',pal)+named(7,'BlockData',i(len(data))+data)+b'\x00\x00'
open(out,'wb').write(gzip.compress(bytes(root)))
print('extracted',label,w,h,l,'nonair',len(ids),'palette entries',len(palette),'compressed bytes',len(gzip.compress(bytes(root))))
for k,v in counts.most_common(25):print(v,k)
