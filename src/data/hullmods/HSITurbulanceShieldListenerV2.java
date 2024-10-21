package data.hullmods;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import com.fs.starfarer.api.util.IntervalUtil;
import org.dark.shaders.distortion.DistortionShader;
import org.dark.shaders.distortion.RippleDistortion;
import org.lazywizard.lazylib.VectorUtils;
import org.lazywizard.lazylib.combat.AIUtils;
import org.lazywizard.lazylib.combat.CombatUtils;
import org.lwjgl.util.vector.Vector2f;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.ArmorGridAPI;
import com.fs.starfarer.api.combat.BeamAPI;
import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.DamagingProjectileAPI;
import com.fs.starfarer.api.combat.EmpArcEntityAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.listeners.AdvanceableListener;
import com.fs.starfarer.api.combat.listeners.DamageTakenModifier;
import com.fs.starfarer.api.impl.campaign.ids.HullMods;
import com.fs.starfarer.api.util.FaderUtil;
import com.fs.starfarer.api.util.TimeoutTracker;

import data.hullmods.ShieldMod.HSIShieldModEffect;
import data.scripts.HSIRenderer.HSICombatRendererV2;
import data.scripts.HSIRenderer.HSIShieldHitData;

public class HSITurbulanceShieldListenerV2 implements DamageTakenModifier, AdvanceableListener {
    private ShipAPI ship;
    private HSITurbulanceShieldMutableStats stats;
    private HSITurbulanceShieldStats shield;
    private HSIShieldRenderData renderData;
    public static final String KEY = "HSITurbulanceShieldAbsorb";
    // private HSICombatRendererV2 renderer;
    // private HSICombatRenderer renderer;
    private final Color DMG_TEXT = new Color(15, 15, 245, 225);

    public enum ParamType {
        ARC, SHIP, PROJ, BEAM;
    }

    public static final HSITurbulanceShieldListenerV2 getInstance(ShipAPI ship) {
        if (HSITurbulanceShieldListenerV2.hasShield(ship)) {
            return ship.getListeners(HSITurbulanceShieldListenerV2.class).get(0);
        } else {
            HSITurbulanceShieldListenerV2 l = new HSITurbulanceShieldListenerV2(ship);
            ship.addListener(l);
            return l;
        }
    }

    public static final boolean hasShield(ShipAPI ship) {
        return ship.hasListenerOfClass(HSITurbulanceShieldListenerV2.class);
    }

    private final List<HSIShieldModEffect> shieldEffects;

    public HSITurbulanceShieldListenerV2(ShipAPI ship) {
        this.ship = ship;
        shieldEffects = getshieldModEffects(ship);
        init(ship);
    }

    public void init(ShipAPI ship) {
        stats = new HSITurbulanceShieldMutableStats();
        shield = new HSITurbulanceShieldStats();
        if (ship.getVariant().hasHullMod(HullMods.SAFETYOVERRIDES)) {
            stats.getShieldRecoveryRate().modifyMult(HullMods.SAFETYOVERRIDES, 0.5f);
        }
        for (HSIShieldModEffect e : shieldEffects) {
            e.applyShieldModificationsAfterShipCreation(this);
        }
        shield.setCurrent(shield.getShieldCap());
        // renderer = HSICombatRenderer.getInstance(ship);
        // renderer =
        HSICombatRendererV2.getInstance();
        saveArmor();
        renderData = new HSIShieldRenderData();
    }

