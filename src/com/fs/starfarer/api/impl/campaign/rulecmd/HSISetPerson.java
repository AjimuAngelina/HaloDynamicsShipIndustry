package com.fs.starfarer.api.impl.campaign.rulecmd;

import java.util.List;
import java.util.Map;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.campaign.RuleBasedDialog;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.util.Misc.Token;

import data.kit.HSIIds;

public class HSISetPerson extends BaseCommandPlugin {
    public boolean execute(String ruleId, InteractionDialogAPI dialog, List<Token> params,
            Map<String, MemoryAPI> memoryMap) {
        String command = params.get(0).getString(memoryMap);
        switch (command) {
            case "TheCommissioner":
                PersonAPI commissioner = Global.getSector().getImportantPeople()
                        .getPerson(HSIIds.PERSON.THE_COMMISSIONER);
                if (commissioner != null) {
                    dialog.getInteractionTarget().setActivePerson(commissioner);
                    if (dialog.getPlugin() instanceof RuleBasedDialog) {
                        ((RuleBasedDialog) dialog.getPlugin()).notifyActivePersonChanged();
                    }
                }
                break;
            case "Knight":
                PersonAPI Knight = Global.getSector().getImportantPeople()
                        .getPerson(HSIIds.PERSON.THE_KNIGHT);
                if (Knight != null) {
                    dialog.getInteractionTarget().setActivePerson(Knight);
                    if (dialog.getPlugin() instanceof RuleBasedDialog) {
                        ((RuleBasedDialog) dialog.getPlugin()).notifyActivePersonChanged();
                    }
                }
                break;
            default:
                break;
        }
        return false;
    }
}
