package com.example.examplemod;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

/**
 * 伏特加：一个自定义「可饮用物品」。
 *
 * <p>注意：这不是原版的 Potion 物品。原版药水依赖「酿造台 + PotionContents 数据组件」，
 * 而本物品是工作台合成的自制物品，所以正确做法是继承 Item 并覆写饮用相关方法，
 * 模拟原版药水「按住右键 → 饮用动画 → 喝完生效」的完整流程。
 *
 * <p>1.21.1 API 提醒（与 1.21.2+ 不同，写错会编译失败）：
 * <ul>
 *   <li>{@code use(...)} 返回 {@code InteractionResultHolder<ItemStack>}，不是 InteractionResult；</li>
 *   <li>力量效果常量叫 {@code MobEffects.DAMAGE_BOOST}，1.21.2+ 才改名为 STRENGTH；</li>
 *   <li>但本物品用的是自定义效果 VodkaKickEffect（+1 攻击伤害），不是原版力量（+3）。</li>
 *   <li>{@code getUseDuration} 带两个参数 (ItemStack, LivingEntity)。</li>
 * </ul>
 */
public class VodkaItem extends Item {

    /** 饮用所需时长，单位 tick（20 tick = 1 秒）。32 tick ≈ 1.6 秒，与原版药水一致。 */
    private static final int DRINK_DURATION_TICKS = 32;

    /** 自定义效果持续时间，单位 tick。200 tick = 10 秒。 */
    private static final int EFFECT_DURATION_TICKS = 200;

    /**
     * @param properties 物品基础属性，由注册处传入（如 stacksTo(1) 限制不可堆叠）。
     */
    public VodkaItem(Properties properties) {
        super(properties);
    }

    /**
     * 右键使用时触发：让玩家进入「使用物品」状态，而不是立刻生效。
     * 这样才有按住右键喝的动作和进度条，与原版药水行为一致。
     *
     * @param level 当前世界
     * @param player 使用该物品的玩家
     * @param hand 使用的手（主手/副手）
     * @return consume(...) 表示接管这次右键交互；参数必须是玩家手里的物品堆
     */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        // 新增功能：主手拿着伏特加、副手拿着打火石时，右键把主手伏特加点燃，
        // 转化为 ignited_vodka（不可堆叠），同时消耗打火石 1 点耐久。
        // 只处理主手，避免副手右键时也触发转化。
        if (hand == InteractionHand.MAIN_HAND
                && player.getItemInHand(InteractionHand.OFF_HAND).is(Items.FLINT_AND_STEEL)) {
            if (!level.isClientSide) {
                ItemStack ignited = new ItemStack(ExampleMod.IGNITED_VODKA.get());
                player.setItemInHand(InteractionHand.MAIN_HAND, ignited);

                // 打火石损耗 1 点耐久，归零时自动销毁
                ItemStack flint = player.getItemInHand(InteractionHand.OFF_HAND);
                flint.hurtAndBreak(1, player, net.minecraft.world.entity.EquipmentSlot.OFFHAND);
            }
            return InteractionResultHolder.consume(player.getItemInHand(hand));
        }

        // 普通情况：原逻辑，进入饮用状态
        // startUsingItem 会启动手持动画，并让 use 计时开始走
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(player.getItemInHand(hand));
    }

    /**
     * 返回饮用需要按住多少 tick。计时走满后 Minecraft 会自动调用 finishUsingItem。
     *
     * @param stack 正在使用的物品堆
     * @param entity 正在使用的实体（通常是玩家）
     * @return tick 数
     */
    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return DRINK_DURATION_TICKS;
    }

    /**
     * 使用时的手臂动画。DRINK = 仰头喝的姿势（原版药水/牛奶用的就是这个）。
     *
     * @param stack 正在使用的物品堆
     * @return 动画类型
     */
    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.DRINK;
    }

    /**
     * 饮用完成的回调：在这里真正施加效果。只应在服务端执行，避免客户端重复生效。
     *
     * @param stack 被使用的物品堆（返回值会替换玩家手里的物品，常用于消耗）
     * @param level 当前世界
     * @param livingEntity 饮用者（玩家或其他生物）
     * @return 处理后的物品堆；shrink(1) 消耗一个后把它返回即可
     */
    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity livingEntity) {
        if (!level.isClientSide) {
            // MobEffectInstance 构造参数：(效果 Holder, 持续 tick, 等级)
            // 这里施加自定义的 VODKA_KICK 效果（攻击伤害 +1），而非原版力量（+3）。
            // 等级 0 = I 级；DeferredHolder 本身就是 Holder<MobEffect>，可直接传入。
            livingEntity.addEffect(new MobEffectInstance(ExampleMod.VODKA_KICK, EFFECT_DURATION_TICKS, 0));

            // playSound 参数：(发声实体 null=给所有人听, x, y, z, 音效, 音源分类, 音量, 音调)
            level.playSound(null, livingEntity.getX(), livingEntity.getY(), livingEntity.getZ(),
                    SoundEvents.GENERIC_DRINK, SoundSource.PLAYERS, 1.0f, 1.0f);
        }

        // 创造模式不消耗物品；生存/冒险模式消耗一个
        if (livingEntity instanceof Player player && !player.getAbilities().instabuild) {
            stack.shrink(1);
        }
        return stack;
    }
}
