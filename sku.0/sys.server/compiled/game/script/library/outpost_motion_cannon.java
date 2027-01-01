package script.library;

import java.util.HashSet;
import script.obj_id;
import script.transform;
import script.vector;
import script.library.outpost_release.Entry;

/** M431. One muzzle and ballistic model for observation and shot traversal.
 * The owning fire controller keeps the server-only samples and live bolts. */
public abstract class outpost_motion_cannon extends outpost_motion_support
{
    protected outpost_motion_cannon() {}

    private static Profile cannon(Entry entry, obj_id ship) throws InterruptedException
    {
        Profile p = new Profile(entry, ship, "weapon", "muzzleXcm", "muzzleYcm", "muzzleZcm", "freshMs");
        ensure(p.number(4) <= p.lifetime() && "direct".equals(p.binding.value("guidance"))
            && "server-sweep".equals(p.binding.value("collision")), "Use a direct-fire server sweep");
        return p;
    }

    private static final class Muzzle
    {
        final vector position;
        final int weaponCrc;
        final double speed, seconds;

        Muzzle(Profile p)
        {
            int crc = weapon(p.host, p.number(0));
            weaponCrc = crc;
            speed = getShipComponentDescriptorWeaponProjectileSpeed(crc);
            double range = getShipComponentDescriptorWeaponRange(crc);
            ensure(Double.isFinite(speed) && speed > 0 && Double.isFinite(range) && range > 0
                && !getShipComponentDescriptorWeaponIsMissile(crc)
                && !getShipComponentDescriptorWeaponIsCountermeasure(crc)
                && !getShipComponentDescriptorWeaponIsTractor(crc), "No live direct-fire cannon");
            seconds = Math.min(p.lifetime() / 1000.0, range / speed);
            transform t = getTransform_o2w(p.host);
            ensure(t != null, "Firing transform unavailable");
            vector offset = vec(p.metres(1), p.metres(2), p.metres(3));
            ensure(length(offset) <= radius(p.host), "Muzzle outside the reviewed hull envelope");
            position = t.rotateTranslate_l2p(offset);
            ensure(usable(position), "Invalid muzzle location");
        }
    }

    // Flight owners can supply the actual physics sample timestamp. Older
    // synchronous callers freeze the first invocation time for the frame.
    private static void checkStamp(int frame, long atMs)
    {
        ensure(frame == getServerFrame() && atMs > 0 && atMs <= instant(),
            "Use the current server frame and a confirmed epoch millisecond timestamp");
    }

    public static final class Observation
    {
        private final String pin, stream;
        private final obj_id ship, target;
        private final vector point;
        private final long sequence;
        private final boolean ownerClock;
        public final int frame;
        public final long timeMs;

        private Observation(Profile p, obj_id observed, int tick, long atMs, vector position,
            boolean supplied, String identity, long generation)
        {
            pin = p.feature.fingerprint;
            ship = p.host;
            target = observed;
            stream = identity;
            sequence = generation;
            ownerClock = supplied;
            frame = tick;
            point = position;
            timeMs = atMs;
        }

        private String record()
        {
            return objectKey(target) + ":" + frame + ":" + timeMs + ":" + pack(point) + ":"
                + (ownerClock ? "physics" : "callback") + ":" + sequence;
        }
    }

    private static Observation latest(Profile p) throws InterruptedException
    {
        String[] row = p.samples(2);
        // Older snapshots stored only the target ID. Start a new track.
        if (row == null || row[1].indexOf(':') < 0)
            return null;
        String[] saved = parts(row[1], ":", 6);
        return new Observation(p, object(saved[0]), Integer.parseInt(saved[1]), Long.parseLong(saved[2]),
            unpack(saved[3]), "physics".equals(saved[4]), row[0], Long.parseLong(saved[5]));
    }

    private static Observation capture(Profile p, obj_id target, Observation last, int frame, long atMs,
        boolean ownerClock) throws InterruptedException
    {
        checkStamp(frame, atMs);
        if (!sight(p.host, target) || instant() - atMs >= p.number(4))
        {
            p.sample("-", "-");
            return null;
        }
        vector point = pos(getLocation(target));
        checkStamp(frame, atMs);
        boolean same = last != null && sameId(last.target, target) && last.ownerClock == ownerClock;
        if (same && frame == last.frame)
        {
            // Never derive a second velocity from the same frame. Reject
            // conflicting geometry or a changed source timestamp outright.
            if (atMs >= last.timeMs && instant() - last.timeMs < p.number(4) && (!ownerClock || atMs == last.timeMs)
                && point.x == last.point.x && point.y == last.point.y && point.z == last.point.z)
                return last;
            p.sample("-", "-");
            return null;
        }
        if (same && (frame - last.frame < 0 || atMs <= last.timeMs))
        {
            p.sample("-", "-");
            return null;
        }
        boolean continuous = same && atMs - last.timeMs < p.number(4);
        Observation reading = new Observation(p, target, frame, atMs, point, ownerClock,
            continuous ? last.stream : java.util.UUID.randomUUID().toString(),
            continuous ? Math.addExact(last.sequence, 1L) : 1L);
        p.sample(reading.stream, reading.record());
        return reading;
    }

