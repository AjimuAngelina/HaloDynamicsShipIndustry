package data.weapons.scripts.proj;

import java.util.Iterator;
import java.util.List;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.BaseEveryFrameCombatPlugin;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.DamagingProjectileAPI;
import com.fs.starfarer.api.combat.MissileAPI;
import com.fs.starfarer.api.combat.OnFireEffectPlugin;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.input.InputEventAPI;
import com.fs.starfarer.api.util.IntervalUtil;

public class HWIHellStormEffect implements OnFireEffectPlugin {
    @Override
    public void onFire(DamagingProjectileAPI projectile, WeaponAPI weapon, CombatEngineAPI engine) {
        engine.addPlugin(new HWIHellStormScript(projectile));
    }

    public class HWIHellStormScript extends BaseEveryFrameCombatPlugin {
        private MissileAPI proj;
        private CombatEngineAPI engine = Global.getCombatEngine();
        private float safe = 1f;
        private boolean safeOut = false;
        private IntervalUtil fuseTimer = new IntervalUtil(0.5f, 0.5f);
        private boolean fuseSet = false;

        public HWIHellStormScript(DamagingProjectileAPI proj) {
            this.proj = (MissileAPI) proj;
        }

        private boolean isAlive() {
            return !proj.isExpired() && !proj.isFading() && engine.isEntityInPlay(proj);
        }

        public void advance(float amount, List<InputEventAPI> events) {
            if (!isAlive()) {
                engine.removePlugin(this);
            }
            if (engine.isPaused())
                return;
            if (!safeOut && proj.getFlightTime() > safe)
                safeOut = true;
            if (safeOut) {
                if (engine.getShipGrid().getCheckIterator(proj.getLocation(), 1f, 1f).hasNext() && !fuseSet) {
                    Iterator<Object> o = engine.getShipGrid().getCheckIterator(proj.getLocation(), 1f, 1f);
                    boolean allFighter = true;
                    while (o.hasNext() && allFighter) {
                        Object p = o.next();
                        if (p instanceof ShipAPI) {
                            ShipAPI s = (ShipAPI) p;
                            if (!s.isFighter())
                                allFighter = false;
                        }
                    }
                    if (!allFighter) {
                        float fuse = (float) (0.3f + 0.7f * Math.random());
                        fuseTimer = new IntervalUtil(fuse, fuse);
                        fuseSet = true;
                    }
                }
            }
            if (fuseSet) {
                fuseTimer.advance(amount);
                if (fuseTimer.intervalElapsed()) {
                    proj.explode();
                    engine.removeEntity(proj);
                    engine.removePlugin(this);
                }
            }
        }
    }
}