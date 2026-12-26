package io.github.bogdanvelicu.kelpie.agent.build;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Original state-aware server-side placement adapter for our FLAT reconstruction. It accepts only a real face
 * observation whose clicked block is adjacent to the intended target, reachable from the acting player's eye, then
 * resolves and applies the exact blueprint block state. This is our labelled test runtime, not vanilla survival
 * placement rules or a real Hypixel item.
 */
public final class StateAwarePlacementRuntime {
    public record Result(boolean placed, BlockPos target, String requestedState, String reason) { }
    private StateAwarePlacementRuntime() { }
    public static Result place(ServerLevel level, ServerPlayer actor, BlockPos target, BlockStateSpec spec, BlockHitResult observed) {
        if(level==null||actor==null||target==null||spec==null||observed==null) return new Result(false,target,spec==null?"":spec.canonical(),"invalid_request");
        Vec3 eye=actor.getEyePosition();
        if(eye.distanceToSqr(observed.getLocation())>4.5*4.5) return new Result(false,target,spec.canonical(),"out_of_reach");
        if(!target.equals(observed.getBlockPos().relative(observed.getDirection()))) return new Result(false,target,spec.canonical(),"target_not_adjacent_to_observed_face");
        if(!level.getWorldBorder().isWithinBounds(target)) return new Result(false,target,spec.canonical(),"outside_world_border");
        BlockState state;
        try { state=MinecraftBlockStateResolver.resolve(spec); } catch(RuntimeException e){ return new Result(false,target,spec.canonical(),"cannot_resolve_state:"+e.getMessage()); }
        // Only replace air for a blind/clean placement pass; callers explicitly build layer by layer.
        if(!level.getBlockState(target).isAir()) return new Result(false,target,spec.canonical(),"target_not_air");
        level.setBlockAndUpdate(target,state);
        return new Result(level.getBlockState(target).equals(state),target,spec.canonical(),level.getBlockState(target).equals(state)?"state_aware_placed":"state_not_retained");
    }
}
