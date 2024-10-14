package data.hullmods;

import com.fs.starfarer.api.combat.BaseHullMod;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponSize;

public class HSIPocketCapital extends BaseHullMod {
    protected float DMG_BUFF = 10f;
    protected float RELOAD_BUFF = 40f;
    public void applyEffectsBeforeShipCreation(HullSize hullSize,
											   MutableShipStatsAPI stats, String id) {
        stats.getBallisticAmmoRegenMult().modifyPercent(id, RELOAD_BUFF);
        stats.getEnergyAmmoRegenMult().modifyPercent(id, RELOAD_BUFF);
	}
    public void applyEffectsAfterShipCreation(ShipAPI ship, String id) {
        for(WeaponAPI weapon:ship.getAllWeapons()){
            if(weapon.getSize().equals(WeaponSize.MEDIUM)){
                weapon.getDamage().getModifier().modifyMult(id, (1f+DMG_BUFF/100f));
            }
        }
    }
    public String getDescriptionParam(int index, HullSize hullSize) {
        if (index == 0)
            return "" + (int) DMG_BUFF + "%";
        if (index == 1)
            return "" + (int) RELOAD_BUFF + "%";
        return null;
    }
}