    /** Discard the preceding observation whenever contact is lost. */
    public static Observation observe(String id, obj_id ship, obj_id target) throws InterruptedException
    {
        Entry entry = outpost_extension.require(id, "M431");
        Profile p = cannon(entry, ship);
        return capture(p, target, latest(p), getServerFrame(), instant(), false);
    }

    public static Observation observeAt(String id, obj_id ship, obj_id target, int frame, long sampledAtMs)
        throws InterruptedException
    {
        Entry entry = outpost_extension.require(id, "M431");
        Profile p = cannon(entry, ship);
        return capture(p, target, latest(p), frame, sampledAtMs, true);
    }

    public static final class Aim
    {
        public final vector muzzle, leadPoint;
        public final double metresPerSecond, secondsAhead;
        public final long expiresAtMs;
        public final int weaponCrc;

        private Aim(Muzzle origin, vector aim, double time, long until)
        {
            muzzle = origin.position;
            weaponCrc = origin.weaponCrc;
            leadPoint = aim;
            metresPerSecond = origin.speed;
            secondsAhead = time;
            expiresAtMs = until;
        }
    }

    /** A null result is an instruction to clear the old cue immediately. */
    public static Aim lead(String id, obj_id ship, obj_id target, Observation previous) throws InterruptedException
    {
        Entry entry = outpost_extension.require(id, "M431");
        Profile p = cannon(entry, ship);
        return estimate(p, target, previous, getServerFrame(), instant(), false);
    }

    public static Aim leadAt(String id, obj_id ship, obj_id target, Observation previous, int frame, long sampledAtMs)
        throws InterruptedException
    {
        Entry entry = outpost_extension.require(id, "M431");
        return estimate(cannon(entry, ship), target, previous, frame, sampledAtMs, true);
    }

    private static Aim estimate(Profile p, obj_id target, Observation previous, int frame, long atMs,
        boolean ownerClock) throws InterruptedException
    {
        Observation last = latest(p);
        if (last == null || previous == null || !previous.pin.equals(p.feature.fingerprint)
            || !sameId(p.host, previous.ship) || !previous.stream.equals(last.stream)
            || previous.ownerClock != ownerClock)
            return null;
        if (!sameId(target, previous.target))
        {
            p.sample("-", "-");
            return null;
        }
        if (last.frame != frame && last.sequence != previous.sequence)
            return null;
        Observation reading = capture(p, target, last, frame, atMs, ownerClock);
        if (reading == null || !reading.stream.equals(previous.stream)
            || reading.sequence - previous.sequence != 1 || frame - previous.frame <= 0
            || reading.timeMs <= previous.timeMs)
            return null;
        Muzzle m = new Muzzle(p);
        vector current = reading.point;
        double elapsed = (reading.timeMs - previous.timeMs) / 1000.0;
        vector d = delta(current, previous.point), offset = delta(current, m.position);
        vector velocity = vec(d.x / elapsed, d.y / elapsed, d.z / elapsed);
        double t = firstRoot(dot(velocity, velocity) - m.speed * m.speed, dot(offset, velocity), dot(offset, offset));
        long expires = previous.timeMs + p.number(4);
        long finished = instant();
        if (t <= 0 || t >= m.seconds || getServerFrame() != frame || finished < reading.timeMs || finished >= expires)
            return null;
        return new Aim(m, advance(current, velocity, t), t, expires);
    }

    public static final class Bolt
    {
        private final obj_id ship;
        private final String pin;
        public final vector muzzle, velocity;
        public final long firedAtMs;
        public final double flightSeconds;
        public final int weaponCrc;
        private final boolean ownerClock;
        private long sweptMs;
        private int sampledFrame;
        private boolean closed;

