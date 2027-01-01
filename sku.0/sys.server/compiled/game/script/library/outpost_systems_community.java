package script.library;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import script.location;
import script.obj_id;
import script.library.outpost_release.Entry;

/** Real race gates, opt-in datapad discoveries and performer-only cues. */
public final class outpost_systems_community extends outpost_systems
{
    private outpost_systems_community() {}

    private static final String RACE = "outpost.systems.race";
    private static final int MAX_RACE_ROWS = 256;
    private static final String LANDMARK = "outpost.systems.landmarks.";
    private static final String ROUTINE = "outpost.systems.routine";

    private static final class Run
    {
        final String player, mount;
        final List<Long> times = new ArrayList<>();
        boolean withdrawn;

        Run(String player, String mount, long start)
        {
            this.player = player;
            this.mount = mount;
            times.add(start);
        }

        Run(String row, long[] window, int gates)
        {
            String[] fields = parts(row, "/", 4);
            player = fields[0];
            mount = fields[1];
            if (Long.parseLong(player) <= 0 || Long.parseLong(mount) < 0
                || (!"entered".equals(fields[2]) && !"withdrawn".equals(fields[2])))
                throw new IllegalStateException("Incomplete race record");
            withdrawn = "withdrawn".equals(fields[2]);
            for (String time : fields[3].split(",", -1))
            {
                long when = Long.parseLong(time);
                if (when < window[0] || when >= window[1] || (!times.isEmpty() && when < times.get(times.size() - 1)))
                    throw new IllegalStateException("Invalid race clock");
                times.add(when);
            }
            if (times.size() > gates || (withdrawn && times.size() == gates))
                throw new IllegalStateException("Invalid race finish");
        }

        String encode()
        {
            StringBuilder result = new StringBuilder(player).append('/').append(mount)
                .append(withdrawn ? "/withdrawn/" : "/entered/");
            for (int i = 0; i < times.size(); ++i)
            {
                if (i > 0)
                    result.append(',');
                result.append(times.get(i));
            }
            return result.toString();
        }

        long elapsed()
        {
            return (times.get(times.size() - 1) - times.get(0)) / 1000L;
        }
    }

    private static boolean startGate(Entry e, obj_id start)
    {
        String[] course = e.list("course");
        return runsOn(start) && !isMob(start) && isInWorldCell(start)
            && course.length >= 2 && course[0].equals(identity(start))
            && exact(e, "roster", "solo") && exact(e, "consent", "explicit")
            && exact(e, "scoring", "elapsed-seconds") && exact(e, "tie", "share-rank")
            && exact(e, "forfeit", "withdraw") && exact(e, "correction", "sealed");
    }

    private static Map<String, Run> entrants(Entry e, obj_id start)
    {
        Map<String, Run> result = new LinkedHashMap<>();
        long[] bounds = window(e);
        int gates = e.list("course").length;
        for (String row : read(start, RACE, e))
        {
            Run run = new Run(row, bounds, gates);
            if (result.size() >= MAX_RACE_ROWS || result.put(run.player, run) != null)
                throw new IllegalStateException("Invalid race roster");
        }
        return result;
    }

    private static void record(Entry e, obj_id start, Map<String, Run> entries)
    {
        String[] rows = new String[entries.size()];
        int index = 0;
        for (Run run : entries.values())
            rows[index++] = run.encode();
        save(start, RACE, e, rows);
    }

    private static String vehicleAt(Entry e, obj_id player, obj_id gate) throws InterruptedException
    {
        if (!live(gate) || isMob(gate) || !isObjectPersisted(gate) || !isInWorldCell(gate)
            || !playerHere(player) || isSpaceScene() || !canSee(player, gate))
            return null;
        obj_id mount = getMountId(player);
        if (exact(e, "bracket", "on-foot"))
            return isIdNull(mount) && player.equals(getTopMostContainer(player)) && nearby(player, gate, INTERACTION)
                ? "0" : null;
        if (!exact(e, "bracket", "vehicle") || !live(mount) || !vehicle.isVehicle(mount)
            || !player.equals(getRiderId(mount)) || !isInWorldCell(mount))
            return null;
        location from = getLocation(mount);
        location to = getLocation(gate);
        if (!sameFrame(from, to))
            return null;
        float distance = getDistance(from, to);
        return distance >= 0 && distance <= INTERACTION ? identity(mount) : null;
    }

