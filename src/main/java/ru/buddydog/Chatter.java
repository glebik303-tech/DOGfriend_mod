package ru.buddydog;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.entity.animal.*;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.monster.*;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** «Глаза и язык» Дружка: замечает, что вокруг, смотрит туда и комментирует. */
public class Chatter {
    private final BuddyEntity buddy;
    private final Map<Phrase, Long> readyAt = new EnumMap<>(Phrase.class);
    private long quietUntil;

    private record Sight(Phrase phrase, Entity entity, Vec3 point) {}

    public Chatter(BuddyEntity buddy) {
        this.buddy = buddy;
    }

    private long now() { return buddy.level().getGameTime(); }

    /** Обычная болтовня: не чаще раза в 10 секунд и с перезарядкой темы. */
    public boolean say(Phrase phrase) {
        if (now() < quietUntil || now() < readyAt.getOrDefault(phrase, 0L)) return false;
        force(phrase);
        return true;
    }

    /** Срочная фраза: общую паузу игнорирует. */
    public void force(Phrase phrase) {
        if (!(buddy.level() instanceof ServerLevel level)) return;
        readyAt.put(phrase, now() + phrase.cooldownTicks);
        quietUntil = now() + 200;
        Component line = Component.translatable("buddydog.say."
                + phrase.name().toLowerCase(java.util.Locale.ROOT) + "." + buddy.getRandom().nextInt(phrase.count));
        buddy.showSpeech(line);
        Component chat = Component.literal("<").append(buddy.getDisplayName()).append("> ").append(line);
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(buddy) < 32 * 32) player.sendSystemMessage(chat);
        }
    }

    public void monster(LivingEntity m) {
        Phrase p = m instanceof Creeper ? Phrase.CREEPER
                : m instanceof Zombie ? Phrase.ZOMBIE
                : m instanceof AbstractSkeleton ? Phrase.SKELETON
                : m instanceof Spider ? Phrase.SPIDER
                : m instanceof EnderMan ? Phrase.ENDERMAN
                : m instanceof Witch ? Phrase.WITCH
                : m instanceof Slime ? Phrase.SLIME
                : Phrase.MONSTER;
        // между криками о монстрах хотя бы 4 секунды
        if (now() >= readyAt.getOrDefault(p, 0L) && now() >= quietUntil - 120) force(p);
    }

    public void tick() {
        if (buddy.tickCount % 40 != 0 || buddy.getThreat() != null) return;
        if (!buddy.shelter.isEmpty()) {
            say(Phrase.SHELTER_WAIT);
            return;
        }
        LivingEntity owner = buddy.getOwner();
        if (owner != null && owner.getHealth() < 7 && buddy.distanceToSqr(owner) < 100 && say(Phrase.OWNER_HURT)) {
            buddy.lookAtEntity(owner, 60);
            buddy.feel(Mood.SAD, 80);
            return;
        }
        if (now() < quietUntil) return;

        // погода и небо важнее всего
        List<Sight> sights = new ArrayList<>();
        sky(sights);
        for (Sight s : sights) if (react(s)) return;

        sights.clear();
        animals(sights);
        blocks(sights);
        places(sights);
        Collections.shuffle(sights);
        for (Sight s : sights) if (react(s)) return;

        if (buddy.getRandom().nextInt(8) == 0) say(Phrase.IDLE);
    }

    private boolean react(Sight s) {
        if (!say(s.phrase)) return false;
        if (s.entity != null) buddy.lookAtEntity(s.entity, 80);
        else if (s.point != null) buddy.lookAtPoint(s.point, 80);
        if (s.phrase == Phrase.THUNDER) buddy.feel(Mood.SCARED, 80);
        else if (s.phrase == Phrase.DIAMOND || s.phrase == Phrase.MOON || s.phrase == Phrase.FULL_MOON)
            buddy.feel(Mood.SURPRISED, 60);
        else if (s.phrase == Phrase.FLOWER || s.phrase == Phrase.SUNRISE) buddy.feel(Mood.HAPPY, 60);
        return true;
    }

    private void sky(List<Sight> out) {
        Level level = buddy.level();
        if (level.dimension() == Level.NETHER) { out.add(new Sight(Phrase.NETHER, null, null)); return; }
        if (level.dimension() == Level.END) { out.add(new Sight(Phrase.END, null, null)); return; }

        BlockPos head = BlockPos.containing(buddy.getEyePosition());
        if (!level.canSeeSky(head)) return;

        Vec3 eye = buddy.getEyePosition();
        Vec3 up = eye.add(0, 6, 3);
        if (level.isThundering()) { out.add(new Sight(Phrase.THUNDER, null, up)); return; }
        if (level.isRaining()) {
            Biome.Precipitation kind = level.getBiome(head).value().getPrecipitationAt(head);
            if (kind == Biome.Precipitation.SNOW) out.add(new Sight(Phrase.SNOW, null, up));
            else if (kind == Biome.Precipitation.RAIN) out.add(new Sight(Phrase.RAIN, null, up));
            return; // за тучами луны не видно
        }

        // где сейчас солнце и луна (так же, как их рисует игра)
        double angle = level.getSunAngle(1.0F);
        Vec3 sun = new Vec3(-Math.sin(angle), Math.cos(angle), 0);
        Vec3 moon = sun.scale(-1);
        long time = level.getDayTime() % 24000;

        if (moon.y > 0.15 && clearView(eye, moon)) {
            Phrase p = level.getMoonPhase() == 0 ? Phrase.FULL_MOON : Phrase.MOON;
            out.add(new Sight(p, null, eye.add(moon.scale(30))));
        }
        if ((time > 23000 || time < 1000) && clearView(eye, new Vec3(1, 0.3, 0)))
            out.add(new Sight(Phrase.SUNRISE, null, eye.add(30, 8, 0)));
        else if (time > 11500 && time < 13300 && clearView(eye, new Vec3(-1, 0.3, 0)))
            out.add(new Sight(Phrase.SUNSET, null, eye.add(-30, 8, 0)));
        else if (time > 13500 && time < 22500) out.add(new Sight(Phrase.NIGHT, null, null));
        else if (time > 3000 && time < 9000 && sun.y > 0) out.add(new Sight(Phrase.DAY, null, up));
    }

    private boolean clearView(Vec3 eye, Vec3 direction) {
        Vec3 end = eye.add(direction.normalize().scale(48));
        return buddy.level().clip(new ClipContext(eye, end, ClipContext.Block.VISUAL,
                ClipContext.Fluid.NONE, buddy)).getType() == HitResult.Type.MISS;
    }

    private void animals(List<Sight> out) {
        for (LivingEntity e : buddy.level().getEntitiesOfClass(LivingEntity.class,
                buddy.getBoundingBox().inflate(14, 6, 14),
                e -> e != buddy && e.isAlive() && !e.isInvisible() && buddy.getSensing().hasLineOfSight(e))) {
            Phrase p = e instanceof Cat || e instanceof Ocelot ? Phrase.CAT
                    : e instanceof Wolf ? Phrase.WOLF
                    : e instanceof Cow ? Phrase.COW
                    : e instanceof Pig ? Phrase.PIG
                    : e instanceof Sheep ? Phrase.SHEEP
                    : e instanceof Chicken ? Phrase.CHICKEN
                    : e instanceof AbstractHorse ? Phrase.HORSE
                    : e instanceof Rabbit ? Phrase.RABBIT
                    : e instanceof AbstractVillager ? Phrase.VILLAGER
                    : e instanceof IronGolem ? Phrase.GOLEM
                    : e instanceof AbstractFish ? Phrase.FISH
                    : e instanceof Bee ? Phrase.BEE
                    : e instanceof Bat ? Phrase.BAT : null;
            if (p != null) out.add(new Sight(p, e, null));
        }
    }

    private void blocks(List<Sight> out) {
        Level level = buddy.level();
        Vec3 eye = buddy.getEyePosition();
        for (BlockPos pos : BlockPos.betweenClosed(buddy.blockPosition().offset(-6, -3, -6),
                buddy.blockPosition().offset(6, 3, 6))) {
            BlockState state = level.getBlockState(pos);
            if (state.isAir()) continue;
            FluidState fluid = state.getFluidState();
            Phrase p = fluid.is(FluidTags.LAVA) ? Phrase.LAVA
                    : fluid.is(FluidTags.WATER) ? Phrase.WATER
                    : state.is(BlockTags.DIAMOND_ORES) ? Phrase.DIAMOND
                    : state.is(BlockTags.FLOWERS) ? Phrase.FLOWER
                    : state.is(BlockTags.BEDS) ? Phrase.BED
                    : state.is(Blocks.CHEST) ? Phrase.CHEST : null;
            if (p == null || out.stream().anyMatch(s -> s.phrase == p)) continue;
            // замечает только то, что действительно видно
            Vec3 center = Vec3.atCenterOf(pos);
            BlockHitResult hit = level.clip(new ClipContext(eye, center, ClipContext.Block.VISUAL,
                    ClipContext.Fluid.ANY, buddy));
            if (hit.getType() == HitResult.Type.MISS || hit.getBlockPos().equals(pos)) {
                out.add(new Sight(p, null, center));
            }
        }
    }

    private void places(List<Sight> out) {
        Level level = buddy.level();
        BlockPos pos = buddy.blockPosition();
        if (level.dimension() != Level.OVERWORLD) return;

        if (!level.canSeeSky(pos.above()) && pos.getY() < 55 && level.getMaxLocalRawBrightness(pos) < 8) {
            out.add(new Sight(Phrase.CAVE, null, null));
            return;
        }
        var biome = level.getBiome(pos);
        if (biome.is(BiomeTags.IS_FOREST)) out.add(new Sight(Phrase.FOREST, null, null));
        if (biome.is(BiomeTags.IS_OCEAN)) out.add(new Sight(Phrase.OCEAN, null, null));
        if (biome.is(BiomeTags.IS_MOUNTAIN)) out.add(new Sight(Phrase.MOUNTAIN, null, null));
        if (biome.is(Biomes.DESERT)) out.add(new Sight(Phrase.DESERT, null, null));

        // обрыв рядом: под соседним блоком 6 пустых
        for (var side : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            BlockPos edge = pos.relative(side, 2);
            boolean deep = true;
            for (int i = 0; i < 7 && deep; i++) deep = level.getBlockState(edge.below(i)).isAir();
            if (deep) {
                out.add(new Sight(Phrase.HEIGHT, null, Vec3.atCenterOf(edge.below(3))));
                break;
            }
        }
    }
}
