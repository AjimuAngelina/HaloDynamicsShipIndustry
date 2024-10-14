package data.campaign;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.BattleAPI;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.campaign.FleetEncounterContextPlugin;
import com.fs.starfarer.api.campaign.ai.CampaignFleetAIAPI;
import com.fs.starfarer.api.campaign.ai.CampaignFleetAIAPI.PursuitOption;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.fleet.FleetGoal;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.DevMenuOptions;
import com.fs.starfarer.api.impl.campaign.FleetInteractionDialogPluginImpl;
import com.fs.starfarer.api.impl.campaign.FleetInteractionDialogPluginImpl.OptionId;
import com.fs.starfarer.api.impl.campaign.ids.Sounds;
import com.fs.starfarer.api.impl.campaign.rulecmd.SetStoryOption;
import com.fs.starfarer.api.util.Misc;

import java.util.Iterator;
import java.util.List;

public class HSIForceCombat extends FleetInteractionDialogPluginImpl {
    protected boolean shownTooLargeToRetreatMessage;

    public HSIForceCombat() {
        this((FleetInteractionDialogPluginImpl.FIDConfig) null);
    }

    public HSIForceCombat(FleetInteractionDialogPluginImpl.FIDConfig params) {
        super(params);
        this.shownTooLargeToRetreatMessage = true;

    }
    protected void updatePreCombat() {                                                                     
        this.options.clearOptions();                                                                        
        this.options.addOption("进入这场不明所以的战斗", OptionId.CONTINUE_INTO_BATTLE, null);               
    }


    protected void updateEngagementChoice(boolean withText) {
        this.options.addOption("你决定从这种莫名其妙中抽身", OptionId.CLEAN_DISENGAGE, null);
        //goToEncounterEndPath();               
    }

}



