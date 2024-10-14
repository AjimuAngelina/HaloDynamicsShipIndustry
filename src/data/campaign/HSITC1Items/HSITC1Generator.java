package data.campaign.HSITC1Items;

import java.util.Random;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CustomCampaignEntityAPI;
import com.fs.starfarer.api.campaign.PlanetAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import com.fs.starfarer.api.impl.campaign.DerelictShipEntityPlugin;
import com.fs.starfarer.api.impl.campaign.DerelictShipEntityPlugin.DerelictShipData;
import com.fs.starfarer.api.impl.campaign.ids.Conditions;
import com.fs.starfarer.api.impl.campaign.ids.Entities;
import com.fs.starfarer.api.impl.campaign.ids.Factions;
import com.fs.starfarer.api.impl.campaign.ids.Tags;
import com.fs.starfarer.api.impl.campaign.procgen.themes.BaseThemeGenerator;
import com.fs.starfarer.api.impl.campaign.rulecmd.salvage.special.ShipRecoverySpecial.PerShipData;
import com.fs.starfarer.api.impl.campaign.rulecmd.salvage.special.ShipRecoverySpecial.ShipCondition;
import com.fs.starfarer.api.util.Misc;
import com.fs.starfarer.api.util.WeightedRandomPicker;

public class HSITC1Generator {
    public static final String HSI_TC1_KNIGHT = "$HSI_TC1_Knight_ref";
    public static final String HSI_TC1_PLANET = "$HSI_TC1_Planet_ref";

    public static void generate() {
        Random random = new Random();
        PlanetAPI bestHab = null;
        PlanetAPI bestNonHab = null;
        // OrbitGap gapHab = null;
        // OrbitGap gapNonHab = null;
        float habDist = 0;
        float nonHabDist = 0;

        // looking for a habitable planet furthest from the Sector's center, with a bit
        // of
        // a random factor
        WeightedRandomPicker<PlanetAPI> backup = new WeightedRandomPicker<>();
        for (StarSystemAPI system : Global.getSector().getStarSystems()) {
            if (system.hasTag(Tags.THEME_SPECIAL))
                continue;

            if (!system.hasTag(Tags.THEME_MISC_SKIP) &&
                    !system.hasTag(Tags.THEME_MISC)) {
                continue;
            }

            for (PlanetAPI curr : system.getPlanets()) {
                if (curr.isStar())
                    continue;
                if (curr.isMoon())
                    continue;
                if(curr.isGasGiant())
                    continue;
                if (!curr.getMarket().isPlanetConditionMarketOnly())
                    continue;

                if (curr.hasTag(Tags.NOT_RANDOM_MISSION_TARGET))
                    continue;

                float dist = system.getLocation().length() + random.nextFloat() * 6000;
                if (curr.getMarket().hasCondition(Conditions.HABITABLE)) {
                    if (dist > habDist) {
                        habDist = dist;
                        bestHab = curr;
                    }
                } else {
                    if (dist > nonHabDist) {
                        nonHabDist = dist;
                        bestNonHab = curr;
                    }
                }

                backup.add(curr);
            }
        }

        PlanetAPI planet = bestHab;
        // OrbitGap gap = gapHab;
        if (planet == null) {
            planet = bestNonHab;
            // gap = gapNonHab;
        }
        if (planet == null) {
            if (backup != null && !backup.isEmpty()) {
                planet = backup.pick();
            }
        }
        if (planet != null) {
            Global.getSector().getMemoryWithoutUpdate().set(HSI_TC1_PLANET, planet);
            PerShipData ship = new PerShipData("invictus_hull", ShipCondition.WRECKED, 0.5f);
            DerelictShipData params = new DerelictShipData(ship, true);
            CustomCampaignEntityAPI Knight = (CustomCampaignEntityAPI) BaseThemeGenerator.addSalvageEntity(
                    random, planet.getContainingLocation(), Entities.WRECK, Factions.NEUTRAL, params);
            // SalvageSpecialAssigner.assignSpecials(ship, false, data.random);
            // ship.addTag(Tags.EXPIRES);
            Global.getSector().getMemoryWithoutUpdate().set(HSI_TC1_KNIGHT, Knight);
            Knight.setDiscoverable(true);
            float orbitRadius = 200f + random.nextFloat() * 100f;
            float orbitDays = orbitRadius / (10f + random.nextFloat() * 5f);
            Knight.setCircularOrbit(planet, random.nextFloat() * 360f, orbitRadius, orbitDays);
            Knight.getMemoryWithoutUpdate().set("$HSI_TC1_MeetTheKnight", true);
            Misc.makeImportant(Knight, "$HSI_TC1_MeetTheKnight");

            int numShips = random.nextInt(12) + 3;

            WeightedRandomPicker<Float> bands = new WeightedRandomPicker<Float>(random);
            for (int i = 0; i < numShips + 5; i++) {
                bands.add(140f + i * 20f, (i + 1) * (i + 1));
            }

            // WeightedRandomPicker<String> factions = new
            // WeightedRandomPicker<String>(random);
            // factions.add(Factions.TRITACHYON, 10f);
            // factions.add(Factions.HEGEMONY, 7f);
            // factions.add(Factions.INDEPENDENT, 3f);

            for (int i = 0; i < numShips; i++) {
                float radius = bands.pickAndRemove();

                DerelictShipData param = DerelictShipEntityPlugin.createRandom(Factions.LUDDIC_CHURCH, null, random,
                        DerelictShipEntityPlugin.getDefaultSModProb());
                if (param != null) {
                    CustomCampaignEntityAPI entity = (CustomCampaignEntityAPI) BaseThemeGenerator.addSalvageEntity(
                            random,
                            Knight.getContainingLocation(),
                            Entities.WRECK, Factions.NEUTRAL, param);
                    entity.setDiscoverable(true);
                    float orbitDay = radius / (5f + random.nextFloat() * 10f);
                    entity.setCircularOrbit(Knight, random.nextFloat() * 360f, radius, orbitDay);
                }
            }

        }
    }

    public static PlanetAPI getPlanet(){
        if(Global.getSector().getMemoryWithoutUpdate().contains(HSI_TC1_PLANET)){
            return (PlanetAPI)Global.getSector().getMemoryWithoutUpdate().get(HSI_TC1_PLANET);
        }else{
            generate();
            if(Global.getSector().getMemoryWithoutUpdate().contains(HSI_TC1_PLANET)){
                return (PlanetAPI)Global.getSector().getMemoryWithoutUpdate().get(HSI_TC1_PLANET);
            }
        }
        return null;
    }

    public static SectorEntityToken getKnight(){
        if(Global.getSector().getMemoryWithoutUpdate().contains(HSI_TC1_KNIGHT)){
            return (PlanetAPI)Global.getSector().getMemoryWithoutUpdate().get(HSI_TC1_KNIGHT);
        }
        return null;
    }
}