        private Bolt(Profile p, Muzzle m, vector direction, int frame, long atMs, boolean supplied)
        {
            ship = p.host;
            pin = p.feature.fingerprint;
            muzzle = m.position;
            weaponCrc = m.weaponCrc;
            sampledFrame = frame;
            ownerClock = supplied;
            velocity = advance(vec(0, 0, 0), unit(direction), m.speed);
            flightSeconds = m.seconds;
            firedAtMs = atMs;
        }
    }

    /** The stock fire authorization and hardpoint direction must already
     * be confirmed. Keep exactly one returned handle per server shot. */
    public static Bolt fire(String id, obj_id ship, vector worldDirection) throws InterruptedException
    {
        Entry entry = outpost_extension.require(id, "M431");
        Profile p = cannon(entry, ship);
        return launch(p, worldDirection, getServerFrame(), instant(), false);
    }

    public static Bolt fireAt(String id, obj_id ship, vector worldDirection, int frame, long firedAtMs)
        throws InterruptedException
    {
        Entry entry = outpost_extension.require(id, "M431");
        return launch(cannon(entry, ship), worldDirection, frame, firedAtMs, true);
    }

    private static Bolt launch(Profile p, vector worldDirection, int frame, long atMs, boolean ownerClock)
    {
        checkStamp(frame, atMs);
        Bolt shot = new Bolt(p, new Muzzle(p), worldDirection, frame, atMs, ownerClock);
        checkStamp(frame, atMs);
        ensure(instant() - atMs < shot.flightSeconds * 1000.0, "The confirmed shot has already expired");
        return shot;
    }

    public static final class Contact
    {
        public final obj_id firstBody;
        public final vector end;
        public final double elapsedSeconds;
        public final boolean terminal;
        public final long sampledAtMs;

        private Contact(Bolt shot, obj_id body, double seconds, long time)
        {
            firstBody = body;
            end = advance(shot.muzzle, shot.velocity, seconds);
            elapsedSeconds = seconds;
            terminal = body != null || seconds >= shot.flightSeconds;
            sampledAtMs = time;
        }
    }

    /** The producer supplies every body from the server broad phase and
     * its center at the previous sample (launch for the first interval).
     * Current positions and radii come from the same live physics frame. */
    public static Contact sweep(String id, obj_id ship, Bolt shot, obj_id[] bodies, vector[] previousCenters)
        throws InterruptedException
    {
        Entry entry = outpost_extension.require(id, "M431");
        cannon(entry, ship);
        return traverse(entry, ship, shot, bodies, previousCenters, getServerFrame(), instant(), false);
    }

    public static Contact sweepAt(String id, obj_id ship, Bolt shot, obj_id[] bodies, vector[] previousCenters,
        int frame, long sampledAtMs) throws InterruptedException
    {
        Entry entry = outpost_extension.require(id, "M431");
        cannon(entry, ship);
        return traverse(entry, ship, shot, bodies, previousCenters, frame, sampledAtMs, true);
    }

    private static Contact traverse(Entry entry, obj_id ship, Bolt shot, obj_id[] bodies, vector[] previousCenters,
        int frame, long now, boolean ownerClock)
    {
        ensure(shot != null && shot.pin.equals(entry.fingerprint) && sameId(shot.ship, ship)
            && shot.ownerClock == ownerClock, "Use the original launch record and its time source");
        synchronized (shot)
        {
            ensure(!shot.closed, "Shot has already terminated or needs reconciliation");
            checkStamp(frame, now);
            ensure(now != shot.firedAtMs + shot.sweptMs && frame != shot.sampledFrame,
                "Wait for the next server frame and positive flight interval");
            shot.closed = true;
            ensure(frame - shot.sampledFrame == 1, "Flight authority changed or a sweep frame was missed");
            ensure(now >= shot.firedAtMs && bodies != null && previousCenters != null && bodies.length <= 4096
                && bodies.length == previousCenters.length, "Incomplete server sweep");
            long elapsed = now - shot.firedAtMs;
            ensure(elapsed > shot.sweptMs, "Sample the next positive flight interval");
            double start = shot.sweptMs / 1000.0, interval = (elapsed - shot.sweptMs) / 1000.0;
            vector from = advance(shot.muzzle, shot.velocity, start);
            double through = Math.min(elapsed / 1000.0, shot.flightSeconds);
            obj_id hit = null;
            HashSet<obj_id> seen = new HashSet<obj_id>();
            for (int i = 0; i < bodies.length; ++i)
            {
                obj_id body = bodies[i];
                if (sameId(body, ship))
                    continue;
                vector initial = previousCenters[i];
                ensure(present(body) && seen.add(body) && usable(initial), "Unresolved collision candidate");
                vector motion = delta(pos(getLocation(body)), initial);
                vector rate = vec(motion.x / interval, motion.y / interval, motion.z / interval);
                double contact = start + firstTouch(delta(initial, from), delta(rate, shot.velocity), radius(body));
                if (contact < shot.flightSeconds && (contact < through || (contact == through
                    && (hit == null || body.compareTo(hit) < 0))))
                {
                    hit = body;
                    through = contact;
                }
            }
            ensure(getServerFrame() == frame, "Sweep spans multiple server frames");
            Contact result = new Contact(shot, hit, through, now);
            shot.sampledFrame = frame;
            shot.sweptMs = elapsed;
            shot.closed = result.terminal;
            return result;
        }
    }

// The physical producer owns the serial and the path. Nothing here is
    // restored from script vars or exposed as a player message or command.
    private static final class LiveShot
    {
        final Bolt bolt;
        final double speed, extent, latency;
        vector next;
        double remaining, spent;
        int steps;

