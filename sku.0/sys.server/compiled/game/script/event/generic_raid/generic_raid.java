package script.event.generic_raid;

import script.dictionary;
import script.library.badge;
import script.library.city_raid;
import script.library.create;
import script.library.locations;
import script.library.utils;
import script.location;
import script.obj_id;
import script.string_id;

public class generic_raid extends script.base_script
{
    public generic_raid()
    {
    }
    public static final String DATATABLE = "datatables/event/generic_raid/city_data.iff";
    private static final String NASHAL = "@talus_region_names:nashal";
    private static final String SMUGGLER = "@endor_region_names:endor_smuggler_outpost";

    private String raidSetting(obj_id self) throws InterruptedException
    {
        String city = locations.getGuardSpawnerRegionName(getLocation(self));
        if (NASHAL.equals(city))
        {
            return "nashalAqualishRaid";
        }
        if (SMUGGLER.equals(city))
        {
            return "endorEwokRaid";
        }
        return "genericRaids";
    }

    private boolean raidsEnabled(obj_id self) throws InterruptedException
    {
        return "true".equals(getConfigSetting("EventTeam", raidSetting(self)));
    }
    public int OnInitialize(obj_id self) throws InterruptedException
    {
        city_raid.clearRaid(self);
        if (!raidsEnabled(self))
        {
            return SCRIPT_CONTINUE;
        }
        String myCity = locations.getGuardSpawnerRegionName(getLocation(self));
        if (myCity == null || myCity.equals(""))
        {
            return SCRIPT_CONTINUE;
        }
        if (!hasObjVar(self, "auto_invasion.reference_number"))
        {
            int numEntries = dataTableGetNumRows(DATATABLE);
            for (int i = 0; i < numEntries; i++)
            {
                if (dataTableGetString(DATATABLE, i, "CITY").equals(myCity))
                {
                    setObjVar(self, "auto_invasion.reference_number", i);
                }
            }
        }
        if (!hasObjVar(self, "auto_invasion.reference_number"))
        {
            return SCRIPT_CONTINUE;
        }
        int referenceNumber = getIntObjVar(self, "auto_invasion.reference_number");
        float minInvasionTime = dataTableGetFloat(DATATABLE, referenceNumber, "MINTIME");
        float timeChunkSize = dataTableGetFloat(DATATABLE, referenceNumber, "TIMECHUNKSIZE");
        int numTimeChunk = dataTableGetInt(DATATABLE, referenceNumber, "NUMTIMECHUNK");
        float rightNow = getGameTime();
        if (!hasObjVar(self, "auto_invasion.next_invasion_time"))
        {
            float nextInvasionTime = (rand(1, numTimeChunk) * timeChunkSize) + minInvasionTime + rightNow;
            setObjVar(self, "auto_invasion.next_invasion_time", nextInvasionTime);
        }
        setObjVar(self, "auto_invasion.invasion_active", 0);
        messageTo(self, "invasionTimerPing", null, 30, false);
        messageTo(self, "endInvasion", null, 1, false);
        return SCRIPT_CONTINUE;
    }
    public int invasionTimerPing(obj_id self, dictionary params) throws InterruptedException
    {
        if (!raidsEnabled(self))
        {
            return SCRIPT_CONTINUE;
        }
        int invasionActive = getIntObjVar(self, "auto_invasion.invasion_active");
        if (invasionActive == 1)
        {
            return SCRIPT_CONTINUE;
        }
        float nextInvasionTime = getFloatObjVar(self, "auto_invasion.next_invasion_time");
        if (getGameTime() > nextInvasionTime && invasionActive == 0)
        {
            if ("genericRaids".equals(raidSetting(self)) && rand(0, 100) < 50)
            {
                messageTo(self, "startCheerleaderEvent", null, 1, false);
            }
            else 
            {
                messageTo(self, "startInvasion", null, 1, false);
            }
            setObjVar(self, "auto_invasion.invasion_active", 1);
            return SCRIPT_CONTINUE;
        }
        else 
        {
            messageTo(self, "invasionTimerPing", null, 3600, false);
        }
        return SCRIPT_CONTINUE;
    }
    public int startInvasion(obj_id self, dictionary params) throws InterruptedException
    {
        if (!raidsEnabled(self))
        {
            // A queued start reserves the controller one second before the first wave is initialized.
            if (!hasObjVar(self, "auto_invasion.current_wave") && getIntObjVar(self, "auto_invasion.invasion_active") == 1)
            {
                setObjVar(self, "auto_invasion.invasion_active", 0);
            }
            return SCRIPT_CONTINUE;
        }
        if (!hasObjVar(self, "auto_invasion.reference_number"))
        {
            return SCRIPT_CONTINUE;
        }
        removeObjVar(self, "auto_invasion.next_invasion_time");
        int referenceNumber = getIntObjVar(self, "auto_invasion.reference_number");
        int numInvasions = dataTableGetInt(DATATABLE, referenceNumber, "NUMINV");
        int randInv = rand(1, numInvasions);
        String invasionTable = dataTableGetString(DATATABLE, referenceNumber, "INV" + randInv);
        if (invasionTable == null || invasionTable.equals(""))
        {
            return SCRIPT_CONTINUE;
        }
        String locTable = dataTableGetString(DATATABLE, referenceNumber, "LOCS");
        String destTable = dataTableGetString(DATATABLE, referenceNumber, "DEST");
        int locTableLength = dataTableGetNumRows(locTable);
        int destTableLength = dataTableGetNumRows(destTable);
        setObjVar(self, "auto_invasion.loc_table_length", locTableLength);
        setObjVar(self, "auto_invasion.dest_table_length", destTableLength);
        location loc = getLocation(self);
        for (int i = 0; i < locTableLength; i++)
        {
            loc.x = dataTableGetFloat(locTable, i, "SPAWN_X");
            loc.y = dataTableGetFloat(locTable, i, "SPAWN_Y");
            loc.z = dataTableGetFloat(locTable, i, "SPAWN_Z");
            setObjVar(self, "auto_invasion.spawn_loc_" + i, loc);
        }
        for (int i = 0; i < destTableLength; i++)
        {
            loc.x = dataTableGetFloat(destTable, i, "DEST_X");
            loc.y = dataTableGetFloat(destTable, i, "DEST_Y");
            loc.z = dataTableGetFloat(destTable, i, "DEST_Z");
            setObjVar(self, "auto_invasion.dest_off_" + i, dataTableGetFloat(destTable, i, "DEST_OFF"));
            setObjVar(self, "auto_invasion.spawn_dest_" + i, loc);
        }
        int maxWaves = dataTableGetInt(invasionTable, 0, "NUMWAVES");
        int spawnDelay = dataTableGetInt(invasionTable, 0, "SPAWNDELAY");
        int badgeAwarded = dataTableGetInt(invasionTable, 0, "BADGE");
        setObjVar(self, "auto_invasion.badge_awarded", badgeAwarded);
        setObjVar(self, "auto_invasion.spawn_delay", spawnDelay);
        setObjVar(self, "auto_invasion.invasion_table", invasionTable);
        setObjVar(self, "auto_invasion.max_waves", maxWaves);
        setObjVar(self, "auto_invasion.current_wave", 0);
        city_raid.beginRaid(self);
        setObjVar(self, "auto_invasion.spawn_number", 1);
        setObjVar(self, "auto_invasion.dest_table", destTable);
        messageTo(self, "launchWave", null, 1, false);
        return SCRIPT_CONTINUE;
    }
    public int launchWave(obj_id self, dictionary params) throws InterruptedException
    {
        int currentWave = getIntObjVar(self, "auto_invasion.current_wave");
        int maxWaves = getIntObjVar(self, "auto_invasion.max_waves");
        if (currentWave == maxWaves)
        {
            String invasionTable = getStringObjVar(self, "auto_invasion.invasion_table");
            String endMessage = dataTableGetString(invasionTable, 0, "SYSMESEND");
            announceStatusToPlayers(self, endMessage);
            messageTo(self, "endInvasion", null, 1, false);
            return SCRIPT_CONTINUE;
        }
        else if (currentWave == 0)
        {
            String invasionTable = getStringObjVar(self, "auto_invasion.invasion_table");
            String startMessage = dataTableGetString(invasionTable, 0, "SYSMESSTART");
            announceStatusToPlayers(self, startMessage);
            city_raid.announceStart(self, DATATABLE, invasionTable);
        }
        currentWave++;
        setObjVar(self, "auto_invasion.current_wave", currentWave);
        setObjVar(self, "auto_invasion.spawn_number", 1);
        setObjVar(self, "auto_invasion.done_spawning", 0);
        messageTo(self, "startSpawning", null, 1, false);
        return SCRIPT_CONTINUE;
    }
    // These tables specify the exact number of each template per wave.
    // A failed creation retries the same numbered slot.
    private int rosterRow(String table, int wave, int slot) throws InterruptedException
    {
        if (wave < 1 || wave > 4 || slot < 1 || slot > 19)
        {
            return -1;
        }
        String column = "WAVE_" + wave;
        int rows = dataTableGetNumRows(table);
        for (int row = 0; row < rows; row++)
        {
            slot -= dataTableGetInt(table, row, column);
            if (slot <= 0)
            {
                return row;
            }
        }
        return -1;
    }

