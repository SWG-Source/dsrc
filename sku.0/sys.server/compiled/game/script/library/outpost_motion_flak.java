package script.library;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import script.obj_id;
import script.vector;
import script.library.outpost_release.Entry;

/** M442. Native ship controllers keep distinct unsettled records by
 * launch serial. The original single-controller API remains readable. */
public abstract class outpost_motion_flak extends outpost_motion_support
{
    protected outpost_motion_flak() {}

    private static boolean acknowledged(String marker)
    {
        // Previously settled rounds remain closed across an upgrade.
        return "settled".equals(marker) || marker.startsWith("settled@");
    }

    public static final class Verdict
    {
        public final long serial, launchedAtMs, eventMillis;
        public final String outcome;
        public final obj_id launcher, protectedShip, interceptor;
        public final int missile;
        public final boolean releaseImpact, removalConfirmed, settled;

        private Verdict(String[] row, boolean first)
        {
            serial = Long.parseLong(row[0]);
            outcome = row[1];
            launcher = object(row[2]);
            protectedShip = object(row[3]);
            missile = Integer.parseInt(row[4]);
            launchedAtMs = Long.parseLong(row[7]);
            eventMillis = Long.parseLong(row[10]);
            interceptor = "-".equals(row[11]) ? null : object(row[11]);
            releaseImpact = first && "impact".equals(outcome);
            settled = acknowledged(row[12]);
            removalConfirmed = row[12].startsWith("settled@") || row[12].startsWith("removed@");
        }
    }

    private static Profile defender(Entry entry, obj_id controller) throws InterruptedException
    {
        Profile p = outpost_extension.configurationText(entry).contains("\nprotectedHull=")
            ? new Profile(entry, controller, "weapon", "defenceRangeCm", "protectedHull")
            : new Profile(entry, controller, "weapon", "defenceRangeCm");
        ensure(p.lifetime() > 0 && "targeted".equals(p.binding.value("guidance"))
            && "server-sweep".equals(p.binding.value("collision")), "Expected a targeted torpedo sweep");
        return p;
    }

    private static boolean inbound(obj_id target, int missile)
    {
        if (missile <= 0 || !hull(target))
            return false;
        int[] rounds = getAllUnlockedMissilesForTarget(target);
        if (rounds != null)
            for (int round : rounds)
                if (round == missile)
                    return true;
        return false;
    }

    private static void identify(String[] row, long elapsedMs)
    {
        int missile = Integer.parseInt(row[4]);
        ensure(inbound(object(row[3]), missile) && sameId(object(row[2]), getWhoFiredByMissile(missile))
            && getTypeByMissile(missile) == Integer.parseInt(row[5])
            && getWeaponIndexByMissile(missile) == Integer.parseInt(row[6])
            && getTotalTimeByMissile(missile) == Integer.parseInt(row[8]), "Incoming round is no longer identifiable");
        int elapsed = getTimeSinceFiredByMissile(missile);
        // The native getter returns whole seconds. It is an identity
        // cross-check, never the clock used for subsecond contact ordering.
        ensure(elapsed >= 0 && elapsedMs >= 0 && Math.abs(elapsed * 1000L - elapsedMs) <= 1000L,
            "Reconcile the missile's launch clock");
    }

    /** Register at launch from the engine, before the first closed interval. */
    public static Verdict watch(String id, obj_id controller, long serial, obj_id launcher, obj_id target,
        int missile, long launchedAtMs) throws InterruptedException
    {
        Entry entry = outpost_extension.require(id, "M442");
        Profile p = defender(entry, controller);
        ensure(!physical(p), "The native station admits its own rounds");
        return admit(p, serial, launcher, target, missile, launchedAtMs);
    }

