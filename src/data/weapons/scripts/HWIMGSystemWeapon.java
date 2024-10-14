package data.weapons.scripts;

import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.EveryFrameWeaponEffectPlugin;
import com.fs.starfarer.api.combat.WeaponAPI;

public class HWIMGSystemWeapon implements EveryFrameWeaponEffectPlugin {
    private boolean change = false;
    private boolean waited = false;
    public void advance(float amount, CombatEngineAPI engine, WeaponAPI weapon) {
        if(waited){
            weapon.setRemainingCooldownTo(0.5f);
            change = false;
            waited = false;
        }
        if(change){
            waited = true;
        }
    }

    public void setWeaponCooldownTo(){
        change = true;
    }


}
