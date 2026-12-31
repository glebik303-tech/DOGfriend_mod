package ru.buddydog.goals;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import ru.buddydog.BuddyEntity;

import java.util.EnumSet;

/** Убегает от монстров, но прячется за спину игрока, а не куда попало. */
public class FleeGoal extends Goal {
    private final BuddyEntity buddy;
    private int delay;

    public FleeGoal(BuddyEntity buddy) {
        this.buddy = buddy;
        setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        return buddy.getThreat() != null && buddy.shelter.isEmpty();
    }

    @Override
    public void start() { delay = 0; }

    @Override
    public void stop() { buddy.getNavigation().stop(); }

    @Override
    public void tick() {
        LivingEntity threat = buddy.getThreat();
        if (threat == null || --delay > 0) return;
        delay = 5;

        LivingEntity owner = buddy.getOwner();
        Path path = null;
        if (owner != null && owner.level() == buddy.level() && buddy.distanceToSqr(owner) < 32 * 32) {
            Vec3 away = owner.position().subtract(threat.position()).multiply(1, 0, 1).normalize();
            Vec3 behind = owner.position().add(away.scale(2.5));
            // уже за спиной и враг не вплотную: стоим и дрожим
            if (buddy.position().distanceToSqr(behind) < 2.5 && buddy.distanceToSqr(threat) > 9) {
                buddy.getNavigation().stop();
                return;
            }
            if (behind.distanceToSqr(threat.position()) > 9) {
                path = buddy.getNavigation().createPath(behind.x, behind.y, behind.z, 0);
            }
        }
        if (path == null || !path.canReach()) {
            Vec3 pos = DefaultRandomPos.getPosAway(buddy, 12, 5, threat.position());
            if (pos != null && (owner == null || pos.distanceToSqr(owner.position()) < 20 * 20)) {
                path = buddy.getNavigation().createPath(pos.x, pos.y, pos.z, 0);
            }
        }
        if (path != null) {
            buddy.getNavigation().moveTo(path, 1.4);
            buddy.cornered = false;
        } else if (buddy.distanceToSqr(threat) < 25) {
            buddy.cornered = true;
        }
    }
}
