package script.item.special;

import script.dictionary;
import script.library.utils;
import script.obj_id;
import script.obj_var;

public class officer_drop_item extends script.base_script
{
    public officer_drop_item()
    {
    }
    private static final int LIFESPAN = 18000;
    private static final String TIME_STAMP = "item.temporary.time_stamp";
    private static final String DROP_SCRIPT = "item.special.officer_drop_item";

    public int OnAttach(obj_id self) throws InterruptedException
    {
        if (!hasObjVar(self, TIME_STAMP))
        {
            setObjVar(self, TIME_STAMP, getGameTime());
        }
        return OnInitialize(self);
    }
    public int OnInitialize(obj_id self) throws InterruptedException
    {
        messageTo(self, "cleanUp", null, Math.max(1, getExpiry(self) - getGameTime()), false);
        return SCRIPT_CONTINUE;
    }
    private static int getExpiry(obj_id item)
    {
        obj_var stamp = getObjVar(item, TIME_STAMP);
        if (stamp == null)
        {
            return 0;
        }
        // Keep the original float deadline on existing drops. New timestamps retain individual seconds.
        if (stamp.getData() instanceof Float)
        {
            return (int)(stamp.getFloatData() + LIFESPAN);
        }
        return stamp.getIntData() + LIFESPAN;
    }
    public static boolean canStack(obj_id source, obj_id target)
    {
        if (!hasScript(source, DROP_SCRIPT))
        {
            return !hasScript(target, DROP_SCRIPT);
        }
        int expiry = getExpiry(source);
        return expiry > getGameTime() && hasScript(target, DROP_SCRIPT) && expiry == getExpiry(target);
    }
    public static boolean copyExpiry(obj_id source, obj_id split)
    {
        if (!hasScript(source, DROP_SCRIPT))
        {
            return true;
        }
        int expiry = getExpiry(source);
        int remaining = expiry - getGameTime();
        // Static item creation already scheduled a full lifetime. Also queue the inherited deadline.
        return remaining > 0 && hasScript(split, DROP_SCRIPT)
                && setObjVar(split, TIME_STAMP, expiry - LIFESPAN)
                && messageTo(split, "cleanUp", null, remaining, false);
    }
    public int OnGetAttributes(obj_id self, obj_id player, String[] names, String[] attribs) throws InterruptedException
    {
        int idx = utils.getValidAttributeIndex(names);
        int remaining = getExpiry(self) - getGameTime();
        if (idx != -1 && remaining > 0)
        {
            names[idx] = "storyteller_time_remaining";
            attribs[idx] = utils.formatTimeVerbose(remaining);
        }
        return SCRIPT_CONTINUE;
    }
    public int cleanUp(obj_id self, dictionary params) throws InterruptedException
    {
        if (self.isBeingDestroyed())
        {
            return SCRIPT_CONTINUE;
        }
        int dieTime = getExpiry(self) - getGameTime();
        if (dieTime < 1)
        {
            destroyObject(self);
        }
        else 
        {
            messageTo(self, "cleanUp", null, dieTime, false);
        }
        return SCRIPT_CONTINUE;
    }
}