    private static Verdict admit(Profile p, long serial, obj_id launcher, obj_id target, int missile, long launchedAtMs)
    {
        String[] old = physical(p) ? null : p.read(13);
        ensure(serial > 0 && (old == null || (acknowledged(old[12]) && serial > Long.parseLong(old[0])
            && launchedAtMs > Long.parseLong(old[7]))),
            "Settle the prior round and use a fresh launch serial");
        long elapsed = instant() - launchedAtMs;
        ensure(launchedAtMs > 0 && elapsed >= 0 && elapsed < p.lifetime() && hull(launcher)
            && !sameId(launcher, target) && inbound(target, missile), "Missing live incoming missile");
        int type = getTypeByMissile(missile), slot = getWeaponIndexByMissile(missile);
        int total = getTotalTimeByMissile(missile);
        ensure(type >= 0 && slot >= 0 && (total > 0 || (physical(p) && total == 0)) && getShipComponentDescriptorWeaponIsMissile(weapon(launcher, slot)),
            "Missing launcher or missile descriptor");
        String[] row = { Long.toString(serial), "flying", objectKey(launcher), objectKey(target),
            Integer.toString(missile), Integer.toString(type), Integer.toString(slot), Long.toString(launchedAtMs),
            Integer.toString(total), "-1", "-1", "-", "open" };
        identify(row, elapsed);
        store(p, row, true);
        return new Verdict(row, false);
    }

    private static void flak(Profile p, obj_id ship, obj_id target, vector where)
    {
        int crc = weapon(ship, p.number(0));
        double range = getShipComponentDescriptorWeaponRange(crc);
        ensure(usable(where) && !sameId(ship, target) && !getShipComponentDescriptorWeaponIsMissile(crc)
            && !getShipComponentDescriptorWeaponIsCountermeasure(crc) && !getShipComponentDescriptorWeaponIsTractor(crc)
            && Double.isFinite(range) && range > 0 && near(getLocation(ship), getLocation(target), p.metres(1))
            && near(getLocation(ship), point(where), range) && canSee(ship, point(where)),
            "Unresolved flak range, station or contact");
    }

    private static boolean physical(Profile p)
    {
        return outpost_extension.configurationText(p.feature).contains("\nprotectedHull=");
    }

    // Keep one atomic, signed-host record containing its high-water mark,
    // unresolved flights and the latest completed receipt. A closed serial
    // never becomes a new launch, even if the server missile ID is reused.
    private static String[] report(Profile p, long serial)
    {
        if (!physical(p))
        {
            String[] row = p.read(13);
            ensure(row != null && serial == Long.parseLong(row[0]), "Unknown torpedo serial");
            return row;
        }
        String[] ledger = p.read(-1);
        if (ledger != null && ledger.length >= 4 && "flights1".equals(ledger[0]))
            for (int i = 3; i < ledger.length; ++i)
                if (ledger[i].startsWith(serial + "/")) return parts(ledger[i], "/", 13);
        throw new IllegalStateException("Unknown physical flight");
    }

    private static boolean finished(String marker)
    {
        return acknowledged(marker) || marker.startsWith("retired@");
    }

    private static void store(Profile p, String[] row, boolean starting)
    {
        if (!physical(p))
        {
            p.save(row);
            return;
        }
        long serial = Long.parseLong(row[0]), at = Long.parseLong(row[7]);
        String[] prior = p.read(-1);
        if (prior == null) prior = new String[] {"flights1", "0", "0"};
        ensure(prior.length >= 3 && "flights1".equals(prior[0]), "Reconcile the earlier controller first");
        ensure(!starting || (serial > Long.parseLong(prior[1]) && at >= Long.parseLong(prior[2])),
            "Launch clock or serial moved backwards");
        List<String> next = new ArrayList<>();
        next.add("flights1");
        next.add(starting ? row[0] : prior[1]);
        next.add(starting ? row[7] : prior[2]);
        boolean found = false;
        for (int i = 3; i < prior.length; ++i)
        {
            String[] item = parts(prior[i], "/", 13);
            if (item[0].equals(row[0]))
            {
                ensure(!found && !starting, "Duplicate launch");
                found = true;
            }
            else if (!finished(item[12]) || !finished(row[12])) next.add(prior[i]);
        }
        ensure(found != starting, "Missing active launch");
        next.add(String.join("/", row));
        p.save(next.toArray(new String[0]));
    }

