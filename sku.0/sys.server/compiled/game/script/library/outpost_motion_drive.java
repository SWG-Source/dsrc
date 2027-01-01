package script.library;

import script.location;
import script.obj_id;
import script.transform;
import script.vector;
import script.library.outpost_release.Entry;

/** Additional limits for the authoritative controller. This deliberately
 * does not overwrite the character's own movement attributes. */
public final class outpost_motion_drive extends outpost_motion_support
{
    private outpost_motion_drive() {}

    public static final class Support
    {
        public final boolean hold;
        public final boolean water;
        public final double turnDegreesPerSecond, landDegreesPerSecond, waterDegreesPerSecond;
        public final location lastSupported;

        private Support(Profile p, boolean stop, boolean afloat, location last)
        {
            hold = stop;
            water = afloat;
            landDegreesPerSecond = p.number(1) / 1000.0;
            waterDegreesPerSecond = p.number(2) / 1000.0;
            turnDegreesPerSecond = stop ? 0 : afloat ? waterDegreesPerSecond : landDegreesPerSecond;
            lastSupported = last;
        }
    }

    private static Profile sled(Entry entry, obj_id mount) throws InterruptedException
    {
        Profile p = new Profile(entry, mount, "halfLengthCm", "landTurnMdeg", "waterTurnMdeg", "wadeCm", "exitCm");
        p.vehicleBinding();
        ensure(p.binding.list("surfaces").length == 2, "The sled requires land and water support");
        return p;
    }

    private static int medium(location spot)
    {
        if (!outside(spot))
            return -1;
        // Body origin can be above the surface even on a floating hull.
        // Classify the contact column at the bed, never at the pilot's height.
        outpost_clearance.Bed bed = outpost_clearance.bed(spot, 0f);
        return bed == null ? -1 : bed.submerged ? 1 : 0;
    }

    /** Sample both ends of the contact line at the signed half length. A
     * mixed footprint retains the previous mode instead of chattering. */
    public static Support shoreline(String id, obj_id mount) throws InterruptedException
    {
        Entry entry = outpost_extension.require(id, "M405");
        Profile p = sled(entry, mount);
        String[] saved = p.read(2);
        ensure(saved == null || "wet".equals(saved[0]) || "dry".equals(saved[0]), "Invalid sled state");
        boolean wet = saved != null && "wet".equals(saved[0]);
        location last = saved == null ? null : point(unpack(saved[1]));
        location center = getLocation(mount);
        transform body = getTransform_o2w(mount);
        vector axis = body == null ? null : body.getLocalFrameK_p();
        if (!outpost_motion_crew.drives(mount, getRiderId(mount)) || !outside(center) || !usable(axis)
            || (axis.x == 0 && axis.z == 0))
            return new Support(p, true, wet, last);
        vector forward = unit(vec(axis.x, 0, axis.z));
        int bow = medium(point(advance(pos(center), forward, p.metres(0))));
        int stern = medium(point(advance(pos(center), forward, -p.metres(0))));
        int middle = medium(center);
        if (bow < 0 || stern < 0 || middle < 0 || (bow == stern && bow != middle))
            return new Support(p, true, wet, last);
        if (bow == stern)
            wet = bow == 1;
        else if (saved == null)
            wet = middle == 1;
        String mode = wet ? "wet" : "dry", position = pack(pos(center));
        if (saved == null || !mode.equals(saved[0]) || !position.equals(saved[1]))
            p.save(mode, position);
        return new Support(p, false, wet, new location(center));
    }

    /** The movement adapter must use this exact exit and recheck it at
     * commit. Never turn a denied exit into a default native dismount. */
    public static boolean mayDismount(String id, obj_id mount, obj_id rider, location exit)
        throws InterruptedException
    {
        Entry entry = outpost_extension.require(id, "M405");
        Profile p = sled(entry, mount);
        return sameId(mount, getMountId(rider)) && medium(exit) >= 0
            && outpost_motion_crew.exitSpot(mount, rider, exit, p.metres(4), p.metres(3));
    }

    public static final class Power
    {
        public final double leftHeat, rightHeat;
        public final int leftBoost, rightBoost, powerCeiling, unboostedPermille;
        public final long cutoutUntilMillis, remainingMillis, nextChangeMillis;

