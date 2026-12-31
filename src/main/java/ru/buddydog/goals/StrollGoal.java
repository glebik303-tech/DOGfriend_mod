package ru.buddydog.goals;

import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import ru.buddydog.BuddyEntity;

/** Немного гуляет рядом. */
public class StrollGoal extends WaterAvoidingRandomStrollGoal {
    private final BuddyEntity buddy;

    public StrollGoal(BuddyEntity buddy) {
        super(buddy, 0.8);
        this.buddy = buddy;
    }

    @Override
    public boolean canUse() {
        return buddy.getTask() == BuddyEntity.Task.NONE && buddy.shelter.isEmpty()
                && !buddy.isOrderedToSit() && super.canUse();
    }
}
