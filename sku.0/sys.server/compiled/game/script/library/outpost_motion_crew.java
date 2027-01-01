package script.library;

import java.util.Arrays;
import script.location;
import script.obj_id;
import script.library.outpost_release.Entry;

/** Mount callbacks on a signed vehicle instance. Closure precedes the
 * first native dismount. Never store an object on an incomplete drain. */
public final class outpost_motion_crew extends outpost_motion_support
{
    private outpost_motion_crew() {}

    private static obj_id occupant(obj_id mount, String seat)
    {
        return getObjectInSlot(mount, "driver".equals(seat) ? "rider" : seat);
    }

    private static boolean seated(obj_id mount, String seat, obj_id actor)
    {
        return person(actor) && sameId(actor, occupant(mount, seat)) && sameId(mount, getMountId(actor));
    }

    static boolean drives(obj_id mount, obj_id player)
    {
        return seated(mount, "driver", player) && sameId(player, getRiderId(mount))
            && sameId(player, getMaster(mount)) && (!isIdValid(getOwner(mount)) || sameId(player, getOwner(mount)))
            && !isDisabled(mount);
    }

    static boolean exitSpot(obj_id mount, obj_id rider, location target, double metres, double wading)
    {
        if (!person(rider) || !outside(target) || !near(getLocation(mount), target, metres)
            || !canSee(mount, target))
            return false;
        float radius = getObjectCollisionRadius(rider);
        outpost_clearance.Bed bed = outpost_clearance.bed(target, 0f);
        if (bed == null || !Float.isFinite(radius) || radius <= 0
            || Math.abs((double)target.y - bed.height) > radius || !outpost_clearance.standing(target, radius))
            return false;
        if (!bed.submerged)
            return bed.dryAt(target.y);
        double depth = (double)bed.surface - bed.height;
        return Double.isFinite(depth) && depth > 0 && depth <= wading;
    }

    private static boolean onFoot(obj_id actor)
    {
        if (!person(actor) || isIdValid(getMountId(actor)))
            return false;
        location p = getLocation(actor);
        float r = getObjectCollisionRadius(actor);
        outpost_clearance.Bed bed = outpost_clearance.bed(p, 0f);
        return outside(p) && Float.isFinite(r) && r > 0 && bed != null && bed.dryAt(p.y)
            && Math.abs((double)p.y - bed.height) <= r && outpost_clearance.standing(p, r);
    }

    private static boolean evacuate(obj_id mount, obj_id actor, location exit, double metres)
    {
        if (onFoot(actor))
            return true;
        if (!person(actor) || !sameId(mount, getMountId(actor)) || !exitSpot(mount, actor, exit, metres, 0))
            return false;
        dismountCreature(actor);
        if (onFoot(actor))
            return true;
        // Only a rider just dismounted here can use this recovery point.
        return !isIdValid(getMountId(actor)) && exitSpot(mount, actor, exit, metres, 0)
            && setLocation(actor, new location(exit)) && onFoot(actor);
    }

    // The stock corral search draws random positions and ignores its desired
    // point. Keep each rider in a distinct arc and use bounded, stable samples.
    // Evacuation rechecks the exact candidate before any relocation.
    private static location candidate(obj_id mount, obj_id rider, double reach, int index, int count)
    {
        if (!person(rider) || !sameId(mount, getMountId(rider)) || count < 1 || index < 0
            || index >= count || !Double.isFinite(reach))
            return null;
        location center = getLocation(mount);
        float radius = getObjectCollisionRadius(rider);
        if (!outside(center) || !Float.isFinite(radius) || radius <= 0 || reach <= radius)
            return null;
        double sector = 2.0 * Math.PI / count;
        for (int ring = 0; ring < 3; ++ring)
        {
            double distance = (reach - radius) * (1.0 - ring * 0.25);
            if (distance <= radius)
                break;
            for (int attempt = 0; attempt < 5; ++attempt)
            {
                int step = (attempt + 1) / 2;
                double angle = sector * (index + (attempt % 2 == 1 ? -step : step) * 0.175);
                location target = new location(center);
                target.x += Math.cos(angle) * distance;
                target.z += Math.sin(angle) * distance;
                target.y = outpost_clearance.terrain(target.x, target.z);
                if (outside(target) && exitSpot(mount, rider, target, reach, 0))
                    return target;
            }
        }
        return null;
    }

