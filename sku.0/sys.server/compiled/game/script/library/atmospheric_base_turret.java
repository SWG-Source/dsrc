package script.library;

import script.combat_engine.hit_result;
import script.dictionary;
import script.location;
import script.obj_id;

public class atmospheric_base_turret extends script.base_script
{
    public static final int CONDITION_ATMOSPHERIC_HQ_TURRET = 0x40000000;
    private static final float RANGE = atmospheric_flight.GROUND_TO_AIR_RANGE;
    private static final String INVASION_SESSION = "atmosphericBaseTurret.invasionSession";
    private static final String PULSE_PENDING = "atmosphericBaseTurret.pulsePending";
    private static final float REFIRE_SECONDS = 3.0f;
    private static final float IDLE_SCAN_SECONDS = 6.0f;
    private static final float BOLT_SPEED = 250.0f;
    private static final float MUZZLE_HEIGHT = 3.0f;
    private static final int MISSILE_INTERVAL = 5;
    private static final float LOCK_SECONDS = 3.0f;
    private static final float MISSILE_SPEED = 150.0f;
    private static final float MISSILE_DAMAGE = 500.0f;
    private static final String SHOT_COUNT = "atmosphericBaseTurret.shots";
    private static final String LOCK_SOURCE = "atmosphericBaseTurret.lockSource";
    private static final String LOCK_UNTIL = "atmosphericBaseTurret.lockUntil";
    private static final String MISSILE_TEMPLATE = "object/weapon/ranged/heavy/shared_atmospheric_missile_launcher.iff";
    private static final float SHIP_DAMAGE = 250.0f;
    private static final String MUZZLE_FLASH = "clienteffect/combat_rocket_1_muz_flash.cef";
    private static final String BOLT_TEMPLATE = "object/weapon/ranged/turret/shared_turret_energy.iff";

    // Only the invasion kit may opt an event defense into atmospheric combat.
    public static void registerInvasionDefense(obj_id turret, obj_id city) throws InterruptedException
    {
        if (!isIdValid(city) || !exists(city) || !hasScript(city, "systems.gcw.gcw_city") ||
            !hasScript(turret, "systems.gcw.gcw_turret") || hasScript(turret, hq.SCRIPT_DEFENSE_OBJECT) ||
            trial.getParent(turret) != city || !utils.hasScriptVar(city, trial.MESSAGE_SESSION))
            return;

        utils.setScriptVar(turret, INVASION_SESSION, utils.getIntScriptVar(city, trial.MESSAGE_SESSION));
        messageTo(turret, "initializeAtmosphericBaseTurret", null, 1.0f, false);
    }

    private static final String VEHICLE_SCRIPT = "systems.gcw.gcw_atmospheric_vehicle";
    private static final String VEHICLE_SIDE = "atmosphericVehicle.side";

    public static void registerInvasionVehicle(obj_id npc, obj_id city, int side) throws InterruptedException
    {
        if (!isIdValid(city) || !exists(city) || !hasScript(city, "systems.gcw.gcw_city") ||
            trial.getParent(npc) != city || !utils.hasScriptVar(city, trial.MESSAGE_SESSION) ||
            (side != factions.FACTION_FLAG_REBEL && side != factions.FACTION_FLAG_IMPERIAL) ||
            !isMob(npc) || isPlayer(npc) || isIdValid(getMaster(npc)))
            return;

        utils.setScriptVar(npc, VEHICLE_SIDE, side);
        utils.setScriptVar(npc, INVASION_SESSION, utils.getIntScriptVar(city, trial.MESSAGE_SESSION));
        attachScript(npc, VEHICLE_SCRIPT);
        schedulePulse(npc, rand(1.0f, 2.0f));
    }

    private static boolean vehicleBusy(obj_id npc) throws InterruptedException
    {
        obj_id tower = utils.getObjIdScriptVar(npc, "gcw.towerTarget");
        obj_id enemy = getHateTarget(npc);
        return ai_lib.isInCombat(npc) || (isIdValid(enemy) && exists(enemy)) ||
            (isIdValid(tower) && exists(tower) && getHitpoints(tower) > 0);
    }

    private static int invasionFaction(obj_id turret) throws InterruptedException
    {
        int side = utils.getIntScriptVar(turret, hasScript(turret, VEHICLE_SCRIPT) ? VEHICLE_SIDE : "faction");
        if (side == factions.FACTION_FLAG_REBEL)
            return atmospheric_flight.FACTION_REBEL_HASH;
        if (side == factions.FACTION_FLAG_IMPERIAL)
            return atmospheric_flight.FACTION_IMPERIAL_HASH;
        return 0;
    }

