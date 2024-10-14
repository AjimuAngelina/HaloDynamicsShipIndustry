package data.weapons.scripts.proj;

import java.awt.Color;
import java.util.Iterator;

import org.lazywizard.lazylib.combat.AIUtils;
import org.lwjgl.util.vector.Vector2f;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.AsteroidAPI;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.DamagingProjectileAPI;
import com.fs.starfarer.api.combat.MissileAPI;
import com.fs.starfarer.api.combat.OnFireEffectPlugin;
import com.fs.starfarer.api.combat.ProximityExplosionEffect;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.util.Misc;

import data.kit.HSIAutoFireTargetPicker;
import data.kit.HSIIds;

public class HWIMassDriverProjectile implements OnFireEffectPlugin, ProximityExplosionEffect {
    public static enum MassDriverType {
        SHOCK, ARC, EXPLODE;
    }

    protected static final float FLUX_DISCOUNT = 0.5f;

    @Override
    public void onFire(DamagingProjectileAPI projectile, WeaponAPI weapon, CombatEngineAPI engine) {
        CombatEntityAPI target = HSIAutoFireTargetPicker.PickAutoFireTarget(weapon);
        MassDriverType shot = MassDriverType.SHOCK;
        if (target == null) {
            target = AIUtils.getNearestEnemy(projectile);
            if(target==null){
                return;
            }
        } 
        if (target instanceof ShipAPI) {
            ShipAPI targetShip = (ShipAPI) target;
            if (targetShip.getShield() != null && targetShip.getShield().isOn()) {
                shot = MassDriverType.SHOCK;
            } else if (targetShip.isFighter() || targetShip.isDrone()) {
                shot = MassDriverType.ARC;
            } else {
                shot = MassDriverType.EXPLODE;
            }
        } else if (target instanceof MissileAPI) {
            shot = MassDriverType.ARC;
        }
        DamagingProjectileAPI proj = projectile;
        switch (shot) {
            case ARC:
                proj = (DamagingProjectileAPI) engine.spawnProjectile(weapon.getShip(), weapon,
                        weapon.getSpec().getWeaponId() + "_Arc",
                        projectile.getLocation(), projectile.getFacing(), null);
                ShipAPI source = weapon.getShip();
                if (source != null) {
                    source.getFluxTracker().decreaseFlux(weapon.getFluxCostToFire() * FLUX_DISCOUNT);
                }
                engine.removeEntity(projectile);
                break;
            case SHOCK:
                proj = (DamagingProjectileAPI) engine.spawnProjectile(weapon.getShip(), weapon,
                        weapon.getSpec().getWeaponId() + "_Shock",
                        projectile.getLocation(), projectile.getFacing(), null);
                engine.removeEntity(projectile);
                break;
            default:
                break;
        }
        ShipAPI source = weapon.getShip();
        if (source.getVariant().hasHullMod(HSIIds.HullMod.HWI_UPD)) {
            if (source.getCustomData().containsKey("MassProjectileLastShot" + weapon.getSlot().getId())) {
                MassDriverType lastShot = (MassDriverType) source.getCustomData()
                        .get("MassProjectileLastShot" + weapon.getSlot().getId());
                if (lastShot != shot) {
                    proj.getDamage().getModifier().modifyMult("HSI_WeaponIndUpgrade", 1.5f);
                }
            }
            source.setCustomData("MassProjectileLastShot" + weapon.getSlot().getId(), shot);
        }
    }

    public static final Color FRINGE_COLOR = new Color(0, 255, 0, 255);
    public static final Color CORE_COLOR = new Color(255, 255, 255, 255);
    // public static final float WIDTH = 12f;// 电弧宽度
    private boolean pierceShield = true;// 电弧是否穿盾
    private static final DamageType TYPE = DamageType.ENERGY;// 电弧伤害类型

    @Override
    public void onExplosion(DamagingProjectileAPI explosion, DamagingProjectileAPI originalProjectile) {
        Vector2f loc = explosion.getLocation();
        float RANGE = 10f;
        switch (originalProjectile.getWeapon().getSize()) {
            case LARGE:
                RANGE = 40f;
                break;
            case MEDIUM:
                RANGE = 25f;
                break;
            case SMALL:
                RANGE = 12.5f;
                break;
        }
        Iterator<Object> c = Global.getCombatEngine().getAllObjectGrid().getCheckIterator(loc, RANGE * 8f,
                RANGE * 8f);
        while (c.hasNext()) {
            Object o = c.next();
            if (o instanceof CombatEntityAPI) {
                CombatEntityAPI entity = (CombatEntityAPI) o;

                if (entity.getOwner() != explosion.getOwner()
                        && (((o instanceof MissileAPI) && (Misc.getDistance(entity.getLocation(), loc)) < RANGE * 1.1f
                                + entity.getCollisionRadius())
                                || (o instanceof ShipAPI)
                                        && (Misc.getDistance(entity.getLocation(), loc)) < 2.2f * RANGE
                                                + entity.getCollisionRadius())) {
                    if (entity instanceof DamagingProjectileAPI && !(entity instanceof MissileAPI))
                        continue;
                    if (entity instanceof AsteroidAPI)
                        continue;
                    Global.getCombatEngine().spawnEmpArcVisual(loc, explosion, entity.getLocation(), entity, RANGE / 2f,
                            FRINGE_COLOR, CORE_COLOR);
                }
            }
        }
    }
}
