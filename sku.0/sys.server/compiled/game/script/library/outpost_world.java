package script.library;

import script.dictionary;
import script.location;
import script.obj_id;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.HashSet;

/**
 * Server-side predicates and selectors for reviewed world content. Invoke on
 * the owning script immediately before the ordinary game action. A positive
 * answer never substitutes for native permission or collision checks.
 */
public final class outpost_world extends script.base_script
{
    private static boolean authoritative(obj_id id)
    {
        return isIdValid(id) && id.isLoaded() && id.isAuthoritative() && !id.isBeingDestroyed() && exists(id);
    }

    private static boolean activePlayer(obj_id id)
    {
        return authoritative(id) && isInWorld(id) && isPlayer(id) && isPlayerConnected(id) && !isDead(id) && !isIncapacitated(id);
    }

    private static boolean matches(obj_id id, String expected)
    {
        return authoritative(id) && expected.equals(getTemplateName(id));
    }

    private static boolean includes(String[] values, String expected)
    {
        return expected != null && Arrays.asList(values).contains(expected);
    }

    private static String lookup(String[] rows, String key)
    {
        for (String row : rows)
        {
            int split = row.indexOf(':');
            if (split > 0 && row.substring(0, split).equals(key))
                return row.substring(split + 1);
        }
        return null;
    }

    private static boolean exterior(location point, String world)
    {
        return point != null && !isIdValid(point.cell) && world.equals(point.area)
            && world.equals(getCurrentSceneName()) && Float.isFinite(point.x)
            && Float.isFinite(point.y) && Float.isFinite(point.z);
    }

    /** Pick a reachable exit cell for a permitted visitor. Never teleport the visitor. */
    public static obj_id interiorExit(String id, obj_id building, obj_id player, String fromCell)
        throws InterruptedException
    {
        String[] path = interiorDirections(id, building, player, fromCell);
        return path == null ? null : getCellId(building, path[path.length - 1]);
    }

    /** A shortest declared path with every cell verified against the live structure. */
    public static String[] interiorDirections(String id, obj_id building, obj_id player, String fromCell)
        throws InterruptedException
    {
        outpost_release.Entry spec = outpost_release.require(id, "galaxy.structure/1");
        if (!activePlayer(player) || !matches(building, spec.value("structure"))
            || player_structure.isBanned(building, player)
            || !(permissionsIsPublic(building) || permissionsIsAllowed(building, player)
                || player_structure.canEnter(building, player) || player_structure.isAdmin(building, player)))
            return null;
        if ("admin".equals(spec.value("access")) && !player_structure.isAdmin(building, player))
            return null;
        String[] cells = spec.list("cells");
        location current = getLocation(player);
        if (current == null || !authoritative(current.cell) || !building.equals(getContainedBy(current.cell))
            || !includes(cells, fromCell) || !current.cell.equals(getCellId(building, fromCell)))
            return null;
        String[] installed = getCellNames(building);
        if (installed == null || !Arrays.asList(installed).containsAll(Arrays.asList(cells)))
            return null;
        String[] exits = spec.list("exits");
        String[] portals = spec.list("portals");
        Map<String, String> prior = new HashMap<>();
        String[] queue = new String[cells.length];
        int tail = 0;
        prior.put(fromCell, null);
        queue[tail++] = fromCell;
        for (int head = 0; head < tail; ++head)
        {
            String here = queue[head];
            obj_id cell = getCellId(building, here);
            // A building's public setting cannot override a restricted room.
            // If access was revoked in the current cell, still allow egress.
            if (!authoritative(cell) || !building.equals(getContainedBy(cell))
                || (!cell.equals(current.cell) && !permissionsIsAllowed(cell, player)))
                continue;
            if (includes(exits, here))
            {
                int count = 0;
                for (String cursor = here; cursor != null; cursor = prior.get(cursor))
                    ++count;
                String[] steps = new String[count];
                for (String cursor = here; cursor != null; cursor = prior.get(cursor))
                    steps[--count] = cursor;
                return steps;
            }
            for (String portal : portals)
            {
                String[] pair = portal.split(":", 2);
                String next = here.equals(pair[0]) ? pair[1] : here.equals(pair[1]) ? pair[0] : null;
                if (next != null && !prior.containsKey(next) && tail < queue.length)
                {
                    prior.put(next, here);
                    queue[tail++] = next;
                }
            }
        }
        return null;
    }

