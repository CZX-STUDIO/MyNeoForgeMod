package com.example.examplemod;

import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

// The value here should match an entry in the META-INF/neoforge.mods.toml file
@Mod(ExampleMod.MODID)
public class ExampleMod {
    // Define mod id in a common place for everything to reference
    public static final String MODID = "examplemod";
    // Directly reference a slf4j logger
    public static final Logger LOGGER = LogUtils.getLogger();
    // Create a Deferred Register to hold Blocks which will all be registered under the "examplemod" namespace
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MODID);
    // Create a Deferred Register to hold Items which will all be registered under the "examplemod" namespace
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MODID);
    // Create a Deferred Register to hold CreativeModeTabs which will all be registered under the "examplemod" namespace
    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);
    // 状态效果注册器：用于注册自定义的「伏特加后劲」效果（攻击伤害 +1）
    public static final DeferredRegister<MobEffect> MOB_EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, MODID);
    // 实体类型注册器：用于注册点燃伏特加的投掷物实体
    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES = DeferredRegister.create(Registries.ENTITY_TYPE, MODID);

    // Creates a new Block with the id "examplemod:example_block", combining the namespace and path
    public static final DeferredBlock<Block> EXAMPLE_BLOCK = BLOCKS.registerSimpleBlock("example_block", BlockBehaviour.Properties.of().mapColor(MapColor.STONE));
    // Creates a new BlockItem with the id "examplemod:example_block", combining the namespace and path
    public static final DeferredItem<BlockItem> EXAMPLE_BLOCK_ITEM = ITEMS.registerSimpleBlockItem("example_block", EXAMPLE_BLOCK);

    // Creates a new food item with the id "examplemod:example_id", nutrition 1 and saturation 2
    public static final DeferredItem<Item> EXAMPLE_ITEM = ITEMS.registerSimpleItem("example_item", new Item.Properties().food(new FoodProperties.Builder()
            .alwaysEdible().nutrition(1).saturationModifier(2f).build()));

    // 压缩面包：吃 1 个等价于吃 6 个原版面包。
    // 原版面包 FoodProperties 为 nutrition=5、saturationModifier=0.6f，
    // 故 6 个面包 = 30 点饥饿值 + 相同比例的饱和度（30 * 0.6f * 2 = 36 点隐藏饱和度）。
    public static final DeferredItem<Item> COMPRESSED_BREAD = ITEMS.registerSimpleItem(
            "compressed_bread",                 // 注册名 → 完整 id 为 examplemod:compressed_bread
            new Item.Properties()               // 物品基础属性构建器（堆叠上限、耐久、稀有度等都在这里配）
                    .food(new FoodProperties.Builder()   // 声明这是可食用物品，并配置食物属性
                            // nutrition：恢复的饥饿值（半鸡腿为单位，20=满饱食度）。
                            // 这里填 30 = 6 个面包(5)×6，注意可以超过 20，超出部分转化为“过量填充”。
                            .nutrition(30)
                            // saturationModifier：隐藏饱和度倍率，实际饱和度 = nutrition × 倍率 × 2。
                            // 保持面包的 0.6f，使 30 饥饿对应的饱和度与 6 个面包完全一致。
                            .saturationModifier(0.6f)
                            // build()：结束食物属性配置，生成不可变 FoodProperties 传给 .food(...)
                            .build()));

    // 伏特加：自定义可饮用物品，喝下获得「伏特加后劲」效果 10 秒（攻击伤害 +1）。
    // ITEMS.register 是通用注册方法，接收一个 Supplier 工厂来构造自定义 Item 子类；
    // stacksTo(1) 把堆叠上限设为 1（药水惯例，避免一次堆叠被当作多份饮用）。
    public static final DeferredItem<VodkaItem> VODKA = ITEMS.register(
            "vodka",                                  // 注册名 → 完整 id 为 examplemod:vodka
            () -> new VodkaItem(new Item.Properties()
                    .stacksTo(1)                      // 堆叠上限 1
                    // craftRemainder：该物品被用于合成时「返还」的物品。
                    // 参数 Items.GLASS_BOTTLE = 合成消耗伏特加后，在原网格留下一个空玻璃瓶。
                    // 这与原版牛奶桶合成蛋糕后返还桶是同一机制，写在物品属性上而非配方 JSON 里。
                    .craftRemainder(Items.GLASS_BOTTLE)));

    // 点燃的伏特加：由「主手伏特加 + 副手打火石」右键转化而来，手持右键可投掷，
    // 落地后在半径 7 格范围点火。stacksTo(1) 保证不可堆叠。
    public static final DeferredItem<IgnitedVodkaItem> IGNITED_VODKA = ITEMS.register(
            "ignited_vodka",
            () -> new IgnitedVodkaItem(new Item.Properties().stacksTo(1)));

    // 点燃伏特加的投掷物实体：MISC 类别（无 AI、无生物属性），碰撞箱 0.25×0.25。
    public static final DeferredHolder<EntityType<?>, EntityType<IgnitedVodkaProjectile>> IGNITED_VODKA_PROJECTILE =
            ENTITY_TYPES.register("ignited_vodka_projectile", () -> EntityType.Builder.<IgnitedVodkaProjectile>of(
                            IgnitedVodkaProjectile::new, MobCategory.MISC)  // 显式类型实参，避免泛型推断失败
                    .sized(0.25f, 0.25f)                                 // 宽/高，同雪球
                    .clientTrackingRange(4)                              // 客户端同步距离
                    .updateInterval(10)                                  // 位置更新频率(tick)
                    .build("ignited_vodka_projectile"));                 // 实体注册名

    // Ukleba：武器 + 食物双用途，独立实现（不继承 SwordItem）。
    // 属性由 UklebaItem.createIronSwordAttributes() 自行构造，数值等同原版铁剑（伤害6/速度1.6）。
    public static final DeferredItem<UklebaItem> UKLEBA = ITEMS.register(
            "ukleba",
            () -> new UklebaItem(new Item.Properties()
                    .durability(250)                                    // 基础耐久 250，同铁剑
                    .attributes(UklebaItem.createIronSwordAttributes())  // 武器属性：伤害6/速度1.6
                    // 挂 food 组件：物品提示框会显示营养条，右键自动进入食用动画。
                    // 营养 18 / 饱和倍率 0.6f = 3.6 个原版面包。
                    // alwaysEdible()：饱食度满时也能吃（否则原版会拒绝，无法扣耐久）。
                    .food(new FoodProperties.Builder()
                            .nutrition(18)
                            .saturationModifier(0.6f)
                            .alwaysEdible()
                            .build())));

    // 勒巴胚胎：纯材料物品，无任何使用效果。
    // registerSimpleItem 适合这种「只是个东西」的物品：不需要自定义类，只用基础属性。
    public static final DeferredItem<Item> LEBA_EMBRYO = ITEMS.registerSimpleItem("leba_embryo");

    // 伏特加后劲：自定义效果，攻击伤害 +1（原版力量 I 是 +3，不符合需求）
    // BENEFICIAL = 有益效果，图标为蓝色；0xE8D8A0 = 淡金色粒子
    public static final DeferredHolder<MobEffect, VodkaKickEffect> VODKA_KICK =
            MOB_EFFECTS.register("vodka_kick", () -> new VodkaKickEffect(MobEffectCategory.BENEFICIAL, 0xE8D8A0));

    // Creates a creative tab with the id "examplemod:example_tab" for the example item, that is placed after the combat tab
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> EXAMPLE_TAB = CREATIVE_MODE_TABS.register("example_tab", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.examplemod")) //The language key for the title of your CreativeModeTab
            .withTabsBefore(CreativeModeTabs.COMBAT)
            .icon(() -> EXAMPLE_ITEM.get().getDefaultInstance())
            .displayItems((parameters, output) -> {
                // output.accept(EXAMPLE_ITEM.get());// Add the example item to the tab. For your own tabs, this method is preferred over the event
                output.accept(COMPRESSED_BREAD.get()); // 把压缩面包也放进自定义创造标签页，方便调试时直接拿取
                output.accept(VODKA.get()); // 伏特加也放进自定义创造标签页
                output.accept(LEBA_EMBRYO.get()); // 勒巴胚胎材料放进自定义创造标签页
                output.accept(UKLEBA.get()); // ukleba 双用途物品放进自定义创造标签页
                // output.accept(IGNITED_VODKA.get()); // 点燃的伏特加（也可直接拿投掷）
            }).build());

    // The constructor for the mod class is the first code that is run when your mod is loaded.
    // FML will recognize some parameter types like IEventBus or ModContainer and pass them in automatically.
    public ExampleMod(IEventBus modEventBus, ModContainer modContainer) {
        // Register the commonSetup method for modloading
        modEventBus.addListener(this::commonSetup);

        // Register the Deferred Register to the mod event bus so blocks get registered
        BLOCKS.register(modEventBus);
        // Register the Deferred Register to the mod event bus so items get registered
        ITEMS.register(modEventBus);
        // Register the Deferred Register to the mod event bus so tabs get registered
        CREATIVE_MODE_TABS.register(modEventBus);
        // Register the Deferred Register to the mod event bus so mob effects get registered
        MOB_EFFECTS.register(modEventBus);
        // Register the Deferred Register to the mod event bus so entity types get registered
        ENTITY_TYPES.register(modEventBus);

        // Register ourselves for server and other game events we are interested in.
        // Note that this is necessary if and only if we want *this* class (ExampleMod) to respond directly to events.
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
            event.accept(EXAMPLE_BLOCK_ITEM);
        }
    }

    // You can use SubscribeEvent and let the Event Bus discover methods to call
    @SubscribeEvent
    public void onServerStarting(ServerStartingEvent event) {
        // Do something when the server starts
        LOGGER.info("HELLO from server starting");
    }
}
