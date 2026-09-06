package org.ajimu.HaloDynamics.hullmods.SystemMod;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.*;
import com.fs.starfarer.api.combat.listeners.ApplyDamageResultAPI;
import com.fs.starfarer.api.combat.listeners.DamageDealtModifier;
import com.fs.starfarer.api.combat.listeners.DamageListener;
import com.fs.starfarer.api.ui.Alignment;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.util.Misc;
import com.fs.starfarer.api.util.TimeoutTracker;
import org.ajimu.HaloDynamics.kit.HSII18nUtil;
import org.ajimu.HaloDynamics.shipsystems.activators.HSIDeadEyeActivator;
import org.lwjgl.util.vector.Vector2f;
import org.magiclib.subsystems.MagicSubsystemsManager;

import java.awt.*;
import java.util.ArrayList;
import java.util.List;

public class HSIDeadEye extends HSIBaseSystemMod {
    public static final String KEY = "HSIDeadEyeActive";
    protected static final float PIERCE_BASE = 15f;
    protected static final float PIERCE_EXTRA = 45f;
    protected static final float DAMAGE_BASE = 3f;
    public static final float DAMAGE_EXTRA = 3f;

    /**
     * 原生装甲公式减免进入伤害减免穿透池时使用的权重。
     */
    protected static final float ARMOR_MECHANISM_PIERCE_MULT = 0.25f;

    /**
     * 临时结构伤害结算使用的属性修正键前缀。
     */
    protected static final String TEMPORARY_HULL_DAMAGE_ID = "HSIDeadEyeTemporaryHullDamage";

    /**
     * 为同步发生的临时属性覆盖提供互不冲突的序号。
     */
    protected static long temporaryHullDamageSequence = 0L;

    protected static final String _DAMAGE = "HSIDeadEyeDamage";
    protected static final String _POINT = "HSIDeadEyePoint";
    protected static final String _PARAM = "HSIDeadEyeParam";
    protected static final String _SHIELDHIT = "HSIDeadEyeShieldHit";

    @Override
    public void applyEffectsAfterShipCreation(ShipAPI ship, String id) {
        super.applyEffectsAfterShipCreation(ship, id);
        if (Global.getCombatEngine() != null) {
            if (!Global.getCombatEngine().getListenerManager().hasListenerOfClass(HSIDeadEyeEndDamageGetter.class)) {
                Global.getCombatEngine().getListenerManager().addListener(new HSIDeadEyeEndDamageGetter());
            }
        }
        ship.addListener(new HSIDeadEyeDamageSave(ship));
        MagicSubsystemsManager.addSubsystemToShip(ship, new HSIDeadEyeActivator(ship, id));
        ship.getMutableStats().getEnergyWeaponDamageMult().modifyMult(id + "_1", 1 + (DAMAGE_BASE / 100f));
        ship.getMutableStats().getBallisticWeaponDamageMult().modifyMult(id + "_1", 1 + (DAMAGE_BASE / 100f));
        ship.getMutableStats().getMissileWeaponDamageMult().modifyMult(id + "_1", 1 + (DAMAGE_BASE / 100f));
    }

    @Override
    public String getDescriptionParam(int index, ShipAPI.HullSize hullSize) {
        if (index == 0) {
            return (int) PIERCE_BASE + "%";
        }
        if (index == 1) {
            return (int) DAMAGE_BASE + "%";
        }
        return super.getDescriptionParam(index, hullSize);
    }


    @Override
    public void addPostDescriptionSection(TooltipMakerAPI tooltip, ShipAPI.HullSize hullSize, ShipAPI ship, float width, boolean isForModSpec) {
        super.addPostDescriptionSection(tooltip, hullSize, ship, width, isForModSpec);
        float pad = 3f;
        float opad = 10f;
        Color h = Misc.getHighlightColor();
        Color bad = Misc.getNegativeHighlightColor();
        TooltipMakerAPI text;

        tooltip.addSectionHeading(HSII18nUtil.getHullModString("HSIDeadEyeSystemName"),
                Alignment.TMID, 4f);
        tooltip.addPara(HSII18nUtil.getHullModString("HSIDeadEyeSystemDesc"), 10f, Misc.getHighlightColor(), (int) (PIERCE_BASE + PIERCE_EXTRA) + "%", (int) (DAMAGE_EXTRA) + "%");
    }

