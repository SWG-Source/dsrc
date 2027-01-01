package script.library;

import java.util.Arrays;
import script.location;
import script.obj_id;
import script.library.outpost_release.Entry;

/** The only payload is a timed, object-associated SUI. A stock client can
 * display the timer, while the web camera uses its own loaded eye position. */
public final class outpost_personal_lookout extends outpost_personal
{
    private outpost_personal_lookout() {}
    private static final String ACTIVE = "outpost.lookout.current";
    private static final String VIEW = "outpost.lookout.viewer";

    private static Terms station(Entry rule, obj_id host, obj_id actor) throws InterruptedException
    {
        Terms limits = hosted(rule,host);
        Entry power = outpost_extension.binding(rule);
        playerHere(actor);
        outpost_items_support.installed(host,power);
        outpost_items_support.peaceful(actor);
        outpost_items_support.room(actor,host,false);
        location p = getLocation(host);
        ensure(limits.string("station").equals(oid(host)) && power.value("provider").equals(getTemplateName(host)) &&
            !isSpaceScene() && hasCondition(host,CONDITION_ON) && outpost_rules.seal(host,power) != null &&
            liveObject(p.cell) && permissionsIsAllowed(p.cell, actor) && isValidInteriorLocation(p) &&
            separation(p,getLocation(actor))*100 <= limits.number("useRangeCm"), "Return to the powered telescope");
        return limits;
    }

    private static String[] read(obj_id host) throws InterruptedException
    {
        if (!utils.hasScriptVar(host,ACTIVE)) return null;
        String[] value = utils.getStringArrayScriptVar(host,ACTIVE);
        ensure(value != null && value.length == 7, "Close the stale telescope session");
        return value;
    }

    public static boolean using(String id, obj_id host, obj_id actor) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id,"M453");
        station(rule,host,actor);
        String[] row = read(host);
        if (row == null) return false;
        ensure(row[0].equals(rule.fingerprint) && row[1].equals(oid(actor)), "The telescope is occupied");
        return true;
    }

    public static int begin(String id, obj_id host, obj_id actor) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id,"M453");
        Terms limits = station(rule,host,actor);
        int now = getGameTime();
        ensure(now > 0 && read(host) == null, "The telescope is occupied");
        if (utils.hasScriptVar(actor,VIEW))
        {
            String[] old = utils.getStringArrayScriptVar(actor,VIEW);
            ensure(old != null && old.length == 7 && now >= exactLong(old[4]), "Close the previous view first");
            utils.removeScriptVar(actor,VIEW);
        }
        int page = createSUIPage(sui.SUI_COUNTDOWNTIMER, host, actor, "outpostLookoutClosed");
        ensure(page >= 0, "Could not open the telescope");
        int duration = limits.number("durationSec");
        String[] state = new String[]{rule.fingerprint,oid(actor),Integer.toString(page),
            Integer.toString(now),Long.toString((long)now+duration),oid(getLocation(host).cell),oid(host)};
        String policy = String.join(",",limits.string("useRangeCm"),limits.string("cameraRadiusCm"),
            limits.string("yawLimitDeg"),limits.string("pitchLimitDeg"),limits.string("fieldOfViewDeg"),
            limits.string("durationSec"));
        boolean sent = false;
        try
        {
            ensure(setSUIAssociatedObject(page,host) && setSUIMaxRangeToObject(page,limits.number("useRangeCm")/100f) &&
                setSUIProperty(page,sui.COUNTDOWNTIMER_PROMPT,sui.PROP_TEXT,"Telescope • Step away or choose End view to leave.") &&
                setSUIProperty(page,sui.CTRL_TITLE,sui.PROP_TEXT,"Telescope") &&
                setSUIProperty(page,sui.THIS,sui.COUNTDOWNTIMER_TIMEVALUE,"0,"+duration) &&
                setSUIProperty(page,sui.THIS,"outpostLookoutV1",policy) &&
                utils.setScriptVar(host,ACTIVE,state) && utils.setScriptVar(actor,VIEW,state) &&
                Arrays.equals(read(host),state) && Arrays.equals(utils.getStringArrayScriptVar(actor,VIEW),state) &&
                showSUIPage(page), "Could not begin the viewing session");
            sent = true;
            return page;
        }
        finally
        {
            if (!sent)
            {
                forceCloseSUIPage(page);
                utils.removeScriptVar(host,ACTIVE);
                utils.removeScriptVar(actor,VIEW);
            }
        }
    }

    /** A delayed pulse for a previous page must not close a newer viewer. */
    public static boolean refresh(String id, obj_id host, int page) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id,"M453");
        outpost_extension.authorize(rule,host);
        String[] state = read(host);
        if (state == null || page != exactLong(state[2])) return false;
        boolean ok = false;
        try
        {
            obj_id actor = obj_id.getObjId(exactLong(state[1]));
            station(rule,host,actor);
            int now = getGameTime();
            ok = state[0].equals(rule.fingerprint) && now >= exactLong(state[3]) && now < exactLong(state[4]) &&
                state[5].equals(oid(getLocation(host).cell)) && state[6].equals(oid(host)) &&
                utils.hasScriptVar(actor,VIEW) && Arrays.equals(state,utils.getStringArrayScriptVar(actor,VIEW));
            return ok;
        }
        finally { if (!ok) end(host,null,page); }
    }

    /** Cleanup is permitted after a rule was retired. The host can only close its own page. */
    public static void end(obj_id host, obj_id actor, int page) throws InterruptedException
    {
        if (!sameId(getSelf(),host) || !host.isAuthoritative()) return;
        String[] state = read(host);
        if (state == null || (page >= 0 && exactLong(state[2]) != page) ||
            (actor != null && !state[1].equals(oid(actor)))) return;
        utils.removeScriptVar(host,ACTIVE);
        obj_id viewer = obj_id.getObjId(exactLong(state[1]));
        if (liveObject(viewer) && utils.hasScriptVar(viewer,VIEW) &&
            Arrays.equals(state,utils.getStringArrayScriptVar(viewer,VIEW))) utils.removeScriptVar(viewer,VIEW);
        forceCloseSUIPage(Integer.parseInt(state[2]));
        sendDirtyObjectMenuNotification(host);
    }
}
