package script.library;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import script.location;
import script.obj_id;
import script.library.outpost_release.Entry;

/**
 * A single authoritative SWG object owns each decision or service place.
 * Synchronous controller calls only. Never copy these records to a second host.
 */
public final class outpost_systems_civic extends outpost_systems
{
    private outpost_systems_civic() {}

    private static final String POLL = "outpost.systems.poll";
    private static final String QUEUE = "outpost.systems.queue";
    private static final String DISPATCHED = "outpost.systems.dispatched";
    private static final String WAKE = "outpost.systems.nextOfferExpiry";
    private static final String TERMINAL = "outpost.systems.civic_terminal";
    private static final String LAUNCH = "outpost.systems.reserved_launch";
    private static final String VOLUME_OWNER = "outpost.systems.launchVolumePin";
    private static final int MAX_ROWS = 256;

    private static int sponsor(Entry e)
    {
        return Integer.parseInt(parts(e.value("sponsor"), "@", 2)[0]);
    }

    private static boolean booth(Entry e, obj_id host, obj_id citizen)
    {
        int cityId = sponsor(e);
        if (!runsOn(host) || !parts(e.value("sponsor"), "@", 2)[1].equals(identity(host)) || isMob(host)
            || !cityExists(cityId) || !nearby(citizen, host, INTERACTION)
            || !exact(e, "electorate", "opening-citizens") || !exact(e, "ballot", "single-final")
            || !exact(e, "outcome", "advisory") || !exact(e, "tie", "no-winner")
            || !exact(e, "disclosure", "aggregate-after-close"))
            return false;
        obj_id hall = cityGetCityHall(cityId);
        location here = getLocation(host);
        if (!live(hall) || here == null || !isIdValid(here.cell))
            return false;
        obj_id[] rooms = getCellIds(hall);
        return rooms != null && Arrays.asList(rooms).contains(here.cell);
    }

    private static final class Poll
    {
        final Map<String, Integer> votes = new LinkedHashMap<>();
        long opened;
        boolean certified;

        Poll(Entry e, obj_id host)
        {
            String[] rows = read(host, POLL, e);
            if (rows.length == 0)
                return;
            String[] header = parts(rows[0], "/", 3);
            opened = Long.parseLong(header[1]);
            certified = "certified".equals(header[0]);
            if ((!certified && !"open".equals(header[0])) || !open(e, opened)
                || Integer.parseInt(header[2]) != rows.length - 1 || rows.length <= e.integer("tally")
                || rows.length - 1 > MAX_ROWS)
                throw new IllegalStateException("Invalid city poll header");
            int choices = e.list("choices").length;
            for (int i = 1; i < rows.length; ++i)
            {
                String[] voter = parts(rows[i], "/", 2);
                int choice = Integer.parseInt(voter[1]);
                if (Long.parseLong(voter[0]) <= 0 || choice < -1 || choice >= choices
                    || votes.put(voter[0], choice) != null)
                    throw new IllegalStateException("Invalid city voter record");
            }
        }

        void persist(Entry e, obj_id host)
        {
            String[] rows = new String[votes.size() + 1];
            rows[0] = (certified ? "certified/" : "open/") + opened + "/" + votes.size();
            int n = 1;
            for (Map.Entry<String, Integer> vote : votes.entrySet())
                rows[n++] = vote.getKey() + "/" + vote.getValue();
            save(host, POLL, e, rows);
        }
    }

    public enum PollState { UNAVAILABLE, CALL, VOTE, RECEIPT, RESULTS }

    public static PollState pollState(String id, obj_id host, obj_id citizen) throws InterruptedException
    {
        Entry e = outpost_release.require(id, "galaxy.ballot/1");
        if (!booth(e, host, citizen))
            return PollState.UNAVAILABLE;
        Poll poll = new Poll(e, host);
        long now = clock();
        int cityId = sponsor(e);
        boolean member = city.isCitizenOfCity(citizen, cityId);
        if (poll.votes.isEmpty())
            return member && open(e, now) && citizen.equals(cityGetLeader(cityId)) ? PollState.CALL : PollState.UNAVAILABLE;
        if (poll.certified || now >= window(e)[1])
            return member ? PollState.RESULTS : PollState.UNAVAILABLE;
        Integer selection = poll.votes.get(identity(citizen));
        if (selection == null || now < poll.opened)
            return PollState.UNAVAILABLE;
        if (selection >= 0)
            return PollState.RECEIPT;
        return member ? PollState.VOTE : PollState.UNAVAILABLE;
    }