    public static class HSIDeadEyeDamageSave implements DamageDealtModifier {

        private ShipAPI ship;

        public HSIDeadEyeDamageSave(ShipAPI ship) {
            this.ship = ship;
        }

        @Override
        public String modifyDamageDealt(Object param, CombatEntityAPI target, DamageAPI damage, Vector2f point, boolean shieldHit) {
            //Global.getLogger(this.getClass()).info("Start save data --");
            ship.getCustomData().put(_DAMAGE, damage);
            ship.getCustomData().put(_POINT, point);
            ship.getCustomData().put(_PARAM, param);
            ship.getCustomData().put(_SHIELDHIT, shieldHit);
            //Global.getLogger(this.getClass()).info("End save data --");
            return "";
        }
    }

    public static class HSIDeadEyeEndDamageGetter implements DamageListener {
        private TimeoutTracker<CombatEntityAPI> stackProtection = new TimeoutTracker<>();

        @Override
        public void reportDamageApplied(Object source, CombatEntityAPI target, ApplyDamageResultAPI result) {
            //Global.getLogger(this.getClass()).info("Start--");

            ShipAPI t = null, from = null;
            if (target instanceof ShipAPI) {
                t = (ShipAPI) target;
            }
            if (source instanceof ShipAPI) {
                from = (ShipAPI) source;
            }
            if (from == null || t == null) return;
            if(stackProtection.contains(t)){
                stackProtection.remove(t);
                return;
            }
            if (from.getVariant() != null && from.getVariant().hasHullMod("HSI_DeadEyeMod")) {
                boolean isSystemActive = false;
                DamageAPI damage = null;
                Vector2f point = t.getLocation();
                boolean shieldHit = result.getDamageToShields() > 0;
                Object param = null;
                if (from.getCustomData() != null) {
                    if (from.getCustomData().containsKey(KEY)) isSystemActive = (boolean) from.getCustomData().get(KEY);
                    if (from.getCustomData().containsKey(_DAMAGE))
                        damage = (DamageAPI) from.getCustomData().get(_DAMAGE);
                    if (from.getCustomData().containsKey(_PARAM)) param = from.getCustomData().get(_PARAM);
                    if (from.getCustomData().containsKey(_SHIELDHIT))
                        shieldHit = (boolean) from.getCustomData().get(_SHIELDHIT);
                    if (from.getCustomData().containsKey(_POINT)) point = (Vector2f) from.getCustomData().get(_POINT);
                }
                float pierce = (isSystemActive) ? (PIERCE_BASE + PIERCE_EXTRA) : PIERCE_BASE;
                pierce *= 0.01f;
                if (damage == null) return;
                DamageType type = damage.getType();
                float damageFactor = 1f;
                if (param instanceof BeamAPI) {
                    damageFactor = damage.getDpsDuration();
                }
                if (damage.getDamage() <= 0.001f) return;
                if (shieldHit) {
                    float damageToApply = (damage.getDamage() * damageFactor * damage.getType().getShieldMult() - result.getDamageToShields()) * pierce;
                    t.getFluxTracker().increaseFlux(damageToApply, damage.isSoftFlux());

                    //Global.getLogger(this.getClass()).info("DamageToShield:Extra damage = "+damageToApply);
                } else {
                    float damageToArmor = result.getTotalDamageToArmor();
                    float damageToHull = result.getDamageToHull();
                    float sourceSizeMult = getDamageToTargetSizeMult(from, t);
                    float baseArmorDamage = damage.getDamage() * damageFactor * sourceSizeMult * type.getArmorMult();
                    float commonDamageTakenMult = getCommonDamageTakenMult(damage, t);
                    float armorDamageTakenMult = getArmorDamageTakenMult(type, t);
                    if (!Float.isFinite(baseArmorDamage) || !Float.isFinite(commonDamageTakenMult)
                            || !Float.isFinite(armorDamageTakenMult))
                    {
                        return;
                    }

                    baseArmorDamage = Math.max(0f, baseArmorDamage);
                    float damageAfterMutableStats = baseArmorDamage * commonDamageTakenMult * armorDamageTakenMult;
                    if (!Float.isFinite(damageAfterMutableStats))
                    {
                        return;
                    }
                    damageAfterMutableStats = Math.max(0f, damageAfterMutableStats);

                    // Direct MutableStats reductions enter the penetration pool at full value. Reduction produced
                    // by the local armor formula only contributes at the configured armor-mechanism weight.
                    float mutableStatsReduction = Math.max(0f, baseArmorDamage - damageAfterMutableStats);
                    float damageAfterArmorMechanism = getDamageAfterArmorMechanism(damageAfterMutableStats,
                            damageToArmor, damageToHull, damage, type, t, armorDamageTakenMult);
                    if (!Float.isFinite(damageAfterArmorMechanism))
                    {
                        return;
                    }

                    float armorMechanismReduction = Math.max(0f,
                            damageAfterMutableStats - damageAfterArmorMechanism);
                    float damageToApply = (mutableStatsReduction
                            + armorMechanismReduction * ARMOR_MECHANISM_PIERCE_MULT) * pierce;
                    if (damageToApply <= 0.001f) return;
                    CombatEngineAPI engine = Global.getCombatEngine();
                    float damageDealt = 0f;
                    float armorOverflow = 0f;
                    ArmorGridAPI grid = t.getArmorGrid();
                    if (grid != null) {
                        int[] cell = grid.getCellAtLocation(point);
                        if (cell != null) {
                            int gridWidth = grid.getGrid().length;
                            int gridHeight = grid.getGrid()[0].length;

                            for (int i = -2; i <= 2; i++) {
                                for (int j = -2; j <= 2; j++) {
                                    if ((i == 2 || i == -2) && (j == 2 || j == -2)) continue; // skip corners

                                    int cx = cell[0] + i;
                                    int cy = cell[1] + j;

                                    float damageInCell = damageToApply * getArmorCellDamageMult(i, j);
                                    if (cx < 0 || cx >= gridWidth || cy < 0 || cy >= gridHeight) {
                                        armorOverflow += damageInCell;
                                        continue;
                                    }

                                    float armorInCell = grid.getArmorValue(cx, cy);
                                    float absorbedDamage = Math.min(damageInCell, armorInCell);
                                    armorOverflow += Math.max(0f, damageInCell - absorbedDamage);
                                    if (absorbedDamage <= 0f) continue;

                                    grid.setArmorValue(cx, cy, Math.max(0f, armorInCell - absorbedDamage));
                                    damageDealt += absorbedDamage;
                                }
                            }
                        } else {
                            armorOverflow = damageToApply;
                        }
                    } else {
                        armorOverflow = damageToApply;
                    }
                    //Global.getLogger(this.getClass()).info("DamageToArmor:Extra damage = "+damageDealt);
                    if (damageDealt > 0) {
                        if (Misc.shouldShowDamageFloaty(from, t)) {
                            engine.addFloatingDamageText(point, damageDealt, Misc.FLOATY_ARMOR_DAMAGE_COLOR, t, from);
                        }

                        t.syncWithArmorGridState();
                    }
                    if (armorOverflow > 0.001f) {
                        applyHullOverflowWithTemporaryArmor(engine, from, t, point, type, armorOverflow,
                                damage.getFluxComponent(), damage.isSoftFlux(), stackProtection);
                    }
                }
            }
        }
    }

