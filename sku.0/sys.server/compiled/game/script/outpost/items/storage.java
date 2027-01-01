package script.outpost.items;

import script.obj_id;
import script.library.outpost_items_house;
import script.library.outpost_items_menu;

/** Extra veto on a dedicated container. Never grant access or block removal. */
public class storage extends script.base_script
{
    public int OnAboutToReceiveItem(obj_id self, obj_id source, obj_id player, obj_id item) throws InterruptedException
    {
        try
        {
            outpost_items_house.facility(getStringObjVar(self, "outpost.items.entry"), player, self, source, item);
            return SCRIPT_CONTINUE;
        }
        catch (RuntimeException unavailable)
        {
            outpost_items_menu.refusal(player, unavailable);
            return SCRIPT_OVERRIDE;
        }
    }
}