    /** All contact times are integer milliseconds since launch. Only submit
     * a closed interval when every turret and the target have reported. */
    public static Verdict resolve(String id, obj_id controller, long serial, long closedThroughMs,
        long impactMs, obj_id[] turrets, long[] flakMs, vector[] intercepts) throws InterruptedException
    {
        Entry entry = outpost_extension.require(id, "M442");
        Profile p = defender(entry, controller);
        ensure(!physical(p), "Use the native complete interval for an installed station");
        return decide(p, serial, closedThroughMs, impactMs, turrets, flakMs, intercepts, p.lifetime(), null);
    }

    private static Verdict decide(Profile p, long serial, long closedThroughMs, long impactMs,
        obj_id[] turrets, long[] flakMs, vector[] intercepts, long horizon, obj_id expected)
        throws InterruptedException
    {
        String[] row = report(p, serial);
        if (!"flying".equals(row[1]))
            return new Verdict(row, false);
        long previous = Long.parseLong(row[9]);
        long elapsed = instant() - Long.parseLong(row[7]);
        ensure(closedThroughMs > previous && closedThroughMs <= elapsed, "Close the next complete sweep interval");
        // A crash, invalid contact or failed native cancellation after this
        // point leaves a durable no-damage, no-credit quarantine.
        row[1] = "quarantine";
        store(p, row, false);
        int frame = getServerFrame();
        ensure(turrets != null && flakMs != null && intercepts != null && turrets.length == flakMs.length
            && turrets.length == intercepts.length && turrets.length <= 4096
            && (impactMs == -1 || (impactMs > previous && impactMs <= closedThroughMs)),
            "Missing or stale torpedo contacts");
        obj_id target = object(row[3]);
        long lifetime = Math.min(p.lifetime(), horizon);
        long first = impactMs >= 0 ? Math.min(impactMs, lifetime) : lifetime;
        obj_id winner = null;
        obj_id launcher = object(row[2]);
        for (int i = 0; i < turrets.length; ++i)
        {
            long time = flakMs[i];
            ensure(time > previous && time <= closedThroughMs, "Contact outside the new interval");
            obj_id turret = turrets[i];
            ensure(!sameId(turret, launcher), "Launcher cannot claim its own interception");
            if (physical(p)) corroborate(turret, target, serial, time, intercepts[i]);
            else flak(p, turret, target, intercepts[i]);
            if (time < lifetime && (time < first || (time == first && (winner == null || turret.compareTo(winner) < 0))))
            {
                first = time;
                winner = turret;
            }
        }
        identify(row, elapsed);
        ensure(frame == getServerFrame(), "Missile contacts span multiple frames");
        if (physical(p)) ensure(winner == null ? isIdNull(expected) : sameId(winner, expected),
            "Native and script contact arbitration disagree");
        row[9] = Long.toString(closedThroughMs);
        if (closedThroughMs < first)
            row[1] = "flying";
        else
        {
            row[10] = Long.toString(first);
            if (winner != null || first == lifetime)
            {
                ensure(destroyMissile(Integer.parseInt(row[4])), "Missile cancellation needs reconciliation");
                row[1] = winner == null ? "expired" : "intercepted";
                row[11] = winner == null ? "-" : objectKey(winner);
            }
            else
                row[1] = "impact";
        }
        store(p, row, false);
        return new Verdict(row, true);
    }