    /**
     * 获取原版21格装甲分配中指定相对坐标的伤害权重。
     *
     * @param offsetX 相对命中格的横向偏移
     * @param offsetY 相对命中格的纵向偏移
     * @return 核心3x3格返回1/15，外围四方向12格返回1/30
     */
    protected static float getArmorCellDamageMult(int offsetX, int offsetY)
    {
        if (offsetX >= -1 && offsetX <= 1 && offsetY >= -1 && offsetY <= 1)
        {
            return 1f / 15f;
        }
        return 1f / 30f;
    }

    /**
     * 使用临时零装甲状态将装甲格溢出作为纯结构伤害交给游戏引擎结算。
     *
     * 临时状态只在同步的applyDamage调用期间存在，并在finally块中完整恢复。这样最终死亡、伤害来源和
     * 原版伤害监听仍由applyDamage处理，同时不会让结构溢出再次消耗剩余装甲。
     *
     * @param engine 战斗引擎
     * @param source 伤害来源舰船
     * @param target 受击舰船
     * @param point 原始命中点
     * @param type 原始伤害类型
     * @param armorOverflow 装甲格无法吸收的装甲等效伤害
     * @param empAmount 原始伤害携带的EMP伤害
     * @param softFlux 原始伤害是否产生软幅能
     * @param stackProtection DeadEye递归伤害保护
     */
    protected static void applyHullOverflowWithTemporaryArmor(CombatEngineAPI engine, ShipAPI source, ShipAPI target,
                                                               Vector2f point, DamageType type, float armorOverflow,
                                                               float empAmount, boolean softFlux,
                                                               TimeoutTracker<CombatEntityAPI> stackProtection)
    {
        float armorMult = type.getArmorMult();
        if (engine == null || armorOverflow <= 0f || armorMult <= 0f || !Float.isFinite(armorOverflow)
                || !Float.isFinite(armorMult))
        {
            return;
        }

        String temporaryId = getNextTemporaryHullDamageId();
        Vector2f hullDamagePoint = getHullDamagePoint(target, point);
        List<ArmorCellState> armorStates = suppressLocalArmor(target, hullDamagePoint);
        List<TemporaryMutableStatNormalization> statNormalizations = new ArrayList<>();
        MutableStat minArmorFraction = target.getMutableStats().getMinArmorFraction();
        StatBonus effectiveArmorBonus = target.getMutableStats().getEffectiveArmorBonus();

        try
        {
            float directDamageMult = 1f;
            directDamageMult *= getPositiveStatValue(statNormalizations, getDamageToTargetSizeStat(source, target),
                    temporaryId + "_size");
            directDamageMult *= getPositiveStatValue(statNormalizations,
                    target.getMutableStats().getProjectileDamageTakenMult(), temporaryId + "_projectile");
            directDamageMult *= getPositiveStatValue(statNormalizations, getDamageReductionStat(type, target),
                    temporaryId + "_type");
            directDamageMult *= getPositiveStatValue(statNormalizations,
                    target.getMutableStats().getHullDamageTakenMult(), temporaryId + "_hull");

            float armorDamageMult = getPositiveStatValue(statNormalizations,
                    target.getMutableStats().getArmorDamageTakenMult(), temporaryId + "_armor");
            if (type == DamageType.KINETIC)
            {
                armorDamageMult *= getPositiveStatValue(statNormalizations,
                        target.getMutableStats().getKineticArmorDamageTakenMult(), temporaryId + "_kineticArmor");
            }

            if (!Float.isFinite(directDamageMult) || directDamageMult <= 0f
                    || !Float.isFinite(armorDamageMult) || armorDamageMult <= 0f)
            {
                return;
            }

            minArmorFraction.modifyMult(temporaryId, 0f);
            effectiveArmorBonus.modifyMult(temporaryId, 0f);

            float rawDamage = armorOverflow / armorMult / directDamageMult;
            if (!Float.isFinite(rawDamage) || rawDamage <= 0f)
            {
                return;
            }

            stackProtection.add(target, 1f);
            engine.applyDamage(target, hullDamagePoint, rawDamage, type, empAmount, true, softFlux, source, false);
        }
        finally
        {
            if (stackProtection.contains(target))
            {
                stackProtection.remove(target);
            }
            effectiveArmorBonus.unmodify(temporaryId);
            minArmorFraction.unmodify(temporaryId);
            for (int i = statNormalizations.size() - 1; i >= 0; i--)
            {
                statNormalizations.get(i).restore();
            }
            restoreLocalArmor(target, armorStates);
        }
    }

