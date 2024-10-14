package data.ai;

import java.util.EnumSet;

import org.lazywizard.lazylib.MathUtils;
import org.lazywizard.lazylib.VectorUtils;
import org.lazywizard.lazylib.combat.AIUtils;
import org.lwjgl.util.vector.Vector2f;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.AutofireAIPlugin;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.GuidedMissileAI;
import com.fs.starfarer.api.combat.MissileAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.combat.WeaponAPI.AIHints;
import com.fs.starfarer.api.util.TimeoutTracker;

import data.kit.HSIExtraAmmoTracker;

public class HWIThreatAnalysisPDAI implements AutofireAIPlugin {
    public static final String DATA_KEY = "HSIThreatSharedData";
    private Vector2f targetLoc = null;
    private WeaponAPI weapon;
    private ShipAPI ship;
    private MissileAPI targetMissile;
    private ShipAPI targetShip;
    private boolean shouldFire = false;
    private CombatEngineAPI engine = Global.getCombatEngine();
    private TimeoutTracker<MissileAPI> guidingMissile = new TimeoutTracker<MissileAPI>();
    private boolean isMissile = false;
    private boolean isBallistic = false;
    private boolean hasExtraMissile = false;
    private final float MSL_RANGE;
    private final float CONE;
    private final int MAX_TRACE;
    private float MSL_ANGLE = 60f;
    // private IntervalUtil think = new IntervalUtil(0.1f, 0.1f);
    private HSIExtraAmmoTracker ammo = null;
    private String extraMSLKey = "";
    private Vector2f bindedExtraMSL;

    public HWIThreatAnalysisPDAI(WeaponAPI weapon) {
        this.weapon = weapon;
        ship = weapon.getShip();
        switch (weapon.getId()) {
            case "HWI_Duality":
                MSL_RANGE = 1000f;
                CONE = 120f;
                isMissile = false;
                hasExtraMissile = true;
                isBallistic = true;
                MAX_TRACE = 2;
                ammo = new HSIExtraAmmoTracker(4, 0.25f, 2, 0.5f);
                //ammo = new HSIExtraAmmoTracker(4, 4, 4, 0.2f);
                MSL_ANGLE = 60f;
                extraMSLKey = "HWI_MGSystem_M";
                bindedExtraMSL = new Vector2f(-6, 6);
                break;
            default:
                MSL_RANGE = weapon.getRange();
                CONE = 180f;
                MAX_TRACE = 4;
                isMissile = true;
                isBallistic = false;
                hasExtraMissile = false;
                break;
        }
    }

