package script.library;

import script.obj_id;

// One package at a time. The start is a replay anchor, never a historical date.
public class bonus_everything extends script.base_script
{
    private static final int HOUR = 3600;

    private static String activePackage(obj_id player) throws InterruptedException
    {
        String period = getConfigSetting("GameServer", "bonusEverything");
        if (period == null || "off".equals(period))
        {
            return null;
        }
        long start = utils.stringToInt(getConfigSetting("GameServer", "bonusEverythingStart"));
        if (start <= 0)
        {
            return null;
        }
        long end;
        switch (period)
        {
            case "2011-04-EU":
                // Both April boundaries are 16 hours later on European galaxies.
                start += 16 * HOUR;
                end = start + 120 * HOUR;
                break;
            case "2010-09":
            case "2011-02":
            case "2011-04-US":
                end = start + 120 * HOUR;
                break;
            // The May extension has one end, with no second grant at the original cutoff.
            case "2011-05":
            case "2011-07":
                end = utils.stringToInt(getConfigSetting("GameServer", "bonusEverythingEnd"));
                break;
            default:
                return null;
        }
        int now = getCalendarTime();
        return now >= start && now < end && isIdValid(player) && isPlayerConnected(player) ? period : null;
    }

    public static int reward(obj_id player, int amount) throws InterruptedException
    {
        return amount > 0 && activePackage(player) != null ? amount * 2 : amount;
    }

    public static boolean isActive(obj_id player) throws InterruptedException
    {
        return activePackage(player) != null;
    }

    // Owner replay settings are independent of the ordinary server rates.
    private static final int DEFAULT_MULTIPLIER = 5;

    private static double chanceMultiplier(String key) throws InterruptedException
    {
        String value = getConfigSetting("GameServer", key);
        if (value != null)
        {
            try
            {
                double multiplier = Double.parseDouble(value);
                if (multiplier >= 1 && Double.isFinite(multiplier))
                {
                    return multiplier;
                }
            }
            catch (NumberFormatException ignored)
            {
                // Keep the replay default for a malformed setting.
            }
        }
        return DEFAULT_MULTIPLIER;
    }

    public static double boostChance(double chance, String key) throws InterruptedException
    {
        return Math.min(1.0, chance * chanceMultiplier(key));
    }

    public static int restussStackSize() throws InterruptedException
    {
        int amount = utils.stringToInt(getConfigSetting("GameServer", "bonusEverythingRestussMultiplier"));
        // static_item.createNewItemFunction accepts at most 500 charges per stack.
        return amount >= 1 && amount <= 500 ? amount : DEFAULT_MULTIPLIER;
    }

    public static int goldChance(obj_id player, int chance) throws InterruptedException
    {
        if (!isActive(player))
        {
            return chance;
        }
        double boosted = Math.min(100.0, chance * chanceMultiplier("bonusEverythingGoldMultiplier"));
        int whole = (int) boosted;
        // Keep the original 1..100 roll, including fractional percentage points.
        return boosted > whole && Math.random() < boosted - whole ? whole + 1 : whole;
    }

    public static boolean is2011(obj_id player) throws InterruptedException
    {
        String period = activePackage(player);
        return period != null && period.startsWith("2011-");
    }
}
