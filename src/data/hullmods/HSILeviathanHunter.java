package data.hullmods;

import com.fs.starfarer.api.combat.BaseHullMod;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;

public class HSILeviathanHunter extends BaseHullMod {
    protected  static  final float RANGE_BOUNS = 1.1f;
    protected static final float DAMAGE_BONUS = 10f;
    @Override
    public void advanceInCombat(ShipAPI ship, float amount) {
        if(ship.getSystem()!=null&&ship.getSystem().isActive()){
            ship.getMutableStats().getBallisticWeaponRangeBonus().modifyMult("HSI_LeviathanHunter",RANGE_BOUNS);
            ship.getMutableStats().getEnergyWeaponRangeBonus().modifyMult("HSI_LeviathanHunter",RANGE_BOUNS);
        }else{
            ship.getMutableStats().getBallisticWeaponRangeBonus().unmodify("HSI_LeviathanHunter");
            ship.getMutableStats().getEnergyWeaponRangeBonus().unmodify("HSI_LeviathanHunter");
        }
    }

    @Override
    public void applyEffectsBeforeShipCreation(ShipAPI.HullSize hullSize, MutableShipStatsAPI stats, String id) {
        stats.getDamageToCapital().modifyPercent(id,DAMAGE_BONUS);
        stats.getDamageToCruisers().modifyPercent(id,DAMAGE_BONUS);
    }

    @Override
    public String getDescriptionParam(int index, ShipAPI.HullSize hullSize) {
        if (index == 0)
            return (int) (RANGE_BOUNS*100f)+"%";
        if (index == 1)
            return (int) DAMAGE_BONUS+"%";
        return null;
    }
}
