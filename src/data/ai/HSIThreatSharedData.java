package data.ai;

import java.util.ArrayList;
import java.util.List;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.DamagingProjectileAPI;

public class HSIThreatSharedData {
    public List<DamagingProjectileAPI> projs = new ArrayList<>();

    public HSIThreatSharedData() {

    }

    public float getDMGToThis() {
        float sum = 0;
        List<DamagingProjectileAPI> toRemove = new ArrayList<>();
        for (DamagingProjectileAPI proj : projs) {
            if (Global.getCombatEngine().isEntityInPlay(proj)) {
                sum += proj.getDamageAmount();
            }else{
                toRemove.add(proj);
            }
        }
        projs.removeAll(toRemove);
        return sum;
    }

    public void addProj(DamagingProjectileAPI proj) {
        if (!projs.contains(proj))
            projs.add(proj);
    }

    public static void addProjAuto(DamagingProjectileAPI proj,CombatEntityAPI target){
        if(target==null) return;
        if(target.getCustomData().containsKey(HWIThreatAnalysisPDAI.DATA_KEY)){
            HSIThreatSharedData data = (HSIThreatSharedData)target.getCustomData().get(HWIThreatAnalysisPDAI.DATA_KEY);
            data.addProj(proj);
        }else{
            HSIThreatSharedData data = new HSIThreatSharedData();
            data.addProj(proj);
            //target.getCustomData().put(HWIThreatAnalysisPDAI.DATA_KEY, data);
            target.setCustomData(HWIThreatAnalysisPDAI.DATA_KEY, data);
        }
    }
}
