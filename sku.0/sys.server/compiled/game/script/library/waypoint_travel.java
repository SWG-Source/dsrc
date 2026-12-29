package script.library;

import script.dictionary;
import script.location;
import script.obj_id;

import java.util.ArrayList;

// Join two current-week snapshots on each registry master. The GCW and
// fishing objects may run on different servers and initialize in either order.
public class waypoint_travel extends script.base_script
{
    private static final String SNAPSHOT = "waypointTravel.gcwBoards";
    private static final String FISHING = "waypointTravel.fishing";
    private static final String PENDING = "waypointTravel.fishingRequest";
    private static final String CONTROL = "waypointTravel.imperial";
    private static final String CONTROL_END = "waypointTravel.controlEnd";
    public static final String REFRESH = "refreshWaypointTravel";

    public static int boundary() throws InterruptedException
    {
        return gcw_leaderboard.getPeriodEndTime(gcw_leaderboard.getCurrentPeriod() - 1);
    }

    // Sample the galaxy once at startup and once at each rollover. A score
    // change or a registry reopening midweek must not change the entitlement.
    public static void sampleControl(obj_id master) throws InterruptedException
    {
        int end = boundary();
        if (utils.getIntScriptVar(master, CONTROL_END) != end)
        {
            // The guild master supplies the score. Startup may still be registering
            // it, or the clock may have rolled between closeEndedPeriods and here.
            int period = getIntObjVar(master, gcw_leaderboard.OBJVAR_PERIOD);
            if (!isIdValid(getMasterGuildObject()) || gcw_leaderboard.getPeriodEndTime(period - 1) != end)
                return;
            int imperial = getGcwGroupImperialScorePercentile("galaxy");
            if (imperial >= 0 && imperial <= 100 && utils.setScriptVar(master, CONTROL, imperial))
                utils.setScriptVar(master, CONTROL_END, end);
        }
    }

    static int gcwPoints(int place, int control, int end)
    {
        if (place < 1 || place > gcw_leaderboard.DISPLAY_ENTITIES)
            return 0;
        boolean expanded = end >= gcw_leaderboard.PLACES_6_TO_10_FIRST_PERIOD_END;
        if (place > gcw_leaderboard.ENTITY_WINNERS)
            return expanded && control >= 51 ? 1 : 0;
        return (place <= 2 ? 2 : 1) + (expanded && control >= 70 ? 1 : 0);
    }

    // Each occurrence represents one point. Never read a live or older board.
    private static void addGcw(obj_id master, int board, int control, int end,
                               ArrayList<Integer> awards) throws InterruptedException
    {
        int slot = gcw_leaderboard.SLOT_PREVIOUS;
        if (getIntObjVar(master, gcw_leaderboard.slotEndVar(slot)) != end)
            return;
        String[] ids = gcw_leaderboard.getIds(master, slot, board);
        int shown = gcw_leaderboard.getShownCount(master, board, slot);
        for (int i = 0; i < Math.min(ids.length, shown); ++i)
        {
            int id = utils.stringToInt(ids[i]);
            int count = gcwPoints(i + 1, control, end);
            for (int j = 0; id > 0 && j < count; ++j)
                awards.add(id);
        }
    }

    private static boolean registry(obj_id target, boolean cityList)
    {
        return isIdValid(target) && target == (cityList ? getMasterCityObject() : getMasterGuildObject());
    }

