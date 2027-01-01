package script.outpost.systems;

import script.menu_info;
import script.obj_id;
import script.library.outpost_social_personal;

/** Optional item directly inside the character's inventory. It can open controls, never grant access. */
public final class social_badge extends outpost_social_personal
{
    public int OnObjectMenuRequest(obj_id self, obj_id player, menu_info menu) throws InterruptedException
    {
        for (int slot : new int[]{ CARD, CAMP })
            try { badgeMenu(self, player, menu, slot); }
            catch (IllegalArgumentException | IllegalStateException | ArithmeticException unavailable) { /* skip */ }
        return SCRIPT_CONTINUE;
    }

    public int OnObjectMenuSelect(obj_id self, obj_id player, int item) throws InterruptedException
    {
        if (item == CARD || item == CAMP)
            try { badgeChoice(self, player, item); }
            catch (IllegalArgumentException | IllegalStateException | ArithmeticException denied)
            {
                tell(player, "This personal control is unavailable. Reopen your badge.");
            }
        return SCRIPT_CONTINUE;
    }
}