    /** Only for the owning migration job, never for a visitor's current position. */
    public static obj_id migratedCell(String id, obj_id building, String oldCell, String layoutPin)
    {
        outpost_release.Entry spec = outpost_release.require(id, "galaxy.structure/1");
        if (!matches(building, spec.value("structure")) || !spec.fingerprint.equals(layoutPin))
            return null;
        String next = lookup(spec.list("migration"), oldCell);
        if (next == null || !includes(spec.list("cells"), next))
            return null;
        obj_id cell = getCellId(building, next);
        return authoritative(cell) && building.equals(getContainedBy(cell)) ? cell : null;
    }

    // Mirror ShipChassisSlot's comma/whitespace-separated lists. A descriptor
    // without a tag is universal for its native component type. The engine
    // remains responsible for the slot type at the time of installation.
    private static boolean compatible(dictionary chassis, String slot, int crc)
    {
        String available = chassis.getString(slot);
        String tag = getShipComponentDescriptorCompatibility(crc);
        if (available == null || tag == null)
            return false;
        if (tag.isEmpty())
            return true;
        for (String accepted : available.split("[, \\n\\r\\t]+"))
            if (tag.equalsIgnoreCase(accepted))
                return true;
        return false;
    }

    private static boolean fitted(outpost_release.Entry spec, obj_id ship)
    {
        float installed = getChassisComponentMassCurrent(ship);
        float maximum = getChassisComponentMassMaximum(ship);
        float reactor = getShipReactorEnergyGenerationRate(ship);
        if (!Float.isFinite(installed) || !Float.isFinite(maximum) || !Float.isFinite(reactor)
            || installed < 0 || maximum <= 0 || installed > maximum || reactor <= 0)
            return false;
        String table = "datatables/space/ship_chassis.iff";
        dictionary chassis = dataTableOpen(table) ? dataTableGetRow(table, spec.value("chassisKey")) : null;
        if (chassis == null)
            return false;
        double load = 0;
        String[] pins = spec.list("fittings");
        // Player deeds can remove all donor components at redemption. The
        // stock option follows the outfitted hull, never the donor loadout.
        boolean refit = pins.length == 1 && "stock".equals(pins[0]);
        int[] slots = getShipChassisSlots(ship);
        if (slots == null || slots.length < 2 || slots.length > ship_chassis_slot_type.SCST_num_types)
            return false;
        boolean[] seen = new boolean[ship_chassis_slot_type.SCST_num_types];
        int inspected = 0;
        for (int slot : slots)
        {
            if (slot < 0 || slot >= seen.length || seen[slot])
                return false;
            seen[slot] = true;
            String name = ship_chassis_slot_type.getNameByType(slot);
            String expected = refit ? null : lookup(pins, name);
            if (expected != null)
                ++inspected;
            if (!isShipSlotInstalled(ship, slot))
            {
                if (expected != null && !"empty".equals(expected))
                    return false;
                continue;
            }
            int crc = getShipComponentCrc(ship, slot);
            if (crc == 0)
                return false;
            String actual = getShipComponentDescriptorCrcName(crc);
            if (actual == null || actual.isEmpty() || "empty".equals(actual)
                || (!refit && !actual.equals(expected)) || !compatible(chassis, name, crc))
                return false;
            float cost = getShipComponentEnergyMaintenanceRequirement(ship, slot);
            if (!Float.isFinite(cost) || cost < 0)
                return false;
            load += cost;
        }
        return seen[ship_chassis_slot_type.SCST_reactor] && seen[ship_chassis_slot_type.SCST_engine]
            && (refit || inspected == pins.length) && load <= reactor;
    }

    // Match the chair and service templates installed by space.ship.ship_interior.
    // A cell can house several roles, but a row may satisfy only one assignment.
    private static boolean station(String role, String template)
    {
        if ("pilot".equals(role))
            return "object/tangible/shipcontrol/shipcontrol_falcon.iff".equals(template)
                || "object/tangible/shipcontrol/pilot_chair_y8.iff".equals(template);
        if ("terminal".equals(role))
            return "object/tangible/terminal/terminal_pob_ship.iff".equals(template);
        if ("operations".equals(role))
            return "object/tangible/shipcontrol/shipoperations_falcon.iff".equals(template)
                || "object/tangible/shipcontrol/shipoperations_y8.iff".equals(template);
        return role.matches("turret[1-9][0-9]?")
            && ("object/tangible/shipcontrol/turretcontrol_falcon.iff".equals(template)
            || "object/tangible/shipcontrol/turretcontrol_vt49.iff".equals(template)
            || "object/tangible/shipcontrol/turret_ladder.iff".equals(template)
            || "object/tangible/terminal/terminal_ship_interior_turret_lower.iff".equals(template)
            || "object/tangible/terminal/terminal_ship_interior_turret_upper.iff".equals(template));
    }

