package script.library;

import script.location;
import script.obj_id;
import script.transform;
import script.vector;
import script.library.outpost_release.Entry;

/** M424. A single persistent airlock coordinator. It can veto a boarding
 * operation. It never authorizes a cross-cell warp or edits access rights. */
public final class outpost_motion_dock extends outpost_motion_support
{
    private outpost_motion_dock() {}

    public static final class Passage
    {
        public final long serial;
        public final obj_id traveler;
        public final obj_id confirmedHull;
        public final String phase;
        public final boolean portalsOpen;
        public final location recovery;

        private Passage(String[] row, location safe)
        {
            serial = Long.parseLong(row[0]);
            traveler = object(row[1]);
            phase = row[2];
            confirmedHull = object(row["arrived".equals(phase) ? 4 : 3]);
            portalsOpen = "crossing".equals(phase);
            recovery = safe == null ? null : new location(safe);
        }
    }

    private static Profile route(Entry entry, obj_id origin) throws InterruptedException
    {
        Profile p = new Profile(entry, origin, "departureHull", "arrivalHull", "departureCell",
            "maxGapCm", "headingPermille", "entryCm", "transferMs");
        Entry b = p.binding;
        ensure(isSpaceScene() && "galaxy.transit/1".equals(b.capability)
            && b.number("deployment") == outpost_release.sequence() && b.number("origin") == origin.getValue()
            && b.number("capacity") == 1 && b.number("cooldown") == 0
            && "owner".equals(b.value("travelers")) && "same-cell".equals(b.value("mode"))
            && "retain-origin".equals(b.value("fallback")) && "free".equals(b.value("fare")),
            "Use the current one-person return-to-origin route");
        outpost_items_support.installed(origin, b);
        return p;
    }

    private static obj_id aboard(obj_id station, String cell, String template)
    {
        if (!present(station))
            return null;
        location at = getLocation(station);
        if (!finite(at) || !localObject(at.cell) || !sameId(at.cell, getContainedBy(station))
            || !cell.equals(getCellName(at.cell)))
            return null;
        obj_id ship = getContainedBy(at.cell);
        return hull(ship) && template.equals(getTemplateName(ship)) && space_utils.isShipWithInterior(ship)
            && sameId(at.cell, getCellId(ship, cell)) ? ship : null;
    }

    private static obj_id destination(Profile p)
    {
        return obj_id.getObjId(p.binding.number("destination"));
    }

    private static boolean faces(Profile p, obj_id target)
    {
        transform a = getTransform_o2w(p.host), b = getTransform_o2w(target);
        if (a == null || b == null || !usable(a.getPosition_p()) || !usable(b.getPosition_p()))
            return false;
        vector dx = delta(b.getPosition_p(), a.getPosition_p());
        double distance = length(dx);
        if (distance > p.metres(3))
            return false;
        vector fa = a.getLocalFrameK_p(), fb = b.getLocalFrameK_p();
        if (!usable(fa) || !usable(fb) || length(fa) == 0 || length(fb) == 0)
            return false;
        double minimum = p.number(4) / 1000.0;
        double facing = -dot(fa, fb) / (length(fa) * length(fb));
        return facing >= minimum && (distance == 0 || (dot(fa, dx) >= minimum * length(fa) * distance
            && -dot(fb, dx) >= minimum * length(fb) * distance));
    }

    private static boolean clear(obj_id actor, location at)
    {
        if (!person(actor) || !finite(at) || !localObject(at.cell))
            return false;
        float radius = getObjectCollisionRadius(actor);
        if (!Float.isFinite(radius) || radius <= 0 || !outpost_clearance.standing(at, radius))
            return false;
        obj_id[] others = getCreaturesInRange(at, radius);
        if (others != null)
            for (obj_id other : others)
                if (!sameId(actor, other))
                    return false;
        return true;
    }

    private static boolean aligned(Profile p, obj_id actor, obj_id from, obj_id to, obj_id startCell, obj_id endCell)
    {
        obj_id end = destination(p);
        String[] where = parts(p.binding.value("arrival"), "[@,]", 4);
        if (!sameId(from, aboard(p.host, p.term(2), p.term(0))) || !sameId(actor, getOwner(from))
            || !sameId(to, aboard(end, where[0], p.term(1))) || sameId(from,to)
            || !sameId(startCell, getLocation(p.host).cell)
            || !sameId(endCell, getLocation(end).cell)
            || !outpost_items_support.pinned(end, p.binding, outpost_items_support.ROOT + "arrival"))
            return false;
        location at = getLocation(end);
        return at.x == Float.parseFloat(where[1]) && at.y == Float.parseFloat(where[2])
            && at.z == Float.parseFloat(where[3]) && getObjectCollisionRadius(end) == 0
            && faces(p, end) && clear(actor, at);
    }

    private static boolean arrived(obj_id actor, location point, obj_id marker, Profile p)
    {
        return person(actor) && sameId(point.cell, getContainedBy(actor))
            && near(getLocation(actor), point, p.metres(5)) && canSee(actor, marker);
    }

    private static obj_id source(Profile p, obj_id actor) throws InterruptedException
    {
        outpost_items_support.peaceful(actor);
        outpost_items_support.withinReach(actor,p.host);
        obj_id from = aboard(p.host,p.term(2),p.term(0));
        ensure(isIdValid(from) && sameId(actor,getOwner(from)) && arrived(actor,getLocation(p.host),p.host,p),
            "Stand at your ship's departure marker");
        return from;
    }