    /**
     * 获取一个可用于结构伤害补偿的正属性值。
     *
     * 正常正值仅参与数学补偿，不修改原属性。零值或负值会在本次同步结算期间临时归一化为1，
     * 以便DeadEye仍能穿透由MutableStats提供的完全免伤。
     *
     * @param normalizations 需要在结算结束后恢复的归一化集合
     * @param stat 待读取的属性；允许为null
     * @param id 临时修正键
     * @return 正的属性值；无法安全归一化时返回NaN
     */
    protected static float getPositiveStatValue(List<TemporaryMutableStatNormalization> normalizations,
                                                MutableStat stat, String id)
    {
        if (stat == null)
        {
            return 1f;
        }

        float value = stat.getModifiedValue();
        if (!Float.isFinite(value))
        {
            return Float.NaN;
        }
        if (value > 0f)
        {
            return value;
        }

        TemporaryMutableStatNormalization normalization = new TemporaryMutableStatNormalization(stat, id);
        normalizations.add(normalization);
        if (!normalization.isValid())
        {
            return Float.NaN;
        }
        return stat.getModifiedValue();
    }

    /**
     * 为结构伤害结算取得一个能映射到装甲网格的命中点。
     *
     * @param ship 受击舰船
     * @param point 原始命中点
     * @return 原始有效命中点，或装甲网格中心的安全副本
     */
    protected static Vector2f getHullDamagePoint(ShipAPI ship, Vector2f point)
    {
        ArmorGridAPI grid = ship.getArmorGrid();
        if (grid == null)
        {
            Vector2f fallbackPoint = point != null ? point : ship.getLocation();
            return fallbackPoint != null ? new Vector2f(fallbackPoint) : new Vector2f();
        }
        if (point != null && grid.getCellAtLocation(point) != null)
        {
            return new Vector2f(point);
        }

        float[][] armorGrid = grid.getGrid();
        if (armorGrid.length > 0 && armorGrid[0].length > 0)
        {
            Vector2f centerCellLocation = grid.getLocation(armorGrid.length / 2, armorGrid[0].length / 2);
            if (centerCellLocation != null)
            {
                return new Vector2f(centerCellLocation);
            }
        }

        Vector2f shipLocation = ship.getLocation();
        if (shipLocation != null)
        {
            return new Vector2f(shipLocation);
        }
        return new Vector2f();
    }

