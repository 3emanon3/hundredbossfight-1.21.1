package com.emanon.hundredboss.boss;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.emanon.hundredboss.network.JuneFirstJinxWhiteScreenPayload;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector3f;

public final class JuneFirstJinxArena {
    public static final int ARENA_RADIUS = 64;
    public static final int CURTAIN_RADIUS = 65;
    public static final int WALL_HEIGHT = 3;

    private static final int ASCENT_TICKS = 20;
    private static final int EXPANSION_TICKS = 40;
    private static final int TITLE_TICKS = 20;
    private static final int TOTAL_SUMMON_TICKS = ASCENT_TICKS + EXPANSION_TICKS + TITLE_TICKS;
    private static final int WHITE_SCREEN_PACKET_TICKS = 4;
    private static final int SUMMON_LOCK_CHUNK_RADIUS = 10;
    private static final String BOSS_TAG = "hundredbossfight.junefirstjinx";
    private static final String FIGHTER_TAG = "hundredbossfight.junefirstjinx.fighter";
    private static final String MINION_TAG = "hundredbossfight.junefirstjinx.minion";
    private static final String ORIGIN_TAG_PREFIX = "hundredbossfight.junefirstjinx.origin:";
    private static final ResourceLocation TITLE_FONT = ResourceLocation.fromNamespaceAndPath("hundredbossfight", "junefirstjinx");
    private static final BlockState ARENA_BLOCK = Blocks.DEEPSLATE_BRICKS.defaultBlockState();
    private static final BlockState AIR = Blocks.AIR.defaultBlockState();
    private static final DustParticleOptions BLACK_WARNING_PARTICLE = new DustParticleOptions(new Vector3f(0.01F, 0.0F, 0.015F), 1.25F);
    private static final DustParticleOptions RED_WARNING_PARTICLE = new DustParticleOptions(new Vector3f(1.0F, 0.0F, 0.0F), 1.4F);
    private static final Map<ResourceKey<Level>, List<SummoningSequence>> PENDING_SUMMONS = new HashMap<>();
    private static final Map<ResourceKey<Level>, Map<BlockPos, ArenaState>> ACTIVE_ARENAS = new HashMap<>();

    private JuneFirstJinxArena() {
    }

    public static void beginSummon(ServerLevel level, BlockPos origin) {
        level.setBlock(origin, AIR, Block.UPDATE_ALL);
        PENDING_SUMMONS.computeIfAbsent(level.dimension(), key -> new ArrayList<>()).add(new SummoningSequence(origin.immutable()));
    }

    public static boolean hasNearbyEncounter(ServerLevel level, BlockPos pos) {
        ResourceKey<Level> dimension = level.dimension();
        List<SummoningSequence> pending = PENDING_SUMMONS.get(dimension);
        if (pending != null) {
            for (SummoningSequence sequence : pending) {
                if (isWithinChunkLock(sequence.origin(), pos)) {
                    return true;
                }
            }
        }

        Map<BlockPos, ArenaState> active = ACTIVE_ARENAS.get(dimension);
        if (active != null) {
            for (BlockPos origin : active.keySet()) {
                if (isWithinChunkLock(origin, pos)) {
                    return true;
                }
            }
        }

        return false;
    }

    public static void tickSummons(MinecraftServer server) {
        Iterator<Map.Entry<ResourceKey<Level>, List<SummoningSequence>>> dimensionIterator = PENDING_SUMMONS.entrySet().iterator();
        while (dimensionIterator.hasNext()) {
            Map.Entry<ResourceKey<Level>, List<SummoningSequence>> entry = dimensionIterator.next();
            ServerLevel level = server.getLevel(entry.getKey());
            if (level == null) {
                dimensionIterator.remove();
                continue;
            }

            Iterator<SummoningSequence> sequenceIterator = entry.getValue().iterator();
            while (sequenceIterator.hasNext()) {
                SummoningSequence sequence = sequenceIterator.next();
                if (sequence.tick(level)) {
                    sequenceIterator.remove();
                }
            }

            if (entry.getValue().isEmpty()) {
                dimensionIterator.remove();
            }
        }

        tickActiveArenas(server);
    }