    /** An explicit mayor action freezes the eligible identities exactly once. */
    public static boolean callVote(String id, obj_id host, obj_id mayor, String pin) throws InterruptedException
    {
        Entry e = outpost_release.require(id, "galaxy.ballot/1");
        if (!e.fingerprint.equals(pin) || pollState(id, host, mayor) != PollState.CALL)
            return false;
        int cityId = sponsor(e);
        Poll poll = new Poll(e, host);
        obj_id[] citizens = cityGetCitizenIds(cityId);
        if (citizens == null || citizens.length != cityGetCitizenCount(cityId) || citizens.length < e.integer("tally")
            || citizens.length > MAX_ROWS || !poll.votes.isEmpty())
            return false;
        for (obj_id voter : citizens)
            if (!isIdValid(voter) || poll.votes.put(identity(voter), -1) != null)
                return false;
        poll.opened = clock();
        if (!open(e, poll.opened) || !poll.votes.containsKey(identity(mayor)))
            return false;
        poll.persist(e, host);
        return true;
    }

    /** A repeated selection succeeds without a second write. A different second selection fails. */
    public static boolean ballot(String id, obj_id host, obj_id voter, String pin, int choice)
        throws InterruptedException
    {
        Entry e = outpost_release.require(id, "galaxy.ballot/1");
        if (!e.fingerprint.equals(pin) || choice < 0 || choice >= e.list("choices").length
            || !booth(e, host, voter) || !city.isCitizenOfCity(voter, sponsor(e)))
            return false;
        Poll poll = new Poll(e, host);
        long now = clock();
        String key = identity(voter);
        Integer previous = poll.votes.get(key);
        if (poll.certified || !open(e, now) || now < poll.opened || previous == null)
            return false;
        if (previous >= 0)
            return previous == choice;
        poll.votes.put(key, choice);
        poll.persist(e, host);
        return true;
    }

    public static int receipt(String id, obj_id host, obj_id voter)
    {
        Entry e = outpost_release.require(id, "galaxy.ballot/1");
        if (!booth(e, host, voter))
            return -1;
        Integer choice = new Poll(e, host).votes.get(identity(voter));
        return choice == null ? -1 : choice;
    }

    public static final class Tally
    {
        public final String fingerprint;
        public final int registered, cast, quorum, winner;
        private final int[] counts;

        private Tally(Entry e, Poll poll)
        {
            fingerprint = e.fingerprint;
            registered = poll.votes.size();
            quorum = e.integer("tally");
            counts = new int[e.list("choices").length];
            int total = 0, most = 0, leading = -1;
            for (int vote : poll.votes.values())
                if (vote >= 0)
                {
                    ++counts[vote];
                    ++total;
                }
            for (int i = 0; i < counts.length; ++i)
            {
                if (counts[i] > most)
                {
                    most = counts[i];
                    leading = i;
                }
                else if (counts[i] == most)
                    leading = -1;
            }
            cast = total;
            winner = total >= quorum ? leading : -1;
        }

        public int[] counts() { return counts.clone(); }
    }

    /** Certify by sealing the one poll record. Readbacks derive the same aggregate without a second outcome. */
    public static Tally results(String id, obj_id host, obj_id citizen) throws InterruptedException
    {
        Entry e = outpost_release.require(id, "galaxy.ballot/1");
        if (pollState(id, host, citizen) != PollState.RESULTS || clock() < window(e)[1])
            return null;
        Poll poll = new Poll(e, host);
        if (!poll.certified)
        {
            poll.certified = true;
            poll.persist(e, host);
        }
        return new Tally(e, poll);
    }

