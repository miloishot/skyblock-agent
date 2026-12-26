package io.github.bogdanvelicu.kelpie.agent.build;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Assumptions;
import java.nio.file.*;
import java.util.*;

/** Local-only inspection of the user-provided GroveManDan-gardenscan; writes a report for blueprint planning. */
class GroveManDanScanInspectTest {
    @Test void inspectUserScanAndCategorize() throws Exception {
        Path scan=Path.of("C:/Users/USER/OneDrive/Documents/deepseek-harness/default-workspace/docs/verification/scans/GroveManDan-gardenscan.litematic");
        Assumptions.assumeTrue(Files.isRegularFile(scan),"user GroveManDan scan absent");
        var loaded=LitematicaLoader.load(scan);
        StringBuilder out=new StringBuilder("loader="+loaded.ok()+" reason="+loaded.reason()+"\n");
        if(loaded.ok()){
            var s=loaded.schematic(); out.append("dimensions=").append(s.width()).append("x").append(s.height()).append("x").append(s.length()).append(" nonair=").append(s.blocks().size()).append("\n");
            Map<String,Integer> pal=new TreeMap<>(); Map<Integer,Map<String,Integer>> byY=new TreeMap<>();
            for(var b:s.blocks()){pal.merge(b.blockId(),1,Integer::sum);byY.computeIfAbsent(b.y(),k->new TreeMap<>()).merge(b.blockId(),1,Integer::sum);}
            out.append("palette:\n");pal.forEach((k,v)->out.append("  ").append(v).append("  ").append(k).append("\n"));
            out.append("layers:\n");byY.forEach((y,m)->out.append("  y=").append(y).append(" total=").append(m.values().stream().mapToInt(Integer::intValue).sum()).append(" ").append(m).append("\n"));
            for(int floor: new int[]{-1,0,1,2,3}){
                var a=GardenSchematicAnalyzer.analyze(s,floor); out.append("analyze floor=").append(floor).append(" note=").append(a.note()).append(" sig=").append(a.signatureVoxels()).append(" ignored=").append(a.ignoredTerrainVoxels()).append(" farms=").append(a.farms().size()).append("\n");
                for(var f:a.farms()) out.append("  ").append(f.id()).append(" bounds=").append(f.minX()).append(",").append(f.minY()).append(",").append(f.minZ()).append("..").append(f.maxX()).append(",").append(f.maxY()).append(",").append(f.maxZ()).append(" vox=").append(f.voxelCount()).append(" dims=").append(f.width()).append("x").append(f.height()).append("x").append(f.length()).append(" palette=").append(f.palette()).append("\n");
            }
            StringBuilder tsv=new StringBuilder();
            StringBuilder full=new StringBuilder();
            for(var b:s.blocks()) {
                String base=b.blockId().contains("[")?b.blockId().substring(0,b.blockId().indexOf('[')):b.blockId();
                tsv.append(b.x()).append('\t').append(b.y()).append('\t').append(b.z()).append('\t').append(base).append('\n');
                full.append(b.x()).append('\t').append(b.y()).append('\t').append(b.z()).append('\t').append(b.blockId()).append('\n');
            }
            Files.writeString(Path.of("C:/Users/USER/OneDrive/Documents/deepseek-harness/default-workspace/docs/verification/scans/grove-gardenscan-blocks.tsv"),tsv.toString());
            Files.writeString(Path.of("C:/Users/USER/OneDrive/Documents/deepseek-harness/default-workspace/docs/verification/scans/grove-gardenscan-blocks-fullstate.tsv"),full.toString());
        }
        Files.writeString(Path.of("C:/Users/USER/OneDrive/Documents/deepseek-harness/default-workspace/docs/verification/grove-gardenscan-inspection.txt"),out.toString());
        System.out.println(out);
    }
}
