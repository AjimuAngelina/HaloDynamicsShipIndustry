package data.hullmods;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.BaseHullMod;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.impl.campaign.ids.HullMods;
import com.fs.starfarer.api.impl.campaign.ids.Stats;
import com.fs.starfarer.api.ui.Alignment;
import com.fs.starfarer.api.ui.LabelAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.util.Misc;
import data.hullmods.LogisticsMod.HSIBaseLogisticsMod;
import data.hullmods.ShieldMod.HSIBaseShieldModEffect;
import data.kit.HSII18nUtil;

import java.awt.*;
import java.util.HashMap;
import java.util.Map;

public class HSIAvangers extends HSIBaseShieldModEffect {
    protected static Map<ShipAPI.HullSize,Float> RANGE_THRESHOLD_EXTENSION = new HashMap<>();
    static {
        RANGE_THRESHOLD_EXTENSION.put(ShipAPI.HullSize.FIGHTER,0f);
        RANGE_THRESHOLD_EXTENSION.put(ShipAPI.HullSize.FRIGATE,80f);
        RANGE_THRESHOLD_EXTENSION.put(ShipAPI.HullSize.DESTROYER,150f);
        RANGE_THRESHOLD_EXTENSION.put(ShipAPI.HullSize.CRUISER,200f);
        RANGE_THRESHOLD_EXTENSION.put(ShipAPI.HullSize.CAPITAL_SHIP,300f);
    }

    private static Map<ShipAPI.HullSize,Float> speed = new HashMap();
    static {
        speed.put(ShipAPI.HullSize.FRIGATE, 50f);
        speed.put(ShipAPI.HullSize.DESTROYER, 30f);
        speed.put(ShipAPI.HullSize.CRUISER, 20f);
        speed.put(ShipAPI.HullSize.CAPITAL_SHIP, 10f);
    }


    //private static final float PEAK_MULT = 0.3333f;
    private static final float PEAK_MULT = 0.5f;
    //private static final float CR_DEG_MULT = 2f;
    //private static final float OVERLOAD_DUR = 50f;
    private static final float FLUX_DISSIPATION_MULT = 1.5f;
    //private static final float FLUX_CAPACITY_MULT = 1f;

    private static final float RANGE_THRESHOLD = 450f;
    private static final float RANGE_MULT = 0.25f;

    //private static final float RECOIL_MULT = 2f;
    //private static final float MALFUNCTION_PROB = 0.05f;

    //protected static final float ZERO_FLUX_BUFF = 20f;

    protected static final float SHIELD_CAP_DEBUFF = 0.9f;

    protected static final float SHIELD_REC_BUFF = 1.15f;

    protected static final Color Stalker = new Color(225, 75, 75, 225);
    private static final float WEAPON_MALFUNCTION_PROB = 0.03f;
    private static final float ENGINE_MALFUNCTION_PROB = 0.15f;

    @Override
    public void applyEffectsBeforeShipCreation(ShipAPI.HullSize hullSize, MutableShipStatsAPI stats, String id) {
        //stats.getMaxSpeed().modifyFlat(id, (Float) speed.get(hullSize));
        stats.getAcceleration().modifyFlat(id, (Float) speed.get(hullSize) * 2f);
        stats.getDeceleration().modifyFlat(id, (Float) speed.get(hullSize) * 2f);
        stats.getTurnAcceleration().modifyFlat(id,(Float) speed.get(hullSize));
        stats.getZeroFluxMinimumFluxLevel().modifyFlat(id, 2f); // set to two, meaning boost is always on

        stats.getFluxDissipation().modifyMult(id, FLUX_DISSIPATION_MULT);

        stats.getPeakCRDuration().modifyMult(id, PEAK_MULT);
        stats.getVentRateMult().modifyMult(id, 0f);

        stats.getWeaponRangeThreshold().modifyFlat(id, RANGE_THRESHOLD+RANGE_THRESHOLD_EXTENSION.get(hullSize));
        stats.getWeaponRangeMultPastThreshold().modifyMult(id, RANGE_MULT);
        if(stats.getVariant().hasHullMod(HullMods.SAFETYOVERRIDES)){
            stats.getVariant().removeMod(HullMods.SAFETYOVERRIDES);
        }
    }

    @Override
    public void advanceInCombat(ShipAPI ship, float amount) {
        ship.getEngineController().fadeToOtherColor(this, Stalker, null, 1f, 0.4f);
        ship.getEngineController().extendFlame(this, 0.25f, 0.25f, 0.25f);
    }

    @Override
    public void addPostDescriptionSection(TooltipMakerAPI tooltip, ShipAPI.HullSize hullSize, ShipAPI ship, float width, boolean isForModSpec) {
        float opad = 10f;
        Color h = Misc.getHighlightColor();
        // Color bad = Misc.getNegativeHighlightColor();
        Color bg = new Color(75, 75, 175, 200);
        Color c = new Color(175, 175, 225, 225);
        tooltip.addSectionHeading(HSII18nUtil.getHullModString("HSIStalkerSection"), Alignment.MID, opad);
        {
            //TooltipMakerAPI image = tooltip.beginImageWithText("graphics/illustrations/HSI_GuradFleet3_Intro.png",96f);
            LabelAPI desc = tooltip.addPara(HSII18nUtil.getHullModString("HSIStalkerIntro"), opad);
            desc.setColor(Stalker);
            //tooltip.addImageWithText(opad);
        }
    }

    @Override
    public void applyShieldModificationsAfterShipCreation(HSITurbulanceShieldListenerV2 shield) {
        shield.getStats().getShieldCap().modifyMult("HSI_Avenger",SHIELD_CAP_DEBUFF);
        shield.getStats().getShieldRecoveryRate().modifyMult("HSI_Avenger",SHIELD_REC_BUFF);
    }

    @Override
    public float getTooltipWidth() {
        return 425f;
    }

    @Override
    public String getDescriptionParam(int index, ShipAPI.HullSize hullSize) {
        if(index==5) return Global.getSettings().getHullModSpec(HullMods.SAFETYOVERRIDES).getDisplayName();
        if(index==4) return (int)(PEAK_MULT*100f)+"%";
        if(index==0) return (int)(((float)RANGE_THRESHOLD_EXTENSION.get(hullSize)+RANGE_THRESHOLD))+"";
        if(index==3) return (int)(100f-SHIELD_CAP_DEBUFF*100f)+"%";
        if(index==2) return String.format("%.1f",FLUX_DISSIPATION_MULT)+"";
        if(index==1) return (int)(SHIELD_REC_BUFF*100f-100f)+"%";
        //if(index==5) return ""+EXTRA_S_MOD;
        return null;
    }

    @Override
    public Color getNameColor() {
        return Stalker;
    }
}
