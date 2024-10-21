package data.kit;

import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.util.Misc;
import data.ai.HSIThreatSharedData;
import org.lazywizard.lazylib.MathUtils;
import org.lwjgl.util.vector.Vector2f;

public class HSIAIUtils {
    public static final String DATA_KEY = "HSIThreatSharedData";
    public static boolean isAcceptableAimLocation(Vector2f location, WeaponAPI weapon) {
        if (Math.abs(weapon.distanceFromArc(location)) > 0) {
            return false;
        }
        float computeRange = weapon.getRange();
        return !(MathUtils.getDistanceSquared(location, weapon.getLocation()) > computeRange * computeRange);
    }

    public static boolean isOverKilled(CombatEntityAPI target){
        if(target.getCustomData().containsKey(DATA_KEY)){
            HSIThreatSharedData data = (HSIThreatSharedData) target.getCustomData().get(DATA_KEY);
            if(target instanceof ShipAPI){
                return data.getDMGToThis()>((ShipAPI) target).getArmorGrid().getArmorRating()*2f+target.getHitpoints();
            }else{
                return data.getDMGToThis()>target.getHitpoints()*1.1f;
            }
        }
        return false;
    }


    public static Vector2f getAimPointSimple(WeaponAPI weapon,CombatEntityAPI target){
        Vector2f l1 = new Vector2f(target.getLocation());
        Vector2f v1 = new Vector2f(target.getVelocity());
        float dist = Misc.getDistance(weapon.getLocation(),target.getLocation());
        float t1 = dist/weapon.getProjectileSpeed();
        return Vector2f.add(l1,(Vector2f) v1.scale(t1),null);
    }

    public static float evaluateShipScore(ShipAPI target,ShipAPI self){
        return 0;
    }

    public static Vector2f getBestFireTargetLocation(CombatEntityAPI target,WeaponAPI source){
        return  new Vector2f();
    }
}
