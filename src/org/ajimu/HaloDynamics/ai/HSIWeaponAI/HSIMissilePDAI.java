package org.ajimu.HaloDynamics.ai.HSIWeaponAI;

import java.util.ArrayList;
import java.util.List;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.AutofireAIPlugin;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.GuidedMissileAI;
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
 * 近程防空导弹开火 AI。
 *
 * <p>目标选择由阵营共享防空协调器完成，本类只维护单发射器的并发制导上限、瞄准和射弹交接。</p>
 */
public class HSIMissilePDAI implements AutofireAIPlugin
{
    /** 兼容旧预计伤害记录使用的数据键。 */
    public static final String DATA_KEY = "HSIThreatSharedData";

    /** 被控制的武器。 */
    protected final WeaponAPI weapon;

    /** 武器所在舰船。 */
    protected final ShipAPI ship;

    /** 当前战斗引擎。 */
    protected CombatEngineAPI engine;

    /** 当前战斗的共享防空协调器。 */
    protected HSIPDCoordinator coordinator;

    /** 此开火 AI 使用的目标评分用途。 */
    protected final Profile profile;

    /** 当前仍在飞行的本发射器导弹。 */
    protected final List<MissileAPI> guidingMissiles = new ArrayList<>();

    /** 目标扫描节流。 */
    protected final IntervalUtil scanTimer;

    /** 本发射器允许同时引导的导弹数量。 */
    protected final int maxGuidedMissiles;

    /** 炮塔允许开火的角度误差。 */
    protected float firingTolerance = 60f;

    /** 当前预测瞄准点。 */
    protected Vector2f targetLocation;

    /** 当前舰船目标，通常为战机。 */
    protected ShipAPI targetShip;

    /** 当前导弹目标。 */
    protected MissileAPI targetMissile;

    /** 当前是否请求开火。 */
    protected boolean shouldFire;

    /**
     * 创建现有近程防空发射器 AI。
     *
     * @param weapon 被控制的防空武器
     */
    public HSIMissilePDAI(WeaponAPI weapon)
    {
        this(weapon, Profile.SHORT_RANGE_MISSILE, 0.05f, 0.2f,
                (int) Math.floor(Math.pow(2, weapon.getSize().ordinal() + 1)));
    }

    /**
     * 为近程或远程具体实现创建共享开火逻辑。
     *
     * @param weapon 被控制的防空武器
     * @param profile 目标评分用途
     * @param scanMin 最短扫描间隔
     * @param scanMax 最长扫描间隔
     * @param maxGuidedMissiles 最大并发制导数
     */
    protected HSIMissilePDAI(WeaponAPI weapon, Profile profile, float scanMin, float scanMax,
            int maxGuidedMissiles)
    {
        this.weapon = weapon;
        this.ship = weapon.getShip();
        this.engine = Global.getCombatEngine();
        this.coordinator = HSIPDCoordinator.getInstance();
        this.profile = profile;
        this.scanTimer = new IntervalUtil(scanMin, scanMax);
        this.maxGuidedMissiles = Math.max(1, maxGuidedMissiles);
        if (weapon.hasAIHint(WeaponAPI.AIHints.DO_NOT_AIM))
        {
            firingTolerance = 360f;
        }
    }

    /**
     * 更新并发导弹记录并按需请求新目标。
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
                || ship.getFluxTracker().isOverloadedOrVenting())
        {
            return;
        }

        guidingMissiles.removeIf(missile -> !engine.isEntityInPlay(missile)
                || missile.isFading() || missile.isFizzling());
        scanTimer.advance(amount);
        if (!scanTimer.intervalElapsed() || guidingMissiles.size() >= maxGuidedMissiles
                || weapon.getCooldownRemaining() > 0f || weapon.getAmmo() <= 0)
        {
            return;
        }

        applySolution(coordinator.acquireTarget(weapon, profile));
    }

    /**
     * 将协调器目标解转为 AutofireAIPlugin 所需状态。
     *
     * @param solution 目标解；null 会清空当前目标
     */
    protected void applySolution(TargetSolution solution)
    {
        targetShip = null;
        targetMissile = null;
        targetLocation = null;
        shouldFire = false;
        if (solution == null)
        {
            return;
        }

        CombatEntityAPI target = solution.getTarget();
        if (target instanceof ShipAPI)
        {
            targetShip = (ShipAPI) target;
        }
        else if (target instanceof MissileAPI)
        {
            targetMissile = (MissileAPI) target;
        }
        targetLocation = solution.getAimPoint();
        shouldFire = targetShip != null || targetMissile != null;
    }

    /** @return 武器已对准当前分配目标且允许开火时返回 true */
    @Override
    public boolean shouldFire()
    {
        if (!shouldFire || targetLocation == null || (targetShip == null && targetMissile == null))
        {
            return false;
        }
        float desiredAngle = VectorUtils.getAngleStrict(weapon.getFirePoint(0), targetLocation);
        float error = Math.abs(MathUtils.getShortestRotation(weapon.getCurrAngle(), desiredAngle));
        return error <= firingTolerance || weapon.getSlot().isHardpoint();
    }

    /** 停止自动开火，直到下一次扫描重新确认目标。 */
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

    /** @return 当前战机目标；当前目标为导弹时返回 null */
    @Override
    public ShipAPI getTargetShip()
    {
        return targetShip;
    }

    /** @return 被控制的武器 */
    @Override
    public WeaponAPI getWeapon()
    {
        return weapon;
    }

    /** @return 当前导弹目标；当前目标为战机时返回 null */
    @Override
    public MissileAPI getTargetMissile()
    {
        return targetMissile;
    }

    /**
     * 接收武器 OnFire 回调生成的导弹，交付当前目标并登记实际预计伤害。
     *
     * @param projectile 新生成的防空导弹
     */
    public void addGuidingMissile(MissileAPI projectile)
    {
        if (projectile == null)
        {
            return;
        }
        if (!guidingMissiles.contains(projectile))
        {
            guidingMissiles.add(projectile);
        }

        CombatEntityAPI currentTarget = targetMissile != null ? targetMissile : targetShip;
        if (currentTarget != null)
        {
            if (projectile.getAI() instanceof GuidedMissileAI)
            {
                ((GuidedMissileAI) projectile.getAI()).setTarget(currentTarget);
            }
            coordinator.registerProjectile(projectile, currentTarget, profile);
        }

        if (guidingMissiles.size() < maxGuidedMissiles)
        {
            applySolution(coordinator.acquireTarget(weapon, profile));
        }
    }
}
