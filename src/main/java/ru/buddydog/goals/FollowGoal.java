package ru.buddydog.goals;

import net.minecraft.world.entity.ai.goal.FollowOwnerGoal;
import ru.buddydog.BuddyEntity;

/** Ходит за хозяином, когда не занят и не прячется. */
public class FollowGoal extends FollowOwnerGoal {
    private final BuddyEntity buddy;

    public FollowGoal(BuddyEntity buddy) {
        super(buddy, 1.2, 5.0F, 2.5F, false);
        this.buddy = buddy;
    }

    private boolean free() {
        return buddy.getTask() == BuddyEntity.Task.NONE && buddy.shelter.isEmpty();
    }

    @Override
    public boolean canUse() { return free() && super.canUse(); }

    @Override
    public boolean canContinueToUse() { return free() && super.canContinueToUse(); }
}
