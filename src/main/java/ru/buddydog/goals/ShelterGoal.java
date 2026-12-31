package ru.buddydog.goals;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import ru.buddydog.BuddyEntity;
import ru.buddydog.Phrase;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

/** Безвыходная ситуация: Дружок застраивается землёй со всех сторон и сверху. */
public class ShelterGoal extends Goal {
    private final BuddyEntity buddy;
    private final List<BlockPos> toPlace = new ArrayList<>();
    private BlockPos center;
    private int calm;
    private long nextAllowed;

    public ShelterGoal(BuddyEntity buddy) {
        this.buddy = buddy;
        setFlags(EnumSet.of(Flag.MOVE, Flag.JUMP));
    }

    private boolean hopeless() {
        var threat = buddy.getThreat();
        if (threat == null || buddy.distanceToSqr(threat) > 49) return false;
        return buddy.cornered
                || buddy.getHealth() < buddy.getMaxHealth() * 0.45F
                || buddy.monstersAround(7, true).size() >= 3;
    }

    @Override
    public boolean canUse() {
        if (!buddy.shelter.isEmpty()) return true;
        if (!buddy.onGround() || buddy.level().getGameTime() < nextAllowed) return false;
        return buddy.wantsShelter || hopeless();
    }

    @Override
    public boolean canContinueToUse() {
        if (buddy.releaseShelter) return false;
        if (center != null && buddy.blockPosition().distSqr(center) > 4) return false; // вытолкнули
        return buddy.wantsShelter || calm < 100;
    }

    @Override
    public boolean requiresUpdateEveryTick() { return true; }

    @Override
    public void start() {
        calm = 0;
        toPlace.clear();
        center = buddy.blockPosition();
        buddy.getNavigation().stop();
        if (!buddy.shelter.isEmpty()) return; // уже построено (после загрузки мира)

        buddy.releaseShelter = false;
        buddy.teleportTo(center.getX() + 0.5, buddy.getY(), center.getZ() + 0.5);
        for (int y = 0; y < 2; y++) {
            for (Direction side : Direction.Plane.HORIZONTAL) toPlace.add(center.relative(side).above(y));
        }
        toPlace.add(center.above(2));
        buddy.chatter.force(Phrase.SHELTER);
    }

    @Override
    public void tick() {
        buddy.getNavigation().stop();
        int placed = 0;
        var iterator = toPlace.iterator();
        while (iterator.hasNext() && placed < 2) {
            BlockPos pos = iterator.next();
            BlockState old = buddy.level().getBlockState(pos);
            BlockState dirt = Blocks.DIRT.defaultBlockState();
            if (!old.canBeReplaced()) {
                iterator.remove(); // тут уже есть стена
            } else if (buddy.level().isUnobstructed(dirt, pos, CollisionContext.empty())) {
                buddy.level().setBlockAndUpdate(pos, dirt);
                buddy.level().playSound(null, pos, SoundEvents.GRAVEL_PLACE, SoundSource.BLOCKS, 1.0F, 1.0F);
                buddy.shelter.add(pos.immutable());
                iterator.remove();
                placed++;
            }
        }
        if (buddy.tickCount % 10 == 0) {
            calm = buddy.monstersAround(9, false).isEmpty() ? calm + 10 : 0;
        }
    }

    @Override
    public void stop() {
        boolean built = !buddy.shelter.isEmpty();
        buddy.removeShelterBlocks();
        buddy.wantsShelter = false;
        buddy.releaseShelter = false;
        center = null;
        nextAllowed = buddy.level().getGameTime() + 100;
        if (built && buddy.isAlive()) buddy.chatter.force(Phrase.SHELTER_EXIT);
    }
}