        LiveShot(Bolt shot, float[] launch)
        {
            bolt = shot;
            speed = launch[8];
            extent = launch[7];
            latency = Math.min(0.25, launch[6]);
            remaining = launch[9];
            next = point(launch, 0);
        }
    }

    // One game thread per process. Lost owners, early world contacts and
    // absorbed flak cannot leave an unbounded archive of abandoned handles.
    private static final java.util.Map<Integer, LiveShot> flying = new java.util.HashMap<Integer, LiveShot>();

    private static vector point(float[] values, int at)
    {
        return vec(values[at], values[at+1], values[at+2]);
    }

    private static void finitePath(float[] row, int size)
    {
        ensure(row != null && row.length == size, "Incomplete physical flight record");
        for (float n : row)
            ensure(Float.isFinite(n), "Non-finite physical flight record");
    }

    private static String selection(obj_id self)
    {
        ensure(sameId(getSelf(), self) && isIdValid(self) && self.isAuthoritative()
            && hasObjVar(self, "outpost.motion.M431"), "No authorized cannon owner");
        return getStringObjVar(self, "outpost.motion.M431");
    }

    protected static void registerCannon(obj_id self, boolean enabled) throws InterruptedException
    {
        if (!isIdValid(self) || !self.isAuthoritative() || !sameId(getSelf(), self))
            return;
        outpostCannonStation(self.getValue(), -1);
        if (enabled)
        {
            Profile p = cannon(outpost_extension.require(selection(self), "M431"), self);
            p.sample("-", "-");
            int station = p.number(0);
            ensure(station >= 0 && outpostCannonStation(self.getValue(), station), "Cannot register cannon station");
        }
    }

    protected static Aim pilotSolution(obj_id self, obj_id target, int reset, int station)
        throws InterruptedException
    {
        String id = selection(self);
        Profile p = cannon(outpost_extension.require(id, "M431"), self);
        ensure(p.number(0) == station && hull(self) && hull(target), "Wrong station or contact");
        Observation previous = reset == 0 ? latest(p) : null;
        int frame = getServerFrame();
        long now = instant();
        if (previous == null || !previous.ownerClock || !sameId(previous.target, target)
            || frame - previous.frame != 1 || now <= previous.timeMs || now - previous.timeMs >= p.number(4))
        {
            p.sample("-", "-");
            observeAt(id, self, target, frame, now);
            return null;
        }
        return leadAt(id, self, target, previous, frame, now);
    }

    protected static void confirmedShot(obj_id self, int serial, int station, float[] launch)
        throws InterruptedException
    {
        finitePath(launch, 10);
        String id = selection(self);
        Profile p = cannon(outpost_extension.require(id, "M431"), self);
        ensure(serial > 0 && p.number(0) == station && launch[6] >= 0 && launch[7] >= 0
            && launch[8] > 0 && launch[9] > 0, "Invalid native cannon launch");
        int frame = getServerFrame();
        long fired = instant();
        Bolt bolt = fireAt(id, self, point(launch, 3), frame, fired);
        double shipSpeed = getShipActualSpeedMaximum(self);
        // The engine has already advanced the projectile, with a capped
        // rollback. Compare the real launch point to the signed hardpoint,
        // allowing travel during that interval and centimetre rounding.
        double allowed = 0.02 + Math.min(0.25, launch[6]) * shipSpeed;
        ensure(Double.isFinite(allowed) && shipSpeed >= 0
            && length(delta(point(launch, 0), bolt.muzzle)) <= allowed
            && Math.abs(length(bolt.velocity) - launch[8]) <= Math.max(0.001, launch[8] * 0.00001),
            "Actual cannon differs from the signed muzzle or descriptor");
        ensure(getServerFrame() == frame, "Launch crossed a frame");
        synchronized (flying)
        {
            if (flying.size() >= 512)
                flying.values().removeIf(past -> frame - past.bolt.sampledFrame > 1 || past.bolt.closed);
            ensure(flying.size() < 8192 && !flying.containsKey(serial), "Flight serial unavailable");
            flying.put(serial, new LiveShot(bolt, launch));
        }
    }