    /**
     * 临时保存命中点周围21格的剩余装甲并将这些格设为零。
     *
     * @param ship 受击舰船
     * @param point 原始命中点
     * @return 可用于恢复的装甲格状态
     */
    protected static List<ArmorCellState> suppressLocalArmor(ShipAPI ship, Vector2f point)
    {
        List<ArmorCellState> states = new ArrayList<>();
        ArmorGridAPI grid = ship.getArmorGrid();
        if (grid == null)
        {
            return states;
        }

        int[] cell = point != null ? grid.getCellAtLocation(point) : null;
        if (cell == null)
        {
            return states;
        }

        int gridWidth = grid.getGrid().length;
        int gridHeight = grid.getGrid()[0].length;
        for (int i = -2; i <= 2; i++)
        {
            for (int j = -2; j <= 2; j++)
            {
                if ((i == 2 || i == -2) && (j == 2 || j == -2))
                {
                    continue;
                }

                int cellX = cell[0] + i;
                int cellY = cell[1] + j;
                if (cellX < 0 || cellX >= gridWidth || cellY < 0 || cellY >= gridHeight)
                {
                    continue;
                }

                states.add(new ArmorCellState(cellX, cellY, grid.getArmorValue(cellX, cellY)));
                grid.setArmorValue(cellX, cellY, 0f);
            }
        }
        return states;
    }

    /**
     * 恢复临时结构伤害结算前保存的装甲格。
     *
     * @param ship 受击舰船
     * @param states 待恢复的装甲格状态
     */
    protected static void restoreLocalArmor(ShipAPI ship, List<ArmorCellState> states)
    {
        ArmorGridAPI grid = ship.getArmorGrid();
        if (grid == null)
        {
            return;
        }
        for (ArmorCellState state : states)
        {
            grid.setArmorValue(state.cellX, state.cellY, state.armor);
        }
        if (!states.isEmpty())
        {
            ship.syncWithArmorGridState();
        }
    }

    /**
     * 生成一次性临时结构伤害修正键。
     *
     * @return 本次同步结算专用的修正键
     */
    protected static String getNextTemporaryHullDamageId()
    {
        temporaryHullDamageSequence++;
        return TEMPORARY_HULL_DAMAGE_ID + "_" + temporaryHullDamageSequence;
    }

    /**
     * 获取目标在进入装甲格计算前承受的通用伤害倍率。
     *
     * @param damage 本次命中的伤害数据
     * @param ship 受击舰船
     * @return 光束、导弹或射弹倍率与伤害类型倍率的乘积
     */
    protected static float getCommonDamageTakenMult(DamageAPI damage, ShipAPI ship)
    {
        float mult = 1f;
        if (damage.isDps())
        {
            mult *= ship.getMutableStats().getBeamDamageTakenMult().getModifiedValue();
        }
        if (damage.isMissile())
        {
            mult *= ship.getMutableStats().getMissileDamageTakenMult().getModifiedValue();
        }
        else if (!damage.isDps())
        {
            mult *= ship.getMutableStats().getProjectileDamageTakenMult().getModifiedValue();
        }
        mult *= getDamageReduction(damage.getType(), ship);
        return mult;
    }

