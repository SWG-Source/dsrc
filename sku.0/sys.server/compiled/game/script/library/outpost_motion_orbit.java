package script.library;

import script.dictionary;
import script.location;
import script.obj_id;
import script.transform;
import script.vector;
import script.library.outpost_release.Entry;

/** Both integrations read the same authoritative dynamic-asteroid velocity.
 * Only tow changes it. Native movement and collision remain in the engine. */
public final class outpost_motion_orbit extends outpost_motion_support
{
    private outpost_motion_orbit() {}

    private static vector velocity(obj_id rock)
    {
        ensure(present(rock) && (hasScript(rock, "space_mining.mining_asteroid_dynamic")
            || hasScript(rock, "space_mining.mining_asteroid_chunk")), "Dynamic mining body missing");
        vector value = getDynamicMiningAsteroidVelocity(rock);
        ensure(usable(value), "No confirmed debris velocity");
        return value;
    }

    private static Profile tractors(Entry entry, obj_id rock) throws InterruptedException
    {
        Profile p = new Profile(entry, rock, "tractor", "accelMm", "limitMs", "maximumCms", "firstPilot", "secondPilot");
        ensure(p.number(2) <= p.lifetime() && !p.term(4).equals(p.term(5))
            && hasScript(rock, "space_mining.mining_asteroid_dynamic")
            && !hasScript(rock, "space_mining.mining_asteroid_chunk"), "Expected a dynamic rock with distinct tugs");
        return p;
    }

    private static vector beam(Profile p, obj_id tug, vector center, int pilotIndex) throws InterruptedException
    {
        if (!hull(tug) || !canSee(tug, p.host))
            return null;
        obj_id pilot = getShipPilot(tug);
        if (!person(pilot) || !sameId(tug, getPilotedShip(pilot)) || !sameId(pilot, object(p.term(pilotIndex)))
            || !features.hasEpisode3Expansion(pilot))
            return null;
        int crc;
        try
        {
            crc = weapon(tug, p.number(0));
        }
        catch (IllegalArgumentException offline)
        {
            return null;
        }
        double range = getShipComponentDescriptorWeaponRange(crc);
        location here = getLocation(tug);
        if (!getShipComponentDescriptorWeaponIsTractor(crc) || !Double.isFinite(range)
            || range <= 0 || !outside(here))
            return null;
        vector pull = delta(pos(here), center);
        return length(pull) > 0 && length(pull) <= range ? unit(pull) : null;
    }

    public static final class Tow
    {
        public final int frame;
        public final boolean firstEngaged, secondEngaged;
        public final vector metresPerSecond;
        public final boolean velocityWritten;

        private Tow(int tick, vector first, vector second, vector measured, boolean applied)
        {
            frame = tick;
            firstEngaged = first != null;
            secondEngaged = second != null;
            metresPerSecond = measured;
            velocityWritten = applied;
        }
    }

    private static boolean continuous(String[] sample, String key)
    {
        return sample != null && !"-".equals(key) && (key.equals(sample[2]) || key.equals(sample[3]));
    }