    private static Profile assault(Entry entry, obj_id walker) throws InterruptedException
    {
        Profile p = new Profile(entry, walker, "gunner", "opens", "closes", "exitCm");
        p.vehicleBinding();
        ensure(Arrays.asList(p.binding.list("seats")).contains(p.term(0)), "Unknown turret seat");
        return p;
    }

    private static boolean open(Profile p)
    {
        int now = getCalendarTime();
        return now >= p.number(1) && now < p.number(2);
    }

    public static long closesAt(String id, obj_id walker) throws InterruptedException
    {
        Entry entry = outpost_extension.require(id, "M377");
        return assault(entry, walker).number(2) * 1000L;
    }

    public static boolean closeWhenDue(String id, obj_id walker) throws InterruptedException
    {
        Entry entry = outpost_extension.require(id, "M377");
        Profile p = assault(entry, walker);
        ensure(getCalendarTime() >= p.number(2), "The assault has not closed");
        String[] crew = p.read(3);
        if (crew == null)
            return vacant(walker);
        return closeAssault(id, walker, candidate(walker, object(crew[1]), p.metres(3), 0, 2),
            candidate(walker, object(crew[2]), p.metres(3), 1, 2));
    }

    /** Register the two actual riders once for this assault. */
    public static boolean muster(String id, obj_id walker) throws InterruptedException
    {
        Entry entry = outpost_extension.require(id, "M377");
        Profile p = assault(entry, walker);
        obj_id driver = getRiderId(walker), gunner = occupant(walker, p.term(0));
        if (!open(p) || !drives(walker, driver) || !seated(walker, p.term(0), gunner) || driver.equals(gunner))
            return false;
        String[] record = p.read(3);
        String[] crew = {"crew", objectKey(driver), objectKey(gunner)};
        if (record == null)
            p.save(crew);
        return record == null || Arrays.equals(record, crew);
    }

    /** The owner transfer and the actual native driver mount must already
     * have succeeded. A seat name is never accepted as proof of either. */
    public static boolean confirmDriver(String id, obj_id walker, obj_id gunner) throws InterruptedException
    {
        Entry entry = outpost_extension.require(id, "M377");
        Profile p = assault(entry, walker);
        String[] crew = p.read(3);
        if (!open(p) || crew == null || !"crew".equals(crew[0]) || !drives(walker, gunner)
            || !crew[2].equals(objectKey(gunner)) || isIdValid(occupant(walker, p.term(0)))
            || !onFoot(object(crew[1])))
            return false;
        p.save("relief", crew[1], crew[2]);
        return true;
    }

    /** Call at every steering and turret dispatch and each unattended tick.
     * A missing driver stops both actions. The caller applies the brake. */
    public static boolean control(String id, obj_id walker, obj_id actor, boolean steering) throws InterruptedException
    {
        Entry entry = outpost_extension.require(id, "M377");
        Profile p = assault(entry, walker);
        String[] crew = p.read(3);
        if (!open(p) || crew == null || !person(actor))
            return false;
        if ("relief".equals(crew[0]))
            return steering && drives(walker, actor) && crew[2].equals(objectKey(actor));
        if (!"crew".equals(crew[0]) || !drives(walker, object(crew[1])))
            return false;
        return steering ? crew[1].equals(objectKey(actor)) :
            crew[2].equals(objectKey(actor)) && seated(walker, p.term(0), actor);
    }

    private static boolean vacant(obj_id mount)
    {
        if (isIdValid(getRiderId(mount)) || isIdValid(occupant(mount, "driver")))
            return false;
        for (int i = 1; i <= 25; ++i)
            if (isIdValid(occupant(mount, "rider" + i)))
                return false;
        return true;
    }

    public static boolean closeAssault(String id, obj_id walker, location driverExit, location gunnerExit)
        throws InterruptedException
    {
        Entry entry = outpost_extension.require(id, "M377");
        Profile p = assault(entry, walker);
        String[] crew = p.read(3);
        if (crew == null)
            return false;
        if ("closed".equals(crew[0]))
            return vacant(walker);
        ensure(Arrays.asList("crew","relief","closing").contains(crew[0]), "Unknown assault state");
        p.save("closing", crew[1], crew[2]);
        if (!evacuate(walker, object(crew[2]), gunnerExit, p.metres(3))
            || !evacuate(walker, object(crew[1]), driverExit, p.metres(3)) || !vacant(walker))
            return false;
        p.save("closed", crew[1], crew[2]);
        return true;
    }

