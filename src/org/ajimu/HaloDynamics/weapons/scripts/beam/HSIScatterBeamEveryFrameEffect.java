package org.ajimu.HaloDynamics.weapons.scripts.beam;

import com.fs.starfarer.api.combat.*;
import com.fs.starfarer.api.util.Misc;
import com.fs.starfarer.api.util.WeightedRandomPicker;
import org.lazywizard.lazylib.MathUtils;
import org.lazywizard.lazylib.VectorUtils;
import org.lazywizard.lazylib.combat.CombatUtils;
import org.lwjgl.util.vector.Vector2f;

import java.util.ArrayList;
import java.util.List;

/**
 * 使多开火点光束分别获取并持续追踪舰船目标。
 *
 * 每根子光束会保持当前目标，直到目标死亡、离开射程、进入相位状态或因其他原因不再合法。
 * 主武器 AI 使用所有有效子光束瞄点的均值中点，以兼顾各子光束的可用射界。
 */
public class HSIScatterBeamEveryFrameEffect implements EveryFrameWeaponEffectPlugin
{
    /** 子光束相对武器主体的最大转向速度。 */
    private static final float TURN_RATE = 20f;

    /** 各子光束当前持续追踪的舰船。 */
    private final List<ShipAPI> targets = new ArrayList<>();

    /** 各子光束在目标舰船上选中的武器锚点；null 表示瞄准舰船中心。 */
    private final List<WeaponAPI> targetAnchors = new ArrayList<>();

    /** 当前武器。 */
    private WeaponAPI weapon;

    /** 武器所属舰船。 */
    private ShipAPI source;

    /** 当前战斗引擎。 */
    private CombatEngineAPI engine;

    /**
     * 更新子光束目标、实时瞄点和各开火点角度。
     *
     * @param amount 距离上一帧经过的战斗时间
     * @param engine 当前战斗引擎
     * @param weapon 当前武器
     */
    @Override
    public void advance(float amount, CombatEngineAPI engine, WeaponAPI weapon)
    {
        if (engine.isPaused())
        {
            return;
        }

        this.engine = engine;
        this.weapon = weapon;
        if (source == null)
        {
            source = weapon.getShip();
        }

        weapon.ensureClonedSpec();
        int beamCount = getBeamCount(weapon);
        ensureStateSize(beamCount);

        float maxChange = TURN_RATE * amount;
        List<ShipAPI> legalCandidates = null;
        for (int i = 0; i < beamCount; i++)
        {
            if (!isTargetLegal(targets.get(i)))
            {
                clearTarget(i);
                ShipAPI shipTarget = source.getShipTarget();
                if (isTargetLegal(shipTarget))
                {
                    setTarget(i, shipTarget);
                }
                else
                {
                    if (legalCandidates == null)
                    {
                        legalCandidates = findLegalTargets();
                    }
                    pickTargetForSpecific(i, legalCandidates, null);
                }
            }

            CombatEntityAPI blockingEntity = getBlockingEntity(i);
            if (blockingEntity != null&&blockingEntity!=targets.get(i))
            {
                ShipAPI obstructedTarget = targets.get(i);
                clearTarget(i);
                if (blockingEntity instanceof ShipAPI && isTargetLegal((ShipAPI) blockingEntity))
                {
                    setTarget(i, (ShipAPI) blockingEntity);
                }
                else
                {
                    if (legalCandidates == null)
                    {
                        legalCandidates = findLegalTargets();
                    }
                    pickTargetForSpecific(i, legalCandidates, obstructedTarget);
                }
            }

            Vector2f aimLocation = getAimLocation(i);
            if (aimLocation != null)
            {
                turnBeamTowards(weapon, i, aimLocation, maxChange);
            }
        }
    }

    /**
     * 检查至少一根子光束是否持有合法目标。
     *
     * @return 至少存在一个合法目标时返回 true
     */
    public boolean hasLegalTarget()
    {
        for (ShipAPI target : targets)
        {
            if (isTargetLegal(target))
            {
                return true;
            }
        }
        return false;
    }

    /**
     * 判断舰船是否仍可由当前武器追踪。
     *
     * @param target 待检查舰船
     * @return 目标存活、可碰撞、未相位、位于射程和射界内时返回 true
     */
    private boolean isTargetLegal(ShipAPI target)
    {
        if (engine == null || weapon == null || source == null || target == null)
        {
            return false;
        }
        if (!engine.isEntityInPlay(target) || target.isExpired() || target.wasRemoved())
        {
            return false;
        }
        if (!target.isAlive() || target.isHulk() || target.isPhased() || !target.isTargetable())
        {
            return false;
        }
        if (target.getCollisionClass() == CollisionClass.NONE || target.getOwner() == source.getOwner())
        {
            return false;
        }

        float distanceToHull = Misc.getDistance(weapon.getLocation(), target.getLocation())
                - target.getCollisionRadius();
        return distanceToHull <= weapon.getRange()
                && Math.abs(weapon.distanceFromArc(target.getLocation())) <= 15f;
    }