    public static boolean atRaceGate(String id, obj_id player, obj_id gate) throws InterruptedException
    {
        Entry e = outpost_release.require(id, "galaxy.contest/1");
        return live(gate) && contains(e.list("course"), identity(gate)) && vehicleAt(e, player, gate) != null;
    }

    public static final class Progress
    {
        public final int visited;
        public final boolean withdrawn;
        public final long elapsed;

        private Progress(Run run)
        {
            visited = run.times.size();
            withdrawn = run.withdrawn;
            elapsed = run.elapsed();
        }
    }

    public static Progress raceProgress(String id, obj_id start, obj_id player)
    {
        Entry e = outpost_release.require(id, "galaxy.contest/1");
        if (!startGate(e, start) || !playerHere(player))
            return null;
        Run mine = entrants(e, start).get(identity(player));
        return mine == null ? null : new Progress(mine);
    }

    /** Invoke only after the entrant has accepted the displayed release and rules. */
    public static boolean enterRace(String id, obj_id start, obj_id player, String acceptedPin)
        throws InterruptedException
    {
        Entry e = outpost_release.require(id, "galaxy.contest/1");
        long now = clock();
        if (!startGate(e, start) || !e.fingerprint.equals(acceptedPin) || !open(e, now))
            return false;
        String mount = vehicleAt(e, player, start);
        if (mount == null)
            return false;
        Map<String, Run> rows = entrants(e, start);
        String rider = identity(player);
        if (rows.containsKey(rider) || rows.size() >= MAX_RACE_ROWS)
            return false;
        rows.put(rider, new Run(rider, mount, now));
        record(e, start, rows);
        return true;
    }

    /** Gate ID comes from the server's checkpoint event. Re-read the actual vehicle, position and order. */
    public static boolean contest(String id, obj_id start, obj_id player, obj_id gate) throws InterruptedException
    {
        Entry e = outpost_release.require(id, "galaxy.contest/1");
        long now = clock();
        if (!startGate(e, start) || !open(e, now) || !playerHere(player) || !live(gate))
            return false;
        Map<String, Run> rows = entrants(e, start);
        Run run = rows.get(identity(player));
        String[] gates = e.list("course");
        if (run == null || run.withdrawn || run.times.size() >= gates.length
            || !identity(gate).equals(gates[run.times.size()]) || now < run.times.get(run.times.size() - 1)
            || !sameFrame(getLocation(start), getLocation(gate)) || !run.mount.equals(vehicleAt(e, player, gate)))
            return false;
        run.times.add(now);
        record(e, start, rows);
        return true;
    }

    public static boolean withdraw(String id, obj_id start, obj_id player)
    {
        Entry e = outpost_release.require(id, "galaxy.contest/1");
        if (!startGate(e, start) || !playerHere(player) || !open(e, clock()))
            return false;
        Map<String, Run> rows = entrants(e, start);
        Run run = rows.get(identity(player));
        if (run == null || run.times.size() == e.list("course").length)
            return false;
        run.withdrawn = true;
        record(e, start, rows);
        return true;
    }

    public static final class Finish
    {
        public final long seconds;
        public final int rank;
        public final int finishers;

        private Finish(long seconds, int rank, int finishers)
        {
            this.seconds = seconds;
            this.rank = rank;
            this.finishers = finishers;
        }
    }

    public static Finish standing(String id, obj_id start, obj_id player)
    {
        Entry e = outpost_release.require(id, "galaxy.contest/1");
        if (!startGate(e, start) || !playerHere(player) || clock() < window(e)[1])
            return null;
        Map<String, Run> rows = entrants(e, start);
        Run mine = rows.get(identity(player));
        int gates = e.list("course").length;
        if (mine == null || mine.withdrawn || mine.times.size() != gates)
            return null;
        int rank = 1, count = 0;
        for (Run other : rows.values())
            if (!other.withdrawn && other.times.size() == gates)
            {
                ++count;
                if (other.elapsed() < mine.elapsed())
                    ++rank;
            }
        return new Finish(mine.elapsed(), rank, count);
    }

