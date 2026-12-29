package script.fishing;

import script.*;
import script.library.minigame;
import script.library.prose;
import script.library.utils;

public class bobber extends script.base_script
{
    static final int RETRIEVE_SECONDS = 120;
    static final String RETRIEVE_UNTIL = "fishing.retrieveUntil";
    public static final string_id RETRIEVE = new string_id(minigame.STF_FISH, "bobber_menu_retrieve_fish");

    // The marker is a container template. It must stay in the water and never hold player items.
    public int OnOpenedContainer(obj_id self, obj_id who)
    {
        return SCRIPT_OVERRIDE;
    }

    public int OnAboutToBeTransferred(obj_id self, obj_id destContainer, obj_id transferer)
    {
        return SCRIPT_OVERRIDE;
    }

    public int OnAboutToReceiveItem(obj_id self, obj_id srcContainer, obj_id transferer, obj_id item)
    {
        return SCRIPT_OVERRIDE;
    }

    private boolean canRetrieve(obj_id self, obj_id player) throws InterruptedException
    {
        return self.equals(utils.getObjIdScriptVar(player, minigame.SCRIPTVAR_MARKER))
            && getCalendarTime() < utils.getIntScriptVar(self, RETRIEVE_UNTIL);
    }

    public int OnObjectMenuRequest(obj_id self, obj_id player, menu_info mi) throws InterruptedException
    {
        if (canRetrieve(self, player))
        {
            mi.addRootMenu(menu_info_types.SERVER_MENU1, RETRIEVE);
        }
        return SCRIPT_CONTINUE;
    }

    public int OnObjectMenuSelect(obj_id self, obj_id player, int item) throws InterruptedException
    {
        if (item != menu_info_types.SERVER_MENU1 || !canRetrieve(self, player))
        {
            return SCRIPT_CONTINUE;
        }
        // Consume the offer before creating inventory items or crediting the catch.
        utils.removeScriptVar(self, RETRIEVE_UNTIL);
        location castLoc = utils.getLocationScriptVar(player, minigame.SCRIPTVAR_LOCATION);
        int status = utils.getIntScriptVar(player, minigame.SCRIPTVAR_STATUS);
        obj_id myCatch = null;
        if (status == minigame.FS_CAUGHT)
        {
            myCatch = minigame.spawnFishingFish(player, castLoc);
        }
        else if (status == minigame.FS_LOOT)
        {
            obj_id[] loot = minigame.spawnFishingLoot(player, castLoc);
            if (loot != null && loot.length > 0)
            {
                myCatch = loot[0];
            }
        }
        if (isIdValid(myCatch))
        {
            prose_package ppCatch = prose.getPackage(minigame.PROSE_NOTIFY_CATCH, myCatch);
            sendSystemMessageProse(player, ppCatch);
        }
        minigame.stopFishing(player);
        return SCRIPT_CONTINUE;
    }
}
