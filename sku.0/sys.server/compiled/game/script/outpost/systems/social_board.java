package script.outpost.systems;

import script.dictionary;
import script.menu_info;
import script.obj_id;
import script.library.outpost_social_screen;
import script.library.sui;

/** Attach to one dedicated, signed physical board. Never intercept the usual ITEM_USE action. */
public final class social_board extends outpost_social_screen
{
    private static void unavailable(obj_id player)
    {
        if (isIdValid(player)) tell(player, "That action is unavailable. Check the current board and your eligibility.");
    }

    private static void refresh(obj_id host, String wake) throws InterruptedException
    {
        try { maintain(host, wake); }
        catch (IllegalArgumentException | IllegalStateException | ArithmeticException unavailable) { dismissAll(host); }
    }

    // Direct server controller call. Only this method acknowledges an enrolled
    // action with 178, since a script dispatch failure can default to continue.
    public int outpostFactoryGate(obj_id self, String op, obj_id plan, obj_id related, int count)
        throws InterruptedException
    {
        try { return factoryGate(self, op, plan, related, count) ? 178 : SCRIPT_OVERRIDE; }
        catch (IllegalArgumentException | IllegalStateException | ArithmeticException unavailable)
        {
            return SCRIPT_OVERRIDE;
        }
    }

    public int OnAttach(obj_id self) throws InterruptedException
    {
        refresh(self, null);
        return SCRIPT_CONTINUE;
    }

    public int OnInitialize(obj_id self) throws InterruptedException
    {
        refresh(self, null);
        return SCRIPT_CONTINUE;
    }

    public int OnDetach(obj_id self) throws InterruptedException
    {
        try { tearDown(self); }
        catch (IllegalArgumentException | IllegalStateException | ArithmeticException unavailable) { dismissAll(self); }
        return SCRIPT_CONTINUE;
    }

    public int OnObjectMenuRequest(obj_id self, obj_id player, menu_info menu) throws InterruptedException
    {
        try { offer(self, player, menu); }
        catch (IllegalArgumentException | IllegalStateException | ArithmeticException unavailable) { /* no action */ }
        return SCRIPT_CONTINUE;
    }

    public int OnObjectMenuSelect(obj_id self, obj_id player, int item) throws InterruptedException
    {
        if (item == SLOT)
            try { choose(self, player); }
            catch (IllegalArgumentException | IllegalStateException | ArithmeticException denied) { unavailable(player); }
        return SCRIPT_CONTINUE;
    }

    public int outpostSocialSelection(obj_id self, dictionary params) throws InterruptedException
    {
        try { respond(self, params); }
        catch (IllegalArgumentException | IllegalStateException | ArithmeticException denied)
        {
            if (params != null && params.isObjId("player")) unavailable(sui.getPlayerId(params));
        }
        return SCRIPT_CONTINUE;
    }

    public int outpostScheduleDismissed(obj_id self, dictionary params) throws InterruptedException
    {
        try { closedSchedule(self, params); }
        catch (IllegalArgumentException | IllegalStateException | ArithmeticException unavailable) { /* stale view */ }
        return SCRIPT_CONTINUE;
    }

    public int outpostSocialExpiry(obj_id self, dictionary params) throws InterruptedException
    {
        if (params != null && params.getString("stamp") != null) refresh(self, params.getString("stamp"));
        return SCRIPT_CONTINUE;
    }

    /** A lifecycle event can request a re-read. No event parameter can grant access. */
    public int outpostSocialRefresh(obj_id self, dictionary ignored) throws InterruptedException
    {
        refresh(self, null);
        return SCRIPT_CONTINUE;
    }

    public int outpostMeasure(obj_id self, dictionary params) throws InterruptedException
    {
        try { measure(self, params); }
        catch (IllegalArgumentException | IllegalStateException | ArithmeticException denied)
        {
            if (params != null && params.isObjId("player")) unavailable(params.getObjId("player"));
        }
        return SCRIPT_CONTINUE;
    }

    public int OnTriggerVolumeExited(obj_id self, String name, obj_id actor) throws InterruptedException
    {
        try { left(self, name, actor); }
        catch (IllegalArgumentException | IllegalStateException | ArithmeticException unavailable) { dismissAll(self); }
        return SCRIPT_CONTINUE;
    }
}