    private static boolean provider(Entry e, obj_id host)
    {
        int guildId = e.integer("owner");
        if (!runsOn(host) || isMob(host) || !isObjectPersisted(host)
            || !exact(e, "resources", identity(host)) || !guildExists(guildId)
            || e.integer("capacity") != 1
            || !exact(e, "eligibility", "guild-member") || !exact(e, "allocation", "single-place")
            || !exact(e, "order", "fifo") || !exact(e, "recovery", "keep-deadline"))
            return false;
        obj_id owner = guildGetLeader(guildId);
        return isIdValid(owner) && owner.equals(getOwner(host));
    }

    private static boolean launchTerminal(Entry e, obj_id host)
    {
        return getGameObjectType(host) == GOT_terminal_space && !isSpaceScene()
            && hasScript(host, LAUNCH) && hasScript(host, TERMINAL)
            && !hasScript(host, "space.terminal.terminal_space")
            && e.id.equals(getStringObjVar(host, "outpost.systems.civicId"))
            && e.fingerprint.equals(getStringObjVar(host, "outpost.systems.civicPin"));
    }

    private static String generatedVolume(String fingerprint)
    {
        return "outpost_launch_" + fingerprint.substring(0, 16);
    }

    private static int radius(Entry e)
    {
        String value = e.value("release");
        return value.matches("launch@[1-8]m") ? value.charAt(7) - '0' : 0;
    }

    public static String serviceVolume(String id)
    {
        Entry e = outpost_release.require(id, "galaxy.reservation/1");
        return radius(e) == 0 ? e.value("release") : generatedVolume(e.fingerprint);
    }

    private static boolean service(Entry e, obj_id host)
    {
        if (!provider(e, host))
            return false;
        int metres = radius(e);
        String volume = serviceVolume(e.id);
        if ((metres > 0 || getGameObjectType(host) == GOT_terminal_space || hasScript(host, LAUNCH))
            && !launchTerminal(e, host))
            return false;
        if (!hasTriggerVolume(host, volume))
            return false;
        if (metres == 0)
            return !volume.startsWith("outpost_launch_");
        return e.fingerprint.equals(getStringObjVar(host, VOLUME_OWNER))
            && getTriggerVolumeRadius(host, volume) == metres;
    }

    /** Only create a volume explicitly requested by the operator. Never replace a pre-existing volume. */
    public static boolean prepareBay(String id, obj_id host)
    {
        Entry e = outpost_release.require(id, "galaxy.reservation/1");
        int metres = radius(e);
        if (metres == 0 || !provider(e, host) || !launchTerminal(e, host))
            return false;
        if (hasObjVar(host, VOLUME_OWNER) && !e.fingerprint.equals(getStringObjVar(host, VOLUME_OWNER)))
            return false;
        String volume = generatedVolume(e.fingerprint);
        if (hasTriggerVolume(host, volume))
            return service(e, host);
        createTriggerVolume(volume, metres, true);
        if (!hasTriggerVolume(host, volume))
            return false;
        if (getTriggerVolumeRadius(host, volume) != metres || !setObjVar(host, VOLUME_OWNER, e.fingerprint))
        {
            removeTriggerVolume(volume);
            return false;
        }
        return true;
    }

    /** A named external volume has no ownership marker and is never touched. Preserve the service ledger. */
    public static void detachBay(obj_id host)
    {
        if (!runsOn(host) || !hasObjVar(host, VOLUME_OWNER))
            return;
        String saved = getStringObjVar(host, VOLUME_OWNER);
        if (saved == null || !saved.matches("[0-9a-f]{64}"))
            return;
        String volume = generatedVolume(saved);
        // Drop authority before removing geometry. Any exit notifications must leave the queue intact.
        removeObjVar(host, VOLUME_OWNER);
        if (hasTriggerVolume(host, volume))
            removeTriggerVolume(volume);
    }

    private static boolean clearExcept(obj_id host, String volume, obj_id allowed) throws InterruptedException
    {
        obj_id[] contents = getTriggerVolumeContents(host, volume);
        if (contents == null)
            return false;
        boolean present = !isIdValid(allowed);
        for (obj_id actor : contents)
        {
            if (host.equals(actor))
                continue;
            if (isIdValid(allowed) && allowed.equals(actor))
                present = true;
            else if (!live(actor) || isMob(actor) || vehicle.isVehicle(actor))
                return false;
        }
        return present;
    }

