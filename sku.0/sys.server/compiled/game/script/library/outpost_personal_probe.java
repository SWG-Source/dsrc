package script.library;

import script.dictionary;
import script.location;
import script.obj_id;
import script.library.outpost_release.Entry;

/** Display only an observation already resolved by a real probe response.
 * The native warrant owns the waypoint. A watch may clear it, never move it. */
public final class outpost_personal_probe extends outpost_personal
{
    private outpost_personal_probe() {}
    private static final String AUTHORITY = "outpost.probe.warrant";
    private static final String SELECTOR = "outpost.personalProbe";
    private static final String WATCH = "outpost.probe.watch";
    private static final String SERIAL = "outpost.probe.serial";
    private static final String WAYPOINT = "objTargetWaypoint";

    // Serialise at the actual droid launch, before the stock ten or twenty
    // second delay. A saved callback can then never restart a retired search.
    private static final String TICKET = "outpost.probe.request";
    private static final String HISTORY = "outpost.probe.requestNumber";
    private static final String FIELD = "outpostProbeRequest";

    public static void launch(obj_id mission, dictionary params, int delay) throws InterruptedException
    {
        if (!enrolled(mission))
        {
            messageTo(mission,"findTarget",params,delay,true);
            return;
        }
        if (!mission.isAuthoritative()) return;
        try
        {
            obj_id hunter = getMissionHolder(mission);
            String[] warrant = getStringArrayObjVar(mission, AUTHORITY);
            int now = getGameTime();
            ensure(warrant != null && warrant.length == 7 && warrant[3].equals(oid(hunter)) &&
                warrant[4].equals(oid(getObjIdObjVar(mission,"objTarget"))) && now >= exactLong(warrant[5]) &&
                now < exactLong(warrant[6]) && liveObject(hunter) && hasScript(hunter,"outpost.personal.pursuit") &&
                params != null && params.isInt("intDroidType") && params.isInt("intTrackType"),"No current search");
            long prior = hasObjVar(mission,HISTORY) ? exactLong(getStringObjVar(mission,HISTORY)) : 0;
            ensure(prior >= 0 && prior < Long.MAX_VALUE, "Replace this exhausted warrant");
            String next = Long.toString(prior + 1);
            ensure(setObjVar(mission,HISTORY,next) && next.equals(getStringObjVar(mission,HISTORY)),
                "Cannot persist the search number");
            String ticket = next+"."+params.getInt("intDroidType")+"."+params.getInt("intTrackType");
            params.put(FIELD,ticket);
            ensure(utils.setScriptVar(mission,TICKET,ticket) && messageTo(mission,"findTarget",params,delay,true),
                "Cannot schedule this search");
        }
        catch (IllegalArgumentException unavailable) { end(mission); }
    }

    public static boolean active(obj_id mission, dictionary from, dictionary next) throws InterruptedException
    {
        if (!enrolled(mission)) return from == null || !from.isString(FIELD);
        if (from == null || !from.isString(FIELD) || !utils.hasScriptVar(mission,TICKET)) return false;
        String request = from.getString(FIELD);
        if (request == null || !request.equals(utils.getStringScriptVar(mission,TICKET))) return false;
        try
        {
            check(mission,getMissionHolder(mission),getObjIdObjVar(mission,"objTarget"));
            if (next != null)
            {
                ensure(from.isInt("intDroidType") && from.isInt("intTrackType") && request.equals(
                    getStringObjVar(mission,HISTORY)+"."+from.getInt("intDroidType")+"."+from.getInt("intTrackType")),
                    "Droid request changed");
                next.put(FIELD,request);
            }
            return true;
        }
        catch (IllegalArgumentException unavailable) { end(mission); return false; }
    }

    // Loss is confirmed before queuing its notification. Its delayed message
    // must not revoke the next search, even if the old ticket is already gone.
    public static boolean notifyLoss(obj_id mission, dictionary params) throws InterruptedException
    {
        if (!enrolled(mission)) return params == null || !params.isString(FIELD);
        return params != null && params.isString(FIELD) && hasObjVar(mission,HISTORY) &&
            params.getString(FIELD).startsWith(getStringObjVar(mission,HISTORY)+".");
    }


    public static boolean enrolled(obj_id mission)
    {
        return isIdValid(mission) && hasObjVar(mission,AUTHORITY);
    }

    /** Called at native mission start, for a real target with an object identity.
     * Never infer an expiry from the moment the player happens to log back in. */
    public static void accepted(obj_id mission, obj_id actor, obj_id target) throws InterruptedException
    {
        if (!isIdValid(actor) || !hasObjVar(actor,SELECTOR) || !isIdValid(target) || enrolled(mission)) return;
        try
        {
            Entry rule = outpost_extension.require(getStringObjVar(actor,SELECTOR),"M148");
            outpost_extension.warrantReceiver(rule,mission,actor);
            int now = getGameTime();
            ensure(now > 0 && now <= Integer.MAX_VALUE-bounty_hunter.BOUNTY_MISSION_TIME_LIMIT,
                "Cannot establish the warrant deadline");
            String[] stamp = {rule.id,rule.fingerprint,rule.value("scope"),oid(actor),oid(target),
                Integer.toString(now),Integer.toString(now+bounty_hunter.BOUNTY_MISSION_TIME_LIMIT)};
            ensure(setObjVar(mission,AUTHORITY,stamp) && java.util.Arrays.equals(stamp,getStringArrayObjVar(mission,AUTHORITY)),
                "Cannot enroll this warrant");
        }
        catch (IllegalArgumentException unavailable)
        {
            sendSystemMessage(actor,"Droid report controls were not enabled for this warrant.",null);
        }
    }

