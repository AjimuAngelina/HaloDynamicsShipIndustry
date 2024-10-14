package com.fs.starfarer.api.impl.campaign.rulecmd;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.campaign.FleetEncounterContextPlugin.DataForEncounterSide;
import com.fs.starfarer.api.campaign.FleetEncounterContextPlugin.FleetMemberData;
import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.campaign.InteractionDialogPlugin;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.TextPanelAPI;
import com.fs.starfarer.api.campaign.listeners.ListenerUtil;
import com.fs.starfarer.api.campaign.rules.MemKeys;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.combat.BattleCreationContext;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.FleetEncounterContext;
import com.fs.starfarer.api.impl.campaign.FleetInteractionDialogPluginImpl;
import com.fs.starfarer.api.impl.campaign.fleets.DefaultFleetInflater;
import com.fs.starfarer.api.impl.campaign.fleets.DefaultFleetInflaterParams;
import com.fs.starfarer.api.impl.campaign.fleets.FleetFactoryV3;
import com.fs.starfarer.api.impl.campaign.fleets.FleetParamsV3;
import com.fs.starfarer.api.impl.campaign.ids.FleetTypes;
import com.fs.starfarer.api.impl.campaign.ids.MemFlags;
import com.fs.starfarer.api.impl.campaign.ids.Stats;
import com.fs.starfarer.api.impl.campaign.ids.Tags;
import com.fs.starfarer.api.impl.campaign.rulecmd.salvage.SalvageGenFromSeed.SDMParams;
import com.fs.starfarer.api.util.Misc;
import com.fs.starfarer.api.util.Misc.Token;
import com.fs.starfarer.api.util.WeightedRandomPicker;

