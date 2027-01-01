package script.library;

import script.obj_id;
import script.transform;
import script.vector;
import script.library.outpost_release.Entry;

/** The movement adapter consumes one envelope for actuation, corrections
 * and weapon dispatch. No ship or engine equipment statistics are rewritten. */
public final class outpost_motion_flight extends outpost_motion_support
{
    private outpost_motion_flight() {}

    private static Profile wingProfile(Entry entry, obj_id ship, boolean requireDrive) throws InterruptedException
    {
        boolean drive = outpost_extension.configurationText(entry).contains("\ncombatTravelMs=");
        ensure(drive || !requireDrive, "Enroll the mechanical drive with both travel times and slot lists");
        Profile p = drive ? new Profile(entry, ship, "combatCms", "cruiseCms", "combatTravelMs", "cruiseTravelMs",
            "combatSlots", "cruiseSlots", "movingWeapons") : new Profile(entry, ship, "combatCms", "cruiseCms");
        p.shipBinding();
        ensure(p.number(0) > 0 && p.number(1) > p.number(0), "Review the combat and cruise limits");
        return p;
    }

    public static final class Foils
    {
        public final int frame;
        public final String mode;
        public final double metresPerSecond;
        public final boolean movingHardpointsEnabled;

        private Foils(int tick, String state, double speed, boolean fire)
        {
            frame = tick;
            mode = state;
            metresPerSecond = speed;
            movingHardpointsEnabled = fire;
        }
    }

    /** The two contacts are confirmed mechanical feedback, not requests
     * to open the wings. A contradictory or intermediate reading is unsafe. */
    public static Foils interlock(String id, obj_id ship, boolean combatContact, boolean cruiseContact)
        throws InterruptedException
    {
        Entry entry = outpost_extension.require(id, "M420");
        Profile p = wingProfile(entry, ship, false);
        int frame = getServerFrame();
        String[] old = p.samples(4);
        double speed = Math.abs(getShipCurrentSpeed(ship));
        double ceiling = getShipActualSpeedMaximum(ship);
        boolean valid = getShipHasWings(ship) && Double.isFinite(speed) && Double.isFinite(ceiling) && ceiling > 0;
        boolean opened = hasCondition(ship, CONDITION_WINGS_OPENED);
        boolean combat = opened && combatContact && !cruiseContact;
        boolean cruise = !opened && !combatContact && cruiseContact;
        String mode = !valid ? "hold" : combat ? "combat" : cruise ? "cruise" : "unlocked";
        double allowed = valid ? Math.min(ceiling, p.metres(cruise ? 1 : 0)) : 0;
        boolean fire = valid && combat && speed <= allowed;
        // Repeated checks can only narrow the frame's joint permission.
        // A mode conflict cannot grant a new lock until the next frame.
        if (old != null && Integer.parseInt(old[0]) == frame)
        {
            if (!mode.equals(old[1]))
                mode = !valid || "hold".equals(old[1]) ? "hold" : "unlocked";
            allowed = Math.min(allowed, Double.parseDouble(old[2]));
            fire = fire && "combat".equals(mode) && "fire".equals(old[3]) && speed <= allowed;
        }
        ensure(frame == getServerFrame(), "Wing contacts span multiple frames");
        p.sample(Integer.toString(frame), mode, Double.toString(allowed), fire ? "fire" : "safe");
        return new Foils(frame, mode, allowed, fire);
    }

    private static int[] slots(String source, int last)
    {
        String[] terms = source.split(",", -1);
        ensure(terms.length <= last + 1, "Too many actuator stations");
        int[] list = new int[terms.length];
        int before = -1;
        for (int i = 0; i < list.length; ++i)
        {
            int slot = Integer.parseInt(terms[i]);
            ensure(slot > before && slot <= last && terms[i].equals(Integer.toString(slot)),
                "Use ascending, distinct native slot numbers");
            list[i] = slot;
            before = slot;
        }
        return list;
    }

    public static final class Station
    {
        public final Foils limits;
        public final boolean mayFire;

