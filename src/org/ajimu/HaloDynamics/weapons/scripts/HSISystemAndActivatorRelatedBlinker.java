package org.ajimu.HaloDynamics.weapons.scripts;

import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.EveryFrameWeaponEffectPlugin;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.util.FaderUtil;
import org.lazywizard.lazylib.MathUtils;
import org.magiclib.subsystems.MagicSubsystemsManager;

public class HSISystemAndActivatorRelatedBlinker implements EveryFrameWeaponEffectPlugin {
    //for Life and SibaiZhou only
    private FaderUtil blinker = new FaderUtil(0f,2f,2f,false,false);
    private ShipAPI ship = null;
    @Override
    public void advance(float amount, CombatEngineAPI engine, WeaponAPI weapon) {
        if(ship == null){
            ship = weapon.getShip();
        }
        if(ship == null) return;
        float minimum = ship.getFluxLevel()*0.4f;
        boolean subSystemOn = MagicSubsystemsManager.getSubsystemsForShipCopy(ship)!=null&&!MagicSubsystemsManager.getSubsystemsForShipCopy(ship).isEmpty()&&MagicSubsystemsManager.getSubsystemsForShipCopy(ship).get(0).isOn();
        boolean systemOn = ship.getSystem()!=null&&ship.getSystem().isOn();
        if(subSystemOn||systemOn){
            if(!blinker.isFadedIn()){
                blinker.fadeIn();
                if(subSystemOn) blinker.advance(amount*5f);
                if(systemOn) blinker.advance(amount*2f);
            }
        }else{
            if(blinker.isFadedIn()){
                blinker.fadeOut();
            }
            if(blinker.isFadedOut()){
                blinker.fadeIn();
            }
            blinker.advance(amount*(1f+ship.getFluxLevel()));
            if(ship.getTravelDrive().isChargedown()) blinker.advance(amount*10f);
        }
        float alpha = MathUtils.clamp(minimum+(1-minimum*blinker.getBrightness()),0,1);
    }
}