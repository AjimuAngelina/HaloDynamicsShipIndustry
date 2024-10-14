package data.hullmods;

import java.awt.Color;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CargoStackAPI;
import com.fs.starfarer.api.combat.BaseHullMod;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.util.Misc;

import data.kit.HSII18nUtil;

public class HSIWeaponIndAdaption extends BaseHullMod {
    // do some crazy weapon changing
    public static final Map<String, String> WeaponIndAdaptionMap = new HashMap<>();
    public static final Map<String, String> BaseMap = new HashMap<>();

    private static void putPair(String base, String ind) {
        WeaponIndAdaptionMap.put(base, ind);
        BaseMap.put(ind, base);
    }

    static {
        putPair("mjolnir", "HWI_mjolnir");
        putPair("lightneedler", "HWI_lightneedler");
        putPair("heavyneedler", "HWI_heavyneedler");
        putPair("irautolance", "HWI_irautolance");
        putPair("guardian", "HWI_guardian");
        putPair("autopulse", "HWI_autopulse");
    }

    public boolean isApplicableToShip(ShipAPI ship) {
        return ship != null && ship.getVariant().hasHullMod("HSI_Halo");
    }

    public String getUnapplicableReason(ShipAPI ship) {
        if (ship != null) {
            if (!ship.getVariant().hasHullMod("HSI_Halo"))
                return HSII18nUtil.getHullModString("HSINoTurbulanceWarning");
        }
        return null;
    }

    public void applyEffectsBeforeShipCreation(HullSize hullSize,
            MutableShipStatsAPI stats, String id) {
        ShipVariantAPI v = stats.getVariant();
        Set<String> MapKey = WeaponIndAdaptionMap.keySet();
        for (String slotId : v.getNonBuiltInWeaponSlots()) {
            String wpnId = v.getWeaponId(slotId);
            if (wpnId != null) {
                if (MapKey.contains(wpnId)) {
                    v.clearSlot(slotId);
                    v.addWeapon(slotId, WeaponIndAdaptionMap.get(wpnId));
                }
            }
        }
    }

    public void applyEffectsAfterShipCreation(ShipAPI ship, String id) {
        if (Global.getSector() != null &&
                Global.getSector().getPlayerFleet() != null &&
                Global.getSector().getPlayerFleet().getCargo() != null &&
                Global.getSector().getPlayerFleet().getCargo().getStacksCopy() != null &&
                !Global.getSector().getPlayerFleet().getCargo().getStacksCopy().isEmpty()) {
            Set<String> indKey = BaseMap.keySet();
            for (CargoStackAPI s : Global.getSector().getPlayerFleet().getCargo().getStacksCopy()) {
                if (s.isWeaponStack() && (indKey.contains(s.getWeaponSpecIfWeapon().getWeaponId()))) {
                    Global.getSector().getPlayerFleet().getCargo().removeStack(s);
                    String base = BaseMap.get(s.getWeaponSpecIfWeapon().getWeaponId());
                    if (base != null && ship.getOriginalOwner() < 0) {
                        Global.getSector().getPlayerFleet().getCargo().addWeapons(base, Math.round(s.getSize()));
                        // Global.getLogger(this.getClass()).info("added 1"+base);
                    }
                }
            }
        }
    }

    @Override
    public void addPostDescriptionSection(TooltipMakerAPI tooltip, HullSize hullSize, ShipAPI ship, float width,
            boolean isForModSpec) {
        float pad = 3f;
        float opad = 10f;
        Color h = Misc.getHighlightColor();
        Color bad = Misc.getNegativeHighlightColor();
        if(ship==null) return;
        float col1W = width - 12f;
        tooltip.beginTable(Misc.getBasePlayerColor(), Misc.getDarkPlayerColor(), Misc.getBrightPlayerColor(),
                20f, true, true,
                new Object[] { HSII18nUtil.getHullModString("HSIAdaption"), col1W });
        List<WeaponSpecAPI> specs = new ArrayList<>();
        for (WeaponAPI weapon : ship.getAllWeapons()) {
            if (WeaponIndAdaptionMap.containsKey(weapon.getId()) && !specs.contains(weapon.getSpec())) {
                specs.add(weapon.getSpec());
            }
            if (BaseMap.containsKey(weapon.getId())
                    && !specs.contains(Global.getSettings().getWeaponSpec(BaseMap.get(weapon.getId())))) {
                specs.add(Global.getSettings().getWeaponSpec(BaseMap.get(weapon.getId())));
            }
        }
        for(WeaponSpecAPI spec:specs){
            tooltip.addRow(spec.getWeaponName());
        }
        tooltip.addTable("", 0, opad);
    }
}
