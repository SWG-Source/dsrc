package script.library;

import java.util.HashSet;
import java.util.Set;
import java.util.Vector;
import script.location;
import script.obj_id;
import script.library.outpost_release.Entry;

/**
 * Additional admission gates on stock ground launches and mounting. No
 * movement, object creation, queue changes, payment, or release data writes.
 * A binding is server state on a real device or controlled object. Supplying
 * either half of an incomplete binding opts in and fails closed.
 */
public final class outpost_travel extends script.base_script
{
    private outpost_travel() {}

    private static final String SHIP = "outpost.travel.ship";
    private static final String VEHICLE = "outpost.travel.vehicle";

    private static boolean here(obj_id object)
    {
        return isIdValid(object) && !object.isBeingDestroyed() && object.isLoaded() &&
            object.isAuthoritative() && exists(object);
    }

    private static boolean same(obj_id a, obj_id b)
    {
        return isIdValid(a) && isIdValid(b) && a.equals(b);
    }

    private static boolean marked(obj_id object, String slot)
    {
        return isIdValid(object) && (hasObjVar(object, slot) || hasObjVar(object, slot + "Pin"));
    }

    private static boolean matches(obj_id object, String slot, Entry rule)
    {
        return rule.id.equals(getStringObjVar(object, slot)) &&
            rule.fingerprint.equals(getStringObjVar(object, slot + "Pin"));
    }

    public static boolean hasShipBinding(obj_id device, obj_id ship)
    {
        return marked(device, SHIP) || marked(ship, SHIP);
    }

    private static Entry binding(obj_id device, obj_id controlled, String slot, String capability)
    {
        if (!here(device) || !here(controlled) || isInSecureTrade(device) || isInSecureTrade(controlled))
            return null;
        boolean deviceBound = marked(device, slot), objectBound = marked(controlled, slot);
        if (!deviceBound && !objectBound)
            return null;
        Entry rule = outpost_release.require(getStringObjVar(deviceBound ? device : controlled, slot), capability);
        if ((deviceBound && !matches(device, slot, rule)) || (objectBound && !matches(controlled, slot, rule)))
            return null;
        return rule;
    }

    private static boolean inDatapad(obj_id owner, obj_id device) throws InterruptedException
    {
        if (!here(owner) || !isPlayer(owner) || !isPlayerConnected(owner))
            return false;
        obj_id pad = utils.getPlayerDatapad(owner);
        obj_id registered = getOwner(device);
        return here(pad) && same(owner, getContainedBy(pad)) && same(pad, getContainedBy(device)) &&
            (!isIdValid(registered) || same(owner, registered));
    }

    private static boolean refused(obj_id player, String reason)
    {
        if (here(player) && isPlayer(player) && isPlayerConnected(player))
            sendSystemMessage(player, reason, null);
        return false;
    }

    /**
     * Check the owner and the complete actual invitation roster before the
     * terminal stores callables or the control device starts atmospheric flight.
     * The native invitations and all stock preflight checks remain mandatory.
     */
    public static boolean permitLaunch(obj_id pilot, obj_id device, obj_id ship, obj_id[] accepted, boolean atmospheric)
        throws InterruptedException
    {
        if (!hasShipBinding(device, ship))
            return true;
        try
        {
            Entry rule = binding(device, ship, SHIP, "galaxy.ship/1");
            if (rule == null || !inDatapad(pilot, device) || !same(getOwner(ship), pilot) ||
                !same(device, getContainedBy(ship)))
                return refused(pilot, "This ship and its control device need a matching installation and owner.");
            obj_id[] contents = getContents(device);
            if (contents == null || contents.length != 1 || !same(contents[0], ship) ||
                !outpost_world.canBoard(rule.id, pilot, pilot, device, ship))
                return refused(pilot, "Check the approved hull, interior, fittings and pilot certification.");
            if (!roster(rule, pilot, device, ship, accepted, atmospheric))
                return refused(pilot, "Check passenger eligibility, group membership and available boarding positions.");
            return true;
        }
        catch (RuntimeException invalid)
        {
            return refused(pilot, "The server could not verify this ship's travel binding.");
        }
    }

    private static boolean roster(Entry rule, obj_id pilot, obj_id device, obj_id ship,
                                  obj_id[] accepted, boolean atmospheric) throws InterruptedException
    {
        if (accepted == null || accepted.length == 0)
            return true;
        if (accepted.length == 1 && same(pilot, accepted[0]))
            return true;
        if (!"owner-group".equals(rule.value("boardingPolicy")))
            return false;
        obj_id groupId = getGroupObject(pilot);
        if (!isIdValid(groupId))
            return false;
        obj_id[] members = getGroupMemberIds(groupId);
        if (members == null || accepted.length > members.length || utils.getElementPositionInArray(members, pilot) < 0)
            return false;
        location at = getLocation(pilot);
        if (at == null || at.area == null || !at.area.equals(getCurrentSceneName()) ||
            (!atmospheric && !isIdValid(at.cell)))
            return false;
        Set<obj_id> roster = new HashSet<>();
        int guests = 0;
        for (obj_id guest : accepted)
        {
            if (!here(guest) || !roster.add(guest) || utils.getElementPositionInArray(members, guest) < 0)
                return false;
            if (same(guest, pilot))
                continue;
            if (!isPlayer(guest) || !same(getGroupObject(guest), groupId) || !features.isSpaceEdition(guest) ||
                (atmospheric && (!isPlayerActive(guest) || atmospheric_flight.battlefieldBlocksShipFire(guest))) ||
                !outpost_world.canBoard(rule.id, pilot, guest, device, ship))
                return false;
            location waiting = getLocation(guest);
            if (waiting == null || !at.area.equals(waiting.area) ||
                !(same(at.cell, waiting.cell) || (!isIdValid(at.cell) && !isIdValid(waiting.cell))))
                return false;
            ++guests;
        }
        return enoughStarts(ship, guests, atmospheric);
    }

