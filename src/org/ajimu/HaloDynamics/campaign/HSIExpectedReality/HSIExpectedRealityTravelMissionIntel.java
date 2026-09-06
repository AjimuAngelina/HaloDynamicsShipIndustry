package org.ajimu.HaloDynamics.campaign.HSIExpectedReality;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CommDirectoryEntryAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import com.fs.starfarer.api.campaign.comm.IntelInfoPlugin;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.impl.campaign.missions.hub.HubMissionWithSearch;
import com.fs.starfarer.api.ui.SectorMapAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.util.Misc;
import org.ajimu.HaloDynamics.kit.HSII18nUtil;
import org.ajimu.HaloDynamics.kit.HSIIds;
import org.ajimu.HaloDynamics.scripts.HSIGenerator.HSIIPManager;

import java.awt.*;
import java.util.ArrayList;
import java.util.List;

public class HSIExpectedRealityTravelMissionIntel extends HubMissionWithSearch {
    /** The global reference which owns the single active travel mission. */
    public static final String REFERENCE_KEY = "$HSIExpectedRealityTravel_ref";

    /** The global flag used by rules to hide the start option while the mission is active. */
    public static final String IN_PROGRESS_KEY = "$HSITC2TravelInProgress";

    /** The global flag set after the Kazeron arrival scene has started once. */
    public static final String ARRIVAL_STARTED_KEY = "$HSITC2ArrivalStarted";

    /** The completed prerequisite scene required before chapter two may be offered. */
    public static final String PREREQUISITE_FINISHED_KEY = "$HSITC1AFinished";

    /** The accepted chapter-two contract required before the travel mission may begin. */
    public static final String ACCEPTED_KEY = "$HSITC2Accepted";

    /** The normal successful ending flag. */
    public static final String FINISHED_KEY = "$HSITC2Finished";

    /** The travel-timeout failure flag. */
    public static final String FAILED_ARRIVAL_KEY = "$HSITC2FailedArriveOnTime";

    /** Persistent TC2 marker indicating that the away state has been cleared after the mission. */
    public static final String DIRECTOR_RESTORED_KEY = "$HSITC2DirectorRestored";

    /** Global story-state flag indicating that the commissioner is travelling away from the space bridge. */
    public static final String DIRECTOR_AWAY_KEY = "$HSIDirectorAway";

    /** Obsolete delayed-return flag retained only so existing saves can be cleaned. */
    private static final String LEGACY_JUST_FINISHED_KEY = "$HSITC2JustFinished";

    /** Obsolete delayed-return state retained only so existing saves can be cleaned. */
    private static final String LEGACY_DIRECTOR_RETURN_DELAY_STARTED_KEY =
            "$HSITC2DirectorReturnDelayStarted";

    public static float MISSION_DAYS = 30f;

    public enum Stage {
        MISSION_START,
        OUT_TIME_END,
        SAVED_END
    }
    protected SectorEntityToken kazeron;
    protected StarSystemAPI system = null;



    @Override
    protected boolean create(MarketAPI createdAt, boolean barEvent) {//当任务被创建时自动调用
        setStartingStage(Stage.MISSION_START);

        addSuccessStages(Stage.SAVED_END);

        addFailureStages(Stage.OUT_TIME_END);

        if (!canBeginTravelMission()) {
            return false;
        }

        MarketAPI kazeron_market =  Global.getSector().getEconomy().getMarket("kazeron");
        //Global.getLogger(this.getClass()).info("kazeron is "+kazeron_market);

        if(kazeron_market == null || kazeron_market.getPrimaryEntity() == null) return false;

        if (!setGlobalReference(REFERENCE_KEY, IN_PROGRESS_KEY)) {
            return false;
        }

        kazeron = kazeron_market.getPrimaryEntity();

        system = kazeron.getStarSystem();

        makeImportant(kazeron, "$HSITC2Visit", Stage.MISSION_START);

        // FINISHED_KEY is a permanent story flag written by HSIStoryCMD. Using
        // setStageOnGlobalFlag() here would register it for automatic removal
        // when BaseHubMission aborts after a successful ending.
        setStageOnCustomCondition(Stage.SAVED_END, new GlobalBooleanChecker(FINISHED_KEY));

        setTimeLimit(Stage.OUT_TIME_END, MISSION_DAYS, system);

        return true;
    }

