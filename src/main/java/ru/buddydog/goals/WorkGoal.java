package ru.buddydog.goals;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.animal.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import ru.buddydog.BuddyEntity;
import ru.buddydog.Phrase;

import java.util.*;
import java.util.function.Predicate;

/** Команды «Добудь дерева» и «Добудь еды». */
public class WorkGoal extends Goal {
    private static final int WOOD_GOAL = 16;
    private static final int FOOD_GOAL = 8;

    private final BuddyEntity buddy;
    private final Deque<BlockPos> logs = new ArrayDeque<>();
    private final Set<BlockPos> skipBlocks = new HashSet<>();
    private final Set<UUID> skipEntities = new HashSet<>();
    private BlockPos base;      // ствол или грядка
    private LivingEntity prey;
    private ItemEntity loot;
    private int stuck, progress, cooldown;

    public WorkGoal(BuddyEntity buddy) {
        this.buddy = buddy;
        setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        return buddy.getTask() != BuddyEntity.Task.NONE && !buddy.isOrderedToSit()
                && buddy.shelter.isEmpty() && buddy.getThreat() == null;
    }

    @Override
    public boolean requiresUpdateEveryTick() { return true; }

    @Override
    public void start() { forget(); }

    @Override
    public void stop() {
        forget();
        buddy.getNavigation().stop();
    }

    private void forget() {
        if (base != null) buddy.level().destroyBlockProgress(buddy.getId(), base, -1);
        logs.clear();
        skipBlocks.clear();
        skipEntities.clear();
        base = null;
        prey = null;
        loot = null;
        stuck = progress = cooldown = 0;
    }

    @Override
    public void tick() {
        boolean wood = buddy.getTask() == BuddyEntity.Task.WOOD;
        if (buddy.collected >= (wood ? WOOD_GOAL : FOOD_GOAL)) {
            bringBack(wood);
        } else if (wood) {
            chop();
        } else {
            gatherFood();
        }
    }

    private void bringBack(boolean wood) {
        LivingEntity owner = buddy.getOwner();
        if (!(owner instanceof net.minecraft.world.entity.player.Player player)) return;
        if (buddy.distanceToSqr(player) > 9) {
            if (buddy.distanceToSqr(player) > 40 * 40) buddy.teleportTo(player.getX(), player.getY(), player.getZ());
            else if (buddy.tickCount % 10 == 0) buddy.getNavigation().moveTo(player, 1.25);
            return;
        }
        buddy.setTask(BuddyEntity.Task.NONE);
        buddy.lookAtEntity(player, 60);
        buddy.giveItems(player, wood ? Phrase.WOOD_DONE : Phrase.FOOD_DONE);
    }

    private void fail(Phrase phrase) {
        if (buddy.collected > 0) {
            buddy.collected = Integer.MAX_VALUE; // несём то, что успели
        } else {
            buddy.chatter.force(phrase);
            buddy.setTask(BuddyEntity.Task.NONE);
        }
    }

    /** Идёт к точке. true, когда дотянулся; после 10 секунд сдаётся (stuck < 0). */
    private boolean reach(Vec3 point, double range) {
        double dx = point.x - buddy.getX(), dz = point.z - buddy.getZ(), dy = point.y - buddy.getY();
        if (dx * dx + dz * dz <= range * range && dy > -2.5 && dy < 4) {
            stuck = 0;
            buddy.getNavigation().stop();
            return true;
        }
        if (stuck % 10 == 0) buddy.getNavigation().moveTo(point.x, point.y, point.z, 1.2);
        if (++stuck > 200) stuck = -1;
        return false;
    }

    // ---------- дерево ----------

