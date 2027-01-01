package script.outpost.personal;

import script.menu_info;
import script.menu_info_types;
import script.obj_id;
import script.library.outpost_extension;
import script.library.outpost_personal_room;
import script.library.outpost_personal_room.Review;
import script.library.outpost_release.Entry;
import script.library.outpost_systems_menu;
import script.library.utils;

/** One owner-only radial on an installed room controller. The menu
 * receipt never supplies a destination, orientation or occupancy verdict. */
public final class room extends outpost_systems_menu
{
    private static final String SELECTOR = "outpost.personal.M210";
    private static final String OFFER = "outpost.personal.roomOffer";
    private static final int UNDO = menu_info_types.SERVER_MENU35;

    private static Entry active(obj_id self, obj_id owner) throws InterruptedException
    {
        if (!hasObjVar(self,SELECTOR) || !hasObjVar(self,"outpost.personal.roomOwner") ||
            !isIdValid(owner) || !owner.equals(getObjIdObjVar(self,"outpost.personal.roomOwner")) ||
            !atConsole(owner,self)) return null;
        Entry e = outpost_extension.require(getStringObjVar(self,SELECTOR),"M210");
        outpost_extension.authorize(e,self);
        return e;
    }

    private static String receipt(obj_id owner, Review view)
    {
        return owner.getValue() + "/" + (view == null ? "empty" :
            view.revision + "/" + view.item.getValue() + "/" + view.interrupted);
    }

    public int OnObjectMenuRequest(obj_id self, obj_id owner, menu_info menu) throws InterruptedException
    {
        try
        {
            Entry e = active(self,owner);
            if (e == null) return SCRIPT_CONTINUE;
            Review view = outpost_personal_room.review(e.id,self,owner);
            if (utils.setScriptVar(self,OFFER,receipt(owner,view)))
                offerMenu(e,self,owner,menu,UNDO,view == null ? "Furniture undo help" :
                    view.interrupted ? "Check interrupted furniture undo" : "Undo last furniture move");
        }
        catch (RuntimeException unavailable)
        {
            utils.removeScriptVar(self,OFFER);
        }
        return SCRIPT_CONTINUE;
    }

    public int OnObjectMenuSelect(obj_id self, obj_id owner, int item) throws InterruptedException
    {
        if (item != UNDO) return SCRIPT_CONTINUE;
        try
        {
            Entry e = active(self,owner);
            if (e == null || !chose(e,self,owner,item)) return SCRIPT_CONTINUE;
            Review view = outpost_personal_room.review(e.id,self,owner);
            if (!utils.hasScriptVar(self,OFFER) || !receipt(owner,view).equals(utils.getStringScriptVar(self,OFFER)) ||
                !utils.removeScriptVar(self,OFFER))
            {
                tell(owner,"The room changed. Reopen the controller to check the latest move.");
                return SCRIPT_CONTINUE;
            }
            if (view == null)
            {
                tell(owner,"No move recorded. Use Move Furniture on an enrolled upright item in this room. Move it horizontally.");
                return SCRIPT_CONTINUE;
            }
            outpost_personal_room.confirm(e.id,self,owner,view.revision,view.item,view.interrupted);
            sendDirtyObjectMenuNotification(self);
            tell(owner,view.interrupted ? "The original position is confirmed." : "Furniture returned to its previous position.");
        }
        catch (RuntimeException unavailable)
        {
            tell(owner,"Undo unconfirmed. Stay near the item and its old position. Check permissions, room layout and clearance.");
            sendDirtyObjectMenuNotification(self);
        }
        return SCRIPT_CONTINUE;
    }
}
