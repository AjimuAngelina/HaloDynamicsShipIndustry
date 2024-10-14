package data.campaign.HPSID;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

import com.fs.starfarer.api.campaign.*;
import org.lwjgl.util.vector.Vector2f;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignEventListener.FleetDespawnReason;
import com.fs.starfarer.api.campaign.comm.CommMessageAPI.MessageClickAction;
import com.fs.starfarer.api.campaign.econ.MonthlyReport;
import com.fs.starfarer.api.campaign.econ.MonthlyReport.FDNode;
import com.fs.starfarer.api.campaign.listeners.FleetEventListener;
import com.fs.starfarer.api.impl.campaign.CargoPodsEntityPlugin;
import com.fs.starfarer.api.impl.campaign.ids.Commodities;
import com.fs.starfarer.api.impl.campaign.ids.Entities;
import com.fs.starfarer.api.impl.campaign.ids.Factions;
import com.fs.starfarer.api.impl.campaign.intel.MessageIntel;
import com.fs.starfarer.api.impl.campaign.intel.events.BaseEventIntel;
import com.fs.starfarer.api.impl.campaign.intel.events.EventFactor;
import com.fs.starfarer.api.impl.campaign.shared.SharedData;
import com.fs.starfarer.api.ui.Alignment;
import com.fs.starfarer.api.ui.ButtonAPI;
import com.fs.starfarer.api.ui.CustomPanelAPI;
import com.fs.starfarer.api.ui.EventProgressBarAPI;
import com.fs.starfarer.api.ui.IntelUIAPI;
import com.fs.starfarer.api.ui.SectorMapAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI.TooltipCreator;
import com.fs.starfarer.api.ui.TooltipMakerAPI.TooltipLocation;
import com.fs.starfarer.api.ui.UIComponentAPI;
import com.fs.starfarer.api.util.Misc;
import com.fs.starfarer.api.util.WeightedRandomPicker;

import data.kit.HSII18nUtil;

public class HSIHPSIDLevelIntel extends BaseEventIntel implements FleetEventListener {
    public enum Stage {
        START,
        JUNIOR_COOP,
        SENIOR_COOP,
        DEEPSPACE_SUPPLY
    }

    public enum Tab {
        PROGRESS,
        SUPPLY
    }

    public static class HSIShopRequirement {
        protected CargoAPI cargo = Global.getFactory().createCargo(true);
        protected float daysDelay = 0;
        protected long timestamp;
        protected String descStr = "";

        public HSIShopRequirement() {
            this.timestamp = Global.getSector().getClock().getTimestamp();
        }

        public CargoAPI getCargo() {
            return cargo;
        }

        public float getDaysDelay() {
            return daysDelay;
        }

        public long getTimestamp() {
            return timestamp;
        }

        public String getDescStr() {
            return descStr;
        }

        public void setCargo(CargoAPI cargo) {
            this.cargo = cargo;
        }

        public void setDaysDelay(float daysDelay) {
            this.daysDelay = daysDelay;
        }

        public void setTimestamp(long timestamp) {
            this.timestamp = timestamp;
        }

        public boolean isExpired() {
            return Global.getSector().getClock().getElapsedDaysSince(timestamp) >= daysDelay;
        }

        public void addToString(String suffix) {
            descStr += suffix;
        }
    }

    public static class HSIHPSIDDiscount {
        protected float max;
        protected float current;
        protected long timestamp;

        public HSIHPSIDDiscount() {
            max = 0;
            current = 0;
            timestamp = Global.getSector().getClock().getTimestamp();
        }

        public float getCurrent() {
            return current;
        }

        public float getMax() {
            return max;
        }

        public Long getTimestamp() {
            return timestamp;
        }

        public float getRest() {
            return max - current;
        }

        public void refresh() {
            setTimestamp(Global.getSector().getClock().getTimestamp());
            setCurrent(0);
        }

        public void use(float amount) {
            current += max;
            if (current > max)
                current = max;
        }

        public void setCurrent(float current) {
            this.current = current;
        }

        public void setMax(float max) {
            this.max = max;
        }

        public void setTimestamp(long timestamp) {
            this.timestamp = timestamp;
        }
    }

    public static String KEY = "$HPSID_ref";
    public static int TAB_BUTTON_HEIGHT = 20;
    public static int TAB_BUTTON_WIDTH = 180;
    public static int ENTRY_HEIGHT = 80;
    public static int ENTRY_WIDTH = 300;
    public static int IMAGE_WIDTH = 80;
    public static int BUTTON_WIDTH = 120;
    public static int IMAGE_DESC_GAP = 12;

    protected HSIHPSIDDiscount discount = new HSIHPSIDDiscount();

    public HSIHPSIDLevelIntel() {
        super();
        setup();
        Global.getSector().getMemoryWithoutUpdate().set(KEY, this);
        Global.getSector().getIntelManager().addIntel(this);
    }

