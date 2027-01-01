package script.outpost.ledger;

import script.dictionary;
import script.menu_info;
import script.obj_id;
import script.library.outpost_ledger_counter;
import script.library.sui;

/** Dedicated host only. Provision its contents and pins before attaching. */
public final class counter extends outpost_ledger_counter
{
    public int OnAttach(obj_id self) throws InterruptedException
    {
        try
        {
            provision(self);
            return SCRIPT_CONTINUE;
        }
        catch (RuntimeException unavailable)
        {
            return SCRIPT_OVERRIDE;
        }
    }

    public int OnObjectMenuRequest(obj_id self, obj_id player, menu_info menu) throws InterruptedException
    {
        try
        {
            listActions(self, player, menu);
        }
        catch (RuntimeException unavailable)
        {
            // An unapproved, stale or inaccessible counter offers no action.
        }
        return SCRIPT_CONTINUE;
    }

    public int OnObjectMenuSelect(obj_id self, obj_id player, int item) throws InterruptedException
    {
        if (item != ACTION && item != RETIRE) return SCRIPT_CONTINUE;
        try
        {
            reviewAction(self, player, item);
        }
        catch (RuntimeException failure)
        {
            unavailable(player);
        }
        return SCRIPT_CONTINUE;
    }

    public int outpostLedgerDecision(obj_id self, dictionary params) throws InterruptedException
    {
        try
        {
            decideAction(self, params);
        }
        catch (RuntimeException failure)
        {
            if (params != null) unavailable(sui.getPlayerId(params));
        }
        return SCRIPT_CONTINUE;
    }

    public int outpostLedgerPayment(obj_id self, dictionary params) throws InterruptedException
    {
        try
        {
            paymentAction(self, params);
        }
        catch (RuntimeException failure)
        {
            if (params != null) unavailable(sui.getPlayerId(params));
        }
        return SCRIPT_CONTINUE;
    }

    public int OnAboutToOpenContainer(obj_id self, obj_id player) throws InterruptedException
    {
        return SCRIPT_OVERRIDE;
    }

    public int OnAboutToBeTransferred(obj_id self, obj_id destination, obj_id transferer) throws InterruptedException
    {
        try
        {
            return portable(self) ? SCRIPT_CONTINUE : SCRIPT_OVERRIDE;
        }
        catch (RuntimeException failure)
        {
            return SCRIPT_OVERRIDE;
        }
    }

    public int OnAboutToReceiveItem(obj_id self, obj_id source, obj_id transferer, obj_id item) throws InterruptedException
    {
        try
        {
            return permitMove(self, item, source, self, transferer) ? SCRIPT_CONTINUE : SCRIPT_OVERRIDE;
        }
        catch (RuntimeException failure)
        {
            return SCRIPT_OVERRIDE;
        }
    }

    public int OnAboutToLoseItem(obj_id self, obj_id destination, obj_id transferer, obj_id item) throws InterruptedException
    {
        try
        {
            return permitMove(self, item, self, destination, transferer) ? SCRIPT_CONTINUE : SCRIPT_OVERRIDE;
        }
        catch (RuntimeException failure)
        {
            return SCRIPT_OVERRIDE;
        }
    }
}