    /** Pass the complete pair of currently firing, authorized tractor ships,
     * null for a released beam. Never stack the stock chunk-hit impulse. */
    public static Tow tow(String id, obj_id rock, obj_id first, obj_id second) throws InterruptedException
    {
        Entry entry = outpost_extension.require(id, "M491");
        Profile p = tractors(entry, rock);
        ensure(!sameId(first, second), "Duplicate tug");
        int frame = getServerFrame();
        long now = instant();
        vector current = velocity(rock), center = pos(getLocation(rock));
        vector one = beam(p, first, center, 4), two = beam(p, second, center, 5);
        String a = one == null ? "-" : objectKey(first), b = two == null ? "-" : objectKey(second);
        String[] last = p.samples(4);
        long time = last == null ? now : Long.parseLong(last[1]);
        ensure(time > 0 && now >= time && getServerFrame() == frame, "Inconsistent tractor sample");
        boolean repeated = last != null && frame == Integer.parseInt(last[0]);
        long elapsed = now - time;
        // Reserve the frame before writing the velocity. A missing, stale or
        // repeated sample cannot apply a second impulse to the current body.
        p.sample(Integer.toString(frame), Long.toString(repeated ? time : now), a, b);
        if (repeated || elapsed == 0 || elapsed > p.number(2) || length(current) > p.metres(3))
            return new Tow(frame, one, two, current, false);
        vector u = continuous(last, a) ? one : vec(0, 0, 0);
        vector v = continuous(last, b) ? two : vec(0, 0, 0);
        vector sum = vec((double)u.x + v.x, (double)u.y + v.y, (double)u.z + v.z);
        if (length(sum) == 0)
            return new Tow(frame, one, two, current, false);
        vector next = advance(current, sum, (p.number(1) / 1000.0) * (elapsed / 1000.0));
        if (length(next) > p.metres(3))
            next = advance(vec(0, 0, 0), unit(next), p.metres(3));
        ensure(getServerFrame() == frame, "Tow crossed a physics frame");
        setDynamicMiningAsteroidVelocity(rock, next);
        vector measured = velocity(rock);
        ensure(measured.x == next.x && measured.y == next.y && measured.z == next.z,
            "Tractor update unconfirmed. Reconcile the native velocity before resuming");
        return new Tow(frame, one, two, measured, true);
    }

    /** Coalesce physical hit callbacks before the next message dispatch.
     * No beam is assumed to remain active without another confirmed hit. */
    public static boolean tractorHit(String id, obj_id rock, obj_id tug, int weaponIndex)
        throws InterruptedException
    {
        Entry entry = outpost_extension.require(id, "M491");
        Profile p = tractors(entry, rock);
        if (!hull(tug) || weaponIndex != p.number(0))
            return false;
        int pilot = sameId(getShipPilot(tug), object(p.term(4))) ? 4 : 5;
        if (beam(p, tug, pos(getLocation(rock)), pilot) == null)
            return false;
        long now = instant();
        String key = p.key + "Pulses";
        String[] queue = utils.hasScriptVar(rock, key) ? utils.getStringArrayScriptVar(rock, key) : null;
        boolean start = queue == null || queue.length != 5 || !entry.fingerprint.equals(queue[0])
            || now < Long.parseLong(queue[2]) || now - Long.parseLong(queue[2]) > p.number(2);
        if (start)
            queue = new String[] { entry.fingerprint, getServerFrame() + "/" + now, Long.toString(now), "-", "-" };
        queue[pilot - 1] = objectKey(tug);
        ensure(utils.setScriptVar(rock, key, queue), "Cannot retain the tractor contact");
        if (start)
        {
            dictionary data = new dictionary();
            data.put("sample", queue[1]);
            if (!messageTo(rock, "outpostMotionTugs", data, 0, false))
            {
                utils.removeScriptVar(rock, key);
                return false;
            }
        }
        return true;
    }

    /** Only the current server-owned queue contributes to a flush. */
    public static Tow flushTugs(String id, obj_id rock, String sample) throws InterruptedException
    {
        Entry entry = outpost_extension.require(id, "M491");
        Profile p = tractors(entry, rock);
        String key = p.key + "Pulses";
        if (!utils.hasScriptVar(rock, key))
            return null;
        String[] queue = utils.getStringArrayScriptVar(rock, key);
        if (queue == null || queue.length != 5 || !entry.fingerprint.equals(queue[0]) || !queue[1].equals(sample))
            return null;
        ensure(utils.removeScriptVar(rock, key), "Could not consume the tractor sample");
        long age = instant() - Long.parseLong(queue[2]);
        if (age < 0 || age > p.number(2))
            return null;
        return tow(id, rock, "-".equals(queue[3]) ? null : object(queue[3]),
            "-".equals(queue[4]) ? null : object(queue[4]));
    }

    public static final class Corridor
    {
        public final int frame;
        public final vector from, to;
        public final long flightMillis;
        public final obj_id obstruction;
        public final double secondsToContact;
        public final boolean clear;