    private static Profile skiff(Entry entry, obj_id vehicle) throws InterruptedException
    {
        Profile p = new Profile(entry, vehicle, "invitationMs", "exitCm");
        p.vehicleBinding();
        return p;
    }

    // The stock travel gate deliberately permits completely unmarked
    // vehicles. An opted-in skiff also needs this exact approved base rule.
    private static boolean linked(Profile p) throws InterruptedException
    {
        String slot = "outpost.travel.vehicle";
        obj_id device = callable.getCallableCD(p.host);
        if (!localObject(device) || isInSecureTrade(device) || isInSecureTrade(p.host))
            return false;
        boolean mountPin = hasObjVar(p.host, slot) || hasObjVar(p.host, slot + "Pin");
        boolean devicePin = hasObjVar(device, slot) || hasObjVar(device, slot + "Pin");
        return (mountPin || devicePin)
            && (!mountPin || outpost_items_support.pinned(p.host, p.binding, slot))
            && (!devicePin || outpost_items_support.pinned(device, p.binding, slot));
    }

    private static String[] benches(Profile p, obj_id driver, boolean create)
    {
        int length = p.binding.list("seats").length + 1;
        String[] rows = p.read(length);
        if (rows == null && create && drives(p.host, driver))
        {
            rows = new String[length];
            Arrays.fill(rows, "-");
            rows[0] = "open";
            rows[1] = objectKey(driver);
        }
        if (rows == null || !rows[1].equals(objectKey(driver)) || !sameId(driver, getMaster(p.host)))
            return null;
        return rows;
    }

    /** Preview only. Invite and accept independently verify the live slot. */
    public static String nextBench(String id, obj_id skiff, obj_id driver) throws InterruptedException
    {
        Entry entry = outpost_extension.require(id, "M403");
        Profile p = skiff(entry, skiff);
        String[] rows = benches(p, driver, true);
        if (rows == null || !"open".equals(rows[0]) || !drives(skiff, driver) || !linked(p))
            return null;
        for (int i = 2; i < rows.length; ++i)
        {
            String seat = "rider" + (i - 1);
            if (isIdValid(occupant(skiff, seat)))
                continue;
            if ("-".equals(rows[i]))
                return seat;
            String[] grant = parts(rows[i], "/", 3);
            if (("invite".equals(grant[0]) && instant() >= Long.parseLong(grant[2]))
                || ("riding".equals(grant[0]) && onFoot(object(grant[1]))))
                return seat;
            return null;
        }
        return null;
    }

    /** Returns the deadline to bind into the server's invitation callback.
     * Only the actual next stock slot may be promised. */
    public static long invite(String id, obj_id vehicle, obj_id driver, obj_id guest, String seat)
        throws InterruptedException
    {
        Entry entry = outpost_extension.require(id, "M403");
        Profile p = skiff(entry, vehicle);
        String[] rows = benches(p, driver, true);
        int index = Arrays.asList(p.binding.list("seats")).indexOf(seat);
        if (rows == null || !"open".equals(rows[0]) || index <= 0 || !drives(vehicle, driver)
            || !linked(p) || !person(guest) || !outside(getLocation(guest)) || !canSee(guest, vehicle)
            || !outpost_world.canRide(p.binding.id, vehicle, guest, seat))
            return 0;
        long now = instant();
        for (int i = 2; i < rows.length; ++i)
        {
            obj_id here = occupant(vehicle, "rider" + (i - 1));
            if (i <= index + 1 && isIdValid(here) != (i < index + 1))
                return 0;
            if ("-".equals(rows[i]))
                continue;
            String[] grant = parts(rows[i], "/", 3);
            if ("invite".equals(grant[0]) && now >= Long.parseLong(grant[2]))
                rows[i] = "-";
            else if ("riding".equals(grant[0]) && !isIdValid(here) && onFoot(object(grant[1])))
                rows[i] = "-";
            else if (grant[1].equals(objectKey(guest)) || i == index + 1)
                return 0;
        }
        long expires = Math.addExact(now, p.number(0));
        rows[index + 1] = "invite/" + objectKey(guest) + "/" + expires;
        p.save(rows);
        return expires;
    }