    private void chop() {
        if (logs.isEmpty()) {
            BlockPos found = findBlock(20, pos -> isLog(pos) && !isLog(pos.below()) && isTree(pos));
            if (found == null) {
                fail(Phrase.WOOD_FAIL);
                return;
            }
            collectTree(found);
            base = found;
        }
        BlockPos log = logs.peek();
        if (!isLog(log)) {
            logs.poll();
            return;
        }
        buddy.lookAtPoint(Vec3.atCenterOf(log), 5);
        // дотягивается до всех брёвен дерева, стоя у основания
        if (!reach(Vec3.atBottomCenterOf(base), 2.6)) {
            if (stuck < 0) {
                skipBlocks.add(base);
                logs.clear();
                stuck = 0;
            }
            return;
        }
        if (++progress % 5 == 0) buddy.swing(InteractionHand.MAIN_HAND);
        buddy.level().destroyBlockProgress(buddy.getId(), log, Math.min(9, progress / 3));
        if (progress >= 30) {
            harvest(log);
            buddy.level().destroyBlock(log, false, buddy);
            buddy.level().destroyBlockProgress(buddy.getId(), log, -1);
            buddy.collected++;
            buddy.chatter.say(Phrase.CHOP);
            logs.poll();
            progress = 0;
        }
    }

    private boolean isLog(BlockPos pos) {
        return buddy.level().getBlockState(pos).is(BlockTags.LOGS);
    }

    /** Настоящее дерево: сверху есть листва, не поставленная игроком. Дома не ломаем! */
    private boolean isTree(BlockPos bottom) {
        BlockPos top = bottom;
        for (int i = 0; i < 30 && isLog(top.above()); i++) top = top.above();
        for (BlockPos pos : BlockPos.betweenClosed(top.offset(-1, 0, -1), top.offset(1, 2, 1))) {
            BlockState state = buddy.level().getBlockState(pos);
            if (state.getBlock() instanceof LeavesBlock && !state.getValue(LeavesBlock.PERSISTENT)) return true;
        }
        return false;
    }

    private void collectTree(BlockPos start) {
        Block kind = buddy.level().getBlockState(start).getBlock();
        List<BlockPos> found = new ArrayList<>(List.of(start));
        for (int i = 0; i < found.size() && found.size() < 48; i++) {
            BlockPos from = found.get(i);
            for (BlockPos next : BlockPos.betweenClosed(from.offset(-1, 0, -1), from.offset(1, 1, 1))) {
                if (!found.contains(next) && buddy.level().getBlockState(next).is(kind)) found.add(next.immutable());
            }
        }
        found.sort(Comparator.comparingInt(BlockPos::getY));
        logs.addAll(found);
    }

    // ---------- еда ----------

    private void gatherFood() {
        if (loot != null || (loot = findLoot()) != null) {
            pickUp();
        } else if (base != null || (base = findBlock(16, this::isRipe)) != null) {
            farm();
        } else if (prey != null || (prey = findPrey()) != null) {
            hunt();
        } else {
            fail(Phrase.FOOD_FAIL);
        }
    }

    private boolean isGoodFood(ItemStack stack) {
        return (stack.isEdible() || stack.is(Items.WHEAT))
                && !stack.is(Items.ROTTEN_FLESH) && !stack.is(Items.SPIDER_EYE)
                && !stack.is(Items.POISONOUS_POTATO) && !stack.is(Items.PUFFERFISH);
    }

    private ItemEntity findLoot() {
        return buddy.level().getEntitiesOfClass(ItemEntity.class, buddy.getBoundingBox().inflate(8, 3, 8),
                        e -> e.isAlive() && isGoodFood(e.getItem()) && !skipEntities.contains(e.getUUID()))
                .stream().min(Comparator.comparingDouble(buddy::distanceToSqr)).orElse(null);
    }

    private void pickUp() {
        if (!loot.isAlive()) {
            loot = null;
            return;
        }
        if (!reach(loot.position(), 1.3)) {
            if (stuck < 0) {
                skipEntities.add(loot.getUUID());
                loot = null;
                stuck = 0;
            }
            return;
        }
        ItemStack stack = loot.getItem().copy();
        int before = stack.getCount();
        ItemStack rest = buddy.bag.addItem(stack);
        buddy.collected += before - rest.getCount();
        if (rest.isEmpty()) loot.discard();
        else {
            loot.setItem(rest);
            buddy.collected = Integer.MAX_VALUE; // карманы полны
        }
        loot = null;
    }

