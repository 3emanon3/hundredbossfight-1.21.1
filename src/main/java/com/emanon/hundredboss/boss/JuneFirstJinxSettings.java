package com.emanon.hundredboss.boss;

import net.minecraft.world.BossEvent;

public final class JuneFirstJinxSettings {
    public static final double BOSS_MAX_HEALTH = 150.0D;
    public static final double BOSS_ATTACK_DAMAGE = 2.0D;
    public static final double BOSS_MOVEMENT_SPEED = 0.30D;

    public static final double MINION_MAX_HEALTH = 20.0D;
    public static final double MINION_ATTACK_DAMAGE = 1.0D;
    public static final double MINION_MOVEMENT_SPEED = 0.27D;

    public static final int BOAT_HIT_SKILL_COOLDOWN_TICKS = 40;
    public static final double BOAT_HIT_SKILL_SPAWN_DISTANCE = 2.0D;
    public static final int BOAT_HIT_SKILL_MINION_CAP = 20;

    public static final int HALF_HEALTH_SKILL_INTERVAL_TICKS = 100;
    public static final int HALF_HEALTH_SKILL_BLACK_WARNING_TICKS = 20;
    public static final int HALF_HEALTH_SKILL_RED_WARNING_TICKS = 3;
    public static final float HALF_HEALTH_SKILL_DAMAGE = 10.0F;
    public static final int HALF_HEALTH_SKILL_BLACK_PARTICLES_PER_TICK = 120;
    public static final int HALF_HEALTH_SKILL_RED_PARTICLES_PER_TICK = 180;
    public static final double DUCK_SWEEP_PARTICLE_HEIGHT_ABOVE_FLOOR = 1.62D;
    public static final double DUCK_SWEEP_DAMAGE_MIN_HEIGHT_ABOVE_FLOOR = 1.55D;
    public static final double DUCK_SWEEP_DAMAGE_MAX_HEIGHT_ABOVE_FLOOR = 1.75D;

    public static final BossEvent.BossBarColor BOSS_BAR_COLOR = BossEvent.BossBarColor.PINK;
    public static final BossEvent.BossBarOverlay BOSS_BAR_OVERLAY = BossEvent.BossBarOverlay.NOTCHED_20;

    private JuneFirstJinxSettings() {
    }
}