        private Corridor(int tick, vector start, vector end, long ms, obj_id hit, double time)
        {
            frame = tick;
            from = start;
            to = end;
            flightMillis = ms;
            obstruction = hit;
            clear = hit == null;
            secondsToContact = clear ? -1 : time;
        }
    }

    /** A short, same-scene, constant-velocity final approach. Test both
     * endpoints, including a stationary arrival when start equals end. */
    public static Corridor corridor(String id, obj_id controller, obj_id ship, location arrival, long flightMs)
        throws InterruptedException
    {
        Entry entry = outpost_extension.require(id, "M492");
        Profile p = new Profile(entry, controller, "fragments", "maxFlightMs");
        return scan(p,ship,arrival,flightMs);
    }

    /** A crew reading along the hull's forward axis for the signed horizon.
     * It makes no claim about drift, steering or the path of a jump. */
    public static Corridor scanAhead(String id, obj_id console, obj_id actor) throws InterruptedException
    {
        Entry entry = outpost_extension.require(id,"M492");
        Profile p = new Profile(entry,console,"fragments","maxFlightMs");
        outpost_items_support.withinReach(actor,console);
        obj_id cell = getContainedBy(console);
        ensure(person(actor) && localObject(cell) && sameId(cell,getLocation(console).cell) &&
            sameId(cell,getContainedBy(actor)) && isSpaceScene() && isObjectPersisted(console),
            "Stand beside the installed cabin scanner");
        obj_id ship = getContainedBy(cell);
        ensure(hull(ship) && space_utils.isShipWithInterior(ship) && hasObjVar(console,"outpost.motion.courseShip") &&
            sameId(ship,getObjIdObjVar(console,"outpost.motion.courseShip")),
            "This scanner belongs to another ship");
        obj_id pilot = getShipPilot(ship);
        ensure(person(pilot) && sameId(ship,getPilotedShip(pilot)) &&
            (sameId(actor,getOwner(ship)) || sameId(getGroupObject(actor),getGroupObject(pilot))),
            "The ship owner or a member of the current pilot's group must use this console");
        int frame = getServerFrame();
        transform body = getTransform_o2w(ship);
        double speed = getShipCurrentSpeed(ship);
        ensure(body != null && Double.isFinite(speed) && speed > 0,"The ship needs a positive forward speed");
        long horizon = p.number(1);
        vector from = pos(getLocation(ship)), ahead = unit(body.getLocalFrameK_p());
        vector to = advance(from,ahead,speed * (horizon / 1000.0));
        ensure(length(delta(to,from)) > 0,"The forward projection is below native precision");
        Corridor result = scan(p,ship,point(to),horizon);
        ensure(result.frame == frame,"Rescan after the ship's movement update");
        return result;
    }

    private static Corridor scan(Profile p, obj_id ship, location arrival, long flightMs)
    {
        ensure(hull(ship) && p.number(1) <= p.lifetime() && flightMs > 0 && flightMs <= p.number(1),
            "Check the freighter and the reserved approach duration");
        int frame = getServerFrame();
        vector start = pos(getLocation(ship)), end = pos(arrival);
        double seconds = flightMs / 1000.0;
        vector relative = delta(end, start);
        vector rate = vec(relative.x / seconds, relative.y / seconds, relative.z / seconds);
        double envelope = radius(ship);
        float nativeRadius = (float)envelope;
        ensure(outpost_clearance.sphere(arrival, nativeRadius), "Arrival fails the native clearance check");
        obj_id blocker = null;
        double earliest = Double.POSITIVE_INFINITY;
        for (String name : p.term(0).split(","))
        {
            obj_id piece = object(name);
            vector motion = velocity(piece);
            vector initial = delta(pos(getLocation(piece)), start);
            double touch = firstTouch(initial, delta(motion, rate), radius(piece) + envelope);
            if (touch <= seconds && (touch < earliest || (touch == earliest && piece.compareTo(blocker) < 0)))
            {
                blocker = piece;
                earliest = touch;
            }
        }
        ensure(getServerFrame() == frame, "Debris moved during the scan. Resample before departure");
        return new Corridor(frame, start, end, flightMs, blocker, earliest);
    }
}
