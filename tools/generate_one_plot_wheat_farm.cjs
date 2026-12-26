const fs=require('fs'),zlib=require('zlib');
function tag(type,name){const t=Buffer.alloc(3+Buffer.byteLength(name));t[0]=type;t.writeUInt16BE(Buffer.byteLength(name),1);t.write(name,3);return t;}
function named(type,name,payload){return Buffer.concat([tag(type,name),payload]);}
function int(v){const b=Buffer.alloc(4);b.writeInt32BE(v);return b;} function str(s){const sb=Buffer.from(s,'utf8'),l=Buffer.alloc(2);l.writeUInt16BE(sb.length);return Buffer.concat([l,sb]);}
const W=7,H=2,L=7; const palette=[['minecraft:air',0],['minecraft:farmland[moisture=7]',1],['minecraft:water[level=0]',2],['minecraft:wheat[age=0]',3],['minecraft:stone',4]];
const data=Buffer.alloc(W*H*L); // y,z,x order; z0 and z6 are retaining end caps for water channels
for(let z=0;z<L;z++)for(let x=0;x<W;x++){ if(z===0||z===L-1){ if(x%2===1) data[z*W+x]=4; } else if(x%2===0){data[z*W+x]=1; data[W*L+z*W+x]=3;} else data[z*W+x]=2; }
const parts=[]; parts.push(Buffer.from([10]),str('')); parts.push(named(10,'Schematic',Buffer.alloc(0)));
parts.push(named(3,'Width',int(W)),named(3,'Height',int(H)),named(3,'Length',int(L)));
parts.push(named(10,'Palette',Buffer.concat(palette.flatMap(([k,v])=>[named(3,k,int(v))]).concat([Buffer.from([0])]))));
parts.push(named(7,'BlockData',Buffer.concat([int(data.length),data]))); parts.push(Buffer.from([0,0]));
const out=zlib.gzipSync(Buffer.concat(parts)); fs.writeFileSync(process.argv[2],out); console.log('wrote',process.argv[2],out.length,'bytes','counts',palette.map(([k,v])=>[k,data.filter(x=>x===v).length]));