    public static HSIHPSIDLevelIntel getInstance() {
        if (Global.getSector().getMemoryWithoutUpdate().contains(KEY)) {
            return (HSIHPSIDLevelIntel) Global.getSector().getMemoryWithoutUpdate().get(KEY);
        } else {
            return new HSIHPSIDLevelIntel();
        }
    }

    protected void setup() {
        factors.clear();
        stages.clear();
        setMaxProgress(1000);
        addStage(Stage.START, 0);
        addStage(Stage.JUNIOR_COOP, 100, StageIconSize.MEDIUM);
        addStage(Stage.SENIOR_COOP, 200, StageIconSize.MEDIUM);
        addStage(Stage.DEEPSPACE_SUPPLY, 300, StageIconSize.MEDIUM);
        this.addFactor(new HSIHPSIDMonthlyFactor());
        // addStage(Stage.DEEPSPACE_SUPPLY, 400, true, StageIconSize.MEDIUM);
    }

    protected Tab currentTab = Tab.PROGRESS;

    @Override
    public void createLargeDescription(CustomPanelAPI panel, float width, float height) {
        TooltipMakerAPI main = panel.createUIElement(width, height, true);
        if (Global.getSector().getFaction("HSI") == null) {
            main.addTitle(HSII18nUtil.getCampaignString("HSI_Failed"));
        }else if(Global.getSector().getFaction("HSI").getRelToPlayer().isHostile()){
            
        }else{
            if (currentTab == null)
                currentTab = Tab.PROGRESS;
            TooltipMakerAPI buttonHolder = addTabButtons(main, panel, width);

            switch (currentTab) {
                case PROGRESS:
                    drawMainProgressTab(main, panel, width, height);
                    break;
                case SUPPLY:
                    drawSupplyTab(main, panel, width, height);
                    break;
                default:
                    break;
            }

            panel.addUIElement(main).belowLeft(buttonHolder, 3);
        }


    }

    @Override@SuppressWarnings("unchecked")
    public void buttonPressConfirmed(Object buttonId, IntelUIAPI ui) {
        if (buttonId instanceof Tab) {
            if ((Tab) buttonId == Tab.PROGRESS) {
                currentTab = Tab.PROGRESS;
                ui.updateUIForItem(this);
                return;
            }
            if ((Tab) buttonId == Tab.SUPPLY) {
                currentTab = Tab.SUPPLY;
                ui.updateUIForItem(this);
                return;
            }
        }

        if (buttonId instanceof List) {
            List<Object> params = (ArrayList) buttonId;
            if (params.size() == 2) {
                HSIDSSSItem item = (HSIDSSSItem) params.get(0);
                int delta = 0;
                if (params.get(1) instanceof Integer) {
                    delta = (Integer) params.get(1);
                }
                if (delta == -1) {
                    item.reset();
                } else {
                    item.setSize(item.getSize() + delta);
                }
            }
            if (params.size() == 1) {
                String cmd = (String) params.get(0);
                if (cmd == "Confirm") {
                    processShopList();
                    for (HSIDSSSItem i : supplyitem) {
                        i.reset();
                    }
                    ownerStr = pickRandomOwnerConfirmStr();
                }
                if (cmd == "Cancel") {
                    for (HSIDSSSItem i : supplyitem) {
                        i.reset();
                    }
                }
                if (cmd == "Touch") {
                    ownerStr = pickRandomOwnerStr();
                }
            }
            ui.updateUIForItem(this);
            return;
        }
    }

    public TooltipMakerAPI generateTabButton(CustomPanelAPI buttonRow, String nameId, Tab tab,
            Color base, Color bg, Color bright, TooltipMakerAPI rightOf) {
        TooltipMakerAPI holder = buttonRow.createUIElement(TAB_BUTTON_WIDTH,
                TAB_BUTTON_HEIGHT, false);

        ButtonAPI button = holder.addAreaCheckbox(nameId, tab, base, bg, bright,
                TAB_BUTTON_WIDTH, TAB_BUTTON_HEIGHT, 0);
        button.setChecked(tab == this.currentTab);

        if (rightOf != null) {
            buttonRow.addUIElement(holder).rightOfTop(rightOf, 4);
        } else {
            buttonRow.addUIElement(holder).inTL(0, 3);
        }

        return holder;
    }

    private List<HSIShopRequirement> shopRequirements = new ArrayList<>();

