package script.outpost.ledger;

import script.dictionary;
import script.menu_info;
import script.obj_id;
import script.library.outpost_ledger_journal;
import script.library.sui;

/** Self-only and carried-item decisions. This listener never claims ordinary
 * container access, native ability ticks, gate admissions or recipe commits. */
public final class journal extends outpost_ledger_journal
{
    public int OnObjectMenuRequest(obj_id self, obj_id player, menu_info menu) throws InterruptedException
    {
        if (isPlayer(self) && !self.equals(player)) return SCRIPT_CONTINUE;
        try { listJournal(self, player, menu); }
        catch (RuntimeException unavailable) { /* Never publish another actor's record. */ }
        return SCRIPT_CONTINUE;
    }

    public int OnObjectMenuSelect(obj_id self, obj_id player, int item) throws InterruptedException
    {
        if (!slot(item) || !installed(self, item) || isPlayer(self) && !self.equals(player)) return SCRIPT_CONTINUE;
        try { reviewAction(self, player, item); }
        catch (RuntimeException changed) { retry(player); }
        return SCRIPT_CONTINUE;
    }

    public int outpostLedgerDecision(obj_id self, dictionary data) throws InterruptedException
    {
        try { decideAction(self, data); }
        catch (RuntimeException changed) { if (data != null) retry(sui.getPlayerId(data)); }
        return SCRIPT_CONTINUE;
    }

    public int outpostPassChoice(obj_id self, dictionary data) throws InterruptedException
    {
        try { passChoice(self, data); }
        catch (RuntimeException changed) { if (data != null) retry(sui.getPlayerId(data)); }
        return SCRIPT_CONTINUE;
    }

    private static void retry(obj_id player)
    {
        if (isIdValid(player) && isPlayer(player))
            sendSystemMessage(player, "Review the original item, permissions and inventory space. Reopen the menu for the current record.", null);
    }

    public int OnAboutToBeTransferred(obj_id self, obj_id destination, obj_id transferer) throws InterruptedException
    {
        try { return robeMove(self, destination, transferer) ? SCRIPT_CONTINUE : SCRIPT_OVERRIDE; }
        catch (RuntimeException unavailable) { return SCRIPT_OVERRIDE; }
    }

    public int OnInitialize(obj_id self) throws InterruptedException
    {
        return outpostRobeDue(self, null);
    }

    public int OnAttach(obj_id self) throws InterruptedException
    {
        return outpostRobeDue(self, null);
    }

    public int outpostRobeDue(obj_id self, dictionary data) throws InterruptedException
    {
        try { robeDue(self, data); }
        catch (RuntimeException unavailable)
        {
            // Preserve the original loan for an authoritative return.
            // Lack of evidence can never grant permission to wear the item.
        }
        return SCRIPT_CONTINUE;
    }
}