    /** Called by the combat owner from its actual retirement record.
     * A killed round can remain allocated until the native update finishes.
     * Require removal from the manager as well as an exact owner receipt. */
    public static Verdict confirmRemoval(String id, obj_id controller, long serial, int missile,
        obj_id launcher, obj_id target, long launchedAtMs, String outcome, long eventMillis,
        long retiredAtMs) throws InterruptedException
    {
        Entry entry = outpost_extension.require(id, "M442");
        Profile p = defender(entry, controller);
        String[] row = report(p, serial);
        Verdict result = new Verdict(row, false);
        ensure(("intercepted".equals(outcome) || "expired".equals(outcome) || "impact".equals(outcome))
            && result.outcome.equals(outcome) && result.missile == missile
            && receiptId(result.launcher, launcher) && receiptId(result.protectedShip, target)
            && result.launchedAtMs == launchedAtMs && result.eventMillis == eventMillis
            && eventMillis >= 0 && retiredAtMs >= launchedAtMs && retiredAtMs <= instant()
            && retiredAtMs - launchedAtMs >= eventMillis,
            "Match the native retirement to the decided launch and contact");
        String receipt = "removed@" + retiredAtMs;
        if (row[12].equals("settled@" + retiredAtMs) || row[12].equals(receipt))
            return result;
        ensure("open".equals(row[12]) && !inbound(target, missile)
            && getTypeByMissile(missile) == -1 && getTotalTimeByMissile(missile) == -1
            && isIdNull(getWhoFiredByMissile(missile)),
            "Reconcile the conflicting retirement or still-active round");
        row[12] = receipt;
        store(p, row, false);
        return new Verdict(row, false);
    }

    /** Acknowledge only after the host's durable combat receipt and both
     * crew notifications agree. Never replay the impact permit here. */
    public static Verdict settle(String id, obj_id controller, long serial) throws InterruptedException
    {
        Entry entry = outpost_extension.require(id, "M442");
        Profile p = defender(entry, controller);
        String[] row = report(p, serial);
        ensure("intercepted".equals(row[1]) || "expired".equals(row[1]) || "impact".equals(row[1]),
            "An unresolved torpedo cannot be settled");
        if (acknowledged(row[12]))
            return new Verdict(row, false);
        ensure(row[12].startsWith("removed@"), "Confirm this launch's native retirement before settlement");
        if (physical(p))
        {
            String[] proof = outpost_systems.read(controller, noticeKey(p), entry);
            ensure(proof.length == 6 && proof[0].equals(row[0]) && proof[1].equals(row[1])
                && proof[2].equals(row[12]) && !"-".equals(proof[3]) && !"-".equals(proof[4]),
                "Both crews need the same removal and dispatch receipt");
        }
        row[12] = "settled@" + row[12].substring("removed@".length());
        store(p, row, false);
        return new Verdict(row, false);
    }

    // Installed native path. The live server supplies every ID, timestamp,
    // location, impact and retirement. No client command accepts these data.
    private static final String ROUTE = "outpost.motion.M442";
    private static final String CONTACT = "outpost.space.flakContact";

    private static Profile nativeOwner(obj_id host) throws InterruptedException
    {
        ensure(hasObjVar(host, ROUTE) && hull(host) && isObjectPersisted(host), "Use a persistent serving hull");
        Profile p = defender(outpost_extension.require(getStringObjVar(host, ROUTE), "M442"), host);
        ensure(physical(p) && !sameId(host, object(p.term(2))) && p.number(1) > 0, "Bind a different protected hull");
        return p;
    }

    protected static void unbindGuard(obj_id host) throws InterruptedException
    {
        if (host == null || !host.isAuthoritative()) return;
        outpostFlakGuard(host.getValue(), 0L, 0, 0);
        utils.removeScriptVarTree(host, CONTACT);
    }

    // A selector must prove the other assignment on this exact hull,
    // including its pin and approved scene. A service on a different
    // station is independent. Legacy seeker policies claim no station.
    private static void distinctStation(Profile guard) throws InterruptedException
    {
        obj_id host = guard.host;
        int station = guard.number(0);
        if (hasObjVar(host, "outpost.motion.M431"))
        {
            Entry e = outpost_extension.require(getStringObjVar(host, "outpost.motion.M431"), "M431");
            Profile gun = new Profile(e, host, "weapon", "muzzleXcm", "muzzleYcm", "muzzleZcm", "freshMs");
            ensure(station != gun.number(0), "Use separate cannon and flak stations");
        }
        if (hasObjVar(host, "outpost.motion.M432"))
        {
            Entry e = outpost_extension.require(getStringObjVar(host, "outpost.motion.M432"), "M432");
            boolean mounted = outpost_extension.configurationText(e).contains("\nweapon=");
            Profile seeker = mounted
                ? new Profile(e, host, "lockMs", "sampleMs", "rangeCm", "weapon")
                : new Profile(e, host, "lockMs", "sampleMs", "rangeCm");
            ensure(!mounted || station != seeker.number(3), "Use separate seeker and flak stations");
        }
    }

