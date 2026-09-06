package org.ajimu.HaloDynamics.scripts;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.AdmiralAIPlugin;
import com.fs.starfarer.api.combat.BattleCreationContext;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.CombatFleetManagerAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import org.lwjgl.util.vector.Vector2f;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Completely replaces the vanilla enemy admiral for one marked campaign battle.
 *
 * This AI only controls deployment. It never creates tactical assignments or uses the tactical task manager.
 * Stations and the configured flagship enter at battle start and do not count against the mobile-DP limit.
 */
public class HSIAdmiralAIPlugin implements AdmiralAIPlugin
{
    /** Combat custom-data marker used to suppress older independent HSI deployment logic. */
    public static final String ACTIVE_KEY = "HSI_WaveAdmiralActive";

    /** Fraction of the global battle-size setting available to mobile enemy ships. */
    private static final float MOBILE_DP_FRACTION = 0.60f;

    /** Facing used by enemy ships entering from the top of the combat map. */
    private static final float ENEMY_FACING = 270f;

    /** Extra clearance between ships in a deployment row. */
    private static final float SHIP_CLEARANCE = 250f;

    /** Combat engine controlled by this admiral. */
    private final CombatEngineAPI engine;

    /** Enemy fleet manager whose vanilla admiral is replaced. */
    private final CombatFleetManagerAPI manager;

    /** Configuration selected from campaign fleet memory. */
    private final HSIWaveAdmiralProfile profile;

    /** Exact campaign fleet-member id of the opening flagship. */
    private final String flagshipMemberId;

    /** Member ids belonging to the marked campaign fleet. */
    private final Set<String> markedFleetMemberIds;

    /** Station and flagship ids exempt from the mobile-DP calculation. */
    private final Set<String> exemptMemberIds = new HashSet<>();

    /** Ids classified as late screen reinforcements. */
    private final Set<String> screenMemberIds = new HashSet<>();

    /** Main deployment waves, including automatically generated overflow waves. */
    private final List<DeploymentWave> majorWaves = new ArrayList<>();

    /** Screen ships held until every main wave has entered. */
    private final List<FleetMemberAPI> screenReserve = new ArrayList<>();

    /** Member ids deployed in the latest major batch. */
    private final Set<String> latestMajorBatchIds = new HashSet<>();

    /** Fixed mobile-DP cap. */
    private int mobileDPCap;

    /** Next wave containing undeployed members. */
    private int nextMajorWaveIndex;

    /** Initial DP of the latest major batch. */
    private int latestMajorBatchDP;

    /** Time elapsed since the latest major deployment. */
    private float majorWaveTimer;

    /** Time elapsed since the latest screen deployment. */
    private float screenBatchTimer;

    /** Prevents rebuilding the opening deployment. */
    private boolean initialized;

    /** Stops this plugin after an initialization failure. */
    private boolean disabled;

    /**
     * Creates the replacement admiral.
     *
     * @param engine combat engine after definition loading
     * @param manager enemy fleet manager
     * @param profile selected deployment profile
     * @param flagshipMemberId exact flagship member id, or null
     * @param markedFleetMemberIds members originating in the marked campaign fleet
     */
    public HSIAdmiralAIPlugin(CombatEngineAPI engine,
                              CombatFleetManagerAPI manager,
                              HSIWaveAdmiralProfile profile,
                              String flagshipMemberId,
                              Collection<String> markedFleetMemberIds)
    {
        this.engine = engine;
        this.manager = manager;
        this.profile = profile;
        this.flagshipMemberId = flagshipMemberId;
        this.markedFleetMemberIds = markedFleetMemberIds == null
                ? new HashSet<>()
                : new HashSet<>(markedFleetMemberIds);
    }