    protected void processShopList() {
        HSIShopRequirement req = new HSIShopRequirement();
        int total = 0;
        float fee = 0;
        for (HSIDSSSItem item : supplyitem) {
            if (item.getSize() > 0) {
                item.addItemStack(req.getCargo());
                total += item.getSize();
                req.addToString(Global.getSettings().getCommoditySpec(item.getItemId()).getName() + " x "
                        + item.getSize() + " | ");
                fee += Global.getSettings().getCommoditySpec(item.getItemId()).getBasePrice() * item.getSize();
            }
        }
        float mult = getSupplyMult(total);
        float toDiscount = 0;
        if (discount.getRest() > 0) {
            toDiscount = Math.min(discount.getRest(), fee);
        }
        float num = fee - toDiscount;
        num *= mult;
        Global.getSector().getPlayerFleet().getCargo().getCredits().subtract(num);
        if (total > 0) {
            float time = 0.5f + (2f * getSupplyMult(total) - 1);
            req.setDaysDelay(time);
            shopRequirements.add(req);
            MessageIntel msg = new MessageIntel();
            String str = String.format("%.1f", time) + "D";
            msg.setIcon("graphics/factions/crest_HPSID.png");
            msg.addLine(HSII18nUtil.getCampaignString("HSI_Shop_Delay"), Misc.getTextColor(),
                    new String[] { str }, Misc.getHighlightColor());
            Global.getSector().getCampaignUI().addMessage(msg, MessageClickAction.NOTHING);
        }
    }

    protected TooltipMakerAPI addTabButtons(TooltipMakerAPI tm, CustomPanelAPI panel, float width) {
        // CustomPanelAPI row = panel.createCustomPanel(width, TAB_BUTTON_HEIGHT, null);
        // CustomPanelAPI spacer = panel.createCustomPanel(width, TAB_BUTTON_HEIGHT,
        // null);
        FactionAPI fc = getFactionForUIColors();
        Color base = fc.getBaseUIColor(), bg = fc.getDarkUIColor(), bright = fc.getBrightUIColor();

        TooltipMakerAPI btnHolder1 = generateTabButton(panel, getName(), Tab.PROGRESS,
                base, bg, bright, null);
        if (progress >= getDataFor(Stage.DEEPSPACE_SUPPLY).progress) {
            generateTabButton(panel, HSII18nUtil.getCampaignString("HSI_Shop_name"), Tab.SUPPLY,
                    base, bg, bright, btnHolder1);
        }
        return btnHolder1;
    }

    protected List<HSIDSSSItem> supplyitem = new ArrayList<>();
    {
        supplyitem.add(new HSIDSSSItem(Commodities.SUPPLIES));
        supplyitem.add(new HSIDSSSItem(Commodities.FUEL));
        supplyitem.add(new HSIDSSSItem(Commodities.HEAVY_MACHINERY));
    }

    private String ownerStr = pickRandomOwnerStr();