    /** Explicit, player-requested discovery. Never find, rename or remove a personal waypoint by coordinates. */
    public static obj_id discovery(String id, obj_id player, obj_id destination) throws InterruptedException
    {
        Entry e = outpost_release.require(id, "galaxy.discovery/1");
        if (!runsOn(player) || !nearby(player, destination, INTERACTION)
            || !exact(e, "destination", identity(destination)) || !isObjectPersisted(destination)
            || isMob(destination) || !isInWorldCell(destination) || !isInWorldCell(player)
            || !exact(e, "frame", "world") || !exact(e, "visibility", "visit"))
            return null;
        String[] point = parts(e.value("position"), ",", 3);
        location where = getLocation(destination);
        if (where == null || !exact(e, "world", where.area) || where.x != Float.parseFloat(point[0])
            || where.y != Float.parseFloat(point[1]) || where.z != Float.parseFloat(point[2]))
            return null;
        String award = e.value("award");
        boolean completed = hasCompletedCollectionSlot(player, award);
        if (getCollectionSlotMaxValue(award) != 0 || (!completed && !hasCompletedCollectionSlotPrereq(player, award)))
            return null;
        String key = LANDMARK + identity(destination);
        String[] receipt = read(player, key, e);
        obj_id marker;
        if (receipt.length == 0)
        {
            if (completed || getCollectionSlotValue(player, award) != 0)
                return null;
            String name = utils.packStringId(line(e.value("label")));
            marker = createWaypointInDatapadWithLimits(player, where);
            if (!isIdValid(marker))
                return null;
            boolean recorded = false;
            try
            {
                setWaypointName(marker, name);
                if (!setWaypointColor(marker, e.value("category")))
                    return null;
                save(player, key, e, identity(marker));
                recorded = true;
            }
            finally
            {
                if (!recorded)
                    destroyWaypointInDatapad(marker, player);
            }
        }
        else
        {
            if (receipt.length != 1)
                return null;
            marker = obj_id.getObjId(Long.parseLong(receipt[0]));
            obj_id[] personal = getWaypointsInDatapad(player);
            if (personal == null || !Arrays.asList(personal).contains(marker))
                return null;
        }
        // A retry after a declined collection update resumes from the same marker.
        if (!hasCompletedCollectionSlot(player, award)
            && (getCollectionSlotValue(player, award) != 0 || !modifyCollectionSlotValue(player, award, 1)
                || !hasCompletedCollectionSlot(player, award)))
            return null;
        return marker;
    }

    private static boolean stage(Entry e, obj_id host)
    {
        return runsOn(host) && !isMob(host) && exact(e, "activity", identity(host))
            && hasScript(host, "outpost.systems.ensemble")
            && exact(e, "consent", "individual") && exact(e, "audience", "participants")
            && exact(e, "exit", "individual") && e.list("roles").length == e.list("actions").length
            && e.list("timing").length == e.list("lines").length;
    }

    private static boolean performing(Entry e, obj_id host, obj_id performer, int slot) throws InterruptedException
    {
        if (!nearby(performer, host, e.integer("range")) || getPerformanceType(performer) <= 0
            || getPerformanceStartTime(performer) <= 0 || ai_lib.isInCombat(performer))
            return false;
        String action = e.list("actions")[slot];
        // The type hashes are the same ones used by performance.startDance and startMusic.
        boolean dance = "dance".equals(action);
        return (dance || "music".equals(action))
            && hasScript(performer, dance ? performance.DANCE_HEARTBEAT_SCRIPT : performance.MUSIC_HEARTBEAT_SCRIPT)
            && performance.checkPerformanceType(dance ? -1788534963 : 866729052, getPerformanceType(performer));
    }

    // A stage session and its invitations are deliberately transient. Each seat also pins the
    // actor's native performance start and type, preventing automatic re-entry on a later dance.
    private static final class Routine
    {
        final long start;
        int next;
        final String[] seats;

        Routine(Entry e, obj_id host) throws InterruptedException
        {
            seats = new String[e.list("roles").length];
            Arrays.fill(seats, "-");
            if (!utils.hasScriptVar(host, ROUTINE))
            {
                start = clock();
                return;
            }
            String[] saved = utils.getStringArrayScriptVar(host, ROUTINE);
            if (saved == null || saved.length != seats.length + 3 || !e.fingerprint.equals(saved[0]))
                throw new IllegalStateException("Stage session changed");
            start = Long.parseLong(saved[1]);
            next = Integer.parseInt(saved[2]);
            if (next < 0 || next >= e.list("timing").length)
                throw new IllegalStateException("Unknown stage cue");
            for (int i = 0; i < seats.length; ++i)
            {
                String record = saved[i + 3];
                if ("-".equals(record))
                    continue;
                String[] seat = parts(record, "/", 3);
                obj_id actor = obj_id.getObjId(Long.parseLong(seat[0]));
                if (performing(e, host, actor, i) && getPerformanceStartTime(actor) == Integer.parseInt(seat[1])
                    && getPerformanceType(actor) == Integer.parseInt(seat[2]))
                    seats[i] = record;
            }
        }