    /**
     * Builds the plan and performs all mandatory opening deployments.
     */
    @Override
    public void preCombat()
    {
        if (initialized || disabled)
        {
            return;
        }
        initialized = true;

        if (engine == null || manager == null || profile == null)
        {
            disabled = true;
            Global.getLogger(HSIAdmiralAIPlugin.class).warn("Unable to initialize HSI wave admiral: missing state");
            return;
        }

        List<FleetMemberAPI> reserves = manager.getReservesCopy();
        mobileDPCap = Math.max(0, Math.round(Global.getSettings().getBattleSize() * MOBILE_DP_FRACTION));

        List<FleetMemberAPI> stations = new ArrayList<>();
        FleetMemberAPI flagship = null;
        for (FleetMemberAPI member : reserves)
        {
            if (isStation(member))
            {
                stations.add(member);
                exemptMemberIds.add(member.getId());
            }
            if (flagshipMemberId != null && flagshipMemberId.equals(member.getId()))
            {
                flagship = member;
                exemptMemberIds.add(member.getId());
            }
        }

        int exemptDP = 0;
        for (FleetMemberAPI member : reserves)
        {
            if (exemptMemberIds.contains(member.getId()))
            {
                exemptDP += getDP(member);
            }
        }
        manager.setMaxStrength(mobileDPCap + exemptDP);

        List<FleetMemberAPI> mainPool = new ArrayList<>();
        for (FleetMemberAPI member : reserves)
        {
            if (exemptMemberIds.contains(member.getId()))
            {
                continue;
            }
            if (HSIWaveAdmiralProfile.matchesSpec(member, profile.getScreenSpecs()))
            {
                screenReserve.add(member);
                screenMemberIds.add(member.getId());
            }
            else
            {
                mainPool.add(member);
            }
        }

        sortMainPool(mainPool);
        screenReserve.sort(Comparator.comparingInt(HSIAdmiralAIPlugin::getDP));
        buildMajorWaves(mainPool);

        deployStations(stations);
        if (flagship != null && !isAlreadyDeployed(flagship))
        {
            deployMembers(List.of(flagship), true, true);
        }
        deployNextMajorBatch(true, true);
    }

    /**
     * Releases later main waves and then maintains the configured screen force.
     *
     * @param amount elapsed unpaused combat time
     */
    @Override
    public void advance(float amount)
    {
        if (disabled || engine == null || engine.isPaused() || engine.isCombatOver())
        {
            return;
        }
        if (!initialized)
        {
            preCombat();
        }
        if (disabled)
        {
            return;
        }

        majorWaveTimer += amount;
        screenBatchTimer += amount;
        if (hasPendingMajorShips())
        {
            int livingLatestBatchDP = getLivingDP(latestMajorBatchIds);
            boolean emergency = getLivingMainDP() <= 0;
            boolean latestBatchSpent = latestMajorBatchDP <= 0
                    || livingLatestBatchDP <= Math.round(
                    latestMajorBatchDP * profile.getMajorWaveReleaseAliveRatio());
            if (emergency || majorWaveTimer >= profile.getMajorWaveDelay() && latestBatchSpent)
            {
                deployNextMajorBatch(false, emergency);
            }
            return;
        }

        if (screenReserve.isEmpty() || screenBatchTimer < profile.getScreenBatchDelay())
        {
            return;
        }
        int livingMainDP = getLivingMainDP();
        int livingScreenDP = getLivingScreenDP();
        int desiredScreenDP = Math.round(livingMainDP * profile.getDesiredScreenToMainDPRatio());
        if (getLivingScreenCount() < profile.getMinimumActiveScreens() || livingScreenDP < desiredScreenDP)
        {
            deployScreenBatch();
        }
    }

    /**
     * Sorts configured ships and marked-fleet members ahead of side-fleet fallbacks.
     *
     * @param mainPool mutable main pool
     */
    private void sortMainPool(List<FleetMemberAPI> mainPool)
    {
        mainPool.sort((one, two) ->
        {
            int priority = Integer.compare(getMainPriority(two), getMainPriority(one));
            return priority != 0 ? priority : Integer.compare(getDP(two), getDP(one));
        });
    }

    /**
     * Calculates main deployment priority without discarding unlisted allied ships.
     *
     * @param member member to rank
     * @return larger values deploy earlier
     */
    private int getMainPriority(FleetMemberAPI member)
    {
        int result = markedFleetMemberIds.contains(member.getId()) ? 4 : 0;
        if (HSIWaveAdmiralProfile.matchesSpec(member, profile.getMajorWaveSpecs()))
        {
            result += 8;
        }
        if (!member.isCivilian())
        {
            result += 2;
        }
        return result;
    }

    /**
     * Partitions the main pool using configured fractions and cap-sized overflow waves.
     *
     * @param mainPool ordered main pool
     */
    private void buildMajorWaves(List<FleetMemberAPI> mainPool)
    {
        List<FleetMemberAPI> remaining = new ArrayList<>(mainPool);
        int totalMainDP = getTotalDP(remaining);
        for (float fraction : profile.getMajorWaveFractions())
        {
            if (remaining.isEmpty())
            {
                break;
            }
            int targetDP = Math.min(mobileDPCap, Math.max(1, Math.round(totalMainDP * fraction)));
            addWave(takeUpToDP(remaining, targetDP));
        }
        while (!remaining.isEmpty())
        {
            int previousSize = remaining.size();
            addWave(takeUpToDP(remaining, mobileDPCap));
            if (remaining.size() == previousSize)
            {
                break;
            }
        }
    }

