package script.library;

import script.dictionary;
import script.location;
import script.obj_id;
import script.obj_var_list;
import script.string_id;

import java.util.Arrays;

public class waypoint_registry extends script.base_script
{
    private static final int CAPACITY = 25;
    private static final String ROOT = "waypointRegistry";
    public static final String PAGES = "waypointRegistryPages";
    private static final String LIST = "list";
    private static final String ADD = "add";
    private static final String REMOVE = "remove";
    private static final String COPY = "copy";
    private static final String ACTIVATE = "activate";
    private static final String DEACTIVATE = "deactivate";
    private static final String TRAVEL = "travel";
    private static final int ACTIVATION_DELAY = 60;
    private static final String REOPEN = "Travel privileges have changed. Reopen the registry.";

    // Numeric IDs can be reused after a restart. Stamp creation only, never
    // a rename, leadership change or first visit to an existing registry.
    public static void founded(obj_id master, int id) throws InterruptedException
    {
        if (id > 0 && !setObjVar(master, ROOT + "." + id + ".founded", gcw_leaderboard.getCurrentPeriod()))
            CustomerServiceLog("waypoint_registry", "Cannot record founding period for " + id);
    }

    static boolean eligibleForGcw(obj_id master, int id, int end) throws InterruptedException
    {
        // As in trackMembership, members first contribute in the period
        // following creation. A preceding score belongs to the old registry.
        int founded = getIntObjVar(master, ROOT + "." + id + ".founded");
        return founded <= 0 || founded < gcw_leaderboard.getPeriodForTime(end) - 1;
    }

    private static int registryId(obj_id player, boolean cityList) throws InterruptedException
    {
        if (cityList)
        {
            int id = getCitizenOfCityId(player);
            if (id > 0)
                return id;
            // The mayor is not necessarily in the ordinary citizen roster.
            int[] cities = getAllCityIds();
            if (cities == null)
                return 0;
            for (int candidate : cities)
                if (cityGetLeader(candidate) == player)
                    return candidate;
            return 0;
        }
        return getGuildId(player);
    }

    private static obj_id master(boolean cityList)
    {
        return cityList ? getMasterCityObject() : getMasterGuildObject();
    }

    private static boolean member(obj_id player, int id, boolean cityList) throws InterruptedException
    {
        if (!isIdValid(player) || id <= 0)
            return false;
        if (cityList)
            return cityExists(id) && (city.isTheCityMayor(player, id) || city.isCitizenOfCity(player, id));
        return guildExists(id) && guildGetCountMembersOnly(id) >= 10 &&
                (guildGetLeader(id) == player || (guildGetMemberPermissions(id, player) & guild.GUILD_PERMISSION_MEMBER) != 0);
    }

    private static boolean admin(obj_id player, int id, boolean cityList) throws InterruptedException
    {
        return cityList ? waypoint_registry_rules.canAdministerCity(id, player)
                        : waypoint_registry_rules.canAdministerGuild(id, player);
    }

    // The radial action supplies just the waypoint ID. Resolve all data from the
    // caller's personal datapad, never from a global waypoint lookup alone.
    public static void open(obj_id player, boolean cityList, String params) throws InterruptedException
    {
        int id = registryId(player, cityList);
        if (!member(player, id, cityList))
        {
            sendSystemMessageTestingOnly(player, cityList ? "You must belong to a player city." :
                    "Guild waypoints require a guild with at least 10 members.");
            return;
        }
        String requested = params == null ? "" : params.trim();
        dictionary request = new dictionary();
        if (!requested.isEmpty())
        {
            if (!admin(player, id, cityList))
                return;
            obj_id[] own = getWaypointsInDatapad(player);
            if (own == null)
                return;
            obj_id found = null;
            for (obj_id point : own)
                if (isIdValid(point) && requested.equals(Long.toString(point.getValue())))
                {
                    found = point;
                    break;
                }
            if (found == null)
                return;
            location loc = getWaypointLocation(found);
            String name = getWaypointName(found);
            if (loc == null || loc.area == null || name == null)
                return;
            request.put("location", loc);
            request.put("name", name);
        }
        request.put("actor", player);
        request.put("registry", id);
        request.put("action", requested.isEmpty() ? LIST : ADD);
        messageTo(master(cityList), "requestWaypointRegistry", request, 0, false);
    }

    // Store the registry-wide earliest activation time and then the active
    // waypoint serials in creation order. Both change in one persistent write.
    private static int[] travelState(obj_id self, String root) throws InterruptedException
    {
        int[] state = getIntArrayObjVar(self, root + "travel");
        return state == null || state.length == 0 ? new int[] {0} : state;
    }

    private static boolean active(int[] state, int serial)
    {
        return Arrays.binarySearch(state, 1, state.length, serial) >= 0;
    }

