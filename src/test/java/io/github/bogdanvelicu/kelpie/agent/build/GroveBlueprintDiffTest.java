package io.github.bogdanvelicu.kelpie.agent.build;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Assumptions;
import java.nio.file.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class GroveBlueprintDiffTest {
    @Test void exactRealBlueprintComparesCleanlyAndDetectsChangedMissingExtraCell(){
        Path f=Path.of("C:/Users/USER/OneDrive/Documents/deepseek-harness/default-workspace/docs/verification/blueprints/grove-wheat-farm.schem"); Assumptions.assumeTrue(Files.isRegularFile(f),"real blueprint absent");
        var r=SchematicLoader.load(f); assertTrue(r.ok(),r.reason()); var s=r.schematic();
        var ok=GroveBlueprintDiff.compare(s,s.width(),s.height(),s.length(),GroveBlueprintDiff.worldMap(s));
        assertTrue(ok.exact()); assertEquals(94*10*93,ok.footprintCells()); assertEquals(80236,ok.nonAirExpected()); assertEquals(0,ok.mismatches()); assertEquals(0,ok.missing()); assertEquals(0,ok.extra());
        Map<String,String> actual=GroveBlueprintDiff.worldMap(s);
        String key="0,9,0"; actual.put(key,"minecraft:dirt"); actual.remove("0,0,0");
        String airKey=null; for(int y=0;y<10&&airKey==null;y++)for(int z=0;z<93&&airKey==null;z++)for(int x=0;x<94;x++){String k=x+","+y+","+z;if(!actual.containsKey(k)&&!k.equals("0,9,0")&&!k.equals("0,0,0")){airKey=k;break;}}
        assertNotNull(airKey); actual.put(airKey,"minecraft:gold_block");
        var bad=GroveBlueprintDiff.compare(s,s.width(),s.height(),s.length(),actual);
        assertFalse(bad.exact()); assertEquals(3,bad.mismatches()); assertEquals(1,bad.missing()); assertEquals(1,bad.extra()); assertEquals(3,bad.first().size());
        assertTrue(bad.first().stream().anyMatch(m->m.x()==0&&m.y()==9&&m.z()==0&&m.expected().contains("glass")&&m.actual().equals("minecraft:dirt")));
    }
}
