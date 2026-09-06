package org.ajimu.HaloDynamics.weapons.scripts;

import com.fs.starfarer.api.combat.*;
import org.ajimu.HaloDynamics.ai.HSIPDCoordinator;
import org.ajimu.HaloDynamics.ai.HSIPDCoordinator.Profile;
import org.ajimu.HaloDynamics.ai.HSIPDCoordinator.TargetSolution;
import org.ajimu.HaloDynamics.ai.HSIThreatSharedData;
import org.ajimu.HaloDynamics.kit.HSIExtraAmmoTracker;
import org.lazywizard.lazylib.VectorUtils;
import org.lwjgl.util.vector.Vector2f;

import java.util.*;

public class HWIMGSystemWeapon implements EveryFrameWeaponEffectPlugin {
    public static final String DATA_KEY = "HSIThreatSharedData";
    private boolean init = true;
    private ShipAPI ship;
    private HWIMGSystemData data;
    private HSIExtraAmmoTracker ammoTracker;
    private HSIPDCoordinator coordinator;
    public void advance(float amount, CombatEngineAPI engine, WeaponAPI weapon) {
        if(init){
            init = init(weapon);
        }
        if(init) return;
        ammoTracker.advance(amount);
        if(weapon.isDisabled()||ship.getFluxTracker().isOverloadedOrVenting()||!ship.isAlive()||ship.isHoldFire()||
        (ship.getPhaseCloak()!=null&&!ship.getPhaseCloak().getSpecAPI().isFiringAllowed()&&ship.getPhaseCloak().isActive())) return;
        if(!ammoTracker.isAvailable()||ammoTracker.getAmmo()<=0) return;
        TargetSolution chosen = coordinator.acquireTarget(weapon, Profile.SHORT_RANGE_MISSILE,
                data.getRange(), data.getProjectileSpeed(), data.getDamage());
        if(chosen!=null) {
            float facing = weapon.getCurrAngle();
            Vector2f currLoc = new Vector2f(0, 0);
            VectorUtils.rotateAroundPivot(data.getBoundLocation().get(0), new Vector2f(0f, 0f), facing, currLoc);
            Vector2f.add(weapon.getLocation(), currLoc, currLoc);
            MissileAPI msl = (MissileAPI) engine.spawnProjectile(ship, weapon, data.getWeapon(), currLoc,
                    weapon.getCurrAngle(), null);
            if(msl.getSpec().getOnFireEffect()!=null)
                msl.getSpec().getOnFireEffect().onFire(msl, weapon, engine);
            ammoTracker.Fire();
            if (msl.getAI() instanceof GuidedMissileAI) {
                ((GuidedMissileAI) msl.getAI()).setTarget(chosen.getTarget());
            }
            coordinator.registerProjectile(msl,chosen.getTarget(),Profile.SHORT_RANGE_MISSILE);
            HSIThreatSharedData.addProjAuto(msl,chosen.getTarget());
        }
    }

    private boolean init(WeaponAPI weapon){
        ship = weapon.getShip();
        data = HWIMGSystemDataProvider.data.get(weapon.getSpec().getWeaponId());
        if(data == null) return true;
        ammoTracker = new HSIExtraAmmoTracker(data.getAmmo(),data.getRegen(),data.getAmmo()/2,data.getCooldown());
        coordinator = HSIPDCoordinator.getInstance();
        return false;
    }


    public static class HWIMGSystemData{
        private float cooldown = 1f;
        private int ammo = 4;
        private String weapon = "";
        private float regen = 1f;
        private float range = 1000f;
        /** 内置拦截弹用于开火前可达性估算的速度。 */
        private float projectileSpeed = 500f;
        /** 内置拦截弹用于火力预留的单发伤害。 */
        private float damage = 250f;
        private List<Vector2f> boundLocation = new ArrayList<>();

        public HWIMGSystemData(float cooldown,int ammo,String weapon,float regen,float range,float projectileSpeed,
                              float damage,List<Vector2f> boundLocation){
            setAmmo(ammo);
            setWeapon(weapon);
            setCooldown(cooldown);
            setRegen(regen);
            setRange(range);
            this.projectileSpeed = projectileSpeed;
            this.damage = damage;
            this.boundLocation = boundLocation;
        }

        public float getCooldown() {
            return cooldown;
        }

        public void setCooldown(float cooldown) {
            this.cooldown = cooldown;
        }

        public int getAmmo() {
            return ammo;
        }

        public void setAmmo(int ammo) {
            this.ammo = ammo;
        }

        public String getWeapon() {
            return weapon;
        }

        public void setWeapon(String weapon) {
            this.weapon = weapon;
        }

        public float getRegen() {
            return regen;
        }

        public void setRegen(float regen) {
            this.regen = regen;
        }

        public float getRange() {
            return range;
        }

        public void setRange(float range) {
            this.range = range;
        }

        public List<Vector2f> getBoundLocation() {
            return boundLocation;
        }

        /** @return 内置拦截弹的预计飞行速度 */
        public float getProjectileSpeed() {
            return projectileSpeed;
        }

        /** @return 内置拦截弹的单发预计伤害 */
        public float getDamage() {
            return damage;
        }
    }

    public static class HWIMGSystemDataProvider{
        public static Map<String,HWIMGSystemData> data = new HashMap<>();
        static{
            data.put("HWI_Duality",new HWIMGSystemData(2f,4,"HWI_MGSystem_M",0.15f,1100f,500f,250f,
                    new ArrayList<Vector2f>(Arrays.asList(new Vector2f(-6,6)))));
        }
    }

}