    /**
     * Adds a non-empty wave.
     *
     * @param members ordered wave members
     */
    private void addWave(List<FleetMemberAPI> members)
    {
        if (!members.isEmpty())
        {
            majorWaves.add(new DeploymentWave(members));
        }
    }

    /**
     * Removes a group from a pool without exceeding its target DP when possible.
     *
     * @param pool mutable source pool
     * @param targetDP target DP
     * @return removed members
     */
    private List<FleetMemberAPI> takeUpToDP(List<FleetMemberAPI> pool, int targetDP)
    {
        List<FleetMemberAPI> result = new ArrayList<>();
        int used = 0;
        for (int index = 0; index < pool.size(); )
        {
            FleetMemberAPI member = pool.get(index);
            int dp = getDP(member);
            if (used + dp <= targetDP)
            {
                result.add(member);
                pool.remove(index);
                used += dp;
            }
            else
            {
                index++;
            }
        }
        if (result.isEmpty() && !pool.isEmpty() && getDP(pool.get(0)) <= mobileDPCap)
        {
            result.add(pool.remove(0));
        }
        if (result.isEmpty() && !pool.isEmpty())
        {
            FleetMemberAPI oversized = pool.remove(0);
            Global.getLogger(HSIAdmiralAIPlugin.class).warn(
                    "Ship exceeds HSI mobile DP cap and will remain undeployed: " + oversized.getId());
        }
        return result;
    }

    /**
     * Deploys station parents at map center before mobile ships.
     *
     * @param stations detected station parents
     */
    private void deployStations(List<FleetMemberAPI> stations)
    {
        if (stations.isEmpty())
        {
            return;
        }
        float totalWidth = 0f;
        for (FleetMemberAPI station : stations)
        {
            totalWidth += station.getHullSpec().getCollisionRadius() * 2f + SHIP_CLEARANCE;
        }
        float x = -totalWidth * 0.5f;
        boolean previousSuppression = manager.isSuppressDeploymentMessages();
        manager.setSuppressDeploymentMessages(true);
        try
        {
            for (FleetMemberAPI station : stations)
            {
                float radius = station.getHullSpec().getCollisionRadius();
                x += radius + SHIP_CLEARANCE * 0.5f;
                manager.spawnFleetMember(station, new Vector2f(x, 0f), 0f, 0f);
                x += radius + SHIP_CLEARANCE * 0.5f;
            }
            manager.setDeployedStation(true);
        }
        finally
        {
            manager.setSuppressDeploymentMessages(previousSuppression);
        }
    }

    /**
     * Deploys as much of the next major wave as the mobile-DP budget permits.
     *
     * @param opening true during pre-combat deployment
     * @param emergency permits a partial batch without the configured capacity threshold
     */
    private void deployNextMajorBatch(boolean opening, boolean emergency)
    {
        skipEmptyWaves();
        if (!hasPendingMajorShips())
        {
            return;
        }
        DeploymentWave wave = majorWaves.get(nextMajorWaveIndex);
        int availableDP = getAvailableMobileDP();
        int requiredDP = Math.round(getTotalDP(wave.members) * profile.getMajorWaveRequiredCapacityRatio());
        if (!opening && !emergency && availableDP < requiredDP)
        {
            return;
        }

        List<FleetMemberAPI> batch = removeMembersThatFit(
                wave.members, availableDP, Integer.MAX_VALUE, Integer.MAX_VALUE);
        if (batch.isEmpty())
        {
            return;
        }
        deployMembers(batch, opening, false);
        latestMajorBatchIds.clear();
        latestMajorBatchDP = 0;
        for (FleetMemberAPI member : batch)
        {
            latestMajorBatchIds.add(member.getId());
            latestMajorBatchDP += getDP(member);
        }
        majorWaveTimer = 0f;
        if (wave.members.isEmpty())
        {
            nextMajorWaveIndex++;
        }
        skipEmptyWaves();
    }

    /**
     * Deploys one configured late-screen batch.
     */
    private void deployScreenBatch()
    {
        List<FleetMemberAPI> batch = removeMembersThatFit(
                screenReserve,
                getAvailableMobileDP(),
                profile.getScreenBatchMaxShips(),
                profile.getScreenBatchMaxDP());
        if (!batch.isEmpty())
        {
            deployMembers(batch, false, false);
            screenBatchTimer = 0f;
        }
    }

