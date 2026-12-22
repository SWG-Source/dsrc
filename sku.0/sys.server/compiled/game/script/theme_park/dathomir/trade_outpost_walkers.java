package script.theme_park.dathomir;

import script.dictionary;
import script.library.ai_lib;
import script.location;
import script.obj_id;
import script.theme_park.dungeon.generic_spawner;

public class trade_outpost_walkers extends script.base_script
{
    public int OnAttach(obj_id self) throws InterruptedException
    {
        setInvulnerable(self, true);
        // The spawner applies the row's slot after attaching this script.
        messageTo(self, "joinWalk", null, 1, false);
        return SCRIPT_CONTINUE;
    }

    public int joinWalk(obj_id self, dictionary params) throws InterruptedException
    {
        int slot = getIntObjVar(self, "tradeOutpostSlot");
        setMovementWalk(self);
        if (slot == 0)
        {
            // Pass the low wall from the gate, turn clear of the mission
            // terminal, then return across the open side of the approach.
            location[] path = {
                new location(570.0f, 6.0f, 3069.5f, "dathomir"),
                new location(576.0f, 6.0f, 3068.5f, "dathomir"),
                new location(579.0f, 6.0f, 3065.0f, "dathomir"),
                new location(579.0f, 6.0f, 3060.0f, "dathomir"),
                new location(582.0f, 6.0f, 3060.0f, "dathomir"),
                new location(582.0f, 6.0f, 3072.0f, "dathomir"),
                new location(576.0f, 6.0f, 3078.0f, "dathomir"),
                new location(556.0f, 6.0f, 3078.0f, "dathomir"),
                new location(556.0f, 6.0f, 3070.0f, "dathomir")
            };
            ai_lib.setPatrolPath(self, path);
        }
        else
        {
            // The five consecutive slots belong to the same outpost spawner.
            obj_id parent = getObjIdObjVar(self, "mom");
            int first = getIntObjVar(self, "spawn_number") - slot;
            obj_id leader = getObjIdObjVar(parent, generic_spawner.SPAWNED + first);
            if (isIdValid(leader) && leader.isLoaded())
            {
                ai_lib.followInFormation(self, leader, ai_lib.FORMATION_COLUMN, slot);
            }
        }
        return SCRIPT_CONTINUE;
    }
}