    public String modifyDamageTaken(Object param, CombatEntityAPI target,
            DamageAPI damage, Vector2f point, boolean shieldHit) {
        if (shieldHit)
            return null;
        if ((shield.getCurrent() + shield.getExtra()) <= 0)
            return null;
        ParamType type = getType(param);
        float damageTakenBase = preProcessDamage(type, damage, point);
        if (damageTakenBase == 0) {
            damage.getModifier().modifyMult(KEY, 0.0001f);
            return KEY;
        }

        float damageTaken = processDamage(damageTakenBase, type, damage, point);
        if (damageTaken > 0) {
            {
                float t = damageTakenBase / 300f;
                if (t < 1.3f)
                    t = 1.3f;
                if (t > 3f)
                    t = 3f;
                // t += 0.5f;
                float radius = (float) Math.pow(damageTaken, 0.3333333) * 5f;
                if (radius < 10f)
                    radius = 10f;
                if (type == ParamType.BEAM) {
                    t = Global.getCombatEngine().getElapsedInLastFrame() * 2f;
                    radius = damageTakenBase / 2f;
                }
                // renderer.requestHitData(new HSIShieldHitData(ship, point, Color.WHITE,
                // radius, t));
                // renderer.requestShieldRender(new HSIShieldHitData(ship, point, Color.WHITE,
                // radius, t), t);
                renderData.getHitData().add(new HSIShieldHitData(ship, point, Color.WHITE, radius, t), t);
                if (type == ParamType.PROJ) {
                    createHitRipple(point, ship.getVelocity(), damageTakenBase,
                            damage.getType(),
                            VectorUtils.getFacing(VectorUtils.getDirectionalVector(ship.getLocation(),
                                    point)),
                            ship.getCollisionRadius());
                }
            }
            boolean isHitExtra = shield.getExtra() >= damageTaken;
            float damageLeft = shield.takeDamage(damageTaken);
            if (damageTaken - damageLeft >= 0.01f) {
                Global.getCombatEngine().addFloatingDamageText(point, damageTaken - damageLeft, DMG_TEXT, ship, target);
            }
            if (shield.checkBlockRegen(type == ParamType.BEAM ? damageTakenBase * 5 : damageTakenBase) && !isHitExtra) {
                shield.setShieldRegenBlocked(true);
            }
            damage.getModifier().modifyMult(KEY, Math.max(damageLeft / damage.getDamage(),0.0001f));
            return KEY;
        }
        return null;
    }

    public void advance(float amount) {
        if (ship.getFluxTracker().isOverloadedOrVenting()) {
            stats.getShieldRecoveryRate().modifyMult("HSIOverload", (1f - HSIHaloV2.VENTING_REG_LOSS));
        } else {
            stats.getShieldRecoveryRate().unmodify("HSIOverload");
        }
        if(ship.getCurrentCR()<=0.0001f){
            shield.setExtra(0);
            shield.setCurrent(0);
            stats.getShieldRegen().modifyMult("NO_CR",0f);
        }
        if (checkSurvival())
            return;
        if (Global.getCombatEngine().isPaused())
            return;
        if (ship.getTravelDrive() != null && ship.getTravelDrive().isActive()) {

        } else {
            renderData.advance(amount);
        }
        if (shield.checkRegen(amount)) {
            shield.setShieldRegenBlocked(false);
            regen(amount);
        }
        regen(amount * shield.getShipStatsShieldRegenSync());
        for (HSIShieldModEffect effect : shieldEffects) {
            effect.processEveryFrameShieldEffects(ship, amount);
        }
        if (shield.getShieldLevel() >= 0.05f) {
            immuneOverload();
            immuneEMPEffects(true);
            retainArmor();
            saveArmor();
        } else {
            immuneEMPEffects(false);
            saveArmor();
        }
    }

    protected ParamType getType(Object param) {
        if (param instanceof DamagingProjectileAPI) {
            return ParamType.PROJ;
        }
        if (param instanceof BeamAPI) {
            return ParamType.BEAM;
        }
        if (param instanceof EmpArcEntityAPI) {
            return ParamType.ARC;
        }
        return ParamType.SHIP;
    }