    /** Recheck the physical service at the moment an operator-bound action would run. */
    public static long occupiedSerial(String id, obj_id host, obj_id player) throws InterruptedException
    {
        Entry e = outpost_release.require(id, "galaxy.reservation/1");
        long now = clock();
        if (!service(e, host) || !open(e, now) || !eligible(e, host, player)
            || !isInTriggerVolume(host, serviceVolume(id), player)
            || !clearExcept(host, serviceVolume(id), player))
            return 0;
        Service line = new Service(e, host, now);
        if (line.phase != Place.OCCUPIED || line.find(player) != 0)
            return 0;
        long serial = line.order.get(0).serial;
        String[] prior = read(host, DISPATCHED, e);
        if (prior.length == 0)
            return serial;
        if (prior.length != 1)
            return 0;
        long spent = Long.parseLong(prior[0]);
        return spent > 0 && spent < serial ? serial : 0;
    }

    /** Record the single handoff before calling a non-transactional native service. */
    public static boolean dispatchOnce(String id, obj_id host, obj_id player, long serial)
        throws InterruptedException
    {
        Entry e = outpost_release.require(id, "galaxy.reservation/1");
        if (serial <= 0 || occupiedSerial(id, host, player) != serial)
            return false;
        save(host, DISPATCHED, e, Long.toString(serial));
        return true;
    }

    /** A leader may inspect an empty volume and retire the precise outstanding occupancy. */
    public static long inspectClearance(String id, obj_id host, obj_id leader) throws InterruptedException
    {
        Entry e = outpost_release.require(id, "galaxy.reservation/1");
        String volume = serviceVolume(id);
        if (!service(e, host) || !eligible(e, host, leader) || !leader.equals(guildGetLeader(e.integer("owner")))
            || isInTriggerVolume(host, volume, leader) || !clearExcept(host, volume, null))
            return 0;
        Service line = new Service(e, host, clock());
        if (line.phase != Place.OCCUPIED)
            return 0;
        Request head = line.order.get(0);
        obj_id holder = obj_id.getObjId(Long.parseLong(head.actor));
        return isInTriggerVolume(host, volume, holder) ? 0 : head.serial;
    }

    public static boolean confirmClearance(String id, obj_id host, obj_id leader, long serial)
        throws InterruptedException
    {
        return serial > 0 && serial == inspectClearance(id, host, leader) && clear(id, host, serial);
    }

    private static boolean eligible(Entry e, obj_id host, obj_id player)
    {
        int guildId = e.integer("owner");
        if (!nearby(player, host, INTERACTION) || getGuildId(player) != guildId)
            return false;
        obj_id[] members = guildGetMemberIds(guildId);
        return members != null && Arrays.asList(members).contains(player);
    }

    public enum Place { QUEUED, OFFERED, BOOKED, OCCUPIED }

    private static final class Request
    {
        final long serial;
        final String actor;

        Request(long serial, String actor)
        {
            this.serial = serial;
            this.actor = actor;
        }
    }

    public static final class Ticket
    {
        public final String fingerprint;
        public final long serial;
        public final Place place;
        public final int position;
        public final long deadline;

        private Ticket(Entry e, Service line, int i)
        {
            fingerprint = e.fingerprint;
            serial = line.order.get(i).serial;
            place = i == 0 ? line.phase : Place.QUEUED;
            position = i + 1;
            deadline = i == 0 ? line.deadline : 0;
        }
    }

    private static final class Service
    {
        final List<Request> order = new ArrayList<>();
        long last;
        long deadline;
        Place phase = Place.QUEUED;
        boolean dirty;
        boolean promoted;