    protected void drawSupplyTab(TooltipMakerAPI main, CustomPanelAPI panel, float width, float height) {
        float pad = 3;
        float opad = 10;
        Color h = Misc.getHighlightColor();
        FactionAPI fc = Global.getSector().getFaction("HSI");
        Color base = fc.getBaseUIColor(), bg = fc.getDarkUIColor(), bright = fc.getBrightUIColor();
        CustomPanelAPI columnL = panel.createCustomPanel((width - 18f) / 2, height, null);
        CustomPanelAPI columnR = panel.createCustomPanel((width - 18f) / 2, height, null);
        CustomPanelAPI shopOwner = columnR.createCustomPanel((width - 18f) / 2 - 4f, 150f, null);
        TooltipMakerAPI ownerTouch = shopOwner.createUIElement(96f, 96f, false);
        TooltipMakerAPI ownerImage = shopOwner.createUIElement(96f, 96f, false);
        List<String> paramOwner = new ArrayList<>();
        paramOwner.add("Touch");
        ownerTouch.addAreaCheckbox("", paramOwner, base,
                bg, bright,
                100f, 100f, 0).getPosition().inTL(2f, -2f);
        ownerImage.addImage("graphics/portraits/IP/HSI_Scythe.png", 96f, 0);
        shopOwner.addUIElement(ownerTouch).inTL(2f, 2f);
        shopOwner.addUIElement(ownerImage).inTL(2f, 2f);
        TooltipMakerAPI ownerStrHolder = shopOwner.createUIElement((width - 18f) / 2 - 4f, 48f, false);
        ownerStrHolder.addPara(ownerStr, 0);
        shopOwner.addUIElement(ownerStrHolder).inTL(0, 102f);
        TooltipMakerAPI ownerTitle = shopOwner.createUIElement((width - 18f) / 2 - 104f, 100f, false);
        ownerTitle.addPara(HSII18nUtil.getCampaignString("HSI_Shop_Owner_Name"), 0);
        ownerTitle.addPara(HSII18nUtil.getCampaignString("HSI_Shop_Owner_Rank"), 0);
        shopOwner.addUIElement(ownerTitle).inTL(102f, 0f);
        CustomPanelAPI total = columnR.createCustomPanel(150f, height - 100f, null);
        TooltipMakerAPI sum = total.createUIElement((width - 18f) / 2 - 4f, height - 260f, false);
        int sizeTotal = 0;
        float fee = 0;
        int index = 0;
        for (HSIDSSSItem i : supplyitem) {
            CustomPanelAPI p = i.drawItem(panel);
            columnL.addComponent(p).inTL(0f, 70f * index);
            sizeTotal += i.getSize();
            if (i.getSize() > 0) {
                sum.addPara(Global.getSettings().getCommoditySpec(i.getItemId()).getName() + " x " + i.getSize(), 0, h,
                        Global.getSettings().getCommoditySpec(i.getItemId()).getName());
                sum.addPara(
                        "= " + Misc.getDGSCredits(Global.getSettings().getCommoditySpec(i.getItemId()).getBasePrice())
                                + " x " + i.getSize(),
                        pad, h,
                        Misc.getDGSCredits(Global.getSettings().getCommoditySpec(i.getItemId()).getBasePrice()));
                fee += Global.getSettings().getCommoditySpec(i.getItemId()).getBasePrice() * i.getSize();
            }
            index++;
        }
        columnR.addComponent(shopOwner).inTL(2f, 2f);
        if (discount.getRest() > 0) {
            sum.addPara(HSII18nUtil.getCampaignString("HSI_Shop_Discount"), opad, h);
            sum.addPara("= " + Misc.getDGSCredits(Math.min(fee, discount.getRest())), opad);
        }
        float num = getSupplyMult(sizeTotal) * Math.max(0, (fee - discount.getRest()));
        sum.addPara(HSII18nUtil.getCampaignString("HSI_Shop_Deliver_Fee"), opad);
        sum.addPara("= " + Misc.getDGSCredits(num - Math.max(0, (fee - discount.getRest()))), opad);
        sum.addPara(HSII18nUtil.getCampaignString("HSI_Shop_Total"), opad, h,
                HSII18nUtil.getCampaignString("HSI_Shop_Total"));
        sum.addPara("= " + Misc.getDGSCredits(num), opad,
                (num > Global.getSector().getPlayerFleet().getCargo().getCredits().get())
                        ? Misc.getNegativeHighlightColor()
                        : h,
                Misc.getDGSCredits(num));
        total.addUIElement(sum).inTL(2f, 0f);
        columnR.addComponent(total).inTL(2f, 150f);
        List<Object> param = new ArrayList<>();
        main.addComponent(columnL).inTL(6f, 4f);
        main.addComponent(columnR).inTL((width - 18f) / 2 + 12f, 4f);
        if (num <= Global.getSector().getPlayerFleet().getCargo().getCredits().get()) {
            param.add("Confirm");
            main.addAreaCheckbox(HSII18nUtil.getCampaignString("HSI_Shop_Confirm"), param, base,
                    bg, bright,
                    width / 2 - 180, 30, 0).getPosition().inTL(60f, height - 60f);
        } else {
            param.add("Cancel");
            main.addAreaCheckbox(HSII18nUtil.getCampaignString("HSI_Shop_ConfirmFail"), param, base,
                    bg, bright,
                    width / 2 - 180, 30, 0).getPosition().inTL(60f, height - 60f);
        }
        List<Object> param1 = new ArrayList<>();
        param1.add("Cancel");
        main.addAreaCheckbox(HSII18nUtil.getCampaignString("HSI_Shop_Cancel"), param1, base,
                bg, bright,
                width / 2 - 180, 30, 0).getPosition().inTL(width / 2 - 60f, height - 60f);
    }

    protected String pickRandomOwnerStr() {
        WeightedRandomPicker<String> pool = new WeightedRandomPicker<>();
        pool.add(HSII18nUtil.getCampaignString("HSI_ShopOwner_ChatTouch0"));
        pool.add(HSII18nUtil.getCampaignString("HSI_ShopOwner_ChatTouch1"));
        pool.add(HSII18nUtil.getCampaignString("HSI_ShopOwner_ChatTouch2"));
        return pool.pick();
    }

    protected String pickRandomOwnerConfirmStr() {
        WeightedRandomPicker<String> pool = new WeightedRandomPicker<>();
        pool.add(HSII18nUtil.getCampaignString("HSI_ShopOwner_ChatConfirm0"));
        pool.add(HSII18nUtil.getCampaignString("HSI_ShopOwner_ChatConfirm1"));
        pool.add(HSII18nUtil.getCampaignString("HSI_ShopOwner_ChatConfirm2"));
        return pool.pick();
    }

    protected float getSupplyMult(int sizeTotal) {
        float m = 1;
        float dist = Misc.getDistance(Global.getSector().getPlayerFleet().getLocationInHyperspace(),
                new Vector2f(580f, -17370f));
        m = (float) Math.max(1, Math.min(3f, Math.sqrt(dist * sizeTotal / 10000f)));
        return m;
    }

