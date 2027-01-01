package script.outpost.personal;

import script.dictionary;
import script.obj_id;
import script.library.outpost_personal_target;

/** Attach only to an enrolled defender on a server with target invalidation. */
public final class guard extends script.base_script
{
    private static final String ID = "outpost.personalCounter";

    public int outpostCounterReady(obj_id self, dictionary data) throws InterruptedException
    {
        if (data == null || !data.containsKey("parry") || !hasObjVar(self,ID)) return SCRIPT_CONTINUE;
        String ticket = data.getString("parry");
        if (ticket == null) return SCRIPT_CONTINUE;
        try { outpost_personal_target.offerCounter(getStringObjVar(self,ID),self,ticket); }
        catch (IllegalArgumentException unavailable) { outpost_personal_target.endWindow(self,ticket); }
        return SCRIPT_CONTINUE;
    }

    public int outpostCounterChoice(obj_id self, dictionary data) throws InterruptedException
    {
        if (!hasObjVar(self,ID)) return end(self);
        try { outpost_personal_target.counter(getStringObjVar(self,ID),self,data); }
        catch (IllegalArgumentException unavailable) { return end(self); }
        return SCRIPT_CONTINUE;
    }

    public int outpostCounterExpiry(obj_id self, dictionary data) throws InterruptedException
    {
        if (data != null && data.containsKey("parry") && data.getString("parry") != null)
            outpost_personal_target.endWindow(self,data.getString("parry"));
        return SCRIPT_CONTINUE;
    }

    private static int end(obj_id self) throws InterruptedException
    {
        outpost_personal_target.endWindow(self,null);
        return SCRIPT_CONTINUE;
    }

    public int OnLogin(obj_id self) throws InterruptedException { return end(self); }
    public int OnLogout(obj_id self) throws InterruptedException { return end(self); }
    public int OnIncapacitated(obj_id self, obj_id source) throws InterruptedException { return end(self); }
    public int OnLostTarget(obj_id self, obj_id target) throws InterruptedException { return end(self); }
    public int OnExitedCombat(obj_id self) throws InterruptedException { return end(self); }
    public int OnUnloadedFromMemory(obj_id self) throws InterruptedException { return end(self); }
    public int OnDetach(obj_id self) throws InterruptedException { return end(self); }
}
