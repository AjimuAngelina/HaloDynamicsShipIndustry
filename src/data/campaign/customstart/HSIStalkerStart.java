package data.campaign.customstart;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.Script;
import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.campaign.rules.MemKeys;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.characters.CharacterCreationData;
import com.fs.starfarer.api.impl.campaign.ids.Factions;
import com.fs.starfarer.api.impl.campaign.rulecmd.FireBest;
import data.scripts.HSIGenerator.HSIIPManager;
import exerelin.campaign.ExerelinSetupData;
import exerelin.campaign.PlayerFactionStore;
import exerelin.campaign.customstart.CustomStart;

import java.util.Map;

public class HSIStalkerStart extends CustomStart {
    @Override
    public void execute(InteractionDialogAPI dialog, Map<String, MemoryAPI> memoryMap) {
        ExerelinSetupData.getInstance().freeStart = true;
        PlayerFactionStore.setPlayerFactionIdNGC("HSI");

        CharacterCreationData data = (CharacterCreationData) memoryMap.get(MemKeys.LOCAL).get("$characterData");

        data.addScript(new Script() {
            @Override
            public void run() {
                Global.getSector().getPlayerFaction().setRelationship("HSI", 0.8f);
            }
        });

        data.addScriptBeforeTimePass(new Script() {
            public void run() {
                //PlayerFactionStore.setPlayerFactionIdNGC(Factions.PLAYER);
                Global.getSector().getMemoryWithoutUpdate().set("$HSISS_Start",true);
                MarketAPI spaceBridge = Global.getSector().getEconomy().getMarket("HSI_SpaceBridge_Market");
                if(spaceBridge!=null){
                    HSIIPManager.createStalkerContact(spaceBridge);
                }
            }
        });

        FireBest.fire(null, dialog, memoryMap, "ExerelinNGCStep3");
    }
}