    public static void collectGcw(obj_id self, dictionary request) throws InterruptedException
    {
        boolean cityList = request.getBoolean("cityList");
        obj_id target = request.getObjId("registryMaster");
        if (!self.isAuthoritative() || self != gcw_leaderboard.getMaster() ||
                !registry(target, cityList))
            return;
        int end = utils.getIntScriptVar(self, CONTROL_END);
        if (end != boundary())
            return;
        int imperial = utils.getIntScriptVar(self, CONTROL);
        ArrayList<Integer> awards = new ArrayList<>();
        addGcw(self, cityList ? gcw_leaderboard.BOARD_CITY_IMPERIAL : gcw_leaderboard.BOARD_GUILD_IMPERIAL,
                imperial, end, awards);
        // Keep each board's original ranks and point multiplicity. Only the
        // registry authority can read the faction history at the cutoff.
        int imperialCount = awards.size();
        addGcw(self, cityList ? gcw_leaderboard.BOARD_CITY_REBEL : gcw_leaderboard.BOARD_GUILD_REBEL,
                100 - imperial, end, awards);
        dictionary result = new dictionary();
        result.put("end", end);
        result.put("cityList", cityList);
        result.put("imperialCount", imperialCount);
        result.put("rebelCount", awards.size() - imperialCount);
        if (!awards.isEmpty())
        {
            int[] ids = new int[awards.size()];
            for (int i = 0; i < ids.length; ++i)
                ids[i] = awards.get(i);
            result.put("awards", ids);
        }
        messageTo(target, "receiveWaypointTravel", result, 0, false);
    }

    // Non-persistent messages and script vars force a fresh sample on restart.
    public static void refresh(obj_id self, boolean cityList) throws InterruptedException
    {
        refresh(self, cityList, null);
    }

    public static void refresh(obj_id self, boolean cityList, dictionary timer) throws InterruptedException
    {
        if (!self.isAuthoritative())
            return;
        int now = getCalendarTime();
        int delay = gcw_leaderboard.getPeriodEndTime(gcw_leaderboard.getPeriodForTime(now)) - now;
        int end = boundary();
        boolean needGcw = current(self, SNAPSHOT, end) == null;
        boolean needFishing = current(self, FISHING, end) == null;
        if (needGcw)
        {
            obj_id source = gcw_leaderboard.getMaster();
            if (registry(self, cityList) && isIdValid(source))
            {
                dictionary request = new dictionary();
                request.put("registryMaster", self);
                request.put("cityList", cityList);
                messageTo(source, "requestWaypointTravel", request, 0, false);
            }
        }
        dictionary retry = null;
        if (needFishing && registry(self, cityList))
        {
            obj_id source = fishing.getMasterFishingObject();
            // A retry must not invalidate a valid response still in flight.
            // A fresh refresh, a new provider or a new week starts a new request.
            int pending = utils.getIntScriptVar(self, PENDING);
            boolean repeat = timer != null && pending > 0 && timer.getInt("requestId") == pending &&
                    timer.getInt("end") == end && timer.getObjId("source") == source;
            if (isIdValid(source) && (repeat || utils.setScriptVar(self, PENDING, now)))
            {
                int requestId = repeat ? pending : now;
                retry = new dictionary();
                retry.put("requestId", requestId);
                retry.put("end", end);
                retry.put("source", source);
                dictionary request = new dictionary();
                request.put("requester", self);
                request.put("requestId", requestId);
                request.put("cityList", cityList);
                request.put("end", end);
                messageTo(source, "requestFishingTravel", request, 0, false);
            }
        }
        if (needGcw || needFishing)
            delay = Math.min(delay, 10);
        if (!hasMessageTo(self, REFRESH))
            messageTo(self, REFRESH, retry, delay, false);
    }

    public static void receive(obj_id self, boolean cityList, dictionary result) throws InterruptedException
    {
        if (!self.isAuthoritative() || !registry(self, cityList) ||
                result.getBoolean("cityList") != cityList || result.getInt("end") != boundary())
            return;
        // Never consume a combined (pre-split) award list or a partial reply.
        int[] awards = result.getIntArray("awards");
        int size = awards == null ? 0 : awards.length;
        if (!result.containsKey("imperialCount") || !result.containsKey("rebelCount") ||
                result.getInt("imperialCount") < 0 || result.getInt("imperialCount") > size ||
                result.getInt("rebelCount") != size - result.getInt("imperialCount"))
            return;
        if (utils.setScriptVar(self, SNAPSHOT, result) && current(self, FISHING, result.getInt("end")) != null)
            waypoint_registry.reconcile(self);
    }

