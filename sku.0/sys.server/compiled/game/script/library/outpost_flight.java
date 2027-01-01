package script.library;

import script.dictionary;
import script.obj_id;
import script.library.outpost_release.Entry;

/**
 * Optional flight envelope for the existing atmospheric ground missile.
 * The ship still receives the stock message. Only the normal server handler
 * applies damage, after the usual faction, battlefield, range and sight checks.
 */
public final class outpost_flight extends script.base_script
{
    private static final String SLOT = "outpost.trajectory";
    private static final String PIN = SLOT + "Pin";
    private static final String SHOT = "outpost.flight.active";
    private static final String DEVICE = "outpostLauncher";
    private static final String SERIAL = "outpostLaunchedAt";
    private static final String RULE = "outpostProfile";
    private static final String WARM = "outpostProfileId";

    private static boolean here(obj_id object)
    {
        return isIdValid(object) && object.isLoaded() && object.isAuthoritative()
            && !object.isBeingDestroyed() && exists(object);
    }

    public static boolean bound(obj_id launcher)
    {
        return isIdValid(launcher) && (hasObjVar(launcher, SLOT) || hasObjVar(launcher, PIN));
    }

    private static Entry rule(obj_id launcher)
    {
        if (!here(launcher) || !hasObjVar(launcher, SLOT) || !hasObjVar(launcher, PIN))
            return null;
        String id = getStringObjVar(launcher, SLOT);
        if (!outpost_release.has(id, "galaxy.trajectory/1"))
            return null;
        Entry spec = outpost_release.require(id, "galaxy.trajectory/1");
        if (!spec.fingerprint.equals(getStringObjVar(launcher, PIN))
            || !"stock-arrival".equals(spec.value("collision"))
            || !"targeted".equals(spec.value("guidance")))
            return null;
        return spec;
    }

    /** Freeze the selected policy at warmup, before any ammunition is spent. */
    public static boolean arm(obj_id launcher, dictionary request)
    {
        if (!bound(launcher))
            return true;
        try
        {
            Entry spec = rule(launcher);
            if (spec == null)
                return false;
            request.put(WARM, spec.id);
            request.put(RULE, spec.fingerprint);
            return true;
        }
        catch (RuntimeException invalid)
        {
            return false;
        }
    }

    public static boolean guarded(obj_id launcher, dictionary request)
    {
        return bound(launcher) || (request != null && (request.containsKey(WARM) || request.containsKey(RULE)));
    }

    /**
     * Called immediately before the native ammunition debit. Bind one pending
     * shot to this launcher. A later launch may supersede a lost callback once
     * the expected arrival has elapsed. Old messages can never clear a newer one.
     */
    public static boolean launch(obj_id launcher, obj_id player, obj_id target, float seconds,
                                 boolean ownsWarmup, dictionary request, dictionary impact) throws InterruptedException
    {
        if (!guarded(launcher, request))
            return true;
        try
        {
            Entry spec = rule(launcher);
            if (!ownsWarmup || spec == null || request == null || !spec.id.equals(request.getString(WARM))
                || !spec.fingerprint.equals(request.getString(RULE)) || !here(player) || !here(target) || impact == null ||
                !target.equals(getLookAtTarget(player)) || !Float.isFinite(seconds) || seconds <= 0)
                return false;
            long duration = (long) Math.ceil(1000.0 * seconds);
            long now = System.currentTimeMillis();
            if (duration < 1 || duration >= spec.number("lifetime") || now <= 0)
                return false;
            if (utils.hasScriptVar(launcher, SHOT))
            {
                dictionary previous = utils.getDictionaryScriptVar(launcher, SHOT);
                if (previous == null || now - previous.getLong(SERIAL) < previous.getLong("duration"))
                    return false;
            }
            dictionary shot = new dictionary();
            shot.put(SERIAL, now);
            shot.put(RULE, spec.fingerprint);
            shot.put("player", player);
            shot.put("target", target);
            shot.put("duration", duration);
            if (!utils.setScriptVar(launcher, SHOT, shot))
                return false;
            impact.put(DEVICE, launcher);
            impact.put(SERIAL, now);
            impact.put(RULE, spec.fingerprint);
            return true;
        }
        catch (RuntimeException invalid)
        {
            return false;
        }
    }

    /** A native scheduled arrival is one contact, never a guessed sweep. */
    public static boolean consume(obj_id target, obj_id player, dictionary impact) throws InterruptedException
    {
        if (impact == null)
            return false;
        if (!impact.containsKey(DEVICE) && !impact.containsKey(SERIAL) && !impact.containsKey(RULE))
            return true;
        try
        {
            obj_id launcher = impact.getObjId(DEVICE);
            if (!here(launcher) || !utils.hasScriptVar(launcher, SHOT))
                return false;
            dictionary shot = utils.getDictionaryScriptVar(launcher, SHOT);
            if (shot == null || !target.equals(shot.getObjId("target")) || !player.equals(shot.getObjId("player"))
                || shot.getLong(SERIAL) <= 0 || shot.getLong(SERIAL) != impact.getLong(SERIAL)
                || !shot.getString(RULE).equals(impact.getString(RULE)))
                return false;
            // Retire the exact callback even if a later check rejects it.
            if (!utils.removeScriptVar(launcher, SHOT))
                return false;
            Entry spec = rule(launcher);
            if (spec == null || !spec.fingerprint.equals(shot.getString(RULE)))
                return false;
            long elapsed = System.currentTimeMillis() - shot.getLong(SERIAL);
            if (elapsed < 0 || shot.getLong("duration") <= 0)
                return false;
            // A scheduler tick may round down. Charge at least the planned time.
            long arrival = Math.max(elapsed, shot.getLong("duration"));
            return target.equals(outpost_world.firstContact(spec.id, player, target, arrival,
                new obj_id[] { target }, new long[] { arrival }));
        }
        catch (RuntimeException invalid)
        {
            return false;
        }
    }
}
