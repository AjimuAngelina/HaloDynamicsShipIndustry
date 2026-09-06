package org.ajimu.HaloDynamics.scripts;

import com.fs.starfarer.api.PluginPick;
import com.fs.starfarer.api.campaign.BaseCampaignPlugin;
import com.fs.starfarer.api.campaign.BattleAPI;
import com.fs.starfarer.api.campaign.BattleCreationPlugin;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.CampaignPlugin;
import com.fs.starfarer.api.campaign.InteractionDialogPlugin;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import org.ajimu.HaloDynamics.campaign.HSIStellaArena.HSISAAdvBCP;
import org.ajimu.HaloDynamics.campaign.HSITTMission.HSITTMissionCombatCreator;
import org.ajimu.HaloDynamics.econ.HSIGF.HSIGuardFleetInteractionDialog;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Selects HSI-specific campaign interaction and battle plugins.
 */
public class HSICampaignPlugin extends BaseCampaignPlugin
{
    /**
     * Returns this campaign plugin's persistent id.
     *
     * @return plugin id
     */
    @Override
    public String getId()
    {
        return "HSICampaignPlugin";
    }

    /**
     * Preserves existing special battles and installs the wave admiral for a marked enemy fleet.
     *
     * @param opponent current campaign opponent
     * @return selected battle creator, or null for vanilla handling
     */
    @Override
    public PluginPick<BattleCreationPlugin> pickBattleCreationPlugin(SectorEntityToken opponent)
    {
        if (opponent == null)
        {
            return null;
        }

        String opponentName = opponent.getName();
        if (opponentName != null && opponentName.startsWith("HSISA-A-"))
        {
            return new PluginPick<>(new HSISAAdvBCP(), CampaignPlugin.PickPriority.MOD_SPECIFIC);
        }
        if (opponent.getMemoryWithoutUpdate().contains("$HSI_TTMISSION"))
        {
            return new PluginPick<>(new HSITTMissionCombatCreator(), CampaignPlugin.PickPriority.MOD_SPECIFIC);
        }

        CampaignFleetAPI markedFleet = findWaveAdmiralFleet(opponent);
        if (markedFleet == null)
        {
            return null;
        }

        String profileId = markedFleet.getMemoryWithoutUpdate().getString(HSIWaveAdmiralProfile.MEMORY_KEY);
        FleetMemberAPI flagship = markedFleet.getFlagship();
        String flagshipId = flagship == null ? null : flagship.getId();
        Set<String> memberIds = new HashSet<>();
        for (FleetMemberAPI member : markedFleet.getFleetData().getMembersListCopy())
        {
            memberIds.add(member.getId());
        }

        HSIWaveBattleCreationPlugin plugin = new HSIWaveBattleCreationPlugin(
                profileId,
                flagshipId,
                memberIds);
        return new PluginPick<>(plugin, CampaignPlugin.PickPriority.MOD_SPECIFIC);
    }

    /**
     * Finds a profile-marked fleet on the opponent's current battle side.
     *
     * @param opponent campaign interaction opponent
     * @return marked fleet, or null when this battle should retain vanilla deployment
     */
    private CampaignFleetAPI findWaveAdmiralFleet(SectorEntityToken opponent)
    {
        if (!(opponent instanceof CampaignFleetAPI))
        {
            return null;
        }

        CampaignFleetAPI opponentFleet = (CampaignFleetAPI) opponent;
        List<CampaignFleetAPI> candidates = new ArrayList<>();
        BattleAPI battle = opponentFleet.getBattle();
        if (battle != null)
        {
            List<CampaignFleetAPI> side = battle.getSideFor(opponentFleet);
            if (side != null)
            {
                candidates.addAll(side);
            }
        }
        if (candidates.isEmpty())
        {
            candidates.add(opponentFleet);
        }

        for (CampaignFleetAPI fleet : candidates)
        {
            if (fleet == null
                    || !fleet.getMemoryWithoutUpdate().contains(HSIWaveAdmiralProfile.MEMORY_KEY))
            {
                continue;
            }
            String profileId = fleet.getMemoryWithoutUpdate().getString(HSIWaveAdmiralProfile.MEMORY_KEY);
            if (HSIWaveAdmiralProfile.get(profileId) != null)
            {
                return fleet;
            }
        }
        return null;
    }

    /**
     * Selects the existing HSI guard-fleet interaction.
     *
     * @param interactionTarget current interaction target
     * @return selected dialog plugin, or null
     */
    @Override
    public PluginPick<InteractionDialogPlugin> pickInteractionDialogPlugin(SectorEntityToken interactionTarget)
    {
        if (interactionTarget instanceof CampaignFleetAPI
                && interactionTarget.getMemoryWithoutUpdate().contains("$HSI_GuardFleet"))
        {
            return new PluginPick<>(new HSIGuardFleetInteractionDialog(), PickPriority.MOD_SPECIFIC);
        }
        return null;
    }
}
