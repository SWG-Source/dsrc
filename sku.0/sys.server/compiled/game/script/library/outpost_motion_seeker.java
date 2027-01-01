package script.library;

import script.obj_id;
import script.library.outpost_release.Entry;

/** M432. One original target per admitted flight. Both consumers take
 * their answer from the same sample and must discard expired samples. */
public abstract class outpost_motion_seeker extends outpost_motion_support
{
    protected outpost_motion_seeker() {}

    public static final class Lock
    {
        private final String pin, sequence;
        private final obj_id controller;
        public final long serial, sampledAtMs, validBeforeMs;
        public final boolean warning, guided, ended;
        public final obj_id target;

        private Lock(Profile p, String[] row, String generation, boolean locked, long until)
        {
            pin = p.feature.fingerprint;
            controller = p.host;
            sequence = generation;
            serial = Long.parseLong(row[0]);
            sampledAtMs = Long.parseLong(row[5]);
            validBeforeMs = until;
            ended = "ended".equals(row[7]);
            warning = guided = locked && !ended;
            target = guided ? object(row[3]) : null;
        }
    }

    private static Profile seeker(Entry entry, obj_id controller) throws InterruptedException
    {
        Profile p = outpost_extension.configurationText(entry).contains("\nweapon=")
            ? new Profile(entry, controller, "lockMs", "sampleMs", "rangeCm", "weapon")
            : new Profile(entry, controller, "lockMs", "sampleMs", "rangeCm");
        ensure("targeted".equals(p.binding.value("guidance")) && p.number(0) < p.lifetime()
            && p.number(1) < p.lifetime(), "Use a targeted profile with sufficient acquisition time");
        return p;
    }

    private static boolean continuous(String[] row, String[] last)
    {
        return last != null && row[0].equals(last[0]) && row[5].equals(last[1]) && row[6].equals(last[2]);
    }

    private static boolean clear(Profile p, obj_id launcher, obj_id seeker, obj_id target)
    {
        return sight(launcher, target) && present(seeker) && outside(getLocation(seeker))
            && near(getLocation(seeker), getLocation(target), p.metres(2)) && canSee(seeker, target);
    }

    private static Lock sample(Profile p, String[] row, boolean retired, boolean clearPath) throws InterruptedException
    {
        int frame = getServerFrame();
        String[] prior = p.samples(4);
        String sequence = prior == null ? "1" : Long.toString(Math.addExact(Long.parseLong(prior[3]), 1L));
        long now = instant(), launched = Long.parseLong(row[4]), last = Long.parseLong(row[5]);
        long until = launched + p.lifetime();
        obj_id launcher = object(row[1]), seeker = object(row[2]), target = object(row[3]);
        long since = Long.parseLong(row[6]);
        ensure(launched > 0 && last >= launched && since >= 0 && since <= last, "Invalid lock state");
        boolean terminal = retired || now < last || now >= until || !present(seeker)
            || !hull(launcher) || !hull(target);
        boolean visible = clearPath && !terminal && clear(p, launcher, seeker, target) && getServerFrame() == frame;
        if (!visible)
            since = 0;
        else if (!continuous(row, prior) || since == 0 || now - last >= p.number(1))
            since = now;
        row[5] = Long.toString(Math.max(now, last));
        row[6] = Long.toString(since);
        row[7] = terminal ? "ended" : "active";
        p.sample(row[0], row[5], row[6], sequence);
        p.save(row);
        boolean acquired = visible && now - since >= p.number(0);
        return new Lock(p, row, sequence, acquired, terminal ? now : Math.min(until, now + p.number(1)));
    }

    /** The seeker is a real server spatial object at the projectile nose,
     * never an aim point or the original firing ship. */
    public static Lock launch(String id, obj_id controller, long serial, obj_id launcher,
        obj_id seeker, obj_id target) throws InterruptedException
    {
        Entry entry = outpost_extension.require(id, "M432");
        Profile p = seeker(entry, controller);
        String[] old = p.read(8);
        ensure(serial > 0 && (old == null || ("ended".equals(old[7]) && serial > Long.parseLong(old[0]))),
            "Finish the original seeker and use a new launch serial");
        ensure(sight(launcher, target) && present(seeker) && !sameId(seeker, target)
            && !sameId(seeker, launcher) && outside(getLocation(seeker)),
            "Check the real seeker, original visibility and target");
        String start = Long.toString(instant());
        return sample(p, new String[] { Long.toString(serial), objectKey(launcher), objectKey(seeker),
            objectKey(target), start, start, "0", "active" }, false, true);
    }