    public static void generate(ServerLevel level, BlockPos origin) {
        int floorY = origin.getY();
        int maxY = level.getMaxBuildHeight() - 1;
        BlockPos.MutableBlockPos mutablePos = new BlockPos.MutableBlockPos();

        forEachArenaColumn(origin, (x, z, boundary) -> {
            mutablePos.set(x, floorY, z);
            level.setBlock(mutablePos, ARENA_BLOCK, Block.UPDATE_ALL);

            for (int y = floorY + 1; y <= maxY; y++) {
                mutablePos.set(x, y, z);
                if (!level.getBlockState(mutablePos).isAir()) {
                    level.setBlock(mutablePos, AIR, Block.UPDATE_ALL);
                }
            }

            if (boundary) {
                for (int y = floorY + 1; y <= floorY + WALL_HEIGHT; y++) {
                    mutablePos.set(x, y, z);
                    level.setBlock(mutablePos, ARENA_BLOCK, Block.UPDATE_ALL);
                }
            }
        });
    }

    public static boolean spawnBoss(ServerLevel level, BlockPos origin) {
        Zombie zombie = EntityType.ZOMBIE.create(level);
        if (zombie == null) {
            return false;
        }

        zombie.setBaby(true);
        zombie.setPersistenceRequired();
        zombie.setCustomName(Component.translatable("entity.hundredbossfight.junefirstjinx"));
        zombie.setCustomNameVisible(true);
        zombie.addTag(BOSS_TAG);
        zombie.addTag(FIGHTER_TAG);
        addOriginTag(zombie, origin);
        applyBossStats(zombie);
        keepFighterSunSafe(zombie);
        zombie.moveTo(origin.getX() + 0.5D, origin.getY() + 1.0D, origin.getZ() + 0.5D, 0.0F, 0.0F);

        level.addFreshEntity(zombie);
        registerActiveArena(level, origin, zombie);
        return true;
    }

    public static void removeArenaForBoss(LivingEntity entity) {
        Set<String> tags = entity.getTags();
        if (!tags.contains(BOSS_TAG) || !(entity.level() instanceof ServerLevel serverLevel)) {
            return;
        }

        BlockPos origin = readOrigin(tags);
        if (origin != null) {
            cleanupArena(serverLevel, origin);
        }
    }

    public static void registerArenaForLoadedBoss(LivingEntity entity) {
        Set<String> tags = entity.getTags();
        if (!tags.contains(BOSS_TAG) || !(entity.level() instanceof ServerLevel serverLevel)) {
            return;
        }

        BlockPos origin = readOrigin(tags);
        if (origin != null) {
            registerActiveArena(serverLevel, origin, entity);
        }
    }

    public static void tickFighterEntity(Entity entity) {
        if (entity.level().isClientSide || !(entity instanceof LivingEntity livingEntity) || !isJuneFirstJinxFighter(livingEntity)) {
            return;
        }

        keepFighterSunSafe(livingEntity);
    }

    public static void handleBoatHitSkill(LivingDamageEvent.Post event) {
        if (event.getNewDamage() <= 0.0F
                || !(event.getEntity() instanceof Zombie zombie)
                || !isJuneFirstJinxFighter(zombie)
                || !(zombie.level() instanceof ServerLevel serverLevel)
                || !(event.getSource().getEntity() instanceof ServerPlayer player)
                || !(zombie.getVehicle() instanceof Boat)) {
            return;
        }

        BlockPos origin = readOrigin(zombie.getTags());
        ArenaState state = origin == null ? null : getArenaState(serverLevel, origin);
        if (state == null) {
            return;
        }

        long gameTime = serverLevel.getGameTime();
        long nextAllowedTick = state.nextBoatSkillTickByEntity.getOrDefault(zombie.getUUID(), 0L);
        if (nextAllowedTick > gameTime) {
            return;
        }

        pruneMinions(serverLevel, state);
        if (state.minionIds.size() >= JuneFirstJinxSettings.BOAT_HIT_SKILL_MINION_CAP) {
            state.nextBoatSkillTickByEntity.put(zombie.getUUID(), gameTime + JuneFirstJinxSettings.BOAT_HIT_SKILL_COOLDOWN_TICKS);
            return;
        }

        if (spawnBoatSkillMinion(serverLevel, state, player)) {
            state.nextBoatSkillTickByEntity.put(zombie.getUUID(), gameTime + JuneFirstJinxSettings.BOAT_HIT_SKILL_COOLDOWN_TICKS);
        }
    }

    public static boolean isJuneFirstJinxMinion(LivingEntity entity) {
        return entity.getTags().contains(MINION_TAG);
    }

    public static boolean isProtectedArenaPosition(Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return false;
        }

        Map<BlockPos, ArenaState> active = ACTIVE_ARENAS.get(serverLevel.dimension());
        if (active == null) {
            return false;
        }