    protected void drawMainProgressTab(TooltipMakerAPI main, CustomPanelAPI panel, float width, float height) {

        float opad = 10f;
        uiWidth = width;

        EventProgressBarAPI bar = main.addEventProgressBar(this, 100f);
        TooltipCreator barTC = getBarTooltip();
        if (barTC != null) {
            main.addTooltipToPrevious(barTC, TooltipLocation.BELOW, false);
        }

        for (EventStageData curr : stages) {
            if (curr.progress <= 0)
                continue; // no icon for "starting" stage
            // if (curr.rollData == null || curr.rollData.equals(RANDOM_EVENT_NONE))
            // continue;
            if (RANDOM_EVENT_NONE.equals(curr.rollData))
                continue;
            if (curr.wasEverReached && curr.isOneOffEvent && !curr.isRepeatable)
                continue;

            if (curr.hideIconWhenPastStageUnlessLastActive &&
                    curr.progress <= progress &&
                    getLastActiveStage(true) != curr) {
                continue;
            }

            EventStageDisplayData data = createDisplayData(curr.id);
            UIComponentAPI marker = main.addEventStageMarker(data);
            float xOff = bar.getXCoordinateForProgress(curr.progress) - bar.getPosition().getX();
            marker.getPosition().aboveLeft(bar, data.downLineLength).setXAlignOffset(xOff - data.size / 2f - 1);

            TooltipCreator tc = getStageTooltip(curr.id);
            if (tc != null) {
                main.addTooltipTo(tc, marker, TooltipLocation.LEFT, false);
            }
        }

        // progress indicator
        {
            UIComponentAPI marker = main.addEventProgressMarker(this);
            float xOff = bar.getXCoordinateForProgress(progress) - bar.getPosition().getX();
            marker.getPosition().belowLeft(bar, -getBarProgressIndicatorHeight() * 0.5f - 2)
                    .setXAlignOffset(xOff - getBarProgressIndicatorWidth() / 2 - 1);
        }

        main.addSpacer(opad);
        main.addSpacer(opad);
        for (EventStageData curr : stages) {
            if (curr.wasEverReached && curr.isOneOffEvent && !curr.isRepeatable)
                continue;
            addStageDescriptionWithImage(main, curr.id);
        }
        {
            String icon = getIcon();
            float imageSize = getImageSizeForStageDesc(Stage.START);
            // float opad = 10f;
            float indent = 0;
            indent = 10f;
            indent += getImageIndentForStageDesc(Stage.START);
            // float Dwidth = getBarWidth() - indent * 2f;

            TooltipMakerAPI info = main.beginImageWithText(icon, imageSize, width, true);
            // TooltipMakerAPI info =
            // main.beginImageWithText("graphics/icons/missions/ga_intro.png", 64);
            Color h = Misc.getHighlightColor();
            info.addPara(HSII18nUtil.getCampaignString("HPSIDIntelGuidence"), 0f, h,
                    HSII18nUtil.getCampaignString("HPSIDIntelGuidenceHL"));
            if (info.getHeightSoFar() > 0) {
                main.addImageWithText(opad).getPosition().setXAlignOffset(indent);
                main.addSpacer(0).getPosition().setXAlignOffset(-indent);
            }
        }

        float barW = getBarWidth();
        float factorWidth = (barW - opad) / 2f;

        if (withMonthlyFactors() != withOneTimeFactors()) {
            // factorWidth = barW;
            factorWidth = (int) (barW * 0.6f);
        }

        TooltipMakerAPI mFac = main.beginSubTooltip(factorWidth);

        Color c = getFactionForUIColors().getBaseUIColor();
        Color bg = getFactionForUIColors().getDarkUIColor();
        mFac.addSectionHeading("Monthly factors", c, bg, Alignment.MID, opad).getPosition().setXAlignOffset(0);

        float strW = 40f;
        float rh = 20f;
        // rh = 15f;
        mFac.beginTable2(getFactionForUIColors(), rh, false, false,
                "Monthly factors", factorWidth - strW - 3,
                "Progress", strW);

        for (EventFactor factor : factors) {
            if (factor.isOneTime())
                continue;
            if (!factor.shouldShow(this))
                continue;

            String desc = factor.getDesc(this);
            if (desc != null) {
                mFac.addRowWithGlow(Alignment.LMID, factor.getDescColor(this), desc,
                        Alignment.RMID, factor.getProgressColor(this), factor.getProgressStr(this));
                TooltipCreator t = factor.getMainRowTooltip(this);
                if (t != null) {
                    mFac.addTooltipToAddedRow(t, TooltipLocation.RIGHT, false);
                }
            }
            factor.addExtraRows(mFac, this);
        }

        // mFac.addButton("TEST", new String(), factorWidth, 20f, opad);
        mFac.addTable("None", -1, opad);
        mFac.getPrev().getPosition().setXAlignOffset(-5);

        main.endSubTooltip();

        TooltipMakerAPI oFac = main.beginSubTooltip(factorWidth);

        oFac.addSectionHeading("Recent one-time factors", c, bg, Alignment.MID, opad).getPosition().setXAlignOffset(0);

        oFac.beginTable2(getFactionForUIColors(), 20f, false, false,
                "One-time factors", factorWidth - strW - 3,
                "Progress", strW);

        List<EventFactor> reversed = new ArrayList<EventFactor>(factors);
        Collections.reverse(reversed);
        for (EventFactor factor : reversed) {
            if (!factor.isOneTime())
                continue;
            if (!factor.shouldShow(this))
                continue;

            String desc = factor.getDesc(this);
            if (desc != null) {
                oFac.addRowWithGlow(Alignment.LMID, factor.getDescColor(this), desc,
                        Alignment.RMID, factor.getProgressColor(this), factor.getProgressStr(this));
                TooltipCreator t = factor.getMainRowTooltip(this);
                if (t != null) {
                    oFac.addTooltipToAddedRow(t, TooltipLocation.LEFT);
                }
            }
            factor.addExtraRows(oFac, this);
        }

        oFac.addTable("None", -1, opad);
        oFac.getPrev().getPosition().setXAlignOffset(-5);
        main.endSubTooltip();

        float factorHeight = Math.max(mFac.getHeightSoFar(), oFac.getHeightSoFar());
        mFac.setHeightSoFar(factorHeight);
        oFac.setHeightSoFar(factorHeight);

        if (withMonthlyFactors() && withOneTimeFactors()) {
            main.addCustom(mFac, opad * 2f);
            main.addCustomDoNotSetPosition(oFac).getPosition().rightOfTop(mFac, opad);
        } else if (withMonthlyFactors()) {
            main.addCustom(mFac, opad * 2f);
        } else if (withOneTimeFactors()) {
            main.addCustom(oFac, opad * 2f);
        }

        // main.addButton("TEST", new String(), factorWidth, 20f, opad);

    }

