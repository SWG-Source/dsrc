package script.library;

import script.dictionary;
import script.location;
import script.obj_id;

import java.util.ArrayList;

// Read the standings on the GCW master and send a separate, current-week
// snapshot to each registry. The three objects may run on different servers.
public class waypoint_travel extends script.base_script
{
    private static final String SNAPSHOT = "waypointTravel.awards";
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
        addGcw(self, cityList ? gcw_leaderboard.BOARD_CITY_REBEL : gcw_leaderboard.BOARD_GUILD_REBEL,
                100 - imperial, end, awards);
        dictionary result = new dictionary();
        result.put("end", end);
        result.put("cityList", cityList);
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
        if (!self.isAuthoritative())
            return;
        int now = getCalendarTime();
        int delay = gcw_leaderboard.getPeriodEndTime(gcw_leaderboard.getPeriodForTime(now)) - now;
        if (allowance(self, 0) < 0)
        {
            obj_id source = gcw_leaderboard.getMaster();
            if (registry(self, cityList) && isIdValid(source))
            {
                dictionary request = new dictionary();
                request.put("registryMaster", self);
                request.put("cityList", cityList);
                messageTo(source, "requestWaypointTravel", request, 0, false);
            }
            delay = Math.min(delay, 10);
        }
        if (!hasMessageTo(self, REFRESH))
            messageTo(self, REFRESH, null, delay, false);
    }

    public static void receive(obj_id self, boolean cityList, dictionary result) throws InterruptedException
    {
        if (!self.isAuthoritative() || !registry(self, cityList) ||
                result.getBoolean("cityList") != cityList || result.getInt("end") != boundary())
            return;
        if (utils.setScriptVar(self, SNAPSHOT, result))
            waypoint_registry.reconcile(self);
    }

    // -1 means unknown. Do not spend an expired grant or prune a list against
    // an incomplete snapshot. A complete but empty list really is zero.
    public static int allowance(obj_id self, int id) throws InterruptedException
    {
        dictionary snapshot = utils.getDictionaryScriptVar(self, SNAPSHOT);
        if (snapshot == null || snapshot.getInt("end") != boundary())
            return -1;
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
            // Registered ports include player camps only while a shuttle
            // beacon is active. Factional static-base beacons are separate.
            if (point == null || point.isEmpty() || point.contains("gcwstaticbase"))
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

    // Run on the player immediately before travel, never on the registry master.
    public static void travelTo(obj_id player, location target) throws InterruptedException
    {
        location origin = getWorldLocation(player);
        if (!allowed(origin) || !allowed(target) || combat.isInCombat(player) ||
                isDead(player) || isIncapacitated(player) || isIdValid(getMountId(player)) ||
                getState(player, STATE_RIDING_MOUNT) > 0 || isIdValid(space_transition.getContainingShip(player)))
        {
            sendSystemMessageTestingOnly(player, "You cannot use this travel point right now.");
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
