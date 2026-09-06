package org.ajimu.HaloDynamics.shipsystems.scripts;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.impl.combat.BaseShipSystemScript;
import org.ajimu.HaloDynamics.kit.HSII18nUtil;

public class HSITide extends BaseShipSystemScript {

    private ShipAPI ship;
    private CombatEngineAPI engine = Global.getCombatEngine();
    //ACTIVATED
    protected static final float SPEED_DEBUFF = 0.1f;
    protected static final float MANUVER_BUFF = 100f;
    protected static final float RANGE_BUFF = 160f;
    protected static final float ROF_BUFF = 250f;
    //DEACTIVATED
    protected static final float SPEED_BUFF = 30f;
    protected static final float ROF_DEBUFF = 0.66f;
    protected static final float DISPASSTION_BUFF = 50f;

    public void apply(MutableShipStatsAPI stats, String id, State state, float effectLevel) {
        if (stats.getEntity() instanceof ShipAPI) {
            ship = (ShipAPI) stats.getEntity();
        } else {
            return;
        }

        if(state.equals(State.IDLE)||state.equals(State.COOLDOWN)) {
            unapply(stats,id);
            if(engine.getPlayerShip().equals(ship)) {
                Global.getCombatEngine().maintainStatusForPlayerShip("HSITideOff",
                        "graphics/icons/hullsys/ammo_feeder.png", ship.getSystem().getDisplayName(), HSII18nUtil.getShipSystemString("HSITideDeActivated"),
                        true);
            }
        }else {
            stats.getMaxSpeed().modifyMult(id, 1f - (1f - SPEED_BUFF) * effectLevel);
            stats.getTurnAcceleration().modifyPercent(id, MANUVER_BUFF * effectLevel);
            stats.getAcceleration().modifyPercent(id, MANUVER_BUFF * effectLevel);
            stats.getDeceleration().modifyPercent(id, MANUVER_BUFF * effectLevel);
            stats.getEnergyWeaponRangeBonus().modifyPercent(id, RANGE_BUFF * effectLevel);
            stats.getEnergyRoFMult().modifyPercent(id, ROF_BUFF * effectLevel);

            stats.getMaxSpeed().unmodify(id);
            stats.getEnergyRoFMult().unmodify(id);
            stats.getBallisticRoFMult().unmodify(id);
            stats.getFluxDissipation().unmodify(id);
            if(engine.getPlayerShip().equals(ship)){
                Global.getCombatEngine().maintainStatusForPlayerShip("HSITideOn",
                            "graphics/icons/hullsys/ammo_feeder.png", ship.getSystem().getDisplayName(), HSII18nUtil.getShipSystemString("HSITideActivated"),
                            false);
            }
        }

    }

    public void unapply(MutableShipStatsAPI stats, String id) {
        if (stats.getEntity() instanceof ShipAPI) {
            ship = (ShipAPI) stats.getEntity();
        } else {
            return;
        }
        stats.getMaxSpeed().unmodify(id);
        stats.getTurnAcceleration().unmodify(id);
        stats.getAcceleration().unmodify(id);
        stats.getDeceleration().unmodify(id);
        stats.getEnergyWeaponRangeBonus().unmodify(id);
        stats.getEnergyRoFMult().unmodify(id);

        stats.getMaxSpeed().modifyFlat(id, SPEED_BUFF);
        stats.getEnergyRoFMult().modifyMult(id,ROF_DEBUFF);
        stats.getBallisticRoFMult().modifyMult(id,ROF_DEBUFF);
        stats.getFluxDissipation().modifyPercent(id,DISPASSTION_BUFF);
    }

}