    private static String[] check(obj_id mission, obj_id actor, obj_id mark) throws InterruptedException
    {
        String[] stamp = getStringArrayObjVar(mission,AUTHORITY);
        ensure(stamp != null && stamp.length == 7 && stamp[3].equals(oid(actor)) && stamp[4].equals(oid(mark)) &&
            getGameTime() >= exactLong(stamp[5]) && getGameTime() < exactLong(stamp[6]), "Expired or changed warrant");
        Entry rule = outpost_extension.require(stamp[0],"M148");
        outpost_extension.warrantReceiver(rule,mission,actor);
        ensure(stamp[1].equals(rule.fingerprint) && stamp[2].equals(rule.value("scope")), "Replaced warrant");
        return stamp;
    }

    private static void hide(obj_id mission) throws InterruptedException
    {
        if (!hasObjVar(mission,WAYPOINT)) return;
        obj_id marker = getObjIdObjVar(mission,WAYPOINT);
        if (!isIdValid(marker)) return;
        setWaypointVisible(marker,false);
        setWaypointActive(marker,false);
        setWaypointColor(marker,"invisible");
        obj_id actor = getMissionHolder(mission);
        if (liveObject(actor))
        {
            location here = getWorldLocation(actor);
            if (validPoint(here)) setWaypointLocation(marker,here);
        }
    }

    public static void end(obj_id mission) throws InterruptedException
    {
        if (!enrolled(mission)) return;
        utils.removeScriptVar(mission,TICKET);
        utils.removeScriptVar(mission,"intTracking");
        hide(mission);
        utils.removeScriptVar(mission,WATCH);
        String[] stamp = getStringArrayObjVar(mission,AUTHORITY);
        if (stamp != null && stamp.length == 7 && stamp[2] != null && stamp[2].matches("[a-z][a-z0-9_]{0,30}"))
            utils.removeScriptVar(mission,"outpost.personal."+stamp[2]+".pursuit");
    }

    private static boolean schedule(obj_id mission, int contact) throws InterruptedException
    {
        dictionary pulse = new dictionary();
        pulse.put("contact",contact);
        return messageTo(mission,"outpostProbeWatch",pulse,0.5f,false);
    }

    public static boolean received(obj_id mission, obj_id actor, location observed, boolean seeker)
        throws InterruptedException
    {
        try
        {
            obj_id mark = getObjIdObjVar(mission,"objTarget");
            String[] stamp = check(mission,actor,mark);
            ensure(liveObject(mark) && validPoint(observed), "The mark must be locally verifiable");
            location here = getWorldLocation(mark);
            ensure(validPoint(here) && here.area.equals(observed.area) && (!seeker ||
                (Float.compare(here.x,observed.x) == 0 && Float.compare(here.z,observed.z) == 0)),
                "The droid response no longer matches the mark");
            int serial = utils.hasScriptVar(mission,SERIAL) ? utils.getIntScriptVar(mission,SERIAL) : 0;
            if (!seeker)
            {
                end(mission);
                ensure(serial >= 0 && serial < Integer.MAX_VALUE &&
                    utils.setScriptVar(mission,SERIAL,++serial), "Cannot record contact identity");
            }
            else ensure(serial > 0 && utils.hasScriptVar(mission,WATCH) &&
                utils.getIntScriptVar(mission,WATCH) == serial, "A probot report is required first");
            outpost_personal_contacts.observe(stamp[0],actor,mission,mark,serial,
                getGameTime(),Integer.parseInt(stamp[6]),seeker);
            if (!seeker)
                ensure(utils.setScriptVar(mission,WATCH,serial) && schedule(mission,serial),"Cannot watch this contact");
            return true;
        }
        catch (IllegalArgumentException unavailable)
        {
            end(mission);
            if (liveObject(actor)) sendSystemMessage(actor,"No current fix. Reacquire the planet with a probot.",null);
            return false;
        }
    }

    /** A delayed event can affect only its own contact. Never send fresh coordinates from a timer. */
    public static void watch(obj_id mission, dictionary pulse) throws InterruptedException
    {
        if (pulse == null || !pulse.isInt("contact") || !utils.hasScriptVar(mission,WATCH)) return;
        int serial = pulse.getInt("contact");
        if (serial != utils.getIntScriptVar(mission,WATCH)) return;
        try
        {
            obj_id actor = getMissionHolder(mission);
            obj_id mark = getObjIdObjVar(mission,"objTarget");
            String[] stamp = check(mission,actor,mark);
            outpost_personal_contacts.Report report =
                outpost_personal_contacts.report(stamp[0],actor,mission,mark,serial,true);
            if (report != null && (report.lastSeen == null || utils.hasScriptVar(mission,"intTracking")) &&
                schedule(mission,serial)) return;
        }
        catch (IllegalArgumentException unavailable) { /* Retire stale permissions or contact. */ }
        end(mission);
    }
}