    /**
     * Removes members that fit both the side budget and batch limits.
     *
     * @param source mutable reserve list
     * @param availableDP current side-wide available DP
     * @param maximumShips maximum ship count
     * @param maximumBatchDP maximum batch DP
     * @return selected members
     */
    private List<FleetMemberAPI> removeMembersThatFit(List<FleetMemberAPI> source,
                                                       int availableDP,
                                                       int maximumShips,
                                                       int maximumBatchDP)
    {
        List<FleetMemberAPI> result = new ArrayList<>();
        int used = 0;
        for (int index = 0; index < source.size() && result.size() < maximumShips; )
        {
            FleetMemberAPI member = source.get(index);
            int dp = getDP(member);
            boolean allowOneOversizedBatch = result.isEmpty() && dp > maximumBatchDP && dp <= availableDP;
            if (used + dp <= availableDP && (used + dp <= maximumBatchDP || allowOneOversizedBatch))
            {
                result.add(member);
                source.remove(index);
                used += dp;
            }
            else
            {
                index++;
            }
        }
        return result;
    }

    /**
     * Spawns a mobile batch without issuing tactical commands.
     *
     * @param members members to spawn
     * @param opening true for opening burn duration and hidden deployment messages
     * @param flagship true for the single central opening flagship
     */
    private void deployMembers(List<FleetMemberAPI> members, boolean opening, boolean flagship)
    {
        if (members.isEmpty())
        {
            return;
        }
        BattleCreationContext context = engine.getContext();
        float burnDuration = opening && context != null
                ? context.getInitialDeploymentBurnDuration()
                : context == null ? 6f : context.getNormalDeploymentBurnDuration();
        List<Vector2f> positions = flagship
                ? List.of(new Vector2f(0f, engine.getMapHeight() * 0.38f))
                : createDeploymentPositions(members, opening);

        boolean previousSuppression = manager.isSuppressDeploymentMessages();
        manager.setSuppressDeploymentMessages(opening);
        try
        {
            for (int index = 0; index < members.size(); index++)
            {
                manager.spawnFleetMember(members.get(index), positions.get(index), ENEMY_FACING, burnDuration);
            }
        }
        finally
        {
            manager.setSuppressDeploymentMessages(previousSuppression);
        }
    }

    /**
     * Creates centered deployment rows near the enemy map edge.
     *
     * @param members batch to position
     * @param opening true for a row inside the map
     * @return one position per member
     */
    private List<Vector2f> createDeploymentPositions(List<FleetMemberAPI> members, boolean opening)
    {
        List<Vector2f> result = new ArrayList<>();
        float maximumRowWidth = engine.getMapWidth() * 0.72f;
        float baseY = opening ? engine.getMapHeight() * 0.42f : engine.getMapHeight() * 0.5f + 1200f;
        List<FleetMemberAPI> row = new ArrayList<>();
        float rowWidth = 0f;
        int rowIndex = 0;
        for (FleetMemberAPI member : members)
        {
            float width = getSpawnWidth(member);
            if (!row.isEmpty() && rowWidth + width > maximumRowWidth)
            {
                appendRowPositions(result, row, rowWidth, baseY + rowIndex * 700f);
                row.clear();
                rowWidth = 0f;
                rowIndex++;
            }
            row.add(member);
            rowWidth += width;
        }
        appendRowPositions(result, row, rowWidth, baseY + rowIndex * 700f);
        return result;
    }

    /**
     * Appends centered locations for one deployment row.
     *
     * @param result destination list
     * @param row row members
     * @param rowWidth total row width
     * @param y row height
     */
    private void appendRowPositions(List<Vector2f> result,
                                    List<FleetMemberAPI> row,
                                    float rowWidth,
                                    float y)
    {
        float x = -rowWidth * 0.5f;
        for (FleetMemberAPI member : row)
        {
            float width = getSpawnWidth(member);
            result.add(new Vector2f(x + width * 0.5f, y));
            x += width;
        }
    }

    /**
     * Computes one ship's horizontal deployment footprint.
     *
     * @param member member to measure
     * @return deployment-row width
     */
    private float getSpawnWidth(FleetMemberAPI member)
    {
        return Math.max(100f, member.getHullSpec().getCollisionRadius()) * 2f + SHIP_CLEARANCE;
    }