    /**
     * Returns whether any terminal story flag has already closed this travel mission.
     *
     * @return true when the travel mission must not be created again
     */
    public static boolean isStoryChainFinished()
    {
        if (Global.getSector() == null) return false;
        MemoryAPI memory = Global.getSector().getMemoryWithoutUpdate();
        return memory.getBoolean(FAILED_ARRIVAL_KEY)
                || memory.getBoolean(FINISHED_KEY);
    }

    /**
     * Repairs saves whose successful TC2 result was removed by the old mission connection.
     *
     * Older versions registered {@link #FINISHED_KEY} through setStageOnGlobalFlag(), so the
     * base mission cleanup removed it after the final scene. Arrival, acceptance, restored-director
     * state, and the absence of an active mission together identify that completed legacy state.
     *
     * @return true when this call restored the permanent successful-ending flag
     */
    public static boolean repairLegacySuccessfulEnding()
    {
        if (Global.getSector() == null) return false;

        MemoryAPI memory = Global.getSector().getMemoryWithoutUpdate();
        if (isStoryChainFinished()
                || !memory.getBoolean(ACCEPTED_KEY)
                || !memory.getBoolean(ARRIVAL_STARTED_KEY)
                || !memory.getBoolean(DIRECTOR_RESTORED_KEY)
                || memory.getBoolean(IN_PROGRESS_KEY)
                || memory.contains(REFERENCE_KEY))
        {
            return false;
        }

        memory.set(FINISHED_KEY, true);
        markDirectorReturned();
        return true;
    }

    /**
     * Repairs time-limit state serialized by versions which used the active stage as the timeout result.
     *
     * A mission whose obsolete timeout already fired has no time-limit object left but remains at
     * {@link Stage#MISSION_START}; that invalid state is converted directly to the failure stage.
     *
     * @param amount elapsed real time passed to the base mission implementation
     */
    @Override
    protected void advanceImpl(float amount)
    {
        if (currentStage == Stage.MISSION_START && !isEnding() && !isEnded())
        {
            if (timeLimit == null)
            {
                setCurrentStage(Stage.OUT_TIME_END, null, null);
                return;
            }
            if (timeLimit.failStage == Stage.MISSION_START)
            {
                timeLimit.failStage = Stage.OUT_TIME_END;
            }
        }
        super.advanceImpl(amount);
    }

    /**
     * Marks the commissioner as away without removing her market person or comm-directory entry.
     */
    public static void markDirectorAway()
    {
        if (Global.getSector() == null) return;

        MemoryAPI memory = Global.getSector().getMemoryWithoutUpdate();
        memory.set(DIRECTOR_AWAY_KEY, true);
        memory.unset(DIRECTOR_RESTORED_KEY);
        clearLegacyReturnDelayState(memory);
    }

    /**
     * Clears the away state when chapter two reaches either terminal result.
     */
    public static void markDirectorReturned()
    {
        if (Global.getSector() == null) return;

        MemoryAPI memory = Global.getSector().getMemoryWithoutUpdate();
        memory.unset(DIRECTOR_AWAY_KEY);
        memory.set(DIRECTOR_RESTORED_KEY, true);
        clearLegacyReturnDelayState(memory);
    }

    /**
     * Synchronizes the general away flag with the authoritative TC2 lifecycle.
     *
     * Active travel always means away. A terminal result always means returned. A free mission
     * slot clears stale away state without fabricating a completed TC2 restoration marker.
     */
    public static void synchronizeDirectorAwayState()
    {
        if (Global.getSector() == null) return;

        MemoryAPI memory = Global.getSector().getMemoryWithoutUpdate();
        if (isTravelMissionActive())
        {
            if (!memory.getBoolean(DIRECTOR_AWAY_KEY)
                    || memory.getBoolean(DIRECTOR_RESTORED_KEY))
            {
                markDirectorAway();
            }
            return;
        }

        if (isStoryChainFinished())
        {
            if (memory.getBoolean(DIRECTOR_AWAY_KEY)
                    || !memory.getBoolean(DIRECTOR_RESTORED_KEY))
            {
                markDirectorReturned();
            }
            return;
        }

        if (!memory.getBoolean(IN_PROGRESS_KEY) && !memory.contains(REFERENCE_KEY))
        {
            memory.unset(DIRECTOR_AWAY_KEY);
        }
    }

