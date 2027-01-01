package script.outpost.motion;

import script.dictionary;
import script.obj_id;
import script.library.outpost_extension;
import script.library.outpost_release.Entry;
import script.library.outpost_systems_menu;
import script.library.utils;

/** Route selectors are installed by the operator. Entry and host pins are
 * checked again inside the actual operation. */
abstract class motion_gate extends outpost_systems_menu
{
    protected static Entry active(obj_id owner, String feature) throws InterruptedException
    {
        String route = "outpost.motion." + feature;
        if (!hasObjVar(owner, route))
            return null;
        Entry e = outpost_extension.require(getStringObjVar(owner, route), feature);
        outpost_extension.authorize(e, owner);
        return e;
    }

    protected static void held(obj_id owner, String feature, Exception why) throws InterruptedException
    {
        String tag = "outpost.motion.held" + feature;
        if (!utils.hasScriptVar(owner, tag))
        {
            utils.setScriptVar(owner, tag, 1);
            LOG("outpost", "Motion action held on " + owner + " for " + feature + " · " + why.getMessage());
        }
    }

    protected static boolean deadline(obj_id host, Entry rule, long epochMs, String callback)
        throws InterruptedException
    {
        long remaining = epochMs - System.currentTimeMillis();
        String key = "outpost.motion.deadline" + rule.value("feature");
        if (remaining <= 0)
        {
            utils.removeScriptVar(host, key);
            return true;
        }
        if (utils.hasScriptVar(host, key) && rule.fingerprint.equals(utils.getStringScriptVar(host, key)))
            return false;
        dictionary data = new dictionary();
        data.put("pin", rule.fingerprint);
        if (!utils.setScriptVar(host, key, rule.fingerprint)
            || !messageTo(host, callback, data, remaining / 1000.0f, false))
        {
            utils.removeScriptVar(host, key);
            throw new IllegalStateException("Unable to schedule motion closure");
        }
        return false;
    }

    protected static boolean delivered(obj_id host, Entry rule, dictionary data) throws InterruptedException
    {
        String key = "outpost.motion.deadline" + rule.value("feature");
        return data != null && rule.fingerprint.equals(data.getString("pin"))
            && utils.hasScriptVar(host, key) && rule.fingerprint.equals(utils.getStringScriptVar(host, key))
            && utils.removeScriptVar(host, key);
    }
}
