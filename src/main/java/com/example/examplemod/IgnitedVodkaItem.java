package com.example.examplemod;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * 点燃的伏特加：手持右键将其以投掷物轨迹扔出，命中后在半径 7 格范围点火。
 *
 * <p>行为参考原版 snowball（雪球）：播放投掷音效 → 服务端生成投掷物 →
 * 按玩家视角计算初速度 → 消耗一个物品。
 */
public class IgnitedVodkaItem extends Item {

    /** 投掷初速度，与原版雪球一致(1.5)。 */
    private static final float THROW_SPEED = 1.5f;

    /** 投掷散布，数值越大越不准，原版雪球为 1.0。 */
    private static final float THROW_INACCURACY = 1.0f;

    /**
     * @param properties 物品属性；注册处设置 stacksTo(1) 保证不可堆叠
     */
    public IgnitedVodkaItem(Properties properties) {
        super(properties);
    }

    /**
     * 右键：抛出点燃伏特加投掷物。
     *
     * @param level 当前世界
     * @param player 玩家
     * @param hand 使用的手
     * @return sidedSuccess，服务端成功、客户端消耗动画
     */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);

        // 投掷音效：参数 (发声者 null, x, y, z, 音效, 音源, 音量, 音调)
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.SNOWBALL_THROW, SoundSource.NEUTRAL, 0.5f,
                0.4f / (level.getRandom().nextFloat() * 0.4f + 0.8f));

        if (!level.isClientSide) {
            // 生成投掷物实体，传入玩家作为投掷者（决定初始位置与碰撞豁免）
            IgnitedVodkaProjectile projectile = new IgnitedVodkaProjectile(level, player);
            projectile.setItem(stack);
            // 按玩家俯仰角/偏航角设定飞行方向：参数 (实体, xRot, yRot, 侧向偏移, 速度, 散布)
            projectile.shootFromRotation(player, player.getXRot(), player.getYRot(),
                    0.0f, THROW_SPEED, THROW_INACCURACY);
            level.addFreshEntity(projectile);
        }

        // 消耗一个物品（创造模式不消耗由 consume 内部处理；这里手动 shrink 更直观）
        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }
}
