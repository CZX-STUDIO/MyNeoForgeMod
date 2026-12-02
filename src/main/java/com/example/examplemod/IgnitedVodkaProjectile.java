package com.example.examplemod;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.phys.HitResult;

/**
 * 点燃的伏特加投掷物：被抛出后沿抛物线飞行，命中时以命中点为中心，
 * 在半径 7 格的水平圆盘范围内点燃地表，允许相对命中点一格的高度落差。
 *
 * <p>继承 ThrowableItemProjectile 是为了复用原版投掷物的物品外观、重力与碰撞逻辑。
 * 点火逻辑写在 onHit 里，命中方块、实体或地面都会触发。
 */
public class IgnitedVodkaProjectile extends ThrowableItemProjectile {

    /** 点火半径，单位格。以命中点为中心的水平圆盘范围。 */
    private static final int FIRE_RADIUS = 3;

    /** 允许的垂直落差，单位格。只在命中点 y ± 此值内寻找地表。 */
    private static final int HEIGHT_TOLERANCE = 1;

    /** 第一个构造：实体类型 + 世界，供 EntityType 反序列化时调用。 */
    public IgnitedVodkaProjectile(EntityType<IgnitedVodkaProjectile> type, Level level) {
        super(type, level);
    }

    /** 第二个构造：带投掷者，抛出时使用。 */
    public IgnitedVodkaProjectile(Level level, LivingEntity thrower) {
        super(ExampleMod.IGNITED_VODKA_PROJECTILE.get(), thrower, level);
    }

    /**
     * 投掷物携带的默认物品，用于渲染外观。返回点燃伏特加本体。
     */
    @Override
    protected Item getDefaultItem() {
        return ExampleMod.IGNITED_VODKA.get();
    }

    /**
     * 命中回调：命中任意目标（方块/实体/地面）时触发范围点火。
     *
     * <p>只在服务端执行，避免客户端重复放置方块。
     *
     * @param result 命中结果，携带命中位置
     */
    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (!level().isClientSide) {
            igniteArea(BlockPos.containing(result.getLocation()));
        }
        // 命中后销毁投掷物，防止继续存在
        discard();
    }

    /**
     * 以 center 为中心，在水平半径 FIRE_RADIUS 的圆盘范围内点燃地表。
     *
     * <p>水平方向：dx² + dz² ≤ r²，形成一个半径 7 的圆盘，而不是球形。
     * 垂直方向：对每个 (x,z) 列，只在 center.y ± HEIGHT_TOLERANCE 的范围内尝试，
     * 找到第一个可放火的位置（即地表）就停下，每个格子只放一层火。这样地形有
     * 一格以内起伏时火仍贴着地面，而不会钻到地下或飘在空中。
     *
     * <p>可放火由原版 BaseFireBlock.canBePlacedAt 判断，避免在虚空或不可燃面上点火。
     *
     * @param center 命中点对应的方块坐标
     */
    private void igniteArea(BlockPos center) {
        int r = FIRE_RADIUS;
        int tol = HEIGHT_TOLERANCE;

        // 遍历水平方形区域，用距离平方过滤成圆盘
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                if (dx * dx + dz * dz > r * r) {
                    continue;
                }

                // 从上往下找第一个可放火的地表，找到即停止（每列只放一层）
                // dy 从 +tol 递减到 -tol，优先贴着较高的一侧
                for (int dy = tol; dy >= -tol; dy--) {
                    BlockPos target = center.offset(dx, dy, dz);
                    if (BaseFireBlock.canBePlacedAt(level(), target, net.minecraft.core.Direction.UP)) {
                        level().setBlockAndUpdate(target, BaseFireBlock.getState(level(), target));
                        break;
                    }
                }
            }
        }
    }
}