    // for *base* amount
    protected float preProcessDamage(ParamType type, DamageAPI damage, Vector2f point) {
        float damageAmount = 0;
        float factor = HSIHaloV2.DEFAULT_DAMAGE_TAKEN;
        switch (type) {
            case ARC:
                factor *= 0.2f;
                break;
            case BEAM:
                factor *= 0.1f;
                break;
            case PROJ:
                factor *= 1;
                if (damage.getType() == DamageType.FRAGMENTATION)
                    factor *= 0.25f;
                break;
            case SHIP:
                factor *= 0.25f;
                break;
            default:
                break;
        }
        factor *= getShield().getShipStatsDamageTakenSync();
        factor *= stats.getShieldEffciency().getModifiedValue();
        if (getShield().isEngageArmorProcess()) {
            damageAmount = engageArmorProcess(damage, factor, point);
        } else {
            damageAmount = damage.getDamage() * factor;
        }
        return damageAmount;
    }

    protected float processDamage(float base, ParamType param, DamageAPI damage, Vector2f point) {
        float damageAmount = base;
        for (HSIShieldModEffect e : shieldEffects) {
            damageAmount = e.processShieldEffect(damageAmount, param, damage, point);
        }
        return damageAmount;
    }

    protected List<HSIShieldModEffect> getshieldModEffects(ShipAPI ship) {
        List<HSIShieldModEffect> effects = new ArrayList<HSIShieldModEffect>();
        for (String hullmod : ship.getVariant().getHullMods()) {
            if (Global.getSettings().getHullModSpec(hullmod) != null
                    && Global.getSettings().getHullModSpec(hullmod).getEffect() instanceof HSIShieldModEffect) {
                effects.add((HSIShieldModEffect) Global.getSettings().getHullModSpec(hullmod).getEffect());
            }
        }
        return effects;
    }

    protected float engageArmorProcess(DamageAPI damage, float factor, Vector2f point) {
        float d = damage.getDamage() * factor;
        float piercePower = (damage.isDps() ? d * 5f : d);
        ArmorGridAPI grid = ship.getArmorGrid();
        int[] cell = grid.getCellAtLocation(point);
        if (cell == null)
            return 0;

        int gridWidth = grid.getGrid().length;
        int gridHeight = grid.getGrid()[0].length;
        float armorValue = 0;
        for (int i = -2; i <= 2; i++) {
            for (int j = -2; j <= 2; j++) {
                if ((i == 2 || i == -2) && (j == 2 || j == -2))
                    continue; // skip corners

                int cx = cell[0] + i;
                int cy = cell[1] + j;

                if (cx < 0 || cx >= gridWidth || cy < 0 || cy >= gridHeight)
                    continue;

                float damMult = 1f;
                if (i == 0 && j == 0) {
                    damMult = 1f;
                } else if (i <= 1 && i >= -1 && j <= 1 && j >= -1) { // S hits
                    damMult = 1f;
                } else { // T hits
                    damMult = 0.5f;
                }

                float armorInCell = Math.max(
                        ship.getMutableStats().getMinArmorFraction().getModifiedValue() * grid.getMaxArmorInCell(),
                        grid.getArmorValue(cx, cy));
                armorValue += armorInCell * damMult;
            }
        }
        armorValue = ship.getMutableStats().getEffectiveArmorBonus().computeEffective(armorValue);
        d = d * piercePower / (piercePower + Math.max(armorValue, 0.5f * grid.getArmorRating()));

        return d;
    }

    protected boolean checkSurvival() {
        return !ship.isAlive();
    }

    protected void regen(float amount) {
        float toRegen = amount * shield.getBaseShieldRegen() * stats.getShieldRecoveryRate().getModifiedValue();
        shield.regenShield(toRegen);
    }

    private float[][] armorGridCopy = null;

    public void retainArmor() {
        if (armorGridCopy == null) {
            saveArmor();
        } else {
            ArmorGridAPI a = ship.getArmorGrid();
            if (a == null)
                return;
            float[][] cag = a.getGrid();
            if (cag.length == 0)
                return;
            for (int i = 0; i < cag.length; i++) {
                for (int j = 0; j < cag[i].length; j++) {
                    a.setArmorValue(i, j, Math.max(armorGridCopy[i][j], cag[i][j]));
                }
            }
        }
    }