        for (BlockPos origin : active.keySet()) {
            if (isInArenaColumn(origin, pos) && pos.getY() >= origin.getY()) {
                return true;
            }
        }

        return false;
    }

    private static void tickActiveArenas(MinecraftServer server) {
        Iterator<Map.Entry<ResourceKey<Level>, Map<BlockPos, ArenaState>>> dimensionIterator = ACTIVE_ARENAS.entrySet().iterator();
        while (dimensionIterator.hasNext()) {
            Map.Entry<ResourceKey<Level>, Map<BlockPos, ArenaState>> dimensionEntry = dimensionIterator.next();
            ServerLevel level = server.getLevel(dimensionEntry.getKey());
            if (level == null) {
                continue;
            }

            for (ArenaState state : dimensionEntry.getValue().values()) {
                tickActiveArena(level, state);
            }

            if (dimensionEntry.getValue().isEmpty()) {
                dimensionIterator.remove();
            }
        }
    }

    private static void tickActiveArena(ServerLevel level, ArenaState state) {
        Entity bossEntity = state.bossId == null ? null : level.getEntity(state.bossId);
        if (!(bossEntity instanceof LivingEntity boss) || !boss.isAlive()) {
            state.removeAllBossBarPlayers();
            return;
        }

        state.bossEvent.setProgress(Mth.clamp(boss.getHealth() / boss.getMaxHealth(), 0.0F, 1.0F));
        syncBossBarPlayers(level, state);
        pruneMinions(level, state);
        tickHalfHealthSkills(level, state, boss);
    }

    private static void tickHalfHealthSkills(ServerLevel level, ArenaState state, LivingEntity boss) {
        if (!state.halfHealthSkillsUnlocked && boss.getHealth() <= boss.getMaxHealth() * 0.5F) {
            state.halfHealthSkillsUnlocked = true;
            startHalfHealthSkill(level, state, boss);
            return;
        }

        if (!state.halfHealthSkillsUnlocked) {
            return;
        }

        if (state.activeHalfHealthSkill != null) {
            tickActiveHalfHealthSkill(level, state, boss);
            return;
        }

        if (state.halfHealthSkillCooldownTicks > 0) {
            state.halfHealthSkillCooldownTicks--;
        }

        if (state.halfHealthSkillCooldownTicks <= 0) {
            startHalfHealthSkill(level, state, boss);
        }
    }

    private static void startHalfHealthSkill(ServerLevel level, ArenaState state, LivingEntity boss) {
        state.activeHalfHealthSkill = level.getRandom().nextBoolean() ? HalfHealthSkill.GROUND_SHOCK : HalfHealthSkill.DUCK_SWEEP;
        state.activeHalfHealthSkillTicks = 0;
        state.activeHalfHealthSkillDamageApplied = false;
        setBossChannelingMovement(boss, true);
    }

    private static void tickActiveHalfHealthSkill(ServerLevel level, ArenaState state, LivingEntity boss) {
        state.activeHalfHealthSkillTicks++;
        setBossChannelingMovement(boss, true);

        int blackWarningTicks = JuneFirstJinxSettings.HALF_HEALTH_SKILL_BLACK_WARNING_TICKS;
        int redWarningTicks = JuneFirstJinxSettings.HALF_HEALTH_SKILL_RED_WARNING_TICKS;
        if (state.activeHalfHealthSkillTicks <= blackWarningTicks) {
            spawnHalfHealthSkillParticles(level, state.origin, state.activeHalfHealthSkill, BLACK_WARNING_PARTICLE,
                    JuneFirstJinxSettings.HALF_HEALTH_SKILL_BLACK_PARTICLES_PER_TICK);
            return;
        }

        if (state.activeHalfHealthSkillTicks <= blackWarningTicks + redWarningTicks) {
            spawnHalfHealthSkillParticles(level, state.origin, state.activeHalfHealthSkill, RED_WARNING_PARTICLE,
                    JuneFirstJinxSettings.HALF_HEALTH_SKILL_RED_PARTICLES_PER_TICK);
            return;
        }

        if (!state.activeHalfHealthSkillDamageApplied) {
            spawnHalfHealthSkillParticles(level, state.origin, state.activeHalfHealthSkill, RED_WARNING_PARTICLE,
                    JuneFirstJinxSettings.HALF_HEALTH_SKILL_RED_PARTICLES_PER_TICK * 2);
            damageHalfHealthSkillPlayers(level, state.origin, boss, state.activeHalfHealthSkill);
            state.activeHalfHealthSkillDamageApplied = true;
        }

        finishHalfHealthSkill(state, boss);
    }

    private static void finishHalfHealthSkill(ArenaState state, LivingEntity boss) {
        state.activeHalfHealthSkill = null;
        state.activeHalfHealthSkillTicks = 0;
        state.halfHealthSkillCooldownTicks = JuneFirstJinxSettings.HALF_HEALTH_SKILL_INTERVAL_TICKS;
        setBossChannelingMovement(boss, false);
    }

    private static void spawnHalfHealthSkillParticles(ServerLevel level, BlockPos origin, HalfHealthSkill skill, DustParticleOptions particle, int count) {
        double floorTopY = origin.getY() + 1.0D;
        double y = skill == HalfHealthSkill.GROUND_SHOCK
                ? floorTopY + 0.04D
                : floorTopY + JuneFirstJinxSettings.DUCK_SWEEP_PARTICLE_HEIGHT_ABOVE_FLOOR;

        for (int i = 0; i < count; i++) {
            int xOffset = level.getRandom().nextInt(ARENA_RADIUS * 2 + 1) - ARENA_RADIUS;
            int zLimit = ARENA_RADIUS - Math.abs(xOffset);
            int zOffset = level.getRandom().nextInt(zLimit * 2 + 1) - zLimit;
            double x = origin.getX() + 0.5D + xOffset + level.getRandom().nextDouble() - 0.5D;
            double z = origin.getZ() + 0.5D + zOffset + level.getRandom().nextDouble() - 0.5D;
            level.sendParticles(particle, x, y, z, 1, 0.0D, 0.01D, 0.0D, 0.0D);
        }
    }

    private static void damageHalfHealthSkillPlayers(ServerLevel level, BlockPos origin, LivingEntity boss, HalfHealthSkill skill) {
        for (ServerPlayer player : level.players()) {
            if (!player.isAlive() || player.isSpectator() || !isInArenaColumn(origin, player.blockPosition())) {
                continue;
            }

            boolean shouldDamage = switch (skill) {
                case GROUND_SHOCK -> player.onGround();
                case DUCK_SWEEP -> isPlayerIntersectingDuckSweep(origin, player);
            };

            if (shouldDamage) {
                player.hurt(level.damageSources().mobAttack(boss), JuneFirstJinxSettings.HALF_HEALTH_SKILL_DAMAGE);
            }
        }
    }

    private static boolean isPlayerIntersectingDuckSweep(BlockPos origin, ServerPlayer player) {
        double floorTopY = origin.getY() + 1.0D;
        double minY = floorTopY + JuneFirstJinxSettings.DUCK_SWEEP_DAMAGE_MIN_HEIGHT_ABOVE_FLOOR;
        double maxY = floorTopY + JuneFirstJinxSettings.DUCK_SWEEP_DAMAGE_MAX_HEIGHT_ABOVE_FLOOR;
        return player.getBoundingBox().maxY > minY && player.getBoundingBox().minY < maxY;
    }

    private static void syncBossBarPlayers(ServerLevel level, ArenaState state) {
        Set<UUID> playersStillInRange = new HashSet<>();
        for (ServerPlayer player : level.players()) {
            if (isInArenaColumn(state.origin, player.blockPosition())) {
                playersStillInRange.add(player.getUUID());
                state.addBossBarPlayer(player);
                saveAndSetRespawn(level, state, player);
            }
        }

        Iterator<UUID> iterator = state.bossBarPlayerIds.iterator();
        while (iterator.hasNext()) {
            UUID playerId = iterator.next();
            if (playersStillInRange.contains(playerId)) {
                continue;
            }

            ServerPlayer player = level.getServer().getPlayerList().getPlayer(playerId);
            if (player != null) {
                state.bossEvent.removePlayer(player);
            }
            iterator.remove();
        }
    }

    private static void saveAndSetRespawn(ServerLevel level, ArenaState state, ServerPlayer player) {
        state.savedRespawns.computeIfAbsent(player.getUUID(), key -> new SavedRespawn(
                player.getRespawnDimension(),
                player.getRespawnPosition(),
                player.getRespawnAngle(),
                player.isRespawnForced()));
        player.setRespawnPosition(level.dimension(), state.origin.above(), 0.0F, true, false);
    }

    private static void cleanupArena(ServerLevel level, BlockPos origin) {
        ArenaState state = getArenaState(level, origin);
        if (state != null) {
            state.removeAllBossBarPlayers();
            discardMinions(level, state);
            restorePlayerRespawns(level, state);
        }

        removeArena(level, origin);
        unregisterActiveArena(level, origin);
    }

    private static void restorePlayerRespawns(ServerLevel level, ArenaState state) {
        for (Map.Entry<UUID, SavedRespawn> entry : state.savedRespawns.entrySet()) {
            ServerPlayer player = level.getServer().getPlayerList().getPlayer(entry.getKey());
            if (player == null) {
                continue;
            }

            SavedRespawn savedRespawn = entry.getValue();
            player.setRespawnPosition(savedRespawn.dimension(), savedRespawn.position(), savedRespawn.angle(), savedRespawn.forced(), false);
        }
    }

    private static void discardMinions(ServerLevel level, ArenaState state) {
        for (UUID minionId : state.minionIds) {
            Entity entity = level.getEntity(minionId);
            if (entity != null && entity.isAlive()) {
                entity.discard();
            }
        }
        state.minionIds.clear();
    }

    private static void removeArena(ServerLevel level, BlockPos origin) {
        int floorY = origin.getY();
        BlockPos.MutableBlockPos mutablePos = new BlockPos.MutableBlockPos();

        forEachArenaColumn(origin, (x, z, boundary) -> {
            removeArenaBlock(level, mutablePos.set(x, floorY, z));

            if (boundary) {
                for (int y = floorY + 1; y <= floorY + WALL_HEIGHT; y++) {
                    removeArenaBlock(level, mutablePos.set(x, y, z));
                }
            }
        });
    }

    private static void removeArenaBlock(ServerLevel level, BlockPos pos) {
        if (level.getBlockState(pos).is(Blocks.DEEPSLATE_BRICKS)) {
            level.setBlock(pos, AIR, Block.UPDATE_ALL);
        }
    }

    private static boolean spawnBoatSkillMinion(ServerLevel level, ArenaState state, ServerPlayer player) {
        Zombie minion = EntityType.ZOMBIE.create(level);
        if (minion == null) {
            return false;
        }

        BlockPos spawnPos = findBoatSkillSpawnPosition(level, state.origin, player, minion);
        if (spawnPos == null) {
            return false;
        }

        minion.setBaby(true);
        minion.setPersistenceRequired();
        minion.addTag(FIGHTER_TAG);
        minion.addTag(MINION_TAG);
        addOriginTag(minion, state.origin);
        applyMinionStats(minion);
        keepFighterSunSafe(minion);
        minion.moveTo(spawnPos.getX() + 0.5D, spawnPos.getY(), spawnPos.getZ() + 0.5D, player.getYRot(), 0.0F);
        minion.setTarget(player);

        if (!level.addFreshEntity(minion)) {
            return false;
        }

        state.minionIds.add(minion.getUUID());
        return true;
    }

    private static BlockPos findBoatSkillSpawnPosition(ServerLevel level, BlockPos origin, ServerPlayer player, Zombie minion) {
        BlockPos preferred = getPreferredBehindPlayerPosition(origin, player);
        BlockPos validPreferred = validateSpawnPosition(level, origin, minion, preferred);
        if (validPreferred != null) {
            return validPreferred;
        }

        for (int radius = 1; radius <= 8; radius++) {
            for (int xOffset = -radius; xOffset <= radius; xOffset++) {
                for (int zOffset = -radius; zOffset <= radius; zOffset++) {
                    if (Math.max(Math.abs(xOffset), Math.abs(zOffset)) != radius) {
                        continue;
                    }

                    BlockPos candidate = preferred.offset(xOffset, 0, zOffset);
                    BlockPos validCandidate = validateSpawnPosition(level, origin, minion, candidate);
                    if (validCandidate != null) {
                        return validCandidate;
                    }
                }
            }
        }

        BlockPos playerColumn = new BlockPos(player.blockPosition().getX(), origin.getY() + 1, player.blockPosition().getZ());
        for (int radius = 1; radius <= 12; radius++) {
            for (int xOffset = -radius; xOffset <= radius; xOffset++) {
                int zLimit = radius - Math.abs(xOffset);
                for (int zOffset = -zLimit; zOffset <= zLimit; zOffset++) {
                    BlockPos candidate = playerColumn.offset(xOffset, 0, zOffset);
                    BlockPos validCandidate = validateSpawnPosition(level, origin, minion, candidate);
                    if (validCandidate != null) {
                        return validCandidate;
                    }
                }
            }
        }

        return null;
    }

    private static BlockPos getPreferredBehindPlayerPosition(BlockPos origin, ServerPlayer player) {
        Vec3 lookAngle = player.getLookAngle();
        double xDirection = lookAngle.x;
        double zDirection = lookAngle.z;
        double horizontalLength = Math.sqrt(xDirection * xDirection + zDirection * zDirection);

        if (horizontalLength < 1.0E-4D) {
            float yawRadians = player.getYRot() * Mth.DEG_TO_RAD;
            xDirection = -Mth.sin(yawRadians);
            zDirection = Mth.cos(yawRadians);
            horizontalLength = 1.0D;
        }

        double distance = JuneFirstJinxSettings.BOAT_HIT_SKILL_SPAWN_DISTANCE;
        double x = player.getX() - xDirection / horizontalLength * distance;
        double z = player.getZ() - zDirection / horizontalLength * distance;
        return BlockPos.containing(x, origin.getY() + 1.0D, z);
    }

    private static BlockPos validateSpawnPosition(ServerLevel level, BlockPos origin, Zombie minion, BlockPos candidate) {
        BlockPos spawnPos = new BlockPos(candidate.getX(), origin.getY() + 1, candidate.getZ());
        if (!isInOpenArenaColumn(origin, spawnPos)) {
            return null;
        }

        if (!level.getBlockState(spawnPos.below()).is(Blocks.DEEPSLATE_BRICKS)
                || !level.getBlockState(spawnPos).isAir()
                || !level.getBlockState(spawnPos.above()).isAir()) {
            return null;
        }

        minion.moveTo(spawnPos.getX() + 0.5D, spawnPos.getY(), spawnPos.getZ() + 0.5D, 0.0F, 0.0F);
        return level.noCollision(minion) ? spawnPos : null;
    }

    private static void pruneMinions(ServerLevel level, ArenaState state) {
        Iterator<UUID> iterator = state.minionIds.iterator();
        while (iterator.hasNext()) {
            UUID minionId = iterator.next();
            Entity entity = level.getEntity(minionId);
            if (!(entity instanceof LivingEntity livingEntity) || !livingEntity.isAlive()) {
                iterator.remove();
            }
        }
    }

    private static void applyBossStats(Zombie zombie) {
        setAttribute(zombie, Attributes.MAX_HEALTH, JuneFirstJinxSettings.BOSS_MAX_HEALTH);
        setAttribute(zombie, Attributes.ATTACK_DAMAGE, JuneFirstJinxSettings.BOSS_ATTACK_DAMAGE);
        setAttribute(zombie, Attributes.MOVEMENT_SPEED, JuneFirstJinxSettings.BOSS_MOVEMENT_SPEED);
        zombie.setHealth((float) JuneFirstJinxSettings.BOSS_MAX_HEALTH);
    }

    private static void applyMinionStats(Zombie zombie) {
        setAttribute(zombie, Attributes.MAX_HEALTH, JuneFirstJinxSettings.MINION_MAX_HEALTH);
        setAttribute(zombie, Attributes.ATTACK_DAMAGE, JuneFirstJinxSettings.MINION_ATTACK_DAMAGE);
        setAttribute(zombie, Attributes.MOVEMENT_SPEED, JuneFirstJinxSettings.MINION_MOVEMENT_SPEED);
        zombie.setHealth((float) JuneFirstJinxSettings.MINION_MAX_HEALTH);
    }

    private static void setAttribute(LivingEntity entity, net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attribute, double value) {
        AttributeInstance instance = entity.getAttribute(attribute);
        if (instance != null) {
            instance.setBaseValue(value);
        }
    }

    private static void keepFighterSunSafe(LivingEntity entity) {
        entity.clearFire();
        entity.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 40, 0, false, false, false));
    }

    private static void setBossChannelingMovement(LivingEntity boss, boolean channeling) {
        setAttribute(boss, Attributes.MOVEMENT_SPEED, channeling ? 0.0D : JuneFirstJinxSettings.BOSS_MOVEMENT_SPEED);
    }

    private static void registerActiveArena(ServerLevel level, BlockPos origin, LivingEntity boss) {
        BlockPos immutableOrigin = origin.immutable();
        Map<BlockPos, ArenaState> arenas = ACTIVE_ARENAS.computeIfAbsent(level.dimension(), key -> new HashMap<>());
        ArenaState state = arenas.computeIfAbsent(immutableOrigin, ArenaState::new);
        state.bossId = boss.getUUID();
    }

    private static void unregisterActiveArena(ServerLevel level, BlockPos origin) {
        Map<BlockPos, ArenaState> active = ACTIVE_ARENAS.get(level.dimension());
        if (active == null) {
            return;
        }

        active.remove(origin);
        if (active.isEmpty()) {
            ACTIVE_ARENAS.remove(level.dimension());
        }
    }

    private static ArenaState getArenaState(ServerLevel level, BlockPos origin) {
        Map<BlockPos, ArenaState> active = ACTIVE_ARENAS.get(level.dimension());
        return active == null ? null : active.get(origin);
    }

    private static void addOriginTag(Entity entity, BlockPos origin) {
        entity.addTag(ORIGIN_TAG_PREFIX + origin.getX() + "," + origin.getY() + "," + origin.getZ());
    }

    private static BlockPos readOrigin(Set<String> tags) {
        for (String tag : tags) {
            if (tag.startsWith(ORIGIN_TAG_PREFIX)) {
                String[] parts = tag.substring(ORIGIN_TAG_PREFIX.length()).split(",");
                if (parts.length == 3) {
                    try {
                        return new BlockPos(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]), Integer.parseInt(parts[2]));
                    } catch (NumberFormatException ignored) {
                        return null;
                    }
                }
            }
        }

        return null;
    }

    private static boolean isJuneFirstJinxFighter(LivingEntity entity) {
        return entity.getTags().contains(FIGHTER_TAG);
    }

    private static boolean isInArenaColumn(BlockPos origin, BlockPos pos) {
        return Math.abs(pos.getX() - origin.getX()) + Math.abs(pos.getZ() - origin.getZ()) <= ARENA_RADIUS;
    }

    private static boolean isInOpenArenaColumn(BlockPos origin, BlockPos pos) {
        return Math.abs(pos.getX() - origin.getX()) + Math.abs(pos.getZ() - origin.getZ()) < ARENA_RADIUS;
    }

    private static boolean isWithinChunkLock(BlockPos first, BlockPos second) {
        ChunkPos firstChunk = new ChunkPos(first);
        ChunkPos secondChunk = new ChunkPos(second);
        return Math.abs(firstChunk.x - secondChunk.x) <= SUMMON_LOCK_CHUNK_RADIUS
                && Math.abs(firstChunk.z - secondChunk.z) <= SUMMON_LOCK_CHUNK_RADIUS;
    }

    private static void forEachArenaColumn(BlockPos origin, ArenaColumnConsumer consumer) {
        for (int xOffset = -ARENA_RADIUS; xOffset <= ARENA_RADIUS; xOffset++) {
            int zLimit = ARENA_RADIUS - Math.abs(xOffset);
            for (int zOffset = -zLimit; zOffset <= zLimit; zOffset++) {
                boolean boundary = Math.abs(xOffset) + Math.abs(zOffset) == ARENA_RADIUS;
                consumer.accept(origin.getX() + xOffset, origin.getZ() + zOffset, boundary);
            }
        }
    }

    @FunctionalInterface
    private interface ArenaColumnConsumer {
        void accept(int x, int z, boolean boundary);
    }

    private enum HalfHealthSkill {
        GROUND_SHOCK,
        DUCK_SWEEP
    }

    private record SavedRespawn(ResourceKey<Level> dimension, BlockPos position, float angle, boolean forced) {
    }

    private static final class ArenaState {
        private final BlockPos origin;
        private final ServerBossEvent bossEvent;
        private final Set<UUID> bossBarPlayerIds = new HashSet<>();
        private final Map<UUID, SavedRespawn> savedRespawns = new HashMap<>();
        private final Set<UUID> minionIds = new HashSet<>();
        private final Map<UUID, Long> nextBoatSkillTickByEntity = new HashMap<>();
        private UUID bossId;
        private boolean halfHealthSkillsUnlocked;
        private HalfHealthSkill activeHalfHealthSkill;
        private int activeHalfHealthSkillTicks;
        private int halfHealthSkillCooldownTicks;
        private boolean activeHalfHealthSkillDamageApplied;

        private ArenaState(BlockPos origin) {
            this.origin = origin;
            this.bossEvent = new ServerBossEvent(
                    Component.translatable("entity.hundredbossfight.junefirstjinx"),
                    JuneFirstJinxSettings.BOSS_BAR_COLOR,
                    JuneFirstJinxSettings.BOSS_BAR_OVERLAY);
        }

        private void addBossBarPlayer(ServerPlayer player) {
            this.bossEvent.addPlayer(player);
            this.bossBarPlayerIds.add(player.getUUID());
        }

        private void removeAllBossBarPlayers() {
            this.bossEvent.removeAllPlayers();
            this.bossBarPlayerIds.clear();
        }
    }

    private static final class SummoningSequence {
        private final BlockPos origin;
        private int ticks;
        private boolean titleSent;

        private SummoningSequence(BlockPos origin) {
            this.origin = origin;
        }

        private BlockPos origin() {
            return this.origin;
        }

        private boolean tick(ServerLevel level) {
            this.ticks++;

            if (this.ticks >= TOTAL_SUMMON_TICKS) {
                generate(level, this.origin);
                if (!spawnBoss(level, this.origin)) {
                    removeArena(level, this.origin);
                }
                return true;
            }

            if (this.ticks <= ASCENT_TICKS) {
                spawnAscendingBeamParticles(level);
                return false;
            }

            double currentRadius = getCurrentCurtainRadius();
            spawnCurtainParticles(level, currentRadius);
            affectCoveredPlayers(level, currentRadius, Math.min(WHITE_SCREEN_PACKET_TICKS, TOTAL_SUMMON_TICKS - this.ticks));

            if (!this.titleSent && this.ticks >= ASCENT_TICKS + EXPANSION_TICKS) {
                this.titleSent = true;
                sendTitle(level);
            }

            return false;
        }

        private double getCurrentCurtainRadius() {
            int expansionTick = Math.max(0, Math.min(this.ticks - ASCENT_TICKS, EXPANSION_TICKS));
            return CURTAIN_RADIUS * expansionTick / (double) EXPANSION_TICKS;
        }

        private void affectCoveredPlayers(ServerLevel level, double currentRadius, int whiteScreenTicks) {
            double currentRadiusSqr = currentRadius * currentRadius;
            for (ServerPlayer player : level.players()) {
                if (horizontalDistanceSqr(player, this.origin) <= currentRadiusSqr) {
                    player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, Math.max(2, whiteScreenTicks + 1), 10, false, false, false));
                    if (whiteScreenTicks > 0) {
                        PacketDistributor.sendToPlayer(player, new JuneFirstJinxWhiteScreenPayload(whiteScreenTicks));
                    }
                }
            }
        }

        private void sendTitle(ServerLevel level) {
            Component title = Component.translatable("entity.hundredbossfight.junefirstjinx")
                    .withStyle(style -> style.withColor(ChatFormatting.BLACK).withBold(false).withFont(TITLE_FONT));
            double fullRadiusSqr = CURTAIN_RADIUS * CURTAIN_RADIUS;
            for (ServerPlayer player : level.players()) {
                if (horizontalDistanceSqr(player, this.origin) <= fullRadiusSqr) {
                    player.connection.send(new ClientboundSetTitlesAnimationPacket(0, TITLE_TICKS, 0));
                    player.connection.send(new ClientboundSetTitleTextPacket(title));
                }
            }
        }

        private void spawnAscendingBeamParticles(ServerLevel level) {
            int maxY = level.getMaxBuildHeight() - 1;
            int minY = this.origin.getY() + 1;
            double ascentProgress = this.ticks / (double) ASCENT_TICKS;
            int currentTopY = minY + (int) ((maxY - minY) * ascentProgress);
            double centerY = (minY + currentTopY) / 2.0D;
            double ySpread = Math.max(1.0D, (currentTopY - minY) / 2.0D);

            level.sendParticles(ParticleTypes.END_ROD, this.origin.getX() + 0.5D, centerY, this.origin.getZ() + 0.5D, 90, 0.08D, ySpread, 0.08D, 0.0D);
        }

        private void spawnCurtainParticles(ServerLevel level, double currentRadius) {
            if (this.ticks % 2 != 0 || currentRadius < 1.0D) {
                return;
            }

            int maxY = level.getMaxBuildHeight() - 1;
            int minY = this.origin.getY() + 1;
            double centerY = (minY + maxY) / 2.0D;
            double ySpread = (maxY - minY) / 2.0D;
            int angleSteps = 96;

            for (int angleIndex = 0; angleIndex < angleSteps; angleIndex++) {
                double angle = Math.PI * 2.0D * angleIndex / angleSteps;
                double x = this.origin.getX() + 0.5D + Math.cos(angle) * currentRadius;
                double z = this.origin.getZ() + 0.5D + Math.sin(angle) * currentRadius;

                level.sendParticles(ParticleTypes.END_ROD, x, centerY, z, 24, 0.0D, ySpread, 0.0D, 0.0D);
            }
        }

        private static double horizontalDistanceSqr(ServerPlayer player, BlockPos origin) {
            double xDistance = player.getX() - (origin.getX() + 0.5D);
            double zDistance = player.getZ() - (origin.getZ() + 0.5D);
            return xDistance * xDistance + zDistance * zDistance;
        }
    }
}
