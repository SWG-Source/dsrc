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

    private static int registryId(obj_id player) throws InterruptedException
    {
        return getGuildId(player);
    }

    private static obj_id master()
    {
        return getMasterGuildObject();
    }

    private static boolean member(obj_id player, int id) throws InterruptedException
    {
        if (!isIdValid(player) || id <= 0)
            return false;
        return guildExists(id) && guildGetCountMembersOnly(id) >= 10 &&
                (guildGetLeader(id) == player || (guildGetMemberPermissions(id, player) & guild.GUILD_PERMISSION_MEMBER) != 0);
    }

    private static boolean admin(obj_id player, int id) throws InterruptedException
    {
        return waypoint_registry_rules.canAdministerGuild(id, player);
    }

    // The radial action supplies just the waypoint ID. Resolve all data from the
    // caller's personal datapad, never from a global waypoint lookup alone.
    public static void open(obj_id player, String params) throws InterruptedException
    {
        int id = registryId(player);
        if (!member(player, id))
        {
            sendSystemMessageTestingOnly(player, "Guild waypoints require a guild with at least 10 members.");
            return;
        }
        String requested = params == null ? "" : params.trim();
        dictionary request = new dictionary();
        if (!requested.isEmpty())
        {
            if (!admin(player, id))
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
        messageTo(master(), "requestWaypointRegistry", request, 0, false);
    }

    // Only the authoritative master writes the list. Keep creation order and
    // stable row IDs so a stale page cannot operate on a replacement entry.
    public static void handle(obj_id self, dictionary request) throws InterruptedException
    {
        int id = request.getInt("registry");
        obj_id actor = request.getObjId("actor");
        if (!self.isAuthoritative() || self != master() || !member(actor, id))
            return;
        String root = ROOT + "." + id + ".";
        int[] order = getIntArrayObjVar(self, root + "order");
        if (order == null)
            order = new int[0];
        String action = request.getString("action");
        dictionary reply = new dictionary();
        reply.put("registry", id);
        reply.put("action", action);
        if (LIST.equals(action))
        {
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
                    rows[i] = name + " (" + loc.area + ", " + (int)loc.x + ", " + (int)loc.z + ")";
                }
                reply.put("rows", rows);
                reply.put("order", order);
            }
        }
        else if (ADD.equals(action))
        {
            if (!admin(actor, id))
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
            if (REMOVE.equals(action) && admin(actor, id))
            {
                int[] next = Arrays.copyOf(order, order.length - 1);
                System.arraycopy(order, index + 1, next, index, next.length - index);
                if (next.length == 0)
                    removeObjVar(self, root + "order");
                else if (!setObjVar(self, root + "order", next))
                    return;
                removeObjVar(self, path);
            }
            else if (COPY.equals(action))
            {
                location loc = getLocationObjVar(self, path + ".location");
                if (loc == null)
                    return;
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
        if (!member(player, id) || registryId(player) != id)
            return;
        String action = reply.getString("action");
        String kind = "guild";
        String group = guildGetName(id);
        if (LIST.equals(action))
        {
            String title = "Guild Waypoints";
            int[] order = reply.getIntArray("order");
            if (order == null || order.length == 0)
            {
                sui.emptylistbox(player, player, group + " (0/25)", sui.OK_ONLY, title, "onRegistrySelection", true);
                return;
            }
            int page = sui.listbox(player, player, group + " (" + order.length + "/25)", sui.OK_CANCEL,
                    title, reply.getStringArray("rows"), "onRegistrySelection", false);
            if (page < 0)
                return;
            setSUIProperty(page, sui.LISTBOX_BTN_OK, sui.PROP_TEXT, "Download");
            if (admin(player, id))
                sui.listboxUseOtherButton(page, "Remove");
            dictionary state = new dictionary();
            state.put("registry", id);
            state.put("order", order);
            utils.setScriptVar(player, PAGES + "." + page, state);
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
        else
            confirmation = (ADD.equals(action) ? "create_" : "destroy_") + kind + "_waypoint_confirmation";
        string_id sid = new string_id("guild", confirmation);
        sendSystemMessageProse(player, prose.getPackage(sid, group, name, guildGetAbbrev(id)));
    }

    public static void select(obj_id player, dictionary params) throws InterruptedException
    {
        String key = PAGES + "." + params.getInt("pageId");
        dictionary state = utils.getDictionaryScriptVar(player, key);
        utils.removeScriptVar(player, key);
        int button = sui.getIntButtonPressed(params);
        if (state == null || (button != sui.BP_OK && button != sui.BP_REVERT))
            return;
        int[] order = state.getIntArray("order");
        int row = sui.getListboxSelectedRow(params);
        if (order == null || row < 0 || row >= order.length)
            return;
        int id = state.getInt("registry");
        if (!member(player, id) || registryId(player) != id)
            return;
        if (button == sui.BP_REVERT && !admin(player, id))
            return;
        dictionary request = new dictionary();
        request.put("actor", player);
        request.put("registry", id);
        request.put("action", button == sui.BP_REVERT ? REMOVE : COPY);
        request.put("serial", order[row]);
        messageTo(master(), "requestWaypointRegistry", request, 0, false);
    }

    public static void prune(obj_id self) throws InterruptedException
    {
        if (!self.isAuthoritative() || self != master())
            return;
        obj_var_list registries = getObjVarList(self, ROOT);
        if (registries == null)
            return;
        for (int i = registries.getNumItems() - 1; i >= 0; --i)
        {
            String key = registries.getObjVar(i).getName();
            int id = utils.stringToInt(key);
            if (!(guildExists(id)))
                removeObjVar(self, ROOT + "." + key);
        }
    }
}