    /**
     * 获取只在原生装甲格阶段应用的直接伤害倍率。
     *
     * @param type 本次命中的伤害类型
     * @param ship 受击舰船
     * @return 装甲伤害倍率与动能专属装甲倍率的乘积
     */
    protected static float getArmorDamageTakenMult(DamageType type, ShipAPI ship)
    {
        float mult = ship.getMutableStats().getArmorDamageTakenMult().getModifiedValue();
        if (type == DamageType.KINETIC)
        {
            mult *= ship.getMutableStats().getKineticArmorDamageTakenMult().getModifiedValue();
        }
        return mult;
    }

    /**
     * 获取游戏在伤害结算时临时应用的、攻击方对目标舰船尺寸的伤害倍率。
     *
     * @param source 伤害来源舰船
     * @param target 受击舰船
     * @return 对目标尺寸的伤害倍率
     */
    protected static float getDamageToTargetSizeMult(ShipAPI source, ShipAPI target)
    {
        MutableStat stat = getDamageToTargetSizeStat(source, target);
        return stat != null ? stat.getModifiedValue() : 1f;
    }

    /**
     * 获取游戏在伤害结算时使用的、攻击方对目标舰船尺寸的属性。
     *
     * @param source 伤害来源舰船
     * @param target 受击舰船
     * @return 对目标尺寸的伤害属性；没有对应尺寸时返回null
     */
    protected static MutableStat getDamageToTargetSizeStat(ShipAPI source, ShipAPI target)
    {
        ShipAPI sizeTarget = target.getParentStation() != null ? target.getParentStation() : target;
        if (sizeTarget.isFighter())
        {
            return source.getMutableStats().getDamageToFighters();
        }
        if (sizeTarget.isFrigate())
        {
            return source.getMutableStats().getDamageToFrigates();
        }
        if (sizeTarget.isDestroyer())
        {
            return source.getMutableStats().getDamageToDestroyers();
        }
        if (sizeTarget.isCruiser())
        {
            return source.getMutableStats().getDamageToCruisers();
        }
        if (sizeTarget.isCapital())
        {
            return source.getMutableStats().getDamageToCapital();
        }
        return null;
    }

    /**
     * 将结算结果还原为经过原生装甲公式、但尚未在装甲和船体间分配的装甲等效伤害。
     *
     * @param damageAfterMutableStats 经过所有直接受伤倍率后的装甲伤害
     * @param damageToArmor 实际结算到装甲的伤害
     * @param damageToHull 实际结算到船体的伤害
     * @param damage 本次命中的伤害数据
     * @param type 本次命中的伤害类型
     * @param ship 受击舰船
     * @param armorDamageTakenMult 装甲阶段的直接受伤倍率
     * @return 经过原生装甲公式后的装甲等效伤害
     */
    protected static float getDamageAfterArmorMechanism(float damageAfterMutableStats, float damageToArmor,
                                                         float damageToHull, DamageAPI damage, DamageType type,
                                                         ShipAPI ship, float armorDamageTakenMult)
    {
        float damageAfterArmorMechanism = Math.max(0f, damageToArmor);
        if (damageToHull > 0f)
        {
            float armorScale = type.getArmorMult() * armorDamageTakenMult;
            if (armorScale <= 0f || !Float.isFinite(armorScale))
            {
                return damageAfterMutableStats;
            }

            float hullConversionMult = type.getHullMult() / armorScale;
            hullConversionMult *= ship.getMutableStats().getHullDamageTakenMult().getModifiedValue();
            if (damage.getStats() != null)
            {
                hullConversionMult *= damage.getStats().getDamageToTargetHullMult().getModifiedValue();
            }
            if (hullConversionMult <= 0f || !Float.isFinite(hullConversionMult))
            {
                return damageAfterMutableStats;
            }
            damageAfterArmorMechanism += damageToHull / hullConversionMult;
        }
        if (!Float.isFinite(damageAfterArmorMechanism))
        {
            return Float.NaN;
        }
        return Math.min(damageAfterMutableStats, damageAfterArmorMechanism);
    }