    public void advance(float amount) {
        if (engine.isPaused())
            return;
        // Global.getLogger(this.getClass()).info("Arc:"+weapon.getArcFacing());
        // think.advance(amount);
        // if(!think.intervalElapsed()) return;
        if(weapon.isDisabled()) return;
        if(ship.getFluxTracker().isOverloadedOrVenting()) return;
        if (ammo != null)
            ammo.advance(amount);
        guidingMissile.advance(amount);
        for(MissileAPI m:guidingMissile.getItems()){
            if(!engine.isEntityInPlay(m)||m.isFading()||m.isFizzling()){
                guidingMissile.remove(m);
            }
        }
        float aimRange = weapon.getRange();
        if (isBallistic) {
            if (weapon.getCooldownRemaining() <= 0) {
                targetMissile = null;
                targetShip = null;
                float missileWeight = 0;
                MissileAPI currMissile = null;
                for (MissileAPI missile : engine.getMissiles()) {
                    if (missile.getOwner() == ship.getOwner())
                        continue;
                    if (missile.isFlare())
                        continue;
                    if (missile.isFizzling() || missile.isFading())
                        continue;
                    if (MathUtils.getDistanceSquared(weapon.getLocation(), missile.getLocation()) > aimRange * aimRange)
                        continue;
                    if (weapon.distanceFromArc(missile.getLocation()) > 0)
                        continue;
                    if (missile.getCustomData().containsKey(DATA_KEY)) {
                        HSIThreatSharedData data = (HSIThreatSharedData) missile.getCustomData().get(DATA_KEY);
                        float dmg = data.getDMGToThis();
                        if (dmg >= 1.1f * missile.getHitpoints())
                            continue;
                    }
                    if (!missile.isGuided()) {
                        Vector2f closest = MathUtils.getNearestPointOnLine(ship.getLocation(), missile.getLocation(),
                                Vector2f.add(missile.getLocation(),
                                        (Vector2f) (new Vector2f(missile.getVelocity()).scale(1000f)), null));
                        if (MathUtils.getDistanceSquared(closest, ship.getLocation()) > 1.5
                                * ship.getShieldRadiusEvenIfNoShield()
                                * ship.getShieldRadiusEvenIfNoShield())
                            continue;
                    }
                    float weight = missile.getDamageAmount()*2f
                            / MathUtils.getDistance(weapon.getLocation(), missile.getLocation());
                    if (missile.isMirv())
                        weight *= 1.5f;
                    if (missile.getSpec().getBehaviorJSON() != null
                            && missile.getSpec().getBehaviorJSON().has("triggerDistance"))
                        weight *= 2f;
                    if (weight > missileWeight) {
                        missileWeight = weight;
                        currMissile = missile;
                    }
                }
                float fighterWeight = 0;
                ShipAPI currFighter = null;
                for (ShipAPI fighter : engine.getShips()) {
                    if (weapon.getSpec().getAIHints().contains(AIHints.PD_ONLY) && !fighter.isFighter())
                        continue;
                    if (fighter.getOwner() == ship.getOwner() || fighter.getOwner() == 100)
                        continue;
                    float distSqr = MathUtils.getDistanceSquared(weapon.getLocation(), fighter.getLocation());
                    if (distSqr > 1.1f * aimRange * aimRange)
                        continue;
                    if (weapon.distanceFromArc(fighter.getLocation()) > 0)
                        continue;
                    if (fighter.getCustomData().containsKey(DATA_KEY)) {
                        HSIThreatSharedData data = (HSIThreatSharedData) fighter.getCustomData().get(DATA_KEY);
                        float dmg = data.getDMGToThis();
                        if (dmg >= 1.1f * (fighter.getHitpoints() + fighter.getArmorGrid().getArmorRating() * 2f))
                            continue;
                    }
                    if (fighter.getWing() != null) {
                        float damagePotential = 20f;
                        switch (fighter.getWing().getRole()) {
                            case BOMBER:
                                for (WeaponAPI wpn : fighter.getUsableWeapons()) {
                                    if (wpn.getSpec().getAIHints()
                                            .containsAll(EnumSet.of(AIHints.DANGEROUS, AIHints.STRIKE)))
                                        damagePotential += wpn.getDerivedStats().getBurstDamage();
                                }
                                damagePotential *= 1.25f;
                                break;
                            case SUPPORT:
                                for (WeaponAPI wpn : fighter.getUsableWeapons()) {
                                    if (wpn.getRange() * wpn.getRange() < distSqr)
                                        damagePotential += wpn.getDerivedStats().getDps();
                                }
                                damagePotential *= 0.75f;
                                break;
                            default:
                                for (WeaponAPI wpn : fighter.getUsableWeapons()) {
                                    if (wpn.getSpec().getAIHints()
                                            .containsAll(EnumSet.of(AIHints.DANGEROUS, AIHints.STRIKE))) {
                                        damagePotential += wpn.getDerivedStats().getBurstDamage();
                                    } else {
                                        damagePotential += wpn.getDerivedStats().getDps();
                                    }
                                }
                                break;
                        }
                        float weight = damagePotential / distSqr;
                        if (weight > fighterWeight) {
                            currFighter = fighter;
                            fighterWeight = weight;
                        }
                    }
                }
                CombatEntityAPI result = null;
                if (fighterWeight > missileWeight) {
                    result = currFighter;
                    targetShip = currFighter;
                    targetMissile = null;
                } else {
                    result = currMissile;
                    targetShip = null;
                    targetMissile = currMissile;
                }
                if (result != null) {
                    shouldFire = true;
                    targetLoc = AIUtils.getBestInterceptPoint(weapon.getLocation(), weapon.getProjectileSpeed(),
                            result.getLocation(), result.getVelocity());
                }
            } else {
                if (targetMissile != null)
                    targetLoc = AIUtils.getBestInterceptPoint(weapon.getLocation(), weapon.getProjectileSpeed(),
                            targetMissile.getLocation(), targetMissile.getVelocity());
                if (targetShip != null)
                    targetLoc = AIUtils.getBestInterceptPoint(weapon.getLocation(), weapon.getProjectileSpeed(),
                            targetShip.getLocation(), targetShip.getVelocity());
            }
        }
        if (isMissile && guidingMissile.getItems().size() < MAX_TRACE) {
            if ((isMissile && weapon.getCooldownRemaining() <= 0 && weapon.getAmmo() > 0)) {
                targetMissile = null;
                targetShip = null;
                float missileWeight = 0;
                MissileAPI currMissile = null;
                for (MissileAPI missile : engine.getMissiles()) {
                    if (missile.getOwner() == ship.getOwner())
                        continue;
                    if (missile.isFlare())
                        continue;
                    if (missile.isFizzling() || missile.isFading())
                        continue;
                    if (MathUtils.getDistanceSquared(weapon.getLocation(), missile.getLocation()) > MSL_RANGE
                            * MSL_RANGE)
                        continue;
                    if (weapon.distanceFromArc(missile.getLocation()) > Math.max(0, (CONE - weapon.getArc()) / 2f))
                        continue;
                    if (missile.getCustomData().containsKey(DATA_KEY)) {
                        HSIThreatSharedData data = (HSIThreatSharedData) missile.getCustomData().get(DATA_KEY);
                        float dmg = data.getDMGToThis();
                        if (dmg >= 1.1f * missile.getHitpoints())
                            continue;
                    }
                    if (!missile.isGuided()) {
                        Vector2f closest = MathUtils.getNearestPointOnLine(ship.getLocation(), missile.getLocation(),
                                Vector2f.add(missile.getLocation(),
                                        (Vector2f) (new Vector2f(missile.getVelocity()).scale(1000f)), null));
                        if (MathUtils.getDistanceSquared(closest, ship.getLocation()) >
                                ship.getShieldRadiusEvenIfNoShield()
                                * ship.getShieldRadiusEvenIfNoShield())
                            continue;
                    }
                    float weight = missile.getDamageAmount()
                            / MathUtils.getDistance(weapon.getLocation(), missile.getLocation());
                    if (missile.isMirv())
                        weight *= 1.5f;
                    if (missile.getSpec().getBehaviorJSON() != null
                            && missile.getSpec().getBehaviorJSON().has("triggerDistance"))
                        weight *= 2f;
                    if (weight > missileWeight) {
                        missileWeight = weight;
                        currMissile = missile;
                    }
                }
                float fighterWeight = 0;
                ShipAPI currFighter = null;
                for (ShipAPI fighter : engine.getShips()) {
                    // if (!fighter.isFighter())
                    // continue;
                    if (weapon.getSpec().getAIHints().contains(AIHints.PD_ONLY) && !fighter.isFighter())
                        continue;
                    if (fighter.getOwner() == ship.getOwner() || fighter.getOwner() == 100)
                        continue;
                    float distSqr = MathUtils.getDistanceSquared(weapon.getLocation(), fighter.getLocation());
                    if (distSqr > MSL_RANGE * MSL_RANGE)
                        continue;
                    if (weapon.distanceFromArc(fighter.getLocation()) > Math.max(0, (CONE - weapon.getArc()) / 2f))
                        continue;
                    if (fighter.getCustomData().containsKey(DATA_KEY)) {
                        HSIThreatSharedData data = (HSIThreatSharedData) fighter.getCustomData().get(DATA_KEY);
                        float dmg = data.getDMGToThis();
                        if (dmg >= 1.1f * (fighter.getHitpoints() + fighter.getArmorGrid().getArmorRating() * 2f))
                            continue;
                    }

                    float damagePotential = 0f;
                    if (fighter.getWing() != null) {
                        switch (fighter.getWing().getRole()) {
                            case BOMBER:
                                for (WeaponAPI wpn : fighter.getUsableWeapons()) {
                                    if (wpn.getSpec().getAIHints()
                                            .containsAll(EnumSet.of(AIHints.DANGEROUS, AIHints.STRIKE)))
                                        damagePotential += wpn.getDerivedStats().getBurstDamage();
                                }
                                damagePotential *= 1.25f;
                                break;
                            case SUPPORT:
                                for (WeaponAPI wpn : fighter.getUsableWeapons()) {
                                    if (wpn.getRange() * wpn.getRange() < distSqr)
                                        damagePotential += wpn.getDerivedStats().getDps();
                                }
                                damagePotential *= 0.75f;
                                break;
                            default:
                                for (WeaponAPI wpn : fighter.getUsableWeapons()) {
                                    if (wpn.getSpec().getAIHints()
                                            .containsAll(EnumSet.of(AIHints.DANGEROUS, AIHints.STRIKE))) {
                                        damagePotential += wpn.getDerivedStats().getBurstDamage();
                                    } else {
                                        damagePotential += wpn.getDerivedStats().getDps();
                                    }
                                }
                                break;
                        }
                    } else {
                        damagePotential = 2000f / ship.getArmorGrid().getArmorRating();
                    }
                    float weight = (float) (damagePotential / Math.sqrt(distSqr));
                    if (weight > fighterWeight) {
                        currFighter = fighter;
                        fighterWeight = weight;
                    }
                }
                CombatEntityAPI result = null;
                if (fighterWeight > missileWeight) {
                    result = currFighter;
                    targetShip = currFighter;
                    targetMissile = null;
                } else {
                    result = currMissile;
                    targetShip = null;
                    targetMissile = currMissile;
                }
                if (result != null) {
                    if (isMissile) {
                        shouldFire = true;
                        targetLoc = AIUtils.getBestInterceptPoint(weapon.getFirePoint(0), weapon.getProjectileSpeed(),
                                result.getLocation(), result.getVelocity());
                    }
                }
            } else if (isMissile) {
                if (targetMissile != null)
                    targetLoc = AIUtils.getBestInterceptPoint(weapon.getFirePoint(0), weapon.getProjectileSpeed(),
                            targetMissile.getLocation(), targetMissile.getVelocity());
                if (targetShip != null)
                    targetLoc = AIUtils.getBestInterceptPoint(weapon.getFirePoint(0), weapon.getProjectileSpeed(),
                            targetShip.getLocation(), targetShip.getVelocity());
            }
        }
        if ((hasExtraMissile && ammo.getAmmo() > 0 && guidingMissile.getItems().size() < MAX_TRACE
                && ammo.getCooldownRemaining() <= 0)) {
            float missileWeight = 0;
            MissileAPI currMissile = null;
            for (MissileAPI missile : engine.getMissiles()) {
                if (missile.getOwner() == ship.getOwner())
                    continue;
                if (missile.isFlare())
                    continue;
                if (missile.isFizzling() || missile.isFading())
                    continue;
                if (MathUtils.getDistanceSquared(weapon.getLocation(), missile.getLocation()) > MSL_RANGE
                        * MSL_RANGE)
                    continue;
                if (weapon.distanceFromArc(missile.getLocation()) > Math.max(0, (CONE - weapon.getArc()) / 2f))
                    continue;
                if (missile.getCustomData().containsKey(DATA_KEY)) {
                    HSIThreatSharedData data = (HSIThreatSharedData) missile.getCustomData().get(DATA_KEY);
                    float dmg = data.getDMGToThis();
                    if (dmg >= 1.1f * missile.getHitpoints())
                        continue;
                }
                if (!missile.isGuided()) {
                    Vector2f closest = MathUtils.getNearestPointOnLine(ship.getLocation(), missile.getLocation(),
                            Vector2f.add(missile.getLocation(),
                                    (Vector2f) (new Vector2f(missile.getVelocity()).scale(1000f)), null));
                    if (MathUtils.getDistanceSquared(closest, ship.getLocation()) >
                            ship.getShieldRadiusEvenIfNoShield()
                            * ship.getShieldRadiusEvenIfNoShield())
                        continue;
                }
                float weight = missile.getDamageAmount()
                        / MathUtils.getDistance(weapon.getLocation(), missile.getLocation());
                if (missile.isMirv())
                    weight *= 1.5f;
                if (missile.getSpec().getBehaviorJSON() != null
                        && missile.getSpec().getBehaviorJSON().has("triggerDistance"))
                    weight *= 2f;
                if (weight > missileWeight) {
                    missileWeight = weight;
                    currMissile = missile;
                }
            }
            float fighterWeight = 0;
            ShipAPI currFighter = null;
            for (ShipAPI fighter : engine.getShips()) {
                // if (!fighter.isFighter())
                // continue;
                if (weapon.getSpec().getAIHints().contains(AIHints.PD_ONLY) && !fighter.isFighter())
                    continue;
                if (fighter.getOwner() == ship.getOwner() || fighter.getOwner() == 100)
                    continue;
                float distSqr = MathUtils.getDistanceSquared(weapon.getLocation(), fighter.getLocation());
                if (distSqr > MSL_RANGE * MSL_RANGE)
                    continue;
                if (weapon.distanceFromArc(fighter.getLocation()) > Math.max(0, (CONE - weapon.getArc()) / 2f))
                    continue;
                if (fighter.getCustomData().containsKey(DATA_KEY)) {
                    HSIThreatSharedData data = (HSIThreatSharedData) fighter.getCustomData().get(DATA_KEY);
                    float dmg = data.getDMGToThis();
                    if (dmg >= 1.1f * (fighter.getHitpoints() + fighter.getArmorGrid().getArmorRating() * 2f))
                        continue;
                }

                float damagePotential = 0f;
                if (fighter.getWing() != null) {
                    switch (fighter.getWing().getRole()) {
                        case BOMBER:
                            for (WeaponAPI wpn : fighter.getUsableWeapons()) {
                                if (wpn.getSpec().getAIHints()
                                        .containsAll(EnumSet.of(AIHints.DANGEROUS, AIHints.STRIKE)))
                                    damagePotential += wpn.getDerivedStats().getBurstDamage();
                            }
                            damagePotential *= 1.25f;
                            break;
                        case SUPPORT:
                            for (WeaponAPI wpn : fighter.getUsableWeapons()) {
                                if (wpn.getRange() * wpn.getRange() < distSqr)
                                    damagePotential += wpn.getDerivedStats().getDps();
                            }
                            damagePotential *= 0.75f;
                            break;
                        default:
                            for (WeaponAPI wpn : fighter.getUsableWeapons()) {
                                if (wpn.getSpec().getAIHints()
                                        .containsAll(EnumSet.of(AIHints.DANGEROUS, AIHints.STRIKE))) {
                                    damagePotential += wpn.getDerivedStats().getBurstDamage();
                                } else {
                                    damagePotential += wpn.getDerivedStats().getDps();
                                }
                            }
                            break;
                    }
                } else {
                    damagePotential = 2000f / ship.getArmorGrid().getArmorRating();
                }
                float weight = damagePotential / distSqr;
                if (weight > fighterWeight) {
                    currFighter = fighter;
                    fighterWeight = weight;
                }
            }
            CombatEntityAPI result = null;
            if (fighterWeight > missileWeight) {
                result = currFighter;
            } else {
                result = currMissile;
            }
            if (result != null) {
                float facing = weapon.getCurrAngle();
                Vector2f currLoc = new Vector2f(0, 0);
                VectorUtils.rotateAroundPivot(bindedExtraMSL, new Vector2f(0f, 0f), facing, currLoc);
                Vector2f.add(weapon.getLocation(), currLoc, currLoc);
                MissileAPI msl = (MissileAPI) engine.spawnProjectile(ship, weapon, extraMSLKey, currLoc,
                        weapon.getCurrAngle(), null);
                if(msl.getSpec().getOnFireEffect()!=null)
                msl.getSpec().getOnFireEffect().onFire(msl, weapon, engine);
                guidingMissile.add(msl, 2f);
                ammo.Fire();
                if (msl.getAI() instanceof GuidedMissileAI) {
                    ((GuidedMissileAI) msl.getAI()).setTarget(result);
                    if (result.getCustomData().containsKey(DATA_KEY)) {
                        HSIThreatSharedData data = (HSIThreatSharedData) result.getCustomData().get(DATA_KEY);
                        data.addProj(msl);
                    }
                }
            }
        }
    }

