package script.fishing;

import script.dictionary;
import script.library.fishing_leaderboard;
import script.library.fishing_records;
import script.library.fishing;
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

    // A transferred character cannot carry the old galaxy's current titles or sequence numbers.
    private void checkGalaxy(obj_id self) throws InterruptedException
    {
        String galaxy = "fishing.titleGalaxy";
        if (hasObjVar(self, galaxy) && !getClusterName().equals(getStringObjVar(self, galaxy)))
        {
            for (String pair : dataTableGetStringColumn(fishing.ELUSIVE_FISH_TABLE, "fish"))
            {
                String slot = "fish_record_current_holder_" + pair;
                if (getCollectionSlotValue(self, slot) > 0)
                {
                    modifyCollectionSlotValue(self, slot, -1);
                }
            }
            removeObjVar(self, "fishing.titleVersion");
        }
        if (!getClusterName().equals(getStringObjVar(self, galaxy)))
        {
            setObjVar(self, galaxy, getClusterName());
        }
    }

    public int OnLogin(obj_id self) throws InterruptedException
    {
        checkGalaxy(self);
        return SCRIPT_CONTINUE;
    }

    // Guaranteed messages can wait for an offline player. Ignore a stale transfer.
    public int handleFishingTitle(obj_id self, dictionary params) throws InterruptedException
    {
        String pair = params.getString("pair");
        checkGalaxy(self);
        String version = "fishing.titleVersion." + pair;
        int sequence = params.getInt("sequence");
        if (getClusterName().equals(params.getString("galaxy")) && sequence > getIntObjVar(self, version))
        {
            String slot = "fish_record_current_holder_" + pair;
            // The holder slot is a bit. A repeated grant or withdrawal is harmless.
            if (modifyCollectionSlotValue(self, slot, params.getBoolean("grant") ? 1 : -1))
            {
                setObjVar(self, version, sequence);
            }
        }
        return SCRIPT_CONTINUE;
    }

    public int handleFishingLeaderboard(obj_id self, dictionary params) throws InterruptedException
    {
        fishing_leaderboard.showView(self, params);
        return SCRIPT_CONTINUE;
    }

    public int handleFishingLeaderboardWin(obj_id self, dictionary params) throws InterruptedException
    {
        fishing_leaderboard.creditFirstPlace(self, params);
        return SCRIPT_CONTINUE;
    }

    public int handleElusiveList(obj_id self, dictionary params) throws InterruptedException
    {
        fishing.showElusiveFishLeaderboard(self, params);
        return SCRIPT_CONTINUE;
    }

    public int handleElusiveCredit(obj_id self, dictionary params) throws InterruptedException
    {
        fishing.creditElusive(self, params.getString("pair"), params.getObjId("fish"));
        return SCRIPT_CONTINUE;
    }

    public int handleFishingComm(obj_id self, dictionary params) throws InterruptedException
    {
        fishing_records.sendComm(self, params.getString("speaker"));
        return SCRIPT_CONTINUE;
    }
}