        Service(Entry e, obj_id host, long now)
        {
            String[] rows = read(host, QUEUE, e);
            if (rows.length == 0)
                return;
            String[] header = parts(rows[0], "/", 3);
            last = Long.parseLong(header[0]);
            phase = Place.valueOf(header[1]);
            deadline = Long.parseLong(header[2]);
            long[] limits = window(e);
            if (last < 1 || rows.length > MAX_ROWS + 1 || (phase == Place.QUEUED) != (rows.length == 1)
                || ((phase == Place.OFFERED || phase == Place.BOOKED)
                    ? (deadline <= limits[0] || deadline > limits[1]) : deadline != 0))
                throw new IllegalStateException("Invalid service state");
            long prior = 0;
            Set<String> actors = new HashSet<>();
            for (int i = 1; i < rows.length; ++i)
            {
                String[] row = parts(rows[i], "/", 2);
                long serial = Long.parseLong(row[0]);
                if (serial <= prior || serial > last || Long.parseLong(row[1]) <= 0 || !actors.add(row[1]))
                    throw new IllegalStateException("Invalid service request");
                order.add(new Request(serial, row[1]));
                prior = serial;
            }
            if (now < limits[0])
                throw new IllegalStateException("Service clock predates the current queue");
            if (now >= limits[1])
            {
                int keep = phase == Place.OCCUPIED ? 1 : 0;
                if (order.size() > keep)
                {
                    order.subList(keep, order.size()).clear();
                    if (keep == 0)
                        resetHead();
                    dirty = true;
                }
            }
            else if (deadline > 0 && now >= deadline)
            {
                order.remove(0);
                resetHead();
                advance(e, now);
            }
        }

        void resetHead()
        {
            phase = Place.QUEUED;
            deadline = 0;
            dirty = true;
        }

        void advance(Entry e, long now)
        {
            if (phase == Place.QUEUED && !order.isEmpty() && open(e, now))
            {
                phase = Place.OFFERED;
                deadline = Math.min(window(e)[1], Math.addExact(now, e.number("offer")));
                dirty = true;
                promoted = true;
            }
        }

        int find(obj_id player)
        {
            String actor = identity(player);
            for (int i = 0; i < order.size(); ++i)
                if (order.get(i).actor.equals(actor))
                    return i;
            return -1;
        }

        void persist(Entry e, obj_id host) throws InterruptedException
        {
            if (dirty)
            {
                String[] rows = new String[order.size() + 1];
                rows[0] = last + "/" + phase + "/" + deadline;
                int i = 1;
                for (Request request : order)
                    rows[i++] = request.serial + "/" + request.actor;
                save(host, QUEUE, e, rows);
                dirty = false;
            }
            if (!hasScript(host, TERMINAL))
                return;
            if (deadline == 0)
            {
                utils.removeScriptVar(host, WAKE);
                return;
            }
            Request head = order.get(0);
            if (promoted)
            {
                obj_id player = obj_id.getObjId(Long.parseLong(head.actor));
                if (eligible(e, host, player))
                    sendSystemMessage(player, "Your guild place is available. Use the terminal to confirm before "
                        + getCalendarTimeStringGMT((int)(deadline / 1000L)) + " GMT.", null);
                promoted = false;
            }
            // The deadline in the persistent record is authoritative. The timer is only a prompt.
            String stamp = e.fingerprint + "/" + head.serial + "/" + deadline;
            if (utils.hasScriptVar(host, WAKE) && stamp.equals(utils.getStringScriptVar(host, WAKE)))
                return;
            script.dictionary data = new script.dictionary();
            data.put("stamp", stamp);
            // A zero-delay local message re-enters the current callback in base_class.
            float delay = Math.max(1000L, deadline - clock()) / 1000.0f;
            if (utils.setScriptVar(host, WAKE, stamp) && !messageTo(host, "outpostExpiry", data, delay, false))
                utils.removeScriptVar(host, WAKE);
        }
    }

    /** Re-arm on object load. Timers carry no entitlement and stale deliveries have no effect. */
    public static void wake(String id, obj_id host, String stamp) throws InterruptedException
    {
        Entry e = outpost_release.require(id, "galaxy.reservation/1");
        if (!service(e, host) || !hasObjVar(host, QUEUE))
            return;
        if (stamp != null && (!utils.hasScriptVar(host, WAKE) || !stamp.equals(utils.getStringScriptVar(host, WAKE))))
            return;
        utils.removeScriptVar(host, WAKE);
        Service line = new Service(e, host, clock());
        line.persist(e, host);
    }

    public static boolean canRequest(String id, obj_id host, obj_id player)
    {
        Entry e = outpost_release.require(id, "galaxy.reservation/1");
        return service(e, host) && eligible(e, host, player) && open(e, clock());
    }

