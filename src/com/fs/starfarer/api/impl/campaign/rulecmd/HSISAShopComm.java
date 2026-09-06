package com.fs.starfarer.api.impl.campaign.rulecmd;

import com.fs.starfarer.api.campaign.CargoStackAPI;
import com.fs.starfarer.api.campaign.SpecialItemData;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;

/**
 * Defines one Stella Arena shop entry and its optional campaign unlock requirements.
 */
public class HSISAShopComm
{
    /** Marker used by legacy shop entries that have no unlock requirement. */
    public static final String NO_REQUIREMENT = "NAN";

    /** Supported cargo types for Stella Arena shop entries. */
    public enum Type
    {
        SHIP, WEAPON, RESOURCE, FIGHTER, SPECIAL
    }

    /** Persistent identifier used for the entry's remaining-stock memory key. */
    public String id;

    /** Hull, weapon, commodity, wing, or special-item specification identifier. */
    public String spec;

    /** Arena-point cost for one unit. */
    public int cost;

    /** Quantity represented by this entry. */
    public int num;

    /** Cargo type used to create and identify this entry. */
    public Type type;

    /** Global-memory flag that must exist and be true before this entry is unlocked. */
    public String globalFlag = NO_REQUIREMENT;

    /** Numeric global-memory key used for a minimum-progress requirement. */
    public String progressFlag = NO_REQUIREMENT;

    /** Minimum value required from {@link #progressFlag}. */
    public int requiredProgress = 0;

    /**
     * Creates an entry that is always unlocked.
     *
     * @param id persistent shop-entry identifier
     * @param spec item specification identifier
     * @param type item cargo type
     * @param cost arena-point cost per unit
     * @param num quantity represented by the entry
     */
    public HSISAShopComm(String id, String spec, Type type, int cost, int num)
    {
        this.id = id;
        this.spec = spec;
        this.cost = cost;
        this.num = num;
        this.type = type;
    }

    /**
     * Creates an entry unlocked when a global-memory flag exists and is true.
     *
     * @param id persistent shop-entry identifier
     * @param spec item specification identifier
     * @param type item cargo type
     * @param cost arena-point cost per unit
     * @param num quantity represented by the entry
     * @param globalFlag required global-memory flag, including its leading dollar sign
     */
    public HSISAShopComm(String id, String spec, Type type, int cost, int num, String globalFlag)
    {
        this(id, spec, type, cost, num);
        this.globalFlag = globalFlag;
    }

    /**
     * Creates an entry unlocked after a numeric campaign-progress threshold is reached.
     *
     * @param id persistent shop-entry identifier
     * @param spec item specification identifier
     * @param type item cargo type
     * @param cost arena-point cost per unit
     * @param num quantity represented by the entry
     * @param progressFlag numeric global-memory key, such as {@code $HSISALevelTraining}
     * @param requiredProgress minimum accepted progress value
     */
    public HSISAShopComm(String id, String spec, Type type, int cost, int num,
                        String progressFlag, int requiredProgress)
    {
        this(id, spec, type, cost, num);
        this.progressFlag = progressFlag;
        this.requiredProgress = requiredProgress;
    }

    /**
     * Creates an entry that requires both a global flag and a numeric progress threshold.
     *
     * @param id persistent shop-entry identifier
     * @param spec item specification identifier
     * @param type item cargo type
     * @param cost arena-point cost per unit
     * @param num quantity represented by the entry
     * @param globalFlag required global-memory flag, including its leading dollar sign
     * @param progressFlag numeric global-memory key
     * @param requiredProgress minimum accepted progress value
     */
    public HSISAShopComm(String id, String spec, Type type, int cost, int num,
                        String globalFlag, String progressFlag, int requiredProgress)
    {
        this(id, spec, type, cost, num, progressFlag, requiredProgress);
        this.globalFlag = globalFlag;
    }

    /**
     * Checks all configured unlock requirements against sector-global memory.
     *
     * A flag requirement checks both key existence and its boolean value so stale or
     * explicitly false campaign flags cannot unlock merchandise.
     *
     * @param globalMemory sector-global campaign memory
     * @return {@code true} when every configured requirement has been met
     */
    public boolean isUnlocked(MemoryAPI globalMemory)
    {
        if (globalMemory == null)
        {
            return !hasRequirement(globalFlag) && !hasRequirement(progressFlag);
        }
        if (hasRequirement(globalFlag))
        {
            if (!globalMemory.contains(globalFlag) || !globalMemory.getBoolean(globalFlag))
            {
                return false;
            }
        }
        if (hasRequirement(progressFlag))
        {
            if (!globalMemory.contains(progressFlag))
            {
                return false;
            }
            if (globalMemory.getInt(progressFlag) < requiredProgress)
            {
                return false;
            }
        }
        return true;
    }

    /**
     * Checks whether a cargo stack represents this shop entry.
     *
     * The cargo picker may supply an empty or unrelated stack while rebuilding its
     * combined view. Keeping all nullable stack-data checks here prevents both shops
     * and the shared ship-provider tooltip from dereferencing missing item data.
     *
     * @param stack cargo stack supplied by a shop or tooltip
     * @return {@code true} when the stack contains this entry's configured item
     */
    public boolean matches(CargoStackAPI stack)
    {
        if (stack == null || spec == null || type == null)
        {
            return false;
        }

        switch (type)
        {
            case RESOURCE:
                return stack.isCommodityStack() && spec.equals(stack.getCommodityId());
            case SHIP:
                if (!stack.isSpecialStack())
                {
                    return false;
                }
                SpecialItemData shipData = stack.getSpecialDataIfSpecial();
                return shipData != null && spec.equals(shipData.getData());
            case WEAPON:
                return stack.isWeaponStack() && stack.getWeaponSpecIfWeapon() != null
                        && spec.equals(stack.getWeaponSpecIfWeapon().getWeaponId());
            case FIGHTER:
                return stack.isFighterWingStack() && stack.getFighterWingSpecIfWing() != null
                        && spec.equals(stack.getFighterWingSpecIfWing().getId());
            case SPECIAL:
                if (!stack.isSpecialStack())
                {
                    return false;
                }
                SpecialItemData specialData = stack.getSpecialDataIfSpecial();
                return specialData != null && spec.equals(specialData.getId());
            default:
                return false;
        }
    }

    /**
     * Returns whether a requirement key contains a usable memory identifier.
     *
     * @param key configured memory key
     * @return {@code true} when the key represents an active requirement
     */
    private boolean hasRequirement(String key)
    {
        return key != null && !key.trim().isEmpty() && !NO_REQUIREMENT.equals(key);
    }
}
