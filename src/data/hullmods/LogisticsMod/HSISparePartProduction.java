package data.hullmods.LogisticsMod;

import java.util.List;

import com.fs.starfarer.api.campaign.BuffManagerAPI.Buff;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.campaign.FleetDataAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.util.TimeoutTracker;

public class HSISparePartProduction extends HSIBaseLogisticsMod {
	protected static final String KEY = "HSI_SparePartProduction";

	public static class HSISparePartProductionBuff implements Buff {
		// public boolean wasApplied = false;
		private String buffId;
		private int frames = 0;
		private TimeoutTracker<String> applyedSource = new TimeoutTracker<>();
		private float calculatedBuff = 1;
		private FleetMemberAPI self = null;
		private float elapsed = 0;

		public HSISparePartProductionBuff(String buffId) {
			this.buffId = buffId;
		}

		public boolean isExpired() {
			return frames >= 2;
		}

		public String getId() {
			return buffId;
		}

		public void apply(FleetMemberAPI member) {
			if (self == null)
				self = member;
			if(calculatedBuff >=1&&self != null && self.getFleetData() != null && self.getFleetData().getFleet() != null){
				calculateBuff();
			}
			member.getStats().getCRPerDeploymentPercent().modifyMult(buffId, calculatedBuff);
		}

		public void advance(float days) {
			frames++;
			applyedSource.advance(days);
			elapsed += days;
			if (elapsed >= 1) {
				elapsed -= 1;
				if (self != null && self.getFleetData() != null && self.getFleetData().getFleet() != null) {
					calculatedBuff = calculateBuff();
				}
			}
		}

		public float calculateBuff() {
			float add = 0;
			for (FleetMemberAPI mem : self.getFleetData().getFleet().getMembersWithFightersCopy()) {
				if (!applyedSource.getItems().contains(mem.getId()))
					continue;
				switch (mem.getHullSpec().getHullSize()) {
					case CAPITAL_SHIP:
						add += 20;
						break;
					default:
						add += 10;
						break;
				}
			}
			return (100f - Math.min(add, 50f)) / 100f;
		}

		public void applyToBuff(FleetMemberAPI member) {
			if (applyedSource.contains(member.getId())) {
				applyedSource.set(member.getId(), 2);
			} else {
				applyedSource.add(member.getId(), 2);
			}
			frames = 0;
		}
	};

	public void advanceInCampaign(FleetMemberAPI member, float amount) {
		if (member.getFleetData() == null)
			return;
		if (member.getFleetData().getFleet() == null)
			return;

		if (!member.canBeDeployedForCombat() || member.isMothballed()) {
			return;
		}

		FleetDataAPI data = member.getFleetData();
		List<FleetMemberAPI> all = data.getMembersListCopy();

		for (FleetMemberAPI curr : all) {
			if (!curr.canBeDeployedForCombat())
				continue;
			if (curr.getBuffManager().getBuff(KEY) != null) {
				((HSISparePartProductionBuff) curr.getBuffManager().getBuff(KEY)).applyToBuff(member);
			} else {
				curr.getBuffManager().addBuff(new HSISparePartProductionBuff(KEY));
			}
		}
	}

	@Override
	public int getNumForLimitedMod(ShipHullSpecAPI spec, String mod) {
		if (mod.contentEquals("HSI_CombatAutomateRepairSystem")) {
			return 2;
		}
		return super.getNumForLimitedMod(spec, mod);
	}

	@Override
	public String getDescriptionParam(int index, HullSize hullSize) {
		if (index == 0) {
			if (hullSize == HullSize.CAPITAL_SHIP) {
				return "20%";
			}
			return "10%";
		}
		if (index == 1) {
			return "50%";
		}
		if (index == 2) {
			if (hullSize == HullSize.CAPITAL_SHIP) {
				return "+2";
			}
			return "+1";
		}
		return null;
	}
}
