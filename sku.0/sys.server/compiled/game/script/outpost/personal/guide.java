package script.outpost.personal;

import script.dictionary;
import script.menu_info;
import script.menu_info_types;
import script.obj_id;
import script.library.outpost_extension;
import script.library.outpost_personal_tour;
import script.library.outpost_release.Entry;
import script.library.outpost_systems_menu;
import script.library.utils;

/** Opt in only on a reserved venue greeter. Membership, leaving and departure
 * have separate menu receipts. A stale Join can never become a Leave. */
public final class guide extends outpost_systems_menu
{
    private static final String ID = "outpost.personalTour";
    private static final String PULSE = "outpost.tour.monitor";
    private static final int JOIN = menu_info_types.SERVER_MENU37;
    private static final int LEAVE = menu_info_types.SERVER_MENU38;
    private static final int NEXT = menu_info_types.SERVER_MENU39;

    private static Entry plan(obj_id self) throws InterruptedException
    {
        Entry e = outpost_extension.require(getStringObjVar(self,ID),"M248");
        outpost_extension.authorize(e,self);
        return e;
    }

    public int OnObjectMenuRequest(obj_id self, obj_id actor, menu_info menu) throws InterruptedException
    {
        if (!hasObjVar(self,ID) || !atConsole(actor,self)) return SCRIPT_CONTINUE;
        try
        {
            Entry e = plan(self);
            if (outpost_personal_tour.member(e.id,self,actor))
            {
                offerMenu(e,self,actor,menu,LEAVE,"Leave tour");
                offerMenu(e,self,actor,menu,NEXT,"Continue tour");
            }
            else offerMenu(e,self,actor,menu,JOIN,"Join tour");
        }
        catch (IllegalArgumentException unavailable) { /* No valid offer. */ }
        return SCRIPT_CONTINUE;
    }

    private static boolean monitor(obj_id self) throws InterruptedException
    {
        if (utils.hasScriptVar(self,PULSE)) return true;
        if (!utils.setScriptVar(self,PULSE,true) || !messageTo(self,"outpostTourPulse",null,0.5f,false))
        {
            utils.removeScriptVar(self,PULSE);
            outpost_personal_tour.cancel(self);
            return false;
        }
        return true;
    }

    public int OnObjectMenuSelect(obj_id self, obj_id actor, int item) throws InterruptedException
    {
        if ((item != JOIN && item != LEAVE && item != NEXT) || !hasObjVar(self,ID)) return SCRIPT_CONTINUE;
        try
        {
            Entry e = plan(self);
            if (!chose(e,self,actor,item)) return SCRIPT_CONTINUE;
            if (item == LEAVE)
            {
                outpost_personal_tour.leave(e.id,self,actor);
                tell(actor,"You left the tour.");
            }
            else if (item == JOIN && atConsole(actor,self))
            {
                outpost_personal_tour.enroll(e.id,self,actor);
                tell(actor,monitor(self)
                    ? "You joined the tour. Stay near the guide and choose Continue tour when everyone is ready."
                    : "The guide could not start. Please join again.");
            }
            else if (item == NEXT && atConsole(actor,self))
            {
                if (outpost_personal_tour.depart(e.id,self,actor))
                {
                    if (!monitor(self)) tell(actor,"The guide stopped. Please join again.");
                }
                else tell(actor,"The guide will wait here until everyone is present and can enter the next room.");
            }
            sendDirtyObjectMenuNotification(self);
        }
        catch (IllegalArgumentException unavailable) { tell(actor,"Regroup at the guide and check the route again."); }
        return SCRIPT_CONTINUE;
    }

    public int outpostTourPulse(obj_id self, dictionary data) throws InterruptedException
    {
        if (!utils.hasScriptVar(self,PULSE)) return SCRIPT_CONTINUE;
        utils.removeScriptVar(self,PULSE);
        try
        {
            if (!hasObjVar(self,ID)) return halt(self);
            if (!outpost_personal_tour.checkRoute(plan(self).id,self) || !monitor(self))
                sendDirtyObjectMenuNotification(self);
        }
        catch (IllegalArgumentException unavailable) { return halt(self); }
        return SCRIPT_CONTINUE;
    }

    private static int halt(obj_id self) throws InterruptedException
    {
        utils.removeScriptVar(self,PULSE);
        outpost_personal_tour.cancel(self);
        return SCRIPT_CONTINUE;
    }

    public int OnMovePathBlocked(obj_id self) throws InterruptedException { return halt(self); }
    public int OnMovePathNotFound(obj_id self) throws InterruptedException { return halt(self); }
    public int OnDetach(obj_id self) throws InterruptedException { return halt(self); }
    public int OnUnloadedFromMemory(obj_id self) throws InterruptedException { return halt(self); }
}
