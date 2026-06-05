package com.emanon.hundredboss;

import org.slf4j.Logger;

import com.emanon.hundredboss.block.JuneFirstJinxAltarBlock;
import com.emanon.hundredboss.boss.JuneFirstJinxArena;
import com.emanon.hundredboss.network.HundredBossFightNetwork;
import com.mojang.logging.LogUtils;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

// The value here should match an entry in the META-INF/neoforge.mods.toml file
@Mod(HundredBossFight.MODID)
public class HundredBossFight {
    // Define mod id in a common place for everything to reference
    public static final String MODID = "hundredbossfight";
    // Directly reference a slf4j logger
    public static final Logger LOGGER = LogUtils.getLogger();
    // Create a Deferred Register to hold Blocks which will all be registered under the "hundredbossfight" namespace
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MODID);
    // Create a Deferred Register to hold Items which will all be registered under the "hundredbossfight" namespace
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MODID);
    // Create a Deferred Register to hold CreativeModeTabs which will all be registered under the "hundredbossfight" namespace
    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);

    public static final DeferredBlock<JuneFirstJinxAltarBlock> JUNEFIRSTJINX_ALTAR = BLOCKS.registerBlock("junefirstjinx_altar", JuneFirstJinxAltarBlock::new, BlockBehaviour.Properties.of()
            .mapColor(MapColor.WOOD)
            .strength(2.5F)
            .sound(SoundType.WOOD)
            .noOcclusion());
    public static final DeferredItem<BlockItem> JUNEFIRSTJINX_ALTAR_ITEM = ITEMS.registerSimpleBlockItem("junefirstjinx_altar", JUNEFIRSTJINX_ALTAR);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> HUNDRED_BOSS_TAB = CREATIVE_MODE_TABS.register("hundred_boss_tab", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.hundredbossfight"))
            .withTabsBefore(CreativeModeTabs.COMBAT)
            .icon(() -> JUNEFIRSTJINX_ALTAR_ITEM.get().getDefaultInstance())
            .displayItems((parameters, output) -> {
                output.accept(JUNEFIRSTJINX_ALTAR_ITEM.get());
            }).build());

    // The constructor for the mod class is the first code that is run when your mod is loaded.
    // FML will recognize some parameter types like IEventBus or ModContainer and pass them in automatically.
    public HundredBossFight(IEventBus modEventBus, ModContainer modContainer) {
        // Register the commonSetup method for modloading
        modEventBus.addListener(this::commonSetup);
        modEventBus.addListener(this::registerPayloadHandlers);

        // Register the Deferred Register to the mod event bus so blocks get registered
        BLOCKS.register(modEventBus);
        // Register the Deferred Register to the mod event bus so items get registered
        ITEMS.register(modEventBus);
        // Register the Deferred Register to the mod event bus so tabs get registered
        CREATIVE_MODE_TABS.register(modEventBus);

        // Register ourselves for server and other game events we are interested in.
        // Note that this is necessary if and only if we want *this* class (HundredBossFight) to respond directly to events.
        // Do not add this line if there are no @SubscribeEvent-annotated functions in this class, like onServerStarting() below.
        NeoForge.EVENT_BUS.register(this);

        // Register the item to a creative tab
        modEventBus.addListener(this::addCreative);

        // Register our mod's ModConfigSpec so that FML can create and load the config file for us
        modContainer.registerConfig(ModConfig.Type.COMMON, Config.SPEC);
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        // Some common setup code
        LOGGER.info("HELLO FROM COMMON SETUP");

        if (Config.LOG_DIRT_BLOCK.getAsBoolean()) {
            LOGGER.info("DIRT BLOCK >> {}", BuiltInRegistries.BLOCK.getKey(Blocks.DIRT));
        }

        LOGGER.info("{}{}", Config.MAGIC_NUMBER_INTRODUCTION.get(), Config.MAGIC_NUMBER.getAsInt());

        Config.ITEM_STRINGS.get().forEach((item) -> LOGGER.info("ITEM >> {}", item));
    }

    // Add the example block item to the building blocks tab
    private void addCreative(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.BUILDING_BLOCKS) {
            event.accept(JUNEFIRSTJINX_ALTAR_ITEM);
        }
    }

    @SubscribeEvent
    public void onLivingDeath(LivingDeathEvent event) {
        JuneFirstJinxArena.removeArenaForBoss(event.getEntity());
    }

    @SubscribeEvent
    public void onLivingDamagePost(LivingDamageEvent.Post event) {
        JuneFirstJinxArena.handleBoatHitSkill(event);
    }

    @SubscribeEvent
    public void onLivingExperienceDrop(LivingExperienceDropEvent event) {
        if (JuneFirstJinxArena.isJuneFirstJinxMinion(event.getEntity())) {
            event.setDroppedExperience(0);
        }
    }

    @SubscribeEvent
    public void onEntityJoinLevel(EntityJoinLevelEvent event) {
        if (event.getEntity() instanceof LivingEntity livingEntity) {
            JuneFirstJinxArena.registerArenaForLoadedBoss(livingEntity);
        }
    }

    @SubscribeEvent
    public void onEntityTickPost(EntityTickEvent.Post event) {
        JuneFirstJinxArena.tickFighterEntity(event.getEntity());
    }

    @SubscribeEvent
    public void onServerTick(ServerTickEvent.Post event) {
        JuneFirstJinxArena.tickSummons(event.getServer());
    }

    @SubscribeEvent
    public void onBlockBreak(BlockEvent.BreakEvent event) {
        if (event.getLevel() instanceof Level level
                && JuneFirstJinxArena.isProtectedArenaPosition(level, event.getPos())
                && !event.getPlayer().isCreative()) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public void onBlockPlace(BlockEvent.EntityPlaceEvent event) {
        if (event.getLevel() instanceof Level level
                && JuneFirstJinxArena.isProtectedArenaPosition(level, event.getPos())
                && !canModifyProtectedArena(event.getEntity())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public void onMultiBlockPlace(BlockEvent.EntityMultiPlaceEvent event) {
        if (!(event.getLevel() instanceof Level level) || canModifyProtectedArena(event.getEntity())) {
            return;
        }

        if (event.getReplacedBlockSnapshots().stream().anyMatch(snapshot -> JuneFirstJinxArena.isProtectedArenaPosition(level, snapshot.getPos()))) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public void onFluidPlaceBlock(BlockEvent.FluidPlaceBlockEvent event) {
        if (event.getLevel() instanceof Level level && JuneFirstJinxArena.isProtectedArenaPosition(level, event.getPos())) {
            event.setCanceled(true);
        }
    }

    private void registerPayloadHandlers(RegisterPayloadHandlersEvent event) {
        HundredBossFightNetwork.register(event);
    }

    private static boolean canModifyProtectedArena(Entity entity) {
        return entity instanceof Player player && player.isCreative();
    }

    // You can use SubscribeEvent and let the Event Bus discover methods to call
    @SubscribeEvent
    public void onServerStarting(ServerStartingEvent event) {
        // Do something when the server starts
        LOGGER.info("HELLO from server starting");
    }
}
