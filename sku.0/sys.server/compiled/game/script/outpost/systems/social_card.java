package script.outpost.systems;

import script.dictionary;
import script.menu_info;
import script.obj_id;
import script.library.outpost_social_cards;
import script.library.sui;

/** Attach to the author, after installing the M244 selection and pin. */
public final class social_card extends outpost_social_cards
{
    private static void unavailable(obj_id player)
    {
        if (isIdValid(player))
            tell(player, "This introduction is unavailable. Stay nearby, use plain text and reopen the menu.");
    }

    public int OnObjectMenuRequest(obj_id self, obj_id player, menu_info menu) throws InterruptedException
    {
        try { cardMenu(self, player, menu); }
        catch (IllegalArgumentException | IllegalStateException | ArithmeticException unavailable) { /* hidden */ }
        return SCRIPT_CONTINUE;
    }

    public int OnObjectMenuSelect(obj_id self, obj_id player, int item) throws InterruptedException
    {
        if (item == CARD)
            try { viewCard(self, player); }
            catch (IllegalArgumentException | IllegalStateException | ArithmeticException denied) { unavailable(player); }
        return SCRIPT_CONTINUE;
    }

    public int outpostOpenCard(obj_id self, dictionary data) throws InterruptedException
    {
        try { editCard(self, data); }
        catch (IllegalArgumentException | IllegalStateException | ArithmeticException denied) { unavailable(self); }
        return SCRIPT_CONTINUE;
    }

    public int outpostCardAnswer(obj_id self, dictionary data) throws InterruptedException
    {
        try { cardResponse(self, data); }
        catch (IllegalArgumentException | IllegalStateException | ArithmeticException denied)
        {
            if (data != null && data.isObjId("player")) unavailable(sui.getPlayerId(data));
        }
        return SCRIPT_CONTINUE;
    }

    private static int refresh(obj_id self, dictionary wake, boolean end) throws InterruptedException
    {
        try { expireCard(self, wake, end); }
        catch (IllegalArgumentException | IllegalStateException | ArithmeticException unavailable) { closeViews(self, CARD); }
        return SCRIPT_CONTINUE;
    }

    public int outpostCardSweep(obj_id self, dictionary data) throws InterruptedException
    {
        return refresh(self, data, false);
    }

    public int OnInitialize(obj_id self) throws InterruptedException { return refresh(self, null, false); }
    public int OnLogin(obj_id self) throws InterruptedException { return refresh(self, null, false); }
    public int OnLogout(obj_id self) throws InterruptedException { return refresh(self, null, true); }
    public int OnDetach(obj_id self) throws InterruptedException { return refresh(self, null, true); }
}