    private static boolean stationLayout(outpost_release.Entry spec, obj_id ship, String layout)
    {
        if (!dataTableOpen(layout) || !dataTableHasColumn(layout, "strTemplate")
            || !dataTableHasColumn(layout, "strCellName") || !dataTableHasColumn(layout, "intNoCreate"))
            return false;
        int rows = dataTableGetNumRows(layout);
        String[] cells = getCellNames(ship);
        if (rows < 1 || rows > 4096 || cells == null)
            return false;
        String[] types = dataTableGetStringColumn(layout, "strTemplate");
        String[] rooms = dataTableGetStringColumn(layout, "strCellName");
        int[] inactive = dataTableGetIntColumn(layout, "intNoCreate");
        if (types == null || rooms == null || inactive == null || types.length != rows
            || rooms.length != rows || inactive.length != rows)
            return false;
        boolean[] used = new boolean[rows];
        for (String pin : spec.list("stations"))
        {
            int split = pin.indexOf(':');
            String role = pin.substring(0, split);
            String room = pin.substring(split + 1);
            if (!includes(cells, room))
                return false;
            int row = 0;
            while (row < rows && (used[row] || inactive[row] != 0 || !room.equals(rooms[row])
                || !station(role, types[row])))
                ++row;
            if (row == rows)
                return false;
            used[row] = true;
        }
        return true;
    }

    /** Called at a ground terminal while the control device still contains the hull. */
    public static boolean canBoard(String id, obj_id pilot, obj_id traveler, obj_id device, obj_id ship)
        throws InterruptedException
    {
        outpost_release.Entry spec = outpost_release.require(id, "galaxy.ship/1");
        if (!activePlayer(pilot) || !activePlayer(traveler))
            return false;
        obj_id datapad = utils.getPlayerDatapad(pilot);
        if (!authoritative(datapad) || !matches(device, spec.value("deviceTemplate"))
            || !matches(ship, spec.value("shipTemplate")) || !utils.isNestedWithin(device, pilot)
            || !datapad.equals(getContainedBy(device))
            || !device.equals(getContainedBy(ship)) || getGameObjectType(device) != GOT_data_ship_control_device
            || !ship.equals(space_transition.getShipFromShipControlDevice(device))
            || !spec.value("chassisKey").equals(getShipChassisType(ship))
            || !hasCommand(pilot, spec.value("certification")) || !hasCertificationsForItem(pilot, ship)
            || !space_utils.isShipWithInterior(ship) || !space_utils.isShipFlyable(ship) || !fitted(spec, ship))
            return false;
        String layout = spec.value("interiorId");
        String interior = hasObjVar(ship, "strInteriorChassisType")
            ? getStringObjVar(ship, "strInteriorChassisType") : getShipChassisType(ship);
        if (!spec.value("chassisKey").equals(interior) || !layout.equals("datatables/ship_interiors/" + interior + ".iff")
            || !stationLayout(spec, ship, layout))
            return false;
        return pilot.equals(traveler) || ("owner-group".equals(spec.value("boardingPolicy"))
            && group.inSameGroup(pilot, traveler));
    }

    private static boolean inside(outpost_release.Entry spec, location point)
    {
        if (!exterior(point, spec.value("world")))
            return false;
        String[] box = spec.list("bounds");
        // Match the single-precision conversion used to construct a location.
        return point.x >= Integer.parseInt(box[0]) / 100.0f && point.z >= Integer.parseInt(box[1]) / 100.0f
            && point.x < Integer.parseInt(box[2]) / 100.0f && point.z < Integer.parseInt(box[3]) / 100.0f;
    }

    /** A scene-specific, half-open region. The caller supplies the live phase. */
    public static boolean contains(String id, obj_id object, String phase, boolean spawn)
    {
        outpost_release.Entry spec = outpost_release.require(id, "galaxy.world/1");
        return authoritative(object) && isInWorld(object) && spec.value("phase").equals(phase)
            && includes(spec.list(spawn ? "spawns" : "objects"), getTemplateName(object))
            && inside(spec, getLocation(object));
    }

