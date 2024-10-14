package data.hullmods.ShieldMod;

import com.fs.starfarer.api.combat.ShipAPI;
import data.kit.AjimusUtils;
import data.kit.HSII18nUtil;
import org.lwjgl.util.vector.Vector2f;

import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;

import data.hullmods.HSITurbulanceShieldListenerV2;
import data.hullmods.HSITurbulanceShieldListenerV2.ParamType;

public class HSIHardenShield extends HSIBaseShieldModEffect {
    protected static final int REDUCE_THRESHOLD = 200;
    protected static final float EFFICIENCY_BUFF = 0.72f;

    protected  static  final float MAX_REDUCE_CONST = 75f;

    protected  static  final float MAX_REDUCE_PERCENT = 0.15f;

    protected static final float SHIELD_LIM_REDUCTION = 10f;

    @Override
    public float processShieldEffect(float processedDamage, ParamType type, DamageAPI damage, Vector2f point) {
        if (processedDamage >= REDUCE_THRESHOLD) {
            float couldReduce = processedDamage-REDUCE_THRESHOLD;
            float toReduce = 0f;
            if(couldReduce > 0){
                toReduce = Math.max(Math.min(couldReduce,MAX_REDUCE_CONST),couldReduce*MAX_REDUCE_PERCENT);
            }
            return processedDamage - toReduce;
        }
        return processedDamage;
    }

    @Override
    public void applyShieldModificationsAfterShipCreation(HSITurbulanceShieldListenerV2 shield) {
        shield.getStats().getShieldEffciency().modifyMult(shield.getShip().getId() + spec.getId(), EFFICIENCY_BUFF);
        shield.getStats().getShieldCap().modifyMult(getStandardId(shield),(100f-SHIELD_LIM_REDUCTION)/100f);
    }

    public String getDescriptionParam(int index, HullSize hullSize) {
        if (index == 0)
            return "" + (int) (100f-EFFICIENCY_BUFF*100f)+"%";
        if(index==1)
            return (int)SHIELD_LIM_REDUCTION+"%";
        if (index == 2)
            return "" + (int) REDUCE_THRESHOLD;
        if (index == 3)
            return "" + (int) (MAX_REDUCE_PERCENT*100f) + "%";
        if (index == 4)
            return "" + (int) MAX_REDUCE_CONST;

        return null;
    }

    @Override
    public boolean isApplicableToShip(ShipAPI ship) {
        return super.isApplicableToShip(ship)&&!AjimusUtils.hasIncompatible(Incompatible,spec,ship);
    }

    @Override
    public String getUnapplicableReason(ShipAPI ship) {
        if(!super.isApplicableToShip(ship)) {
            return super.getUnapplicableReason(ship);
        }else{
            return HSII18nUtil.getHullModString("HSIShieldModIncompatible");
        }
    }
}
