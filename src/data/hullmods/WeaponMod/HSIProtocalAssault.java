package data.hullmods.WeaponMod;

import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;

public class HSIProtocalAssault extends HSIBaseWeaponModEffect{
    protected static final float BUFF = 10f;

    protected static final float lim = 0.6f;

    @Override
    public void advanceInCombat(ShipAPI ship, float amount) {
        float level = Math.min(1,ship.getFluxLevel()/lim);
        if(isSMod(ship)){
            float op = 0;
            float hop = 0;
            for(WeaponAPI weapon:ship.getAllWeapons()){
                if(weapon.getSpec().getWeaponId().startsWith("HSI")){
                    hop+=weapon.getSpec().getOrdnancePointCost((ship.getCaptain()!=null)?ship.getCaptain().getStats():null,ship.getMutableStats());
                }
                op+=weapon.getSpec().getOrdnancePointCost((ship.getCaptain()!=null)?ship.getCaptain().getStats():null,ship.getMutableStats());
            }
            if(hop/op>=0.8f)
            level*=1.5f;
        }
        ship.getMutableStats().getBallisticRoFMult().modifyPercent(getStandardId(ship),BUFF*level);
        ship.getMutableStats().getEnergyRoFMult().modifyPercent(getStandardId(ship),BUFF*level);
        //ship.getMutableStats().getBallisticWeaponFluxCostMod().modifyMult(getStandardId(ship),(100f-BUFF*level)/100f);
        //ship.getMutableStats().getEnergyWeaponFluxCostMod().modifyPercent(getStandardId(ship),(100f-BUFF*level)/100f);

    }

    @Override
    public boolean hasSModEffect() {
        return true;
    }

    @Override
    public String getSModDescriptionParam(int index, ShipAPI.HullSize hullSize) {
        if(index==0) return "80%";
        if(index==1){
            return "x1.5";
        }
        return null;
    }

    @Override
    public String getDescriptionParam(int index, ShipAPI.HullSize hullSize) {
        if(index==0) return (int)BUFF+"%";
        if(index==1) return (int)BUFF+"%";
        if(index==2) return (int)(lim*100f)+"%";
        if(index==3) return (int)(600)+"";
        return null;
    }
}
