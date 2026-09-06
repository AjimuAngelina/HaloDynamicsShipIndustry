package org.ajimu.HaloDynamics.ai.HSIWeaponAI;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.AutofireAIPlugin;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.MissileAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.util.IntervalUtil;
import org.ajimu.HaloDynamics.ai.HSIPDCoordinator;
import org.ajimu.HaloDynamics.ai.HSIPDCoordinator.Profile;
import org.ajimu.HaloDynamics.ai.HSIPDCoordinator.TargetSolution;
import org.lazywizard.lazylib.MathUtils;
import org.lazywizard.lazylib.VectorUtils;
import org.lwjgl.util.vector.Vector2f;

/**
 * “二象性”弹炮一体系统的机炮开火 AI。
 *
 * <p>机炮只在共享火控中申请战机和低优先级护卫舰目标；内置防空导弹由武器效果独立申请导弹或
 * 战机目标，因此两部分火力不会被迫浪费在同一目标上。</p>
 */
public class HSIDualityAI implements AutofireAIPlugin
{
    /** 被控制的二象性武器。 */
    private final WeaponAPI weapon;

    /** 武器所在舰船。 */
    private final ShipAPI ship;

    /** 目标扫描节流。 */
    private final IntervalUtil scanTimer = new IntervalUtil(0.05f, 0.12f);

    /** 当前战斗引擎。 */
    private CombatEngineAPI engine;

    /** 当前战斗的共享防空协调器。 */
    private HSIPDCoordinator coordinator;

    /** 当前机炮目标。 */
    private ShipAPI targetShip;

    /** 当前预测瞄准点。 */
    private Vector2f targetLocation;

    /** 当前是否请求开火。 */
    private boolean shouldFire;

    /**
     * 创建二象性机炮 AI。
     *
     * @param weapon 被控制的武器
     */
    public HSIDualityAI(WeaponAPI weapon)
    {
        this.weapon = weapon;
        this.ship = weapon.getShip();
        this.engine = Global.getCombatEngine();
        this.coordinator = HSIPDCoordinator.getInstance();
    }

    /**
     * 更新机炮目标与开火状态。
     *
     * @param amount 本帧时间
     */
    @Override
    public void advance(float amount)
    {
        shouldFire = false;
        if (engine != Global.getCombatEngine())
        {
            engine = Global.getCombatEngine();
            coordinator = HSIPDCoordinator.getInstance();
        }
        if (engine.isPaused() || weapon.isDisabled() || !ship.isAlive()
                || ship.getFluxTracker().isOverloadedOrVenting() || ship.getFluxLevel() > 0.9f)
        {
            return;
        }

        scanTimer.advance(amount);
        if (!scanTimer.intervalElapsed())
        {
            return;
        }

        TargetSolution solution = coordinator.acquireTarget(weapon, Profile.DUALITY_GUN);
        if (solution == null || !(solution.getTarget() instanceof ShipAPI))
        {
            targetShip = null;
            targetLocation = null;
            return;
        }
        targetShip = (ShipAPI) solution.getTarget();
        targetLocation = solution.getAimPoint();
        shouldFire = true;
    }

    /** @return 机炮对准当前目标时返回 true */
    @Override
    public boolean shouldFire()
    {
        if (!shouldFire || targetLocation == null || targetShip == null)
        {
            return false;
        }
        float desiredAngle = VectorUtils.getAngleStrict(weapon.getFirePoint(0), targetLocation);
        float error = Math.abs(MathUtils.getShortestRotation(weapon.getCurrAngle(), desiredAngle));
        return error <= 0.75f || weapon.getSlot().isHardpoint();
    }

    /** 停止自动开火，直到下一次扫描。 */
    @Override
    public void forceOff()
    {
        shouldFire = false;
    }

    /** @return 当前预测瞄准点 */
    @Override
    public Vector2f getTarget()
    {
        return targetLocation == null ? null : new Vector2f(targetLocation);
    }

    /** @return 当前机炮目标 */
    @Override
    public ShipAPI getTargetShip()
    {
        return targetShip;
    }

    /** @return 被控制的二象性武器 */
    @Override
    public WeaponAPI getWeapon()
    {
        return weapon;
    }

    /** @return 机炮不直接选择导弹，因此始终返回 null */
    @Override
    public MissileAPI getTargetMissile()
    {
        return null;
    }
}
