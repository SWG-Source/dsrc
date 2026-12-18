package script.library;

import script.obj_id;

public class waypoint_registry_rules extends script.base_script
{
    // Check the target registry's current roles on each administrative action.
    public static boolean canAdministerGuild(int guildId, obj_id player)
    {
        if (!isIdValid(player) || !guildExists(guildId))
        {
            return false;
        }
        if (player == guildGetLeader(guildId))
        {
            return true;
        }
        int required = guild.GUILD_PERMISSION_MEMBER | guild.GUILD_PERMISSION_WAR;
        return (guildGetMemberPermissions(guildId, player) & required) == required;
    }

    public static boolean canAdministerCity(int cityId, obj_id player) throws InterruptedException
    {
        return isIdValid(player) && cityExists(cityId)
            && (city.isTheCityMayor(player, cityId) || city.isMilitiaOfCity(player, cityId));
    }

    /**
     * Supply one flag per waypoint in creation order, oldest first.
     * Clear excess active flags in place and return the changed indices newest first.
     * Reactivating a waypoint does not change its position in the registry.
     */
    public static int[] deactivateExcessTravelPoints(boolean[] active, int allowance)
    {
        if (allowance < 0)
        {
            throw new IllegalArgumentException("Negative travel point allowance");
        }
        int count = 0;
        for (boolean enabled : active)
        {
            if (enabled)
            {
                ++count;
            }
        }
        int[] changed = new int[Math.max(0, count - allowance)];
        int next = 0;
        for (int i = active.length - 1; i >= 0 && next < changed.length; --i)
        {
            if (active[i])
            {
                active[i] = false;
                changed[next++] = i;
            }
        }
        return changed;
    }
}