    protected static void bindGuard(obj_id host) throws InterruptedException
    {
        Profile p = nativeOwner(host);
        distinctStation(p);
        ensure(outpostFlakGuard(host.getValue(), object(p.term(2)).getValue(), p.number(0), p.number(1)),
            "Native flak registration unavailable");
    }

    private static Set<obj_id> crew(obj_id ship) throws InterruptedException
    {
        Set<obj_id> recipients = new LinkedHashSet<>();
        if (!hull(ship)) return recipients;
        obj_id[] players = space_utils.getAllPlayersInShip(ship);
        if (players != null)
            for (obj_id actor : players)
                if (person(actor) && sameId(ship, space_transition.getContainingShip(actor))) recipients.add(actor);
        return recipients;
    }

    private static void validateFlight(Profile p, int[] reply, String serial, String epoch, int missile,
        obj_id source, obj_id target, int slot, int range) throws InterruptedException
    {
        distinctStation(p);
        ensure(reply != null && reply.length == 4 && sameId(target, object(p.term(2)))
            && slot == p.number(0) && range == p.number(1) && Long.parseLong(serial) > 0
            && !sameId(p.host, source) && hull(source) && hull(target)
            && inbound(target, missile) && sameId(source, getWhoFiredByMissile(missile))
            && near(getLocation(p.host), getLocation(target), p.metres(1)),
            "Missing incoming round, enrolled gun or protected hull");
        long issued = Long.parseLong(epoch), now = instant();
        ensure(issued > 0 && issued <= now, "Invalid launch timestamp");
        int crc = weapon(p.host, slot);
        ensure(!getShipComponentDescriptorWeaponIsMissile(crc) && !getShipComponentDescriptorWeaponIsCountermeasure(crc)
            && !getShipComponentDescriptorWeaponIsTractor(crc) && getShipComponentDescriptorWeaponRange(crc) > 0
            && getShipComponentDescriptorWeaponProjectileSpeed(crc) > 0, "Use an operating projectile station");
    }

    protected static void guardLaunch(obj_id host, int[] reply, String serial, String epoch, int missile,
        obj_id source, obj_id target, int slot, int range, boolean coordinating) throws InterruptedException
    {
        Profile p = nativeOwner(host);
        validateFlight(p, reply, serial, epoch, missile, source, target, slot, range);
        ensure(!crew(host).isEmpty() && !crew(target).isEmpty(), "Both crews must be aboard at admission");
        if (coordinating) admit(p, Long.parseLong(serial), source, target, missile, Long.parseLong(epoch));
        reply[1] = Math.toIntExact(p.lifetime());
        reply[2] = coordinating ? 1 : 0;
        reply[0] = 442;
    }