    public void addStageDescriptionText(TooltipMakerAPI info, float width, Object stageId) {
        float opad = 10f;
        float small = 0f;
        Color h = Misc.getHighlightColor();
        EventStageData curr = getCurrentStage();
        if (curr == null) {

        } else {
            if ((Stage) stageId == ((Stage) curr.id)) {
                if (stageId == Stage.JUNIOR_COOP) {
                    info.addPara(HSII18nUtil.getCampaignString("HPSIDStageJuniorCoop"), small, h,
                            HSII18nUtil.getCampaignString("HPSIDStageJuniorCoopHL"));
                }
                if (stageId == Stage.SENIOR_COOP) {
                    info.addPara(HSII18nUtil.getCampaignString("HPSIDStageSeniorCoop"), small, h,
                            HSII18nUtil.getCampaignString("HPSIDStageSeniorCoopHL1"),
                            HSII18nUtil.getCampaignString("HPSIDStageSeniorCoopHL2"));
                }
                if (stageId == Stage.DEEPSPACE_SUPPLY) {
                    info.addPara(HSII18nUtil.getCampaignString("HPSIDStageDSSS"), small, h,
                            HSII18nUtil.getCampaignString("HPSIDStageSeniorCoopHL1"),
                            HSII18nUtil.getCampaignString("HPSIDStageSeniorCoopHL2"),
                            HSII18nUtil.getCampaignString("HPSIDStageDSSSHL"));
                }
            }
        }

        /*
         * if(stageId==Stage.DEEPSPACE_SUPPLY){
         * info.addPara(
         * "安全部认为你具备“稳定且有一定价值”的情报来源，因此愿意与你进行初步的合作——不仅会为你提供更好的交换条件，也允许你进行一定程度的报销。",
         * small,h,"报销");
         * }
         */
    }

    @Override
    public String getIcon() {
        return Global.getSettings().getSpriteName("ui", "HSI_HPSID");
    }

    @Override
    protected String getStageIcon(Object stageId) {
        EventStageData esd = getDataFor(stageId);
        if (esd != null) {
            return Global.getSettings().getSpriteName("events", "stage_unknown_neutral");
        }
        return super.getStageIcon(stageId);
    }

    @Override
    protected void advanceImpl(float amount) {
        List<HSIShopRequirement> toRemove = new ArrayList<HSIShopRequirement>(1);
        if (!shopRequirements.isEmpty()) {
            for (HSIShopRequirement r : shopRequirements) {
                if (r.isExpired()) {
                    if (createCargoPodForReqirementsAndHL(r))
                        toRemove.add(r);
                }
            }
        }
        shopRequirements.removeAll(toRemove);
    }