    /**
     * Checks the permanent space-bridge contact invariant used by legacy-save repair.
     *
     * @return true when the commissioner remains the visible administrator contact
     */
    public static boolean isDirectorContactPresent()
    {
        if (Global.getSector() == null) return false;

        MarketAPI spaceBridge = Global.getSector().getEconomy().getMarket("HSI_SpaceBridge_Market");
        PersonAPI director = HSIIPManager.getDirector();
        if (spaceBridge == null || director == null) return false;

        CommDirectoryEntryAPI entry = spaceBridge.getCommDirectory().getEntryForPerson(director.getId());
        return spaceBridge.getPeopleCopy().contains(director)
                && spaceBridge.getAdmin() == director
                && director.getMarket() == spaceBridge
                && entry != null
                && entry.getEntryData() == director
                && !entry.isHidden();
    }

    /**
     * Repairs saves made by versions which physically removed the commissioner during TC2.
     *
     * This migration never runs as part of departure. New travel state is represented only by
     * {@link #DIRECTOR_AWAY_KEY}; the commissioner remains a visible space-bridge contact.
     *
     * @return true when the permanent contact invariant is valid after the repair
     */
    public static boolean repairLegacyDirectorContact()
    {
        if (Global.getSector() == null) return false;

        MarketAPI spaceBridge = Global.getSector().getEconomy().getMarket("HSI_SpaceBridge_Market");
        PersonAPI director = HSIIPManager.getDirector();
        if (spaceBridge == null || director == null)
        {
            Global.getLogger(HSIExpectedRealityTravelMissionIntel.class)
                    .warn("Unable to repair the commissioner contact: person or space bridge missing.");
            return false;
        }

        MarketAPI kazeron = Global.getSector().getEconomy().getMarket("kazeron");
        if (kazeron != null)
        {
            if (kazeron.getPeopleCopy().contains(director))
            {
                kazeron.removePerson(director);
            }
            kazeron.getCommDirectory().removePerson(director);
        }

        if (!spaceBridge.getPeopleCopy().contains(director))
        {
            spaceBridge.addPerson(director);
        }
        director.setMarket(spaceBridge);
        Global.getSector().getImportantPeople().getData(director).getLocation().setMarket(spaceBridge);
        spaceBridge.setAdmin(director);

        CommDirectoryEntryAPI entry = spaceBridge.getCommDirectory().getEntryForPerson(director.getId());
        if (entry != null && entry.getEntryData() != director)
        {
            spaceBridge.getCommDirectory().removeEntry(entry);
            entry = null;
        }
        if (entry == null)
        {
            spaceBridge.getCommDirectory().addPerson(director, 0);
            entry = spaceBridge.getCommDirectory().getEntryForPerson(director.getId());
        }
        if (entry != null && entry.isHidden())
        {
            entry.setHidden(false);
        }
        return isDirectorContactPresent();
    }

    /**
     * Removes obsolete delayed-return flags from saves made by earlier implementations.
     *
     * @param memory global campaign memory
     */
    private static void clearLegacyReturnDelayState(MemoryAPI memory)
    {
        memory.unset(LEGACY_JUST_FINISHED_KEY);
        memory.unset(LEGACY_DIRECTOR_RETURN_DELAY_STARTED_KEY);
    }

    /**
     * Returns whether the chapter-two contract may be offered through its legal story entrance.
     *
     * @return true only after the prerequisite scene and before accepting or starting chapter two
     */
    public static boolean canOfferTravelMission()
    {
        if (Global.getSector() == null || isStoryChainFinished()) return false;
        MemoryAPI memory = Global.getSector().getMemoryWithoutUpdate();
        return memory.getBoolean(PREREQUISITE_FINISHED_KEY)
                && !memory.getBoolean(ACCEPTED_KEY)
                && isTravelSlotAvailable(memory);
    }

