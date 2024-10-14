package data.character.scripts;

import com.fs.starfarer.api.characters.MutableCharacterStatsAPI;
import com.fs.starfarer.api.characters.ShipSkillEffect;
import com.fs.starfarer.api.characters.SkillSpecAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.impl.campaign.skills.BaseSkillEffectDescription;
import com.fs.starfarer.api.ui.TooltipMakerAPI;

import data.kit.HSII18nUtil;

public class HSIKnightSkill {
	public static final float DAMAGE_SP = 5f;
	public static final float DAMAGE = 2.5f;
	public static final float DAMAGE_REDUCE_SP = 5f;
	public static final float DAMAGE_REDUCE = 2.5f;
	public static final float AFTER_PLAYER_LOSS_SP = 10f;
	public static final float AFTER_PLAYER_LOSS = 20f;

	public static class Level1 extends BaseSkillEffectDescription implements ShipSkillEffect {

		public void apply(MutableShipStatsAPI stats, HullSize hullSize, String id, float level) {
			if (stats.getEntity() != null && stats.getEntity() instanceof ShipAPI) {
				ShipAPI ship = (ShipAPI) stats.getEntity();
				if (!ship.hasListenerOfClass(HSIKnightSkillScript.class)) {
					ship.addListener(new HSIKnightSkillScript(ship,false));
				}
			}
		}

		public void unapply(MutableShipStatsAPI stats, HullSize hullSize, String id) {
			if (stats.getEntity() instanceof ShipAPI) {
				((ShipAPI) stats.getEntity()).getListenerManager().removeListenerOfClass(HSIKnightSkillScript.class);
			}
		}

		public String getEffectDescription(float level) {
			return null;
		}

		public void createCustomDescription(MutableCharacterStatsAPI stats, SkillSpecAPI skill,
				TooltipMakerAPI info, float width) {
			init(stats, skill);

			info.addPara(HSII18nUtil.getCampaignString("HSIKnight_SkillDesc0"), 0f, hc, hc,""+DAMAGE+"%",""+DAMAGE_REDUCE+"%");
			info.addPara(HSII18nUtil.getCampaignString("HSIKnight_SkillDesc1"), 0f, hc, hc,""+AFTER_PLAYER_LOSS+"%");
			info.addPara(HSII18nUtil.getCampaignString("HSIKnight_SkillDesc2"), 0f, hc, hc,"100%");
		}

		public ScopeDescription getScopeDescription() {
			return ScopeDescription.PILOTED_SHIP;
		}
	}

	public static class Level2 extends BaseSkillEffectDescription implements ShipSkillEffect {

		public void apply(MutableShipStatsAPI stats, HullSize hullSize, String id, float level) {
			if (stats.getEntity() != null && stats.getEntity() instanceof ShipAPI) {
				ShipAPI ship = (ShipAPI) stats.getEntity();
				if (!ship.hasListenerOfClass(HSIKnightSkillScript.class)) {
					ship.addListener(new HSIKnightSkillScript(ship,true));
				}
			}
		}

		public void unapply(MutableShipStatsAPI stats, HullSize hullSize, String id) {
			if (stats.getEntity() instanceof ShipAPI) {
				((ShipAPI) stats.getEntity()).getListenerManager().removeListenerOfClass(HSIKnightSkillScript.class);
			}
		}

		public String getEffectDescription(float level) {
			return null;
		}

		public void createCustomDescription(MutableCharacterStatsAPI stats, SkillSpecAPI skill,
				TooltipMakerAPI info, float width) {
			init(stats, skill);

			info.addPara(HSII18nUtil.getCampaignString("HSIKnight_SkillDesc0"), 0f, hc, hc,""+DAMAGE_SP+"%",""+DAMAGE_REDUCE_SP+"%");
			info.addPara(HSII18nUtil.getCampaignString("HSIKnight_SkillDesc1"), 0f, hc, hc,""+AFTER_PLAYER_LOSS_SP+"%");
			info.addPara(HSII18nUtil.getCampaignString("HSIKnight_SkillDesc2"), 0f, hc, hc,"100%");
		}

		public ScopeDescription getScopeDescription() {
			return ScopeDescription.PILOTED_SHIP;
		}
	}
}