    private static boolean sameInvasionSession(obj_id turret) throws InterruptedException
    {
        obj_id city = trial.getParent(turret);
        return isIdValid(city) && exists(city) && hasScript(city, "systems.gcw.gcw_city") &&
            utils.hasScriptVar(city, "gcw.invasionRunning") &&
            utils.hasScriptVar(city, trial.MESSAGE_SESSION) && utils.hasScriptVar(turret, INVASION_SESSION) &&
            utils.getIntScriptVar(city, trial.MESSAGE_SESSION) == utils.getIntScriptVar(turret, INVASION_SESSION);
    }

    private static boolean currentInvasion(obj_id turret) throws InterruptedException
    {
        return sameInvasionSession(turret) && utils.hasScriptVar(trial.getParent(turret), "gcw.constructionEnded");
    }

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
        if (hasScript(turret, VEHICLE_SCRIPT))
        {
            return currentInvasion(turret) && utils.hasScriptVar(turret, VEHICLE_SIDE) &&
                invasionFaction(turret) != 0 && isMob(turret) && !isPlayer(turret) &&
                !isIdValid(getMaster(turret)) && !pet_lib.isPet(turret) && !beast_lib.isBeast(turret) &&
                !isInvulnerable(turret) && !isDead(turret) && !isIncapacitated(turret) &&
                getAttrib(turret, HEALTH) > 0 ? null : "inactive invasion vehicle";
        }
        if (isInvulnerable(turret) || getHitpoints(turret) <= 0)
        {
            return "turret inactive or invulnerable";
        }
        if (!hasScript(turret, "systems.turret.advanced_turret_ai"))
            return "missing defense AI";
        if (hasScript(turret, "systems.gcw.gcw_turret"))
            return currentInvasion(turret) && utils.hasScriptVar(turret, "faction") &&
                invasionFaction(turret) != 0 && advanced_turret.isActive(turret) ? null : "inactive invasion defense";
        if (!hasScript(turret, hq.SCRIPT_DEFENSE_OBJECT))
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
        int baseFaction = utils.hasScriptVar(turret, INVASION_SESSION) ? invasionFaction(turret) :
            pvpGetAlignedFaction(getObjIdObjVar(turret, hq.VAR_DEFENSE_PARENT));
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
            // Patrols can spawn before the city enters combat or while temporarily protected.
            if (hasScript(turret, VEHICLE_SCRIPT) && sameInvasionSession(turret) && !isDead(turret))
                schedulePulse(turret, IDLE_SCAN_SECONDS);
            if (diagnostic)
                System.out.println("HQ_ANTIAIR stopped turret=" + turret + " reason=" + failure);
            return;
        }
        boolean vehicle = hasScript(turret, VEHICLE_SCRIPT);
        if (vehicle && vehicleBusy(turret))
        {
            schedulePulse(turret, REFIRE_SECONDS);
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
        obj_id groundTarget = vehicle ? null : advanced_turret.getCurrentTarget(turret);
        if (diagnostic)
            System.out.println("HQ_ANTIAIR scan turret=" + turret + " objects=" + (nearby == null ? 0 : nearby.length) +
                " shipNearby=" + shipNearby + " target=" + target + " groundTarget=" + groundTarget);
        if (isIdValid(target) && !isIdValid(groundTarget))
        {
            int shots = utils.hasScriptVar(turret, SHOT_COUNT) ? utils.getIntScriptVar(turret, SHOT_COUNT) : 0;
            if (!vehicle && shots >= MISSILE_INTERVAL - 1)
            {
                dictionary lock = new dictionary();
                lock.put("turret", turret);
                if (messageTo(target, "beginHqMissileLock", lock, 0.0f, false))
                {
                    utils.setScriptVar(turret, SHOT_COUNT, 0);
                    schedulePulse(turret, LOCK_SECONDS + REFIRE_SECONDS);
                    return;
                }
            }
            float flightTime = Math.max(0.15f, closest / BOLT_SPEED);
            dictionary impact = new dictionary();
            impact.put("turret", turret);
            boolean queued = messageTo(target, "applyAtmosphericBaseTurretHit", impact, flightTime, false);
            if (queued)
            {
                if (!vehicle)
                    utils.setScriptVar(turret, SHOT_COUNT, shots + 1);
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

    private static boolean returnFireDiagnosticsEnabled() throws InterruptedException
    {
        return "true".equalsIgnoreCase(getConfigSetting("GameServer", "atmosphericBaseTurretReturnFireDiagnostics"));
    }

    public static void logShipGunCollision(obj_id ship, obj_id hit, int weaponIndex) throws InterruptedException
    {
        if (!returnFireDiagnosticsEnabled() || !atmospheric_flight.isAtmosphericShip(ship))
        {
            return;
        }
        obj_id shooter = atmospheric_flight.getAirToGroundShooter(ship, weaponIndex, false);
        obj_id selected = isIdValid(shooter) && exists(shooter) ? getLookAtTarget(shooter) : null;
        if (!isIdValid(selected) || !exists(selected) || !hasCondition(selected, CONDITION_ATMOSPHERIC_HQ_TURRET))
        {
            return;
        }
        String template = isIdValid(hit) && exists(hit) ? getTemplateName(hit) : "<unavailable>";
        System.out.println("HQ_RETURN_FIRE collision ship=" + ship + " weapon=" + weaponIndex +
            " selected=" + selected + " hit=" + hit + " template=" + template);
    }

    public static void applyShipGunHit(obj_id turret, obj_id ship, int weaponIndex, boolean missile, boolean autoTurret) throws InterruptedException
    {
        boolean diagnostic = returnFireDiagnosticsEnabled() && hasScript(turret, "systems.turret.advanced_turret_ai");
        String failure = missile ? "missile" : !turret.isAuthoritative() ? "turret not authoritative" : getSupportFailure(turret);
        if (failure == null)
        {
            failure = isNearbyShip(turret, ship) ? getTargetFailure(turret, ship) : "ship out of range or outside atmosphere";
        }
        obj_id shooter = null;
        if (failure == null)
        {
            shooter = atmospheric_flight.getAirToGroundShooter(ship, weaponIndex, autoTurret);
            if (!isIdValid(shooter) || !exists(shooter))
                failure = "gunner unavailable";
            else if (pvpGetType(shooter) != PVPTYPE_DECLARED)
                failure = "gunner not declared";
            else if (pvpGetAlignedFaction(shooter) != getIntObjVar(ship, "spaceFaction.FactionOverride"))
                failure = "gunner faction does not match ship";
            else if (hasScript(turret, VEHICLE_SCRIPT) ? !pvpCanAttack(shooter, turret) :
                !advanced_turret.validateAttacker(turret, shooter))
                failure = "ground turret PvP rejected gunner";
        }
        int slot = ship_chassis_slot_type.SCST_weapon_0 + weaponIndex;
        if (failure == null)
        {
            if (!isShipSlotInstalled(ship, slot) || isShipComponentDisabled(ship, slot))
                failure = "weapon missing or disabled";
            else if (!atmospheric_flight.checkShipToGroundSpeed(ship, shooter))
                failure = "ship below speed threshold";
        }

        int requested = failure == null ? atmospheric_flight.getShipGunDamageAgainstGroundObject(ship, slot) : 0;
        if (failure == null && hasScript(turret, VEHICLE_SCRIPT))
        {
            // Keep the normal creature damage, death and invasion credit callbacks.
            if (requested > 0)
            {
                hit_result hit = new hit_result();
                hit.damage = requested;
                hit.success = true;
                doDamage(shooter, turret, hit);
            }
            return;
        }
        int before = failure == null ? getHitpoints(turret) : 0;
        if (failure == null && (requested <= 0 || before <= 0 || !setHitpoints(turret, Math.max(0, before - requested))))
        {
            failure = "damage could not be applied";
        }
        int after = failure == null ? Math.max(0, getHitpoints(turret)) : before;
        if (diagnostic)
        {
            boolean shipAvailable = isIdValid(ship) && exists(ship);
            System.out.println("HQ_RETURN_FIRE turret=" + turret + " ship=" + ship + " gunner=" + shooter +
                " weapon=" + weaponIndex + " missile=" + missile + " autoTurret=" + autoTurret +
                " distance=" + (shipAvailable ? getDistance(turret, ship) : -1.0f) +
                " speed=" + (shipAvailable ? getShipCurrentSpeed(ship) : -1.0f) +
                " requested=" + requested + " hpBefore=" + before + " hpAfter=" + after +
                " result=" + (failure != null ? failure : after < before ? "damaged" : "hitpoints unchanged"));
        }
        if (failure != null)
        {
            return;
        }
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

    private static String impactFailure(obj_id ship, obj_id turret) throws InterruptedException
    {
        String failure = getSupportFailure(turret);
        if (failure != null)
        {
            return failure;
        }
        if (hasScript(turret, VEHICLE_SCRIPT) && vehicleBusy(turret))
            return "vehicle switched to ground combat";
        if (!ship.isAuthoritative() || !isNearbyShip(turret, ship))
        {
            return "ship unavailable or out of range";
        }
        return getTargetFailure(turret, ship);
    }

    private static boolean hasLock(obj_id ship) throws InterruptedException
    {
        return utils.hasScriptVar(ship, LOCK_SOURCE) && utils.getIntScriptVar(ship, LOCK_UNTIL) >= getGameTime();
    }

    private static void clearLock(obj_id ship) throws InterruptedException
    {
        utils.removeScriptVar(ship, LOCK_SOURCE);
        utils.removeScriptVar(ship, LOCK_UNTIL);
    }

    public static void beginMissileLock(obj_id ship, dictionary params) throws InterruptedException
    {
        obj_id turret = params.getObjId("turret");
        if (hasLock(ship) || impactFailure(ship, turret) != null)
        {
            return;
        }
        obj_id pilot = getPilotId(ship);
        params.put("pilot", pilot);
        int expires = getGameTime() + (int)LOCK_SECONDS + 2;
        params.put("expires", expires);
        if (messageTo(ship, "finishHqMissileLock", params, LOCK_SECONDS, false))
        {
            utils.setScriptVar(ship, LOCK_SOURCE, turret);
            utils.setScriptVar(ship, LOCK_UNTIL, expires);
            play2dNonLoopingSound(pilot, "sound/cbt_msl_alarm_incoming.snd");
            String source = utils.hasScriptVar(turret, INVASION_SESSION) ? "Invasion" : "HQ";
            sendSystemMessage(pilot, source + " turret missile lock! Fire countermeasures within 3 seconds.", null);
        }
    }

    public static void breakMissileLock(obj_id ship) throws InterruptedException
    {
        if (!hasLock(ship))
        {
            return;
        }
        clearLock(ship);
        obj_id pilot = getPilotId(ship);
        if (isIdValid(pilot))
        {
            sendSystemMessage(pilot, "Countermeasures broke the turret missile lock.", null);
        }
    }

    public static void finishMissileLock(obj_id ship, dictionary params) throws InterruptedException
    {
        obj_id turret = params.getObjId("turret");
        if (!hasLock(ship) || utils.getObjIdScriptVar(ship, LOCK_SOURCE) != turret ||
            utils.getIntScriptVar(ship, LOCK_UNTIL) != params.getInt("expires"))
        {
            return;
        }
        clearLock(ship);
        obj_id pilot = getPilotId(ship);
        if (pilot != params.getObjId("pilot") || impactFailure(ship, turret) != null ||
            isIdValid(advanced_turret.getCurrentTarget(turret)))
        {
            return;
        }
        float flightTime = Math.max(0.25f, getDistance(turret, ship) / MISSILE_SPEED);
        if (messageTo(ship, "applyHqMissileHit", params, flightTime, false))
        {
            location origin = getLocation(turret);
            origin.y += MUZZLE_HEIGHT;
            playClientEffectLoc(turret, MUZZLE_FLASH, origin, MUZZLE_HEIGHT);
            createClientProjectileLocationToObject(pilot, MISSILE_TEMPLATE, origin, ship, "",
                MISSILE_SPEED, flightTime + 1.0f, true, 255, 180, 80, 255);
        }
    }

    public static void applyMissileHit(obj_id ship, dictionary params) throws InterruptedException
    {
        obj_id turret = params.getObjId("turret");
        if (getPilotId(ship) == params.getObjId("pilot") && impactFailure(ship, turret) == null)
        {
            atmospheric_combat_feedback.applyShipImpact(turret, ship, MISSILE_DAMAGE, atmospheric_combat_feedback.TURRET_IMPACT);
            playClientEffectObj(getPilotId(ship), "clienteffect/combat_rocket_1_hit_creature.cef", ship, "");
        }
    }

    public static void applyHit(obj_id ship, obj_id turret) throws InterruptedException
    {
        String failure = impactFailure(ship, turret);
        if (diagnosticsEnabled())
            System.out.println("HQ_ANTIAIR impact turret=" + turret + " ship=" + ship + " result=" + failure);
        if (failure == null)
        {
            atmospheric_combat_feedback.applyShipImpact(turret, ship, SHIP_DAMAGE, atmospheric_combat_feedback.TURRET_IMPACT);
        }
    }
}