    protected static void guardContact(obj_id host, int[] reply, String serial, String epoch, int missile,
        obj_id source, obj_id target, int slot, int range, int elapsed, float x, float y, float z)
        throws InterruptedException
    {
        Profile p = nativeOwner(host);
        validateFlight(p, reply, serial, epoch, missile, source, target, slot, range);
        ensure(elapsed >= 0 && elapsed < p.lifetime() && elapsed <= instant() - Long.parseLong(epoch)
            && !crew(host).isEmpty(), "Invalid flak interval or crew");
        vector where = vec(x, y, z);
        flak(p, host, target, where);
        int frame = getServerFrame();
        String stamp = CONTACT + ".frame";
        if (!utils.hasScriptVar(host, stamp) || utils.getIntScriptVar(host, stamp) != frame)
        {
            utils.removeScriptVarTree(host, CONTACT);
            ensure(utils.setScriptVar(host, stamp, frame), "Cannot record the contact frame");
        }
        String key = CONTACT + ".r" + serial;
        String[] prior = utils.hasScriptVar(host, key) ? utils.getStringArrayScriptVar(host, key) : null;
        if (prior == null || Integer.parseInt(prior[0]) > elapsed)
        {
            String[] point = {Integer.toString(elapsed), pack(where), objectKey(target), p.feature.fingerprint,
                Integer.toString(slot), Integer.toString(weapon(host, slot))};
            ensure(utils.setScriptVar(host, key, point), "Cannot witness the flak contact");
        }
        reply[0] = 442;
    }

    // A different defending hull may carry the approved weapon in a different
    // station. Require that owner's current authoritative same-frame witness.
    private static void corroborate(obj_id ship, obj_id target, long serial, long time, vector where)
        throws InterruptedException
    {
        ensure(hull(ship) && hasObjVar(ship, ROUTE) && hasScript(ship, "outpost.motion.flak")
            && utils.hasScriptVar(ship, CONTACT + ".frame")
            && utils.getIntScriptVar(ship, CONTACT + ".frame") == getServerFrame(), "Missing live gun witness");
        Entry e = outpost_extension.require(getStringObjVar(ship, ROUTE), "M442");
        String key = "outpost.extensions." + e.value("scope");
        String[] proof = utils.getStringArrayScriptVar(ship, CONTACT + ".r" + serial);
        ensure(proof != null && proof.length == 6 && Long.parseLong(proof[0]) == time && proof[1].equals(pack(where))
            && proof[2].equals(objectKey(target)) && proof[3].equals(e.fingerprint)
            && e.id.equals(getStringObjVar(ship, key + ".entry")) && e.fingerprint.equals(getStringObjVar(ship, key + ".pin"))
            && weapon(ship, Integer.parseInt(proof[4])) == Integer.parseInt(proof[5]),
            "Contact does not match the live defending station");
    }

    private static void sameLaunch(String[] row, String epoch, int missile, obj_id source, obj_id target)
    {
        ensure(row[7].equals(epoch) && row[4].equals(Integer.toString(missile))
            && receiptId(source, object(row[2])) && receiptId(target, object(row[3])),
            "The physical launch differs from the stored round");
    }

    protected static void arbitrate(obj_id host, int[] reply, String serial, String epoch, int missile,
        obj_id source, obj_id target, int through, int impact, int horizon, String contacts, obj_id expected)
        throws InterruptedException
    {
        Profile p = nativeOwner(host);
        long key = Long.parseLong(serial);
        String[] row = report(p, key);
        sameLaunch(row, epoch, missile, source, target);
        ensure(reply != null && reply.length == 4 && "flying".equals(row[1]) && horizon >= 0
            && horizon <= p.lifetime() && contacts != null && (contacts.isEmpty() || contacts.endsWith("\n")),
            "Incomplete physical interval");
        String[] facts = contacts.isEmpty() ? new String[0] : contacts.substring(0, contacts.length() - 1).split("\n", -1);
        ensure(facts.length <= 4096, "Too many competing flak contacts");
        obj_id[] turrets = new obj_id[facts.length];
        long[] times = new long[facts.length];
        vector[] positions = new vector[facts.length];
        for (int i = 0; i < facts.length; ++i)
        {
            String[] fact = parts(facts[i], ",", 5);
            turrets[i] = object(fact[0]);
            times[i] = Long.parseLong(fact[1]);
            positions[i] = vec(Double.parseDouble(fact[2]), Double.parseDouble(fact[3]), Double.parseDouble(fact[4]));
            ensure(i == 0 || turrets[i - 1].compareTo(turrets[i]) < 0, "Conflicting defending hulls");
        }
        Verdict result = decide(p, key, through, impact, turrets, times, positions, horizon, expected);
        int code = result.releaseImpact ? 1 : "intercepted".equals(result.outcome) ? 2
            : "expired".equals(result.outcome) ? 3 : 0;
        ensure(code > 0, "No terminal outcome");
        reply[1] = code;
        reply[2] = Math.toIntExact(result.eventMillis);
        reply[0] = 442;
    }

