package script.outpost.personal;

import script.dictionary;
import script.menu_info;
import script.menu_info_types;
import script.obj_id;
import script.library.outpost_extension;
import script.library.outpost_personal_lookout;
import script.library.outpost_release.Entry;
import script.library.outpost_systems_menu;

/** A powered home fixture. Keep the ordinary owner-only power action independent of viewing. */
public final class lookout extends outpost_systems_menu
{
    private static final String ID = "outpost.personalLookout";
    private static final int VIEW = menu_info_types.SERVER_MENU35;
    private static final int EXIT = menu_info_types.SERVER_MENU36;

    private static Entry installed(obj_id self) throws InterruptedException
    {
        Entry e = outpost_extension.require(getStringObjVar(self,ID),"M453");
        outpost_extension.authorize(e,self);
        return e;
    }

    public int OnObjectMenuRequest(obj_id self, obj_id actor, menu_info menu) throws InterruptedException
    {
        if (!hasObjVar(self,ID) || !atConsole(actor,self)) return SCRIPT_CONTINUE;
        try
        {
            Entry e = installed(self);
            if (outpost_personal_lookout.using(e.id,self,actor)) offerMenu(e,self,actor,menu,EXIT,"End view");
            else offerMenu(e,self,actor,menu,VIEW,"Look through telescope");
        }
        catch (IllegalArgumentException unavailable) { /* No active station to offer. */ }
        return SCRIPT_CONTINUE;
    }

    private static void schedule(obj_id self, int page) throws InterruptedException
    {
        dictionary pulse = new dictionary();
        pulse.put("pageId",page);
        if (!messageTo(self,"outpostLookoutPulse",pulse,0.5f,false))
            outpost_personal_lookout.end(self,null,page);
    }

    public int OnObjectMenuSelect(obj_id self, obj_id actor, int item) throws InterruptedException
    {
        if ((item != VIEW && item != EXIT) || !hasObjVar(self,ID)) return SCRIPT_CONTINUE;
        try
        {
            Entry e = installed(self);
            if (!chose(e,self,actor,item)) return SCRIPT_CONTINUE;
            if (item == EXIT) outpost_personal_lookout.end(self,actor,-1);
            else if (atConsole(actor,self))
            {
                schedule(self,outpost_personal_lookout.begin(e.id,self,actor));
                sendDirtyObjectMenuNotification(self);
            }
        }
        catch (IllegalArgumentException unavailable) { tell(actor,"The telescope is unavailable. Check power and access."); }
        return SCRIPT_CONTINUE;
    }

    public int outpostLookoutPulse(obj_id self, dictionary data) throws InterruptedException
    {
        if (data == null || !data.isInt("pageId")) return SCRIPT_CONTINUE;
        int page = data.getInt("pageId");
        if (page < 0) return SCRIPT_CONTINUE;
        try
        {
            if (!hasObjVar(self,ID)) outpost_personal_lookout.end(self,null,page);
            else if (outpost_personal_lookout.refresh(installed(self).id,self,page)) schedule(self,page);
        }
        catch (IllegalArgumentException unavailable) { outpost_personal_lookout.end(self,null,page); }
        return SCRIPT_CONTINUE;
    }

    public int outpostLookoutClosed(obj_id self, dictionary data) throws InterruptedException
    {
        if (data != null && data.isObjId("player") && data.isInt("pageId") && data.getInt("pageId") >= 0 &&
            isIdValid(data.getObjId("player"))) outpost_personal_lookout.end(self,data.getObjId("player"),data.getInt("pageId"));
        return SCRIPT_CONTINUE;
    }

    public int OnDetach(obj_id self) throws InterruptedException
    {
        outpost_personal_lookout.end(self,null,-1);
        return SCRIPT_CONTINUE;
    }

    public int OnUnloadedFromMemory(obj_id self) throws InterruptedException { return OnDetach(self); }
}
