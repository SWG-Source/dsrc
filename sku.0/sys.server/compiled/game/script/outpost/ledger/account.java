package script.outpost.ledger;

import script.dictionary;
import script.obj_id;
import script.library.outpost_ledger;

/** Install only on an authoritative account host using the approved bank route. */
public class account extends outpost_ledger
{
    public int outpostLedgerPaid(obj_id self, dictionary parameters) throws InterruptedException
    {
        completeBank(self, parameters, true);
        return SCRIPT_CONTINUE;
    }

    public int outpostLedgerDeclined(obj_id self, dictionary parameters) throws InterruptedException
    {
        completeBank(self, parameters, false);
        return SCRIPT_CONTINUE;
    }
}
