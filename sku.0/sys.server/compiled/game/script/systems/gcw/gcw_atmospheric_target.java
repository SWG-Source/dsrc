package script.systems.gcw;

import script.dictionary;
import script.library.atmospheric_base_turret;
import script.library.atmospheric_combat_feedback;
import script.library.atmospheric_flight;
import script.obj_id;

public class gcw_atmospheric_target extends script.base_script
{
    public int atmosphericBaseTurretPulse(obj_id self, dictionary params) throws InterruptedException
    {
        atmospheric_base_turret.pulse(self);
        return SCRIPT_CONTINUE;
    }

    public int OnShipWasHit(obj_id self, obj_id ship, int weaponIndex, boolean missile, int missileType,
        int targetedComponent, boolean autoTurret, float x, float y, float z) throws InterruptedException
    {
        atmospheric_base_turret.applyShipGunHit(self, ship, weaponIndex, missile, autoTurret);
        return SCRIPT_CONTINUE;
    }

    public int OnCreatureDamaged(obj_id self, obj_id attacker, obj_id weapon, int[] damage) throws InterruptedException
    {
        if (damage != null && damage.length > HEALTH)
            atmospheric_base_turret.creditPatrolHit(self, attacker, damage[HEALTH]);
        return SCRIPT_CONTINUE;
    }

    public int OnObjectDamaged(obj_id self, obj_id attacker, obj_id weapon, int damage) throws InterruptedException
    {
        // Vehicle patrols receive tangible damage callbacks instead of creature callbacks.
        if (isMob(self))
        {
            atmospheric_base_turret.creditPatrolHit(self, attacker, damage);
            return SCRIPT_CONTINUE;
        }
        if (!isMob(self) && damage > 0 && atmospheric_flight.isAirborneOccupant(attacker))
            atmospheric_combat_feedback.reportGroundImpact(attacker, atmospheric_flight.getActiveShipForPlayer(attacker),
                self, damage);
        return SCRIPT_CONTINUE;
    }
}