    /** Resolve a named recovery point at the actual height of the server terrain. */
    public static location entryPoint(String id, String phase, String name)
    {
        outpost_release.Entry spec = outpost_release.require(id, "galaxy.world/1");
        if (!spec.value("phase").equals(phase))
            return null;
        location point = landing(spec, name);
        return inside(spec, point) ? point : null;
    }

    /** Check a persisted schema before invoking a separately compiled migration. */
    public static String ruleRevision(String id, String behavior, String sourceSha256, String[] installedDependencies,
                                      String approvalDigest, int saved)
    {
        outpost_release.Entry spec = outpost_release.require(id, "galaxy.rules/1");
        String[] expected = spec.list("dependencies");
        if (saved < 0 || !spec.value("behavior").equals(behavior) || !spec.value("source").equals(sourceSha256)
            || !spec.value("approval").equals(approvalDigest) || installedDependencies == null
            || expected.length != installedDependencies.length
            || !new HashSet<>(Arrays.asList(expected)).equals(new HashSet<>(Arrays.asList(installedDependencies))))
            return "freeze";
        int current = spec.integer("savedSchema");
        if (saved == current)
            return "current";
        if (saved == current - 1)
            return spec.value("migration");
        return "freeze";
    }

    /** Additional admission check. The ordinary mount command still owns the transfer. */
    public static boolean canRide(String id, obj_id mount, obj_id player, String seat)
        throws InterruptedException
    {
        outpost_release.Entry spec = outpost_release.require(id, "galaxy.vehicle/1");
        if (!activePlayer(player) || !getMountsEnabled() || isIdValid(getMountId(player))
            || !matches(mount, spec.value("vehicle")) || !isInWorld(mount) || !vehicle.isVehicle(mount)
            || !includes(spec.list("seats"), seat) || getState(player, STATE_COMBAT) != 0
            || isDisabled(mount) || pet_lib.isInRestrictedScene(player) || !pet_lib.canMount(mount, player))
            return false;
        location at = getLocation(mount);
        outpost_clearance.Bed bed = outpost_clearance.bed(at, 0f);
        if (!exterior(at, getCurrentSceneName()) || bed == null ||
            !includes(spec.list("surfaces"), bed.submerged ? "water" : "land"))
            return false;
        obj_id owner = getMaster(mount);
        obj_id title = getOwner(mount);
        if (!activePlayer(owner) || (isIdValid(title) && !owner.equals(title)))
            return false;
        obj_id driver = getRiderId(mount);
        if ("driver".equals(seat))
            return !isIdValid(driver) && owner.equals(player) && "owner".equals(spec.value("driver"));
        return getMountsMultiSeaterEnabled() && doesMountHaveRoom(mount) && activePlayer(driver)
            && vehicle.mountPermissionCheck(mount, player, false);
    }

    /**
     * Select one contact from an authoritative sweep. The caller owns the shot
     * clock, contact authorization, one-shot consumption and damage. Data from
     * the network or a UI selection is not a contact stream.
     */
    public static obj_id firstContact(String id, obj_id origin, obj_id target, long elapsedMillis,
                                      obj_id[] contacts, long[] contactMillis)
    {
        outpost_release.Entry spec = outpost_release.require(id, "galaxy.trajectory/1");
        if (!authoritative(origin) || !isInWorld(origin) || elapsedMillis < 0 || contacts == null
            || contactMillis == null || contacts.length != contactMillis.length || contacts.length > 4096)
            return null;
        if ("targeted".equals(spec.value("guidance"))
            && (!authoritative(target) || !isInWorld(target) || origin.equals(target)))
            return null;
        long lifetime = spec.number("lifetime");
        obj_id first = null;
        long earliest = Long.MAX_VALUE;
        for (int i = 0; i < contacts.length; ++i)
        {
            long when = contactMillis[i];
            obj_id contact = contacts[i];
            if (when < 0 || when > elapsedMillis || !isIdValid(contact))
                return null;
            if (when >= lifetime || origin.equals(contact))
                continue;
            if (when < earliest || (when == earliest && contact.compareTo(first) < 0))
            {
                first = contact;
                earliest = when;
            }
        }
        // A stale winner must not let a later object receive the hit instead.
        return authoritative(first) && isInWorld(first) ? first : null;
    }

