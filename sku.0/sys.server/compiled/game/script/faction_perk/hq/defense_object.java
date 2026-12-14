package script.faction_perk.hq;

import script.dictionary;
import script.library.atmospheric_base_turret;
import script.library.hq;
import script.library.utils;
import script.obj_id;

public class defense_object extends script.base_script
{
    public defense_object()
    {
    }
    public int OnInitialize(obj_id self) throws InterruptedException
    {
        if (hasScript(self, "systems.turret.advanced_turret_ai"))
        {
            // Restore the scan independently of the ground turret trigger setup.
            messageTo(self, "initializeAtmosphericBaseTurret", null, 2.0f, false);
        }
        return SCRIPT_CONTINUE;
    }
    public int OnShipWasHit(obj_id self, obj_id attackingShip, int weaponIndex, boolean isMissile, int missileType, int targetedComponent, boolean fromPlayerAutoTurret, float hitLocationX_o, float hitLocationY_o, float hitLocationZ_o) throws InterruptedException
    {
        atmospheric_base_turret.applyShipGunHit(self, attackingShip, weaponIndex, isMissile, fromPlayerAutoTurret);
        return SCRIPT_CONTINUE;
    }
    public int OnDestroy(obj_id self) throws InterruptedException
    {
        obj_id parent = getObjIdObjVar(self, hq.VAR_DEFENSE_PARENT);
        if (isIdValid(parent))
        {
            dictionary d = new dictionary();
            d.put("sender", self);
            messageTo(parent, "handleRemoveDefense", d, 1, true);
        }
        if (utils.hasScriptVar(self, "hq.defense.remover"))
        {
            obj_id player = utils.getObjIdScriptVar(self, "hq.defense.remover");
            if (isIdValid(player))
            {
                utils.sendDelayedSystemMessage(player, "HQ defense removal complete.", 2.0f);
            }
        }
        return SCRIPT_CONTINUE;
    }
}