    public void saveArmor() {
        ArmorGridAPI a = ship.getArmorGrid();
        if (a == null)
            return;
        float[][] cag = a.getGrid();
        if (cag.length == 0)
            return;
        armorGridCopy = new float[cag.length][cag[0].length];
        for (int i = 0; i < cag.length; i++) {
            for (int j = 0; j < cag[i].length; j++) {
                armorGridCopy[i][j] = cag[i][j];
            }
        }
    }

    public void immuneOverload() {
        if (ship.getFluxTracker().isOverloaded() && ship.getShield() == null) {
            ship.getFluxTracker().stopOverload();
        }
    }

    public void immuneEMPEffects(boolean immune) {
        if (immune) {
            ship.getMutableStats().getEmpDamageTakenMult().modifyMult(KEY, 0);
        } else {
            ship.getMutableStats().getEmpDamageTakenMult().unmodify(KEY);
        }
    }

    private void createHitRipple(Vector2f location, Vector2f velocity, float damage, DamageType type, float direction,
            float shieldRadius) {
        float dmg = damage;
        if (type == DamageType.FRAGMENTATION) {
            dmg *= 0.25f;
        }
        if (type == DamageType.HIGH_EXPLOSIVE) {
            dmg *= 0.5f;
        }
        if (type == DamageType.KINETIC) {
            dmg *= 2f;
        }

        if (dmg < 75f) {
            return;
        }

        float fadeTime = (float) Math.pow(dmg, 0.25) * 0.1f;
        float size = (float) Math.pow(dmg, 0.3333333) * 8f;

        float ratio = Math.min(size / shieldRadius, 1f);
        float arc = 90f - ratio * 14.54136f; // Don't question the magic number

        float start1 = direction - arc;
        if (start1 < 0f) {
            start1 += 360f;
        }
        float end1 = direction + arc;
        if (end1 >= 360f) {
            end1 -= 360f;
        }

        float start2 = direction + arc;
        if (start2 < 0f) {
            start2 += 360f;
        }
        float end2 = direction - arc;
        if (end2 >= 360f) {
            end2 -= 360f;
        }

        RippleDistortion ripple = new RippleDistortion(location, velocity);
        ripple.setSize(size);
        ripple.setIntensity(size * 0.2f);
        ripple.setFrameRate(60f / fadeTime);
        ripple.fadeInSize(fadeTime * 1.2f);
        ripple.fadeOutIntensity(fadeTime);
        ripple.setSize(size * 0.2f);
        ripple.setArc(start1, end1);
        DistortionShader.addDistortion(ripple);

        ripple = new RippleDistortion(location, velocity);
        ripple.setSize(size);
        ripple.setIntensity(size * 0.05f);
        ripple.setFrameRate(60f / fadeTime);
        ripple.fadeInSize(fadeTime * 1.2f);
        ripple.fadeOutIntensity(fadeTime);
        ripple.setSize(size * 0.2f);
        ripple.setArc(start2, end2);
        DistortionShader.addDistortion(ripple);
    }

    public static String getKey() {
        return KEY;
    }

    public HSITurbulanceShieldStats getShield() {
        return shield;
    }

    public ShipAPI getShip() {
        return ship;
    }

    public HSITurbulanceShieldMutableStats getStats() {
        return stats;
    }

    public HSIShieldRenderData getRenderData() {
        return renderData;
    }

    public class HSITurbulanceShieldMutableStats {
        private MutableStat shieldCap;
        private MutableStat shieldRegen;
        private MutableStat shieldRecoveryRate;
        private MutableStat shieldRegenCooldown;
        private MutableStat shieldRegenBlock;
        private MutableStat shieldEffciency;
        private MutableStat shieldRecoveryCost;