        private Station(Foils limits, boolean moving)
        {
            this.limits = limits;
            mayFire = !moving || limits.movingHardpointsEnabled;
        }
    }

    // The engine publishes floats. Compare against the identical cap used
    // by its model, rounding down if a centimetre limit lies between floats.
    private static float nativeCap(double maximum)
    {
        float cap = (float)maximum;
        return cap > maximum ? Math.nextDown(cap) : cap;
    }

    /** An opt-in server actuator. The stock condition is the requested end.
     * Each end needs its own signed travel time and installed drive hardware.
     * Progress is local to this controller and never restored from a proxy. */
    public static Station actuate(String id, obj_id ship, int weaponIndex, float nativeMaximum,
        float elapsedSeconds, int interruptions) throws InterruptedException
    {
        Entry entry = outpost_extension.require(id, "M420");
        Profile p = wingProfile(entry, ship, true);
        int[] combat = slots(p.term(4), ship_chassis_slot_type.SCST_weapon_0 - 1);
        int[] cruise = slots(p.term(5), ship_chassis_slot_type.SCST_weapon_0 - 1);
        int[] stations = slots(p.term(6), 99);
        ensure(interruptions >= 0 && interruptions < (2 << ship_chassis_slot_type.SCST_weapon_0)
            && weaponIndex >= -1 && weaponIndex <= 99 && Float.isFinite(nativeMaximum) && nativeMaximum >= 0
            && Float.isFinite(elapsedSeconds) && elapsedSeconds >= 0 && p.number(2) > 0 && p.number(3) > 0,
            "Invalid foil actuator input");
        int tick = getServerFrame();
        boolean opened = hasCondition(ship, CONDITION_WINGS_OPENED);
        ensure(getShipHasWings(ship), "The signed flight actuator requires a hull with native wings");
        boolean powered = true;
        // The native owner remembers even a remove-and-refit in the same
        // frame. A sensor change on an unrelated assembly cannot jam a drive.
        boolean reset = (interruptions & 1) != 0;
        int badFlags = ship_component_flags.SCF_disabled | ship_component_flags.SCF_lowPower
            | ship_component_flags.SCF_disabledNeedsPower | ship_component_flags.SCF_demolished;
        StringBuilder drive = new StringBuilder(opened ? "combat" : "cruise");
        for (int slot : opened ? combat : cruise)
        {
            reset |= (interruptions & (2 << slot)) != 0;
            if (!isShipSlotInstalled(ship, slot) || (getShipComponentFlags(ship, slot) & badFlags) != 0
                || !(getShipComponentHitpointsCurrent(ship, slot) > 0))
            {
                powered = false;
                break;
            }
            int crc = getShipComponentCrc(ship, slot);
            if (crc == 0)
            {
                powered = false;
                break;
            }
            drive.append('/').append(crc);
        }
        String key = p.key + ".actuator";
        String[] last = reset || !utils.hasLocalVar(ship, key) ? null : utils.getStringArrayLocalVar(ship, key);
        boolean known = last != null && last.length == 6 && entry.fingerprint.equals(last[0]);
        int frames = known ? tick - Integer.parseInt(last[1]) : -1;
        int duration = p.number(opened ? 2 : 3);
        String target = powered ? drive.toString() : "jam";
        double travel = 0;
        if (known && powered && target.equals(last[2]) && (frames == 0 || frames == 1))
        {
            travel = Double.parseDouble(last[3]);
            ensure(Double.isFinite(travel) && travel >= 0 && travel <= duration, "Unknown foil position");
            if (frames == 1)
                travel = Math.min(duration, travel + elapsedSeconds * 1000.0);
        }
        boolean locked = powered && travel >= duration;
        double speed = Math.abs(getShipCurrentSpeed(ship));
        boolean valid = Double.isFinite(speed) && nativeMaximum > 0;
        double cap = valid ? nativeCap(Math.min(nativeMaximum, p.metres(locked && !opened ? 1 : 0))) : 0;
        boolean fire = valid && locked && opened && speed <= cap;
        if (frames == 0)
        {
            cap = Math.min(cap, Double.parseDouble(last[4]));
            fire = fire && "fire".equals(last[5]) && speed <= cap;
        }
        ensure(tick == getServerFrame() && utils.setLocalVar(ship, key, new String[] { entry.fingerprint,
            Integer.toString(tick), target, Double.toString(travel), Double.toString(cap), fire ? "fire" : "safe" }),
            "Cannot confirm the current actuator frame");
        String mode = !valid ? "hold" : !powered ? "jam" : !locked ? "unlocked" : opened ? "combat" : "cruise";
        return new Station(new Foils(tick, mode, cap, fire), java.util.Arrays.binarySearch(stations, weaponIndex) >= 0);
    }