    public int startSpawning(obj_id self, dictionary params) throws InterruptedException
    {
        String invasionTable = getStringObjVar(self, "auto_invasion.invasion_table");
        if (invasionTable.equals("null") || invasionTable.equals(""))
        {
            messageTo(self, "endInvasion", null, 1, false);
            return SCRIPT_CONTINUE;
        }
        if (getIntObjVar(self, "auto_invasion.done_spawning") == 1)
        {
            return SCRIPT_CONTINUE;
        }
        int spawnNum = getIntObjVar(self, "auto_invasion.spawn_number");
        int spawnDelay = dataTableGetInt(invasionTable, 0, "SPAWNDELAY");
        int maxWaveTimeMinutes = dataTableGetInt(invasionTable, 0, "MAXWAVETIME");
        int maxWaveTime = maxWaveTimeMinutes * 60;
        String script = dataTableGetString(invasionTable, 0, "SCRIPT");
        int locTableLength = getIntObjVar(self, "auto_invasion.loc_table_length") - 1;
        int locIndex = rand(0, locTableLength);
        location spawnLoc = getLocationObjVar(self, "auto_invasion.spawn_loc_" + locIndex);
        int destTableLength = getIntObjVar(self, "auto_invasion.dest_table_length") - 1;
        int destIndex = rand(0, destTableLength);
        location dest = getLocationObjVar(self, "auto_invasion.spawn_dest_" + destIndex);
        float destOff = getFloatObjVar(self, "auto_invasion.dest_off_" + destIndex);
        if (spawnLoc == null)
        {
            spawnLoc = getLocationObjVar(self, "auto_invasion.spawn_loc_0");
        }
        if (dest == null)
        {
            dest = getLocationObjVar(self, "auto_invasion.spawn_dest_0");
        }
        if (destOff == -1)
        {
            destOff = getFloatObjVar(self, "auto_invasion.dest_off_" + destIndex);
        }
        boolean fixedRoster = "datatables/event/generic_raid/nashal_aqualish.iff".equals(invasionTable)
            || "datatables/event/generic_raid/endor_ewok.iff".equals(invasionTable);
        int mobIndex = fixedRoster ? rosterRow(invasionTable, getIntObjVar(self, "auto_invasion.current_wave"), spawnNum) : 0;
        if (mobIndex < 0)
        {
            messageTo(self, "endInvasion", null, 1, false);
            return SCRIPT_CONTINUE;
        }
        String spawnType = dataTableGetString(invasionTable, mobIndex, "SPAWN");
        setObjVar(self, "test.spawnType", spawnType);
        // Keep normal template modifiers when they already yield the requested level.
        int level = fixedRoster ? dataTableGetInt(invasionTable, mobIndex, "LEVEL") : -1;
        obj_id spawn = level > 0 && level != create.calcCreatureLevel(spawnType)
            ? create.object(spawnType, spawnLoc, level) : create.object(spawnType, spawnLoc);
        if (isIdValid(spawn))
        {
            setObjVar(spawn, "auto_invasion.dest_offset", destOff);
            setObjVar(spawn, "auto_invasion.target", dest);
            setObjVar(spawn, "auto_invasion.my_number", spawnNum);
            setObjVar(spawn, "auto_invasion.mom", self);
            attachScript(spawn, script);
            setObjVar(self, "auto_invasion.spawn" + spawnNum, spawn);
            spawnNum++;
        }
        setObjVar(self, "auto_invasion.spawn_number", spawnNum);
        if (spawnNum > 19)
        {
            city_raid.armWaveTimeout(self, spawn, maxWaveTime);
            setObjVar(self, "auto_invasion.done_spawning", 1);
            return SCRIPT_CONTINUE;
        }
        messageTo(self, "startSpawning", null, spawnDelay, false);
        return SCRIPT_CONTINUE;
    }
    public int invaderDied(obj_id self, dictionary params) throws InterruptedException
    {
        return city_raid.invaderGone(self, params) ? launchWave(self, params) : SCRIPT_CONTINUE;
    }
    public int waveTimeLimitCheck(obj_id self, dictionary params) throws InterruptedException
    {
        return city_raid.expireWave(self, params) ? launchWave(self, params) : SCRIPT_CONTINUE;
    }
    public int endInvasion(obj_id self, dictionary params) throws InterruptedException
    {
        city_raid.clearRaid(self);
        setObjVar(self, "auto_invasion.invasion_active", 0);
        obj_id spawn;
        for (int i = 1; i <= 20; i++)
        {
            spawn = getObjIdObjVar(self, "auto_invasion.spawn" + i);
            if (isIdValid(spawn))
            {
                messageTo(spawn, "goDie", null, 1, false);
            }
            removeObjVar(self, "auto_invasion.spawn" + i);
        }
        int badgeAwarded = getIntObjVar(self, "auto_invasion.badge_awarded");
        String badgeName = getCollectionSlotName(badgeAwarded);
        if (badgeAwarded > 0 && badgeName != null && !badgeName.isEmpty() && !city_raid.isRaidAchievement(badgeName))
        {
            obj_id[] objPlayers = getPlayerCreaturesInRange(self, 255);
            if (objPlayers != null && objPlayers.length > 0)
            {
                for (obj_id objPlayer : objPlayers) {
                    badge.grantBadge(objPlayer, badgeName);
                }
            }
        }
        removeObjVar(self, "auto_invasion.spawn_delay");
        removeObjVar(self, "auto_invasion.max_waves");
        removeObjVar(self, "auto_invasion.current_wave");
        removeObjVar(self, "auto_invasion.spawn_number");
        removeObjVar(self, "auto_invasion.done_spawning");
        removeObjVar(self, "auto_invasion.number_dead");
        int referenceNumber = getIntObjVar(self, "auto_invasion.reference_number");
        float minInvasionTime = dataTableGetFloat(DATATABLE, referenceNumber, "MINTIME");
        float timeChunkSize = dataTableGetFloat(DATATABLE, referenceNumber, "TIMECHUNKSIZE");
        int numTimeChunk = dataTableGetInt(DATATABLE, referenceNumber, "NUMTIMECHUNK");
        float rightNow = getGameTime();
        if (!hasObjVar(self, "auto_invasion.next_invasion_time"))
        {
            float nextInvasionTime = (rand(1, numTimeChunk) * timeChunkSize) + minInvasionTime + rightNow;
            setObjVar(self, "auto_invasion.next_invasion_time", nextInvasionTime);
        }
        setObjVar(self, "auto_invasion.testing_multiplier", 1);
        messageTo(self, "invasionTimerPing", null, 2700, false);
        return SCRIPT_CONTINUE;
    }
    private void announceStatusToPlayers(obj_id self, String messageId) throws InterruptedException
    {
        obj_id[] objPlayers = getPlayerCreaturesInRange(self, 256.0f);
        if (objPlayers != null && objPlayers.length > 0)
        {
            string_id notice = messageId.startsWith("@") ? utils.unpackString(messageId) : new string_id("auto_invasion", messageId);
            for (obj_id objPlayer : objPlayers) {
                sendSystemMessage(objPlayer, notice);
            }
        }
    }
    public int OnHearSpeech(obj_id self, obj_id objSpeaker, String strText) throws InterruptedException
    {
        if (isGod(objSpeaker))
        {
            if ((toLower(strText)).startsWith("forcegenericraid"))
            {
                int invasionActive = getIntObjVar(self, "auto_invasion.invasion_active");
                if (invasionActive == 0 && raidsEnabled(self))
                {
                    messageTo(self, "startInvasion", null, 1, false);
                    setObjVar(self, "auto_invasion.invasion_active", 1);
                }
            }
            if ((toLower(strText)).startsWith("endinvasionnow"))
            {
                messageTo(self, "endInvasion", null, 1, false);
            }
        }
        return SCRIPT_CONTINUE;
    }
}
