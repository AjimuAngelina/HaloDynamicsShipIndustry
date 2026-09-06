package com.fs.starfarer.api.impl.campaign.rulecmd;

import java.util.List;
import java.util.Map;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.util.Misc;
import org.ajimu.HaloDynamics.campaign.HSIExpectedReality.HSIExpectedRealityTravelMissionIntel;

public class HSIStoryCMD extends BaseCommandPlugin{
    public boolean execute(String ruleId, InteractionDialogAPI dialog, List<Misc.Token> params,
                           Map<String, MemoryAPI> memoryMap) {
        String command = params.get(0).getString(memoryMap);
        boolean success = false;
        switch (command) {
            case "isPLBlockadeOnGoing":
                return HSITC2PLCrisisCMD.isBlockadeActive();
            case "canOfferChap2Travel":
                return HSIExpectedRealityTravelMissionIntel.canOfferTravelMission();
            case "canBeginChap2Travel":
                return HSIExpectedRealityTravelMissionIntel.canBeginTravelMission();
            case "isChap2TravelActive":
                return HSIExpectedRealityTravelMissionIntel.isTravelMissionActive();
            case "beginChap2Travel":
                HSIExpectedRealityTravelMissionIntel.cleanupLegacyIntelEntries();
                if (!HSIExpectedRealityTravelMissionIntel.canBeginTravelMission()) {
                    return false;
                }
                HSIExpectedRealityTravelMissionIntel mission = new HSIExpectedRealityTravelMissionIntel();
                mission.createAndAbortIfFailed(null,false);
                if (mission.isMissionCreationAborted()) {
                    return false;
                }
                mission.accept(null,null);
                HSITC2PLCrisisCMD.recordDepartureState();
                HSIExpectedRealityTravelMissionIntel.markDirectorAway();
                return true;
            case "finishChap2":
                if (!HSIExpectedRealityTravelMissionIntel.isTravelMissionActive()) {
                    return false;
                }
                Global.getSector().getMemoryWithoutUpdate().set(
                        HSIExpectedRealityTravelMissionIntel.FINISHED_KEY, true);
                HSIExpectedRealityTravelMissionIntel.markDirectorReturned();
                return true;
            case "checkRep":
                String personId = params.get(1).getString(memoryMap);
                String compare = params.get(2).getString(memoryMap);
                float value = params.get(3).getFloat(memoryMap);
                if(Global.getSector().getImportantPeople().getPerson(personId)!=null){
                    PersonAPI person = Global.getSector().getImportantPeople().getPerson(personId);
                    switch (compare){
                        case "L":
                            return person.getRelToPlayer().getRel()>(value/100f);
                        case "S":
                            return person.getRelToPlayer().getRel()<(value/100f);
                        case "LE":
                            return person.getRelToPlayer().getRel()>=(value/100f);
                        case "SE":
                            return person.getRelToPlayer().getRel()<=(value/100f);
                    }
                }
                return false;
        }
        return success;
    }
}
