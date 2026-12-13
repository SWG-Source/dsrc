package script.library;

import script.dictionary;
import script.obj_id;

public class atmospheric_base_turret extends script.base_script
{
    private static final float RANGE = atmospheric_flight.GROUND_TO_AIR_RANGE;
    private static final String PULSE_PENDING = "atmosphericBaseTurret.pulsePending";
    private static final float REFIRE_SECONDS = 3.0f;
    private static final float IDLE_SCAN_SECONDS = 6.0f;
    private static final float BOLT_SPEED = 400.0f;
    private static final float SHIP_DAMAGE = 250.0f;
    private static final String BOLT_TEMPLATE = "object/weapon/ranged/turret/shared_turret_energy.iff";

    public static boolean supportsAntiAir(obj_id turret) throws InterruptedException
    {
        if (isSpaceScene() || !atmospheric_flight.isEnabled() || !atmospheric_flight.isPvpEnabled() ||
            !isIdValid(turret) || !exists(turret) || !isInWorld(turret) || isInvulnerable(turret) ||
            !hasScript(turret, "systems.turret.advanced_turret_ai") || !hasScript(turret, hq.SCRIPT_DEFENSE_OBJECT))
        {
            return false;
        }
        obj_id base = getObjIdObjVar(turret, hq.VAR_DEFENSE_PARENT);
        return isIdValid(base) && exists(base) && isInWorld(base) && hasScript(base, "faction_perk.hq.loader");
    }

    public static void schedulePulse(obj_id turret, float delay) throws InterruptedException
    {
        if (!utils.hasScriptVar(turret, PULSE_PENDING) &&
            messageTo(turret, "atmosphericBaseTurretPulse", null, delay, false))
        {
            utils.setScriptVar(turret, PULSE_PENDING, true);
        }
    }

    private static boolean isNearbyShip(obj_id turret, obj_id ship) throws InterruptedException
    {
        if (!isIdValid(ship) || !exists(ship) || !isInWorld(ship) || !atmospheric_flight.isAtmosphericShip(ship) ||
            !space_utils.isPlayerControlledShip(ship))
        {
            return false;
        }
        float distance = getDistance(turret, ship);
        return distance >= 0.0f && distance <= RANGE;
    }

    private static boolean isEligibleShip(obj_id turret, obj_id ship) throws InterruptedException
    {
        if (pvpGetType(ship) != PVPTYPE_DECLARED || isInvulnerable(ship) ||
            hasObjVar(ship, "intInvincible") || hasObjVar(ship, "intNoPlayerDamage") || space_combat.hasDeathFlags(ship) ||
            !hasObjVar(ship, "spaceFaction.overt") || !hasObjVar(ship, "spaceFaction.FactionOverride"))
        {
            return false;
        }
        obj_id pilot = getPilotId(ship);
        if (!isIdValid(pilot) || !exists(pilot) || pvpGetType(pilot) != PVPTYPE_DECLARED)
        {
            return false;
        }
        int baseFaction = pvpGetAlignedFaction(getObjIdObjVar(turret, hq.VAR_DEFENSE_PARENT));
        int pilotFaction = pvpGetAlignedFaction(pilot);
        boolean opposing = (baseFaction == atmospheric_flight.FACTION_IMPERIAL_HASH &&
            pilotFaction == atmospheric_flight.FACTION_REBEL_HASH) ||
            (baseFaction == atmospheric_flight.FACTION_REBEL_HASH &&
            pilotFaction == atmospheric_flight.FACTION_IMPERIAL_HASH);
        return opposing && getIntObjVar(ship, "spaceFaction.FactionOverride") == pilotFaction && canSee(turret, ship);
    }

    public static void pulse(obj_id turret) throws InterruptedException
    {
        utils.removeScriptVar(turret, PULSE_PENDING);
        if (!supportsAntiAir(turret))
        {
            return;
        }
        obj_id[] nearby = getObjectsInRange(turret, RANGE);
        boolean shipNearby = false;
        obj_id target = null;
        float closest = RANGE;
        if (nearby != null)
        {
            for (obj_id ship : nearby)
            {
                if (!isNearbyShip(turret, ship))
                {
                    continue;
                }
                shipNearby = true;
                float distance = getDistance(turret, ship);
                if (distance <= closest && isEligibleShip(turret, ship))
                {
                    target = ship;
                    closest = distance;
                }
            }
        }
        if (isIdValid(target) && !isIdValid(advanced_turret.getCurrentTarget(turret)))
        {
            float flightTime = Math.max(0.15f, closest / BOLT_SPEED);
            dictionary impact = new dictionary();
            impact.put("turret", turret);
            if (messageTo(target, "applyAtmosphericBaseTurretHit", impact, flightTime, false))
            {
                createClientProjectileObjectToObject(getPilotId(target), BOLT_TEMPLATE,
                    turret, "muzzle", target, "", BOLT_SPEED, flightTime + 1.0f, false, 0, 0, 0, 0);
            }
        }
        // A ship entering range may not generate a player-only trigger event.
        schedulePulse(turret, shipNearby ? REFIRE_SECONDS : IDLE_SCAN_SECONDS);
    }

    public static void applyHit(obj_id ship, obj_id turret) throws InterruptedException
    {
        if (ship.isAuthoritative() && supportsAntiAir(turret) && isNearbyShip(turret, ship) && isEligibleShip(turret, ship))
        {
            space_pilot_command.doNormalDamage(turret, ship, SHIP_DAMAGE);
        }
    }
}