    private static boolean saveTravel(obj_id self, String root, int[] order, int[] state,
                                      int serial, boolean enable, int limit) throws InterruptedException
    {
        boolean[] flags = new boolean[order.length];
        for (int i = 0; i < order.length; ++i)
            flags[i] = order[i] == serial ? enable : active(state, order[i]);
        if (limit >= 0)
            waypoint_registry_rules.deactivateExcessTravelPoints(flags, limit);
        int[] next = new int[order.length + 1];
        next[0] = enable ? state[0] : getCalendarTime() + ACTIVATION_DELAY;
        int count = 1;
        for (int i = 0; i < order.length; ++i)
            if (flags[i])
                next[count++] = order[i];
        return setObjVar(self, root + "travel", Arrays.copyOf(next, count));
    }

    // Prune active flags even if nobody opens a registry during a losing week.
    // Keep the actual waypoints, their creation order and all other perks.
    static void reconcile(obj_id self) throws InterruptedException
    {
        obj_var_list registries = getObjVarList(self, ROOT);
        if (registries == null)
            return;
        for (int i = registries.getNumItems() - 1; i >= 0; --i)
        {
            int id = utils.stringToInt(registries.getObjVar(i).getName());
            String root = ROOT + "." + id + ".";
            int[] state = travelState(self, root);
            int limit = waypoint_travel.allowance(self, id);
            if (limit < 0 || state.length - 1 <= limit)
                continue;
            int[] order = getIntArrayObjVar(self, root + "order");
            if (order != null)
                saveTravel(self, root, order, state, 0, false, limit);
        }
    }

    // Only the authoritative master writes the list. Keep creation order and
    // stable row IDs so a stale page cannot operate on a replacement entry.
    public static void handle(obj_id self, boolean cityList, dictionary request) throws InterruptedException
    {
        int id = request.getInt("registry");
        obj_id actor = request.getObjId("actor");
        if (!self.isAuthoritative() || self != master(cityList) || !member(actor, id, cityList))
            return;
        String root = ROOT + "." + id + ".";
        int[] order = getIntArrayObjVar(self, root + "order");
        if (order == null)
            order = new int[0];
        String action = request.getString("action");
        int end = waypoint_travel.boundary();
        int limit = waypoint_travel.allowance(self, id);
        if (limit < 0 && !hasMessageTo(self, waypoint_travel.REFRESH))
            waypoint_travel.refresh(self, cityList);
        int[] state = travelState(self, root);
        if (limit >= 0 && state.length - 1 > limit)
        {
            if (!saveTravel(self, root, order, state, 0, false, limit))
                return;
            state = travelState(self, root);
        }
        dictionary reply = new dictionary();
        reply.put("registry", id);
        reply.put("cityList", cityList);
        reply.put("action", action);
        // A choice sent before Thursday's cutoff can reach the master after
        // the new awards arrive. Never apply the old choice to the new week.
        if ((TRAVEL.equals(action) || ACTIVATE.equals(action) || DEACTIVATE.equals(action)) &&
                request.getInt("end") != end)
        {
            reply.put("error", REOPEN);
        }
        else if (LIST.equals(action))
        {
            // Keep stored designations until both award sources have answered.
            // Pending points are not available for use in the current list.
            if (limit < 0)
                state = new int[] {state[0]};
            reply.put("end", end);
            reply.put("limit", limit);
            reply.put("travel", state);
            if (order.length > 0)
            {
                String[] rows = new String[order.length];
                for (int i = 0; i < order.length; ++i)
                {
                    String path = root + order[i];
                    location loc = getLocationObjVar(self, path + ".location");
                    String name = getStringObjVar(self, path + ".name");
                    if (loc == null || name == null)
                        return;
                    rows[i] = (active(state, order[i]) ? "[Travel] " : "") +
                            name + " (" + loc.area + ", " + (int)loc.x + ", " + (int)loc.z + ")";
                }
                reply.put("rows", rows);
                reply.put("order", order);
            }
        }
        else if (ADD.equals(action))
        {
            if (!admin(actor, id, cityList))
                return;
            if (order.length >= CAPACITY)
            {
                reply.put("full", true);
            }
            else
            {
                String name = request.getString("name");
                location loc = request.getLocation("location");
                int serial = getIntObjVar(self, "waypointRegistrySerial") + 1;
                if (name == null || loc == null || serial <= 0)
                    return;
                String path = root + serial;
                int[] next = Arrays.copyOf(order, order.length + 1);
                next[order.length] = serial;
                if (!setObjVar(self, "waypointRegistrySerial", serial) ||
                    !setObjVar(self, path + ".name", name) ||
                    !setObjVar(self, path + ".location", loc) ||
                    !setObjVar(self, root + "order", next))
                {
                    removeObjVar(self, path);
                    return;
                }
                reply.put("name", name);
            }
        }
        else
        {
            int serial = request.getInt("serial");
            int index = Arrays.binarySearch(order, serial);
            if (index < 0)
                return;
            String path = root + serial;
            String name = getStringObjVar(self, path + ".name");
            if (name == null)
                return;
            reply.put("name", name);
            boolean enabled = active(state, serial);
            if (REMOVE.equals(action) && admin(actor, id, cityList))
            {
                if (enabled && !saveTravel(self, root, order, state, serial, false, -1))
                    return;
                int[] next = Arrays.copyOf(order, order.length - 1);
                System.arraycopy(order, index + 1, next, index, next.length - index);
                if (next.length == 0)
                    removeObjVar(self, root + "order");
                else if (!setObjVar(self, root + "order", next))
                    return;
                removeObjVar(self, path);
            }
            else if (ACTIVATE.equals(action) || DEACTIVATE.equals(action))
            {
                if (!admin(actor, id, cityList))
                    return;
                boolean enable = ACTIVATE.equals(action);
                int wait = state[0] - getCalendarTime();
                if (enable == enabled)
                    reply.put("error", "The travel point has already changed. Reopen the registry.");
                else if (enable && !waypoint_travel.allowed(getLocationObjVar(self, path + ".location")))
                    reply.put("error", "Travel points cannot be designated in that area.");
                else if (enable && limit < 0)
                    reply.put("error", "Travel privileges are being updated. Try again shortly.");
                else if (enable && state.length - 1 >= limit)
                    reply.put("error", "No travel points are available.");
                else if (enable && wait > 0)
                    reply.put("error", "Wait " + wait + (wait == 1 ? " second" : " seconds") +
                            " before activating another travel point.");
                else if (!saveTravel(self, root, order, state, serial, enable, -1))
                    return;
            }
            else if (COPY.equals(action) || TRAVEL.equals(action))
            {
                location loc = getLocationObjVar(self, path + ".location");
                if (loc == null)
                    return;
                if (TRAVEL.equals(action))
                {
                    if (!enabled || limit <= 0)
                        reply.put("error", "This travel point is no longer available.");
                    reply.put("end", end);
                }
                reply.put("location", loc);
            }
            else
                return;
        }
        messageTo(actor, "receiveWaypointRegistry", reply, 0, false);
    }