        public HSITurbulanceShieldMutableStats() {
            HullSize hullsize = ship.getHullSize();
            shieldCap = new MutableStat(HSIHaloV2.SHIELDCAP.get(hullsize));
            shieldRegen = new MutableStat(HSIHaloV2.REGMAXSPEED.get(hullsize));
            shieldRecoveryRate = new MutableStat(1);
            shieldRegenCooldown = new MutableStat(HSIHaloV2.REGCD.get(hullsize));
            shieldRegenBlock = new MutableStat(HSIHaloV2.LOW_REG_STOP_LIMIT);
            shieldEffciency = new MutableStat(HSIHaloV2.DEFAULT_DAMAGE_TAKEN);
            shieldRecoveryCost = new MutableStat(HSIHaloV2.REGEN_FLUX_RATE);
        }

        public MutableStat getShieldCap() {
            return shieldCap;
        }

        public MutableStat getShieldRecoveryRate() {
            return shieldRecoveryRate;
        }

        public MutableStat getShieldRegen() {
            return shieldRegen;
        }

        public MutableStat getShieldRegenCooldown() {
            return shieldRegenCooldown;
        }

        public MutableStat getShieldRegenBlock() {
            return shieldRegenBlock;
        }

        public MutableStat getShieldEffciency() {
            return shieldEffciency;
        }

        public MutableStat getShieldRecoveryCost() {
            return shieldRecoveryCost;
        }
    }

    public class HSITurbulanceShieldStats {
        private float current;
        private float extra;
        private FaderUtil regenCooldownTimer = new FaderUtil(0, stats.getShieldRegenCooldown().getModifiedValue());
        private boolean engageArmorProcess = false;

        public HSITurbulanceShieldStats() {
            current = getShieldCap();
            extra = 0;
        }

        public float getCurrent() {
            return current;
        }

        public float getExtra() {
            return extra;
        }

        public float getShieldCap() {
            return stats.getShieldCap().getModifiedValue() * ship.getMaxFlux();
        }

        public float getBaseShieldRegen() {
            return stats.getShieldRegen().getModifiedValue()
                    * ship.getMutableStats().getFluxDissipation().getModifiedValue();
        }

        public float getExtraShieldCap() {
            return getShieldCap() * 1f;
        }

        public float getShieldLevel() {
            return getCurrent() / getShieldCap();
        }

        // return leftamount
        public float takeDamage(float amount) {
            float damage = amount;
            if (extra >= damage) {
                extra -= damage;
                damage = 0;
            } else {
                damage -= extra;
                extra = 0;
            }
            if (damage > 0) {
                if (current >= damage) {
                    current -= damage;
                    damage = 0;
                } else {
                    damage -= current;
                    current = 0;
                }
            }
            return damage;
        }

        public void regenShield(float amount) {
            float acutalRegen = amount;
            current += amount;
            if (current > getShieldCap()) {
                acutalRegen -= (current - getShieldCap());
                current = getShieldCap();
            }
            if (acutalRegen >= 0.1f)
                generateFlux(acutalRegen);
        }

        protected void generateFlux(float amount) {
            ship.getFluxTracker().increaseFlux(amount * stats.getShieldRecoveryCost().getModifiedValue(), false);
        }

        public void addExtraShield(float amount) {
            extra += amount;
            if (extra >= getExtraShieldCap()) {
                extra = getExtraShieldCap();
            }
        }

        public float getShieldRegenBlock() {
            return stats.getShieldRegenBlock().getModifiedValue() * getShieldCap();
        }

        public void setShieldRegenBlocked(boolean shouldBlock) {
            if (shouldBlock) {
                regenCooldownTimer.setBrightness(1f);
                regenCooldownTimer.fadeOut();
            } else {
                regenCooldownTimer.setBrightness(0f);
                regenCooldownTimer.forceOut();
            }
        }

        public boolean isShieldRegenBlocked() {
            return regenCooldownTimer.isFadingOut();
        }

        public FaderUtil getRegenCooldownTimer() {
            return regenCooldownTimer;
        }

        public float getShieldRegenTime() {
            return regenCooldownTimer.getDurationOut();
        }

        public void setShieldRegenTime(float newTime) {
            regenCooldownTimer.setDuration(newTime, newTime);
        }

        public boolean checkBlockRegen(float damage) {
            return damage > getShieldRegenBlock();
        }

