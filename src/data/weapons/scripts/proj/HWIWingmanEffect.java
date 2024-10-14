package data.weapons.scripts.proj;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.CollisionClass;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.CombatEngineLayers;
import com.fs.starfarer.api.combat.DamagingProjectileAPI;
import com.fs.starfarer.api.combat.ProximityExplosionEffect;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.combat.ShipwideAIFlags.AIFlags;
import com.fs.starfarer.api.loading.WeaponGroupSpec;
import com.fs.starfarer.api.loading.WeaponGroupType;

import data.ai.HSIWingManAI;

public class HWIWingmanEffect implements ProximityExplosionEffect {
    @Override
    public void onExplosion(DamagingProjectileAPI explosion, DamagingProjectileAPI originalProjectile) {
        CombatEngineAPI engine = Global.getCombatEngine();
        ShipHullSpecAPI spec = Global.getSettings().getHullSpec("HSI_Wingman");
        ShipVariantAPI v = Global.getSettings().createEmptyVariant("HSI_Wingman_Drone", spec);
        v.addWeapon("WS 000", "pdburst");
        WeaponGroupSpec g = new WeaponGroupSpec(WeaponGroupType.LINKED);
        g.addSlot("WS 000");
        g.setAutofireOnByDefault(true);
        v.addWeaponGroup(g);
        ShipAPI w = engine.createFXDrone(v);
        w.setLayer(CombatEngineLayers.ABOVE_SHIPS_AND_MISSILES_LAYER);
        w.setOwner(originalProjectile.getOwner());
        if(originalProjectile.getSource().isAlly()){
            w.setAlly(true);
        }
        w.setDrone(true);
        w.getAIFlags().setFlag(AIFlags.DRONE_MOTHERSHIP, 100000f, originalProjectile.getSource());
        w.getMutableStats().getEnergyWeaponDamageMult()
                .applyMods(originalProjectile.getSource().getMutableStats().getMissileWeaponDamageMult());
        w.getMutableStats().getMissileWeaponDamageMult()
                .applyMods(originalProjectile.getSource().getMutableStats().getMissileWeaponDamageMult());
        w.getMutableStats().getBallisticWeaponDamageMult()
                .applyMods(originalProjectile.getSource().getMutableStats().getMissileWeaponDamageMult());
        w.setCollisionClass(CollisionClass.FIGHTER);
        w.setFacing(originalProjectile.getFacing());
        Global.getCombatEngine().addEntity(w);
        w.getLocation().set(explosion.getLocation());
        w.setShipAI(new HSIWingManAI(w, originalProjectile.getSource()));
    }
}
