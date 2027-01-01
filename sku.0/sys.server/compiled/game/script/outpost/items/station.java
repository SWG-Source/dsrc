package script.outpost.items;

import script.dictionary;
import script.menu_info;
import script.obj_id;
import script.library.outpost_items_menu;
import script.library.outpost_items_sessions;
import script.library.sui;

/** Opt in on one registered provider with an unused SERVER_MENU46 action. */
public class station extends script.base_script
{
    public int OnObjectMenuRequest(obj_id self, obj_id player, menu_info menu) throws InterruptedException
    {
        try
        {
            outpost_items_menu.menu(self, player, menu);
        }
        catch (IllegalArgumentException unavailable)
        {
            // A missing binding, incompatible role or stale installation offers no action.
        }
        return SCRIPT_CONTINUE;
    }

    public int OnObjectMenuSelect(obj_id self, obj_id player, int item) throws InterruptedException
    {
        try
        {
            outpost_items_menu.select(self, player, item);
        }
        catch (IllegalArgumentException unavailable)
        {
            outpost_items_menu.refusal(player, unavailable);
        }
        return SCRIPT_CONTINUE;
    }

    public int outpostConfirm(obj_id self, dictionary params) throws InterruptedException
    {
        try
        {
            outpost_items_menu.confirm(self, params);
        }
        catch (IllegalArgumentException unavailable)
        {
            if (params != null)
                outpost_items_menu.refusal(sui.getPlayerId(params), unavailable);
        }
        return SCRIPT_CONTINUE;
    }

    public int outpostDecision(obj_id self, dictionary params) throws InterruptedException
    {
        try
        {
            outpost_items_sessions.decide(self, params);
        }
        catch (IllegalArgumentException unavailable)
        {
            if (params != null)
                outpost_items_menu.refusal(sui.getPlayerId(params), unavailable);
        }
        return SCRIPT_CONTINUE;
    }

    public int outpostExpiry(obj_id self, dictionary params) throws InterruptedException
    {
        outpost_items_sessions.expire(self, params);
        return SCRIPT_CONTINUE;
    }

    public int OnAboutToBeTransferred(obj_id self, obj_id destination, obj_id transferer) throws InterruptedException
    {
        outpost_items_sessions.release(self);
        return SCRIPT_CONTINUE;
    }

    public int OnDetach(obj_id self) throws InterruptedException
    {
        outpost_items_sessions.release(self);
        return SCRIPT_CONTINUE;
    }

    public int OnUnloadedFromMemory(obj_id self) throws InterruptedException
    {
        outpost_items_sessions.release(self);
        return SCRIPT_CONTINUE;
    }

    public int OnDestroy(obj_id self) throws InterruptedException
    {
        outpost_items_sessions.release(self);
        return SCRIPT_CONTINUE;
    }
}