    /**
     * Returns whether the accepted story may create its single travel mission now.
     *
     * @return true only with legal story authorization and while no mission owns the global reference
     */
    public static boolean canBeginTravelMission()
    {
        if (Global.getSector() == null || isStoryChainFinished()) return false;
        MemoryAPI memory = Global.getSector().getMemoryWithoutUpdate();
        return hasLegalTravelAuthorization(memory) && isTravelSlotAvailable(memory);
    }

    /**
     * Returns whether the current global reference is the legal active chapter-two travel mission.
     *
     * @return true only for the configured mission at its travel stage after the required story entrance
     */
    public static boolean isTravelMissionActive()
    {
        if (Global.getSector() == null || isStoryChainFinished()) return false;
        MemoryAPI memory = Global.getSector().getMemoryWithoutUpdate();
        if (!hasLegalTravelAuthorization(memory) || !memory.getBoolean(IN_PROGRESS_KEY)) return false;

        Object reference = memory.get(REFERENCE_KEY);
        if (!(reference instanceof HSIExpectedRealityTravelMissionIntel)) return false;

        HSIExpectedRealityTravelMissionIntel mission = (HSIExpectedRealityTravelMissionIntel) reference;
        return !mission.isEnding()
                && !mission.isEnded()
                && mission.hasConfiguredLifecycle()
                && mission.getCurrentStage() == Stage.MISSION_START;
    }

    /**
     * Checks the persistent story flags which authorize chapter-two travel.
     *
     * @param memory global campaign memory containing the story flags
     * @return true after the prerequisite scene and contract acceptance
     */
    private static boolean hasLegalTravelAuthorization(MemoryAPI memory)
    {
        return memory.getBoolean(PREREQUISITE_FINISHED_KEY) && memory.getBoolean(ACCEPTED_KEY);
    }

    /**
     * Checks whether the unique mission slot is currently unowned.
     *
     * @param memory global campaign memory containing the uniqueness flags
     * @return true when no travel mission is active or referenced
     */
    private static boolean isTravelSlotAvailable(MemoryAPI memory)
    {
        return !memory.getBoolean(IN_PROGRESS_KEY) && !memory.contains(REFERENCE_KEY);
    }

    /**
     * Removes duplicate Intel entries created by older versions and clears completed leftovers.
     *
     * The mission stored in {@link #REFERENCE_KEY} is retained while the story is active. All
     * other instances are creation-failure ghosts: they were accepted after creation had aborted
     * and therefore have no stage transitions capable of ending them.
     */
    public static void cleanupLegacyIntelEntries()
    {
        if (Global.getSector() == null) return;

        MemoryAPI memory = Global.getSector().getMemoryWithoutUpdate();
        Object reference = memory.get(REFERENCE_KEY);
        HSIExpectedRealityTravelMissionIntel canonical = null;
        if (reference instanceof HSIExpectedRealityTravelMissionIntel) {
            canonical = (HSIExpectedRealityTravelMissionIntel) reference;
            if (!canonical.hasConfiguredLifecycle()) canonical = null;
        }

        List<IntelInfoPlugin> entries = new ArrayList<IntelInfoPlugin>(
                Global.getSector().getIntelManager().getIntel(HSIExpectedRealityTravelMissionIntel.class));

        if (isStoryChainFinished()) {
            HSIExpectedRealityTravelMissionIntel completedEntry = null;
            for (IntelInfoPlugin entry : entries) {
                HSIExpectedRealityTravelMissionIntel mission =
                        (HSIExpectedRealityTravelMissionIntel) entry;
                if (mission.isEnding() && !mission.isEnded()) {
                    completedEntry = mission;
                    break;
                }
            }

            if (completedEntry == null && canonical != null
                    && !canonical.isEnding() && !canonical.isEnded()) {
                completedEntry = canonical;
                completedEntry.setCurrentStage(getTerminalStage(memory), null, null);
            }

            for (IntelInfoPlugin entry : entries) {
                HSIExpectedRealityTravelMissionIntel mission =
                        (HSIExpectedRealityTravelMissionIntel) entry;
                if (mission != completedEntry) {
                    discardIntelEntry(mission);
                }
            }
            memory.unset(REFERENCE_KEY);
            memory.unset(IN_PROGRESS_KEY);
            markDirectorReturned();
            return;
        }

        if (!hasLegalTravelAuthorization(memory)) {
            for (IntelInfoPlugin entry : entries) {
                discardIntelEntry((HSIExpectedRealityTravelMissionIntel) entry);
            }
            memory.unset(REFERENCE_KEY);
            memory.unset(IN_PROGRESS_KEY);
            memory.unset(ARRIVAL_STARTED_KEY);
            memory.unset(DIRECTOR_AWAY_KEY);
            return;
        }

        if (canonical == null) {
            for (IntelInfoPlugin entry : entries) {
                HSIExpectedRealityTravelMissionIntel mission =
                        (HSIExpectedRealityTravelMissionIntel) entry;
                if (!mission.isEnding() && !mission.isEnded() && mission.hasConfiguredLifecycle()) {
                    canonical = mission;
                    memory.set(REFERENCE_KEY, canonical);
                    memory.set(IN_PROGRESS_KEY, true);
                    break;
                }
            }
        }

        for (IntelInfoPlugin entry : entries) {
            HSIExpectedRealityTravelMissionIntel mission =
                    (HSIExpectedRealityTravelMissionIntel) entry;
            if (mission != canonical) {
                discardIntelEntry(mission);
            }
        }

        if (canonical == null) {
            memory.unset(REFERENCE_KEY);
            memory.unset(IN_PROGRESS_KEY);
            memory.unset(DIRECTOR_AWAY_KEY);
        } else {
            memory.set(REFERENCE_KEY, canonical);
            memory.set(IN_PROGRESS_KEY, true);
            markDirectorAway();
            synchronizeLegacyArrivalState(memory);
        }
    }