    public static void receive(obj_id player, dictionary reply) throws InterruptedException
    {
        int id = reply.getInt("registry");
        boolean cityList = reply.getBoolean("cityList");
        if (!member(player, id, cityList) || registryId(player, cityList) != id)
            return;
        String action = reply.getString("action");
        if (reply.containsKey("error"))
        {
            sendSystemMessageTestingOnly(player, reply.getString("error"));
            return;
        }
        if ((LIST.equals(action) || TRAVEL.equals(action)) && expired(player, reply))
            return;
        if (TRAVEL.equals(action))
        {
            if (player.isAuthoritative() && isPlayerConnected(player))
                waypoint_travel.travelTo(player, reply.getLocation("location"));
            return;
        }
        String kind = cityList ? "city" : "guild";
        String group = cityList ? cityGetName(id) : guildGetName(id);
        if (LIST.equals(action))
        {
            String title = cityList ? "City Waypoints" : "Guild Waypoints";
            int[] order = reply.getIntArray("order");
            int[] travel = reply.getIntArray("travel");
            int limit = reply.getInt("limit");
            String status = limit < 0 ? "Travel privileges updating" :
                    "Travel points " + (travel.length - 1) + "/" + limit;
            if (order == null || order.length == 0)
            {
                sui.emptylistbox(player, player, group + " (0/25)   " + status, sui.OK_ONLY, title, "onRegistrySelection", true);
                return;
            }
            int page = sui.listbox(player, player, group + " (" + order.length + "/25)   " + status, sui.OK_CANCEL,
                    title, reply.getStringArray("rows"), "onRegistrySelection", false);
            if (page < 0)
                return;
            boolean manage = admin(player, id, cityList);
            boolean options = travel.length > 1 || (manage && limit > 0);
            setSUIProperty(page, sui.LISTBOX_BTN_OK, sui.PROP_TEXT, options ? "Options" : "Download");
            if (manage)
                sui.listboxUseOtherButton(page, "Remove");
            reply.put("options", options);
            utils.setScriptVar(player, PAGES + "." + page, reply);
            showSUIPage(page);
            return;
        }
        if (reply.getBoolean("full"))
        {
            sendSystemMessageTestingOnly(player, "The waypoint registry is full (25/25).");
            return;
        }
        String name = reply.getString("name");
        String confirmation;
        if (COPY.equals(action))
        {
            obj_id point = createWaypointInDatapadWithLimits(player, reply.getLocation("location"));
            if (!isIdValid(point))
            {
                sendSystemMessageTestingOnly(player, "Unable to add the waypoint to your datapad.");
                return;
            }
            setWaypointName(point, name);
            confirmation = "add_" + kind + "_waypoint_to_datapad_confirmation";
        }
        else if (ACTIVATE.equals(action) || DEACTIVATE.equals(action))
            confirmation = action + "_" + kind + "_travelpoint_confirmation";
        else
            confirmation = (ADD.equals(action) ? "create_" : "destroy_") + kind + "_waypoint_confirmation";
        string_id sid = new string_id(cityList ? "city/city" : "guild", confirmation);
        sendSystemMessageProse(player, prose.getPackage(sid, group, name, cityList ? "" : guildGetAbbrev(id)));
    }

