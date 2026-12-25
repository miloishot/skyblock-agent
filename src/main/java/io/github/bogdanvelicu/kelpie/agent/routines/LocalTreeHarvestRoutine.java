package io.github.bogdanvelicu.kelpie.agent.routines;

import io.github.bogdanvelicu.kelpie.agent.core.Severity;
import io.github.bogdanvelicu.kelpie.agent.SkyAgentModule;
import io.github.bogdanvelicu.kelpie.agent.core.RunState;
import io.github.bogdanvelicu.kelpie.agent.core.StopCode;
import io.github.bogdanvelicu.kelpie.module.ModuleManager;
import io.github.bogdanvelicu.kelpie.util.input.InputManager;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;

/** Smoke-only local tree-foraging routine: break observed trunk logs with smooth aim/real ATTACK, walk for drops, verify inventory increase. */
public final class LocalTreeHarvestRoutine implements Routine {
    public static final String ID = "local_tree_harvest";
    public static final String GOAL = "gap_walk_local_tree_4_100_10";
    private static final BlockPos BASE = new BlockPos(4,100,10);
    private int phase, y=100, broken, baseline, waitTicks;
    private boolean active;
    public String id(){return ID;} public String goalId(){return GOAL;} public boolean implemented(){return true;}
    public Precondition precheck(TaskContext c){
        SkyAgentModule m=ModuleManager.get(SkyAgentModule.class); Minecraft mc=Minecraft.getInstance();
        if(m==null||mc.player==null||mc.level==null) return Precondition.blocked("missing_module_or_player");
        if(m.controller().state()!=RunState.IDLE) return Precondition.blocked("agent_not_idle");
        phase=0;y=100;broken=0;waitTicks=0;active=false;baseline=oakLogs(mc);return Precondition.ready();
    }
    public ActionDecision step(TaskContext c){
        SkyAgentModule m=ModuleManager.get(SkyAgentModule.class); Minecraft mc=Minecraft.getInstance();
        if(m==null||mc.player==null||mc.level==null) return ActionDecision.fail("missing_module_or_player");
        RunState s=m.controller().state();
        if(phase==0){
            if(!active){active=true;boolean ok=m.startLocalLogProbeForSmoke(new BlockPos(4,y,10));return ok?ActionDecision.act("start_log_y"+y):ActionDecision.fail("log_probe_start_rejected");}
            if(s==RunState.RUNNING) return ActionDecision.waitFor("mining_log_y"+y);
            if(s!=RunState.IDLE||!mc.level.getBlockState(new BlockPos(4,y,10)).isAir()) return ActionDecision.fail("log_not_broken_y"+y+"_state_"+s);
            broken++; active=false; y++;
            if(y<=108 && mc.level.getBlockState(new BlockPos(4,y,10)).getBlock().getName().getString().toLowerCase(java.util.Locale.ROOT).contains("log")) return ActionDecision.act("next_trunk_log_y"+y);
            phase=1; waitTicks=0; return ActionDecision.act("trunk_broken_count_"+broken);
        }
        if(phase==1){
            if(waitTicks++==0){boolean ok=m.startWalkToForSmoke(BASE);return ok?ActionDecision.act("walk_to_drops"):ActionDecision.fail("pickup_walk_rejected");}
            if(s==RunState.RUNNING) return ActionDecision.waitFor("walking_to_drops");
            if(s!=RunState.IDLE) return ActionDecision.fail("pickup_walk_stopped_"+s);
            phase=2; waitTicks=0; return ActionDecision.waitFor("standing_for_pickup");
        }
        if(phase==2){
            if(++waitTicks<45) return ActionDecision.waitFor("waiting_pickup_ticks_"+waitTicks);
            phase=3; return ActionDecision.verify("tree_harvested_logs_"+broken+"_oak_inventory_"+oakLogs(mc)+"_baseline_"+baseline);
        }
        return ActionDecision.fail("invalid_phase");
    }
    public boolean verify(TaskContext c){
        SkyAgentModule m=ModuleManager.get(SkyAgentModule.class); Minecraft mc=Minecraft.getInstance();
        return phase==3 && broken>=1 && m!=null && m.controller().state()==RunState.IDLE && mc.player!=null
                && mc.player.blockPosition().equals(BASE) && oakLogs(mc)>baseline && InputManager.heldSummary().isEmpty();
    }
    public void cleanup(TaskContext c,String reason){
        SkyAgentModule m=ModuleManager.get(SkyAgentModule.class);
        if(m!=null && m.controller().state()==RunState.RUNNING) m.emergencyStop(StopCode.ROUTINE_FAILED,Severity.WARNING,"tree routine cleanup: "+reason);
        active=false; phase=0;
    }
    private static int oakLogs(Minecraft mc){
        int n=0;
        for(int i=0;i<mc.player.getInventory().getContainerSize();i++){var st=mc.player.getInventory().getItem(i);if(!st.isEmpty()&&BuiltInRegistries.ITEM.getKey(st.getItem()).toString().equals("minecraft:oak_log"))n+=st.getCount();}
        return n;
    }
}