    /**
     * Prevents an old save already past the Kazeron arrival from replaying that scene once.
     *
     * @param memory global campaign memory receiving the migrated one-shot flag
     */
    private static void synchronizeLegacyArrivalState(MemoryAPI memory)
    {
        if (memory.getBoolean(ARRIVAL_STARTED_KEY)) return;
        MarketAPI market = Global.getSector().getEconomy().getMarket("kazeron");
        PersonAPI director = Global.getSector().getImportantPeople().getPerson(HSIIds.PERSON.THE_COMMISSIONER);
        if (market != null && director != null && market.getPeopleCopy().contains(director)) {
            memory.set(ARRIVAL_STARTED_KEY, true);
        }
    }

    /**
     * Distinguishes a fully-created mission from an older creation-failure ghost.
     *
     * @return true when the mission has both its completion connections and time limit
     */
    private boolean hasConfiguredLifecycle()
    {
        return timeLimit != null && !connections.isEmpty();
    }

    /**
     * Resolves the mission result represented by the story's terminal flags.
     *
     * @param memory global campaign memory containing the story flags
     * @return the matching success or failure stage
     */
    private static Stage getTerminalStage(MemoryAPI memory)
    {
        if (memory.getBoolean(FAILED_ARRIVAL_KEY)) return Stage.OUT_TIME_END;
        return Stage.SAVED_END;
    }

    /**
     * Removes an invalid Intel entry without running mission completion logic.
     *
     * @param mission duplicate or already-ended mission entry to discard
     */
    private static void discardIntelEntry(HSIExpectedRealityTravelMissionIntel mission)
    {
        mission.setImportant(false);
        Global.getSector().removeScript(mission);
        Global.getSector().getIntelManager().removeIntel(mission);
    }



    protected void updateInteractionDataImpl() {//当任务被手动刷新时（例如在rules里使用Call XXXXX updateData）时调用
        if (getCurrentStage() != null) {

            set("$HSI_ExpectedRealityTravel_stage", ((Enum<?>)getCurrentStage()).name());

        }

        set("$HSI_ExpectedRealityTravel_starName", system.getNameWithNoType());

        set("$HSI_ExpectedRealityTravel_systemName", system.getNameWithLowercaseTypeShort());

        set("$HSI_ExpectedRealityTravel_dist", getDistanceLY(kazeron));
    }

