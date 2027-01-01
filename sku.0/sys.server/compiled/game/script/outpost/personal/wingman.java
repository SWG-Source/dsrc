package script.outpost.personal;

import script.dictionary;
import script.menu_info;
import script.obj_id;
import script.library.outpost_personal_wing;

/** Attach to both opted-in pilots. Ordinary cockpit input is untouched. */
public final class wingman extends outpost_personal_wing
{
    public int OnObjectMenuRequest(obj_id self, obj_id player, menu_info menu) throws InterruptedException
    {
        if (self.equals(player))
        {
            try { wingMenu(self,menu); }
            catch (RuntimeException unavailable) { /* Hide an unavailable flight action. */ }
        }
        return SCRIPT_CONTINUE;
    }

    private static void lost(obj_id self)
    {
        if (isPlayerConnected(self))
            sendSystemMessage(self,"Wing contact unavailable. Check your group, ships, target and range.",null);
    }

    public int OnObjectMenuSelect(obj_id self, obj_id player, int slot) throws InterruptedException
    {
        if (slot==WING && self.equals(player))
        {
            try { wingSelect(self); }
            catch (RuntimeException changed) { lost(self); }
        }
        return SCRIPT_CONTINUE;
    }

    public int outpostWingChoose(obj_id self, dictionary params) throws InterruptedException
    {
        try { wingChoose(self,params); }
        catch (RuntimeException changed) { lost(self); }
        return SCRIPT_CONTINUE;
    }

    public int outpostWingInvite(obj_id self, dictionary event) throws InterruptedException
    {
        try { wingInvite(self,event); }
        catch (RuntimeException unavailable) { /* No verified contact, no invitation. */ }
        return SCRIPT_CONTINUE;
    }

    public int outpostWingPulse(obj_id self, dictionary event) throws InterruptedException
    {
        try { wingPulse(self,event); }
        catch (RuntimeException changed) { lost(self); }
        return SCRIPT_CONTINUE;
    }

    public int outpostWingAccept(obj_id self, dictionary params) throws InterruptedException
    {
        try { wingAccept(self,params); }
        catch (RuntimeException changed) { lost(self); }
        return SCRIPT_CONTINUE;
    }

    public int outpostWingTimeout(obj_id self, dictionary event) throws InterruptedException
    {
        wingTimeout(self,event);
        return SCRIPT_CONTINUE;
    }

    public int outpostWingClosed(obj_id self, dictionary event) throws InterruptedException
    {
        wingClosed(self,event);
        return SCRIPT_CONTINUE;
    }

    private static int reset(obj_id self) throws InterruptedException
    {
        try { clearWing(self); }
        catch (RuntimeException unavailable) { /* An old pin may already have been withdrawn. */ }
        return SCRIPT_CONTINUE;
    }

    public int OnLogin(obj_id self) throws InterruptedException { return reset(self); }
    public int OnLogout(obj_id self) throws InterruptedException { return reset(self); }
    public int OnMadeAuthoritative(obj_id self) throws InterruptedException { return reset(self); }
    public int OnUnloadedFromMemory(obj_id self) throws InterruptedException { return reset(self); }
    public int OnDetach(obj_id self) throws InterruptedException { return reset(self); }
    public int OnDeath(obj_id self, obj_id killer, obj_id corpse) throws InterruptedException { return reset(self); }
}
