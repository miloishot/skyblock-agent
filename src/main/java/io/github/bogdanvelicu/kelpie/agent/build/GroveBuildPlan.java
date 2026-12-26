package io.github.bogdanvelicu.kelpie.agent.build;

import java.util.*;

/** Executable ordering derived from the real GroveManDan wheat blueprint: stage per Y, sorted Z then X. */
public final class GroveBuildPlan {
    public record Cell(int x,int y,int z,BlockStateSpec state) { }
    public record Stage(int stage,int blueprintY,List<Cell> cells) { public Stage{cells=List.copyOf(cells);} }
    private GroveBuildPlan(){ }
    public static List<Stage> fromSchematic(SchematicLoader.Schematic s,int originX,int originY,int originZ) {
        if(s==null||s.blocks()==null) return List.of();
        Map<Integer,List<Cell>> byY=new TreeMap<>();
        for(var b:s.blocks()) byY.computeIfAbsent(b.y(),k->new ArrayList<>()).add(new Cell(originX+b.x(),originY+b.y(),originZ+b.z(),BlockStateSpec.parse(b.blockId())));
        List<Stage> out=new ArrayList<>();
        for(var e:byY.entrySet()){
            List<Cell> cells=new ArrayList<>(e.getValue()); cells.sort(Comparator.comparingInt(Cell::z).thenComparingInt(Cell::x));
            out.add(new Stage(out.size(),e.getKey(),cells));
        }
        return List.copyOf(out);
    }
    public static int totalCells(List<Stage> plan){int n=0;for(var s:plan)n+=s.cells().size();return n;}
    public static Map<String,String> stageCounts(List<Stage> plan){Map<String,String> m=new LinkedHashMap<>();for(var s:plan){Map<String,Integer> c=new TreeMap<>();for(var cell:s.cells())c.merge(cell.state().id(),1,Integer::sum);m.put("stage-"+s.stage()+" y="+s.blueprintY(),c.toString());}return m;}
}