    /**
     * 搜索当前射程和射界内的全部合法舰船目标。
     *
     * @return 当前可供子光束选择的合法舰船
     */
    private List<ShipAPI> findLegalTargets()
    {
        List<ShipAPI> legalTargets = new ArrayList<>();
        for (ShipAPI candidate : CombatUtils.getShipsWithinRange(weapon.getLocation(), weapon.getRange()))
        {
            if (isTargetLegal(candidate))
            {
                legalTargets.add(candidate);
            }
        }
        return legalTargets;
    }

    /**
     * 从本帧共享的合法候选中为指定子光束独立选择新目标。
     *
     * @param index 子光束索引
     * @param legalTargets 本帧已经验证的合法目标
     * @param excludedTarget 本次选择中必须排除的目标；不需要排除时为 null
     */
    private void pickTargetForSpecific(int index, List<ShipAPI> legalTargets, ShipAPI excludedTarget)
    {
        WeightedRandomPicker<ShipAPI> picker = new WeightedRandomPicker<>();
        for (ShipAPI candidate : legalTargets)
        {
            if (candidate != excludedTarget)
            {
                picker.add(candidate);
            }
        }
        if (!picker.isEmpty())
        {
            setTarget(index, picker.pick());
        }
    }

    /**
     * 获取挡在指定子光束与其追踪目标之间的当前实际命中实体。
     *
     * 多开火点光束同时存在时，通过光束起点与开火点的距离匹配对应关系，避免依赖未明确保证的列表顺序。
     *
     * @param index 子光束索引
     * @return 首先命中且并非当前追踪目标的实体；未被阻挡时返回 null
     */
    private CombatEntityAPI getBlockingEntity(int index)
    {
        if (index < 0 || index >= targets.size() || targets.get(index) == null)
        {
            return null;
        }

        List<BeamAPI> beams = weapon.getBeams();
        if (beams.size() != targets.size())
        {
            return null;
        }

        Vector2f firePoint = weapon.getFirePoint(index);
        BeamAPI matchingBeam = null;
        float shortestDistance = Float.MAX_VALUE;
        for (BeamAPI beam : beams)
        {
            float distance = Misc.getDistance(firePoint, beam.getFrom());
            if (distance < shortestDistance)
            {
                shortestDistance = distance;
                matchingBeam = beam;
            }
        }

        if (matchingBeam == null)
        {
            return null;
        }
        CombatEntityAPI damageTarget = matchingBeam.getDamageTarget();
        return damageTarget != null && !isPartOfTrackedTarget(damageTarget, targets.get(index))
                ? damageTarget
                : null;
    }

    /**
     * 判断实际命中实体是否属于当前追踪舰船本身。
     *
     * 空间站母体、模块及同一母体下的其他模块视为同一个目标，避免正常命中模块时错误触发阻挡切换。
     *
     * @param damageTarget 光束实际命中的实体
     * @param trackedTarget 子光束当前追踪的舰船
     * @return 实际命中实体属于当前目标整体时返回 true
     */
    private boolean isPartOfTrackedTarget(CombatEntityAPI damageTarget, ShipAPI trackedTarget)
    {
        if (damageTarget == trackedTarget)
        {
            return true;
        }
        if (!(damageTarget instanceof ShipAPI) || trackedTarget == null)
        {
            return false;
        }

        ShipAPI hitShip = (ShipAPI) damageTarget;
        ShipAPI hitParent = hitShip.getParentStation();
        ShipAPI trackedParent = trackedTarget.getParentStation();
        return hitParent == trackedTarget
                || trackedParent == hitShip
                || (hitParent != null && hitParent == trackedParent);
    }

    /**
     * 设置子光束目标，并在目标舰体中心和可用武器之间随机选择持续追踪锚点。
     *
     * @param index 子光束索引
     * @param target 新目标
     */
    private void setTarget(int index, ShipAPI target)
    {
        targets.set(index, target);
        targetAnchors.set(index, pickTargetAnchor(target));
    }

    /**
     * 为目标舰船选择一个武器锚点；返回 null 时子光束追踪舰船中心。
     *
     * @param target 目标舰船
     * @return 被选中的目标武器，或代表舰船中心的 null
     */
    private WeaponAPI pickTargetAnchor(ShipAPI target)
    {
        if (target == null || target.isFighter())
        {
            return null;
        }

        WeightedRandomPicker<WeaponAPI> picker = new WeightedRandomPicker<>();
        for (WeaponAPI targetWeapon : target.getAllWeapons())
        {
            if (!targetWeapon.isDecorative() && !targetWeapon.isDisabled())
            {
                picker.add(targetWeapon);
            }
        }

        // 舰船中心与每个可用武器锚点保持相同的初始抽取权重。
        picker.add(null);
        return picker.pick();
    }