    public static final class Turn
    {
        public final int frame;
        public final double sampledSpeed;
        public final double degreesPerSecond;
        public final vector heading;
        public final boolean hold;

        private Turn(int tick, double speed, double rate, vector forward, boolean stop)
        {
            frame = tick;
            sampledSpeed = speed;
            degreesPerSecond = rate;
            heading = forward;
            hold = stop;
        }
    }

    private static double rate(Profile p, double speed, double maximum)
    {
        double fraction = speed * 1000.0 / maximum;
        int prevX = -1, prevY = 0;
        for (String knot : p.term(0).split(","))
        {
            String[] parts = parts(knot, ":", 2);
            int x = Integer.parseInt(parts[0]), y = Integer.parseInt(parts[1]);
            if (fraction <= x)
            {
                ensure(prevX >= 0 || x == 0, "Incomplete throttle curve");
                double result = prevX < 0 ? y : prevY + (y - (double)prevY) * ((fraction - prevX) / (x - prevX));
                return result / 1000.0;
            }
            prevX = x;
            prevY = y;
        }
        throw new IllegalArgumentException("Speed outside the reviewed hull curve");
    }

    /** The native owner captures speed once, then imposes this angular
     * rate on every absolute heading inside that frame. Inputs and result
     * use radians per second, matching ShipDynamicsModel. */
    public static float turnRate(String id, obj_id ship, float maximum, float yaw, float pitch,
        float elapsedSeconds, boolean reset) throws InterruptedException
    {
        Entry entry = outpost_extension.require(id, "M433");
        Profile p = new Profile(entry, ship, "turn", "maxStepMs");
        p.shipBinding();
        double speed = Math.abs(getShipCurrentSpeed(ship));
        if (!Float.isFinite(maximum) || !Double.isFinite(speed) || maximum <= 0 || speed > maximum
            || !Float.isFinite(yaw) || !Float.isFinite(pitch) || yaw <= 0 || pitch <= 0
            || !Float.isFinite(elapsedSeconds) || elapsedSeconds <= 0 || elapsedSeconds > p.number(1) / 1000.f)
            throw new IllegalStateException("Wait for an in-range speed, functional engine and current hull frame");
        if (reset)
            return 0;
        return nativeCap(Math.min(Math.min(yaw, pitch), Math.toRadians(rate(p, speed, maximum))));
    }

    private static vector cross(vector a, vector b)
    {
        return vec((double)a.y*b.z - (double)a.z*b.y, (double)a.z*b.x - (double)a.x*b.z,
                   (double)a.x*b.y - (double)a.y*b.x);
    }

    // Turn along the shortest great-circle arc. At a half turn there are
    // two equally short directions. Preserve the hull's current starboard.
    private static vector limited(vector from, vector to, vector right, double radians)
    {
        if (radians <= 0)
            return from;
        vector axis = cross(from, to);
        double angle = Math.atan2(length(axis), dot(from, to));
        if (angle <= radians)
            return to;
        vector tangent = length(axis) > 0 ? unit(cross(axis, from)) : unit(cross(cross(from, right), from));
        double x = Math.cos(radians), y = Math.sin(radians);
        return unit(vec(x*from.x + y*tangent.x, x*from.y + y*tangent.y, x*from.z + y*tangent.z));
    }