    // List replies and open option pages can outlive Thursday's award period.
    private static boolean expired(obj_id player, dictionary state) throws InterruptedException
    {
        if (state.getInt("end") == waypoint_travel.boundary())
            return false;
        sendSystemMessageTestingOnly(player, REOPEN);
        return true;
    }

    public static void select(obj_id player, dictionary params) throws InterruptedException
    {
        String key = PAGES + "." + params.getInt("pageId");
        dictionary state = utils.getDictionaryScriptVar(player, key);
        utils.removeScriptVar(player, key);
        int button = sui.getIntButtonPressed(params);
        if (state == null || (button != sui.BP_OK && button != sui.BP_REVERT))
            return;
        int row = sui.getListboxSelectedRow(params);
        boolean cityList = state.getBoolean("cityList");
        int id = state.getInt("registry");
        if (!member(player, id, cityList) || registryId(player, cityList) != id)
            return;
        boolean manage = admin(player, id, cityList);
        int serial;
        String action;
        String[] actions = state.getStringArray("actions");
        if (actions != null)
        {
            if (button != sui.BP_OK || row < 0 || row >= actions.length)
                return;
            action = actions[row];
            if (!COPY.equals(action) && expired(player, state))
                return;
            serial = state.getInt("serial");
        }
        else
        {
            int[] order = state.getIntArray("order");
            if (order == null || row < 0 || row >= order.length)
                return;
            serial = order[row];
            boolean enabled = active(state.getIntArray("travel"), serial);
            if (button == sui.BP_OK && state.getBoolean("options") && (manage || enabled))
            {
                if (expired(player, state))
                    return;
                String[] choices = enabled ? new String[] {COPY, TRAVEL, DEACTIVATE} : new String[] {COPY, ACTIVATE};
                String[] labels = enabled ? new String[] {"Download", "Travel for free", "Deactivate travel point"} :
                        new String[] {"Download", "Activate travel point"};
                if (!manage)
                {
                    choices = Arrays.copyOf(choices, 2);
                    labels = Arrays.copyOf(labels, 2);
                }
                int page = sui.listbox(player, player, state.getStringArray("rows")[row], sui.OK_CANCEL,
                        cityList ? "City Waypoint" : "Guild Waypoint", labels, "onRegistrySelection", false);
                if (page < 0)
                    return;
                state.put("actions", choices);
                state.put("serial", serial);
                utils.setScriptVar(player, PAGES + "." + page, state);
                showSUIPage(page);
                return;
            }
            action = button == sui.BP_REVERT ? REMOVE : COPY;
        }
        if (!COPY.equals(action) && !TRAVEL.equals(action) && !manage)
            return;
        if (TRAVEL.equals(action) && !waypoint_travel.canDepart(player, getWorldLocation(player)))
        {
            sendSystemMessageTestingOnly(player, waypoint_travel.TRAVEL_UNAVAILABLE);
            return;
        }
        dictionary request = new dictionary();
        request.put("actor", player);
        request.put("registry", id);
        request.put("action", action);
        request.put("serial", serial);
        if (TRAVEL.equals(action) || ACTIVATE.equals(action) || DEACTIVATE.equals(action))
            request.put("end", state.getInt("end"));
        messageTo(master(cityList), "requestWaypointRegistry", request, 0, false);
    }

    public static void prune(obj_id self, boolean cityList) throws InterruptedException
    {
        if (!self.isAuthoritative() || self != master(cityList))
            return;
        obj_var_list registries = getObjVarList(self, ROOT);
        if (registries == null)
            return;
        for (int i = registries.getNumItems() - 1; i >= 0; --i)
        {
            String key = registries.getObjVar(i).getName();
            int id = utils.stringToInt(key);
            if (!(cityList ? cityExists(id) : guildExists(id)))
                removeObjVar(self, ROOT + "." + key);
        }
    }
}
