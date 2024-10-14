package data.scripts;

import com.fs.starfarer.api.EveryFrameScript;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.campaign.FleetAssignment;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.characters.PersonAPI;

import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.fleet.FleetMemberType;
import com.fs.starfarer.api.impl.campaign.fleets.FleetFactoryV3;
import com.fs.starfarer.api.impl.campaign.fleets.FleetParamsV3;
import com.fs.starfarer.api.impl.campaign.ids.Factions;
import com.fs.starfarer.api.impl.campaign.ids.FleetTypes;
import com.fs.starfarer.api.impl.campaign.ids.MemFlags;
import com.fs.starfarer.api.util.IntervalUtil;
import com.fs.starfarer.api.util.Misc;
import data.kit.HSIIds;
import data.scripts.HSIGenerator.HSIIPManager;
import org.lwjgl.util.vector.Vector2f;

public class HSICampaignScript implements EveryFrameScript {
    public enum HSIGlobalState {
        WAITING_FOR_START, ASK_FOR_DATA, TEST_PATROL, BUILD_FACILITY, ENGAGE, WAR_STAGE_1, WAR_STAGE_2, WAR_STAGE_3,
        END_WAR, NEGOTIATE, LOST_WAR, TOTAL_WAR
    }

    protected HSIGlobalState state = HSIGlobalState.WAITING_FOR_START;
    //protected float elaspsed = 0;
    //protected float stageLength = 240f+(float)((0.7f-Math.random())*80f);
    protected SectorAPI sector;

    protected IntervalUtil StalkerTracker = new IntervalUtil(41f,41f);

    public HSICampaignScript(){
        if(Global.getSector().getMemoryWithoutUpdate().contains("$HSIWarStage")){
            state = (HSIGlobalState)(Global.getSector().getMemoryWithoutUpdate().get("$HSIWarStage"));
        }
        //test only
        StalkerTracker.setElapsed(40f);
        //Global.getSector().getCampaignUI().showInteractionDialog(new OpenCustomPanelFromDialog(null), null);
    }

    public boolean isDone() {
        return false;
    }

    public boolean runWhilePaused() {
        return true;
    }

    public void advance(float amount) {
        if (Global.getSector() == null || Global.getSector().getPlayerFleet() == null) {
            return;
        } else {
            sector = Global.getSector();
            
        }
        checkIPPortraits(sector);
        //sector.getMemoryWithoutUpdate().set("$HSIWarStage", state);
        
        if (sector.isPaused())
            return;

        //Stalker
        if(Global.getSector().getFaction("HSI")!=null){
            FactionAPI HSI = Global.getSector().getFaction("HSI");
            if(HSI.getRelToPlayer().isHostile()){
                float mult = -HSI.getRelToPlayer().getRel();
                StalkerTracker.advance(sector.getClock().convertToDays(amount)*mult);
            }
            if(StalkerTracker.intervalElapsed()){
                createStalkerFleet();
            }
        }

        /*elaspsed += sector.getClock().convertToDays(amount);
        switch (state) {
            case WAITING_FOR_START:
                if(elaspsed>=stageLength){
                    state=HSIGlobalState.ASK_FOR_DATA;
                    elaspsed=0f;
                    //Global.getSector()
                }
                break;
            case ASK_FOR_DATA:
                break;
            case BUILD_FACILITY:
                break;
            case END_WAR:
                break;
            case ENGAGE:
                break;
            case LOST_WAR:
                break;
            case NEGOTIATE:
                break;
            case TEST_PATROL:
                break;
            case TOTAL_WAR:
                break;
            case WAR_STAGE_1:
                break;
            case WAR_STAGE_2:
                break;
            case WAR_STAGE_3:
                break;
            default:
                break;

        }*/
    }

    private void createStalkerFleet(){
        Vector2f invStartLoc = //sector.getPlayerFleet().getLocation();
                Global.getSector().getEconomy().getMarket("HSI_SpaceBridge_Market").getPrimaryEntity().getLocation();
        float expectPT = //200f;
                Math.max(40f,Global.getSector().getPlayerFleet().getFleetPoints()*(float)(Math.random()*0.75f+1f));
        FleetParamsV3 invFleetParam = new FleetParamsV3(Global.getSector().getEconomy().getMarket("HSI_SpaceBridge_Market"),Global.getSector().getEconomy().getMarket("HSI_SpaceBridge_Market").getContainingLocation().getLocation(),
                "HSI_Stalker", 1f, FleetTypes.PATROL_LARGE, expectPT, 0,
                0, 0, 0,
                0, 0);
        //invFleetParam.maxNumShips = (int) (Global.getSettings().getMaxShipsInFleet() * 1.5f);
        invFleetParam.withOfficers = true;
        invFleetParam.maxOfficersToAdd = invFleetParam.maxNumShips;
        invFleetParam.averageSMods = 2;
        invFleetParam.officerLevelBonus = Math.min(Global.getSector().getPlayerPerson().getStats().getLevel()/2,Global.getSector().getPlayerFleet().getNumCapitals()/4);

        CampaignFleetAPI invFleet = FleetFactoryV3.createFleet(invFleetParam);
        invFleet.getMemoryWithoutUpdate().set(MemFlags.MEMORY_KEY_NO_SHIP_RECOVERY, true);
        invFleet.setLocation(invStartLoc.x, invStartLoc.y);
        invFleet.setFaction("HSI");

        Global.getSector().getEconomy().getMarket("HSI_SpaceBridge_Market").getContainingLocation().addEntity(invFleet);


        invFleet.addAssignment(FleetAssignment.INTERCEPT, Global.getSector().getPlayerFleet(), 300f,
                "");
        invFleet.getMemoryWithoutUpdate().set(MemFlags.MEMORY_KEY_ALLOW_LONG_PURSUIT, true);

        Global.getLogger(this.getClass()).info("StalkerFleet spawned.");
        Global.getLogger(this.getClass()).info("Fleet Location:"+(invFleet.getLocation().toString())+" "+"Fleet in hyper:"+invFleet.isInHyperspace());
        Global.getLogger(this.getClass()).info("Fleet is empty:"+(invFleet==null||invFleet.isEmpty()));
        Global.getLogger(this.getClass()).info("Known ships:"+Global.getSector().getFaction("HSI_Stalker").getKnownShips().toString());
        Global.getLogger(this.getClass()).info("Primary entity:"+Global.getSector().getEconomy().getMarket("HSI_SpaceBridge_Market").getPrimaryEntity().getName());
    }


    protected void checkIPPortraits(SectorAPI sector) {
        for (String ip : HSIIPManager.PortraitsCheck) {
            PersonAPI person = sector.getImportantPeople().getPerson(ip);
            if (person != null) {
                switch (ip) {
                    case HSIIds.PERSON.THE_COMMISSIONER:
                        float rel = person.getRelToPlayer().getRel();
                        if (rel >= 80) {
                            person.setPortraitSprite("graphics/portraits/IP/HSI_TheCommisioner_Cooperate.png");
                        } else if (rel >= 50) {
                            person.setPortraitSprite("graphics/portraits/IP/HSI_TheCommisioner_Friendly.png");
                        } else if (rel >= 20) {
                            person.setPortraitSprite("graphics/portraits/IP/HSI_TheCommisioner_Normal.png");
                        } else if (rel >= -10) {
                            person.setPortraitSprite("graphics/portraits/IP/HSI_TheCommisioner_Inhostile.png");
                        } else {
                            person.setPortraitSprite("graphics/portraits/IP/HSI_TheCommisioner_Hostile.png");
                        }
                        break;
                    default:
                }
            }
        }
    }
}
