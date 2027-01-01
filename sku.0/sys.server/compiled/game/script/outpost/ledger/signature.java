package script.outpost.ledger;

import script.obj_id;
import script.library.outpost_ledger_goods;
import script.library.utils;

/** Optional examine detail on a signed and individually pinned gallery print. */
public final class signature extends script.base_script
{
    public int OnGetAttributes(obj_id self, obj_id player, String[] names, String[] values) throws InterruptedException
    {
        if (names == null || values == null || !hasObjVar(self, "outpost.print.serial")) return SCRIPT_CONTINUE;
        try
        {
            int line = utils.getValidAttributeIndex(names);
            if (line < 0 || line >= names.length || line >= values.length) return SCRIPT_CONTINUE;
            String[] stamp = getStringArrayObjVar(self, "outpost.print.serial");
            if (stamp == null || stamp.length != 8) return SCRIPT_CONTINUE;
            String text = outpost_ledger_goods.printSignature(stamp[1], self);
            if (text != null)
            {
                names[line] = "type";
                values[line] = text;
            }
        }
        catch (RuntimeException unavailable)
        {
            // Preserve ordinary item attributes if the entry or the print pin is unavailable.
        }
        return SCRIPT_CONTINUE;
    }
}