    /**
     * 获取目标对应伤害类型的直接受伤属性。
     *
     * @param type 伤害类型
     * @param ship 受击舰船
     * @return 对应的受伤倍率属性；OTHER返回null
     */
    protected static MutableStat getDamageReductionStat(DamageType type, ShipAPI ship)
    {
        return switch (type)
        {
            case ENERGY -> ship.getMutableStats().getEnergyDamageTakenMult();
            case FRAGMENTATION -> ship.getMutableStats().getFragmentationDamageTakenMult();
            case HIGH_EXPLOSIVE -> ship.getMutableStats().getHighExplosiveDamageTakenMult();
            case KINETIC -> ship.getMutableStats().getKineticDamageTakenMult();
            case OTHER -> null;
        };
    }

    /**
     * 获取目标对应伤害类型的直接受伤倍率。
     *
     * @param type 伤害类型
     * @param ship 受击舰船
     * @return 对应伤害类型的受伤倍率
     */
    public static float getDamageReduction(DamageType type, ShipAPI ship)
    {
        MutableStat stat = getDamageReductionStat(type, ship);
        return stat != null ? stat.getModifiedValue() : 1f;
    }

    /**
     * 临时保存一个装甲格的坐标和值。
     */
    protected static class ArmorCellState
    {
        /** 装甲格横坐标。 */
        protected final int cellX;

        /** 装甲格纵坐标。 */
        protected final int cellY;

        /** 临时清零前的装甲值。 */
        protected final float armor;

        /**
         * 创建一个装甲格状态快照。
         *
         * @param cellX 装甲格横坐标
         * @param cellY 装甲格纵坐标
         * @param armor 装甲值
         */
        protected ArmorCellState(int cellX, int cellY, float armor)
        {
            this.cellX = cellX;
            this.cellY = cellY;
            this.armor = armor;
        }
    }

    /**
     * 将MutableStat临时归一化为1，并在结算结束后恢复原有乘区修正。
     */
    protected static class TemporaryMutableStatNormalization
    {
        /** 被临时归一化的属性。 */
        protected final MutableStat stat;

        /** 临时平坦修正键。 */
        protected final String id;

        /** 为消除零倍率和其他乘区影响而临时移除的修正。 */
        protected final List<MutableStat.StatMod> removedMultMods = new ArrayList<>();

        /** 同名临时键在进入结算前已有的平坦修正。 */
        protected final MutableStat.StatMod previousFlatMod;

        /** 当前归一化是否成功。 */
        protected boolean valid;

        /** 当前状态是否尚未恢复。 */
        protected boolean active;

        /**
         * 创建并立即应用一次临时归一化。
         *
         * @param stat 待归一化属性
         * @param id 临时修正键
         */
        protected TemporaryMutableStatNormalization(MutableStat stat, String id)
        {
            this.stat = stat;
            this.id = id;
            previousFlatMod = stat.getFlatStatMod(id);

            List<MutableStat.StatMod> multMods = new ArrayList<>(stat.getMultMods().values());
            for (MutableStat.StatMod mod : multMods)
            {
                removedMultMods.add(mod);
                stat.unmodifyMult(mod.getSource());
            }

            float valueWithoutMultMods = stat.getModifiedValue();
            if (Float.isFinite(valueWithoutMultMods))
            {
                stat.modifyFlat(id, 1f - valueWithoutMultMods);
                valid = Float.isFinite(stat.getModifiedValue());
                active = true;
            }
            if (!valid)
            {
                restore();
            }
        }

        /**
         * 返回归一化是否成功。
         *
         * @return 成功归一化为有限值时返回true
         */
        protected boolean isValid()
        {
            return valid;
        }

        /**
         * 移除临时修正并恢复进入结算前存在的乘区修正。
         */
        protected void restore()
        {
            if (!active && removedMultMods.isEmpty())
            {
                return;
            }

            stat.unmodifyFlat(id);
            if (previousFlatMod != null)
            {
                stat.modifyFlat(previousFlatMod.getSource(), previousFlatMod.getValue(), previousFlatMod.getDesc());
            }
            for (MutableStat.StatMod mod : removedMultMods)
            {
                if (stat.getMultStatMod(mod.getSource()) == null)
                {
                    stat.modifyMult(mod.getSource(), mod.getValue(), mod.getDesc());
                }
            }
            removedMultMods.clear();
            active = false;
        }
    }
}
