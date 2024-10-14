package data.campaign.HPSID;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.impl.campaign.intel.events.BaseEventFactor;
import com.fs.starfarer.api.impl.campaign.intel.events.BaseEventIntel;
import com.fs.starfarer.api.impl.campaign.intel.events.BaseEventIntel.EventStageData;

public class HSIHPSIDMonthlyFactor extends BaseEventFactor{
    
    public int getProgress(BaseEventIntel intel) {
        int relEffect = 0;
		float rel = (Global.getSector().getFaction("HSI")!=null)?Global.getSector().getFaction("HSI").getRelToPlayer().getRel():0;
		if(rel<0){
			relEffect = (int)(-100*rel);
		}else{
			relEffect = (int)(10*rel);
		}
		int reached = 0;
        for (EventStageData curr : intel.getStages()) {	
			if(curr.wasEverReached){
				reached++;
			}
		}
		if(reached>=5) reached = 5;
        return -20+reached*2+relEffect;
	}

    public String getDesc(BaseEventIntel intel) {
		return "每月消退";
	}
}