    /** A declined prompt may release an invitation but never a live mount. */
    public static boolean decline(String id, obj_id vehicle, obj_id guest, String seat, long expires)
        throws InterruptedException
    {
        Entry entry = outpost_extension.require(id, "M403");
        Profile p = skiff(entry, vehicle);
        String[] rows = benches(p, getMaster(vehicle), false);
        int index = Arrays.asList(p.binding.list("seats")).indexOf(seat);
        if (rows == null || index <= 0 || !rows[index + 1].equals("invite/" + objectKey(guest) + "/" + expires))
            return false;
        rows[index + 1] = "-";
        p.save(rows);
        return true;
    }

    public static boolean accept(String id, obj_id vehicle, obj_id driver, obj_id guest, String seat, long expires)
        throws InterruptedException
    {
        Entry entry = outpost_extension.require(id, "M403");
        Profile p = skiff(entry, vehicle);
        String[] rows = benches(p, driver, false);
        int index = Arrays.asList(p.binding.list("seats")).indexOf(seat);
        if (rows == null || !"open".equals(rows[0]) || index <= 0 || expires <= instant()
            || !drives(vehicle, driver) || !linked(p) || !person(guest) || !outside(getLocation(guest)) || !canSee(guest, vehicle)
            || !rows[index + 1].equals("invite/" + objectKey(guest) + "/" + expires)
            || isIdValid(occupant(vehicle, seat)) || !outpost_world.canRide(p.binding.id, vehicle, guest, seat)
            || !outpost_travel.permitMount(guest, vehicle, null, false))
            return false;
        for (int i = 1; i < index; ++i)
            if (!isIdValid(occupant(vehicle, "rider" + i)))
                return false;
        String token = objectKey(guest) + "/" + expires;
        rows[index + 1] = "boarding/" + token;
        p.save(rows);
        boolean accepted = mountCreature(guest, vehicle);
        // Native callbacks may already have closed admission. Never restore an
        // old copy of the record over a store request.
        rows = benches(p, driver, false);
        if (rows == null || !rows[0].equals("open"))
            return false;
        boolean onSeat = seated(vehicle, seat, guest);
        if (!rows[index + 1].equals("boarding/" + token))
            return onSeat && rows[index + 1].equals("riding/" + token);
        if (onSeat)
            rows[index + 1] = "riding/" + token;
        else if (!accepted && !isIdValid(getMountId(guest)))
            rows[index + 1] = "-";
        p.save(rows);
        return onSeat;
    }

    /** Reconcile an asynchronous native mount on the authoritative callback.
     * A late success in a closing skiff can only be drained, never admitted. */
    public static boolean confirmBench(String id, obj_id vehicle, obj_id guest, String seat)
        throws InterruptedException
    {
        Entry entry = outpost_extension.require(id, "M403");
        Profile p = skiff(entry, vehicle);
        String[] rows = benches(p, getMaster(vehicle), false);
        int index = Arrays.asList(p.binding.list("seats")).indexOf(seat);
        if (rows == null || index <= 0 || !"open".equals(rows[0]) || "-".equals(rows[index + 1])
            || !drives(vehicle, object(rows[1])) || !seated(vehicle, seat, guest))
            return false;
        String[] grant = parts(rows[index + 1], "/", 3);
        if (!grant[1].equals(objectKey(guest)) || !Arrays.asList("boarding","riding").contains(grant[0]))
            return false;
        if ("boarding".equals(grant[0]))
        {
            rows[index + 1] = "riding/" + grant[1] + "/" + grant[2];
            p.save(rows);
        }
        return true;
    }

    /** Only the terminal failure from the native mount request can cancel
     * a boarding token. Expiry alone does not prove the callback has ended. */
    public static boolean rejectBench(String id, obj_id vehicle, obj_id guest, String seat, long expires)
        throws InterruptedException
    {
        Entry entry = outpost_extension.require(id, "M403");
        Profile p = skiff(entry, vehicle);
        String[] rows = benches(p, getMaster(vehicle), false);
        int index = Arrays.asList(p.binding.list("seats")).indexOf(seat);
        if (rows == null || index <= 0 || !onFoot(guest)
            || !rows[index + 1].equals("boarding/" + objectKey(guest) + "/" + expires))
            return false;
        rows[index + 1] = "-";
        p.save(rows);
        return true;
    }