    private boolean isRipe(BlockPos pos) {
        BlockState state = buddy.level().getBlockState(pos);
        if (state.getBlock() instanceof CropBlock crop) return crop.isMaxAge(state);
        if (state.is(Blocks.SWEET_BERRY_BUSH)) return state.getValue(SweetBerryBushBlock.AGE) >= 2;
        return state.is(Blocks.MELON);
    }

    private void farm() {
        if (!isRipe(base)) {
            base = null;
            return;
        }
        buddy.lookAtPoint(Vec3.atCenterOf(base), 5);
        if (!reach(Vec3.atBottomCenterOf(base), 1.8)) {
            if (stuck < 0) {
                skipBlocks.add(base);
                base = null;
                stuck = 0;
            }
            return;
        }
        buddy.swing(InteractionHand.MAIN_HAND);
        BlockState state = buddy.level().getBlockState(base);
        if (state.getBlock() instanceof CropBlock crop) {
            // одно семя оставляем на грядке
            List<ItemStack> drops = Block.getDrops(state, (ServerLevel) buddy.level(), base, null);
            for (ItemStack drop : drops) {
                if (drop.is(crop.asItem())) {
                    drop.shrink(1);
                    break;
                }
            }
            drops.forEach(this::store);
            buddy.level().setBlockAndUpdate(base, crop.getStateForAge(0));
        } else if (state.is(Blocks.SWEET_BERRY_BUSH)) {
            store(new ItemStack(Items.SWEET_BERRIES, 2));
            buddy.level().setBlockAndUpdate(base, state.setValue(SweetBerryBushBlock.AGE, 1));
        } else {
            harvest(base);
            buddy.level().destroyBlock(base, false, buddy);
        }
        buddy.collected++;
        base = null;
    }

    private boolean isFarmAnimal(Animal a) {
        return a instanceof Cow || a instanceof Pig || a instanceof Sheep
                || a instanceof Chicken || a instanceof Rabbit;
    }

    /** Только взрослые без имени и поводка, и только если их тут не меньше трёх. */
    private LivingEntity findPrey() {
        List<Animal> animals = buddy.level().getEntitiesOfClass(Animal.class,
                buddy.getBoundingBox().inflate(16, 5, 16),
                a -> a.isAlive() && isFarmAnimal(a));
        return animals.stream()
                .filter(a -> !a.isBaby() && !a.hasCustomName() && !a.isLeashed()
                        && !skipEntities.contains(a.getUUID())
                        && animals.stream().filter(o -> o.getType() == a.getType()).count() >= 3)
                .min(Comparator.comparingDouble(buddy::distanceToSqr)).orElse(null);
    }

    private void hunt() {
        if (!prey.isAlive()) {
            prey = null;
            cooldown = 0;
            return;
        }
        buddy.lookAtEntity(prey, 5);
        if (!reach(prey.position(), 1.8)) {
            if (stuck < 0) {
                skipEntities.add(prey.getUUID());
                prey = null;
                stuck = 0;
            }
            return;
        }
        if (--cooldown <= 0) {
            cooldown = 15;
            buddy.swing(InteractionHand.MAIN_HAND);
            prey.hurt(buddy.damageSources().mobAttack(buddy), 4.0F);
        }
    }

    // ---------- общее ----------

    private void harvest(BlockPos pos) {
        Block.getDrops(buddy.level().getBlockState(pos), (ServerLevel) buddy.level(), pos, null)
                .forEach(this::store);
    }

    private void store(ItemStack stack) {
        if (stack.isEmpty()) return;
        ItemStack rest = buddy.bag.addItem(stack);
        if (!rest.isEmpty()) buddy.spawnAtLocation(rest);
    }

    private BlockPos findBlock(int radius, Predicate<BlockPos> test) {
        BlockPos from = buddy.blockPosition();
        BlockPos best = null;
        for (BlockPos pos : BlockPos.betweenClosed(from.offset(-radius, -4, -radius), from.offset(radius, 6, radius))) {
            if ((best == null || pos.distSqr(from) < best.distSqr(from))
                    && !skipBlocks.contains(pos) && test.test(pos)) {
                best = pos.immutable();
            }
        }
        return best;
    }
}
