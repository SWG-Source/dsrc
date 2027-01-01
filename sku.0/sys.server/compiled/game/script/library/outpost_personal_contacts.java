package script.library;

import java.util.Arrays;
import script.location;
import script.obj_id;
import script.library.outpost_release.Entry;

/** Short-lived contacts for the warrant and flight controllers. A contact revision is
 * issued by the observing server system, including on reacquisition. It is never a
 * client sequence. Only the current observation can be read or consumed. */
public final class outpost_personal_contacts extends outpost_personal
{
    private outpost_personal_contacts() {}

    private static String[] current(Entry rule, obj_id actor, String name) throws InterruptedException
    {
        String k = key(rule, name);
        if (!utils.hasScriptVar(actor, k)) return null;
        String[] row = utils.getStringArrayScriptVar(actor, k);
        ensure(row != null && row.length >= 4 && rule.fingerprint.equals(row[0]), "Contact expired");
        return row;
    }

    private static void forget(Entry rule, obj_id actor, String name) throws InterruptedException
    {
        String k = key(rule, name);
        if (utils.hasScriptVar(actor, k)) utils.removeScriptVar(actor, k);
        ensure(!utils.hasScriptVar(actor, k), "Contact revocation failed");
    }

    private static void remember(Entry rule, obj_id actor, String name, String... row) throws InterruptedException
    {
        String k = key(rule, name);
        ensure(utils.setScriptVar(actor, k, row) && Arrays.equals(row, utils.getStringArrayScriptVar(actor, k)),
            "Contact could not be recorded");
    }

    private static boolean warranted(obj_id actor, obj_id warrant, obj_id mark) throws InterruptedException
    {
        if (!liveObject(warrant) || !liveObject(mark) || !isInWorld(mark) || isDead(mark) ||
            (isPlayer(mark) && !isPlayerConnected(mark)) || sameId(actor, mark) ||
            !sameId(getMissionHolder(warrant), actor) || !"bounty".equals(getMissionType(warrant)) ||
            !hasObjVar(warrant, "objTarget") || !sameId(getObjIdObjVar(warrant, "objTarget"), mark))
            return false;
        obj_id[] missions = getMissionObjects(actor);
        if (missions != null)
            for (obj_id item : missions) if (sameId(warrant, item)) return true;
        return false;
    }

    private static obj_id contactRecord(Entry rule, obj_id actor, obj_id warrant) throws InterruptedException
    {
        if (sameId(getSelf(),actor))
        {
            outpost_extension.authorize(rule,actor);
            return actor;
        }
        outpost_extension.warrantReceiver(rule,warrant,actor);
        return warrant;
    }