    protected boolean createCargoPodForReqirementsAndHL(HSIShopRequirement req) {
        StarSystemAPI system = null;
        CampaignFleetAPI player = Global.getSector().getPlayerFleet();
        if (player.getContainingLocation() instanceof StarSystemAPI) {
            system = (StarSystemAPI) player.getContainingLocation();
        } else {
            List<StarSystemAPI> sys = Misc.getSystemsInRange(player, null, true, 3000f);
            if (!sys.isEmpty())
                system = sys.get(0);
        }
        if (system != null) {
            JumpPointAPI jp = Misc.getDistressJumpPoint(system);
            if (jp != null) {
                SectorEntityToken pod = system.addCustomEntity(null, HSII18nUtil.getCampaignString("HSI_Shop_Pod_Name"),
                        Entities.CARGO_PODS, Factions.NEUTRAL);
                pod.setCircularOrbit(jp, (float) Math.random() * 100f, 100f + (float) Math.random() * 100f,
                        15f + (float) Math.random() * 10f);
                pod.getCargo().addAll(req.getCargo());
                CargoPodsEntityPlugin plugin = (CargoPodsEntityPlugin) pod.getCustomPlugin();
                if (plugin != null)
                    plugin.setNeverExpire(true);
                Misc.makeImportant(pod, getName());
            } else {
                SectorEntityToken pod = system.addCustomEntity(null, HSII18nUtil.getCampaignString("HSI_Shop_Pod_Name"),
                        Entities.CARGO_PODS, Factions.NEUTRAL);
                Vector2f loc = Misc.getPointWithinRadius(player.getLocation(), 2000f);
                pod.setLocation(loc.x, loc.y);
                pod.getCargo().addAll(req.getCargo());
                CargoPodsEntityPlugin plugin = (CargoPodsEntityPlugin) pod.getCustomPlugin();
                if (plugin != null)
                    plugin.setNeverExpire(true);
                Misc.makeImportant(pod, getName());
            }
        } else {
            return false;
        }
        MessageIntel msg = new MessageIntel();
        msg.setIcon("graphics/factions/crest_HPSID.png");
        msg.addLine(HSII18nUtil.getCampaignString("HSI_Shop_Arrival"), Misc.getTextColor(),
                new String[] { req.getDescStr(), system.getName() }, Misc.getHighlightColor());
        Global.getSector().getCampaignUI().addMessage(msg, MessageClickAction.NOTHING);

        return true;
    }

    public int getMonthlyProgress() {
        int total = 0;
        float mult = 1f;
        for (EventFactor factor : factors) {
            if (factor.isOneTime())
                continue;
            total += factor.getProgress(this);
            // mult *= factor.getAllProgressMult(this);
        }

        total = Math.min(total, 100);

        return total;
    }

    protected EventStageData getCurrentStage() {
        EventStageData toReturn = null;
        for (EventStageData stage : stages) {
            if (toReturn == null)
                toReturn = stage;
            if (progress >= stage.progress && stage.progress > toReturn.progress) {
                toReturn = stage;
            }
        }
        return toReturn;
    }

    protected String getName() {
        return HSII18nUtil.getCampaignString("HPSIDIntelName");
    }

    @Override
    public Set<String> getIntelTags(SectorMapAPI map) {
        Set<String> tags = super.getIntelTags(map);
        tags.add("HSI");
        return tags;
    }

    @Override
    public void reportBattleOccurred(CampaignFleetAPI arg0, CampaignFleetAPI arg1, BattleAPI arg2) {

    }

    @Override
    public void reportFleetDespawnedToListener(CampaignFleetAPI arg0, FleetDespawnReason arg1, Object arg2) {

    }

    private int totalProgressFromLastCheck = 0;
    private int totalMonthFromLastCheck = 0;

    public void addFactor(EventFactor factor) {
        super.addFactor(factor);
        totalProgressFromLastCheck += factor.getProgress(this);
    }

    protected static final int cost0 = 1;
    protected static final int cost1 = 10;
    protected static final int cost2 = 50;
    protected static final int cost3 = 300;

