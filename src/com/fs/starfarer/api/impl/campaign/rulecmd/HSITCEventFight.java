package com.fs.starfarer.api.impl.campaign.rulecmd;

import java.util.List;
import java.util.Map;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.campaign.InteractionDialogPlugin;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.rules.MemKeys;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.characters.FullName;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.combat.BattleCreationContext;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.FleetEncounterContext;
import com.fs.starfarer.api.impl.campaign.FleetInteractionDialogPluginImpl;
import com.fs.starfarer.api.impl.campaign.fleets.DefaultFleetInflater;
import com.fs.starfarer.api.impl.campaign.fleets.DefaultFleetInflaterParams;
import com.fs.starfarer.api.impl.campaign.fleets.FleetFactoryV3;
import com.fs.starfarer.api.impl.campaign.ids.FleetTypes;
import com.fs.starfarer.api.impl.campaign.ids.MemFlags;
import com.fs.starfarer.api.impl.campaign.ids.Personalities;
import com.fs.starfarer.api.impl.campaign.ids.Tags;
import com.fs.starfarer.api.impl.campaign.rulecmd.salvage.SalvageGenFromSeed.SDMParams;
import com.fs.starfarer.api.util.Misc.Token;

import data.campaign.HSICommissionerBarEvent0;
import data.campaign.HSIForceCombat;
import data.kit.HSIIds;