        public boolean checkRegen(float amount) {
            if (regenCooldownTimer.isFadingOut()) {
                regenCooldownTimer.advance(amount);
                if (!ship.areSignificantEnemiesInRange()) {
                    regenCooldownTimer.advance(0.5f * amount);
                }
            }
            return regenCooldownTimer.isFadedOut();
        }

        public boolean isEngageArmorProcess() {
            return engageArmorProcess;
        }

        public void setEngageArmorProcess(boolean engageArmorProcess) {
            this.engageArmorProcess = engageArmorProcess;
        }

        public float getShipStatsDamageTakenSync() {
            float factor = Math.min(ship.getMutableStats().getHullDamageTakenMult().getModifiedValue(),
                    ship.getMutableStats().getShieldDamageTakenMult().getModifiedValue());
            if (ship.getHullSpec().getBaseHullId().equals("HSI_FengYue")) {
                Global.getLogger(this.getClass())
                        .info(ship.getName()+ship.getId()+"'s final factor:" + factor + "||"
                                + ship.getMutableStats().getHullDamageTakenMult().getBaseValue() + "/"
                                + ship.getMutableStats().getHullDamageTakenMult().getModifiedValue() + "||"
                                + ship.getMutableStats().getShieldDamageTakenMult().getBaseValue() + "/"
                                + ship.getMutableStats().getShieldDamageTakenMult().getModifiedValue());
                String damageTakenDetail = "Source:";
                Iterator<String> modifiers = ship.getMutableStats().getHullDamageTakenMult().getMultMods().keySet().iterator();
                while (modifiers.hasNext()) {
                    damageTakenDetail+="||";
                    String key = modifiers.next();
                    damageTakenDetail+=key+"="+ship.getMutableStats().getHullDamageTakenMult().getMultStatMod(key).getValue();
                }
                modifiers = ship.getMutableStats().getHullDamageTakenMult().getPercentMods().keySet().iterator();
                while (modifiers.hasNext()) {
                    damageTakenDetail+="||";
                    String key = modifiers.next();
                    damageTakenDetail+=key+"="+ship.getMutableStats().getHullDamageTakenMult().getPercentStatMod(key).getValue();
                }
                damageTakenDetail=damageTakenDetail+"||"+"shield:"+getShield().current;
                Global.getLogger(this.getClass())
                        .info(damageTakenDetail);
            }
            return factor;
        }

        public float getShipStatsShieldRegenSync() {
            float factor = Math.max(0f,
                    ship.getMutableStats().getHardFluxDissipationFraction().getModifiedValue());
            return factor;
        }

        public void setCurrent(float current) {
            this.current = current;
        }

        public void setExtra(float extra) {
            this.extra = extra;
        }

    }

    public class HSIShieldRenderData {
        private TimeoutTracker<HSIShieldHitData> hitData = new TimeoutTracker<HSIShieldHitData>();

        private boolean reverseSpread = false;

        private IntervalUtil reverseTimer;

        private float elapsed = 0f;

        public HSIShieldRenderData() {

        }

        public void advance(float amount) {
            if(!reverseSpread) {
                elapsed+=amount;
            }else{
                elapsed-=24.5f*amount;
                if(reverseTimer!=null){
                    reverseTimer.advance(amount);
                    if(reverseTimer.intervalElapsed()){
                        reverseTimer = null;
                        reverseSpread = false;
                    }
                }
            }
            if(elapsed>=14f){
                elapsed-=14f;
            }
            if(elapsed<0f){
                elapsed+=14f;
            }
            hitData.advance(amount);
        }

        public float getSpreadLevel() {
            return elapsed/14f;
        }

        public TimeoutTracker<HSIShieldHitData> getHitData() {
            return hitData;
        }

        public void setReverseSpread(boolean reverseSpread) {
            this.reverseSpread = reverseSpread;
        }

        public void setReverseSpreadForTime(boolean reverseSpread,float time){
            this.reverseSpread = reverseSpread;
            reverseTimer = new IntervalUtil(time,time);
        }
    }
}
