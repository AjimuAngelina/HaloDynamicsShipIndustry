package org.ajimu.HaloDynamics.shipsystems.activators;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.util.IntervalUtil;
import org.ajimu.HaloDynamics.hullmods.HSIEntrophyFeedbackCapacitor;
import org.ajimu.HaloDynamics.hullmods.HSITurbulanceShieldListenerV2;
import org.ajimu.HaloDynamics.kit.HSII18nUtil;
import org.lazywizard.lazylib.MathUtils;
import org.lazywizard.lazylib.combat.AIUtils;
import org.magiclib.subsystems.MagicSubsystem;

import java.awt.*;

public class HSIAntiEntropyActivator extends MagicSubsystem {

    public HSIAntiEntropyActivator(ShipAPI ship) {
        super(ship);
    }

    private float maxRangeSelf = 0;
    private float minRangeSelf = 1000;

    private HSIEntrophyFeedbackCapacitor.HSIEntropyFeedbackCapacitorListener entropyListener = null;

    @Override
    protected void init() {
        super.init();
        for (WeaponAPI weapon : ship.getAllWeapons()) {
            float range = weapon.getRange();
            if (maxRangeSelf < range)
                maxRangeSelf = range;
            if (minRangeSelf > range)
                minRangeSelf = range;
        }
        entropyListener = (HSIEntrophyFeedbackCapacitor.HSIEntropyFeedbackCapacitorListener) ship.getCustomData().get(HSIEntrophyFeedbackCapacitor.HSIEntropyFeedbackCapacitorListener.KEY);
    }

    @Override
    public float getBaseActiveDuration() {
        if(entropyListener!=null){
            return 5-(Math.max(0,entropyListener.getTotalLevel()-25)*0.1f);
        }
        return 5;
    }

    @Override
    public float getBaseCooldownDuration() {
        return 15;
    }

    @Override
    protected int getMaxCharges() {
        return 1;
    }

    @Override
    public float getBaseChargeRechargeDuration() {
        return getBaseCooldownDuration();
    }

    @Override
    public float getBaseInDuration() {
        return 0.1f;
    }

    @Override
    public float getBaseOutDuration() {
        return 0.1f;
    }

    private IntervalUtil timer = new IntervalUtil(0.08f,0.15f);

    @Override
    public boolean shouldActivateAI(float amount) {
        timer.advance(amount);
        if(!timer.intervalElapsed()) return false;
        if(!canActivate()) return false;
        if(ship.getAI()==null) return false;
        boolean shouldDo = false;
        float weight = 0;
        if(entropyListener!=null){
            int level = entropyListener.getTotalLevel();
            if(ship.getFluxLevel()>0.6f){
                weight+=(1f-ship.getFluxLevel())*(1f-ship.getFluxLevel());
            }
            if(level>15){
                weight+= (float) (level - 15) /entropyListener.getMaxLevel();
            }
            ShipAPI target = null;
            if(ship.getShipTarget()!=null){
                target = ship.getShipTarget();
            }else{
                target = AIUtils.getNearestEnemy(ship);
            }
            if(target == null){
                weight-=2;
            }else if(MathUtils.getDistanceSquared(target.getLocation(),ship.getLocation())>Math.pow(maxRangeSelf+ship.getCollisionRadius()+target.getCollisionRadius(),2)){
                weight-=2;
            }else if(MathUtils.getDistanceSquared(target.getLocation(),ship.getLocation())>Math.pow(maxRangeSelf+ship.getCollisionRadius()+target.getCollisionRadius()+200,2)){
                weight-=1;
            }else{
                if(target.getFluxTracker().isOverloadedOrVenting()&&(target.getFluxTracker().getOverloadTimeRemaining()>5f||target.getFluxTracker().getTimeToVent()>5f)){
                    weight+=2;
                }else if(target.getFluxTracker().isOverloadedOrVenting()){
                    weight+=1f;
                }else if(target.getFluxLevel()>0.8f||(1f-target.getFluxLevel())*target.getMaxFlux()<500f){
                    weight+=0.5f;
                }
            }
        }
        shouldDo = weight>=1;
        return shouldDo;
    }

    public static final Color JITTER_COLOR = new Color(25, 171, 224, 55);
    public static final Color JITTER_UNDER_COLOR = new Color(25, 171, 224, 55);
    public static final Color AFTERIMAGE_COLOR = new Color(25, 171, 224, 155);

    private IntervalUtil afterImageTest = new IntervalUtil(0.2f, 0.2f);

    private static String id = "HSITSControlActivator";

    @Override
    public void onActivate() {
        super.onActivate();
        if(entropyListener!=null){
            ship.getMutableStats().getFluxCapacity().modifyFlat(id,entropyListener.getTotalLevel()*HSIEntrophyFeedbackCapacitor.EXTRA_CAP_PER_LEVEL);
            if(HSITurbulanceShieldListenerV2.hasShield(ship)){
                HSITurbulanceShieldListenerV2.getInstance(ship).getShield().setExtra(entropyListener.getTotalLevel()*HSIEntrophyFeedbackCapacitor.EXTRA_CAP_PER_LEVEL);
            }
        }
    }

    @Override
    public void advance(float amount, boolean isPaused) {
        if(!isPaused&&isOn()){
            float effectLevel = getEffectLevel();
                ship.getMutableStats().getTimeMult().modifyMult(id,(1f+effectLevel*entropyListener.getTotalLevel()/20f));
                if(ship == Global.getCombatEngine().getPlayerShip()){
                    Global.getCombatEngine().getTimeMult().modifyMult(id,1f/(1f+effectLevel*entropyListener.getTotalLevel()/20f));
                }
                float jitterLevel = (float) (Math.pow(effectLevel, 2));
                ship.setJitter(this, JITTER_COLOR, jitterLevel, 1, 0, jitterLevel * 3f);
                ship.setJitterUnder(this, JITTER_UNDER_COLOR, jitterLevel, 15, 0f, 4f + jitterLevel * 3f);
                afterImageTest.advance(Global.getCombatEngine().getElapsedInLastFrame());
                if (afterImageTest.intervalElapsed()) {
                    ship.addAfterimage(AFTERIMAGE_COLOR, 0, 0, ship.getVelocity().getX() * (-1),
                            ship.getVelocity().getY() * (-1), 1f, 0.1f, 0.3f, 0.1f, false, true, false);
                }
                ship.getFluxTracker().decreaseFlux(ship.getMaxFlux()*0.05f*amount);
        }
    }

    @Override
    public void onFinished() {
        super.onFinished();
        ship.getMutableStats().getTimeMult().unmodify(id);
        Global.getCombatEngine().getTimeMult().unmodify(id);
        ship.getMutableStats().getFluxCapacity().unmodify(id);
    }

    @Override
    public boolean canActivate() {
        return super.canActivate()&&(entropyListener==null||(entropyListener.getLock_dissipation()<=0));
    }

    @Override
    public String getDisplayText() {
        return HSII18nUtil.getShipSystemString("HSIAntiEntropyName");
    }
}
