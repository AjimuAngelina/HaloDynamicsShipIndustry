package org.ajimu.HaloDynamics.campaign.HSIStellaArena;

import java.awt.Color;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CargoTransferHandlerAPI;
import com.fs.starfarer.api.campaign.impl.items.BaseSpecialItemPlugin;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.fleet.FleetMemberType;
import com.fs.starfarer.api.graphics.SpriteAPI;
import com.fs.starfarer.api.impl.campaign.rulecmd.HSISAShop;
import com.fs.starfarer.api.impl.campaign.rulecmd.HSISAShopComm;
import com.fs.starfarer.api.impl.campaign.rulecmd.HSIStalkerShop;
import com.fs.starfarer.api.loading.Description;
import com.fs.starfarer.api.loading.Description.Type;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.util.Misc;

import org.ajimu.HaloDynamics.kit.HSII18nUtil;

public class HSISAShipProvider extends BaseSpecialItemPlugin {

    public void performRightClickAction() {
        String param = getHullId();
        ShipHullSpecAPI hullSpec = getHullSpec();
        if (param != null && hullSpec != null && Global.getSector() != null
                && Global.getSector().getPlayerFleet() != null) {
            final FleetMemberAPI ship = Global.getFactory().createFleetMember(FleetMemberType.SHIP,
                    Global.getSettings().createEmptyVariant(param + "_hull", hullSpec));
            Global.getSector().getPlayerFleet().getFleetData().addFleetMember(ship);
        }
    }

    public boolean hasRightClickAction() {
        return getHullSpec() != null;
    }

    @Override
    public boolean shouldRemoveOnRightClickAction() {
        return getHullSpec() != null;
    }

    @Override
    public void render(float x, float y, float w, float h, float alphaMult,
            float glowMult, SpecialItemRendererAPI renderer) {
        float cx = x + w / 2f;
        float cy = y + h / 2f;

        float blX = cx - 30f;
        float blY = cy - 15f;
        float tlX = cx - 20f;
        float tlY = cy + 26f;
        float trX = cx + 23f;
        float trY = cy + 26f;
        float brX = cx + 15f;
        float brY = cy - 18f;

        String hullId = getHullId();
        if (hullId == null || getHullSpec() == null || Global.getSector() == null) {
            return;
        }

        boolean known = Global.getSector().getPlayerFaction().knowsShip(hullId);

        float mult = 1f;
        // if (known) mult = 0.5f;

        Color bgColor = Global.getSector().getPlayerFaction().getDarkUIColor();
        bgColor = Misc.setAlpha(bgColor, 255);

        // float b = Global.getSector().getCampaignUI().getSharedFader().getBrightness()
        // * 0.25f;
        renderer.renderBGWithCorners(bgColor, blX, blY, tlX, tlY, trX, trY, brX, brY,
                alphaMult * mult, glowMult * 0.5f * mult, false);
        renderer.renderShipWithCorners(hullId, null, blX, blY, tlX, tlY, trX, trY, brX, brY,
                alphaMult * mult, glowMult * 0.5f * mult, !known);

        SpriteAPI overlay = Global.getSettings().getSprite("ui", "bpOverlayShip");
        overlay.setColor(Color.green);
        overlay.setColor(Global.getSector().getPlayerFaction().getBrightUIColor());
        overlay.setAlphaMult(alphaMult);
        overlay.setNormalBlend();
        renderer.renderScanlinesWithCorners(blX, blY, tlX, tlY, trX, trY, brX, brY, alphaMult, false);

        if (known) {
            renderer.renderBGWithCorners(Color.black, blX, blY, tlX, tlY, trX, trY, brX, brY,
                    alphaMult * 0.5f, 0f, false);
        }

        overlay.renderWithCorners(blX, blY, tlX, tlY, trX, trY, brX, brY);
    }

    @Override
    public String getName() {
        ShipHullSpecAPI ship = getHullSpec();
        if (ship != null) {
            // return ship.getHullName() + " Blueprint";
            return ship.getNameWithDesignationWithDashClass() + super.getName();
        }
        return super.getName();
    }

