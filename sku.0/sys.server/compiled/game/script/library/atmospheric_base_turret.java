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
        return getSupportFailure(turret) == null;
    }

    private static String getSupportFailure(obj_id turret) throws InterruptedException
    {
        if (isSpaceScene() || !atmospheric_flight.isEnabled() || !atmospheric_flight.isPvpEnabled())
        {
            return "atmospheric PvP unavailable";
        }
        if (!isIdValid(turret) || !exists(turret) || !isInWorld(turret))
        {
            return "turret not in world";
        }
        if (isInvulnerable(turret))
        {
            return "turret inactive or invulnerable";
        }
        if (!hasScript(turret, "systems.turret.advanced_turret_ai") || !hasScript(turret, hq.SCRIPT_DEFENSE_OBJECT))
        {
            return "missing HQ defense scripts";
        }
        obj_id base = getObjIdObjVar(turret, hq.VAR_DEFENSE_PARENT);
        return isIdValid(base) && exists(base) && isInWorld(base) && hasScript(base, "faction_perk.hq.loader")
            ? null : "HQ parent not in world or missing loader";
    }

    private static boolean diagnosticsEnabled() throws InterruptedException
    {
        return "true".equalsIgnoreCase(getConfigSetting("GameServer", "atmosphericBaseTurretDiagnostics"));
    }

    public static void initialize(obj_id turret) throws InterruptedException
    {
        String failure = getSupportFailure(turret);
        if (diagnosticsEnabled() && hasObjVar(turret, hq.VAR_DEFENSE_PARENT))
        {
            System.out.println("HQ_ANTIAIR setup turret=" + turret + " result=" + failure);
        }
        if (failure == null)
        {
            schedulePulse(turret, rand(0.25f, 1.25f));
        }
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

    private static String getTargetFailure(obj_id turret, obj_id ship) throws InterruptedException
    {
        if (pvpGetType(ship) != PVPTYPE_DECLARED || !hasObjVar(ship, "spaceFaction.overt") ||
            !hasObjVar(ship, "spaceFaction.FactionOverride"))
        {
            return "ship not declared";
        }
        if (isInvulnerable(ship) || hasObjVar(ship, "intInvincible") || hasObjVar(ship, "intNoPlayerDamage") ||
            space_combat.hasDeathFlags(ship))
        {
            return "ship protected or destroyed";
        }
        obj_id pilot = getPilotId(ship);
        if (!isIdValid(pilot) || !exists(pilot) || pvpGetType(pilot) != PVPTYPE_DECLARED)
        {
            return "pilot missing or not declared";
        }
        int baseFaction = pvpGetAlignedFaction(getObjIdObjVar(turret, hq.VAR_DEFENSE_PARENT));
        int pilotFaction = pvpGetAlignedFaction(pilot);
        boolean opposing = (baseFaction == atmospheric_flight.FACTION_IMPERIAL_HASH &&
            pilotFaction == atmospheric_flight.FACTION_REBEL_HASH) ||
            (baseFaction == atmospheric_flight.FACTION_REBEL_HASH &&
            pilotFaction == atmospheric_flight.FACTION_IMPERIAL_HASH);
        if (!opposing || getIntObjVar(ship, "spaceFaction.FactionOverride") != pilotFaction)
        {
            return "faction mismatch (base=" + baseFaction + ", pilot=" + pilotFaction + ")";
        }
        return canSee(turret, ship) ? null : "line of sight blocked";
    }

    public static void pulse(obj_id turret) throws InterruptedException
    {
        utils.removeScriptVar(turret, PULSE_PENDING);
        String failure = getSupportFailure(turret);
        boolean diagnostic = diagnosticsEnabled();
        if (failure != null)
        {
            if (diagnostic)
                System.out.println("HQ_ANTIAIR stopped turret=" + turret + " reason=" + failure);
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
                String rejection = getTargetFailure(turret, ship);
                if (diagnostic)
                    System.out.println("HQ_ANTIAIR candidate turret=" + turret + " ship=" + ship + " distance=" + distance + " result=" + rejection);
                if (distance <= closest && rejection == null)
                {
                    target = ship;
                    closest = distance;
                }
            }
        }
        obj_id groundTarget = advanced_turret.getCurrentTarget(turret);
        if (diagnostic)
            System.out.println("HQ_ANTIAIR scan turret=" + turret + " objects=" + (nearby == null ? 0 : nearby.length) +
                " shipNearby=" + shipNearby + " target=" + target + " groundTarget=" + groundTarget);
        if (isIdValid(target) && !isIdValid(groundTarget))
        {
            float flightTime = Math.max(0.15f, closest / BOLT_SPEED);
            dictionary impact = new dictionary();
            impact.put("turret", turret);
            boolean queued = messageTo(target, "applyAtmosphericBaseTurretHit", impact, flightTime, false);
            if (queued)
            {
                boolean visual = createClientProjectileObjectToObject(getPilotId(target), BOLT_TEMPLATE,
                    turret, "muzzle", target, "", BOLT_SPEED, flightTime + 1.0f, false, 0, 0, 0, 0);
                if (diagnostic)
                    System.out.println("HQ_ANTIAIR fired turret=" + turret + " ship=" + target + " visual=" + visual);
            }
            else if (diagnostic)
                System.out.println("HQ_ANTIAIR hit message not queued turret=" + turret + " ship=" + target);
        }
        // A ship entering range may not generate a player-only trigger event.
        schedulePulse(turret, shipNearby ? REFIRE_SECONDS : IDLE_SCAN_SECONDS);
    }

    public static void applyHit(obj_id ship, obj_id turret) throws InterruptedException
    {
        String failure = getSupportFailure(turret);
        if (failure == null)
        {
            failure = !ship.isAuthoritative() ? "ship not authoritative" :
                !isNearbyShip(turret, ship) ? "ship left range or atmosphere" : getTargetFailure(turret, ship);
        }
        if (diagnosticsEnabled())
            System.out.println("HQ_ANTIAIR impact turret=" + turret + " ship=" + ship + " result=" + failure);
        if (failure == null)
        {
            atmospheric_combat_feedback.applyShipImpact(turret, ship, SHIP_DAMAGE, atmospheric_combat_feedback.TURRET_IMPACT);
        }
    }
}
