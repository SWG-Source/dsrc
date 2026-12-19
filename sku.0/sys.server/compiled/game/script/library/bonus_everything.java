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

    public static boolean is2011(obj_id player) throws InterruptedException
    {
        String period = activePackage(player);
        return period != null && period.startsWith("2011-");
    }
}
