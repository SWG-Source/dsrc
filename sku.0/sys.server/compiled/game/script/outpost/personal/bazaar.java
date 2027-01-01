package script.outpost.personal;

import script.obj_id;
import script.library.outpost_personal_bazaar;

/** Observe the enrolled buyer's native request. Never intercept trading or
 * display inventory inferred from a query, fee or vendor count. */
public final class bazaar extends outpost_personal_bazaar
{
    public int OnQueryAuctions(obj_id self, obj_id buyer, obj_id container) throws InterruptedException
    {
        try { nativeQuery(self, buyer, container); }
        catch (RuntimeException unavailable) { return clear(self); }
        return SCRIPT_CONTINUE;
    }

    private static int clear(obj_id self) throws InterruptedException
    {
        try { forgetQuery(self); }
        catch (RuntimeException unavailable) { /* Leave ordinary market activity alone. */ }
        return SCRIPT_CONTINUE;
    }

    public int OnLogin(obj_id self) throws InterruptedException { return clear(self); }
    public int OnLogout(obj_id self) throws InterruptedException { return clear(self); }
    public int OnUnloadedFromMemory(obj_id self) throws InterruptedException { return clear(self); }
    public int OnDetach(obj_id self) throws InterruptedException { return clear(self); }
}