    /** Call on the hunter only after a successful droid callback for this warrant.
     * A probot reveals the scene. A seeker can then retain a single measured point. */
    public static void observe(String id, obj_id actor, obj_id warrant, obj_id mark, long contact,
        int measuredAt, int warrantExpires, boolean seeker) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M148");
        obj_id record = contactRecord(rule,actor,warrant);
        playerHere(actor);
        Terms terms = new Terms(rule);
        int now = getGameTime();
        long until = Math.min((long)warrantExpires, (long)measuredAt + terms.number("maxAgeSec"));
        String[] prior = current(rule, record, "pursuit");
        ensure(contact > 0 && measuredAt > 0 && now == measuredAt && now < until &&
            warranted(actor, warrant, mark), "No current confirmed droid report");
        location p = getWorldLocation(mark);
        ensure(validPoint(p) && !isSpaceScene(), "No observable surface");
        if (seeker)
        {
            ensure(prior != null && prior.length == 10 && prior[1].equals(oid(warrant)) &&
                prior[2].equals(oid(mark)) && exactLong(prior[3]) == contact && prior[4].equals(p.area) &&
                exactLong(prior[5]) > now && exactLong(prior[6]) <= now &&
                validPoint(getWorldLocation(actor)) && p.area.equals(getWorldLocation(actor).area), "Reacquire the planet before tracking");
        }
        else if (prior != null && prior[1].equals(oid(warrant)))
            ensure(contact > exactLong(prior[3]), "An earlier report cannot replace a current one");
        remember(rule, record, "pursuit", rule.fingerprint, oid(warrant), oid(mark), Long.toString(contact),
            p.area, Long.toString(until), Integer.toString(now),
            seeker ? Float.toString(p.x) : "", seeker ? Float.toString(p.y) : "", seeker ? Float.toString(p.z) : "");
    }

    public static final class Report
    {
        public final String area;
        public final location lastSeen;
        public final long expires;
        private Report(String[] row)
        {
            area = row[4];
            expires = exactLong(row[5]);
            lastSeen = row[7].isEmpty() ? null :
                new location(Float.parseFloat(row[7]), Float.parseFloat(row[8]), Float.parseFloat(row[9]), area);
        }
    }

    /** Poll before every display. Missing data is a clear instruction, never permission to retain a marker. */
    public static Report report(String id, obj_id actor, obj_id warrant, obj_id mark,
        long currentContact, boolean inContact) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M148");
        obj_id record = contactRecord(rule,actor,warrant);
        String[] row = current(rule, record, "pursuit");
        if (row == null) return null;
        boolean keep = false;
        try
        {
            playerHere(actor);
            int now = getGameTime();
            if (!inContact || row.length != 10 || !warranted(actor, warrant, mark) ||
                !row[1].equals(oid(warrant)) || !row[2].equals(oid(mark)) || exactLong(row[3]) != currentContact ||
                !validPoint(getWorldLocation(mark)) || !row[4].equals(getWorldLocation(mark).area) || now >= exactLong(row[5]) || now < exactLong(row[6]) ||
                (!row[7].isEmpty() && (!validPoint(getWorldLocation(actor)) || !row[4].equals(getWorldLocation(actor).area)))) return null;
            Report result = new Report(row);
            keep = true;
            return result;
        }
        finally { if (!keep) forget(rule, record, "pursuit"); }
    }

    public static void lost(String id, obj_id actor) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M148");
        outpost_extension.authorize(rule, actor);
        forget(rule, actor, "pursuit");
    }

    static obj_id pilotShip(obj_id pilot) throws InterruptedException
    {
        playerHere(pilot);
        obj_id hull = getPilotedShip(pilot);
        ensure(liveObject(hull) && space_utils.isShip(hull) && isInWorld(hull) && getShipCurrentChassisHitPoints(hull)>0 &&
            sameId(getShipPilot(hull), pilot), "No active pilot station");
        return hull;
    }

    /** M434 takes readings from the native wing feed. The stock
     * target sweep, line of sight, selected target and missile notifications
     * supply no track history. Never construct these from cockpit messages.
     *
     * Supply two independent current authoritative readings on the receiving
     * pilot's server, sampled in its getGameTime() second. sourceEpoch changes
     * on any source replacement, reconfiguration or loss of sensor authority.
     * trackEpoch changes on every break and reacquisition, including a return
     * to the same target. Neither generation may be reused. sample advances
     * on every observation within its track. Stop delivery if a provider is
     * unavailable or cannot vouch for continuity since the prior reading. */
    public static final class SensorContact
    {
        private final obj_id observer, ship, target;
        private final long sourceEpoch, trackEpoch, sample;
        private final int observedAt;
        private final boolean detected;

        public SensorContact(obj_id observer, obj_id ship, obj_id target, long sourceEpoch, long trackEpoch,
            long sample, int observedAt, boolean detected)
        {
            this.observer=observer;
            this.ship=ship;
            this.target=target;
            this.sourceEpoch=sourceEpoch;
            this.trackEpoch=trackEpoch;
            this.sample=sample;
            this.observedAt=observedAt;
            this.detected=detected;
        }

        private boolean sees(obj_id pilot, obj_id hull, obj_id contact, int now)
        {
            return detected && observedAt==now && sourceEpoch>0 && trackEpoch>0 && sample>0 &&
                sameId(observer,pilot) && sameId(ship,hull) && sameId(target,contact);
        }
    }

    // Script variables are replicated to proxies. A peer's getGameTime()
    // and observer subscriptions cannot resume this process's offer.
    private static final String FLIGHT_INSTANCE=java.util.UUID.randomUUID().toString();
    private static final int OWN_SAMPLE=14, LEAD_SAMPLE=15, ISSUED=16, OFFER=17, INSTANCE=18;

    private static String[] activeFlight(Entry rule, obj_id pilot) throws InterruptedException
    {
        String[] row=current(rule,pilot,"handoff");
        if (row!=null && (row.length!=INSTANCE+1 || !FLIGHT_INSTANCE.equals(row[INSTANCE])))
        {
            forget(rule,pilot,"handoff");
            return null;
        }
        return row;
    }

    private static String[] flight(Entry rule, Terms terms, obj_id recipient, obj_id leader, obj_id target,
        SensorContact ownView, SensorContact leadView, int now) throws InterruptedException
    {
        obj_id own=pilotShip(recipient), sender=pilotShip(leader);
        Entry hull=outpost_extension.binding(rule);
        obj_id group=getGroupObject(recipient);
        ensure(now>0 && isSpaceScene() && !sameId(recipient,leader) && !sameId(own,sender) &&
            !sameId(own,target) && !sameId(sender,target) && hull.value("shipTemplate").equals(getTemplateName(own))
            && hull.value("chassisKey").equals(getShipChassisType(own)) && sameId(group,getGroupObject(leader)),
            "The original flight must be together");
        ensure(liveObject(target) && isInWorld(target) && space_utils.isShip(target) && getShipCurrentChassisHitPoints(target)>0 &&
            ownView!=null && leadView!=null && ownView.sees(recipient,own,target,now) &&
            leadView.sees(leader,sender,target,now), "Both pilots need fresh, independent contact readings");
        // The active pilot station owns the cockpit focus tracked by the feed.
        // A creature's ground target or intended target may be unrelated.
        boolean looked=sameId(getLookAtTarget(sender),target);
        location site=getWorldLocation(target);
        int maximum=terms.number("rangeMeters");
        ensure(looked && validPoint(site) && getCurrentSceneName().equals(site.area)
            && separation(getWorldLocation(own),site)<=maximum && separation(getWorldLocation(sender),site)<=maximum
            && canSee(own,target) && canSee(sender,target) && pvpCanAttack(own,target) && pvpCanAttack(sender,target)
            && getGameTime()==now, "Acquire current engagement permission for both pilots");
        return new String[]{rule.fingerprint,hull.fingerprint,oid(recipient),oid(own),oid(leader),oid(sender),
            oid(target),oid(group),site.area,Long.toString(ownView.sourceEpoch),Long.toString(ownView.trackEpoch),
            Long.toString(leadView.sourceEpoch),Long.toString(leadView.trackEpoch),
            "pilot",Long.toString(ownView.sample),Long.toString(leadView.sample)};
    }

    /** Only the opaque offer number persists. Reconnecting must never allow
     * a late loss callback or acceptance to address a different pilot offer. */
    private static long issue(Entry rule, obj_id pilot)
    {
        String counter=key(rule,"handoffSerial");
        boolean issued=hasObjVar(pilot,counter);
        long prior=issued?exactLong(getStringObjVar(pilot,counter)):0;
        ensure((!issued || prior>0) && prior<Long.MAX_VALUE,"Reconcile the flight offer counter");
        String next=Long.toString(prior+1);
        ensure(setObjVar(pilot,counter,next) && next.equals(getStringObjVar(pilot,counter)),
            "Cannot reserve a flight offer");
        return prior+1;
    }

    private static void retainFlight(Entry rule, obj_id pilot, String[] row, int observedAt)
        throws InterruptedException
    {
        boolean active=false;
        try
        {
            remember(rule,pilot,"handoff",row);
            ensure(row[OFFER].equals(getStringObjVar(pilot,key(rule,"handoffSerial"))) && getGameTime()==observedAt,
                "Refresh both sensor observations before displaying the contact");
            active=true;
        }
        finally { if (!active) forget(rule,pilot,"handoff"); }
    }

    /** Accept an explicit wingman request on the receiving pilot's authority.
     * This replaces an earlier offer. Display no coordinates or weapon lock.
     * Keep the returned serial with both subscriptions and the native prompt. */
    public static long handoff(String id, obj_id pilot, obj_id leader, obj_id target,
        SensorContact ownView, SensorContact leadView) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M434");
        outpost_extension.authorize(rule,pilot);
        forget(rule,pilot,"handoff");
        Terms terms=personal(rule,pilot);
        int now=getGameTime();
        String[] row=Arrays.copyOf(flight(rule,terms,pilot,leader,target,ownView,leadView,now),INSTANCE+1);
        long serial=issue(rule,pilot);
        row[ISSUED]=Integer.toString(now);
        row[OFFER]=Long.toString(serial);
        row[INSTANCE]=FLIGHT_INSTANCE;
        retainFlight(rule,pilot,row,now);
        return serial;
    }

    /** Synchronous lifecycle teardown only, before removing the pilot's pin. */
    public static void dropHandoff(String id, obj_id pilot) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M434");
        outpost_extension.authorize(rule,pilot);
        forget(rule,pilot,"handoff");
    }

    /** Call immediately on either source changing, lost detection, departure,
     * target switch, loss of group or engagement rights, cancellation or the
     * original offerSec deadline. Late events cannot revoke another offer.
     * The caller withdraws the matching prompt and ends both subscriptions. */
    public static boolean cancelHandoff(String id, obj_id pilot, long serial) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M434");
        outpost_extension.authorize(rule,pilot);
        String[] row=activeFlight(rule,pilot);
        if (serial<=0 || row==null || exactLong(row[OFFER])!=serial) return false;
        forget(rule,pilot,"handoff");
        return true;
    }

    private static String[] resample(Entry rule, obj_id pilot, long serial, obj_id leader, obj_id target,
        SensorContact ownView, SensorContact leadView) throws InterruptedException
    {
        outpost_extension.authorize(rule,pilot);
        String[] saved=activeFlight(rule,pilot);
        ensure(serial>0 && saved!=null && exactLong(saved[OFFER])==serial,
            "Choose the current flight offer");
        // Consume before validating live data. A disconnected pilot, rejected
        // observation or exception cannot leave an old contact redeemable.
        forget(rule,pilot,"handoff");
        Terms terms=personal(rule,pilot);
        int now=getGameTime();
        long age=(long)now-exactLong(saved[ISSUED]);
        ensure(age>=0 && age<terms.number("offerSec") && saved[OFFER].equals(getStringObjVar(pilot,key(rule,"handoffSerial"))),
            "The original flight offer expired");
        String[] fresh=flight(rule,terms,pilot,leader,target,ownView,leadView,now);
        ensure(Arrays.equals(Arrays.copyOf(saved,OWN_SAMPLE),Arrays.copyOf(fresh,OWN_SAMPLE))
            && ownView.sample>exactLong(saved[OWN_SAMPLE]) && leadView.sample>exactLong(saved[LEAD_SAMPLE]),
            "Acquire a new contact");
        saved[OWN_SAMPLE]=fresh[OWN_SAMPLE];
        saved[LEAD_SAMPLE]=fresh[LEAD_SAMPLE];
        return saved;
    }

    /** Revalidate both subscriptions together. Failure consumes the matching
     * offer. A successful refresh never extends the original deadline. */
    public static void refreshHandoff(String id, obj_id pilot, long serial, obj_id leader, obj_id target,
        SensorContact ownView, SensorContact leadView) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M434");
        String[] row=resample(rule,pilot,serial,leader,target,ownView,leadView);
        retainFlight(rule,pilot,row,ownView.observedAt);
    }

    /** On explicit acceptance, take two fresh observations after the most
     * recent refresh. Success nominates one ship only. The flight service
     * must never transfer a lock, set a target or fire a weapon here. */
    public static obj_id takeHandoff(String id, obj_id pilot, long serial, obj_id leader, obj_id target,
        SensorContact ownView, SensorContact leadView) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M434");
        resample(rule,pilot,serial,leader,target,ownView,leadView);
        return target;
    }
}