    private static Turn frozen(Profile p, int frame, long now, String[] old, vector anchor, double speed)
        throws InterruptedException
    {
        // A failed first sample consumes this frame. A new confirmed
        // anchor must follow before another angular budget can accrue.
        ensure(frame == getServerFrame(), "Invalid flight sample crossed a frame");
        p.sample(Integer.toString(frame), Long.toString(now), anchor == null ? "-" : old[2],
            anchor == null ? "-" : old[3], Double.toString(speed), "0", "0");
        return new Turn(frame, speed, 0, anchor, true);
    }

    /** Submit absolute desired world-forward vectors. Player, AI and
     * correction requests in one frame all start from the same snapshot.
     * Repeated input cannot compound the frame's angular budget. */
    public static Turn steer(String id, obj_id ship, vector desired) throws InterruptedException
    {
        Entry entry = outpost_extension.require(id, "M433");
        Profile p = new Profile(entry, ship, "turn", "maxStepMs");
        p.shipBinding();
        int frame = getServerFrame();
        long now = instant();
        String[] old = p.samples(7);
        vector anchor = old == null || "-".equals(old[2]) ? null : unit(unpack(old[2]));
        double oldSpeed = old == null ? 0 : Double.parseDouble(old[4]);
        double previousRate = old == null ? 0 : Double.parseDouble(old[5]);
        double previousBudget = old == null ? 0 : Double.parseDouble(old[6]);
        long last = old == null ? now : Long.parseLong(old[1]);
        ensure(last > 0 && Double.isFinite(oldSpeed) && oldSpeed >= 0 && Double.isFinite(previousRate) && previousRate >= 0
            && Double.isFinite(previousBudget) && previousBudget >= 0, "Invalid recorded flight state");
        if (now < last)
            return frozen(p, frame, last, old, anchor, oldSpeed);
        if (old != null && frame == Integer.parseInt(old[0]))
        {
            if (previousRate == 0)
                return new Turn(frame, oldSpeed, 0, anchor, true);
            if (now - last > p.number(1))
                return frozen(p, frame, now, old, anchor, oldSpeed);
            vector right = unit(unpack(old[3]));
            return new Turn(frame, oldSpeed, previousRate,
                limited(anchor, unit(desired), right, previousBudget), previousBudget == 0);
        }

        transform body = getTransform_o2w(ship);
        double speed = Math.abs(getShipCurrentSpeed(ship));
        double maximum = getShipActualSpeedMaximum(ship);
        double yaw = getShipActualYawRateMaximumDegrees(ship), pitch = getShipActualPitchRateMaximumDegrees(ship);
        if (body == null || !Double.isFinite(speed) || !Double.isFinite(maximum) || maximum <= 0
            || speed > maximum || !Double.isFinite(yaw) || !Double.isFinite(pitch) || yaw <= 0 || pitch <= 0)
            return frozen(p, frame, now, old, anchor, oldSpeed);

        vector observed = body.getLocalFrameK_p(), right = body.getLocalFrameI_p();
        if (!usable(observed) || !usable(right) || length(observed) == 0 || length(right) == 0)
            return frozen(p, frame, now, old, anchor, oldSpeed);
        observed = unit(observed);
        right = unit(right);
        // Never adopt a correction outside the preceding reachable cone.
        vector confirmed = anchor == null ? observed : limited(anchor, observed, unit(unpack(old[3])), previousBudget);
        double allowed = Math.min(Math.min(yaw, pitch), rate(p, speed, maximum));
        long elapsed = now - last;
        double budget = previousRate == 0 || elapsed > p.number(1) ? 0 : Math.min(Math.PI, Math.toRadians(allowed) * elapsed / 1000.0);
        ensure(frame == getServerFrame(), "Flight samples span multiple frames");
        p.sample(Integer.toString(frame), Long.toString(now), pack(confirmed), pack(right),
            Double.toString(speed), Double.toString(allowed), Double.toString(budget));
        vector heading = limited(confirmed, unit(desired), right, budget);
        return new Turn(frame, speed, allowed, heading, budget == 0);
    }
}