    /**
     * Supplies a reliable map target for both new missions and missions loaded from older saves.
     *
     * @param map sector map requesting the location
     * @param currentStage stage whose objective should be shown
     * @return Kazeron while travelling, otherwise the base mission location
     */
    @Override
    public SectorEntityToken getMapLocation(SectorMapAPI map, Object currentStage)
    {
        if (currentStage == Stage.MISSION_START) {
            SectorEntityToken target = kazeron;
            if (target == null) {
                MarketAPI market = Global.getSector().getEconomy().getMarket("kazeron");
                if (market != null) target = market.getPrimaryEntity();
            }
            if (target != null) return getMapLocationFor(target);
        }
        return super.getMapLocation(map, currentStage);
    }

    /**
     * Clears uniqueness and away state when this mission begins ending.
     */
    @Override
    protected void notifyEnding()
    {
        MemoryAPI memory = Global.getSector().getMemoryWithoutUpdate();
        if (currentStage == Stage.OUT_TIME_END)
        {
            memory.set(FAILED_ARRIVAL_KEY, true);
        }
        super.notifyEnding();
        if (memory.get(REFERENCE_KEY) == this) {
            memory.unset(REFERENCE_KEY);
            memory.unset(IN_PROGRESS_KEY);
        }
        markDirectorReturned();
    }



    @Override
    public void addDescriptionForNonEndStage(TooltipMakerAPI info, float width, float height) {
        float opad = 10f;
        Color h = Misc.getHighlightColor();
        if (currentStage == Stage.MISSION_START) {
            info.addPara(HSII18nUtil.getCampaignString("HSI_ExpectedRealityTravelMission_NextStep"), opad);
        } else if (currentStage == Stage.SAVED_END) {
            info.addPara(HSII18nUtil.getCampaignString("HSI_ExpectedRealityTravelMission_NextStep2"), opad);
        }else if (currentStage == Stage.OUT_TIME_END) {
            info.addPara(HSII18nUtil.getCampaignString("HSI_ExpectedRealityTravelMission_NextStep3"), opad);
        }
    }

    @Override
    public void createSmallDescription(TooltipMakerAPI info, float width, float height) {
        Color h = Misc.getHighlightColor();
        Color g = Misc.getGrayColor();
        float pad = 3f;
        float opad = 10f;

        addDescriptionForCurrentStage(info, width, height);

        addBulletPoints(info, ListInfoMode.IN_DESC);
    }

    @Override
    public boolean addNextStepText(TooltipMakerAPI info, Color tc, float pad) {
        Color h = Misc.getHighlightColor();
        if (currentStage == Stage.MISSION_START) {
            if (system!=null&&system.isCurrentLocation()) {
                info.addPara(HSII18nUtil.getCampaignString("HSI_ExpectedRealityTravelMission_NextStep"), tc, pad);
            }
            return true;
        } else if (currentStage == Stage.SAVED_END) {
            info.addPara(HSII18nUtil.getCampaignString("HSI_ExpectedRealityTravelMission_NextStep2"), tc, pad);
            return true;
        } else if (currentStage == Stage.OUT_TIME_END) {
            info.addPara(HSII18nUtil.getCampaignString("HSI_ExpectedRealityTravelMission_NextStep3"), tc, pad);
            return true;
        }
        return false;
    }

    @Override
    public String getBaseName() {//在各处显示给玩家看的任务名称，可自定义
        if(currentStage.equals(Stage.SAVED_END)){
            return HSII18nUtil.getCampaignString("HSI_ExpectedRealityMission_Name");
        }
        return HSII18nUtil.getCampaignString("HSI_ExpectedRealityTravelMission_Name");
    }
    @Override
    public void addDescriptionForCurrentStage(TooltipMakerAPI info, float width, float height) {
        float opad = 10f;
        String text = getStageDescriptionText();
        if (text != null) {
            info.addPara(text, opad);
        } else {
            addDescriptionForNonEndStage(info,width,height);
        }
    }
    @Override
    public String getIcon() {
        return Global.getSector().getFaction("HSI").getCrest();
    }
}
