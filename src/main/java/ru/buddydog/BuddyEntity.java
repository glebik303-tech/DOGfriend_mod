package ru.buddydog;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.SitWhenOrderedToGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.pathfinder.BlockPathTypes;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import ru.buddydog.goals.FleeGoal;
import ru.buddydog.goals.FollowGoal;
import ru.buddydog.goals.ShelterGoal;
import ru.buddydog.goals.StrollGoal;
import ru.buddydog.goals.WorkGoal;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class BuddyEntity extends TamableAnimal {
    public enum Task { NONE, WOOD, FOOD }

    private static final EntityDataAccessor<Integer> MOOD =
            SynchedEntityData.defineId(BuddyEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Vector3f> LOOK =
            SynchedEntityData.defineId(BuddyEntity.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Component> SPEECH =
            SynchedEntityData.defineId(BuddyEntity.class, EntityDataSerializers.COMPONENT);

    public final SimpleContainer bag = new SimpleContainer(27);
    public final Chatter chatter = new Chatter(this);
    /** Блоки укрытия, которые поставил сам Дружок (потом он их уберёт). */
    public final List<BlockPos> shelter = new ArrayList<>();

    private Task task = Task.NONE;
    public int collected;
    public boolean wantsShelter;   // команда «Спрячься»
    public boolean releaseShelter; // команда выйти
    public boolean cornered;       // убежать некуда

    private LivingEntity threat;
    private Mood tempMood = Mood.CALM;
    private int moodTicks, speechTicks, focusTicks;
    private Entity focusEntity;
    private Vec3 focusPoint;

    public BuddyEntity(EntityType<? extends BuddyEntity> type, Level level) {
        super(type, level);
        setPathfindingMalus(BlockPathTypes.DANGER_FIRE, 16.0F);
        setPathfindingMalus(BlockPathTypes.DAMAGE_FIRE, -1.0F);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 30.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.FOLLOW_RANGE, 40.0);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new ShelterGoal(this));
        goalSelector.addGoal(2, new FleeGoal(this));
        goalSelector.addGoal(3, new SitWhenOrderedToGoal(this));
        goalSelector.addGoal(4, new WorkGoal(this));
        goalSelector.addGoal(5, new FollowGoal(this));
        goalSelector.addGoal(6, new StrollGoal(this));
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(MOOD, 0);
        entityData.define(LOOK, new Vector3f(0, 0, 1));
        entityData.define(SPEECH, Component.empty());
    }

    // ---------- состояние ----------

    public Mood getMood() { return Mood.values()[entityData.get(MOOD)]; }
    public Vector3f getLookDirection() { return entityData.get(LOOK); }
    public Component getSpeech() { return entityData.get(SPEECH); }
    public Task getTask() { return task; }
    public LivingEntity getThreat() { return threat; }

    public void setTask(Task newTask) {
        task = newTask;
        collected = 0;
    }

    public void feel(Mood mood, int ticks) {
        tempMood = mood;
        moodTicks = ticks;
    }

    public void showSpeech(Component line) {
        entityData.set(SPEECH, line);
        speechTicks = 90;
    }

    public void lookAtEntity(Entity target, int ticks) {
        focusEntity = target;
        focusPoint = null;
        focusTicks = ticks;
    }

    public void lookAtPoint(Vec3 point, int ticks) {
        focusEntity = null;
        focusPoint = point;
        focusTicks = ticks;
    }

    /** Все враги рядом. Изнутри укрытия их не видно, поэтому проверка зрения отключаемая. */
    public List<Mob> monstersAround(double radius, boolean needSight) {
        return level().getEntitiesOfClass(Mob.class, getBoundingBox().inflate(radius, radius * 0.6, radius),
                m -> m instanceof Enemy && m.isAlive() && distanceTo(m) <= radius
                        && (!needSight || distanceTo(m) < 4 || getSensing().hasLineOfSight(m)));
    }

    // ---------- каждый тик ----------

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();

        if (tickCount % 5 == 0) {
            LivingEntity old = threat;
            threat = monstersAround(10, true).stream()
                    .min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
            if (threat != null) {
                if (old == null) {
                    playSound(SoundEvents.WOLF_WHINE, 1.0F, 1.2F);
                    setInSittingPose(false);
                }
                chatter.monster(threat);
            }
            if (threat == null) cornered = false;
        }

        if (moodTicks > 0) moodTicks--;
        if (speechTicks > 0 && --speechTicks == 0) entityData.set(SPEECH, Component.empty());

        Mood mood = threat != null ? Mood.SCARED
                : moodTicks > 0 ? tempMood
                : !shelter.isEmpty() ? Mood.SCARED
                : getHealth() < getMaxHealth() * 0.4F ? Mood.SAD
                : Mood.CALM;
        entityData.set(MOOD, mood.ordinal());

        updateEyes();
        chatter.tick();

        if (tickCount % 60 == 0 && threat == null && getHealth() < getMaxHealth()) eatFromBag();
    }

    /** Решаем, куда смотреть: враг > интересная вещь > хозяин > по сторонам. */
    private void updateEyes() {
        Vec3 point = null;
        LivingEntity owner = getOwner();
        if (focusTicks > 0) focusTicks--;

        if (threat != null) {
            point = threat.getEyePosition();
        } else if (focusTicks > 0) {
            if (focusEntity != null && focusEntity.isAlive()) point = focusEntity.getEyePosition();
            else point = focusPoint;
        } else if (owner != null && owner.level() == level() && distanceToSqr(owner) < 64) {
            point = owner.getEyePosition();
        } else if (random.nextInt(50) == 0) {
            lookAtPoint(getEyePosition().add(random.nextInt(11) - 5, random.nextInt(3) - 1,
                    random.nextInt(11) - 5), 40);
        }
        if (point != null) getLookControl().setLookAt(point.x, point.y, point.z, 20.0F, 30.0F);
        // смотреть не на что: зрачки по центру
        Vec3 dir = point != null ? point.subtract(getEyePosition()).normalize() : getViewVector(1.0F);
        Vector3f next = new Vector3f((float) dir.x, (float) dir.y, (float) dir.z);
        if (next.distanceSquared(entityData.get(LOOK)) > 0.002F) entityData.set(LOOK, next);
    }

    // ---------- команды и взаимодействие ----------

    public void obey(Command command, Player player) {
        lookAtEntity(player, 60);
        if (command != Command.SHELTER) {
            wantsShelter = false;
            if (!shelter.isEmpty()) releaseShelter = true;
        }
        switch (command) {
            case WOOD -> { stand(); setTask(Task.WOOD); chatter.force(Phrase.WOOD_START); }
            case FOOD -> { stand(); setTask(Task.FOOD); chatter.force(Phrase.FOOD_START); }
            case FOLLOW -> { stand(); setTask(Task.NONE); chatter.force(Phrase.FOLLOW); }
            case STAY -> {
                setTask(Task.NONE);
                setOrderedToSit(true);
                getNavigation().stop();
                chatter.force(Phrase.STAY);
            }
            case COME, CALL -> {
                stand();
                setTask(Task.NONE);
                if (distanceToSqr(player) > 256) teleportTo(player.getX(), player.getY(), player.getZ());
                else getNavigation().moveTo(player, 1.3);
                chatter.force(Phrase.COME);
            }
            case SHELTER -> { stand(); setTask(Task.NONE); wantsShelter = true; releaseShelter = false; }
            case GIVE -> giveItems(player, Phrase.GIVE);
        }
    }

    private void stand() {
        setOrderedToSit(false);
        setInSittingPose(false);
    }

    public void giveItems(Player player, Phrase phrase) {
        if (bag.isEmpty()) {
            chatter.force(Phrase.EMPTY);
            return;
        }
        for (ItemStack stack : bag.removeAllItems()) {
            if (distanceToSqr(player) > 64 || !player.getInventory().add(stack)) {
                if (!stack.isEmpty()) spawnAtLocation(stack);
            }
        }
        chatter.force(phrase);
        feel(Mood.HAPPY, 80);
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (level().isClientSide) return InteractionResult.SUCCESS;
        ItemStack stack = player.getItemInHand(hand);

        if (!isTame()) {
            tame(player);
            feel(Mood.HAPPY, 100);
            chatter.force(Phrase.GREET);
            return InteractionResult.SUCCESS;
        }
        if (!isOwnedBy(player)) return InteractionResult.PASS;

        lookAtEntity(player, 60);
        if (stack.isEdible() && getHealth() < getMaxHealth()) {
            heal(6.0F);
            if (!player.getAbilities().instabuild) stack.shrink(1);
            feel(Mood.HAPPY, 60);
            chatter.force(Phrase.EAT);
        } else if (player.isShiftKeyDown()) {
            obey(isOrderedToSit() ? Command.FOLLOW : Command.STAY, player);
        } else {
            feel(Mood.HAPPY, 80);
            chatter.force(Phrase.PET);
            playSound(SoundEvents.WOLF_PANT, 1.0F, 1.2F);
            ((ServerLevel) level()).sendParticles(ParticleTypes.HEART,
                    getX(), getY() + 1.7, getZ(), 4, 0.3, 0.2, 0.3, 0);
        }
        return InteractionResult.SUCCESS;
    }

    private void eatFromBag() {
        for (int i = 0; i < bag.getContainerSize(); i++) {
            ItemStack stack = bag.getItem(i);
            if (stack.isEdible()) {
                stack.shrink(1);
                heal(4.0F);
                chatter.say(Phrase.EAT);
                return;
            }
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean result = super.hurt(source, amount);
        if (result && !level().isClientSide && isAlive()) {
            setOrderedToSit(false);
            setInSittingPose(false);
            feel(Mood.SCARED, 60);
            chatter.force(source.getEntity() != null && source.getEntity() == getOwner()
                    ? Phrase.OUCH_OWNER : Phrase.HURT);
        }
        return result;
    }

    public void removeShelterBlocks() {
        for (BlockPos pos : shelter) {
            if (level().getBlockState(pos).is(Blocks.DIRT)) level().removeBlock(pos, false);
        }
        shelter.clear();
    }

    @Override
    public void die(DamageSource source) {
        if (!level().isClientSide) removeShelterBlocks();
        super.die(source);
    }

    @Override
    protected void dropEquipment() {
        super.dropEquipment();
        for (ItemStack stack : bag.removeAllItems()) spawnAtLocation(stack);
    }

    // ---------- сохранение ----------

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.put("Bag", bag.createTag());
        tag.putString("Task", task.name());
        tag.putInt("Collected", collected);
        ListTag list = new ListTag();
        for (BlockPos pos : shelter) list.add(LongTag.valueOf(pos.asLong()));
        tag.put("Shelter", list);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        bag.fromTag(tag.getList("Bag", Tag.TAG_COMPOUND));
        try {
            task = Task.valueOf(tag.getString("Task"));
        } catch (IllegalArgumentException e) {
            task = Task.NONE;
        }
        collected = tag.getInt("Collected");
        shelter.clear();
        for (Tag entry : tag.getList("Shelter", Tag.TAG_LONG)) {
            shelter.add(BlockPos.of(((LongTag) entry).getAsLong()));
        }
    }

    // ---------- прочее ----------

    @Override
    public boolean isFood(ItemStack stack) { return false; }

    @Override
    public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob other) { return null; }

    @Override
    protected SoundEvent getAmbientSound() {
        return getMood() == Mood.SCARED ? SoundEvents.WOLF_WHINE : SoundEvents.WOLF_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.WOLF_HURT; }

    @Override
    protected SoundEvent getDeathSound() { return SoundEvents.WOLF_DEATH; }

    @Override
    public int getAmbientSoundInterval() { return 300; }
}