    private static Lock update(Profile p, long serial, boolean retired, boolean clearPath) throws InterruptedException
    {
        String[] row = p.read(8);
        ensure(row != null && serial == Long.parseLong(row[0]), "Stale seeker serial");
        if ("ended".equals(row[7]))
            return new Lock(p, row, "-", false, Long.parseLong(row[5]));
        ensure("active".equals(row[7]), "Unrecognized seeker state");
        return sample(p, row, retired, clearPath);
    }

    /** Call on verified clear movement or retirement. Terrain collision
     * is owned by the flight service. Report all other samples as blocked. */
    public static Lock seek(String id, obj_id controller, long serial, boolean retired) throws InterruptedException
    {
        Entry entry = outpost_extension.require(id, "M432");
        return update(seeker(entry, controller), serial, retired, !retired);
    }

    /** Cover or unverified terrain must clear both consumers even if
     * native observer visibility has not yet caught up. */
    public static Lock blocked(String id, obj_id controller, long serial) throws InterruptedException
    {
        Entry entry = outpost_extension.require(id, "M432");
        return update(seeker(entry, controller), serial, false, false);
    }

    /** Check once just before dispatching the same lock to both consumers.
     * A newer negative sample supersedes a positive one even within a tick. */
    public static boolean currentLock(String id, obj_id controller, Lock reading) throws InterruptedException
    {
        Entry entry = outpost_extension.require(id, "M432");
        Profile p = seeker(entry, controller);
        if (reading == null || !reading.guided || !sameId(controller, reading.controller)
            || !entry.fingerprint.equals(reading.pin))
            return false;
        String[] row = p.read(8);
        String[] latest = p.samples(4);
        if (row == null || !"active".equals(row[7]) || !continuous(row, latest)
            || !reading.sequence.equals(latest[3]) || reading.serial != Long.parseLong(row[0])
            || reading.sampledAtMs != Long.parseLong(row[5]) || !sameId(reading.target, object(row[3])))
            return false;
        int frame = getServerFrame();
        if (clear(p, object(row[1]), object(row[2]), reading.target) && getServerFrame() == frame)
        {
            long now = instant();
            if (now >= reading.sampledAtMs && now < reading.validBeforeMs)
                return true;
        }
        sample(p, row, false, false);
        return false;
    }

    // Server Missile owns its physical position and movement. It has a
    // manager ID and serial, never a synthetic spatial object or a player ID.
    private static final String TRACK = "outpost.space.seekers.";

    protected static void clearTracks(obj_id ship) throws InterruptedException
    {
        if (isIdValid(ship)) utils.removeScriptVarTree(ship, "outpost.space.seekers");
    }

    private static Profile nativeOwner(obj_id ship) throws InterruptedException
    {
        ensure(hasObjVar(ship, "outpost.motion.M432"), "No seeker selector");
        Entry e = outpost_extension.require(getStringObjVar(ship, "outpost.motion.M432"), "M432");
        ensure(outpost_extension.configurationText(e).contains("\nweapon="), "Bind a launcher slot for native guidance");
        return seeker(e, ship);
    }

    private static boolean matching(String[] row, Profile p, String serial, String epoch, int round,
        obj_id source, obj_id target)
    {
        return row != null && row.length == 11 && row[0].equals(p.feature.fingerprint)
            && row[1].equals(p.binding.fingerprint) && row[2].equals(serial) && row[3].equals(epoch)
            && row[4].equals(Integer.toString(round)) && receiptId(p.host, source)
            && receiptId(object(row[5]), target);
    }

    private static void writeTrack(obj_id ship, String key, String[] row) throws InterruptedException
    {
        ensure(utils.setScriptVar(ship, key, row) && java.util.Arrays.equals(row, utils.getStringArrayScriptVar(ship, key)),
            "Missing local seeker snapshot");
    }

    protected static void selectedLauncher(obj_id host, int[] reply, int slot) throws InterruptedException
    {
        Profile p = nativeOwner(host);
        ensure(reply != null && reply.length == 4, "Missing launcher selection");
        reply[1] = p.number(3) == slot ? 1 : 0;
        reply[0] = 432;
    }