    /**
     * Skips exhausted wave containers.
     */
    private void skipEmptyWaves()
    {
        while (nextMajorWaveIndex < majorWaves.size()
                && majorWaves.get(nextMajorWaveIndex).members.isEmpty())
        {
            nextMajorWaveIndex++;
        }
    }

    /**
     * Checks whether a main-wave ship remains in reserve.
     *
     * @return true when a major ship is pending
     */
    private boolean hasPendingMajorShips()
    {
        return nextMajorWaveIndex < majorWaves.size();
    }

    /**
     * Returns remaining fixed mobile DP.
     *
     * @return available mobile DP
     */
    private int getAvailableMobileDP()
    {
        return Math.max(0, mobileDPCap - getLivingMobileDP());
    }

    /**
     * Sums living, non-exempt deployed DP.
     *
     * @return current mobile DP usage
     */
    private int getLivingMobileDP()
    {
        int result = 0;
        for (FleetMemberAPI member : manager.getDeployedCopy())
        {
            if (!exemptMemberIds.contains(member.getId()) && isAlive(member))
            {
                result += getDP(member);
            }
        }
        return result;
    }

    /**
     * Sums living, non-screen and non-exempt main DP.
     *
     * @return living main DP
     */
    private int getLivingMainDP()
    {
        int result = 0;
        for (FleetMemberAPI member : manager.getDeployedCopy())
        {
            if (!exemptMemberIds.contains(member.getId())
                    && !screenMemberIds.contains(member.getId())
                    && isAlive(member))
            {
                result += getDP(member);
            }
        }
        return result;
    }

    /**
     * Sums living screen DP.
     *
     * @return living screen DP
     */
    private int getLivingScreenDP()
    {
        return getLivingDP(screenMemberIds);
    }

    /**
     * Counts living screen ships.
     *
     * @return living screen count
     */
    private int getLivingScreenCount()
    {
        int result = 0;
        for (FleetMemberAPI member : manager.getDeployedCopy())
        {
            if (screenMemberIds.contains(member.getId()) && isAlive(member))
            {
                result++;
            }
        }
        return result;
    }

    /**
     * Sums living DP for a member-id set.
     *
     * @param memberIds ids to count
     * @return living deployment points
     */
    private int getLivingDP(Set<String> memberIds)
    {
        int result = 0;
        for (FleetMemberAPI member : manager.getDeployedCopy())
        {
            if (memberIds.contains(member.getId()) && isAlive(member))
            {
                result += getDP(member);
            }
        }
        return result;
    }

    /**
     * Checks the combat ship corresponding to a fleet member.
     *
     * @param member deployed member
     * @return true while its ship remains alive and is not a hulk
     */
    private boolean isAlive(FleetMemberAPI member)
    {
        ShipAPI ship = manager.getShipFor(member);
        return ship != null && ship.isAlive() && !ship.isHulk();
    }

    /**
     * Checks whether a member was already deployed.
     *
     * @param member member to check
     * @return true when present in the deployed list
     */
    private boolean isAlreadyDeployed(FleetMemberAPI member)
    {
        for (FleetMemberAPI deployed : manager.getDeployedCopy())
        {
            if (deployed.getId().equals(member.getId()))
            {
                return true;
            }
        }
        return false;
    }

    /**
     * Tests the API station flag and the profile's station-spec entry point.
     *
     * @param member member to test
     * @return true when this is a station parent
     */
    private boolean isStation(FleetMemberAPI member)
    {
        return member.isStation()
                || HSIWaveAdmiralProfile.matchesSpec(member, profile.getStationSpecs());
    }

    /**
     * Converts a deployment cost to whole DP.
     *
     * @param member member to inspect
     * @return non-negative rounded-up DP
     */
    private static int getDP(FleetMemberAPI member)
    {
        return Math.max(0, (int) Math.ceil(member.getDeploymentPointsCost()));
    }

    /**
     * Sums deployment points.
     *
     * @param members members to sum
     * @return total DP
     */
    private static int getTotalDP(Collection<FleetMemberAPI> members)
    {
        int result = 0;
        for (FleetMemberAPI member : members)
        {
            result += getDP(member);
        }
        return result;
    }

    /**
     * Mutable reserve container for one main deployment wave.
     */
    private static final class DeploymentWave
    {
        /** Members not yet deployed from this wave. */
        private final List<FleetMemberAPI> members;

        /**
         * Creates one wave.
         *
         * @param members ordered members
         */
        private DeploymentWave(List<FleetMemberAPI> members)
        {
            this.members = new ArrayList<>(members);
        }
    }
}
