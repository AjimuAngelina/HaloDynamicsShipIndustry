package data.scripts;

import data.ai.HSIAutoFirePlugins.HSIThreatAnalysisPDAI;
import org.dark.shaders.light.LightData;
import org.dark.shaders.util.ShaderLib;
import org.dark.shaders.util.TextureData;

import com.fs.starfarer.api.BaseModPlugin;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.PluginPick;
import com.fs.starfarer.api.campaign.CampaignPlugin;
import com.fs.starfarer.api.combat.AutofireAIPlugin;
import com.fs.starfarer.api.combat.MissileAIPlugin;
import com.fs.starfarer.api.combat.MissileAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.impl.campaign.shared.SharedData;

import data.ai.HSICrossWindAI;
import data.ai.HSILAAMAI;
import data.ai.HSIPOSAI;
import data.ai.HWIAdvancedPDAI;
import data.ai.HWIThreatAnalysisPDAI;
import data.ai.HSIMissileAI.HSIBaseMissileAI;
import data.campaign.HPSID.HSIHPSIDLevelIntel;
import data.scripts.HSIGenerator.HSIGen;
import data.scripts.HSIGenerator.HSIIPManager;
import data.scripts.HSIGenerator.HSIMonthListener;

public class HSIModPlugin extends BaseModPlugin {
  public static final String Wingman_ID = "HWI_Wingman";

  // shipAI plugin pick
  /*
   * @Override
   * public PluginPick<ShipAIPlugin> pickShipAI(FleetMemberAPI member, ShipAPI
   * ship) {
   * return null;
   * }
   */

  @Override
  public PluginPick<MissileAIPlugin> pickMissileAI(MissileAPI missile, ShipAPI launchingShip) {
    switch (missile.getProjectileSpecId()) {
      case "HSI_ButterFly":
        return new PluginPick<MissileAIPlugin>(new HSILAAMAI(launchingShip, missile),
            CampaignPlugin.PickPriority.MOD_SPECIFIC);
      /*
       * case "HWI_FirstMantitude":
       * return new PluginPick<MissileAIPlugin>(new HSILAAMAI(launchingShip, missile),
       * CampaignPlugin.PickPriority.MOD_SPECIFIC);
       */
      case "HWI_POS_Shot2":
        return new PluginPick<MissileAIPlugin>(new HSIPOSAI(missile, launchingShip),
            CampaignPlugin.PickPriority.MOD_SPECIFIC);

      case "HWI_MGSystem_M":
        return new PluginPick<MissileAIPlugin>(
            new HSIBaseMissileAI(launchingShip.getWeaponGroupFor(missile.getWeapon())
                .getAutofirePlugin(missile.getWeapon()).getTargetMissile(), missile),
            CampaignPlugin.PickPriority.MOD_SPECIFIC);

      //case "HWI_POS_Shot2":
        //return new PluginPick<MissileAIPlugin>(
            //new HSIBaseMissileAI(launchingShip.getShipTarget(), missile),
            //CampaignPlugin.PickPriority.MOD_SPECIFIC);
    }
    return null;
  }

  // weaponAI plugin pick
  @Override
  public PluginPick<AutofireAIPlugin> pickWeaponAutofireAI(WeaponAPI weapon) {
    /*
     * if (weapon.getId().equals(Wingman_ID)) {
     * return new PluginPick<AutofireAIPlugin>(new HWIAntiProjectileAI(weapon),
     * CampaignPlugin.PickPriority.MOD_SPECIFIC);
     * }
     */
    switch (weapon.getId()) {
      //case "HWI_Duality":
        //return new PluginPick<AutofireAIPlugin>(new HSIThreatAnalysisPDAI(weapon),
           // CampaignPlugin.PickPriority.MOD_SPECIFIC);
      case "HWI_Wingman":
        return new PluginPick<AutofireAIPlugin>(new HWIAdvancedPDAI(weapon), CampaignPlugin.PickPriority.MOD_SPECIFIC);
      case "HWI_Crosswind":
        return new PluginPick<AutofireAIPlugin>(new HSICrossWindAI(weapon), CampaignPlugin.PickPriority.MOD_SPECIFIC);
      default:
        break;
    }
    return null;
  }

  // create a sector
  @Override
  public void onNewGame() {
    new HSIGen().generate(Global.getSector());
    SharedData.getData().getPersonBountyEventData().addParticipatingFaction("HSI");
  }

  @Override
  public void onNewGameAfterEconomyLoad() {
    HSIIPManager.createCommisioner(Global.getSector());
    HSIIPManager.createKnight(Global.getSector());
    if (!Global.getSector().hasScript(HSICampaignScript.class)) {
      Global.getSector().addScript(new HSICampaignScript());
    }
    if (Global.getSector().getEconomy().getMarket("HSI_Wanderer_Station_Market") != null) {
      HSIIPManager.createHPSIDOperator(Global.getSector().getEconomy().getMarket("HSI_Wanderer_Station_Market"));
    }
  }

  public void onGameLoad(boolean newGame) {
    addBarEvents();
    if (!Global.getSector().hasScript(HSICampaignScript.class)) {
      Global.getSector().addScript(new HSICampaignScript());
    }
    if (!Global.getSector().getListenerManager().hasListenerOfClass(HSIMonthListener.class)) {
      Global.getSector().getListenerManager().addListener(new HSIMonthListener());
    }
    if (Global.getSector().getEconomy().getMarket("HSI_SpaceBridge_Market") == null) {
      onNewGame();
      onNewGameAfterEconomyLoad();
    }
    HSIHPSIDLevelIntel.getInstance();
  }

  protected void addBarEvents() {
    // BarEventManager bar = BarEventManager.getInstance();
    /*
     * if (!bar.hasEventCreator(HSICommissionerBarEvent0Creator.class)) {
     * bar.addEventCreator(new HSICommissionerBarEvent0Creator());
     * }
     */
    /*
     * if (!bar.hasEventCreator(HSICommissionerBarEvent1Creator.class)) {
     * bar.addEventCreator(new HSICommissionerBarEvent1Creator());
     * }
     */
  }

  public void onApplicationLoad() throws Exception {
    boolean hasGraphicsLib = Global.getSettings().getModManager().isModEnabled("shaderLib");
    if (hasGraphicsLib) {
      ShaderLib.init();
      LightData.readLightDataCSV("data/config/HSI_light_data.csv");
      TextureData.readTextureDataCSV("data/config/HSI_texture_data.csv");
    }
  }

  @Override
  public void onNewGameAfterTimePass() {
    if(Global.getSector().getEconomy().getMarket("chicomoztoc")!=null){
      Global.getSector().getEconomy().getMarket("chicomoztoc").addIndustry("HSI_Support");
    }
  }
}
