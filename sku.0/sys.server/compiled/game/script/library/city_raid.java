package script.library;

import script.dictionary;
import script.obj_id;
import script.string_id;

import java.util.Arrays;
import java.util.LinkedHashSet;

public class city_raid extends script.base_script
{
    public static void announceStart(obj_id controller, String cityTable, String raidTable) throws InterruptedException
    {
        int row = getIntObjVar(controller, "auto_invasion.reference_number");
        string_id city = utils.unpackString(dataTableGetString(cityTable, row, "CITY"));
        string_id attacker = utils.unpackString(dataTableGetString(raidTable, 0, "ATTACKER"));
        if (city == null || attacker == null)
        {
            return;
        }
        String planet = localize(new string_id("planet_n", getLocation(controller).area));
        String message = localize(attacker) + " raid - " + localize(city) + " (" + planet + ")";
        // The parity client strips this broadcast marker and routes the text to its GCW channel.
        chatSendToRoom(getGameChatCode() + "." + getGalaxyName() + ".system", "[GCW BASE] " + message, null);
    }

    public static final String DEFENDED_RAID = "eow_neutral_1";
    private static final String CONTRIBUTORS = "cityRaid.contributors";

    // These slots use the contribution and defender rules, never the table's proximity award.
    public static boolean isRaidAchievement(String badgeName)
    {
        return DEFENDED_RAID.equals(badgeName) || "eow_rebel_2".equals(badgeName) || "eow_imperial_2".equals(badgeName);
    }

    private static boolean isFactionRaid(obj_id controller) throws InterruptedException
    {
        if (!hasScript(controller, "event.gcwraids.gcwraid"))
        {
            return false;
        }
        String table = getStringObjVar(controller, "auto_invasion.invasion_table");
        if (table == null || table.isEmpty())
        {
            return false;
        }
        String attacker = dataTableGetString(table, 0, "ATTACKER");
        return "@faction/faction_names:imperial".equals(attacker) || "@faction/faction_names:rebel".equals(attacker);
    }

    // A roster belongs to one running raid, across all of its waves. Absent
    // means the raid has reset or an invader expired without a confirmed kill.
    public static void beginRaid(obj_id controller) throws InterruptedException
    {
        utils.setScriptVar(controller, CONTRIBUTORS, new obj_id[0]);
    }

    public static void clearRaid(obj_id controller) throws InterruptedException
    {
        utils.removeScriptVar(controller, CONTRIBUTORS);
    }

    private static void recordDefeat(obj_id controller, dictionary params) throws InterruptedException
    {
        obj_id[] prior = utils.getObjIdArrayScriptVar(controller, CONTRIBUTORS);
        if (prior == null)
        {
            return;
        }
        if (!params.getBoolean("defeated"))
        {
            clearRaid(controller);
            return;
        }
        obj_id[] players = params.getObjIdArray("contributors");
        if (players != null && players.length > 0)
        {
            LinkedHashSet<obj_id> roster = new LinkedHashSet<>(Arrays.asList(prior));
            roster.addAll(Arrays.asList(players));
            utils.setScriptVar(controller, CONTRIBUTORS, roster.toArray(new obj_id[0]));
        }
    }

    private static void completeRaid(obj_id controller) throws InterruptedException
    {
        obj_id[] players = utils.getObjIdArrayScriptVar(controller, CONTRIBUTORS);
        clearRaid(controller);
        if (players == null || !isFactionRaid(controller))
        {
            return;
        }
        for (obj_id player : players)
        {
            if (isIdValid(player))
            {
                // The contributor can be on another game server by the last wave.
                messageTo(player, "creditCompletedCityRaid", null, 0.0f, false);
            }
        }
    }

    // Older timers can outlive a cleared wave, even into a later raid with the same wave number.
    private static final String LAST_SPAWN = "cityRaid.lastSpawn";

    public static void armWaveTimeout(obj_id controller, obj_id lastSpawn, int seconds) throws InterruptedException
    {
        utils.setScriptVar(controller, LAST_SPAWN, lastSpawn.getValue());
        dictionary timer = new dictionary();
        timer.put("lastSpawn", lastSpawn.getValue());
        messageTo(controller, "waveTimeLimitCheck", timer, seconds, false);
    }

    public static boolean invaderGone(obj_id controller, dictionary params) throws InterruptedException
    {
        String slot = "auto_invasion.spawn" + params.getInt("myNumber");
        obj_id tracked = getObjIdObjVar(controller, slot);
        // Compare identities even when the destroyed object is no longer loaded.
        if (tracked == null || tracked.getValue() != params.getLong("deadGuy"))
        {
            return false;
        }
        removeObjVar(controller, slot);
        if (getIntObjVar(controller, "auto_invasion.invasion_active") != 1)
        {
            return false;
        }
        // A kill can precede the last spawn of this wave.
        recordDefeat(controller, params);
        if (getIntObjVar(controller, "auto_invasion.done_spawning") != 1)
        {
            return false;
        }
        int nextSlot = getIntObjVar(controller, "auto_invasion.spawn_number");
        for (int i = 1; i < nextSlot; i++)
        {
            if (hasObjVar(controller, "auto_invasion.spawn" + i))
            {
                return false;
            }
        }
        utils.removeScriptVar(controller, LAST_SPAWN);
        // Only the final verified removal can complete the raid. endInvasion
        // also runs during initialization, administrative stops and errors.
        int waves = getIntObjVar(controller, "auto_invasion.max_waves");
        if (waves > 0 && getIntObjVar(controller, "auto_invasion.current_wave") == waves)
        {
            completeRaid(controller);
        }
        return true;
    }

    public static boolean expireWave(obj_id controller, dictionary timer) throws InterruptedException
    {
        if (getIntObjVar(controller, "auto_invasion.invasion_active") != 1 ||
            getIntObjVar(controller, "auto_invasion.done_spawning") != 1 ||
            !utils.hasScriptVar(controller, LAST_SPAWN) ||
            utils.getLongScriptVar(controller, LAST_SPAWN) != timer.getLong("lastSpawn"))
        {
            return false;
        }
        int nextSlot = getIntObjVar(controller, "auto_invasion.spawn_number");
        boolean pending = false;
        for (int i = 1; i < nextSlot; i++)
        {
            String slot = "auto_invasion.spawn" + i;
            if (!hasObjVar(controller, slot))
            {
                continue;
            }
            obj_id spawn = getObjIdObjVar(controller, slot);
            if (isIdValid(spawn))
            {
                // A remote invader may not be visible here. Only release its slot on
                // destruction or failed delivery. goDie leaves lootable corpses intact.
                dictionary request = new dictionary();
                request.put("myNumber", i);
                request.put("deadGuy", spawn.getValue());
                if (messageTo(spawn, "goDie", request, 1, false, controller, "invaderDied"))
                {
                    pending = true;
                    continue;
                }
            }
            // Failed delivery can advance the wave but cannot prove defeat.
            clearRaid(controller);
            removeObjVar(controller, slot);
        }
        if (pending)
        {
            // Destruction normally advances the wave. Recheck if a callback is lost.
            messageTo(controller, "waveTimeLimitCheck", timer, Math.max(1, getIntObjVar(controller, "auto_invasion.spawn_delay")), false);
            return false;
        }
        utils.removeScriptVar(controller, LAST_SPAWN);
        return true;
    }
}
