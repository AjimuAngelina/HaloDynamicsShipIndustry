package data.hullmods.WeaponMod;

import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.listeners.AdvanceableListener;
import com.fs.starfarer.api.combat.listeners.DamageDealtModifier;
import com.fs.starfarer.api.util.Misc;
import com.fs.starfarer.api.util.TimeoutTracker;
import org.lwjgl.util.vector.Vector2f;

public class HSIProtocalSuppression extends HSIBaseWeaponModEffect{
    protected static final float DAMAGE_BUFF = 4f;

    protected static final float DISTANCE = 1000f;

    public static class HSIProtocalSuppressionBuff implements AdvanceableListener{
        private TimeoutTracker<ShipAPI> sources = new TimeoutTracker<>();
        private ShipAPI ship;

        public HSIProtocalSuppressionBuff(ShipAPI ship){
            this.ship = ship;
        }

        public static HSIProtocalSuppressionBuff getInstance(ShipAPI ship){
            if(ship.hasListenerOfClass(HSIProtocalSuppressionBuff.class)){
                return ship.getListeners(HSIProtocalSuppressionBuff.class).get(0);
            }else{
                HSIProtocalSuppressionBuff buff = new HSIProtocalSuppressionBuff(ship);
                ship.addListener(buff);
                return buff;
            }
        }
        @Override
        public void advance(float amount) {
            sources.advance(amount);
            if(sources.getItems().isEmpty()){
                ship.getMutableStats().getShieldDamageTakenMult().unmodify("HSI_ProtocalSuppression_Buff");
                ship.getMutableStats().getHullDamageTakenMult().unmodify("HSI_ProtocalSuppression_Buff");
                ship.getMutableStats().getArmorDamageTakenMult().unmodify("HSI_ProtocalSuppression_Buff");
                ship.removeListener(this);
                return;
            }
            int num = sources.getItems().size();
            float level = 2f-(float)Math.pow(0.5f,num);
            float buff = DAMAGE_BUFF*level;
            ship.getMutableStats().getShieldDamageTakenMult().modifyMult("HSI_ProtocalSuppression_Buff",1f+buff/100f);
            ship.getMutableStats().getHullDamageTakenMult().modifyMult("HSI_ProtocalSuppression_Buff",1f+buff/100f);
            ship.getMutableStats().getArmorDamageTakenMult().modifyMult("HSI_ProtocalSuppression_Buff",1f+buff/100f);
        }

        public void addSource(ShipAPI ship){
            if(sources.contains(ship)){
                sources.set(ship,4f);
            }else{
                sources.add(ship,4f);
            }
        }
    }

    public static class HSIProtocalSuppressionManager implements DamageDealtModifier{
        private ShipAPI ship;

        private boolean isSMod = false;

        public HSIProtocalSuppressionManager(ShipAPI ship,boolean isSMod){
            this.ship = ship;
            this.isSMod = isSMod;
        }

        @Override
        public String modifyDamageDealt(Object param, CombatEntityAPI target, DamageAPI damage, Vector2f point, boolean shieldHit) {
            if(target instanceof ShipAPI) {
                ShipAPI t = (ShipAPI) target;
                    if (Misc.getDistance(ship.getLocation(), t.getLocation()) >= DISTANCE || isSMod) {
                        HSIProtocalSuppressionBuff buff = HSIProtocalSuppressionBuff.getInstance(t);
                     if (buff != null) {
                    buff.addSource(ship);
                    }
                }
            }
            return null;
        }
    }

    @Override
    public void applyEffectsAfterShipCreation(ShipAPI ship, String id) {
        ship.addListener(new HSIProtocalSuppressionManager(ship,isSMod(ship)));
    }

    @Override
    public String getDescriptionParam(int index, ShipAPI.HullSize hullSize) {
        if(index==0) return ""+(int)DISTANCE;
        if(index==1) return ""+(int)DAMAGE_BUFF+"%";
        if(index==2) return "50%";
        if(index==3) return  ""+(int)(2f*DAMAGE_BUFF)+"%";
        if(index==4) return  "800";
        return null;
    }
}
