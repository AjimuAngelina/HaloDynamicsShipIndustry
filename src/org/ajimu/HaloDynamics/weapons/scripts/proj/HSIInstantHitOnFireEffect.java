package org.ajimu.HaloDynamics.weapons.scripts.proj;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.*;
import com.fs.starfarer.api.util.Misc;
import org.ajimu.HaloDynamics.kit.AjimusUtils;
import org.boxutil.util.CalculateUtil;
import org.lazywizard.lazylib.MathUtils;
import org.lazywizard.lazylib.VectorUtils;
import org.lazywizard.lazylib.combat.AIUtils;
import org.lwjgl.util.vector.Vector2f;

public class HSIInstantHitOnFireEffect implements OnFireEffectPlugin {

    protected static final boolean TEST = false;

    @Override
    public void onFire(DamagingProjectileAPI projectile, WeaponAPI weapon, CombatEngineAPI engine) {
        Vector2f start = projectile.getLocation();
        float dist = weapon.getRange()+weapon.getShip().getCollisionRadius()+20f;
        float velFacing = projectile.getFacing();
        boolean shieldHit = false;
        ShipAPI target = null;
        Vector2f point = null;
        Vector2f end = Vector2f.add(start,(Vector2f) Misc.getUnitVectorAtDegreeAngle(velFacing).scale(weapon.getRange()+30f),null);
        for(ShipAPI e: AIUtils.getNearbyEnemies(weapon.getShip(),weapon.getRange()+weapon.getShip().getCollisionRadius()+300f)){
            if(e.isShipWithModules()){
                for(ShipAPI module: e.getChildModulesCopy()){
                    boolean isUsingShield = module.getShield()!=null&&module.getShield().isOn();
                    boolean shouldConsiderShield = isUsingShield;
                    if(isUsingShield){
                        float shieldFacing = module.getShield().getFacing();
                        float arc = module.getShield().getActiveArc();
                        float linkFacing = VectorUtils.getAngle(module.getShieldCenterEvenIfNoShield(),start);
                        shouldConsiderShield = Math.abs(MathUtils.getShortestRotation(linkFacing, shieldFacing)) <= arc / 2f;
                    }
                    if(shouldConsiderShield){
                        if(CalculateUtil.checkIntersectionRayCircle(start,velFacing ,module.getShieldCenterEvenIfNoShield(),module.getShieldRadiusEvenIfNoShield())){
                            float d = MathUtils.getDistance(start,module.getLocation())-module.getShieldRadiusEvenIfNoShield();
                            if(d<dist){
                                dist = d;
                                target = module;
                                point = CalculateUtil.getNearestIntersectionRayCircle(start,velFacing,module.getShieldCenterEvenIfNoShield(),module.getShieldRadiusEvenIfNoShield());
                                shieldHit = true;
                            }
                        }
                    }else{
                        if(CalculateUtil.checkIntersectionRayCircle(start,velFacing,module.getLocation(),module.getCollisionRadius())){
                            if(e.getExactBounds() == null){
                                float d = MathUtils.getDistance(start,module.getLocation())-module.getCollisionRadius();
                                if(d<dist){
                                    dist = d;
                                    target = module;
                                    point = CalculateUtil.getNearestIntersectionRayCircle(start,velFacing,module.getLocation(),module.getCollisionRadius());
                                    shieldHit = false;
                                }
                            }else{
                                Vector2f hitPoint = AjimusUtils.getRayIntersectionOnBoundV2(start,end,module.getExactBounds(),module.getLocation(),module.getFacing());
                                if(hitPoint == null) continue;
                                float d = MathUtils.getDistance(start,hitPoint);
                                if(d<dist){
                                    dist = d;
                                    target = module;
                                    point = hitPoint;
                                    shieldHit = false;
                                }
                            }
                        }
                    }
                }
            }

                boolean isUsingShield = e.getShield()!=null&&e.getShield().isOn();
                boolean shouldConsiderShield = isUsingShield;
                if(TEST) Global.getLogger(this.getClass()).info(e.getName()+" using Shield "+shouldConsiderShield);
                if(isUsingShield){
                    float shieldFacing = e.getShield().getFacing();
                    float arc = e.getShield().getActiveArc();
                    float linkFacing = VectorUtils.getAngle(e.getShieldCenterEvenIfNoShield(),start);
                    shouldConsiderShield = Math.abs(MathUtils.getShortestRotation(linkFacing, shieldFacing)) <= arc / 2f;
                }
                if(TEST) Global.getLogger(this.getClass()).info(e.getName()+" shouldConsiderShield "+shouldConsiderShield);
                if(shouldConsiderShield){
                    if(CalculateUtil.checkIntersectionRayCircle(start,velFacing ,e.getShieldCenterEvenIfNoShield(),e.getShieldRadiusEvenIfNoShield())){
                        float d = MathUtils.getDistance(start,e.getLocation())-e.getShieldRadiusEvenIfNoShield();
                        if(TEST) Global.getLogger(this.getClass()).info(e.getName()+" intersect shield,dist :"+d);
                        if(d<dist){
                            dist = d;
                            target = e;
                            point = CalculateUtil.getNearestIntersectionRayCircle(start,velFacing,e.getShieldCenterEvenIfNoShield(),e.getShieldRadiusEvenIfNoShield());
                            shieldHit = true;
                        }
                    }else{
                        if(TEST) Global.getLogger(this.getClass()).info(e.getName()+" no intersect shield ");
                    }
                }else{
                    if(CalculateUtil.checkIntersectionRayCircle(start,velFacing,e.getLocation(),e.getCollisionRadius())){
                        if(e.getExactBounds() == null){
                            float d = MathUtils.getDistance(start,e.getLocation())-e.getCollisionRadius();
                            if(TEST) Global.getLogger(this.getClass()).info(e.getName()+" intersect bound,dist :"+d);
                            if(d<dist){
                                dist = d;
                                target = e;
                                point = CalculateUtil.getNearestIntersectionRayCircle(start,velFacing,e.getLocation(),e.getCollisionRadius());
                                shieldHit = false;
                            }
                        }else{
                            Vector2f hitPoint = AjimusUtils.getRayIntersectionOnBoundV2(start,end,e.getExactBounds(),e.getLocation(),e.getFacing());
                            if(hitPoint == null) continue;
                            float d = MathUtils.getDistance(start,hitPoint);
                            if(TEST) Global.getLogger(this.getClass()).info(e.getName()+" intersect bound,dist :"+d);
                            if(d<dist){
                                dist = d;
                                target = e;
                                point = hitPoint;
                                shieldHit = false;
                            }
                        }
                    }
                }
            }
        if (target != null && point != null) {
            engine.applyDamage(projectile, target, point,
                    projectile.getDamageAmount(), projectile.getDamageType(), projectile.getEmpAmount(),
                    false, false, projectile.getSource(), true);

            if (projectile.getProjectileSpec() != null && projectile.getProjectileSpec().getOnHitEffect() != null) {
                projectile.getProjectileSpec().getOnHitEffect().onHit(projectile, target, point, shieldHit, null, engine);
            }
            engine.removeEntity(projectile);
            if(TEST) Global.getLogger(this.getClass()).info(target.getName()+" instant hit ");
        }else{
            if(TEST) Global.getLogger(this.getClass()).info(" no target found ");
        }
    }
}