    /** A cabin-local readout. The operator may use the endpoints of the
     * same-room definition as survey marks. They convey no right to move. */
    public static String inspectAirlock(String id, obj_id origin, obj_id actor) throws InterruptedException
    {
        Entry entry = outpost_extension.require(id,"M424");
        Profile p = route(entry,origin);
        obj_id from = source(p,actor);
        String[] old = p.read(10);
        if (old != null && !("arrived".equals(old[2]) || "returned".equals(old[2])))
        {
            if (!sameId(actor,object(old[1]))) return "occupied";
            // A returning owner can confirm recovery only by physically
            // standing at the recorded departure point. While still on
            // the source ship, recheck geometry before reporting a transit.
            return reconcile(id,origin,Long.parseLong(old[0]),false).phase;
        }
        int frame = getServerFrame();
        obj_id end = destination(p);
        obj_id to = aboard(end,parts(p.binding.value("arrival"),"[@,]",4)[0],p.term(1));
        if (!isIdValid(to) || sameId(from,to)) return "unpaired";
        location start = getLocation(actor);
        if (!clear(actor,start)) return "blocked";
        boolean ready = aligned(p,actor,from,to,start.cell,getLocation(end).cell);
        return ready && frame == getServerFrame() ? "aligned" : "hold";
    }

    /** Authority loss breaks the continuity needed to confirm arrival.
     * Claim no successful placement from an interrupted crossing. */
    public static void recoverAirlock(String id, obj_id origin) throws InterruptedException
    {
        Entry entry = outpost_extension.require(id,"M424");
        Profile p = route(entry,origin);
        String[] old = p.read(10);
        if (old != null && ("crossing".equals(old[2]) || "recover".equals(old[2])))
            reconcile(id,origin,0,true);
    }

    /** Call only in a separately admitted two-ship operation. The stock
     * same-cell transit remains unavailable between these two rooms. */
    public static Passage begin(String id, obj_id origin, obj_id actor) throws InterruptedException
    {
        Entry entry = outpost_extension.require(id, "M424");
        Profile p = route(entry, origin);
        String[] old = p.read(10);
        ensure(old == null || "arrived".equals(old[2]) || "returned".equals(old[2]),
            "Resolve the previous crossing before boarding");
        int frame = getServerFrame();
        obj_id from = source(p,actor);
        obj_id end = destination(p);
        obj_id to = aboard(end, parts(p.binding.value("arrival"), "[@,]", 4)[0], p.term(1));
        location start = getLocation(actor);
        ensure(isIdValid(to) && !from.equals(to) && clear(actor, start),
            "Check both hulls, the source room and a safe return point");
        long serial = old == null ? 1 : Math.addExact(Long.parseLong(old[0]), 1);
        long now = instant();
        String[] row = { Long.toString(serial), objectKey(actor), "crossing", objectKey(from), objectKey(to),
            objectKey(start.cell), objectKey(getLocation(end).cell), pack(vec(start.x, start.y, start.z)),
            Long.toString(now), Long.toString(now + p.number(6)) };
        ensure(aligned(p,actor,from,to,start.cell,object(row[6])) && getServerFrame() == frame,
            "Airlocks out of alignment or arrival obstructed");
        p.save(row);
        return new Passage(row, null);
    }

    /** Call before either portal moves, each movement frame and on re-entry.
     * A separation wins over any as-yet unconfirmed arrival. */
    public static Passage reconcile(String id, obj_id origin, long serial, boolean separating)
        throws InterruptedException
    {
        Entry entry = outpost_extension.require(id, "M424");
        Profile p = route(entry, origin);
        String[] row = p.read(10);
        ensure(row != null && (serial == 0 || serial == Long.parseLong(row[0])), "No matching crossing");
        obj_id actor = object(row[1]);
        if ("crossing".equals(row[2]))
        {
            long now = instant();
            if (separating || serial == 0 || now < Long.parseLong(row[8])
                || now >= Long.parseLong(row[9]) ||
                   !aligned(p,actor,object(row[3]),object(row[4]),object(row[5]),object(row[6])))
                row[2] = "recover";
            else if (arrived(actor, getLocation(destination(p)), destination(p), p))
                row[2] = "arrived";
            else if (sameId(getLocation(actor).cell, object(row[5])))
                return new Passage(row, null);
            else
                row[2] = "recover";
            p.save(row);
        }
        if (!"recover".equals(row[2]))
        {
            ensure("arrived".equals(row[2]) || "returned".equals(row[2]), "Unrecognized passage state");
            return new Passage(row, null);
        }
        vector v = unpack(row[7]);
        location start = new location(v.x, v.y, v.z, getCurrentSceneName(), object(row[5]));
        if (!sameId(object(row[3]), aboard(origin, p.term(2), p.term(0)))
            || !sameId(start.cell, getLocation(origin).cell) || !clear(actor, start))
            return new Passage(row, null);
        if (!arrived(actor, start, origin, p))
            return new Passage(row, start);
        row[2] = "returned";
        p.save(row);
        return new Passage(row, null);
    }
}