        int member(obj_id performer)
        {
            String prefix = identity(performer) + "/";
            for (int i = 0; i < seats.length; ++i)
                if (seats[i].startsWith(prefix))
                    return i;
            return -1;
        }

        boolean empty()
        {
            for (String seat : seats)
                if (!"-".equals(seat))
                    return false;
            return true;
        }

        long deadline(Entry e)
        {
            return start + Long.parseLong(e.list("timing")[next]);
        }

        boolean persist(Entry e, obj_id host, boolean schedule) throws InterruptedException
        {
            if (empty() || next >= e.list("timing").length)
                return utils.removeScriptVar(host, ROUTINE);
            String[] state = new String[seats.length + 3];
            state[0] = e.fingerprint;
            state[1] = Long.toString(start);
            state[2] = Integer.toString(next);
            System.arraycopy(seats, 0, state, 3, seats.length);
            if (!utils.setScriptVar(host, ROUTINE, state))
                return false;
            if (!schedule)
                return true;
            script.dictionary params = new script.dictionary();
            params.put("cue", e.fingerprint + "/" + start + "/" + next);
            // A zero-delay local message re-enters the current callback in base_class.
            float delay = Math.max(1000L, deadline(e) - clock()) / 1000.0f;
            if (messageTo(host, "outpostCue", params, delay, false))
                return true;
            utils.removeScriptVar(host, ROUTINE);
            return false;
        }
    }

    /** Explicit performer action. A null role selects the first vacant compatible role. */
    public static boolean social(String id, obj_id host, obj_id performer, String role, boolean join)
        throws InterruptedException
    {
        Entry e = outpost_release.require(id, "galaxy.social/1");
        if (!stage(e, host) || !isIdValid(performer))
            return false;
        boolean existing = utils.hasScriptVar(host, ROUTINE);
        Routine routine = new Routine(e, host);
        int current = routine.member(performer);
        if (!join)
        {
            if (current >= 0)
                routine.seats[current] = "-";
            return !existing || routine.persist(e, host, false);
        }
        String[] roles = e.list("roles");
        if (current >= 0)
            return role == null || roles[current].equals(role);
        // When the last performer stopped before the next cue, a new entrant starts a new sequence.
        if (existing && routine.empty())
        {
            if (!utils.removeScriptVar(host, ROUTINE))
                return false;
            existing = false;
            routine = new Routine(e, host);
        }
        if (clock() >= routine.deadline(e))
            return false;
        for (int i = 0; i < roles.length; ++i)
            if ((role == null || role.equals(roles[i])) && "-".equals(routine.seats[i])
                && performing(e, host, performer, i))
            {
                routine.seats[i] = identity(performer) + "/" + getPerformanceStartTime(performer)
                    + "/" + getPerformanceType(performer);
                return routine.persist(e, host, !existing);
            }
        return false;
    }

    public static boolean participating(String id, obj_id host, obj_id player) throws InterruptedException
    {
        Entry e = outpost_release.require(id, "galaxy.social/1");
        return stage(e, host) && isIdValid(player) && utils.hasScriptVar(host, ROUTINE)
            && new Routine(e, host).member(player) >= 0;
    }

    /** At most one current line per callback. Skip obsolete cues after a server delay. */
    public static void cue(String id, obj_id host, String scheduled) throws InterruptedException
    {
        Entry e = outpost_release.require(id, "galaxy.social/1");
        if (!stage(e, host) || !utils.hasScriptVar(host, ROUTINE))
            return;
        Routine routine = new Routine(e, host);
        if (!(e.fingerprint + "/" + routine.start + "/" + routine.next).equals(scheduled))
            return;
        long now = clock();
        int current = -1;
        String[] lines = e.list("lines");
        while (routine.next < lines.length && routine.deadline(e) <= now)
            current = routine.next++;
        if (!routine.persist(e, host, true) || current < 0)
            return;
        for (String seat : routine.seats)
            if (!"-".equals(seat))
                sendSystemMessage(obj_id.getObjId(Long.parseLong(parts(seat, "/", 3)[0])), line(lines[current]));
    }
}
