package data.ai.HSIAutoFirePlugins;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;

import com.fs.starfarer.api.Global;
import org.lazywizard.lazylib.MathUtils;
import org.lwjgl.util.vector.Vector2f;

import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.combat.listeners.AdvanceableListener;
import com.fs.starfarer.api.util.IntervalUtil;


public class HSIAutoFireShipData implements AdvanceableListener {
    private ShipAPI ship;
    private List<HSIAutoFireTargetingUnitData> ShipTargetingData = new ArrayList<>();
    private List<HSIAutoFireTargetingUnitData> MissileTargetingData = new ArrayList<>();
    private List<HSIAutoFireTargetingUnitData> FighterTargetingData = new ArrayList<>();
    private IntervalUtil scanTimer = new IntervalUtil(0.05f, 0.1f);

    private float maxRange = 1000f;

    public enum TYPE {
        SHIP, MISSILE, FIGHTER
    }

    public static HSIAutoFireShipData getInstance(ShipAPI ship) {
        if (ship.hasListenerOfClass(HSIAutoFireShipData.class)) {
            return ship.getListeners(HSIAutoFireShipData.class).get(0);
        } else {
            HSIAutoFireShipData d = new HSIAutoFireShipData(ship);
            ship.addListener(d);
            return d;
        }
    }

    public HSIAutoFireShipData(ShipAPI ship){
        this.ship = ship;
        for(WeaponAPI weapon:ship.getAllWeapons()){
            if(weapon.getRange()*1.25f>maxRange){
                maxRange = weapon.getRange()*1.25f;
            }
        }
    }

    public HSIAutoFireTargetingUnitData getBestTargetingData(TYPE type,float dist) {
        switch (type) {
            case FIGHTER:
                for(HSIAutoFireTargetingUnitData d:FighterTargetingData){
                    if(d.getDist()<=dist){
                        return d;
                    }
                }
                break;
            case MISSILE:
                for(HSIAutoFireTargetingUnitData d:MissileTargetingData){
                    if(d.getDist()<=dist){
                        return d;
                    }
                }
                break;
            case SHIP:
                for(HSIAutoFireTargetingUnitData d:ShipTargetingData){
                    if(d.getDist()<=dist){
                        return d;
                    }
                }
                break;
            default:
                break;

        }
        return null;
    }

    public List<HSIAutoFireTargetingUnitData> getBestTargetingDataInRange(int num, TYPE type,float dist) {
        switch (type) {
            case FIGHTER:
                if (FighterTargetingData.size() <= num) {
                    return new ArrayList<>(FighterTargetingData);
                } else {
                    return new ArrayList<>(FighterTargetingData.subList(0, num - 1));
                }
            case MISSILE:
                if (MissileTargetingData.size() <= num) {
                    return new ArrayList<>(MissileTargetingData);
                } else {
                    return new ArrayList<>(MissileTargetingData.subList(0, num - 1));
                }
            case SHIP:
                if (ShipTargetingData.size() <= num) {
                    return new ArrayList<>(ShipTargetingData);
                } else {
                    return new ArrayList<>(ShipTargetingData.subList(0, num - 1));
                }
        }
        return new ArrayList<>();
    }

    public void advance(float amount) {
        scanTimer.advance(amount);
        if(scanTimer.intervalElapsed()){
            Iterator<Object> si = Global.getCombatEngine().getShipGrid().getCheckIterator(ship.getLocation(),maxRange,maxRange);
            while (si.hasNext()){
                Object so = si.next();
                if(so instanceof ShipAPI){
                    ShipAPI s = (ShipAPI) so;
                    if(s.getOwner() == ship.getOwner()) continue;
                    if(s.isFighter()){

                    }
                }
            }
        }
    }

    private void sortData(TYPE type) {
        switch (type) {
            case FIGHTER:
                Collections.sort(FighterTargetingData, new HSIAutoFireTargetingUnitData.HSIAutoFireTargetingUnitDataScoreComparator());
                break;
            case MISSILE:
                Collections.sort(MissileTargetingData, new HSIAutoFireTargetingUnitData.HSIAutoFireTargetingUnitDataScoreComparator());
                break;
            case SHIP:
                Collections.sort(ShipTargetingData, new HSIAutoFireTargetingUnitData.HSIAutoFireTargetingUnitDataScoreComparator());
                break;
            default:
                break;
        }
    }

    private void sortAll(){
        sortData(TYPE.FIGHTER);
        sortData(TYPE.SHIP);
        sortData(TYPE.MISSILE);
    }
}