    // Receives the actual broad phase in one native call. step carries the
    // engine's segment, dt, remaining lifetime and bolt length, then one
    // pair of centres, radius and extent fraction per collision candidate.
    protected static int confirmedSweep(obj_id self, int serial, obj_id[] bodies, float[] step)
        throws InterruptedException
    {
        String id = selection(self);
        Entry entry = outpost_extension.require(id, "M431");
        cannon(entry, self);
        int frame = getServerFrame();
        long now = instant();
        synchronized (flying)
        {
            LiveShot live = flying.get(serial);
            ensure(live != null && sameId(live.bolt.ship, self) && live.bolt.pin.equals(entry.fingerprint),
                "Cannon handle is no longer owned here");
            flying.remove(serial);
            int pick = sweepAt(live, bodies, step, frame, now);
            if (!live.bolt.closed)
                flying.put(serial, live);
            return pick;
        }
    }

    // Never substitute script wall time for a subframe physics interval.
    // The first segment can run on the launch frame. Every later sample
    // must be exactly the next integration of that same physical bolt.
    private static int sweepAt(LiveShot live, obj_id[] bodies, float[] step, int frame, long now)
    {
        Bolt bolt = live.bolt;
        checkStamp(frame, now);
        int frames = frame - bolt.sampledFrame;
        ensure(!bolt.closed && now >= bolt.firedAtMs && (frames == 1 || (frames == 0 && live.steps == 0)),
            "Discontinuous cannon sweep");
        bolt.closed = true;
        int count = bodies == null ? 0 : bodies.length;
        ensure(count <= 4096, "Truncated broad phase");
        finitePath(step, 9 + 8 * count);
        vector from = point(step, 0), path = point(step, 3);
        double dt = step[6], remaining = step[7], length = step[8];
        double lag = live.steps == 0 ? live.latency : 0.0;
        ensure(dt > 0 && remaining > 0 && Math.abs(remaining - live.remaining) <= 0.0001
            && length == live.extent && length(delta(from, live.next)) < 0.04,
            "Wrong bolt or missed physical segment");
        vector projected = advance(vec(0, 0, 0), bolt.velocity, lag + dt + length / live.speed);
        ensure(length(delta(path, projected)) <= 0.04, "Non-ballistic trajectory");
        double elapsed = live.spent;
        double limit = Math.min(1.0, Math.min(remaining + lag, bolt.flightSeconds - elapsed) /
            (lag + dt + length / live.speed));
        int pick = -1;
        double through = limit;
        HashSet<obj_id> seen = new HashSet<obj_id>();
        for (int i = 0; i < count; ++i)
        {
            int at = 9 + 8 * i;
            obj_id body = bodies[i];
            ensure(isIdValid(body) && !sameId(body, bolt.ship) && seen.add(body),
                "Unresolved or repeated collision body");
            vector initial = point(step, at), end = point(step, at + 3);
            double radius = step[at + 6], exact = step[at + 7];
            ensure(radius > 0 && (exact == -1 || exact >= 0 && exact <= 1), "Invalid collision extent");
            if (exact < 0 || exact > through)
                continue;
            vector separation = delta(initial, from);
            double touch = firstTouch(separation, delta(delta(end, initial), path), radius);
            if (!(touch <= exact + 0.0001))
                continue;
            // Exact extent wins over a broad sphere. Resolve equal-time
            // contacts without depending on spatial database enumeration.
            if (pick < 0 || exact < through || body.compareTo(bodies[pick]) < 0)
            {
                pick = i;
                through = exact;
            }
        }
        ensure(getServerFrame() == frame, "Collision query crossed a frame");
        live.next = advance(from, bolt.velocity, lag + dt);
        live.remaining = remaining - dt;
        live.spent += lag + dt;
        ++live.steps;
        bolt.sampledFrame = frame;
        bolt.closed = pick >= 0 || live.remaining <= 0 || elapsed + lag + dt >= bolt.flightSeconds;
        return pick;
    }
}
