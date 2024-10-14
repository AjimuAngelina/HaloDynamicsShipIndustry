package data.shipsystems.scripts;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.CollisionClass;
import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.impl.combat.BaseShipSystemScript;
import com.fs.starfarer.api.loading.DamagingExplosionSpec;
import org.dark.shaders.distortion.DistortionShader;
import org.dark.shaders.distortion.RippleDistortion;
import org.lwjgl.util.vector.Vector2f;

import java.awt.*;

public class HSISpaceStorm extends BaseShipSystemScript {
    private RippleDistortion self = null;

    private ShipAPI ship = null;

    @Override
    public void apply(MutableShipStatsAPI stats, String id, State state, float effectLevel) {
        stats.getHullDamageTakenMult().modifyMult(id,0.1f);
        if (stats.getEntity() instanceof ShipAPI) {
            ship = (ShipAPI) stats.getEntity();
        } else {
            return;
        }
        if(ship == null) return;
        if(state.equals(State.IN)){
            if (self == null) {
                self = new RippleDistortion(ship.getLocation(), new Vector2f());
                self.setIntensity(0.1f);
                self.setSize(ship.getShieldRadiusEvenIfNoShield()*1.2f);
                DistortionShader.addDistortion(self);
            } else{
                self.setLocation(ship.getLocation());
                self.setIntensity(0.1f+effectLevel*1.25f);
                self.setSize(600f+ship.getShieldRadiusEvenIfNoShield()*1.2f*(1.05f-effectLevel));
            }
        }else if(state.equals(State.ACTIVE)){
            self = null;
        }else if(state.equals(State.OUT)){
            if (self == null) {
                self = new RippleDistortion(ship.getLocation(), new Vector2f());
                self.setIntensity(1.35f);
                self.setSize(ship.getShieldRadiusEvenIfNoShield()*1.2f*0.05f);
                DistortionShader.addDistortion(self);
            } else{
                self.setLocation(ship.getLocation());
                self.setIntensity(0.1f+effectLevel*1.25f);
                self.setSize(600f+ship.getShieldRadiusEvenIfNoShield()*1.2f*(0.05f));
            }
            Global.getCombatEngine().spawnDamagingExplosion(createExplosionSpec(1200f,1000f),ship,ship.getLocation());
        }
    }

    @Override
    public void unapply(MutableShipStatsAPI stats, String id) {
        stats.getHullDamageTakenMult().unmodify(id);
    }

    public DamagingExplosionSpec createExplosionSpec(float damage, float radius) {
        DamagingExplosionSpec spec = new DamagingExplosionSpec(
                0.15f, // duration
                radius, // radius
                radius, // coreRadius
                damage, // maxDamage
                damage*0.9f, // minDamage
                CollisionClass.PROJECTILE_FF, // collisionClass
                CollisionClass.PROJECTILE_FIGHTER, // collisionClassByFighter
                3f, // particleSizeMin
                5f, // particleSizeRange
                1f, // particleDuration
                0, // particleCount
                Color.white, // particleColor
                Color.white // explosionColor
        );
        spec.setDamageType(DamageType.ENERGY);
        //spec.setUseDetailedExplosion(true);
        //spec.setSoundSetId("explosion_guardian");
        return spec;
    }
}