    public boolean shouldFire() {
        if ((targetShip == null && targetMissile == null)||targetLoc==null)
            return false;
        return shouldFire && (Math.abs((MathUtils.getShortestRotation(this.weapon.getCurrAngle(),
                VectorUtils.getAngleStrict(this.weapon.getFirePoint(0),
                        targetLoc)))) <= (isBallistic ? 2.0f
                                : MSL_ANGLE)
                || this.weapon.getSlot().isHardpoint());
    }

    /**
     * Tells the weapon AI to reconsider whether it should be firing, before it
     * decides it should fire again.
     * 
     * Called when a group is toggled on/off.
     */
    public void forceOff() {
        this.shouldFire = false;
    }

    /**
     * @return location to aim at, with target leading if applicable. Can be null if
     *         the weapon has no target/isn't trying to aim anywhere.
     */
    public Vector2f getTarget() {
        if (targetShip != null || targetMissile != null)
            return targetLoc;
        return null;
    }

    /**
     * @return current target, if it's a ship. null otherwise.
     */
    public ShipAPI getTargetShip() {
        return targetShip;
    }

    /**
     * @return the weapon that this AI is controlling. That means the plugin should
     *         hold on to it when it's passed in in
     *         ModPlugin.pickWeaponAutofireAI().
     */
    public WeaponAPI getWeapon() {
        return weapon;
    }

    public MissileAPI getTargetMissile() {
        return targetMissile;
    }

}
