package data.kit;

import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import org.lazywizard.lazylib.MathUtils;
import org.lwjgl.util.vector.Vector2f;

public class HSIAIUtils {
    public static boolean isAcceptableAimLocation(Vector2f location, WeaponAPI weapon) {
        if (Math.abs(weapon.distanceFromArc(location)) > 0) {
            return false;
        }
        float computeRange = weapon.getRange();
        for(String tag:weapon.getSpec().getTags()){
            if(tag.startsWith(HSIIds.SPECIAL_TAG.EXTENDRANGE)){
                String exr = tag.split(HSIIds.SPECIAL_TAG.EXTENDRANGE)[0];
                float ex = Float.parseFloat(exr);
                computeRange+=ex;
            }
        }
        if (MathUtils.getDistanceSquared(location, weapon.getLocation()) > computeRange * computeRange)
            return false;
        return true;
    }

    public static float evaluateShipScore(ShipAPI target,ShipAPI self){
        return 0;
    }

    public static Vector2f getBestFireTargetLocation(CombatEntityAPI target,WeaponAPI source){
        return  new Vector2f();
    }
}
