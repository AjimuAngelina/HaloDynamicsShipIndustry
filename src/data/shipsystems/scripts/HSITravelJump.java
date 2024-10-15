package data.shipsystems.scripts;

import org.lwjgl.util.vector.Vector2f;
import org.magiclib.util.MagicLensFlare;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.impl.combat.BaseShipSystemScript;
import com.fs.starfarer.api.plugins.ShipSystemStatsScript;
import com.fs.starfarer.api.util.Misc;

import data.kit.AjimusUtils;
import data.kit.HSIVisualUtils;
import data.weapons.scripts.beam.HWIFMBeamEffect;

public class HSITravelJump extends BaseShipSystemScript {
    private boolean once = true;// 入场
    private boolean landed = false;
    private boolean onceFx = false;
    public CombatEngineAPI engine = Global.getCombatEngine();
    private ShipAPI ship;
    private int wait = 15;

    public void apply(MutableShipStatsAPI stats, String id, State state, float effectLevel) {
        if (stats.getEntity() instanceof ShipAPI) {
            ship = (ShipAPI) stats.getEntity();
        } else {
            return;
        }
        if (once||Global.getCombatEngine().isSimulation()) {
            if (!landed) {
                Vector2f land = evaluateLandLocationForStart(ship);
                ship.getLocation().set(land);
                landed = true;
                stats.getMaxSpeed().modifyMult(id, 0f);
                stats.getAcceleration().modifyMult(id, 0f);
                stats.getDeceleration().modifyMult(id, 0f);
            }
            if (wait > 0) {
                wait--;
            } else if (wait == 0) {
                ship.turnOffTravelDrive();
                wait--;
            }
            if (state == State.OUT) {
                ship.setExtraAlphaMult(1 - effectLevel);
                stats.getMaxSpeed().modifyMult(id, (1 - effectLevel));
                stats.getAcceleration().modifyMult(id, (1 - effectLevel));
                stats.getDeceleration().modifyMult(id, (1 - effectLevel));
                if (!onceFx) {
                    onceFx = true;
                    HSIVisualUtils.easyRippleOut(ship.getLocation(), new Vector2f(ship.getVelocity()),
                            ship.getCollisionRadius() * 3f, 100f, 1f, 20f);
                    MagicLensFlare.createSharpFlare(engine, ship, ship.getLocation(), 9f,
                            ship.getCollisionRadius() * 1.5f, ship.getFacing() + 90f,
                            HWIFMBeamEffect.EXPLOSION_UNDERCOLOR, HWIFMBeamEffect.STANDARD_RIFT_COLOR);
                    Global.getSoundPlayer().playSound("mine_ping", 1f, 2f, ship.getLocation(), ship.getVelocity());
                }
            } else {
                ship.setExtraAlphaMult(0f);
            }
        } else {
            if (state == ShipSystemStatsScript.State.OUT) {
                stats.getMaxSpeed().unmodify(id);
            } else {
                stats.getMaxSpeed().modifyFlat(id, 600f * effectLevel);
                stats.getAcceleration().modifyFlat(id, 600f * effectLevel);
                // stats.getAcceleration().modifyPercent(id, 200f * effectLevel);
            }
        }
    }

    public void unapply(MutableShipStatsAPI stats, String id) {
        stats.getMaxSpeed().unmodify(id);
        stats.getMaxTurnRate().unmodify(id);
        stats.getTurnAcceleration().unmodify(id);
        stats.getAcceleration().unmodify(id);
        stats.getDeceleration().unmodify(id);
        once = false;
    }

    protected Vector2f evaluateLandLocationForStart(ShipAPI ship) {
        float dist = Math.min(Global.getCombatEngine().getMapHeight()*0.33f,Math.min(ship.getMaxSpeedWithoutBoost() + 600f, 700f)
                * (engine.getContext().getInitialDeploymentBurnDuration() + 4f));
        Vector2f base = ship.getLocation();
        Vector2f extend = (Vector2f) Misc.getUnitVectorAtDegreeAngle(ship.getFacing()).scale(dist);
        Vector2f predictedLandLocation = Vector2f.add(extend, base, null);
        predictedLandLocation = AjimusUtils.findClearLocation(predictedLandLocation, ship.getCollisionRadius());
        return predictedLandLocation;
    }
}
