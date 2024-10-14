package data.shipsystems.scripts;

import java.awt.Color;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.impl.combat.BaseShipSystemScript;

import data.hullmods.HSITurbulanceShieldListenerV2;

public class HSIFortifiedShield extends BaseShipSystemScript {
    private ShipAPI ship;
    private CombatEngineAPI engine = Global.getCombatEngine();

    public void apply(MutableShipStatsAPI stats, String id, State state, float effectLevel) {
        if (stats.getEntity() instanceof ShipAPI) {
            ship = (ShipAPI) stats.getEntity();
        } else {
            return;
        }
        if(ship.hasListenerOfClass(HSITurbulanceShieldListenerV2.class)){
            ship.getListeners(HSITurbulanceShieldListenerV2.class).get(0).getStats().getShieldEffciency().modifyMult(id, effectLevel*0.1f);
            ship.setJitter(new Object(), new Color(200, 75, 75, 255), (1 - effectLevel)*2f, 1, 0f, 15f);
        }
    }

    public void unapply(MutableShipStatsAPI stats, String id) {
        if (stats.getEntity() instanceof ShipAPI) {
            ship = (ShipAPI) stats.getEntity();
        } else {
            return;
        }
        if(ship.hasListenerOfClass(HSITurbulanceShieldListenerV2.class)){
            ship.getListeners(HSITurbulanceShieldListenerV2.class).get(0).getStats().getShieldEffciency().unmodify(id);
        }
    }

}