    protected static void beginFlight(obj_id host, int[] reply, String serial, String epoch, int round,
        obj_id source, obj_id target, obj_id operator, int slot, int type) throws InterruptedException
    {
        Profile p = nativeOwner(host);
        ensure(reply != null && reply.length == 4 && sameId(host, source), "Wrong launcher");
        ensure(p.number(3) == slot, "Selected launcher changed before flight");
        long start = Long.parseLong(epoch), now = instant();
        ensure(Long.parseLong(serial) > 0 && start > 0 && start <= now && now - start < p.lifetime()
            && person(operator) && sameId(space_transition.getContainingShip(operator), host) && sight(host, target)
            && round > 0 && sameId(getWhoFiredByMissile(round), host) && getWeaponIndexByMissile(round) == slot
            && type >= 0 && getTypeByMissile(round) == type, "Invalid launch owner, contact or round");
        int mount = weapon(host, slot);
        ensure(getShipComponentDescriptorWeaponIsMissile(mount), "The signed station must launch missiles");
        String key = TRACK + round;
        ensure(!utils.hasScriptVar(host, key), "Prior launch still active");
        String[] row = {p.feature.fingerprint, p.binding.fingerprint, serial, epoch, Integer.toString(round),
            objectKey(target), Integer.toString(type), Integer.toString(mount), epoch, "0", "0"};
        writeTrack(host, key, row);
        reply[1] = 1;
        reply[2] = Math.toIntExact(p.lifetime());
        reply[3] = p.number(1);
        reply[0] = 432;
    }

    private static String[] flightTrack(obj_id host, Profile p, int[] reply, String serial, String epoch,
        int round, obj_id source, obj_id target) throws InterruptedException
    {
        String key = TRACK + round;
        String[] row = utils.getStringArrayScriptVar(host, key);
        ensure(reply != null && reply.length == 4 && matching(row, p, serial, epoch, round, source, target)
            && hull(host) && hull(target) && round > 0 && sameId(getWhoFiredByMissile(round), host)
            && getTypeByMissile(round) == Integer.parseInt(row[6]) && getWeaponIndexByMissile(round) == p.number(3)
            && weapon(host, p.number(3)) == Integer.parseInt(row[7]), "Seeker authority or hardware changed");
        return row;
    }

    protected static void steerFlight(obj_id host, int[] reply, String serial, String epoch, int round,
        obj_id source, obj_id target, float x, float y, float z, int from) throws InterruptedException
    {
        Profile p = nativeOwner(host);
        String[] row = flightTrack(host, p, reply, serial, epoch, round, source, target);
        long last = Long.parseLong(row[8]), since = Long.parseLong(row[9]);
        long now = instant();
        ensure(from > 0 && Math.addExact(Long.parseLong(epoch), from) == last && last <= now,
            "Wrong seeker origin");
        boolean current = since > 0 && last - since >= p.number(0) && now - last < p.number(1)
            && from < p.lifetime() && near(point(vec(x, y, z)), getLocation(target), p.metres(2)) && sight(host, target);
        reply[1] = current ? 1 : 0;
        reply[0] = 432;
    }

    protected static void observeFlight(obj_id host, int[] reply, String serial, String epoch, int round,
        obj_id source, obj_id target, float x, float y, float z, boolean pathClear, int through)
        throws InterruptedException
    {
        Profile p = nativeOwner(host);
        String key = TRACK + round;
        String[] row = flightTrack(host, p, reply, serial, epoch, round, source, target);
        long start = Long.parseLong(epoch), last = Long.parseLong(row[8]), since = Long.parseLong(row[9]);
        long stamp = Math.addExact(start, through);
        ensure(through > 0 && stamp > last && stamp <= instant() && through <= p.lifetime(),
            "Out-of-order seeker interval");
        int frame = getServerFrame();
        boolean clear = pathClear && through < p.lifetime() && sight(host, target)
            && near(point(vec(x, y, z)), getLocation(target), p.metres(2));
        if (!clear) since = 0;
        else if (since == 0 || stamp - last >= p.number(1)) since = stamp;
        row[8] = Long.toString(stamp);
        row[9] = Long.toString(since);
        row[10] = Integer.toString(frame);
        writeTrack(host, key, row);
        long age = instant() - stamp;
        boolean current = clear && age >= 0 && age < p.number(1) && getServerFrame() == frame;
        if (clear && !current)
        {
            row[9] = "0";
            writeTrack(host, key, row);
        }
        reply[1] = current && stamp - since >= p.number(0) ? 1 : 0;
        // A hull crossing earlier in this frame cannot borrow a later lock.
        if (reply[1] == 1) reply[2] = Math.toIntExact(since - start + p.number(0));
        reply[0] = 432;
    }

    protected static void endFlight(obj_id host, int[] reply, String serial, String epoch, int round,
        obj_id source, obj_id target) throws InterruptedException
    {
        Profile p = nativeOwner(host);
        String key = TRACK + round;
        ensure(reply != null && reply.length == 4 && getTypeByMissile(round) == -1
            && matching(utils.getStringArrayScriptVar(host, key), p, serial, epoch, round, source, target),
            "Missing seeker retirement");
        utils.removeScriptVar(host, key);
        reply[0] = 432;
    }
}
