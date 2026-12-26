package io.github.bogdanvelicu.kelpie.agent.build;

import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class InfiniDirtWandModelTest {
    private static final class W implements InfiniDirtWandModel.World {
        final Set<String> air=new HashSet<>(); final Set<String> solid=new HashSet<>();
        void block(int x,int y,int z){solid.add(k(x,y,z));air.remove(k(x,y,z));}
        void setAir(int x,int y,int z){air.add(k(x,y,z));solid.remove(k(x,y,z));}
        public boolean air(int x,int y,int z){return air.contains(k(x,y,z));}
        public boolean ordinaryFullSolidSupport(int x,int y,int z){return solid.contains(k(x,y,z));}
        static String k(int x,int y,int z){return x+","+y+","+z;}
    }
    @Test void placesDirtAgainstSolidTopForOneCoinWithoutDirtInventory(){
        W w=new W(); w.block(0,0,0); w.setAir(0,1,0);
        var p=InfiniDirtWandModel.place(0,0,0,InfiniDirtWandModel.Normal.UP,10,w);
        assertTrue(p.placed()); assertEquals(0,p.targetX()); assertEquals(1,p.targetY()); assertEquals(0,p.targetZ()); assertEquals(1,p.coinsSpent()); assertEquals(9,p.purseAfter()); assertEquals("infini_dirt_placed",p.reason());
        var blocked=InfiniDirtWandModel.place(0,0,0,InfiniDirtWandModel.Normal.UP,0,w); assertFalse(blocked.placed()); assertEquals("insufficient_coins",blocked.reason());
        var notAir=InfiniDirtWandModel.place(0,0,0,InfiniDirtWandModel.Normal.UP,10,w); // target still air in pure fixture; world would add block after actual placement
        assertTrue(notAir.placed());
        var d=InfiniDirtWandModel.place(0,0,0,null,10,w); assertFalse(d.placed());
    }
    @Test void budgetUsesDirtFirstThenCoinsAndOnlyDirt(){
        var free=InfiniDirtWandModel.fundLine("minecraft:dirt",5,10,2,1); assertTrue(free.usable()); assertEquals(5,free.acceptedFills()); assertEquals(2,free.coinsSpent()); assertEquals(8,free.purseAfter()); assertEquals("infinite_dirt_supplied",free.reason());
        var limited=InfiniDirtWandModel.fundLine("minecraft:dirt",10,3,0,0); assertTrue(limited.usable()); assertEquals(3,limited.acceptedFills()); assertEquals(3,limited.coinsSpent()); assertEquals(0,limited.purseAfter()); assertEquals("coin_limited",limited.reason());
        var none=InfiniDirtWandModel.fundLine("minecraft:dirt",4,0,0,0); assertFalse(none.usable()); assertEquals("no_dirt_and_no_coins",none.reason());
        var sand=InfiniDirtWandModel.fundLine("minecraft:soul_sand",4,100,0,0); assertFalse(sand.usable()); assertEquals("infini_dirt_only_funds_dirt",sand.reason());
    }
}