    public void reportEconomyMonthEnd() {
        if (Global.getSector().getPlayerFleet() == null || Global.getSector().getPlayerFleet().getCargo() == null
                || Global.getSector().getFaction("HSI") == null)
            return;
        if (totalMonthFromLastCheck >= 12) {
            if (totalProgressFromLastCheck > 0) {
                MessageIntel msg = new MessageIntel();
                String str = ""+totalProgressFromLastCheck;
                msg.setIcon("graphics/factions/crest_HPSID.png");
                msg.addLine(HSII18nUtil.getCampaignString("HPSIDMonthlyReward"), Misc.getTextColor(),
                        new String[] { "+" + str }, Misc.getHighlightColor());
                Global.getSector().getCampaignUI().addMessage(msg, MessageClickAction.NOTHING);
            }

            while (totalProgressFromLastCheck > 0) {
                if (totalProgressFromLastCheck >= cost3 && getProgress() >= getDataFor(Stage.SENIOR_COOP).progress) {
                    WeightedRandomPicker<CargoStackAPI> p3 = HSIHPSIDMonthlyRewards.getTierPicker(3);
                    CargoStackAPI r = p3.pick();
                    totalProgressFromLastCheck -= cost3;
                    Global.getSector().getPlayerFleet().getCargo().addFromStack(r);
                } else if (totalProgressFromLastCheck >= cost2
                        && getProgress() >= getDataFor(Stage.SENIOR_COOP).progress) {
                    WeightedRandomPicker<CargoStackAPI> p2 = HSIHPSIDMonthlyRewards.getTierPicker(2);
                    CargoStackAPI r = p2.pick();
                    totalProgressFromLastCheck -= cost2;
                    Global.getSector().getPlayerFleet().getCargo().addFromStack(r);
                    continue;
                } else if (totalProgressFromLastCheck >= cost1) {
                    WeightedRandomPicker<CargoStackAPI> p1 = HSIHPSIDMonthlyRewards.getTierPicker(1);
                    CargoStackAPI r = p1.pick();
                    totalProgressFromLastCheck -= cost1;
                    Global.getSector().getPlayerFleet().getCargo().addFromStack(r);
                    continue;
                } else if (totalProgressFromLastCheck >= cost0) {
                    WeightedRandomPicker<CargoStackAPI> p0 = HSIHPSIDMonthlyRewards.getTierPicker(0);
                    CargoStackAPI r = p0.pick();
                    totalProgressFromLastCheck -= cost0;
                    Global.getSector().getPlayerFleet().getCargo().addFromStack(r);
                    continue;
                }
            }
            totalProgressFromLastCheck = 0;
            totalMonthFromLastCheck -=12;
        }
        totalMonthFromLastCheck++;
        switch ((Stage) getCurrentStage().id) {
            case DEEPSPACE_SUPPLY:
                discount.setMax(15000f);
                break;
            default:
                discount.setMax(0);
                break;

        }
        discount.refresh();
    }

    public void reportEconomyTick(int iterIndex) {
        if (Global.getSector().getFaction("HSI") == null)
            return;
        int credits = computeCreditsPerTick();

        if (credits != 0) {
            FDNode node = getMonthlyReportNode();
            if (credits > 0) {
                node.income += credits;
            } else if (credits < 0) {
                node.upkeep -= credits;
            }
        }
    }

    public FDNode getMonthlyReportNode() {
        MonthlyReport report = SharedData.getData().getCurrentReport();
        FDNode marketsNode = report.getNode(MonthlyReport.EXPORTS);
        if (marketsNode.name == null) {
            marketsNode.name = "Exports";
            marketsNode.custom = MonthlyReport.EXPORTS;
            marketsNode.tooltipCreator = report.getMonthlyReportTooltip();
        }

        FDNode paymentNode = report.getNode(marketsNode, "HPSIDTrade");
        paymentNode.name = "HPSID" + HSII18nUtil.getCampaignString("HPSIDStageSeniorCoopHL2");
        // paymentNode.upkeep += payment;
        // paymentNode.icon = Global.getSettings().getSpriteName("income_report",
        // "generic_expense");
        paymentNode.icon = Global.getSector().getFaction("HSI").getCrest();

        if (paymentNode.tooltipCreator == null) {
            paymentNode.tooltipCreator = new TooltipCreator() {
                public boolean isTooltipExpandable(Object tooltipParam) {
                    return false;
                }

                public float getTooltipWidth(Object tooltipParam) {
                    return 450;
                }

                public void createTooltip(TooltipMakerAPI tooltip, boolean expanded, Object tooltipParam) {
                    tooltip.addPara(HSII18nUtil.getCampaignString("HPSIDFNDesc"), 0f);
                }
            };
        }

        return paymentNode;
    }

    public int computeCreditsPerMonth() {
        int perTick = computeCreditsPerTick();
        float numIter = Global.getSettings().getFloat("economyIterPerMonth");
        return (int) (perTick * numIter);
    }

    public static int computeCreditsPerTick() {
        // float numIter = Global.getSettings().getFloat("economyIterPerMonth");
        // float f = 1f / numIter;

        int payment = 0;
        HSIHPSIDLevelIntel intel = HSIHPSIDLevelIntel.getInstance();
        // EventStageData stage;
        int max = 0;
        for (EventStageData curr : intel.getStages()) {
            if (!curr.wasEverReached) {
                continue;
            } else {
                if (curr.progress > max) {
                    // stage = curr;
                    max = curr.progress;
                }
            }
        }
        switch (max) {
            case 150:
                payment = 3000;
                break;
            case 300:
                payment = 4500;
                break;
            default:
                break;
        }
        return payment;
    }

}