    private static String noticeKey(Profile p)
    {
        return "outpost.extensions." + p.feature.value("scope") + ".flakNotice";
    }

    private static String dispatch(Set<obj_id> actors, String message)
    {
        List<String> sent = new ArrayList<>();
        for (obj_id actor : actors)
        {
            ensure(person(actor), "Crew changed before dispatch");
            sendSystemMessage(actor, message, null);
            sent.add(objectKey(actor));
        }
        return sent.isEmpty() ? "-" : String.join("+", sent);
    }

    protected static void removed(obj_id host, int[] reply, String serial, String epoch, int missile,
        obj_id source, obj_id target, int outcome, int event, boolean dispatched, String retirement)
        throws InterruptedException
    {
        Profile p = nativeOwner(host);
        long key = Long.parseLong(serial), time = Long.parseLong(retirement);
        String[] row = report(p, key);
        sameLaunch(row, epoch, missile, source, target);
        ensure(reply != null && reply.length == 4 && time >= Long.parseLong(epoch) && time <= instant()
            && !inbound(target, missile) && getTypeByMissile(missile) == -1
            && getTotalTimeByMissile(missile) == -1 && isIdNull(getWhoFiredByMissile(missile)),
            "The missile manager has not erased this round");
        // Preserve a disputed launch even after manager erasure. A missing
        // hit handler or failed commit cannot masquerade as a cancellation.
        if (outcome < 0 && !finished(row[12]))
        {
            if ("flying".equals(row[1])) row[1] = "quarantine";
            row[12] = "disputed@" + retirement;
            store(p, row, false);
            throw new IllegalStateException("Reconcile disputed missile retirement");
        }
        // A stock countermeasure or launch cancellation can end a flight
        // before arbitration. Close only an undecided row and issue no credit.
        if (outcome == 0 && !dispatched && "flying".equals(row[1]))
        {
            row[1] = "retired";
            row[12] = "retired@" + retirement;
            store(p, row, false);
            reply[0] = 442;
            return;
        }
        ensure(outcome >= 1 && outcome <= 3 && dispatched == (outcome == 1), "Uncertain native resolution");
        String status = outcome == 1 ? "impact" : outcome == 2 ? "intercepted" : "expired";
        Verdict receipt = confirmRemoval(p.feature.id, host, key, missile, source, target, Long.parseLong(epoch),
            status, event, time);
        ensure(receipt.removalConfirmed && !receipt.settled, "Duplicate removal");
        obj_id defending = receipt.interceptor == null ? host : receipt.interceptor;
        String message = "Round " + missile + (outcome == 2 ? " intercepted. The warhead did not hit the protected ship."
            : outcome == 1 ? " reached the protected hull." : " ended without hitting the protected ship.");
        // Only completed server fan-out is recorded. The chat API has no
        // client read acknowledgement. Never mint an award from delivery.
        Set<obj_id> defenders = crew(defending), protectedCrew = crew(target);
        ensure(!defenders.isEmpty() && !protectedCrew.isEmpty(), "Reconcile a missing crew before settlement");
        String a = dispatch(defenders, message), b = dispatch(protectedCrew, message);
        String attackers = dispatch(crew(source), message);
        outpost_systems.save(host, noticeKey(p), p.feature,
            new String[] {serial, status, "removed@" + retirement, a, b, attackers});
        ensure(settle(p.feature.id, host, key).settled, "Unsettled retirement receipt");
        LOG("outpost", "M442 " + serial + " " + status + " at " + event + " ms, defender "
            + defending + ", target " + target + ", dispatched to " + defenders.size() + " and " + protectedCrew.size());
        reply[0] = 442;
    }
}