public class HSISABattle extends BaseCommandPlugin {
    public boolean execute(String ruleId, InteractionDialogAPI dialog, List<Token> params,
            Map<String, MemoryAPI> memoryMap) {
        if (dialog == null)
            return true;
        final SectorEntityToken entity = dialog.getInteractionTarget();
        final MemoryAPI memory = memoryMap.get(MemKeys.LOCAL);
        final Map<String, MemoryAPI> memoryM = memoryMap;
        final CampaignFleetAPI player = Global.getSector().getPlayerFleet();
        SDMParams p = new SDMParams();
        p.entity = entity;
        WeightedRandomPicker<String> factionPicker = new WeightedRandomPicker<>();
        for (FactionAPI faction : Global.getSector().getAllFactions()) {
            // if(faction.isNeutralFaction()) continue;
            if (faction.isShowInIntelTab()) {
                factionPicker.add(faction.getId());
            }
        }
        String factionId = factionPicker.pickAndRemove();
        int level = Global.getSector().getMemoryWithoutUpdate().getInt("$HSISALevel");
        float combat = (0.1f + 0.05f * level) * 0.5f * Global.getSettings().getBattleSize();
        if (level % 10 == 0) {
            combat *= 1.5f;
        }
        if (level % 20 == 0) {
            combat *= 1.5f;
        }
        if (level <= 5) {
            combat *= 1f;
        }
        FleetParamsV3 fp = new FleetParamsV3(
                null,
                entity.getLocation(),
                factionId,
                null,
                FleetTypes.PATROL_SMALL,
                combat, // combatPts
                0, // freighterPts
                0, // tankerPts
                0f, // transportPts
                0f, // linerPts
                0f, // utilityPts
                level / 3f // qualityMod
        );
        fp.averageSMods = (int) (level / 10);
        fp.maxOfficersToAdd = (int) (level / 3) + 1;
        fp.officerLevelBonus = (int) (level / 10) - 2;
        fp.maxNumShips = (int) (15 + level/2);
        CampaignFleetAPI Bdefenders = FleetFactoryV3.createFleet(fp); // 创建一个舰队
        while (Bdefenders.isEmpty()) {
            factionId = factionPicker.pickAndRemove();
            combat = (0.1f + 0.05f * level) * 0.5f * Global.getSettings().getBattleSize();
            if (level % 10 == 0) {
                combat *= 1.5f;
            }
            if (level % 20 == 0) {
                combat *= 1.5f;
            }
            if (level <= 5) {
                combat *= 1f;
            }
            fp = new FleetParamsV3(
                    null,
                    entity.getLocation(),
                    factionId,
                    null,
                    FleetTypes.PATROL_SMALL,
                    combat, // combatPts
                    0, // freighterPts
                    0, // tankerPts
                    0f, // transportPts
                    0f, // linerPts
                    0f, // utilityPts
                    level / 3f // qualityMod
            );
            fp.averageSMods = (int) (level / 10);
            fp.maxOfficersToAdd = (int) (level / 3) + 1;
            fp.officerLevelBonus = (int) (level / 10) - 2;
            fp.maxNumShips = (int) (15 + level);
            Bdefenders = FleetFactoryV3.createFleet(fp);
        }
        final CampaignFleetAPI defenders = Bdefenders;
        FleetFactoryV3.addCommanderAndOfficers(defenders, fp, new Random());
        defenders.getMemoryWithoutUpdate().set(MemFlags.MEMORY_KEY_NO_SHIP_RECOVERY, true);
        defenders.setName("T-" + level); // 切换名字
        defenders.setNoFactionInName(false); // 不显示势力
        if (defenders.getInflater() instanceof DefaultFleetInflater) { // 不知道干啥 但是原版舰队有
            DefaultFleetInflater dfi = (DefaultFleetInflater) defenders.getInflater();
            ((DefaultFleetInflaterParams) dfi.getParams()).allWeapons = true; //
        }
        for (FleetMemberAPI member : defenders.getFleetData().getMembersListCopy()) { // 遍历舰队成员
            ShipVariantAPI copy = member.getVariant().clone(); // 获取装配的复制寄存到copy
            member.setVariant(copy, false, false); // 设置装配（不更新的）
            copy.addTag(Tags.SHIP_LIMITED_TOOLTIP); // 将装配的复制添加tag：SHIP_LIMITED_TOOLTIP//不知道干啥 但是原版舰队有
        }
        for (FleetMemberAPI member : Global.getSector().getPlayerFleet().getMembersWithFightersCopy()) {
            member.getStats().getCrewLossMult().modifyMult("HSISA", 0f);
            member.getStats().getDynamic().getMod(
                    Stats.DMOD_AVOID_PROB_MOD).modifyFlat("HSISA", 10000f);
        }
        dialog.setInteractionTarget(defenders);

        final FleetInteractionDialogPluginImpl.FIDConfig config = new FleetInteractionDialogPluginImpl.FIDConfig(); // 获取一个原生的防卫舰队config
        config.firstTimeEngageOptionText = "NO VOICE"; // 开始定义一些tag用作后来的逻辑，虽然我这里一个都没有用到
        config.afterFirstTimeEngageOptionText = null;
        config.leaveAlwaysAvailable = true;
        config.showCommLinkOption = false;
        config.showEngageText = true;
        config.showFleetAttitude = false;
        config.showTransponderStatus = false;
        config.showWarningDialogWhenNotHostile = false;
        config.alwaysAttackVsAttack = true;
        config.impactsAllyReputation = false;
        config.impactsEnemyReputation = false;
        config.pullInAllies = false;
        config.pullInEnemies = false;
        config.pullInStations = false;
        config.lootCredits = false;
        config.straightToEngage = false;
        config.dismissOnLeave = false;
        config.printXPToDialog = true;
        config.withSalvage = false;
        config.impactsEnemyReputation = false;
        config.impactsAllyReputation = false;
        final HSISAFID plugin = new HSISAFID(config);
        final InteractionDialogPlugin originalPlugin = dialog.getPlugin(); // 不知道干啥但是原版有
        final int crewSize = player.getCargo().getCrew();
        final int marineSize = player.getCargo().getMarines();
        config.delegate = new FleetInteractionDialogPluginImpl.BaseFIDDelegate() {
            public void notifyLeave(InteractionDialogAPI dialog) { // 设置战斗结束的互动
                defenders.getMemoryWithoutUpdate().clear();
                defenders.clearAssignments();
                defenders.deflate();
                if (player.getCargo().getCrew() < crewSize) {
                    player.getCargo().addCrew(crewSize - player.getCargo().getCrew());
                }
                if (player.getCargo().getMarines() < marineSize) {
                    player.getCargo().addMarines(marineSize - player.getCargo().getMarines());
                }
                // dialog.setPlugin(originalPlugin);
                if (plugin.getContext() instanceof HSISAFEContext) {
                    HSISAFEContext context = (HSISAFEContext) plugin.getContext(); // 取战斗结果
                    if (context.didPlayerWinEncounterOutright()) {
                        memory.unset("$hasDefenders");
                        memory.unset("$defenderFleet");
                        memory.set("$defenderFleetDefeated", true);
                        DataForEncounterSide data = context.getDataFor(Global.getSector().getPlayerFleet());
                        List<FleetMemberData> loss = data.getOwnCasualties();
                        List<FleetMemberAPI> lossM = new ArrayList<>();
                        for (FleetMemberData m : loss) {
                            // if (m.getMember().getStatus().getNumStatuses() <= 1) {
                            lossM.add(m.getMember());
                            // }
                        }
                        HSISAFEContext.recoverShips(lossM, context, player, defenders);
                        ListenerUtil.reportShipsRecovered(lossM, dialog);
                        for (FleetMemberAPI member : player
                                .getMembersWithFightersCopy()) {
                            member.getStatus().repairFully();
                            member.getStats().getCrewLossMult().unmodify("HSISA");
                            member.getStats().getDynamic().getMod(
                                    Stats.DMOD_AVOID_PROB_MOD).unmodify("HSISA");
                        }

                        int level = Global.getSector().getMemoryWithoutUpdate().getInt("$HSISALevel");
                        Global.getSector().getMemoryWithoutUpdate().set("$HSISALevel", level + 1);

                        dialog.setPlugin(originalPlugin);
                        dialog.setInteractionTarget(entity);
                        originalPlugin.init(dialog);
                        FireAll.fire(null, dialog, memoryM, "HSISAOptions");
                        int cr = 800;
                        if (level % 5 == 0) {
                            cr = 1600;
                            Global.getSector().getPlayerFleet().getCargo().getCredits().add(level * 5000);
                            AddRemoveCommodity.addCreditsGainText(level * 5000, dialog.getTextPanel());
                        }
                        int sa_cr = Global.getSector().getMemoryWithoutUpdate().getInt("$HSISACredits");
                        Global.getSector().getMemoryWithoutUpdate().set("$HSISACredits",
                                sa_cr + cr);
                        TextPanelAPI text = dialog.getTextPanel();
                        text.setFontSmallInsignia();
                        String str = Misc.getWithDGS(cr) + "pt";
                        text.addParagraph("+ " + str + "", Misc.getNegativeHighlightColor());
                        text.highlightInLastPara(Misc.getHighlightColor(), str);
                        text.setFontInsignia();
                    } else {
                        memory.unset("$hasDefenders");
                        memory.unset("$defenderFleet");
                        memory.set("$defenderFleetDefeated", true);
                        DataForEncounterSide data = context.getDataFor(Global.getSector().getPlayerFleet());
                        List<FleetMemberData> loss = data.getOwnCasualties();
                        for (FleetMemberData m : loss) {
                            if (m.getMember().getStatus().getNumStatuses() <= 1) {
                                m.getMember().getStatus().repairDisabledABit();
                            }
                        }
                        for (FleetMemberAPI member : Global.getSector().getPlayerFleet()
                                .getMembersWithFightersCopy()) {
                            member.getStatus().repairFully();
                            member.getStats().getCrewLossMult().unmodify("HSISA");
                            member.getStats().getDynamic().getMod(
                                    Stats.DMOD_AVOID_PROB_MOD).unmodify("HSISA");
                        }
                        dialog.setPlugin(originalPlugin);
                        dialog.setInteractionTarget(entity);
                        originalPlugin.init(dialog);
                        FireAll.fire(null, dialog, memoryM, "HSISAOptions");
                    }

                }
                // plugin.optionSelected("", OptionId.ENGAGE);
            }

            public void battleContextCreated(InteractionDialogAPI dialog, BattleCreationContext bcc) { // 下面都不知道什么用，但是得要有
                bcc.aiRetreatAllowed = false;
                bcc.enemyDeployAll = true;
                // bcc.objectivesAllowed = true;
            }

            public void postPlayerSalvageGeneration(InteractionDialogAPI dialog,
                    FleetEncounterContext context, CargoAPI salvage) {
            }
        };
        dialog.setPlugin(plugin); // 特别是这两句，否则会一直显示玩家舰队炸完了的互动。
        plugin.init(dialog);
        plugin.setPlayerFleet(player);
        CampaignFleetAPI playerFleet = Global.getSector().getPlayerFleet();
        if (playerFleet != null) {
            playerFleet.getFleetData().ensureHasFlagship();
        }
        plugin.showFleetInfo();
        // Global.getLogger(this.getClass()).info((HSISAFEContext)(plugin.getContext())==null);
        // dialog.getOptionPanel().addOption("Leave.", OptionId.LEAVE);
        return true;
    }
}