    public static void receiveFishing(obj_id self, boolean cityList, dictionary result) throws InterruptedException
    {
        int end = boundary();
        if (!self.isAuthoritative() || !registry(self, cityList) || result.getObjId("requester") != self ||
                !result.containsKey("cityList") || result.getBoolean("cityList") != cityList ||
                !isIdValid(result.getObjId("source")) || result.getObjId("source") != fishing.getMasterFishingObject() ||
                result.getInt("end") != end || result.getInt("requestId") <= 0 ||
                result.getInt("requestId") != utils.getIntScriptVar(self, PENDING) ||
                !result.containsKey("count") || !result.containsKey("winnerCount") || current(self, FISHING, end) != null)
            return;
        int[] ids = result.getIntArray("awards");
        int[] winners = result.getIntArray("winners");
        if ((ids == null ? 0 : ids.length) != result.getInt("count") ||
                (winners == null ? 0 : winners.length) != result.getInt("winnerCount"))
            return;
        if (utils.setScriptVar(self, FISHING, result))
        {
            utils.removeScriptVar(self, PENDING);
            if (current(self, SNAPSHOT, end) != null)
                waypoint_registry.reconcile(self);
        }
    }

    private static dictionary current(obj_id self, String key, int end) throws InterruptedException
    {
        dictionary snapshot = utils.getDictionaryScriptVar(self, key);
        return snapshot != null && snapshot.getInt("end") == end ? snapshot : null;
    }

    // Wait for both complete sources before pruning. A verified empty list
    // really contributes zero, even if it previously held active points.
    public static int allowance(obj_id self, int id) throws InterruptedException
    {
        int end = boundary();
        dictionary gcw = current(self, SNAPSHOT, end);
        dictionary fish = current(self, FISHING, end);
        if (gcw == null || fish == null)
            return -1;
        int points = count(fish, id);
        // A reused registry ID cannot inherit either leaderboard's points.
        // Record and ELUSIVE points already reflect the sampled roster.
        if (id <= 0 || !waypoint_registry.eligibleForGcw(self, id, end))
            return points;
        int ranked = rankedPoints(self, gcw, id, end);
        if (ranked < 0)
            return -1;
        points += ranked;
        int[] winners = fish.getIntArray("winners");
        if (winners != null)
        {
            for (int winner : winners)
            {
                if (winner == id && (!fish.getBoolean("cityList") || cityGetCreationTime(id) < end - fishing_leaderboard.WEEK))
                    return points + 1;
            }
        }
        return points;
    }

    private static int rankedPoints(obj_id self, dictionary gcw, int id, int end) throws InterruptedException
    {
        int[] awards = gcw.getIntArray("awards");
        if (awards == null)
            return 0;
        int split = gcw.getInt("imperialCount");
        int imperial = 0, rebel = 0;
        for (int i = 0; i < awards.length; ++i)
        {
            if (awards[i] != id)
                continue;
            if (i < split)
                ++imperial;
            else
                ++rebel;
        }
        if (imperial == 0 && rebel == 0)
            return 0;

        // WaypointTravel.h records [last change's week boundary, alignment
        // at that boundary, current alignment] on the authoritative master.
        int[] saved = getIntArrayObjVar(self, "waypointRegistry." + id + ".gcwFaction");
        int faction;
        if (saved != null && saved.length == 3)
            faction = saved[0] == end ? saved[1] : saved[2];
        else if (gcw.getBoolean("cityList"))
        {
            if (!cityExists(id))
                return 0;
            faction = cityGetFaction(id);
            // On first startup a hall may not yet have restored its alignment.
            // Defer only this city, so its existing designations are not lost.
            if (faction == 0 && isIdValid(cityGetCityHall(id)))
                return -1;
        }
        else
            faction = guildGetCurrentFaction(id);
        if (faction == gcw_leaderboard.FACTION_HASH_IMPERIAL)
            return imperial;
        if (faction == gcw_leaderboard.FACTION_HASH_REBEL)
            return rebel;
        return 0;
    }

    private static int count(dictionary snapshot, int id) throws InterruptedException
    {
        int[] awards = snapshot.getIntArray("awards");
        int points = 0;
        if (id > 0 && awards != null)
            for (int recipient : awards)
                if (recipient == id)
                    ++points;
        return points;
    }