    /**
     * 获取指定子光束当前帧的实时瞄点。
     *
     * @param index 子光束索引
     * @return 瞄点坐标副本；没有合法目标时返回 null
     */
    private Vector2f getAimLocation(int index)
    {
        if (index < 0 || index >= targets.size())
        {
            return null;
        }

        ShipAPI target = targets.get(index);
        if (!isTargetLegal(target))
        {
            return null;
        }

        WeaponAPI anchor = targetAnchors.get(index);
        if (anchor != null)
        {
            if (anchor.getShip() == target && !anchor.isDecorative() && !anchor.isDisabled())
            {
                return new Vector2f(anchor.getLocation());
            }
            targetAnchors.set(index, null);
        }
        return new Vector2f(target.getLocation());
    }

    /**
     * 清除指定子光束的目标及其瞄准锚点。
     *
     * @param index 子光束索引
     */
    private void clearTarget(int index)
    {
        targets.set(index, null);
        targetAnchors.set(index, null);
    }

    /**
     * 将指定子光束以受限速度转向实时瞄点。
     *
     * @param weapon 当前武器
     * @param index 子光束索引
     * @param aimLocation 当前瞄点
     * @param maxChange 本帧最大角度变化
     */
    private void turnBeamTowards(WeaponAPI weapon, int index, Vector2f aimLocation, float maxChange)
    {
        List<Float> angleOffsets = getAngleOffsets(weapon);
        if (index >= angleOffsets.size())
        {
            return;
        }

        float aimFacing = VectorUtils.getAngle(weapon.getFirePoint(index), aimLocation);
        float currentFacing = Misc.normalizeAngle(weapon.getCurrAngle() + angleOffsets.get(index));
        float change = MathUtils.getShortestRotation(currentFacing, aimFacing);
        change = Math.max(-maxChange, Math.min(maxChange, change));
        angleOffsets.set(index, angleOffsets.get(index) + change);
    }

    /**
     * 计算主武器 AI 的均值中点。只有当前仍合法的实时瞄点参与计算。
     *
     * @param weapon 当前武器
     * @return 所有有效瞄点的均值中点；没有目标时返回 null
     */
    public Vector2f getTargetLoc(WeaponAPI weapon)
    {
        Vector2f average = new Vector2f();
        int count = 0;
        for (int i = 0; i < targets.size(); i++)
        {
            Vector2f aimLocation = getAimLocation(i);
            if (aimLocation != null)
            {
                Vector2f.add(average, aimLocation, average);
                count++;
            }
        }

        if (count == 0)
        {
            return null;
        }
        average.scale(1f / count);
        return average;
    }

    /**
     * 获取主武器 AI 可报告的首个合法舰船目标。
     *
     * @return 首个合法目标；不存在时返回 null
     */
    public ShipAPI getTargetShip()
    {
        for (ShipAPI target : targets)
        {
            if (isTargetLegal(target))
            {
                return target;
            }
        }
        return null;
    }

    /**
     * 获取当前武器实际使用的子光束数量。
     *
     * @param weapon 当前武器
     * @return 可用开火点和角度偏移的共同数量
     */
    private int getBeamCount(WeaponAPI weapon)
    {
        if (weapon.getSlot().isHardpoint())
        {
            return Math.min(weapon.getSpec().getHardpointFireOffsets().size(),
                    weapon.getSpec().getHardpointAngleOffsets().size());
        }
        if (weapon.getSlot().isTurret())
        {
            return Math.min(weapon.getSpec().getTurretFireOffsets().size(),
                    weapon.getSpec().getTurretAngleOffsets().size());
        }
        return 0;
    }

    /**
     * 获取与当前装配类型对应的子光束角度偏移列表。
     *
     * @param weapon 当前武器
     * @return 硬点或炮塔角度偏移列表
     */
    private List<Float> getAngleOffsets(WeaponAPI weapon)
    {
        if (weapon.getSlot().isHardpoint())
        {
            return weapon.getSpec().getHardpointAngleOffsets();
        }
        return weapon.getSpec().getTurretAngleOffsets();
    }

    /**
     * 使目标与锚点状态数量匹配当前实际子光束数量。
     *
     * @param size 当前子光束数量
     */
    private void ensureStateSize(int size)
    {
        while (targets.size() < size)
        {
            targets.add(null);
            targetAnchors.add(null);
        }
        while (targets.size() > size)
        {
            targets.remove(targets.size() - 1);
            targetAnchors.remove(targetAnchors.size() - 1);
        }
    }
}
