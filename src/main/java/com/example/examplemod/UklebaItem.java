package com.example.examplemod;

import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.level.Level;

/**
 * Ukleba：既是武器又是食物的双用途物品（独立实现，不继承 SwordItem）。
 *
 * <p>武器面：直接继承 Item，自己用 ItemAttributeModifiers 构造攻击伤害/速度修饰器，
 * 数值与原版铁剑一致（伤害 6 / 速度 1.6 / 耐久 250），但不依赖 SwordItem 类。
 *
 * <p>食物面：挂上原版 food 组件，这样物品提示框会显示营养条，且原版会自动处理
 * 右键进入食用动画（getUseAnimation/getUseDuration 由原版根据 food 组件实现）。
 * 但原版的进食流程 LivingEntity#eat 内部会 stack.consume(1) 把整件物品吃掉，
 * 与「只扣耐久、物品留着」冲突。解决：覆写 finishUsingItem 且不调用 super，
 * 手动补饥饿/饱和并扣耐久。
 *
 * <p>1.21.1 版本提醒：
 * <ul>
 *   <li>Item#use 返回 InteractionResultHolder&lt;ItemStack&gt;；</li>
 *   <li>扣耐久用 ItemStack#hurtAndBreak(int, LivingEntity, EquipmentSlot)；</li>
 *   <li>属性修饰器 id 用 ResourceLocation，操作类型 ADD_VALUE。</li>
 * </ul>
 */
public class UklebaItem extends Item {

    /** 攻击伤害修饰器 id，必须全局唯一，避免与其他加成冲突。 */
    private static final ResourceLocation ATTACK_DAMAGE_ID =
            ResourceLocation.fromNamespaceAndPath(ExampleMod.MODID, "ukleba_attack_damage");

    /** 攻击速度修饰器 id。 */
    private static final ResourceLocation ATTACK_SPEED_ID =
            ResourceLocation.fromNamespaceAndPath(ExampleMod.MODID, "ukleba_attack_speed");

    /** 攻击伤害加成：原版铁剑为 5（玩家基础 1 + 5 = 6 点伤害）。 */
    private static final double ATTACK_DAMAGE_BONUS = 5.0;

    /** 攻击速度加成：原版铁剑为 -2.4（玩家基础 4 - 2.4 = 1.6 次/秒）。 */
    private static final double ATTACK_SPEED_BONUS = -2.4;

    /** 基础耐久 = 铁剑的 250；10% 即 25 点，吃一次扣这么多耐久。 */
    private static final int DURABILITY_COST = 25;

    /**
     * @param properties 物品属性，须包含 food 组件（营养条）与 durability(250)
     */
    public UklebaItem(Properties properties) {
        super(properties);
    }

    /**
     * 构造与原版铁剑一致的攻击属性修饰器。
     *
     * <p>原版铁剑 = 攻击伤害 +5、攻击速度 -2.4，都作用于主手。
     * 通过 ItemAttributeModifiers.builder().add(属性, 修饰器, 装备槽组).build() 组装。
     *
     * @return 属性修饰器组件，交给 Item.Properties.attributes(...) 使用
     */
    public static ItemAttributeModifiers createIronSwordAttributes() {
        Holder<Attribute> attackDamage = Attributes.ATTACK_DAMAGE;
        Holder<Attribute> attackSpeed = Attributes.ATTACK_SPEED;

        return ItemAttributeModifiers.builder()
                // 参数：(属性 Holder, 修饰器, 生效装备槽组)
                // 修饰器参数：(唯一 id, 加成数值, 操作类型 ADD_VALUE=直接加固定值)
                .add(attackDamage,
                        new AttributeModifier(ATTACK_DAMAGE_ID, ATTACK_DAMAGE_BONUS,
                                AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND)
                .add(attackSpeed,
                        new AttributeModifier(ATTACK_SPEED_ID, ATTACK_SPEED_BONUS,
                                AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND)
                .build();
    }

    /**
     * 吃完的回调：手动补饥饿/饱和并扣耐久，物品本身不被吃掉。
     *
     * <p>刻意不调用 super.finishUsingItem()，因为父类会走 LivingEntity#eat 把物品 consume(1)。
     *
     * @param stack 被食用的物品堆
     * @param level 当前世界
     * @param livingEntity 食用者
     * @return 处理后的物品堆（耐久已扣除，归零时自动销毁）
     */
    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity livingEntity) {
        if (!level.isClientSide) {
            if (livingEntity instanceof Player player) {
                // 手动补饥饿值与饱和度，等价于吃下 3.6 个面包。
                // 直接从物品上的 food 组件读取，保证营养条显示值与实际生效值一致。
                FoodProperties food = stack.getFoodProperties(player);
                if (food != null) {
                    player.getFoodData().eat(food);
                }
            }

            // 播放吃东西音效：参数 (发声者 null=全场可听, x, y, z, 音效, 音源, 音量, 音调)
            level.playSound(null, livingEntity.getX(), livingEntity.getY(), livingEntity.getZ(),
                    SoundEvents.GENERIC_EAT, SoundSource.PLAYERS, 1.0f,
                    1.0f + (level.random.nextFloat() - level.random.nextFloat()) * 0.4f);

            // 消耗 10% 基础耐久。hurtAndBreak 在耐久归零时自动销毁物品并播放破坏音效。
            stack.hurtAndBreak(DURABILITY_COST, livingEntity, EquipmentSlot.MAINHAND);
        }
        return stack;
    }
}