    // The terminal can use installed turret starts as well as interior starts.
    // Atmospheric flight accepts only actual cells. Never rely on the stock
    // wrapping index to grant an additional passenger place.
    private static boolean enoughStarts(obj_id ship, int guests, boolean atmospheric) throws InterruptedException
    {
        if (guests == 0)
            return true;
        Vector<?> starts = space_transition.getShipStartLocations(ship);
        if (starts == null)
            return false;
        int count = 0;
        for (Object entry : starts)
        {
            if (!(entry instanceof location))
                return false;
            location start = (location)entry;
            if (isIdValid(start.cell))
            {
                if (!here(start.cell) || !same(getContainedBy(start.cell), ship) ||
                    !Float.isFinite(start.x) || !Float.isFinite(start.y) || !Float.isFinite(start.z))
                    return false;
            }
            else if (atmospheric)
                continue;
            else if (start.area == null || start.area.isEmpty())
                return false;
            if (++count == guests)
                return true;
        }
        return false;
    }

    /**
     * For delayed calls the callback owner is the actual device. Ordinary
     * mount commands supply null and resolve both links from server state.
     * A battlefield command may change the master, outside this permission.
     */
    public static boolean permitMount(obj_id player, obj_id mount, obj_id callbackDevice, boolean battlefield)
        throws InterruptedException
    {
        obj_id device = callable.getCallableCD(mount);
        if (!marked(mount, VEHICLE) && !marked(device, VEHICLE) && !marked(callbackDevice, VEHICLE))
            return true;
        try
        {
            if (battlefield)
                return refused(player, "Use the normal mount action for this registered vehicle.");
            Entry rule = binding(device, mount, VEHICLE, "galaxy.vehicle/1");
            if (rule == null)
                return refused(player, "Check the vehicle's current owner and control device.");
            obj_id owner = getMaster(mount);
            if (!inDatapad(owner, device) ||
                (callbackDevice != null && (!same(callbackDevice, device) || !same(player, owner))) ||
                !same(callable.getCDCallable(device), mount) || !same(device, callable.getCallableCD(mount)) ||
                !same(callable.getCallable(owner, callable.CALLABLE_TYPE_RIDEABLE), mount) ||
                !rule.value("vehicle").equals(vehicle.getVehicleTemplate(device)))
                return refused(player, "The registered vehicle and its active controller no longer match.");
            if (!"stock-mount".equals(rule.value("drive")) || !"stock-dismount".equals(rule.value("recovery")) ||
                !cargoAllowed(rule, mount))
                return refused(player, "The vehicle's current storage or movement policy is incompatible.");
            String seat = freeSeat(rule, mount);
            if (seat == null || !outpost_world.canRide(rule.id, mount, player, seat))
                return refused(player, "No approved seat is available. Check the driver, group and vehicle condition.");
            return true;
        }
        catch (RuntimeException invalid)
        {
            return refused(player, "The server could not verify this vehicle's travel binding.");
        }
    }

    private static boolean cargoAllowed(Entry rule, obj_id mount) throws InterruptedException
    {
        if ("stock".equals(rule.value("cargo")))
            return true;
        if (!"none".equals(rule.value("cargo")))
            return false;
        obj_id bag = utils.getInventoryContainer(mount);
        if (!isIdValid(bag))
            return true;
        if (!here(bag) || !same(mount, getContainedBy(bag)) || getFilledVolume(bag) != 0)
            return false;
        obj_id[] items = getContents(bag);
        return items == null || items.length == 0;
    }

    // This is an admission ceiling. The native mount command still chooses the
    // actual physical slot. No client-supplied seat name or queue argument is used.
    private static String freeSeat(Entry rule, obj_id mount)
    {
        String[] seats = rule.list("seats");
        if (seats.length == 0 || !"driver".equals(seats[0]))
            return null;
        obj_id driver = getRiderId(mount);
        obj_id primary = getObjectInSlot(mount, "rider");
        if (isIdValid(driver) != isIdValid(primary) || (isIdValid(driver) &&
            (!same(driver, getMaster(mount)) || !same(driver, primary) || !same(getMountId(driver), mount))))
            return null;
        String free = null;
        // Match the physical rider slots enumerated by utils.getAllRidersInVehicle.
        for (int i = 1; i <= 25; ++i)
        {
            String slot = "rider" + i;
            obj_id passenger = getObjectInSlot(mount, slot);
            if (isIdValid(passenger))
            {
                if (!isIdValid(driver) || i >= seats.length || !slot.equals(seats[i]) || !here(passenger) ||
                    !same(getMountId(passenger), mount))
                    return null;
            }
            else if (free == null && i < seats.length && slot.equals(seats[i]))
                free = slot;
        }
        return isIdValid(driver) ? free : "driver";
    }
}
