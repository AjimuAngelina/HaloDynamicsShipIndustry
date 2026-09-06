package org.ajimu.HaloDynamics.weapons.scripts.beam;

import com.fs.starfarer.api.combat.BeamAPI;
import com.fs.starfarer.api.combat.BeamEffectPlugin;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.CombatEntityAPI;
import org.lazywizard.lazylib.MathUtils;

public class HSIMoltenBeamEffect implements BeamEffectPlugin {
    private static final float MAX_DPS = 500;
    private static final float IN_DUR = 3.2f;
    private CombatEntityAPI lastTarget = null;
    private float elapsed = 0;

    @Override
    public void advance(float amount, CombatEngineAPI engine, BeamAPI beam) {
        if(beam.didDamageThisFrame()){
            if(beam.getDamageTarget()!=null){
                if(beam.getDamageTarget().equals(lastTarget)){
                    elapsed+=beam.getDamage().getDpsDuration();
                }else{
                    engine.applyDamage(beam.getDamageTarget(),beam.getRayEndPrevFrame(),MAX_DPS* MathUtils.clamp(elapsed/IN_DUR,0,1)*beam.getDamage().getDpsDuration(),
                            beam.getDamage().getType(), 0f, false, false, beam.getSource(), false);
                    elapsed = 0;
                }
                lastTarget = beam.getDamageTarget();
                engine.applyDamage(beam.getDamageTarget(),beam.getRayEndPrevFrame(),MAX_DPS* MathUtils.clamp(elapsed/IN_DUR,0,1)*beam.getDamage().getDpsDuration(),
                        beam.getDamage().getType(), 0f, false, true, beam.getSource(), false);
//                DamagingProjectileAPI explosion =  engine.spawnDamagingExplosion(AjimusUtils.createMuteExplosionSPec(MAX_DPS* MathUtils.clamp(elapsed/IN_DUR,0,1)*beam.getDamage().getDpsDuration(), beam.getDamage().getType(),
//                        new Color(255, 255, 255, 0), new Color(100, 100, 255, 0), 5f, 7f, 0.01f), beam.getSource(), beam.getRayEndPrevFrame(), false);
//                explosion.getDamage().getStats().getHitStrengthBonus().modifyMult("DPS_BUFF",5f);
            }
        }
    }

}
