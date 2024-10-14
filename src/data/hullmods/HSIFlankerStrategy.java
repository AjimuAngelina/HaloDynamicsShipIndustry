package data.hullmods;

import org.lazywizard.lazylib.combat.AIUtils;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.BaseHullMod;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipCommand;
import com.fs.starfarer.api.util.Misc;

public class HSIFlankerStrategy extends BaseHullMod{

    public void advanceInCombat(ShipAPI ship, float amount) {   
        ShipAPI closest = AIUtils.getNearestEnemy(ship);
        if(closest!=null&&Misc.getDistance(closest.getLocation(), ship.getLocation())<ship.getAllWeapons().get(0).getRange()){
            ship.giveCommand(ShipCommand.ACCELERATE_BACKWARDS, closest.getLocation(), 0);
            //Global.getCombatEngine().headInDirectionWithoutTurning(closest, Misc.getAngleInDegrees(ship.getLocation(), closest.getLocation())+180f, ship.getMaxSpeed());
        }
    }
}
