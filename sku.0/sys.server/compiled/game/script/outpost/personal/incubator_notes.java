package script.outpost.personal;

import script.menu_info;
import script.menu_info_types;
import script.obj_id;
import script.library.incubator;
import script.library.outpost_extension;
import script.library.outpost_personal_incubator;
import script.library.outpost_release.Entry;
import script.library.outpost_systems_menu;

/** A read-only view of the active breeder's last complete native session. */
public final class incubator_notes extends outpost_systems_menu
{
    private static final String ENTRY = "outpost.personalBatch";
    private static final int RECORD = menu_info_types.SERVER_MENU38;

    private static Entry active(obj_id self, obj_id player) throws InterruptedException
    {
        if (!hasObjVar(self,ENTRY) || !hasScript(self,"systems.beast.base_incubator") ||
            !atConsole(player,self) || !incubator.validateActiveUser(self,player)) return null;
        Entry rule = outpost_extension.require(getStringObjVar(self,ENTRY),"M133");
        outpost_extension.authorize(rule,self);
        return rule;
    }

    public int OnObjectMenuRequest(obj_id self, obj_id player, menu_info menu) throws InterruptedException
    {
        try
        {
            Entry entry = active(self,player);
            if (entry != null) offerMenu(entry,self,player,menu,RECORD,"Incubation record");
        }
        catch (IllegalArgumentException unavailable) { /* No approved record for the requesting owner. */ }
        return SCRIPT_CONTINUE;
    }

    public int OnObjectMenuSelect(obj_id self, obj_id player, int item) throws InterruptedException
    {
        if (item != RECORD) return SCRIPT_CONTINUE;
        try
        {
            Entry entry = active(self,player);
            if (entry != null && chose(entry,self,player,item))
                outpost_personal_incubator.status(entry.id,self,player);
        }
        catch (IllegalArgumentException unavailable) { tell(player,"This incubator needs review."); }
        return SCRIPT_CONTINUE;
    }
}
