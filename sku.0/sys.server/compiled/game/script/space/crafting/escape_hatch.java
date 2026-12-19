package script.space.crafting;

import script.*;
import script.library.space_transition;
import script.library.space_combat;

public class escape_hatch extends script.base_script
{
    public escape_hatch()
    {
    }
    public int OnAttach(obj_id self) throws InterruptedException
    {
        return SCRIPT_CONTINUE;
    }
    public int OnObjectMenuRequest(obj_id self, obj_id player, menu_info mi) throws InterruptedException
    {
        menu_info_data data = mi.getMenuItemByType(menu_info_types.ITEM_USE);
        string_id strSpam = new string_id("space/space_interaction", "eject");
        mi.addRootMenu(menu_info_types.ITEM_USE, strSpam);
        return SCRIPT_CONTINUE;
    }
    public int OnObjectMenuSelect(obj_id self, obj_id objPlayer, int item) throws InterruptedException
    {
        LOG("space", "ESCAPE POD");
        if (item == menu_info_types.ITEM_USE)
        {
            obj_id objShip = space_transition.getContainingShip(objPlayer);
            obj_id objOwner = getOwner(objShip);
            LOG("space", "objOwner is " + objOwner + " player is " + objPlayer);
            if (objOwner == objPlayer)
            {
                space_combat.beginOwnerEjection(objShip, objPlayer, false);
                return SCRIPT_CONTINUE;
            }
            else 
            {
                string_id strSpam = new string_id("space/space_interaction", "ejecting");
                sendSystemMessage(objPlayer, strSpam);
                space_transition.teleportPlayerToLaunchLoc(objPlayer);
            }
        }
        return SCRIPT_CONTINUE;
    }
}