    public static boolean store(String id, obj_id vehicle, obj_id driver, location[] exits)
        throws InterruptedException
    {
        Entry entry = outpost_extension.require(id, "M403");
        Profile p = skiff(entry, vehicle);
        String[] rows = benches(p, driver, true);
        if (rows == null || !person(driver))
            return false;
        if ("stored".equals(rows[0]))
            return vacant(vehicle);
        ensure("open".equals(rows[0]) || "closing".equals(rows[0]), "Unknown skiff state");
        rows[0] = "closing";
        for (int i = 2; i < rows.length; ++i)
            if (rows[i].startsWith("invite/"))
                rows[i] = "-";
        p.save(rows);
        if (exits == null || exits.length != rows.length - 1)
            return false;
        // The native slots outrank any earlier invitation. Resolve guests
        // before the driver so a driver exit cannot strand a passenger.
        for (int i = 2; i < rows.length; ++i)
        {
            obj_id actual = occupant(vehicle, "rider" + (i - 1));
            if (rows[i].startsWith("boarding/"))
            {
                String[] waiting = parts(rows[i], "/", 3);
                if (!sameId(actual, object(waiting[1])))
                    return false;
                rows[i] = "riding/" + waiting[1] + "/" + waiting[2];
                p.save(rows);
            }
            if (isIdValid(actual) && !evacuate(vehicle, actual, exits[i - 1], p.metres(1)))
                return false;
            if ("-".equals(rows[i]))
                continue;
            String[] grant = parts(rows[i], "/", 3);
            if (!onFoot(object(grant[1])))
                return false;
            rows[i] = "-";
            p.save(rows);
        }
        if (!evacuate(vehicle, driver, exits[0], p.metres(1)) || !vacant(vehicle))
            return false;
        rows[0] = "stored";
        p.save(rows);
        return true;
    }

    private static boolean deviceReady(Profile p, obj_id driver, obj_id device) throws InterruptedException
    {
        obj_id mount = p.host;
        if (!person(driver) || !sameId(driver, getMaster(mount)) || !localObject(device) || !linked(p)
            || !sameId(mount, callable.getCDCallable(device)) || !sameId(device, callable.getCallableCD(mount))
            || !sameId(mount, callable.getCallable(driver, callable.CALLABLE_TYPE_RIDEABLE))
            || !p.binding.value("vehicle").equals(vehicle.getVehicleTemplate(device))
            || hasObjVar(device, "pet.uses_left") || hasObjVar(mount, battlefield.VAR_CONSTRUCTED)
            || (isIdValid(getOwner(mount)) && !sameId(driver, getOwner(mount)))
            || (isIdValid(getOwner(device)) && !sameId(driver, getOwner(device)))
            || ai_lib.isInCombat(driver) || pet_lib.wasInCombatRecently(mount, driver, false))
            return false;
        obj_id pad = utils.getPlayerDatapad(driver);
        return localObject(pad) && sameId(driver, getContainedBy(pad)) && sameId(pad, getContainedBy(device))
            && (drives(mount, driver) || (near(getLocation(mount), getLocation(driver), p.metres(1))
                && canSee(driver, mount)));
    }

    /** The opt-in radial requests ordinary vehicle storage only after the
     * native vehicle, user, datapad and all exit checks have succeeded. */
    public static boolean storeNearby(String id, obj_id skiff, obj_id driver) throws InterruptedException
    {
        Entry entry = outpost_extension.require(id, "M403");
        Profile p = skiff(entry, skiff);
        obj_id device = callable.getCallableCD(skiff);
        if (!deviceReady(p, driver, device))
            return false;
        String[] seats = p.binding.list("seats");
        location[] exits = new location[seats.length];
        for (int i = 0; i < seats.length; ++i)
            exits[i] = candidate(skiff, occupant(skiff, seats[i]), p.metres(1), i, seats.length);
        return store(id, skiff, driver, exits) && deviceReady(p, driver, device)
            && vacant(skiff) && vehicle.storeVehicle(device, driver);
    }
}