    public static boolean allowed(location loc)
    {
        if (loc == null || loc.area == null || !Float.isFinite(loc.x) ||
                !Float.isFinite(loc.y) || !Float.isFinite(loc.z))
            return false;
        switch (loc.area)
        {
            case "yavin4": case "tatooine": case "talus": case "rori": case "naboo":
            case "lok": case "kashyyyk_dead_forest": case "kashyyyk_main":
            case "kashyyyk_hunting": case "endor": case "dathomir": case "dantooine": case "corellia":
                return true;
            case "mustafar":
                // GroupPickupPoint.cpp uses integer world coordinates and the
                // public Mustafar rectangle from areas_mustafar.tab.
                int x = (int)loc.x, z = (int)loc.z;
                return x >= -6880 && x <= 1120 && z >= -1024 && z <= 6976;
            default:
                return false;
        }
    }

    // Use the same guarded entrances as group pickup in CommandCppFuncs.cpp.
    // An offworld traveler cannot bypass Kashyyyk's subzone access requirements.
    static location arrivalZone(location origin, location target)
    {
        if (!origin.area.equals(target.area))
        {
            if ("kashyyyk_hunting".equals(target.area))
                return new location(190, 20, -430, "kashyyyk_main");
            if ("kashyyyk_dead_forest".equals(target.area))
                return new location(-745, 18, 256, "kashyyyk_main");
        }
        return target;
    }

    static String nearest(obj_id player, location target) throws InterruptedException
    {
        String[] points = getPlanetTravelPoints(target.area);
        if (points == null)
            return null;
        String best = null;
        float distance = Float.POSITIVE_INFINITY;
        for (String point : points)
        {
            // City and camp names can contain the same text as a static
            // beacon. Exclude the GCW string IDs and their bare keys only.
            if (point == null || point.isEmpty())
                continue;
            String key = point.startsWith("@gcw:") ? point.substring(5) : point;
            if (key.equals("gcwstaticbaserebel") || key.equals("gcwstaticbaseimperial"))
                continue;
            location loc = getPlanetTravelPointLocation(target.area, point);
            if (loc == null || isIdValid(loc.cell))
                continue;
            loc.area = target.area;
            if (!allowed(loc))
                continue;
            float x = loc.x - target.x, y = loc.y - target.y, z = loc.z - target.z;
            float d = x * x + y * y + z * z;
            if (d < distance && !city.isCityBanned(player, getCityAtLocation(loc, 0)))
            {
                best = point;
                distance = d;
            }
        }
        return best;
    }

    static final String TRAVEL_UNAVAILABLE = "You cannot use this travel point right now.";

    // Check on the player both when choosing travel and when the master replies.
    static boolean canDepart(obj_id player, location origin) throws InterruptedException
    {
        return allowed(origin) && !combat.isInCombat(player) && !isDead(player) &&
                !isIncapacitated(player) && !isIdValid(getMountId(player)) &&
                getState(player, STATE_RIDING_MOUNT) <= 0 && !isIdValid(space_transition.getContainingShip(player));
    }

    public static void travelTo(obj_id player, location target) throws InterruptedException
    {
        location origin = getWorldLocation(player);
        if (!allowed(target) || !canDepart(player, origin))
        {
            sendSystemMessageTestingOnly(player, TRAVEL_UNAVAILABLE);
            return;
        }
        if (travel.isTravelBlocked(player, false))
            return;
        if (callable.hasAnyCallable(player))
        {
            sendSystemMessage(player, new script.string_id("beast", "beast_cant_travel"));
            return;
        }
        if ("mustafar".equals(target.area) && !features.hasMustafarExpansionRetail(player))
        {
            sendSystemMessage(player, travel.SID_MUSTAFAR_UNAUTHORIZED);
            return;
        }
        if (target.area.startsWith("kashyyyk_") && !features.hasEpisode3Expansion(player))
        {
            sendSystemMessage(player, travel.SID_KASHYYYK_UNAUTHORIZED);
            return;
        }
        location destination = arrivalZone(origin, target);
        String port = nearest(player, destination);
        // Free pickup uses no ticket, bank debit or paid-travel completion event.
        if (port == null || !travel.movePlayerToDestination(player, destination.area, port, true))
            sendSystemMessageTestingOnly(player, "No usable shuttle or starport was found near this travel point.");
    }
}
