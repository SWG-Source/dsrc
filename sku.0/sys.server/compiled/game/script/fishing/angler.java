package script.fishing;

import script.dictionary;
import script.library.fishing_records;
import script.obj_id;

public class angler extends script.base_script
{
    public int retryFishingRecord(obj_id self, dictionary params) throws InterruptedException
    {
        if (getClusterName().equals(params.getString("galaxy")))
        {
            fishing_records.sendRecord(self, params);
        }
        return SCRIPT_CONTINUE;
    }

    public int handleFishingRecords(obj_id self, dictionary params) throws InterruptedException
    {
        fishing_records.show(self, params, params.getString("pair"), null);
        return SCRIPT_CONTINUE;
    }
}
