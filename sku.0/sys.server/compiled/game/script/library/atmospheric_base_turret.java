package script.library;

import script.dictionary;
import script.location;
import script.obj_id;

public class atmospheric_base_turret extends script.base_script
{
    public static final int CONDITION_ATMOSPHERIC_HQ_TURRET = 0x40000000;
    private static final float RANGE = atmospheric_flight.GROUND_TO_AIR_RANGE;
    private static final String PULSE_PENDING = "atmosphericBaseTurret.pulsePending";
    private static final float REFIRE_SECONDS = 3.0f;
    private static final float IDLE_SCAN_SECONDS = 6.0f;
    private static final float BOLT_SPEED = 250.0f;
    private static final float MUZZLE_HEIGHT = 3.0f;
    private static final float SHIP_DAMAGE = 250.0f;
    private static final String MUZZLE_FLASH = "clienteffect/combat_rocket_1_muz_flash.cef";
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
        if (isInvulnerable(turret) || getHitpoints(turret) <= 0)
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
        refreshTargetCondition(turret, failure == null);
        if (failure == null)
        {
            schedulePulse(turret, rand(0.25f, 1.25f));
        }
    }

    private static void refreshTargetCondition(obj_id turret, boolean targetable) throws InterruptedException
    {
        if (targetable)
        {
            setCondition(turret, CONDITION_ATMOSPHERIC_HQ_TURRET);
        }
        else
        {
            clearCondition(turret, CONDITION_ATMOSPHERIC_HQ_TURRET);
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
        refreshTargetCondition(turret, failure == null);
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
                // The barrel's muzzle may be on a client-only child of the installation.
                location origin = getLocation(turret);
                origin.y += MUZZLE_HEIGHT;
                playClientEffectLoc(turret, MUZZLE_FLASH, origin, MUZZLE_HEIGHT);
                boolean visual = createClientProjectileLocationToObject(getPilotId(target), BOLT_TEMPLATE,
                    origin, target, "", BOLT_SPEED, flightTime + 1.0f, true, 255, 80, 40, 255);
                if (diagnostic)
                    System.out.println("HQ_ANTIAIR fired turret=" + turret + " ship=" + target + " visual=" + visual);
            }
            else if (diagnostic)
                System.out.println("HQ_ANTIAIR hit message not queued turret=" + turret + " ship=" + target);
        }
        // A ship entering range may not generate a player-only trigger event.
        schedulePulse(turret, shipNearby ? REFIRE_SECONDS : IDLE_SCAN_SECONDS);
    }

    public static void applyShipGunHit(obj_id turret, obj_id ship, int weaponIndex, boolean missile, boolean autoTurret) throws InterruptedException
    {
        if (missile || !turret.isAuthoritative() || !supportsAntiAir(turret) ||
            !isNearbyShip(turret, ship) || getTargetFailure(turret, ship) != null)
        {
            return;
        }
        obj_id shooter = atmospheric_flight.getAirToGroundShooter(ship, weaponIndex, autoTurret);
        if (!isIdValid(shooter) || !exists(shooter) || pvpGetType(shooter) != PVPTYPE_DECLARED ||
            pvpGetAlignedFaction(shooter) != getIntObjVar(ship, "spaceFaction.FactionOverride") ||
            !advanced_turret.validateAttacker(turret, shooter))
        {
            return;
        }
        int slot = ship_chassis_slot_type.SCST_weapon_0 + weaponIndex;
        if (!isShipSlotInstalled(ship, slot) || isShipComponentDisabled(ship, slot) ||
            !atmospheric_flight.checkShipToGroundSpeed(ship, shooter))
        {
            return;
        }
        int damage = atmospheric_flight.getShipGunDamageAgainstGroundObject(ship, slot);
        int before = getHitpoints(turret);
        if (damage <= 0 || before <= 0 || !setHitpoints(turret, Math.max(0, before - damage)))
        {
            return;
        }
        int after = Math.max(0, getHitpoints(turret));
        if (after < before)
        {
            atmospheric_combat_feedback.reportGroundImpact(shooter, ship, turret, before - after);
        }
        if (after == 0)
        {
            refreshTargetCondition(turret, false);
            advanced_turret.explodeTurret(turret, shooter);
        }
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