public class HSITCEventFight extends BaseCommandPlugin{
    public boolean execute(String ruleId, InteractionDialogAPI dialog, List<Token> params,
            Map<String, MemoryAPI> memoryMap) {
        String command = params.get(0).getString(memoryMap);
        switch (command) {
            case "TC0":
                    Global.getLogger(this.getClass()).info("Battle hard");
                    final SectorEntityToken entity = dialog.getInteractionTarget();
                    final MemoryAPI memory = memoryMap.get(MemKeys.LOCAL);
                    SDMParams p = new SDMParams();
                    p.entity = entity;
                    final Map<String, MemoryAPI> memCopy = memoryMap;
                    final CampaignFleetAPI defenders = FleetFactoryV3.createEmptyFleet("HSI",
                            FleetTypes.PATROL_SMALL, null); // 创建一个舰队
                    if (!defenders.isEmpty()) {
                        defenders.clearAbilities();
                        defenders.getFleetData().sort();
                    }
                    defenders.getFleetData().clear(); // 清除舰队
                    defenders.getFleetData().addFleetMember("HSI_Weaver_Strike");
                    defenders.getFleetData().addFleetMember("HSI_Weaver_Strike");
                    defenders.getFleetData().addFleetMember("HSI_Weaver_Strike");
                    defenders.getFleetData().addFleetMember("HSI_Weaver_Strike");
                    defenders.getMemoryWithoutUpdate().set(MemFlags.MEMORY_KEY_NO_SHIP_RECOVERY, true);
                    defenders.setName("猎物"); // 切换名字
                    defenders.setNoFactionInName(true); // 不显示势力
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
                        member.getRepairTracker().setMothballed(true);
                    }
                    final FleetMemberAPI extra1 = Global.getSector().getPlayerFleet().getFleetData()
                            .addFleetMember("HSI_T_01_68_Elite");
                    Global.getLogger(this.getClass()).info("AddShip");
                    PersonAPI ps1 = Global.getFactory().createPerson();
                    ps1.setGender(FullName.Gender.FEMALE);
                    ps1.getName().setFirst("??");
                    ps1.getName().setLast(" ");
                    ps1.setPersonality(Personalities.AGGRESSIVE);
                    ps1.setId("Tamamo");
                    ps1.getStats().setLevel(8);
                    ps1.getStats().setSkillLevel("helmsmanship", 2);
                    ps1.getStats().setSkillLevel("combat_endurance", 2);
                    ps1.getStats().setSkillLevel("target_analysis", 2);
                    ps1.getStats().setSkillLevel("systems_expertise", 2);
                    ps1.setPortraitSprite("graphics/portraits/IP/HSI_TheCommisioner_Hostile.png"); // 定义person
                    ShipVariantAPI copy1 = extra1.getVariant().clone(); // 获取装配的复制寄存到copy
                    extra1.setVariant(copy1, false, false); // 设置装配（不更新的）
                    extra1.setCaptain(ps1);
                    extra1.getRepairTracker().setCR(1f); // 为所有成员回满cr
                    extra1.getStats().getHullDamageTakenMult().modifyMult("HSI_TC_EVENT_USE",0.25f);

                    dialog.setInteractionTarget(defenders);

                    final FleetInteractionDialogPluginImpl.FIDConfig config = new FleetInteractionDialogPluginImpl.FIDConfig(); // 获取一个原生的防卫舰队config
                    config.firstTimeEngageOptionText = "VOICE ONLY"; // 开始定义一些tag用作后来的逻辑，虽然我这里一个都没有用到
                    config.afterFirstTimeEngageOptionText = null;
                    config.leaveAlwaysAvailable = false;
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
                    config.straightToEngage = true;
                    config.dismissOnLeave = false;
                    config.printXPToDialog = true;
                    config.withSalvage = false;
                    final HSIForceCombat plugin = new HSIForceCombat(config); // 实例化一个插件
                    final InteractionDialogPlugin originalPlugin = dialog.getPlugin(); // 不知道干啥但是原版有
                    //final HSICommissionerBarEvent0 event = this;
                    config.delegate = new FleetInteractionDialogPluginImpl.BaseFIDDelegate() {
                        public void notifyLeave(InteractionDialogAPI dialog) { // 设置战斗结束的互动
                            defenders.getMemoryWithoutUpdate().clear();
                            defenders.clearAssignments();
                            defenders.deflate();
                            // dialog.setPlugin(originalPlugin);
                            if (plugin.getContext() instanceof FleetEncounterContext) {
                                FleetEncounterContext context = (FleetEncounterContext) plugin.getContext(); // 取战斗结果
                                if (context.didPlayerWinEncounterOutright()) {
                                    memory.unset("$hasDefenders");
                                    memory.unset("$defenderFleet");
                                    memory.set("$defenderFleetDefeated", true);
                                    // Global.getLogger(this.getClass()).info("End Win");
                                    // event.optionSelected("", OptionId.FINISH_BATTLE);
                                    Global.getSector().getPlayerFleet().getFleetData().removeFleetMember(extra1);
                                    //Global.getSector().getPlayerFleet().getFleetData().removeFleetMember(extra2);
                                    for (FleetMemberAPI member : Global.getSector().getPlayerFleet()
                                            .getMembersWithFightersCopy()) {
                                        member.getRepairTracker().setMothballed(false);
                                        member.getRepairTracker().setCR(1f);
                                    }
                                    // battle_occured = true;
                                    // event.optionSelected("", OptionId.END);
                                    // FireBest.fire(null, dialog, memoryMap, "BeatDefendersContinue"); //
                                    // dialog.dismiss();
                                    // 从rules触发"BeatDefendersContinue"
                                    // optionSelected("", FleetInteractionDialogPluginImpl.OptionId.LEAVE);
                                    dialog.setPlugin(originalPlugin);
                                    dialog.setInteractionTarget(entity);
                                    
                                    // originalPlugin.init(dialog);
                                    //event.optionSelected("", OptionId.FINISH_BATTLE);
                                } else {
                                    memory.unset("$hasDefenders");
                                    memory.unset("$defenderFleet");
                                    memory.set("$defenderFleetDefeated", true);
                                    // Global.getLogger(this.getClass()).info("End defeat");
                                    Global.getSector().getPlayerFleet().getFleetData().removeFleetMember(extra1);
                                    //Global.getSector().getPlayerFleet().getFleetData().removeFleetMember(extra2);
                                    for (FleetMemberAPI member : Global.getSector().getPlayerFleet()
                                            .getMembersWithFightersCopy()) {
                                        member.getRepairTracker().setMothballed(false);
                                        member.getRepairTracker().setCR(1f);
                                    }
                                    dialog.setPlugin(originalPlugin);
                                    dialog.setInteractionTarget(entity);
                                }
                                MemoryAPI m = getEntityMemory(memCopy);
                                memory.set("$option", "HSI_TC0_End");
                                FireBest.fire(null, dialog, memCopy, "DialogOptionSelected");
                            }
                        }

                        public void battleContextCreated(InteractionDialogAPI dialog, BattleCreationContext bcc) { // 下面都不知道什么用，但是得要有
                            bcc.aiRetreatAllowed = false;
                            bcc.enemyDeployAll = true;
                        }

                        public void postPlayerSalvageGeneration(InteractionDialogAPI dialog,
                                FleetEncounterContext context, CargoAPI salvage) {
                        }
                    };
                    dialog.setPlugin(plugin); // 特别是这两句，否则会一直显示玩家舰队炸完了的互动。
                    plugin.init(dialog);
                    //battle_occured = true;
                break;
            default:
                break;
        }
        return false;
    }
}
