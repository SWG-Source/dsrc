package script.item;

import script.*;
import script.library.chat;

public class stuffed_tauntaun_toy extends script.base_script
{
    public stuffed_tauntaun_toy()
    {
    }
    // GU19.13 Japan relief toy (card 0SWGP1). SOE's in-game capture shows this exact line.
    public static final string_id SID_SPEAK = new string_id("collection", "speak_item");
    public static final String THANK_YOU = "Thank you for helping.";
    public int OnObjectMenuRequest(obj_id self, obj_id player, menu_info mi) throws InterruptedException
    {
        if (!isIdValid(player))
        {
            return SCRIPT_CONTINUE;
        }
        mi.addRootMenu(menu_info_types.ITEM_USE, SID_SPEAK);
        return SCRIPT_CONTINUE;
    }
    public int OnObjectMenuSelect(obj_id self, obj_id player, int item) throws InterruptedException
    {
        if (!isIdValid(player))
        {
            return SCRIPT_CONTINUE;
        }
        if (item == menu_info_types.ITEM_USE)
        {
            // Spatial chat from the toy shows both the bubble and the chat line.
            chat.chat(self, THANK_YOU);
        }
        return SCRIPT_CONTINUE;
    }
}
