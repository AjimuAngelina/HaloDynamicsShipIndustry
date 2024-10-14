package data.ai.HSIFighterAI;


import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.*;
import com.fs.starfarer.api.util.IntervalUtil;
import org.lazywizard.lazylib.combat.AIUtils;

import java.util.EnumSet;
import java.util.Iterator;

public class HSIDogFightAI implements ShipAIPlugin{
    /*
    设计目的：一种可在一定范围内自行索敌，主动向导弹和敌战机发动攻击的近距离支援机。
     */
    private ShipwideAIFlags flags = new ShipwideAIFlags();
    private ShipAPI ship;
    private ShipAPI sourceShip;
    private float nofire = 0;
    private float furthestAttackWeaponRange = 0;
    private float shortestAttackWeaponRange = 500;
    private float rangeForDecision = 0;
    private CombatEntityAPI target;
    private FighterWingAPI wing;

    private boolean canelThisFrame = false;
    private IntervalUtil scannerInterval = new IntervalUtil(0.2f,0.4f);

    public HSIDogFightAI(ShipAPI ship) {
        this.ship = ship;
        for (WeaponAPI weapon : ship.getAllWeapons()) {
            if(!ship.getWeaponGroupFor(weapon).isAutofiring()){
                ship.getWeaponGroupFor(weapon).toggleOn();
            }
        }
        rangeForDecision = furthestAttackWeaponRange*0.6f+shortestAttackWeaponRange*0.4f;
        wing = ship.getWing();
    }

    @Override
    public void advance(float amount) {
        if(Global.getCombatEngine().isPaused()) return;
        if(nofire>0){
            nofire-=amount;
            return;
        }
        scannerInterval.advance(amount);
        if(target==null&&scannerInterval.intervalElapsed()){
            scan();
        }
        if(canelThisFrame){
            canelThisFrame = false;
            return;
        }
        if(target==null){
            regroup(amount);
        }else{
            if(sourceShip!=null&&sourceShip.isPullBackFighters()){
                regroup(amount);
            }else{
                if(target instanceof ShipAPI){
                    ShipAPI t  = (ShipAPI) target;
                    if(t.isFighter()){
                        dogFight(amount);
                    }else{
                        regroup(amount);
                    }
                }else{
                    dogFight(amount);
                }
            }
        }
    }

    private void scan(){
        Iterator<Object> s = Global.getCombatEngine().getShipGrid().getCheckIterator(ship.getLocation(),2000f,2000f);
        while (s.hasNext()){
            Object o = s.next();
            if(o instanceof ShipAPI){
                if(((ShipAPI) o).getOwner()==ship.getOwner()) continue;
                if(!((ShipAPI) o).isFighter()) continue;
                
            }
        }
    }

    private void regroup(float amount){

    }

    private void dogFight(float amount){

    }


    @Override
    public void cancelCurrentManeuver() {
        canelThisFrame = true;
    }

    @Override
    public void forceCircumstanceEvaluation() {
        scannerInterval.forceIntervalElapsed();
    }

    @Override
    public ShipwideAIFlags getAIFlags() {
        return flags;
    }

    @Override
    public ShipAIConfig getConfig() {
        return null;
    }

    @Override
    public boolean needsRefit() {
        return sourceShip != null && sourceShip.isPullBackFighters() && ship.getHitpoints() < ship.getMaxHitpoints();
    }

    @Override
    public void setDoNotFireDelay(float amount) {
        nofire = amount;
    }


}