package com.example.examplemod;

import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * 伏特加后劲：自定义状态效果，效果存续期间攻击伤害 +1。
 *
 * <p>为什么不用原版力量？原版力量 I 固定 +3 攻击伤害，数值写死在原版效果里，
 * 模组无法直接修改。要实现 +1，只能自己注册一个 MobEffect 并用属性修饰器实现。
 *
 * <p>1.21.1 API 提醒：{@code addAttributeModifier} 的第一个参数是
 * {@code Holder<Attribute>}（1.21.2+ 是裸 Attribute），第二个参数是 ResourceLocation。
 */
public class VodkaKickEffect extends MobEffect {

    /** 属性修饰器的唯一 id，用于区分其他来源的攻击伤害加成，必须全局唯一。 */
    public static final ResourceLocation MODIFIER_ID =
            ResourceLocation.fromNamespaceAndPath(ExampleMod.MODID, "vodka_kick");

    /**
     * @param category 效果类别：BENEFICIAL(有益/蓝图标)、HARMFUL(有害/红图标)、NEUTRAL(中性/紫图标)
     * @param color 效果粒子与图标的 RGB 颜色，0x... 格式；这里用淡金色
     */
    public VodkaKickEffect(MobEffectCategory category, int color) {
        super(category, color);

        // 挂上属性修饰器：给 ATTACK_DAMAGE 属性加 1.0 的固定值。
        // 参数依次为：
        //   1) Holder<Attribute>  — 要修改的属性，Attributes.ATTACK_DAMAGE 是攻击伤害
        //   2) ResourceLocation   — 修饰器唯一 id，防止与同属性其他加成冲突
        //   3) double amount      — 加成数值，1.0 即 +1 点攻击伤害
        //   4) Operation          — ADD_VALUE 表示直接加固定值（另有 ADD_MULTIPLIED_BASE/TOTAL 按倍率）
        // 效果到期后 Minecraft 会自动移除该修饰器，无需手动清理。
        Holder<Attribute> attackDamage = Attributes.ATTACK_DAMAGE;
        this.addAttributeModifier(attackDamage, MODIFIER_ID, 1.0, AttributeModifier.Operation.ADD_VALUE);
    }
}
