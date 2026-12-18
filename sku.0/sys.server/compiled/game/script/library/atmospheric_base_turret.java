package script.library;

import script.combat_engine.hit_result;
import script.dictionary;
import script.location;
import script.systems.gcw.gcw_city;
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
    private static final String NEXT_MISSILE_LOCK = "atmosphericTarget.nextMissileLock";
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

    private static final String TARGET_SCRIPT = "systems.gcw.gcw_atmospheric_target";
    private static final String TARGET_SIDE = "atmosphericTarget.side";

    public static void registerInvasionVehicle(obj_id npc, obj_id city, int side) throws InterruptedException
    {
        if (registerPatrol(npc, city, side))
        {
            setObjVar(npc, "atmosphericPatrol.walker", 1);
            if ("object/mobile/atxt.iff".equals(getTemplateName(npc)))
                setObjVar(npc, "atmosphericPatrol.atxt", 1);
        }
    }

    public static void registerInvasionSoldier(obj_id npc, obj_id city, int side) throws InterruptedException
    {
        if (registerPatrol(npc, city, side))
        {
            utils.setScriptVar(npc, SOLDIER, true);
            setObjVar(npc, "atmosphericPatrol.soldier", 1);
        }
    }

    // Soldier limits only affect ground-to-air attacks. Ship guns retain their normal range.
    private static final float SOLDIER_RANGE = 200.0f;
    private static final int SOLDIER_LOCK_MIN_SECONDS = 24;
    private static final int SOLDIER_LOCK_MAX_SECONDS = 36;
    private static final float SOLDIER_MISSILE_MIN_SPEED = 75.0f;
    private static final float SOLDIER_MISSILE_MAX_SPEED = 100.0f;
    private static final String NEXT_SOLDIER_LOCK = "atmosphericTarget.nextSoldierLock";
    private static final String SOLDIER = "atmosphericTarget.soldier";

    private static final String RESTUSS = "atmosphericTarget.restuss";

    private static final int CONDITION_COMBATANT_NPC = 0x80000000;
    private static final String COMBATANT_NPC = "atmosphericTarget.combatant";
    private static final String OVERRIDE = "atmosphericTarget.override";
    private static final String OVERRIDE_HIT = "atmosphericTarget.overrideHit";
    private static final String OVERRIDE_MARKER = "atmosphericPatrol.override";

    // Run after equipment, quest scripts and event spawners have initialized.
    public static void registerOverride(obj_id npc) throws InterruptedException
    {
        boolean previous = hasObjVar(npc, OVERRIDE_MARKER);
        if (hasScript(npc, TARGET_SCRIPT) && (!previous || utils.hasScriptVar(npc, OVERRIDE)))
            return;
        if (!previous && !atmospheric_npc_targets.needsSpawnCheck(npc))
            return;
        boolean trace = returnFireDiagnosticsEnabled();
        int rule = atmospheric_npc_targets.resolve(npc, trace);
        if (rule == atmospheric_npc_targets.DENY || isSpaceScene() || !atmospheric_flight.isEnabled() ||
            !atmospheric_flight.isPvpEnabled() || !atmospheric_flight.isPlanetEnabled(getCurrentSceneName()))
        {
            if (trace && rule != atmospheric_npc_targets.DENY)
                System.out.println("GCW_OVERRIDE_DISABLED npc=" + npc + " scene=" + getCurrentSceneName());
            if (previous)
            {
                refreshTargetCondition(npc, false);
                if (!atmospheric_target_practice.isEligibleRat(npc))
                    updateNetworkTriggerVolume(npc, 0.0f);
                utils.removeScriptVar(npc, OVERRIDE);
                utils.removeScriptVar(npc, COMBATANT_NPC);
                utils.removeScriptVar(npc, SOLDIER);
                utils.removeScriptVar(npc, TARGET_SIDE);
                utils.removeScriptVar(npc, PULSE_PENDING);
                removeObjVar(npc, OVERRIDE_MARKER);
                removeObjVar(npc, "atmosphericPatrol.soldier");
                if (hasScript(npc, TARGET_SCRIPT))
                    detachScript(npc, TARGET_SCRIPT);
            }
            return;
        }
        int side = pvpGetAlignedFaction(npc) == atmospheric_flight.FACTION_REBEL_HASH ?
            factions.FACTION_FLAG_REBEL : factions.FACTION_FLAG_IMPERIAL;
        utils.setScriptVar(npc, TARGET_SIDE, side);
        utils.setScriptVar(npc, OVERRIDE, (rule & atmospheric_npc_targets.LAUNCHER_WITH_LOOT) != 0);
        if ((rule & atmospheric_npc_targets.COMBATANT) != 0)
            utils.setScriptVar(npc, COMBATANT_NPC, true);
        else
            utils.removeScriptVar(npc, COMBATANT_NPC);
        utils.setScriptVar(npc, SOLDIER, true);
        setObjVar(npc, OVERRIDE_MARKER, 1);
        setObjVar(npc, "atmosphericPatrol.soldier", 1);
        enableTarget(npc);
        if (returnFireDiagnosticsEnabled())
            System.out.println("GCW_OVERRIDE_REGISTER npc=" + npc + " id=" + getCreatureName(npc) + " rule=" + rule);
    }

    public static void recordOverrideKill(obj_id npc, obj_id killer) throws InterruptedException
    {
        if (isIdValid(killer) && utils.getObjIdScriptVar(npc, OVERRIDE_HIT) == killer)
        {
            boolean loot = utils.getBooleanScriptVar(npc, OVERRIDE);
            atmospheric_npc_targets.recordKill(npc, killer, loot);
            if (returnFireDiagnosticsEnabled())
                System.out.println("GCW_OVERRIDE_KILL npc=" + npc + " shooter=" + killer + " allowLoot=" + loot);
        }
    }

    private static int restussSide(String name)
    {
        if ("restuss_rebel_trooper_st3".equals(name) || "restuss_elite_rebel_commando".equals(name))
            return factions.FACTION_FLAG_REBEL;
        if ("restuss_imperial_stormtrooper_st3".equals(name) || "restuss_elite_dark_trooper".equals(name))
            return factions.FACTION_FLAG_IMPERIAL;
        return 0;
    }

    // Only event spawners opt in. Bosses, the Emperor's Hand and convoy cargo stay ground-only.
    public static void registerRestussSoldier(obj_id npc) throws InterruptedException
    {
        if (!isIdValid(npc) || !exists(npc) || !isMob(npc) || isPlayer(npc) ||
            isIdValid(getMaster(npc)) || hasScript(npc, TARGET_SCRIPT) || !"rori".equals(getCurrentSceneName()))
            return;
        int side = restussSide(getCreatureName(npc));
        if (side == 0 || !atmospheric_flight.isEnabled() || !atmospheric_flight.isPvpEnabled())
            return;
        utils.setScriptVar(npc, RESTUSS, true);
        utils.setScriptVar(npc, SOLDIER, true);
        utils.setScriptVar(npc, TARGET_SIDE, side);
        setObjVar(npc, "atmosphericPatrol.soldier", 1);
        enableTarget(npc);
    }

    private static final String PATROL_ATTACKER = "atmosphericTarget.creditAttacker";
    private static final String PATROL_HEALTH = "atmosphericTarget.creditHealth";

    public static void creditPatrolHit(obj_id target, obj_id attacker, int damage) throws InterruptedException
    {
        if (damage <= 0 || !isIdValid(attacker) || utils.getObjIdScriptVar(target, PATROL_ATTACKER) != attacker)
            return;
        int credited = Math.min(damage, utils.getIntScriptVar(target, PATROL_HEALTH));
        utils.removeScriptVar(target, PATROL_ATTACKER);
        if (credited <= 0)
            return;
        // Use normal kill ownership and GCW eligibility without awarding ground weapon XP.
        xp.updateCombatXpList(target, attacker, xp.PERMISSIONS_ONLY, credited);
        if (utils.hasScriptVar(target, RESTUSS) && credited == utils.getIntScriptVar(target, PATROL_HEALTH))
        {
            utils.setScriptVar(target, RESTUSS_SHOOTER, attacker);
            utils.setScriptVar(target, RESTUSS_SOLO, hasSoloRestussDamage(target, attacker, credited));
        }
        if (returnFireDiagnosticsEnabled())
            System.out.println("GCW_PATROL_CREDIT target=" + target + " shooter=" + attacker + " damage=" + credited);
    }

    // Both the normal XP death handler and the post-hit check can see the same kill.
    // Claim only this shooter's award, leaving other contributors to normal XP processing.
    private static final String RESTUSS_SHOOTER = "atmosphericTarget.restussShooter";
    private static final String RESTUSS_CREDIT = "atmosphericTarget.restussCredit";

    private static final String RESTUSS_SOLO = "atmosphericTarget.restussSolo";

    // Death processing can clear the XP ledger before the native damage call returns.
    private static boolean hasSoloRestussDamage(obj_id target, obj_id shooter, int credited) throws InterruptedException
    {
        int total = utils.getIntScriptVar(target, xp.VAR_DAMAGE_TALLY);
        int npc = utils.getIntScriptVar(target, xp.VAR_NPC_DAMAGE);
        int personal = utils.getIntScriptVar(target, xp.VAR_ATTACKER_LIST + "." + shooter + ".damage");
        obj_id[] contributors = utils.getObjIdBatchScriptVar(target, xp.VAR_ATTACKER_LIST + ".attackers");
        if (returnFireDiagnosticsEnabled())
            System.out.println("GCW_RESTUSS_DAMAGE target=" + target + " shooter=" + shooter +
                " total=" + total + " personal=" + personal + " npc=" + npc +
                " contributors=" + (contributors == null ? -1 : contributors.length));
        if (total <= 0 || npc < 0 || personal < credited || personal != total - npc ||
            npc / (float)total > xp.MAX_NPC_DAMAGE_PERCENT)
            return false;
        if (contributors != null)
            for (obj_id contributor : contributors)
                if (contributor != shooter)
                    return false;
        return true;
    }

    public static boolean claimRestussCredit(obj_id target, obj_id attacker) throws InterruptedException
    {
        if (utils.getObjIdScriptVar(target, RESTUSS_SHOOTER) != attacker)
            return true;
        if (utils.hasScriptVar(target, RESTUSS_CREDIT))
            return false;
        utils.setScriptVar(target, RESTUSS_CREDIT, true);
        return true;
    }

    private static String restussKillResult(obj_id target, obj_id shooter) throws InterruptedException
    {
        if (!exists(target))
            return "removed";
        if (utils.getObjIdScriptVar(target, RESTUSS_SHOOTER) != shooter)
            return "unconfirmed-damage";
        if (utils.hasScriptVar(target, RESTUSS_CREDIT))
            return "handled";
        if (!isDead(target))
            return "death-unconfirmed";
        if (!utils.hasScriptVar(target, RESTUSS) || restussSide(getCreatureName(target)) == 0 ||
            hasObjVar(target, gcw.GCW_POINT_OVERRIDE) || hasObjVar(target, "combat.zeroXP") ||
            hasObjVar(target, "storytellerid") || utils.hasScriptVar(target, "storytellerid"))
            return "excluded";

        if (!utils.getBooleanScriptVar(target, RESTUSS_SOLO))
            return "no-sole-shooter";
        if (hasObjVar(target, xp.VAR_TOP_GROUP))
        {
            obj_id winner = getObjIdObjVar(target, xp.VAR_TOP_GROUP);
            if (!isIdValid(winner) || (winner != shooter && winner != getGroupObject(shooter)))
                return "different-winner";
        }
        gcw.grantModifiedGcwPoints(target, shooter, false, gcw.GCW_POINT_TYPE_GROUND_PVE, getName(target));
        return "submitted";
    }

    private static boolean registerPatrol(obj_id npc, obj_id city, int side) throws InterruptedException
    {
        return isIdValid(npc) && exists(npc) && isMob(npc) && !isPlayer(npc) && !isIdValid(getMaster(npc)) &&
            registerTarget(npc, city, side);
    }

    public static void registerInvasionStructure(obj_id kit, obj_id city, int side) throws InterruptedException
    {
        if (isMob(kit))
            return;
        String prefix = "object/tangible/destructible/gcw_" + (side == factions.FACTION_FLAG_REBEL ? "rebel_" : "imperial_");
        String name = getTemplateName(kit);
        if (isScaledObjective(prefix, name))
        {
            // Like GCW towers, completed objectives must participate in PvP status replication.
            // This does not bypass faction, declaration, session or invulnerability checks.
            if (registerTarget(kit, city, side))
            {
                pvpSetAttackableOverride(kit, true);
                if (returnFireDiagnosticsEnabled())
                    System.out.println("GCW_OBJECTIVE target=" + kit + " template=" + name +
                        " faction=" + pvpGetAlignedFaction(kit) + " expected=" + invasionFaction(kit) +
                        " hp=" + getHitpoints(kit));
            }
        }
    }

    private static boolean registerTarget(obj_id npc, obj_id city, int side) throws InterruptedException
    {
        if (!isIdValid(city) || !exists(city) || !hasScript(city, "systems.gcw.gcw_city") ||
            trial.getParent(npc) != city || !utils.hasScriptVar(city, trial.MESSAGE_SESSION) ||
            (side != factions.FACTION_FLAG_REBEL && side != factions.FACTION_FLAG_IMPERIAL) ||
            hasScript(npc, TARGET_SCRIPT))
            return false;

        utils.setScriptVar(npc, TARGET_SIDE, side);
        utils.setScriptVar(npc, INVASION_SESSION, utils.getIntScriptVar(city, trial.MESSAGE_SESSION));
        enableTarget(npc);
        return true;
    }

    private static void enableTarget(obj_id npc) throws InterruptedException
    {
        // Event targets can otherwise stream out at ordinary ground NPC distances.
        updateNetworkTriggerVolume(npc, atmospheric_target_practice.VISIBILITY_RANGE);
        if (!hasScript(npc, TARGET_SCRIPT))
            attachScript(npc, TARGET_SCRIPT);
        schedulePulse(npc, rand(1.0f, 2.0f));
    }

    private static int patrolHealth(obj_id npc) throws InterruptedException
    {
        // CreatureObject routes GOT_vehicle damage to tangible hit points.
        return vehicle.isVehicle(npc) ? getHitpoints(npc) : getAttrib(npc, HEALTH);
    }

    private static boolean patrolBusy(obj_id npc) throws InterruptedException
    {
        obj_id tower = utils.getObjIdScriptVar(npc, "gcw.towerTarget");
        obj_id enemy = getHateTarget(npc);
        return ai_lib.isInCombat(npc) || (isIdValid(enemy) && exists(enemy)) ||
            (isIdValid(tower) && exists(tower) && getHitpoints(tower) > 0);
    }

    private static int invasionFaction(obj_id turret) throws InterruptedException
    {
        int side = utils.getIntScriptVar(turret, hasScript(turret, TARGET_SCRIPT) ? TARGET_SIDE : "faction");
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
        return getSupportFailure(turret) == null && (!hasScript(turret, TARGET_SCRIPT) || isMob(turret));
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
        if (hasScript(turret, TARGET_SCRIPT))
        {
            if (utils.hasScriptVar(turret, OVERRIDE))
            {
                if (atmospheric_npc_targets.resolve(turret) == atmospheric_npc_targets.DENY ||
                    pvpGetAlignedFaction(turret) != invasionFaction(turret))
                    return "inactive atmospheric NPC";
            }
            else if (utils.hasScriptVar(turret, RESTUSS))
            {
                if (!isMob(turret) || !utils.hasScriptVar(turret, SOLDIER) ||
                    restussSide(getCreatureName(turret)) != utils.getIntScriptVar(turret, TARGET_SIDE) ||
                    pvpGetAlignedFaction(turret) != invasionFaction(turret) ||
                    !atmospheric_flight.isRestussAirspace(getWorldLocation(turret)))
                    return "inactive Restuss soldier";
            }
            else if (!currentInvasion(turret))
                return "inactive invasion";
            if (!utils.hasScriptVar(turret, TARGET_SIDE) ||
                invasionFaction(turret) == 0 || isInvulnerable(turret))
                return "inactive invasion target";
            if (!isMob(turret))
                return getHitpoints(turret) > 0 ? null : "destroyed invasion structure";
            return !isPlayer(turret) &&
                !isIdValid(getMaster(turret)) && !pet_lib.isPet(turret) && !beast_lib.isBeast(turret) &&
                !isDead(turret) && !isIncapacitated(turret) &&
                patrolHealth(turret) > 0 ? null : "inactive invasion patrol";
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

    // Use the city controller's announcement footprint throughout construction and combat.
    // Horizontal distance prevents altitude or shooting across the perimeter from bypassing it.
    private static boolean inActiveInvasion(location point) throws InterruptedException
    {
        if (point == null)
            return true;
        location center;
        float radius;
        String city;
        String controller;
        switch (point.area)
        {
            case "tatooine":
                center = gcw_city.BESTINE_ANNOUNCEMENT_ORIGIN;
                radius = gcw_city.BESTINE_ANNOUNCEMENT_RADIUS;
                city = gcw.CITY_BESTINE;
                controller = gcw.GCW_SEQUENCER_BESTINE;
                break;
            case "talus":
                center = gcw_city.DEARIC_ANNOUNCEMENT_ORIGIN;
                radius = gcw_city.DEARIC_ANNOUNCEMENT_RADIUS;
                city = gcw.CITY_DEARIC;
                controller = gcw.GCW_SEQUENCER_DEARIC;
                break;
            case "naboo":
                center = gcw_city.KEREN_ANNOUNCEMENT_ORIGIN;
                radius = gcw_city.KEREN_ANNOUNCEMENT_RADIUS;
                city = gcw.CITY_KEREN;
                controller = gcw.GCW_SEQUENCER_KEREN;
                break;
            default:
                return false;
        }
        float dx = point.x - center.x, dz = point.z - center.z;
        if (dx * dx + dz * dz > radius * radius)
            return false;
        obj_id sequencer = utils.stringToObjId(controller);
        if (isIdValid(sequencer) && exists(sequencer) && utils.hasScriptVar(sequencer, "gcw.invasionRunning"))
            return true;
        obj_id planet = getPlanetByName("tatooine");
        return !isIdValid(planet) || utils.hasScriptVar(planet, "gcw.invasionRunning." + city);
    }

    private static boolean allowsCombatant(obj_id npc) throws InterruptedException
    {
        return utils.hasScriptVar(npc, COMBATANT_NPC) && utils.hasScriptVar(npc, OVERRIDE) &&
            !utils.hasScriptVar(npc, INVASION_SESSION) && !utils.hasScriptVar(npc, RESTUSS) &&
            !inActiveInvasion(getWorldLocation(npc));
    }

    private static boolean combatantEngagement(obj_id npc, obj_id ship) throws InterruptedException
    {
        return allowsCombatant(npc) && !inActiveInvasion(getWorldLocation(ship)) &&
            !atmospheric_flight.isRestussAirspace(getWorldLocation(ship));
    }

    private static boolean eligibleStatus(int status, boolean combatant)
    {
        return status == PVPTYPE_DECLARED || (combatant && status == PVPTYPE_COVERT);
    }

    private static void refreshTargetCondition(obj_id turret, boolean targetable) throws InterruptedException
    {
        if (targetable && allowsCombatant(turret))
            setCondition(turret, CONDITION_COMBATANT_NPC);
        else if (hasCondition(turret, CONDITION_COMBATANT_NPC))
            clearCondition(turret, CONDITION_COMBATANT_NPC);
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
        boolean combatant = combatantEngagement(turret, ship);
        int shipStatus = pvpGetType(ship);
        if (!eligibleStatus(shipStatus, combatant) ||
            (shipStatus == PVPTYPE_DECLARED && (!hasObjVar(ship, "spaceFaction.overt") ||
            !hasObjVar(ship, "spaceFaction.FactionOverride"))))
        {
            return "ship not declared";
        }
        if (isInvulnerable(ship) || hasObjVar(ship, "intInvincible") || hasObjVar(ship, "intNoPlayerDamage") ||
            space_combat.hasDeathFlags(ship))
        {
            return "ship protected or destroyed";
        }
        obj_id pilot = getPilotId(ship);
        if (!isIdValid(pilot) || !exists(pilot) || !eligibleStatus(pvpGetType(pilot), combatant))
        {
            return "pilot missing or not declared";
        }
        if (atmospheric_flight.battlefieldParticipant(pilot) || atmospheric_flight.isBattlefieldLocation(getWorldLocation(ship)) ||
            atmospheric_flight.isBattlefieldLocation(getWorldLocation(turret)))
            return "battlefield airspace";
        if (!atmospheric_flight.passesRestussCombatCheck(ship, pilot, turret))
            return "Restuss requires matching ground and ship Special Forces";
        boolean override = utils.hasScriptVar(turret, OVERRIDE);
        if (override && !pvpCanAttack(pilot, turret))
            return "NPC ground PvP rejected pilot";
        int baseFaction = (utils.hasScriptVar(turret, INVASION_SESSION) || override || utils.hasScriptVar(turret, RESTUSS)) ? invasionFaction(turret) :
            pvpGetAlignedFaction(getObjIdObjVar(turret, hq.VAR_DEFENSE_PARENT));
        int pilotFaction = pvpGetAlignedFaction(pilot);
        boolean opposing = (baseFaction == atmospheric_flight.FACTION_IMPERIAL_HASH &&
            pilotFaction == atmospheric_flight.FACTION_REBEL_HASH) ||
            (baseFaction == atmospheric_flight.FACTION_REBEL_HASH &&
            pilotFaction == atmospheric_flight.FACTION_IMPERIAL_HASH);
        int shipFaction = shipStatus == PVPTYPE_COVERT ? space_transition.shipCombatantFaction(ship, pilot) :
            getIntObjVar(ship, "spaceFaction.FactionOverride");
        if (!opposing || shipFaction != pilotFaction)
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
            if (hasScript(turret, TARGET_SCRIPT) && (!isMob(turret) || !isDead(turret)) &&
                (utils.hasScriptVar(turret, OVERRIDE) || utils.hasScriptVar(turret, RESTUSS) || sameInvasionSession(turret)))
                schedulePulse(turret, IDLE_SCAN_SECONDS);
            if (diagnostic)
                System.out.println("HQ_ANTIAIR stopped turret=" + turret + " reason=" + failure);
            return;
        }
        boolean patrol = hasScript(turret, TARGET_SCRIPT);
        if (patrol && !isMob(turret))
        {
            // Objectives only advertise eligibility. They do not acquire ships.
            schedulePulse(turret, IDLE_SCAN_SECONDS);
            return;
        }
        boolean soldier = patrol && utils.hasScriptVar(turret, SOLDIER);
        if (patrol && patrolBusy(turret))
        {
            schedulePulse(turret, REFIRE_SECONDS);
            return;
        }
        float scanRange = soldier ? soldierRange() : RANGE;
        obj_id[] nearby = getObjectsInRange(turret, scanRange);
        boolean shipNearby = false;
        obj_id target = null;
        float closest = scanRange;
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
                if (soldier && (missileUnavailable(ship) || soldierLockCoolingDown(ship)))
                    continue;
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
        obj_id groundTarget = patrol ? null : advanced_turret.getCurrentTarget(turret);
        if (diagnostic)
            System.out.println("HQ_ANTIAIR scan turret=" + turret + " objects=" + (nearby == null ? 0 : nearby.length) +
                " shipNearby=" + shipNearby + " target=" + target + " groundTarget=" + groundTarget);
        if (isIdValid(target) && !isIdValid(groundTarget))
        {
            int shots = utils.hasScriptVar(turret, SHOT_COUNT) ? utils.getIntScriptVar(turret, SHOT_COUNT) : 0;
            // Keep firing bolts while a ship is protected or this source delays its attempt.
            if ((soldier || (!patrol && shots >= MISSILE_INTERVAL - 1)) &&
                !missileUnavailable(target) && rand(1, 100) > missileSetting("DelayPercent", 25, 100))
            {
                dictionary lock = new dictionary();
                lock.put("turret", turret);
                if (messageTo(target, "beginHqMissileLock", lock, 0.0f, false))
                {
                    utils.setScriptVar(turret, SHOT_COUNT, 0);
                    schedulePulse(turret, soldier ? Math.max(LOCK_SECONDS + 1, soldierLockInterval(false)) : LOCK_SECONDS + REFIRE_SECONDS);
                    return;
                }
            }
            if (soldier)
            {
                schedulePulse(turret, IDLE_SCAN_SECONDS);
                return;
            }
            float flightTime = Math.max(0.15f, closest / BOLT_SPEED);
            dictionary impact = new dictionary();
            impact.put("turret", turret);
            boolean queued = messageTo(target, "applyAtmosphericBaseTurretHit", impact, flightTime, false);
            if (queued)
            {
                if (!patrol)
                    utils.setScriptVar(turret, SHOT_COUNT, Math.min(shots + 1, MISSILE_INTERVAL - 1));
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

    public static boolean returnFireDiagnosticsEnabled() throws InterruptedException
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
        boolean diagnostic = returnFireDiagnosticsEnabled();
        String failure = missile ? "missile" : !turret.isAuthoritative() ? "turret not authoritative" : getSupportFailure(turret);
        if (failure == null)
        {
            failure = isNearbyShip(turret, ship) ? getTargetFailure(turret, ship) : "ship out of range or outside atmosphere";
        }
        if (failure == null && atmospheric_flight.battlefieldBlocksShipFire(turret))
            failure = "battlefield ground target";
        obj_id shooter = null;
        if (failure == null)
        {
            shooter = atmospheric_flight.getAirToGroundShooter(ship, weaponIndex, autoTurret);
            if (!isIdValid(shooter) || !exists(shooter))
                failure = "gunner unavailable";
            else if (shooter != getPilotId(ship) && !atmospheric_flight.passesRestussCombatCheck(ship, shooter, turret))
                failure = "Restuss gunner not eligible";
            else if (!eligibleStatus(pvpGetType(shooter), combatantEngagement(turret, ship)))
                failure = "gunner not declared";
            else if (pvpGetAlignedFaction(shooter) != pvpGetAlignedFaction(getPilotId(ship)))
                failure = "gunner faction does not match ship";
            else if (hasScript(turret, TARGET_SCRIPT) ? !pvpCanAttack(shooter, turret) :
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

        float base = failure == null ? atmospheric_flight.rollGroundObjectDamage(ship, slot) : 0;
        float multiplier = base > 0 && usesPveMultiplier(turret) ?
            damageMultiplier("atmosphericFlightPveShipToGroundDamageMultiplier") : 1.0f;
        int requested;
        if (failure == null && hasScript(turret, TARGET_SCRIPT))
        {
            if (isMob(turret))
            {
                boolean restussSoldier = utils.hasScriptVar(turret, RESTUSS);
                int health = patrolHealth(turret);
                // Report once from the synchronous health delta, including lethal hits.
                float speed = getShipCurrentSpeed(ship);
                requested = patrolDamage(base, speed, multiplier);
                boolean accepted = false;
                if (requested > 0)
                {
                    // The native hit triggers damage callbacks before death processing.
                    // Scope credit to this hit so normal ground attacks cannot double count.
                    utils.setScriptVar(turret, PATROL_ATTACKER, shooter);
                    utils.setScriptVar(turret, PATROL_HEALTH, health);
                    boolean override = utils.hasScriptVar(turret, OVERRIDE);
                    if (override)
                        utils.setScriptVar(turret, OVERRIDE_HIT, shooter);
                    try
                    {
                        accepted = applyAtmosphericPatrolDamage(ship, shooter, turret, requested);
                    }
                    finally
                    {
                        if (exists(turret))
                        {
                            utils.removeScriptVar(turret, PATROL_ATTACKER);
                            utils.removeScriptVar(turret, PATROL_HEALTH);
                            if (override)
                                utils.removeScriptVar(turret, OVERRIDE_HIT);
                        }
                    }
                }
                int remaining = exists(turret) ? patrolHealth(turret) : 0;
                if (restussSoldier && accepted && health > 0 && remaining <= 0)
                {
                    String result = restussKillResult(turret, shooter);
                    if (diagnostic)
                        System.out.println("GCW_RESTUSS_KILL target=" + turret + " shooter=" + shooter + " result=" + result);
                }
                if (accepted && remaining < health)
                {
                    atmospheric_combat_feedback.reportGroundImpact(shooter, ship, turret, health - Math.max(0, remaining));
                    if (exists(turret))
                        playClientEffectObj(shooter, "clienteffect/combat_bls_3_lt_blaster_hit_creature_01.cef", turret, "");
                }
                if (diagnostic)
                    System.out.println("GCW_PATROL_HIT ship=" + ship + " target=" + turret + " shooter=" + shooter +
                        " base=" + base + " speed=" + speed + " pveMultiplier=" + multiplier +
                        " requested=" + requested + " accepted=" + accepted + " before=" + health + " after=" + remaining);
            }
            else if (base > 0)
            {
                requested = scaleObjectiveDamage(base, multiplier);
                // Passive objectives have no combat loop to drain the ordinary damage queue.
                // Native OnObjectDamaged reports the actual delta and OnObjectDisabled owns cleanup.
                int health = getHitpoints(turret);
                boolean accepted = health > 0 && applyAtmosphericObjectiveDamage(ship, shooter, turret, Math.min(health, requested));
                int remaining = exists(turret) ? getHitpoints(turret) : 0;
                if (diagnostic)
                    System.out.println("GCW_OBJECTIVE_HIT ship=" + ship + " target=" + turret + " shooter=" + shooter +
                        " base=" + base + " pveMultiplier=" + multiplier +
                        " requested=" + requested + " accepted=" + accepted + " before=" + health + " after=" + remaining);
                if (accepted && remaining <= 0 && exists(turret))
                    refreshTargetCondition(turret, false);
            }
            return;
        }
        requested = scaleObjectiveDamage(base, multiplier);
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
                " base=" + base + " pveMultiplier=" + multiplier +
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
        if (hasScript(turret, TARGET_SCRIPT) && (!isMob(turret) || patrolBusy(turret)))
            return "invasion target cannot engage ships";
        if (!ship.isAuthoritative() || !isNearbyShip(turret, ship))
        {
            return "ship unavailable or out of range";
        }
        // Recheck at warning, launch and impact so a pilot can fly out of range.
        if (utils.hasScriptVar(turret, SOLDIER) && getDistance(turret, ship) > soldierRange())
            return "outside soldier range";
        return getTargetFailure(turret, ship);
    }

    private static boolean isScaledObjective(String prefix, String name)
    {
        return (prefix + "vehicle.iff").equals(name) || (prefix + "vehicle_boss.iff").equals(name) ||
            (prefix + "barricade.iff").equals(name) || (prefix + "tower.iff").equals(name);
    }

    // Called after eligibility checks. HQ defenses keep base damage.
    private static boolean usesPveMultiplier(obj_id target) throws InterruptedException
    {
        if (!hasScript(target, TARGET_SCRIPT))
            return hasScript(target, "systems.gcw.gcw_turret") && !hasScript(target, hq.SCRIPT_DEFENSE_OBJECT);
        if (isMob(target))
            return true;
        String name = getTemplateName(target);
        return isScaledObjective("object/tangible/destructible/gcw_rebel_", name) ||
            isScaledObjective("object/tangible/destructible/gcw_imperial_", name);
    }

    // Static targets use the shared speed gate, but never the patrol speed bonus.
    private static int scaleObjectiveDamage(float base, float multiplier)
    {
        return base <= 0 ? 0 : Math.max(1, Math.round(base * multiplier));
    }

    private static float damageMultiplier(String key)
    {
        return atmospheric_flight.numericSetting(key, 1.0f, Float.MIN_VALUE, Float.MAX_VALUE);
    }

    // Only automated ground fire enters this path. Player launchers use their own handler.
    private static float incomingDamage(float damage)
    {
        float multiplier = damageMultiplier("atmosphericFlightPveGroundToShipDamageMultiplier");
        return Math.min(Float.MAX_VALUE, damage * multiplier);
    }

    private static int patrolDamage(float base, float speed, float multiplier)
    {
        if (base <= 0 || !atmospheric_flight.isShipToGroundSpeedAllowed(speed))
            return 0;
        float factor = speed <= 10.0f ? 1.0f :
            speed <= 30.0f ? 1.0f + (speed - 10.0f) / 40.0f :
            speed <= 60.0f ? 1.5f + (speed - 30.0f) / 60.0f :
            speed < 100.0f ? 2.0f + (speed - 60.0f) / 40.0f : 3.0f;
        return Math.max(1, Math.round(base * factor * multiplier));
    }

    private static boolean soldierLockCoolingDown(obj_id ship) throws InterruptedException
    {
        return utils.hasScriptVar(ship, NEXT_SOLDIER_LOCK) &&
            getGameTime() < utils.getIntScriptVar(ship, NEXT_SOLDIER_LOCK);
    }

    private static float missileSetting(String suffix, float fallback, float maximum) throws InterruptedException
    {
        return atmospheric_flight.numericSetting("atmosphericFlightNpcMissile" + suffix, fallback, 0, maximum);
    }

    private static float soldierRange()
    {
        return atmospheric_flight.numericSetting("atmosphericFlightSoldierRange", SOLDIER_RANGE, 1, RANGE);
    }

    // The source scans again at the minimum. The ship owns the randomized shared deadline.
    private static int soldierLockInterval(boolean randomize)
    {
        int low = Math.round(atmospheric_flight.numericSetting("atmosphericFlightSoldierLockMinSeconds", SOLDIER_LOCK_MIN_SECONDS, 1, 3600));
        int high = Math.round(atmospheric_flight.numericSetting("atmosphericFlightSoldierLockMaxSeconds", SOLDIER_LOCK_MAX_SECONDS, 1, 3600));
        if (low > high)
        {
            low = SOLDIER_LOCK_MIN_SECONDS;
            high = SOLDIER_LOCK_MAX_SECONDS;
        }
        return randomize && low != high ? rand(low, high) : low;
    }

    private static boolean missileUnavailable(obj_id ship) throws InterruptedException
    {
        return hasLock(ship) || (utils.hasScriptVar(ship, NEXT_MISSILE_LOCK) &&
            getGameTime() < utils.getIntScriptVar(ship, NEXT_MISSILE_LOCK));
    }

    // Called on the ship so concurrent requests from different sources share one deadline.
    private static void startMissileCooldown(obj_id ship, boolean intercepted) throws InterruptedException
    {
        int low = Math.round(missileSetting("CooldownMinSeconds", 8, 3600));
        int high = Math.round(missileSetting("CooldownMaxSeconds", 15, 3600));
        int seconds = low == high ? low : rand(Math.min(low, high), Math.max(low, high));
        if (intercepted)
            seconds = Math.max(seconds, Math.round(missileSetting("CountermeasureSeconds", 10, 3600)));
        utils.setScriptVar(ship, NEXT_MISSILE_LOCK, getGameTime() + seconds);
        if (returnFireDiagnosticsEnabled())
            System.out.println("GCW_MISSILE_COOLDOWN ship=" + ship + " seconds=" + seconds + " intercepted=" + intercepted);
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
        if (missileUnavailable(ship) || impactFailure(ship, turret) != null)
        {
            return;
        }
        // Several soldiers can queue requests in the same tick. The ship decides which one wins.
        boolean soldier = utils.hasScriptVar(turret, SOLDIER);
        if (soldier && soldierLockCoolingDown(ship))
            return;
        obj_id pilot = getPilotId(ship);
        params.put("pilot", pilot);
        int expires = getGameTime() + (int)LOCK_SECONDS + 2;
        params.put("expires", expires);
        if (messageTo(ship, "finishHqMissileLock", params, LOCK_SECONDS, false))
        {
            // Breaking a lock should buy time even when another squad is nearby.
            if (soldier)
            {
                int interval = soldierLockInterval(true);
                utils.setScriptVar(ship, NEXT_SOLDIER_LOCK, getGameTime() + interval);
                if (returnFireDiagnosticsEnabled())
                    System.out.println("GCW_SOLDIER_LOCK ship=" + ship + " soldier=" + turret +
                        " distance=" + getDistance(turret, ship) + " cooldown=" + interval);
            }
            utils.setScriptVar(ship, LOCK_SOURCE, turret);
            utils.setScriptVar(ship, LOCK_UNTIL, expires);
            play2dNonLoopingSound(pilot, "sound/cbt_msl_alarm_incoming.snd");
            String source = utils.hasScriptVar(turret, OVERRIDE) ? "Faction soldier" :
                utils.hasScriptVar(turret, RESTUSS) ? "Restuss soldier" : soldier ? "Invasion soldier" :
                utils.hasScriptVar(turret, INVASION_SESSION) ? "Invasion turret" : "HQ turret";
            sendSystemMessage(pilot, source + " missile lock! Fire countermeasures within 3 seconds.", null);
        }
    }

    public static void breakMissileLock(obj_id ship) throws InterruptedException
    {
        if (!hasLock(ship))
        {
            return;
        }
        clearLock(ship);
        startMissileCooldown(ship, true);
        obj_id pilot = getPilotId(ship);
        if (isIdValid(pilot))
        {
            sendSystemMessage(pilot, "Countermeasures broke the missile lock.", null);
        }
    }

    private static float soldierMissileSpeed(int profile) throws InterruptedException
    {
        float low = atmospheric_flight.numericSetting("atmosphericFlightSoldierMissileMinSpeed", SOLDIER_MISSILE_MIN_SPEED, 1, 1000);
        float high = atmospheric_flight.numericSetting("atmosphericFlightSoldierMissileMaxSpeed", SOLDIER_MISSILE_MAX_SPEED, 1, 1000);
        if (low > high)
        {
            low = SOLDIER_MISSILE_MIN_SPEED;
            high = SOLDIER_MISSILE_MAX_SPEED;
        }
        if (profile == 0)
            return high;
        if (profile == 1)
            return (low + high) / 2.0f;
        if (profile == 2 || low == high)
            return low;
        return rand(low, high);
    }

    // Split the configured damage range into thirds. Faster rounds use the lower bands.
    private static float missileDamage(int profile) throws InterruptedException
    {
        float a = missileSetting("DamageMin", 350, Float.MAX_VALUE);
        float b = missileSetting("DamageMax", 650, Float.MAX_VALUE);
        float low = Math.min(a, b);
        float high = Math.max(a, b);
        if (profile >= 0)
        {
            float width = (high - low) / 3.0f;
            high = profile == 2 ? high : low + (profile + 1) * width;
            low += profile * width;
        }
        float multiplier = atmospheric_flight.numericSetting("atmosphericFlightNpcMissileDamageMultiplier", 1.0f, Float.MIN_VALUE, 1000);
        return Math.min(Float.MAX_VALUE, (low == high ? low : rand(low, high)) * multiplier);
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
        startMissileCooldown(ship, false);
        obj_id pilot = getPilotId(ship);
        if (pilot != params.getObjId("pilot") || impactFailure(ship, turret) != null ||
            (!hasScript(turret, TARGET_SCRIPT) && isIdValid(advanced_turret.getCurrentTarget(turret))))
        {
            return;
        }
        boolean soldier = utils.hasScriptVar(turret, SOLDIER);
        int profile = utils.hasScriptVar(turret, RESTUSS) ? rand(0, 2) : -1;
        float speed;
        if (profile >= 0)
        {
            speed = soldierMissileSpeed(profile);
            params.put("restussDamage", missileDamage(profile));
        }
        else
            speed = soldier ? soldierMissileSpeed(profile) : MISSILE_SPEED;
        float flightTime = Math.max(0.25f, getDistance(turret, ship) / speed);
        if (messageTo(ship, "applyHqMissileHit", params, flightTime, false))
        {
            location origin = getLocation(turret);
            float height = soldier ? 1.5f : MUZZLE_HEIGHT;
            origin.y += height;
            playClientEffectLoc(turret, MUZZLE_FLASH, origin, height);
            createClientProjectileLocationToObject(pilot, MISSILE_TEMPLATE, origin, ship, "",
                speed, flightTime + 1.0f, true, 255, 180, 80, 255);
            if (soldier && returnFireDiagnosticsEnabled())
                System.out.println("GCW_SOLDIER_LAUNCH ship=" + ship + " soldier=" + turret +
                    " speed=" + speed + " flightTime=" + flightTime +
                    (profile < 0 ? "" : " profile=" + (profile == 0 ? "light" : profile == 1 ? "standard" : "heavy") +
                        " damage=" + params.getFloat("restussDamage")));
        }
    }

    public static void applyMissileHit(obj_id ship, dictionary params) throws InterruptedException
    {
        obj_id turret = params.getObjId("turret");
        if (getPilotId(ship) == params.getObjId("pilot") && impactFailure(ship, turret) == null)
        {
            float damage = params.containsKey("restussDamage") ? params.getFloat("restussDamage") : missileDamage(-1);
            atmospheric_combat_feedback.applyShipImpact(turret, ship, incomingDamage(damage), atmospheric_combat_feedback.TURRET_IMPACT);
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
            atmospheric_combat_feedback.applyShipImpact(turret, ship, incomingDamage(SHIP_DAMAGE), atmospheric_combat_feedback.TURRET_IMPACT);
        }
    }
}