    @Override
    public String getDesignType() {
        ShipHullSpecAPI ship = getHullSpec();
        if (ship != null) {
            return ship.getManufacturer();
        }
        return super.getDesignType();
    }

    @Override
    public void createTooltip(TooltipMakerAPI tooltip, boolean expanded, CargoTransferHandlerAPI transferHandler,
            Object stackSource) {
        ShipHullSpecAPI ship = getHullSpec();
        super.createTooltip(tooltip, expanded, transferHandler, stackSource);

        if (ship == null) {
            Global.getLogger(HSISAShipProvider.class).warn(
                    "Unable to create a ship-provider tooltip: hull spec is missing.");
            return;
        }

        float pad = 3f;
        float opad = 10f;
        float small = 5f;
        Color h = Misc.getHighlightColor();
        Color g = Misc.getGrayColor();
        Color b = Misc.getButtonTextColor();
        b = Misc.getPositiveHighlightColor();

        Description desc = getShipDescription(ship);

        String prefix = "";
        if (ship.getDescriptionPrefix() != null && !ship.getDescriptionPrefix().trim().isEmpty()) {
            prefix = ship.getDescriptionPrefix() + "\n\n";
        }
        String description = "";
        if (desc != null && desc.hasText1()) {
            description = desc.getText1FirstPara();
        }
        if (!prefix.isEmpty() || !description.isEmpty()) {
            tooltip.addPara(prefix + description, opad);
        }

        HSISAShopComm comm = HSISAShop.getComm(stack);
        if (comm != null) {
            tooltip.addPara(HSII18nUtil.getCampaignString("HSISAShipProviderCost")
                    + String.format("%.1f", (float) comm.cost), opad);
            tooltip.addPara(HSII18nUtil.getCampaignString("HSISAShipProviderRightClick"), b, opad);
        } else {
            HSISAShopComm stalkerComm = HSIStalkerShop.getComm(stack);
            if (stalkerComm != null) {
                tooltip.addPara(HSII18nUtil.getCampaignString("HSIStalkerShipProviderCost"), opad,
                        Misc.getHighlightColor(),
                        Misc.getDGSCredits(HSIStalkerShop.HSIStalkerShopListener.getValueForComm(stalkerComm)));
            }
        }
    }

    /**
     * Returns the hull identifier stored in this special-item stack.
     *
     * @return hull identifier, or {@code null} for an incomplete stack
     */
    private String getHullId()
    {
        if (stack == null || !stack.isSpecialStack() || stack.getSpecialDataIfSpecial() == null)
        {
            return null;
        }
        return stack.getSpecialDataIfSpecial().getData();
    }

    /**
     * Resolves this provider's hull specification without exposing nullable stack data.
     *
     * @return configured hull specification, or {@code null} when unavailable
     */
    private ShipHullSpecAPI getHullSpec()
    {
        String hullId = getHullId();
        if (hullId == null || hullId.trim().isEmpty())
        {
            return null;
        }
        return Global.getSettings().getHullSpec(hullId);
    }

    /**
     * Resolves a ship description, falling back from a skin to its base hull.
     *
     * @param ship hull specification displayed by the provider
     * @return usable ship description, or {@code null} when neither hull defines one
     */
    private Description getShipDescription(ShipHullSpecAPI ship)
    {
        Description description = null;
        if (ship.getDescriptionId() != null)
        {
            description = Global.getSettings().getDescription(ship.getDescriptionId(), Type.SHIP);
        }
        if (description != null && description.hasText1())
        {
            return description;
        }

        ShipHullSpecAPI baseHull = ship.getBaseHull();
        if (baseHull != null && baseHull != ship && baseHull.getDescriptionId() != null)
        {
            Description baseDescription = Global.getSettings().getDescription(baseHull.getDescriptionId(), Type.SHIP);
            if (baseDescription != null && baseDescription.hasText1())
            {
                return baseDescription;
            }
        }
        return description;
    }

}
