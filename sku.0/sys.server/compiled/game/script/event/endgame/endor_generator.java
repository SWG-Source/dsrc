package script.event.endgame;

import script.dictionary;
import script.library.atmospheric_combat_feedback;
import script.library.atmospheric_flight;
import script.library.factions;
import script.library.space_transition;
import script.library.space_utils;
import script.library.utils;
import script.modifiable_int;
import script.obj_id;

public class endor_generator extends script.base_script
{
    private static final String SHIP_HIT = "endgame.generatorShipHit";

    private boolean active(obj_id generator)
    {
        int replay = endor_shield.currentReplay();
        return replay >= 0 && hasObjVar(generator, endor_shield.CONTROLLER) &&
                getIntObjVar(generator, endor_shield.REPLAY) == replay;
    }

    // Called synchronously by TangibleObject before changing HP, including ground splash damage.
    public int checkEndorDamage(obj_id self, obj_id generator, obj_id source, modifiable_int allowed) throws InterruptedException
    {
        if (active(generator))
        {
            boolean eligible = isIdValid(source)
                    ? isPlayer(source) && factions.isRebel(source) && !isIdValid(space_transition.getContainingShip(source))
                    : utils.hasScriptVar(generator, SHIP_HIT);
            allowed.set(eligible ? 1 : 0);
        }
        return SCRIPT_CONTINUE;
    }

    public int OnShipWasHit(obj_id self, obj_id ship, int weaponIndex, boolean missile, int missileType,
            int component, boolean autoTurret, float x, float y, float z) throws InterruptedException
    {
        if (!active(self) || !self.isAuthoritative() || !isIdValid(ship) || !exists(ship) ||
            !atmospheric_flight.isAtmosphericShip(ship) || !space_utils.isPlayerControlledShip(ship) ||
            shipGetSpaceFaction(ship) != atmospheric_flight.FACTION_REBEL_HASH || autoTurret)
        {
            return SCRIPT_CONTINUE;
        }
        obj_id pilot = getPilotId(ship);
        if (!isIdValid(pilot) || !isPlayer(pilot))
        {
            return SCRIPT_CONTINUE;
        }
        int damage;
        obj_id shooter = pilot;
        if (missile)
        {
            // Dedicated ground missiles supply blast distance, launch damage and armor effectiveness.
            if ((missileType != 12 && missileType != 13) || component != ship_chassis_slot_type.SCST_num_types)
            {
                return SCRIPT_CONTINUE;
            }
            damage = atmospheric_flight.getGroundMissileImpactDamage(x, y, z);
        }
        else
        {
            shooter = atmospheric_flight.getAirToGroundShooter(ship, weaponIndex, autoTurret);
            int slot = ship_chassis_slot_type.SCST_weapon_0 + weaponIndex;
            if (!isIdValid(shooter) || !isPlayer(shooter) || !isShipSlotInstalled(ship, slot) ||
                isShipComponentDisabled(ship, slot))
            {
                return SCRIPT_CONTINUE;
            }
            int weapon = getShipComponentCrc(ship, slot);
            if (getShipComponentDescriptorWeaponIsMissile(weapon) || getShipComponentDescriptorWeaponIsCountermeasure(weapon))
            {
                return SCRIPT_CONTINUE;
            }
            damage = atmospheric_flight.getShipGunDamageAgainstGroundObject(ship, slot);
        }
        int before = getHitpoints(self);
        if (damage > 0 && before > 0)
        {
            // setHitpoints applies synchronous damage without a source ID. Admit only this validated call.
            utils.setScriptVar(self, SHIP_HIT, true);
            try
            {
                setHitpoints(self, Math.max(0, before - damage));
            }
            finally
            {
                utils.removeScriptVar(self, SHIP_HIT);
            }
            int dealt = before - getHitpoints(self);
            if (dealt > 0)
            {
                atmospheric_combat_feedback.reportGroundImpact(shooter, ship, self, dealt);
            }
        }
        return SCRIPT_CONTINUE;
    }

    // Unloading and destruction for cleanup never enter the combat-disabled callback.
    public int OnObjectDisabled(obj_id self, obj_id killer) throws InterruptedException
    {
        if (active(self) && getHitpoints(self) == 0)
        {
            dictionary params = new dictionary();
            params.put("generator", self);
            messageTo(getObjIdObjVar(self, endor_shield.CONTROLLER), "generatorDisabled", params, 0, false);
        }
        return SCRIPT_CONTINUE;
    }
}