        private Power(Profile p, double a, double b, int left, int right, long until, long now)
        {
            leftHeat = a;
            rightHeat = b;
            leftBoost = left;
            rightBoost = right;
            unboostedPermille = p.number(3);
            powerCeiling = until > 0 ? unboostedPermille : 1000;
            cutoutUntilMillis = until;
            remainingMillis = Math.max(0, until - now);
            // Trip and release are the only autonomous power transitions.
            // Keep the heat journal quiet between these and driver inputs.
            double next = Math.min(untilTrip(a, left, p), untilTrip(b, right, p));
            nextChangeMillis = until > 0 ? until : !Double.isFinite(next) ? Long.MAX_VALUE
                : Math.addExact(now, (long)Math.ceil(next));
        }
    }

    private static Profile engines(Entry entry, obj_id device, obj_id mount) throws InterruptedException
    {
        Profile p = new Profile(entry, device, "heatMs", "coolMs", "cutMs", "limitPermille");
        ensure(present(mount) && !isSpaceScene() && vehicle.isVehicle(mount)
            && p.binding.value("vehicle").equals(getTemplateName(mount))
            && p.binding.value("vehicle").equals(vehicle.getVehicleTemplate(device))
            && sameId(callable.getCallableCD(mount), device) && sameId(callable.getCDCallable(device), mount),
            "Use the installed vehicle and its own persistent control device");
        return p;
    }

    /** A provisioning hook, never a reconnect or load hook. */
    public static boolean commissionEngines(String id, obj_id device, obj_id mount) throws InterruptedException
    {
        Entry entry = outpost_extension.require(id, "M409");
        Profile p = engines(entry, device, mount);
        if (p.read(6) != null || isIdValid(getRiderId(mount)))
            return false;
        p.save(Long.toString(instant()), "0", "0", "0", "0", "0");
        return true;
    }

    private static double heat(double value, int throttle, double ms, Profile p)
    {
        double slope = throttle == 0 ? -1.0 / p.number(1) : throttle / (1000.0 * p.number(0));
        return Math.max(0, Math.min(1, value + ms * slope));
    }

    private static double untilTrip(double value, int throttle, Profile p)
    {
        return throttle == 0 ? Double.POSITIVE_INFINITY : (1 - value) * p.number(0) * 1000.0 / throttle;
    }

    /** Boost requests are in per mille. Last accepted loads run until the
     * next sample or the first trip. A trip suppresses BOTH loads. */
    public static Power boost(String id, obj_id device, obj_id mount, obj_id driver, int left, int right)
        throws InterruptedException
    {
        Entry entry = outpost_extension.require(id, "M409");
        Profile p = engines(entry, device, mount);
        ensure(outpost_motion_crew.drives(mount, driver) && left >= 0 && left <= 1000 && right >= 0 && right <= 1000,
            "Require the actual driver and two normalized boost requests");
        String[] row = p.read(6);
        ensure(row != null, "Boost unavailable until the original engine ledger is restored");
        long now = instant(), last = Long.parseLong(row[0]), until = Long.parseLong(row[5]);
        double a = Double.parseDouble(row[1]), b = Double.parseDouble(row[2]);
        int oldLeft = Integer.parseInt(row[3]), oldRight = Integer.parseInt(row[4]);
        ensure(last > 0 && now >= last && a >= 0 && a <= 1 && b >= 0 && b <= 1
            && oldLeft >= 0 && oldLeft <= 1000 && oldRight >= 0 && oldRight <= 1000
            && (until == 0 || (until > last && oldLeft == 0 && oldRight == 0)),
            "Quarantine the engine ledger before restoring boost");
        long elapsed = now - last;
        double trip = Math.min(untilTrip(a, oldLeft, p), untilTrip(b, oldRight, p));
        double active = Math.min(elapsed, trip);
        a = heat(a, oldLeft, active, p);
        b = heat(b, oldRight, active, p);
        if (trip <= elapsed)
        {
            long crossed = Math.addExact(last, (long)Math.ceil(trip));
            until = Math.addExact(crossed, p.number(2));
            a = heat(a, 0, now - crossed, p);
            b = heat(b, 0, now - crossed, p);
        }
        if (now >= until)
            until = 0;
        if (until > 0)
            left = right = 0;
        p.save(Long.toString(now), Double.toString(a), Double.toString(b),
            Integer.toString(left), Integer.toString(right), Long.toString(until));
        return new Power(p, a, b, left, right, until, now);
    }
}
