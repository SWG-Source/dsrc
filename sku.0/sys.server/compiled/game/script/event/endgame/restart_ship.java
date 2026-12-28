package script.event.endgame;

import script.dictionary;
import script.library.holiday;
import script.library.space_combat;
import script.library.space_create;
import script.library.utils;
import script.location;
import script.obj_id;
import script.transform;

public class restart_ship extends script.base_script
{
    private static final String SHIP = "endgame.restartShip";

    public int OnInitialize(obj_id self) throws InterruptedException
    {
        if (!hasMessageTo(self, "updateShip"))
        {
            messageTo(self, "updateShip", null, 1, false);
        }
        return SCRIPT_CONTINUE;
    }

    public int updateShip(obj_id self, dictionary params) throws InterruptedException
    {
        if (!holiday.isEndgameActive())
        {
            return removeShip(self);
        }
        if (!holiday.isEndgameRestartStage())
        {
            removeShip(self);
        }
        else if (!utils.hasScriptVar(self, SHIP))
        {
            // Ground markers carry world altitude separately from terrain height.
            String key = getStringObjVar(self, "shipKey");
            int altitude = getIntObjVar(self, "shipAltitude");
            if (key == null || !key.startsWith("eow_") || altitude <= 0)
            {
                return SCRIPT_CONTINUE;
            }
            location here = getLocation(self);
            transform pose = getTransform_o2w(self).setPosition_p(here.x, altitude, here.z);
            obj_id ship = space_create.createShip(key, pose);
            if (isIdValid(ship))
            {
                // Keep the ID through combat loss. Only a new deployment restores the ship.
                utils.setScriptVar(self, SHIP, ship);
                // The GR-75 keeps its closing key, which lacks the normal difficulty suffix.
                if ("eow_rebel_transport".equals(key))
                {
                    setShipDifficulty(ship, "tier3");
                }
                // The event chassis has its own arcs but uses the ordinary turret definition.
                // Ships with inline weapons already have them from shiptype.
                if (hasObjVar(ship, "endgameTurrets"))
                {
                    space_combat.setupCapitalShipFromTurretDefinition(ship, getStringObjVar(ship, "endgameTurrets"));
                }
            }
        }
        messageTo(self, "updateShip", null, 5, false);
        return SCRIPT_CONTINUE;
    }

    public int OnUnloadedFromMemory(obj_id self) throws InterruptedException
    {
        return removeShip(self);
    }

    public int OnDestroy(obj_id self) throws InterruptedException
    {
        return removeShip(self);
    }

    private int removeShip(obj_id self) throws InterruptedException
    {
        obj_id ship = utils.getObjIdScriptVar(self, SHIP);
        if (isIdValid(ship) && exists(ship))
        {
            destroyObject(ship);
        }
        utils.removeScriptVar(self, SHIP);
        return SCRIPT_CONTINUE;
    }
}