    private static location landing(outpost_release.Entry spec, String pointId)
    {
        if (!spec.value("world").equals(getCurrentSceneName()))
            return null;
        String encoded = lookup(spec.list("access"), pointId);
        if (encoded == null)
            return null;
        String[] coords = encoded.split(":", 2);
        float x = Integer.parseInt(coords[0]) / 100.0f;
        float z = Integer.parseInt(coords[1]) / 100.0f;
        location loc = new location(x, 0f, z);
        outpost_clearance.Bed bed = outpost_clearance.bed(loc, 0f);
        if (bed == null || bed.submerged)
            return null;
        loc.y = bed.height;
        // A directory supplies coordinates only. A moving actor still needs
        // a fresh clearance check with its own collision radius.
        return loc;
    }

    public static location terrainLanding(String id, String region, String activeDeployment,
                                           String migration, String pointId)
    {
        outpost_release.Entry spec = outpost_release.require(id, "galaxy.terrain/1");
        if (!spec.value("region").equals(region) || !spec.value("deployment").equals(activeDeployment)
            || !spec.value("migration").equals(migration))
            return null;
        return landing(spec, pointId);
    }

    /** The server clock has whole-second precision. All external durations and epoch pins are milliseconds. */
    public static String currentPhase(String id, String region, String activeDeployment, long epochMillis)
    {
        outpost_release.Entry spec = outpost_release.require(id, "galaxy.atmosphere/1");
        long now = getCalendarTime() * 1000L;
        if (epochMillis < 0 || epochMillis % 1000 != 0 || now < epochMillis || !spec.value("world").equals(getCurrentSceneName())
            || !spec.value("deployment").equals(activeDeployment) || !includes(spec.list("regions"), region))
            return null;
        String override = lookup(spec.list("overrides"), region);
        if (override != null)
            return override;
        long elapsed = (now - epochMillis) % spec.number("dayLength");
        for (String assignment : spec.list("calendar"))
        {
            int sep = assignment.indexOf(':');
            elapsed -= Long.parseLong(assignment.substring(sep + 1));
            if (elapsed < 0)
                return assignment.substring(0, sep);
        }
        return null;
    }

    public static boolean serviceOpen(String id, String region, String activeDeployment,
                                       long epochMillis, String service)
    {
        String phase = currentPhase(id, region, activeDeployment, epochMillis);
        return phase != null && phase.equals(lookup(outpost_release.require(id, "galaxy.atmosphere/1")
            .list("consumers"), service));
    }

    /** Read one coherent calendar instant, including at a phase boundary. */
    public static String[] conditions(String id, String region, String activeDeployment, long epochMillis)
    {
        String phase = currentPhase(id, region, activeDeployment, epochMillis);
        if (phase == null)
            return null;
        outpost_release.Entry spec = outpost_release.require(id, "galaxy.atmosphere/1");
        String light = lookup(spec.list("lighting"), phase);
        String surface = lookup(spec.list("surfaces"), phase);
        return light == null || surface == null ? null
            : new String[] {phase, lookup(spec.list("fronts"), phase), light, surface};
    }

    /** Canonical Unix millisecond pin at phase zero. Never interpret a seconds field as a date. */
    public static long epochMillis(String value)
    {
        if (value == null || !value.matches("(?:0|[1-9][0-9]{0,9}000)"))
            return -1;
        long epoch = Long.parseLong(value);
        return epoch <= 1000L * Integer.MAX_VALUE ? epoch : -1;
    }

    /** An operator can open a field station or tool only during a named phase. */
    public static String serviceSeal(obj_id host)
    {
        final String key = "outpost.world.hours";
        if (!authoritative(host))
            return null;
        if (!hasObjVar(host, key))
            return "open";
        String[] data = getStringArrayObjVar(host, key);
        if (data == null || data.length != 6 || !outpost_release.has(data[0], "galaxy.atmosphere/1"))
            return null;
        outpost_release.Entry rule = outpost_release.require(data[0], "galaxy.atmosphere/1");
        for (String value : data)
            if (value == null || value.isEmpty() || value.indexOf('|') >= 0)
                return null;
        if (!rule.fingerprint.equals(data[1]))
            return null;
        long epoch = epochMillis(data[4]);
        if (epoch < 0
            || !serviceOpen(rule.id, data[2], data[3], epoch, data[5]))
            return null;
        return String.join("|", data);
    }

    public static String phaseBinding(String id, String region, String activeDeployment,
                                      long epochMillis, String track)
    {
        if (!"lighting".equals(track) && !"fronts".equals(track) && !"surfaces".equals(track))
            return null;
        String phase = currentPhase(id, region, activeDeployment, epochMillis);
        return phase == null ? null : lookup(outpost_release.require(id, "galaxy.atmosphere/1").list(track), phase);
    }
}