    /** A status read can advance an expired offer. Only an explicit request creates a queue position. */
    public static Ticket reservation(String id, obj_id host, obj_id player, boolean request) throws InterruptedException
    {
        Entry e = outpost_release.require(id, "galaxy.reservation/1");
        if (!service(e, host) || !eligible(e, host, player))
            return null;
        long now = clock();
        Service line = new Service(e, host, now);
        int i = line.find(player);
        if (i < 0 && request && open(e, now) && line.order.size() < MAX_ROWS)
        {
            line.last = Math.addExact(line.last, 1L);
            i = line.order.size();
            line.order.add(new Request(line.last, identity(player)));
            line.dirty = true;
            line.advance(e, now);
        }
        line.persist(e, host);
        return i < 0 ? null : new Ticket(e, line, i);
    }

    private static boolean transition(Entry e, obj_id host, obj_id player, String pin, long serial, boolean entering)
        throws InterruptedException
    {
        if (!e.fingerprint.equals(pin) || !service(e, host) || !eligible(e, host, player))
            return false;
        long now = clock();
        Service line = new Service(e, host, now);
        boolean accepted = open(e, now) && line.find(player) == 0 && line.order.get(0).serial == serial
            && now < line.deadline && line.phase == (entering ? Place.BOOKED : Place.OFFERED)
            && isInTriggerVolume(host, serviceVolume(e.id), player) == entering;
        if (accepted)
        {
            line.phase = entering ? Place.OCCUPIED : Place.BOOKED;
            if (entering)
                line.deadline = 0;
            line.dirty = true;
        }
        line.persist(e, host);
        return accepted;
    }

    public static boolean confirm(String id, obj_id host, obj_id player, String pin, long serial) throws InterruptedException
    {
        Entry e = outpost_release.require(id, "galaxy.reservation/1");
        return transition(e, host, player, pin, serial, false);
    }

    /** The physical service owner calls this from its actual entry event, before granting service. */
    public static boolean occupy(String id, obj_id host, obj_id player, String pin, long serial) throws InterruptedException
    {
        Entry e = outpost_release.require(id, "galaxy.reservation/1");
        return transition(e, host, player, pin, serial, true);
    }

    public static boolean cancel(String id, obj_id host, obj_id player, String pin, long serial) throws InterruptedException
    {
        Entry e = outpost_release.require(id, "galaxy.reservation/1");
        if (!e.fingerprint.equals(pin) || !service(e, host) || !playerHere(player))
            return false;
        long now = clock();
        Service line = new Service(e, host, now);
        int i = line.find(player);
        boolean cancellable = i >= 0 && line.order.get(i).serial == serial && !(i == 0 && line.phase == Place.OCCUPIED);
        if (cancellable)
        {
            line.order.remove(i);
            if (i == 0)
                line.resetHead();
            line.dirty = true;
            line.advance(e, now);
        }
        line.persist(e, host);
        return cancellable;
    }

    /** Check the holder on a real volume departure, independently of current guild membership. */
    public static boolean departure(String id, obj_id host, obj_id holder) throws InterruptedException
    {
        Entry e = outpost_release.require(id, "galaxy.reservation/1");
        if (!service(e, host) || !isIdValid(holder) || isInTriggerVolume(host, serviceVolume(id), holder))
            return false;
        Service line = new Service(e, host, clock());
        return line.phase == Place.OCCUPIED && line.find(holder) == 0 && clear(id, host, line.order.get(0).serial);
    }

    /** The owner must confirm clearance. A vanished actor or expired window never releases occupancy. */
    public static boolean clear(String id, obj_id host, long serial) throws InterruptedException
    {
        Entry e = outpost_release.require(id, "galaxy.reservation/1");
        if (!service(e, host))
            return false;
        long now = clock();
        Service line = new Service(e, host, now);
        if (line.phase != Place.OCCUPIED || line.order.get(0).serial != serial)
        {
            line.persist(e, host);
            return false;
        }
        if (!clearExcept(host, serviceVolume(id), null))
            return false;
        line.order.remove(0);
        line.resetHead();
        line.advance(e, now);
        line.persist(e, host);
        return true;
    }
}
